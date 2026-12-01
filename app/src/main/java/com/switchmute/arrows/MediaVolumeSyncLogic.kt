package com.switchmute.arrows

/**
 * メディア音量の出力経路区分（内蔵スピーカーか外部オーディオ機器か）。
 */
enum class MediaOutputRoute(val prefValue: String) {
    SPEAKER("speaker"),
    EXTERNAL_AUDIO("external_audio");

    companion object {
        /**
         * 保存文字列から MediaOutputRoute を復元する。未設定または未知値の場合は null を返す。
         */
        fun FromPrefValue(value: String?): MediaOutputRoute? {
            return entries.firstOrNull { it.prefValue == value }
        }
    }
}

/**
 * メディア音量連動時に実行すべき操作を表すシールドクラス。
 */
sealed class MediaVolumeAction {
    /** 音量の変更および保存状態の更新を行わない */
    object NoOp : MediaVolumeAction()

    /** 外部オーディオ接続中スキップ設定によりミュートを見送る */
    object SkippedExternalAudio : MediaVolumeAction()

    /** 現在のメディア音量と出力経路を保存したうえで 0 にミュートする */
    data class MuteAndSave(
        val volumeToSave: Int,
        val outputRouteToSave: MediaOutputRoute
    ) : MediaVolumeAction()

    /** 保存していたメディア音量へ復元し、保存済み値を消去する */
    data class RestoreAndClear(val volumeToRestore: Int) : MediaVolumeAction()

    /** ユーザーが手動で音量を戻したため、現在音量を上書きせず保存値のみ消去する */
    object ClearSavedOnly : MediaVolumeAction()

    /** 退避時と異なる出力経路などのため復元を見送り、保存値のみ消去する */
    object SkipRouteMismatchAndClear : MediaVolumeAction()
}

/**
 * マナーモード切り替えに伴うメディア音量（STREAM_MUSIC）連動の純粋判定ロジック。
 */
object MediaVolumeSyncLogic {
    /**
     * 切り替え先モード・現在のメディア音量・保存済み音量・最大音量・出力経路設定から実行アクションを決定する。
     */
    fun ResolveAction(
        targetMode: RingerModeType,
        currentMediaVolume: Int,
        savedMediaVolume: Int,
        maxMediaVolume: Int,
        currentOutputRoute: MediaOutputRoute = MediaOutputRoute.SPEAKER,
        savedOutputRoute: MediaOutputRoute? = null,
        skipWhenExternalAudioConnected: Boolean = false
    ): MediaVolumeAction {
        if (targetMode == RingerModeType.SILENT) {
            if (skipWhenExternalAudioConnected && currentOutputRoute == MediaOutputRoute.EXTERNAL_AUDIO) {
                return MediaVolumeAction.SkippedExternalAudio
            }
            return if (currentMediaVolume > 0) {
                MediaVolumeAction.MuteAndSave(currentMediaVolume, currentOutputRoute)
            } else {
                MediaVolumeAction.NoOp
            }
        }

        if (savedMediaVolume <= 0) {
            return MediaVolumeAction.NoOp
        }

        // 退避時と出力経路が異なる場合や旧版データでイヤホン誤復元になりそうな場合は、爆音防止のため復元せず消去のみ行う
        val isRouteMismatched =
            (savedOutputRoute != null && savedOutputRoute != currentOutputRoute) ||
                (savedOutputRoute == null &&
                    skipWhenExternalAudioConnected &&
                    currentOutputRoute == MediaOutputRoute.EXTERNAL_AUDIO)
        if (isRouteMismatched) {
            return MediaVolumeAction.SkipRouteMismatchAndClear
        }

        return if (currentMediaVolume == 0) {
            val clampedVolume = savedMediaVolume.coerceIn(0, maxMediaVolume.coerceAtLeast(0))
            MediaVolumeAction.RestoreAndClear(clampedVolume)
        } else {
            MediaVolumeAction.ClearSavedOnly
        }
    }
}
