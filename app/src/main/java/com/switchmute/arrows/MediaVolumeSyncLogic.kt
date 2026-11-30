package com.switchmute.arrows

/**
 * メディア音量連動時に実行すべき操作を表すシールドクラス。
 */
sealed class MediaVolumeAction {
    /** 音量の変更および保存状態の更新を行わない */
    object NoOp : MediaVolumeAction()

    /** 現在のメディア音量を保存したうえで 0 にミュートする */
    data class MuteAndSave(val volumeToSave: Int) : MediaVolumeAction()

    /** 保存していたメディア音量へ復元し、保存済み値を消去する */
    data class RestoreAndClear(val volumeToRestore: Int) : MediaVolumeAction()

    /** ユーザーが手動で音量を戻したため、現在音量を上書きせず保存値のみ消去する */
    object ClearSavedOnly : MediaVolumeAction()
}

/**
 * マナーモード切り替えに伴うメディア音量（STREAM_MUSIC）連動の純粋判定ロジック。
 */
object MediaVolumeSyncLogic {
    /**
     * 切り替え先モード・現在のメディア音量・保存済み音量・最大音量から実行アクションを決定する。
     */
    fun ResolveAction(
        targetMode: RingerModeType,
        currentMediaVolume: Int,
        savedMediaVolume: Int,
        maxMediaVolume: Int
    ): MediaVolumeAction {
        if (targetMode == RingerModeType.SILENT) {
            return if (currentMediaVolume > 0) {
                MediaVolumeAction.MuteAndSave(currentMediaVolume)
            } else {
                MediaVolumeAction.NoOp
            }
        }

        if (savedMediaVolume > 0) {
            return if (currentMediaVolume == 0) {
                val clampedVolume = savedMediaVolume.coerceIn(0, maxMediaVolume.coerceAtLeast(0))
                MediaVolumeAction.RestoreAndClear(clampedVolume)
            } else {
                MediaVolumeAction.ClearSavedOnly
            }
        }

        return MediaVolumeAction.NoOp
    }
}
