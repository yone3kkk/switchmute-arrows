package com.switchmute.arrows

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray

/**
 * アプリ設定および実機検証用診断ログを永続化する SharedPreferences ラッパー。
 */
class AppPreferences(context: Context) {
    private val sharedPreferences: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * トグル時の巡回パターンを取得する。
     */
    fun GetCyclePattern(): CyclePattern {
        val rawValue = sharedPreferences.getString(KEY_CYCLE_PATTERN, CyclePattern.THREE_STATE.prefValue)
        return CyclePattern.FromPrefValue(rawValue)
    }

    /**
     * トグル時の巡回パターンを保存する。
     */
    fun SetCyclePattern(pattern: CyclePattern) {
        sharedPreferences.edit().putString(KEY_CYCLE_PATTERN, pattern.prefValue).apply()
    }

    /**
     * 切り替え時のバイブレーションフィードバック有効状態を取得する（既定: 有効）。
     */
    fun IsVibrationEnabled(): Boolean {
        return sharedPreferences.getBoolean(KEY_VIBRATION_ENABLED, true)
    }

    /**
     * 切り替え時のバイブレーションフィードバック有効状態を保存する。
     */
    fun SetVibrationEnabled(enabled: Boolean) {
        sharedPreferences.edit().putBoolean(KEY_VIBRATION_ENABLED, enabled).apply()
    }

    /**
     * ミュート（完全消音）切替時の確認用微振動が有効かを取得する（既定: 無効）。
     */
    fun IsSilentMicroVibeEnabled(): Boolean {
        return sharedPreferences.getBoolean(KEY_SILENT_MICRO_VIBE_ENABLED, false)
    }

    /**
     * ミュート切替時の確認用微振動の有効状態を保存する。
     */
    fun SetSilentMicroVibeEnabled(enabled: Boolean) {
        sharedPreferences.edit().putBoolean(KEY_SILENT_MICRO_VIBE_ENABLED, enabled).apply()
    }

    /**
     * 切り替え時の Toast 通知表示が有効かを取得する（既定: 有効）。
     */
    fun IsToastEnabled(): Boolean {
        return sharedPreferences.getBoolean(KEY_TOAST_ENABLED, true)
    }

    /**
     * 切り替え時の Toast 通知表示設定を保存する。
     */
    fun SetToastEnabled(enabled: Boolean) {
        sharedPreferences.edit().putBoolean(KEY_TOAST_ENABLED, enabled).apply()
    }

    /**
     * ミュート時にメディア音量も連動して 0 にし、解除時に元へ戻す設定を取得する（既定: 無効）。
     */
    fun IsSyncMediaMuteEnabled(): Boolean {
        return sharedPreferences.getBoolean(KEY_SYNC_MEDIA_MUTE_ENABLED, false)
    }

    /**
     * メディア音量連動設定を保存する。
     */
    fun SetSyncMediaMuteEnabled(enabled: Boolean) {
        sharedPreferences.edit().putBoolean(KEY_SYNC_MEDIA_MUTE_ENABLED, enabled).apply()
    }

    /**
     * 起動診断ログを端末へ記録するかを取得する（既定: 無効）。
     */
    fun IsDiagnosticLogEnabled(): Boolean {
        return sharedPreferences.getBoolean(KEY_DIAGNOSTIC_LOG_ENABLED, false)
    }

    /**
     * 起動診断ログの記録有効状態を保存する。
     */
    fun SetDiagnosticLogEnabled(enabled: Boolean) {
        sharedPreferences.edit().putBoolean(KEY_DIAGNOSTIC_LOG_ENABLED, enabled).apply()
    }

    /**
     * ミュート前に退避したメディア音量を取得する（未保存時は NO_SAVED_MEDIA_VOLUME）。
     */
    fun GetSavedMediaVolume(): Int {
        return sharedPreferences.getInt(KEY_SAVED_MEDIA_VOLUME, NO_SAVED_MEDIA_VOLUME)
    }

    /**
     * ミュート前のメディア音量を保存する。
     */
    fun SetSavedMediaVolume(volume: Int) {
        sharedPreferences.edit().putInt(KEY_SAVED_MEDIA_VOLUME, volume).apply()
    }

    /**
     * 退避していたメディア音量を消去する。
     */
    fun ClearSavedMediaVolume() {
        sharedPreferences.edit().remove(KEY_SAVED_MEDIA_VOLUME).apply()
    }

    /**
     * 起動診断ログを先頭（最新順）に追記し、最大件数（15件）を超えた古い記録を削除する。
     */
    fun AppendDiagnosticLog(entry: String) {
        val currentLogs = GetDiagnosticLogs().toMutableList()
        currentLogs.add(0, entry)
        val trimmedLogs = currentLogs.take(MAX_DIAGNOSTIC_LOGS)
        val jsonArray = JSONArray()
        trimmedLogs.forEach { jsonArray.put(it) }
        sharedPreferences.edit().putString(KEY_DIAGNOSTIC_LOGS, jsonArray.toString()).apply()
    }

    /**
     * 保存されている起動診断ログ（新しい順）を取得する。
     */
    fun GetDiagnosticLogs(): List<String> {
        val rawJson = sharedPreferences.getString(KEY_DIAGNOSTIC_LOGS, null) ?: return emptyList()
        return try {
            val jsonArray = JSONArray(rawJson)
            List(jsonArray.length()) { index -> jsonArray.optString(index) }
                .filter { it.isNotEmpty() }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * 保存されている診断ログをすべて消去する。
     */
    fun ClearDiagnosticLogs() {
        sharedPreferences.edit().remove(KEY_DIAGNOSTIC_LOGS).apply()
    }

    companion object {
        private const val PREFS_NAME = "switch_mute_arrows_prefs"
        private const val KEY_CYCLE_PATTERN = "cycle_pattern"
        private const val KEY_VIBRATION_ENABLED = "vibration_enabled"
        private const val KEY_SILENT_MICRO_VIBE_ENABLED = "silent_micro_vibe_enabled"
        private const val KEY_TOAST_ENABLED = "toast_enabled"
        private const val KEY_SYNC_MEDIA_MUTE_ENABLED = "sync_media_mute_enabled"
        private const val KEY_DIAGNOSTIC_LOG_ENABLED = "diagnostic_log_enabled"
        private const val KEY_SAVED_MEDIA_VOLUME = "saved_media_volume"
        private const val KEY_DIAGNOSTIC_LOGS = "diagnostic_logs"
        private const val MAX_DIAGNOSTIC_LOGS = 15
        const val NO_SAVED_MEDIA_VOLUME = -1
    }
}
