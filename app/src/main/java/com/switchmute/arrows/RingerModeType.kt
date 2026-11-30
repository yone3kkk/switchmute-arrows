package com.switchmute.arrows

import android.media.AudioManager

/**
 * 端末の着信・通知モードを表す列挙型。
 */
enum class RingerModeType(
    val audioManagerMode: Int,
    val labelJa: String
) {
    NORMAL(AudioManager.RINGER_MODE_NORMAL, "通常（音あり）"),
    VIBRATE(AudioManager.RINGER_MODE_VIBRATE, "通知バイブ"),
    SILENT(AudioManager.RINGER_MODE_SILENT, "ミュート（完全消音）");

    companion object {
        /**
         * AudioManager の ringerMode 定数から対応する RingerModeType を取得する。
         */
        fun FromAudioManagerMode(mode: Int): RingerModeType {
            return entries.firstOrNull { it.audioManagerMode == mode } ?: NORMAL
        }
    }
}

/**
 * トグル実行時のモード巡回パターンを表す列挙型。
 */
enum class CyclePattern(
    val prefValue: String,
    val labelJa: String,
    val sequence: List<RingerModeType>
) {
    THREE_STATE(
        prefValue = "three_state",
        labelJa = "通常 → バイブ → ミュート（3段階）",
        sequence = listOf(RingerModeType.NORMAL, RingerModeType.VIBRATE, RingerModeType.SILENT)
    ),
    THREE_STATE_REVERSE(
        prefValue = "three_state_reverse",
        labelJa = "通常 → ミュート → バイブ（3段階・逆順）",
        sequence = listOf(RingerModeType.NORMAL, RingerModeType.SILENT, RingerModeType.VIBRATE)
    ),
    NORMAL_VIBRATE(
        prefValue = "normal_vibrate",
        labelJa = "通常 ↔ バイブ（2段階）",
        sequence = listOf(RingerModeType.NORMAL, RingerModeType.VIBRATE)
    ),
    VIBRATE_SILENT(
        prefValue = "vibrate_silent",
        labelJa = "バイブ ↔ ミュート（2段階）",
        sequence = listOf(RingerModeType.VIBRATE, RingerModeType.SILENT)
    ),
    NORMAL_SILENT(
        prefValue = "normal_silent",
        labelJa = "通常 ↔ ミュート（2段階）",
        sequence = listOf(RingerModeType.NORMAL, RingerModeType.SILENT)
    );

    companion object {
        /**
         * 保存文字列から CyclePattern を復元する。未知の値の場合は THREE_STATE を返す。
         */
        fun FromPrefValue(value: String?): CyclePattern {
            return entries.firstOrNull { it.prefValue == value } ?: THREE_STATE
        }
    }
}
