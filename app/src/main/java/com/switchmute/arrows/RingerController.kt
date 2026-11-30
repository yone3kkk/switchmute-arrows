package com.switchmute.arrows

import android.Manifest
import android.app.KeyguardManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.os.PowerManager
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import android.util.Log
import android.widget.Toast
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/**
 * マナーモード切り替え・DND権限判定・触覚フィードバック・診断ログ記録を一括制御するコントローラ。
 */
object RingerController {
    const val TAG = "SwitchMuteArrows"
    private val LOG_TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm:ss.SSS")
    private var currentToast: Toast? = null

    /**
     * リンガーモード適用時の実モードと診断メモを表す内部結果。
     */
    private data class ApplyRingerOutcome(
        val actualMode: RingerModeType,
        val note: String
    )

    /**
     * 切り替え実行結果を表すデータクラス。
     */
    data class SwitchResult(
        val success: Boolean,
        val needsDndPermission: Boolean,
        val previousMode: RingerModeType,
        val newMode: RingerModeType,
        val errorMessage: String? = null
    )

    /**
     * DND（通知を鳴らさない）アクセス権限が付与されているかを返す。
     */
    fun HasDndPermission(context: Context): Boolean {
        val notificationManager = context.getSystemService(NotificationManager::class.java)
        return notificationManager?.isNotificationPolicyAccessGranted == true
    }

