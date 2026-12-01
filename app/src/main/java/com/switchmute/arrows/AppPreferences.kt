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
     * イヤホン・Bluetooth等の外部オーディオ接続中はメディア音量連動をスキップするかを取得する（既定: 有効）。
     */
    fun IsSkipMediaMuteOnExternalAudioEnabled(): Boolean {
        return sharedPreferences.getBoolean(KEY_SKIP_MEDIA_MUTE_ON_EXTERNAL_AUDIO, true)
    }

    /**
     * 外部オーディオ接続時のメディア音量連動スキップ設定を保存する。
     */
    fun SetSkipMediaMuteOnExternalAudioEnabled(enabled: Boolean) {
        sharedPreferences.edit().putBoolean(KEY_SKIP_MEDIA_MUTE_ON_EXTERNAL_AUDIO, enabled).apply()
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
     * ミュート前に退避したメディア音量の出力経路を取得する（旧版データや未保存時は null）。
     */
    fun GetSavedMediaOutputRoute(): MediaOutputRoute? {
        val rawValue = sharedPreferences.getString(KEY_SAVED_MEDIA_OUTPUT_ROUTE, null)
        return MediaOutputRoute.FromPrefValue(rawValue)
    }

    /**
     * ミュート前のメディア音量と出力経路を同時に保存する。
     */
    fun SetSavedMediaVolume(volume: Int, outputRoute: MediaOutputRoute) {
        sharedPreferences.edit()
            .putInt(KEY_SAVED_MEDIA_VOLUME, volume)
            .putString(KEY_SAVED_MEDIA_OUTPUT_ROUTE, outputRoute.prefValue)
            .apply()
    }

    /**
     * 退避していたメディア音量と出力経路を消去する。
     */
    fun ClearSavedMediaVolume() {
        sharedPreferences.edit()
            .remove(KEY_SAVED_MEDIA_VOLUME)
            .remove(KEY_SAVED_MEDIA_OUTPUT_ROUTE)
            .apply()
    }

    /**
     * ミュート切替に伴って本アプリが DND を有効化した状態かを返す（解除時に DND を自動 OFF するため）。
     */
    fun WasDndActivatedBySilent(): Boolean {
        return sharedPreferences.getBoolean(KEY_DND_ACTIVATED_BY_SILENT, false)
    }

    /**
     * ミュート切替に伴う DND 有効化フラグを保存する。
     */
    fun SetDndActivatedBySilent(activated: Boolean) {
        sharedPreferences.edit().putBoolean(KEY_DND_ACTIVATED_BY_SILENT, activated).apply()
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
        private const val KEY_SKIP_MEDIA_MUTE_ON_EXTERNAL_AUDIO = "skip_media_mute_on_external_audio"
        private const val KEY_DIAGNOSTIC_LOG_ENABLED = "diagnostic_log_enabled"
        private const val KEY_SAVED_MEDIA_VOLUME = "saved_media_volume"
        private const val KEY_SAVED_MEDIA_OUTPUT_ROUTE = "saved_media_output_route"
        private const val KEY_DND_ACTIVATED_BY_SILENT = "dnd_activated_by_silent"
        private const val KEY_DIAGNOSTIC_LOGS = "diagnostic_logs"
        private const val MAX_DIAGNOSTIC_LOGS = 15
        const val NO_SAVED_MEDIA_VOLUME = -1
    }
}