    /**
     * 画面点灯中の Toast 抑止を防ぐための通知権限およびアプリ通知設定が有効かを返す。
     */
    fun HasNotificationPermission(context: Context): Boolean {
        val notificationManager = context.getSystemService(NotificationManager::class.java)
        val notificationsEnabled = notificationManager?.areNotificationsEnabled() ?: true
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED && notificationsEnabled
        } else {
            notificationsEnabled
        }
    }

    /**
     * バッテリー最適化の対象外（「制限なし」）になっているかを返す。
     */
    fun IsIgnoringBatteryOptimizations(context: Context): Boolean {
        val powerManager = context.getSystemService(PowerManager::class.java)
        return powerManager?.isIgnoringBatteryOptimizations(context.packageName) == true
    }

    /**
     * 端末の現在のリンガーモードを取得する。
     */
    fun GetCurrentMode(context: Context): RingerModeType {
        val audioManager = context.getSystemService(AudioManager::class.java)
        val rawMode = audioManager?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL
        return RingerModeType.FromAudioManagerMode(rawMode)
    }

    /**
     * 現在の設定パターンに基づいてリンガーモードをトグル切り替えする。
     */
    fun ExecuteToggle(context: Context, triggerLabel: String): SwitchResult {
        val prefs = AppPreferences(context)
        val currentMode = GetCurrentMode(context)
        val targetMode = ModeCycleLogic.ResolveNextMode(currentMode, prefs.GetCyclePattern())
        return ApplyMode(context, currentMode, targetMode, triggerLabel, prefs)
    }

    /**
     * 指定したリンガーモードへ直接切り替える。
     */
    fun ExecuteDirectMode(
        context: Context,
        targetMode: RingerModeType,
        triggerLabel: String
    ): SwitchResult {
        val prefs = AppPreferences(context)
        val currentMode = GetCurrentMode(context)
        return ApplyMode(context, currentMode, targetMode, triggerLabel, prefs)
    }

    /**
     * 無画面アクティビティからの実行結果に応じて、権限案内画面起動やエラーToast通知を行う共通処理。
     */
    fun HandleNoDisplayActivityResult(context: Context, result: SwitchResult) {
        if (result.needsDndPermission) {
            ShowReplacingToast(
                context = context,
                message = context.getString(R.string.dnd_permission_required_toast),
                duration = Toast.LENGTH_LONG
            )
            val settingsIntent = Intent(context, SettingsActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            context.startActivity(settingsIntent)
        } else if (!result.success) {
            ShowReplacingToast(
                context = context,
                message = context.getString(R.string.switch_failed_toast),
                duration = Toast.LENGTH_SHORT
            )
        }
    }

    /**
     * 連続押下時に古い Toast の待ち行列を残さず即座に表示を差し替える。
     */
    fun ShowReplacingToast(
        context: Context,
        message: String,
        duration: Int = Toast.LENGTH_SHORT
    ) {
        currentToast?.cancel()
        val nextToast = Toast.makeText(context.applicationContext, message, duration)
        currentToast = nextToast
        nextToast.show()
    }

    /**
     * 実際のリンガーモード適用・フィードバック実行・診断ログ記録を行う内部処理。
     */
    private fun ApplyMode(
        context: Context,
        previousMode: RingerModeType,
        targetMode: RingerModeType,
        triggerLabel: String,
        prefs: AppPreferences
    ): SwitchResult {
        val diagnosticLogEnabled = prefs.IsDiagnosticLogEnabled()
        // ミュートへの切替またはミュートからの解除では DND ポリシーアクセス権限が必要になる
        val touchesSilentMode =
            targetMode == RingerModeType.SILENT || previousMode == RingerModeType.SILENT
        val isLocked = if (diagnosticLogEnabled) {
            context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked ?: false
        } else {
            false
        }
        val isScreenOn = if (diagnosticLogEnabled || prefs.IsToastEnabled()) {
            context.getSystemService(PowerManager::class.java)?.isInteractive ?: false
        } else {
            false
        }
        val needsNotificationManager = diagnosticLogEnabled || touchesSilentMode
        val notificationManager = if (needsNotificationManager) {
            context.getSystemService(NotificationManager::class.java)
        } else {
            null
        }
        val audioManager = context.getSystemService(AudioManager::class.java)

        val hasDndPermission = if (needsNotificationManager) {
            notificationManager?.isNotificationPolicyAccessGranted == true
        } else {
            false
        }
        val needsDndFilterBefore = diagnosticLogEnabled || targetMode == RingerModeType.SILENT
        val dndFilterBefore = if (needsDndFilterBefore) {
            notificationManager?.currentInterruptionFilter ?: -1
        } else {
            -1
        }

        if (touchesSilentMode && !hasDndPermission) {
            val message = "DND権限未付与のため ${targetMode.name} への切替を中断"
            RecordFailureDiagnostic(
                diagnosticLogEnabled = diagnosticLogEnabled,
                prefs = prefs,
                triggerLabel = triggerLabel,
                previousMode = previousMode,
                targetMode = targetMode,
                isLocked = isLocked,
                isScreenOn = isScreenOn,
                hasDndPermission = false,
                dndFilterBefore = dndFilterBefore,
                message = message
            )
            return SwitchResult(
                success = false,
                needsDndPermission = true,
                previousMode = previousMode,
                newMode = previousMode,
                errorMessage = message
            )
        }

        if (audioManager == null) {
            val message = "AudioManager が取得できません"
            RecordFailureDiagnostic(
                diagnosticLogEnabled = diagnosticLogEnabled,
                prefs = prefs,
                triggerLabel = triggerLabel,
                previousMode = previousMode,
                targetMode = targetMode,
                isLocked = isLocked,
                isScreenOn = isScreenOn,
                hasDndPermission = hasDndPermission,
                dndFilterBefore = dndFilterBefore,
                message = message
            )
            return SwitchResult(
                success = false,
                needsDndPermission = false,
                previousMode = previousMode,
                newMode = previousMode,
                errorMessage = message
            )
        }

        return try {
            val outcome = SetRingerModeSafely(
                context = context,
                audioManager = audioManager,
                notificationManager = notificationManager,
                previousMode = previousMode,
                targetMode = targetMode,
                dndFilterBefore = dndFilterBefore
            )
            val actualMode = outcome.actualMode
            val succeeded = actualMode == targetMode

            // 切替成功直後に触覚バイブと Toast を先行実行し、体感応答を前倒しする
            if (succeeded) {
                ProvideFeedback(context, actualMode, prefs, isScreenOn)
            }

            val mediaNote = if (succeeded) {
                SyncMediaVolumeIfEnabled(audioManager, actualMode, prefs)
            } else {
                ""
            }

            if (diagnosticLogEnabled) {
                val dndFilterAfter = notificationManager?.currentInterruptionFilter ?: -1
                val noteText = listOfNotNull(
                    if (succeeded) outcome.note else "setRingerMode後に期待モードと不一致 (${outcome.note})",
                    mediaNote.takeIf { it.isNotEmpty() }
                ).joinToString(", ")

                RecordDiagnostic(
                    prefs = prefs,
                    triggerLabel = triggerLabel,
                    previousMode = previousMode,
                    actualMode = actualMode,
                    targetMode = targetMode,
                    success = succeeded,
                    isLocked = isLocked,
                    isScreenOn = isScreenOn,
                    hasDndPermission = hasDndPermission,
                    dndFilterBefore = dndFilterBefore,
                    dndFilterAfter = dndFilterAfter,
                    note = noteText
                )
            } else if (!succeeded) {
                Log.w(
                    TAG,
                    "$triggerLabel: モード変更不一致 (${previousMode.name}->${actualMode.name}, target=${targetMode.name})"
                )
            }

            SwitchResult(
                success = succeeded,
                needsDndPermission = false,
                previousMode = previousMode,
                newMode = actualMode,
                errorMessage = if (succeeded) null else "モード変更が端末側で反映されませんでした"
            )
        } catch (e: SecurityException) {
            val message = "SecurityException: ${e.message ?: "権限不足"}"
            RecordFailureDiagnostic(
                diagnosticLogEnabled = diagnosticLogEnabled,
                prefs = prefs,
                triggerLabel = triggerLabel,
                previousMode = previousMode,
                targetMode = targetMode,
                isLocked = isLocked,
                isScreenOn = isScreenOn,
                hasDndPermission = hasDndPermission,
                dndFilterBefore = dndFilterBefore,
                message = message
            )
            SwitchResult(
                success = false,
                needsDndPermission = true,
                previousMode = previousMode,
                newMode = previousMode,
                errorMessage = message
            )
        } catch (e: Exception) {
            val message = "${e.javaClass.simpleName}: ${e.message ?: "不明なエラー"}"
            RecordFailureDiagnostic(
                diagnosticLogEnabled = diagnosticLogEnabled,
                prefs = prefs,
                triggerLabel = triggerLabel,
                previousMode = previousMode,
                targetMode = targetMode,
                isLocked = isLocked,
                isScreenOn = isScreenOn,
                hasDndPermission = hasDndPermission,
                dndFilterBefore = dndFilterBefore,
                message = message
            )
            SwitchResult(
                success = false,
                needsDndPermission = false,
                previousMode = previousMode,
                newMode = previousMode,
                errorMessage = message
            )
        }
    }

    /**
     * 失敗・中断時の診断ログ記録（有効時のみ）または Logcat 警告出力を行う。
     */
    private fun RecordFailureDiagnostic(
        diagnosticLogEnabled: Boolean,
        prefs: AppPreferences,
        triggerLabel: String,
        previousMode: RingerModeType,
        targetMode: RingerModeType,
        isLocked: Boolean,
        isScreenOn: Boolean,
        hasDndPermission: Boolean,
        dndFilterBefore: Int,
        message: String
    ) {
        if (diagnosticLogEnabled) {
            RecordDiagnostic(
                prefs = prefs,
                triggerLabel = triggerLabel,
                previousMode = previousMode,
                actualMode = previousMode,
                targetMode = targetMode,
                success = false,
                isLocked = isLocked,
                isScreenOn = isScreenOn,
                hasDndPermission = hasDndPermission,
                dndFilterBefore = dndFilterBefore,
                dndFilterAfter = dndFilterBefore,
                note = message
            )
        } else {
            Log.w(TAG, "$triggerLabel: $message")
        }
    }

    /**
     * AOSP ZenModeHelper の仕様（バイブからの SILENT 切替で DND が有効化される挙動）を回避しつつ
     * リンガーモードを安全に適用し、確定した実モードと補足メモを返す。
     */
    private fun SetRingerModeSafely(
        context: Context,
        audioManager: AudioManager,
        notificationManager: NotificationManager?,
        previousMode: RingerModeType,
        targetMode: RingerModeType,
        dndFilterBefore: Int
    ): ApplyRingerOutcome {
        if (targetMode != RingerModeType.SILENT) {
            audioManager.ringerMode = targetMode.audioManagerMode
            return ApplyRingerOutcome(actualMode = GetCurrentMode(context), note = "OK")
        }

        val wasZenOff = dndFilterBefore == NotificationManager.INTERRUPTION_FILTER_ALL
        // 直前がバイブの場合、ZenModeHelper 側の isVibrate 判定を解除するため一度 NORMAL を経由する
        if (previousMode == RingerModeType.VIBRATE) {
            audioManager.ringerMode = AudioManager.RINGER_MODE_NORMAL
        }
        audioManager.ringerMode = AudioManager.RINGER_MODE_SILENT

        // 元々 DND オフだった場合は強制有効化された DND フィルタを解除して純粋ミュートに戻す
        if (wasZenOff && notificationManager != null) {
            notificationManager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        }

        val actualAfterSilent = GetCurrentMode(context)
        // 万一 DND 解除によって SILENT から戻った場合のみ従来の DND 連動 SILENT へフォールバックする
        if (actualAfterSilent != RingerModeType.SILENT) {
            audioManager.ringerMode = AudioManager.RINGER_MODE_SILENT
            return ApplyRingerOutcome(
                actualMode = GetCurrentMode(context),
                note = "fallback: DND連動SILENT"
            )
        }
        return ApplyRingerOutcome(actualMode = actualAfterSilent, note = "OK")
    }

    /**
     * 設定が有効な場合のみ、ミュート突入時にメディア音量を 0 へ落とし、解除時に元の音量へ戻す。
     */
    private fun SyncMediaVolumeIfEnabled(
        audioManager: AudioManager,
        targetMode: RingerModeType,
        prefs: AppPreferences
    ): String {
        if (!prefs.IsSyncMediaMuteEnabled()) {
            return ""
        }

        val currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val savedVolume = prefs.GetSavedMediaVolume()

        return when (
            val action = MediaVolumeSyncLogic.ResolveAction(
                targetMode = targetMode,
                currentMediaVolume = currentVolume,
                savedMediaVolume = savedVolume,
                maxMediaVolume = maxVolume
            )
        ) {
            is MediaVolumeAction.MuteAndSave -> {
                prefs.SetSavedMediaVolume(action.volumeToSave)
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
                "media=${action.volumeToSave}->0"
            }
            is MediaVolumeAction.RestoreAndClear -> {
                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, action.volumeToRestore, 0)
                prefs.ClearSavedMediaVolume()
                "media=0->${action.volumeToRestore}"
            }
            MediaVolumeAction.ClearSavedOnly -> {
                prefs.ClearSavedMediaVolume()
                "media=manual($currentVolume)"
            }
            MediaVolumeAction.NoOp -> ""
        }
    }

    /**
     * 切り替え完了時の触覚フィードバックおよび画面点灯時の Toast 通知を実行する。
     */
    private fun ProvideFeedback(
        context: Context,
        newMode: RingerModeType,
        prefs: AppPreferences,
        isScreenOn: Boolean
    ) {
        if (prefs.IsVibrationEnabled()) {
            val pattern = when (newMode) {
                RingerModeType.NORMAL -> longArrayOf(0L, 35L, 60L, 35L)
                RingerModeType.VIBRATE -> longArrayOf(0L, 110L)
                RingerModeType.SILENT -> {
                    if (prefs.IsSilentMicroVibeEnabled()) longArrayOf(0L, 20L) else null
                }
            }

            if (pattern != null) {
                val vibratorManager = context.getSystemService(VibratorManager::class.java)
                val vibrator = vibratorManager?.defaultVibrator
                if (vibrator != null && vibrator.hasVibrator()) {
                    val effect = VibrationEffect.createWaveform(pattern, -1)
                    // ミュート切替直後でも操作フィードバック振動が抑制されないよう USAGE_HARDWARE_FEEDBACK を明示する
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val attributes = VibrationAttributes.Builder()
                            .setUsage(VibrationAttributes.USAGE_HARDWARE_FEEDBACK)
                            .build()
                        vibrator.vibrate(effect, attributes)
                    } else {
                        vibrator.vibrate(effect)
                    }
                }
            }
        }

        // 画面消灯中の無駄な Toast 抑止を避けるため、画面点灯時のみ差し替え表示する
        if (prefs.IsToastEnabled() && isScreenOn) {
            ShowReplacingToast(context, newMode.labelJa, Toast.LENGTH_SHORT)
        }
    }

    /**
     * Logcat と SharedPreferences 診断ログの双方へ動作トレースを出力する。
     */
    private fun RecordDiagnostic(
        prefs: AppPreferences,
        triggerLabel: String,
        previousMode: RingerModeType,
        actualMode: RingerModeType,
        targetMode: RingerModeType,
        success: Boolean,
        isLocked: Boolean,
        isScreenOn: Boolean,
        hasDndPermission: Boolean,
        dndFilterBefore: Int,
        dndFilterAfter: Int,
        note: String
    ) {
        val timestamp = LocalTime.now().format(LOG_TIME_FORMATTER)
        val entry =
            "[$timestamp] $triggerLabel: ${previousMode.name}->${actualMode.name} " +
                "(target=${targetMode.name}, ok=$success, lock=$isLocked, " +
                "screenOn=$isScreenOn, dndPerm=$hasDndPermission, " +
                "dnd=$dndFilterBefore->$dndFilterAfter) | $note"

        if (success) {
            Log.i(TAG, entry)
        } else {
            Log.w(TAG, entry)
        }
        prefs.AppendDiagnosticLog(entry)
    }
}
