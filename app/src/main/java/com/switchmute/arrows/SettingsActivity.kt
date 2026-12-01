package com.switchmute.arrows

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.Button
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

/**
 * SwitchMute の権限設定・動作テスト・カスタマイズ・診断ログ確認画面。
 * ランタイム依存を増やさないため標準 Android View のみで構成する。
 */
class SettingsActivity : Activity() {
    private lateinit var prefs: AppPreferences
    private lateinit var currentModeTextView: TextView
    private lateinit var dndPermissionTextView: TextView
    private lateinit var dndPermissionButton: Button
    private lateinit var notificationPermissionTextView: TextView
    private lateinit var notificationPermissionButton: Button
    private lateinit var batteryOptimizationTextView: TextView
    private lateinit var batteryOptimizationButton: Button
    private lateinit var silentMicroVibeSwitch: Switch
    private lateinit var skipMediaMuteOnExternalAudioSwitch: Switch
    private lateinit var diagnosticLogsTextView: TextView
    private var hasRequestedNotificationPermission = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = AppPreferences(this)

        val rootScrollView = ScrollView(this).apply {
            clipToPadding = false
            isFillViewport = true
        }

        // Android 15 端末の Edge-to-Edge 表示でシステムバーと重ならないよう余白を適用する
        val basePadding = Dp(16)
        rootScrollView.setOnApplyWindowInsetsListener { view, insets ->
            val systemBars = insets.getInsets(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
            )
            view.setPadding(
                basePadding + systemBars.left,
                basePadding + systemBars.top,
                basePadding + systemBars.right,
                basePadding + systemBars.bottom
            )
            insets
        }

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        BuildHeader(container)
        BuildStatusSection(container)
        BuildTestActionSection(container)
        BuildCyclePatternSection(container)
        BuildFeedbackSection(container)
        BuildPipGuideSection(container)
        BuildDiagnosticSection(container)

        rootScrollView.addView(container)
        setContentView(rootScrollView)
    }

    override fun onResume() {
        super.onResume()
        RefreshStatusAndLogs()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQUEST_CODE_POST_NOTIFICATIONS) {
            RefreshStatusAndLogs()
        }
    }

    /**
     * 画面最上部のタイトルおよび概要案内を構築する。
     */
    private fun BuildHeader(parent: LinearLayout) {
        val titleView = TextView(this).apply {
            text = "SwitchMute Arrows 設定"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            setTypeface(typeface, Typeface.BOLD)
        }
        val subtitleView = TextView(this).apply {
            text = "arrows Alpha のアクションキーでマナーモードを切り替えるための設定（v${GetAppVersionName()}）"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            alpha = 0.78f
            setPadding(0, Dp(4), 0, Dp(14))
        }
        parent.addView(titleView)
        parent.addView(subtitleView)
    }

    /**
     * 現在のリンガーモード・DND権限・通知権限（Toast用）の状態カードを構築する。
     */
    private fun BuildStatusSection(parent: LinearLayout) {
        val card = CreateSectionCard(parent, "1. 現在の状態と権限")

        currentModeTextView = TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
            setTypeface(typeface, Typeface.BOLD)
        }
        dndPermissionTextView = TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(0, Dp(6), 0, Dp(6))
        }
        dndPermissionButton = Button(this).apply {
            text = "「通知を鳴らさない」権限設定を開く"
            setOnClickListener { OpenNotificationPolicySettings() }
        }
        notificationPermissionTextView = TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(0, Dp(10), 0, Dp(6))
        }
        notificationPermissionButton = Button(this).apply {
            text = "通知権限を許可する"
            setOnClickListener { HandleNotificationPermissionAction() }
        }
        batteryOptimizationTextView = TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setPadding(0, Dp(10), 0, Dp(6))
        }
        batteryOptimizationButton = Button(this).apply {
            text = "バッテリー最適化を除外（制限なし）にする"
            setOnClickListener { HandleBatteryOptimizationAction() }
        }

        card.addView(currentModeTextView)
        card.addView(dndPermissionTextView)
        card.addView(dndPermissionButton)
        card.addView(notificationPermissionTextView)
        card.addView(notificationPermissionButton)
        card.addView(batteryOptimizationTextView)
        card.addView(batteryOptimizationButton)
    }

    /**
     * アクションキー割り当て前・ADB検証時に単体動作を試せるテストボタン群を構築する。
     */
    private fun BuildTestActionSection(parent: LinearLayout) {
        val card = CreateSectionCard(parent, "2. 動作テスト（即時実行）")

        val noteView = TextView(this).apply {
            text = "ボタンを押すと実際のリンガーモード切り替え・フィードバック・ログ記録を実行します。"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            alpha = 0.8f
            setPadding(0, 0, 0, Dp(8))
        }
        card.addView(noteView)

        val rowOne = CreateButtonRow()
        rowOne.addView(CreateWeightButton("トグル実行") {
            ExecuteTestSwitch { RingerController.ExecuteToggle(this, "TEST_TOGGLE") }
        })
        rowOne.addView(CreateWeightButton("解除（通常）") {
            ExecuteTestSwitch {
                RingerController.ExecuteDirectMode(this, RingerModeType.NORMAL, "TEST_NORMAL")
            }
        })
        card.addView(rowOne)

        val rowTwo = CreateButtonRow()
        rowTwo.addView(CreateWeightButton("通知バイブ") {
            ExecuteTestSwitch {
                RingerController.ExecuteDirectMode(this, RingerModeType.VIBRATE, "TEST_VIBRATE")
            }
        })
        rowTwo.addView(CreateWeightButton("ミュート") {
            ExecuteTestSwitch {
                RingerController.ExecuteDirectMode(this, RingerModeType.SILENT, "TEST_SILENT")
            }
        })
        card.addView(rowTwo)
    }

    /**
     * トグル時の巡回パターン選択 UI を構築する。
     */
    private fun BuildCyclePatternSection(parent: LinearLayout) {
        val card = CreateSectionCard(parent, "3. トグル巡回パターン")
        val selectedPattern = prefs.GetCyclePattern()

        val radioGroup = RadioGroup(this).apply {
            orientation = RadioGroup.VERTICAL
        }

        val patternByRadioId = mutableMapOf<Int, CyclePattern>()
        CyclePattern.entries.forEach { pattern ->
            val radioButton = RadioButton(this).apply {
                id = android.view.View.generateViewId()
                text = pattern.labelJa
                setPadding(Dp(4), Dp(6), Dp(4), Dp(6))
            }
            patternByRadioId[radioButton.id] = pattern
            radioGroup.addView(radioButton)
            if (pattern == selectedPattern) {
                radioGroup.check(radioButton.id)
            }
        }

        radioGroup.setOnCheckedChangeListener { _, checkedId ->
            patternByRadioId[checkedId]?.let { pattern ->
                prefs.SetCyclePattern(pattern)
            }
        }

        card.addView(radioGroup)
    }

    /**
     * バイブ・Toast・メディア音量連動の ON/OFF 設定 UI を構築する。
     */
    private fun BuildFeedbackSection(parent: LinearLayout) {
        val card = CreateSectionCard(parent, "4. 切り替え・連動設定")
        val vibrationEnabled = prefs.IsVibrationEnabled()

        card.addView(
            CreateLabeledSwitch(
                label = "触覚フィードバック（バイブで状態を区別）",
                initialValue = vibrationEnabled
            ) { checked ->
                prefs.SetVibrationEnabled(checked)
                UpdateSilentMicroVibeSwitchState(checked)
            }
        )

        silentMicroVibeSwitch = CreateLabeledSwitch(
            label = "ミュート切替時も極短バイブ（20ms）で通知する",
            initialValue = prefs.IsSilentMicroVibeEnabled()
        ) { checked ->
            prefs.SetSilentMicroVibeEnabled(checked)
        }
        UpdateSilentMicroVibeSwitchState(vibrationEnabled)
        card.addView(silentMicroVibeSwitch)

        card.addView(
            CreateLabeledSwitch(
                label = "画面点灯中の Toast で切り替え後モードを表示する",
                initialValue = prefs.IsToastEnabled()
            ) { checked ->
                prefs.SetToastEnabled(checked)
            }
        )

        val syncMediaMuteEnabled = prefs.IsSyncMediaMuteEnabled()
        card.addView(
            CreateLabeledSwitch(
                label = "ミュート時にメディア音量（動画・ゲーム）も自動で0にし、解除時に戻す",
                initialValue = syncMediaMuteEnabled
            ) { checked ->
                prefs.SetSyncMediaMuteEnabled(checked)
                UpdateSkipMediaMuteSwitchState(checked)
            }
        )

        skipMediaMuteOnExternalAudioSwitch = CreateLabeledSwitch(
            label = "イヤホン・Bluetooth接続中はメディア音量連動をスキップする",
            initialValue = prefs.IsSkipMediaMuteOnExternalAudioEnabled()
        ) { checked ->
            prefs.SetSkipMediaMuteOnExternalAudioEnabled(checked)
        }
        UpdateSkipMediaMuteSwitchState(syncMediaMuteEnabled)
        card.addView(skipMediaMuteOnExternalAudioSwitch)
    }

    /**
     * arrows Alpha で YouTube 等の PiP 自動発動を抑止する ADB 設定案内を構築する。
     */
    private fun BuildPipGuideSection(parent: LinearLayout) {
        val card = CreateSectionCard(parent, "5. YouTube PiP 防止（arrows Alpha 向け ADB 設定）")

        val description = TextView(this).apply {
            text = "arrows Alpha 標準のアクションキー設定では launchFlags=0x10000000 で起動されるため、" +
                "YouTube 再生中に押すと離脱判定となりピクチャーインピクチャーが発動します。\n" +
                "FLAG_ACTIVITY_NO_USER_ACTION を含む launchFlags=0x10040000 へ設定すると抑止できます" +
                "（※OS設定画面でアクションキーを再設定すると上書きされるため、変更時は再実行が必要です）。"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            alpha = 0.85f
            setPadding(0, 0, 0, Dp(8))
        }
        val commandText = TextView(this).apply {
            text = "adb shell 'settings put system tap_app_quick_single \"$ADB_PIP_SAFE_INTENT\"'"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
        }
        card.addView(description)
        card.addView(commandText)
    }

    /**
     * トラブル確認用（ロック画面・消灯中の発火確認等）の起動診断ログ設定・表示欄を構築する。
     */
    private fun BuildDiagnosticSection(parent: LinearLayout) {
        val card = CreateSectionCard(parent, "6. 起動診断ログ（最新15件）")

        card.addView(
            CreateLabeledSwitch(
                label = "起動診断ログを記録する（トラブル確認時のみ ON 推奨）",
                initialValue = prefs.IsDiagnosticLogEnabled()
            ) { checked ->
                prefs.SetDiagnosticLogEnabled(checked)
                RefreshStatusAndLogs()
            }
        )

        val actionRow = CreateButtonRow()
        actionRow.addView(CreateWeightButton("ログ更新") { RefreshStatusAndLogs() })
        actionRow.addView(CreateWeightButton("ログ消去") {
            prefs.ClearDiagnosticLogs()
            RefreshStatusAndLogs()
        })
        card.addView(actionRow)

        diagnosticLogsTextView = TextView(this).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
            setPadding(0, Dp(8), 0, 0)
        }
        card.addView(diagnosticLogsTextView)
    }

    /**
     * テストボタンからの切り替え実行を共通処理する。
     */
    private fun ExecuteTestSwitch(action: () -> RingerController.SwitchResult) {
        val result = action()
        if (result.needsDndPermission) {
            RingerController.ShowReplacingToast(
                context = this,
                message = "先に「通知を鳴らさない」へのアクセス権限を許可してください",
                duration = Toast.LENGTH_LONG
            )
        } else if (!result.success && result.errorMessage != null) {
            RingerController.ShowReplacingToast(
                context = this,
                message = result.errorMessage,
                duration = Toast.LENGTH_SHORT
            )
        }
        RefreshStatusAndLogs()
    }

    /**
     * 現在のリンガーモード・DND権限状態・通知権限状態・診断ログを再読み込みして画面へ反映する。
     */
    private fun RefreshStatusAndLogs() {
        val currentMode = RingerController.GetCurrentMode(this)
        val hasDndPermission = RingerController.HasDndPermission(this)
        val hasNotificationPermission = RingerController.HasNotificationPermission(this)
        val isIgnoringBatteryOpt = RingerController.IsIgnoringBatteryOptimizations(this)

        currentModeTextView.text = "現在のモード: ${currentMode.labelJa}"
        dndPermissionTextView.text = if (hasDndPermission) {
            "DND権限: 許可済み（完全ミュート／解除が可能）"
        } else {
            "DND権限: 未許可（ミュート切替には許可が必要）"
        }
        dndPermissionButton.text = if (hasDndPermission) {
            "DND権限設定を確認する"
        } else {
            "「通知を鳴らさない」権限を設定する"
        }

        notificationPermissionTextView.text = if (hasNotificationPermission) {
            "通知権限（Toast用）: 許可済み"
        } else {
            "通知権限（Toast用）: 未許可（画面点灯時の Toast 抑止を防ぐため許可を推奨）"
        }
        notificationPermissionButton.text = if (hasNotificationPermission) {
            "アプリの通知設定を確認する"
        } else {
            "通知権限を許可する"
        }

        batteryOptimizationTextView.text = if (isIgnoringBatteryOpt) {
            "バッテリー最適化: 除外済み（制限なし・初回遅延を軽減）"
        } else {
            "バッテリー最適化: 有効（放置後の初回反応が鈍くなる場合あり）"
        }
        batteryOptimizationButton.text = if (isIgnoringBatteryOpt) {
            "バッテリー最適化設定を確認する"
        } else {
            "バッテリー最適化を除外（制限なし）にする"
        }

        val logs = prefs.GetDiagnosticLogs()
        diagnosticLogsTextView.text = if (logs.isEmpty()) {
            if (prefs.IsDiagnosticLogEnabled()) {
                "（まだ記録がありません。上のテストボタンまたはアクションキーから起動してください）"
            } else {
                "（診断ログ記録は OFF です。通常運用時は書き込み負荷を抑えるため停止しています）"
            }
        } else {
            logs.joinToString(separator = "\n\n")
        }
    }

    /**
     * 通知権限が未付与の場合はダイアログで要求し、既に試行済みまたは設定オフの場合はアプリ通知設定を開く。
     */
    private fun HandleNotificationPermissionAction() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val runtimeGranted = checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
            if (!runtimeGranted && !hasRequestedNotificationPermission) {
                hasRequestedNotificationPermission = true
                requestPermissions(
                    arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                    REQUEST_CODE_POST_NOTIFICATIONS
                )
                return
            }
        }
        OpenAppNotificationSettings()
    }

    /**
     * バッテリー最適化除外（「制限なし」）ダイアログ、またはアプリ別の最適化設定画面を開く。
     */
    private fun HandleBatteryOptimizationAction() {
        if (!RingerController.IsIgnoringBatteryOptimizations(this)) {
            val requestIntent = Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:$packageName")
            )
            try {
                startActivity(requestIntent)
                return
            } catch (_: Exception) {
                // 直接ダイアログを開けない端末では最適化設定一覧へフォールバックする
            }
        }
        StartSettingsScreen(
            intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS),
            fallbackMessage = "バッテリー設定画面を開けませんでした。設定＞アプリ＞SwitchMute＞バッテリー から「制限なし」を選択してください。"
        )
    }

    /**
     * Android の「通知を鳴らさない」アクセス権限画面を開く。
     */
    private fun OpenNotificationPolicySettings() {
        StartSettingsScreen(
            intent = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS),
            fallbackMessage = "権限設定画面を開けませんでした。設定＞アプリ＞特別なアプリアクセスから設定してください。"
        )
    }

    /**
     * 本アプリの通知設定画面を開く。
     */
    private fun OpenAppNotificationSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        }
        StartSettingsScreen(
            intent = intent,
            fallbackMessage = "通知設定画面を開けませんでした。設定＞アプリ＞SwitchMute＞通知 から設定してください。"
        )
    }

    /**
     * 指定した設定インテントを安全に起動する共通ヘルパー。
     */
    private fun StartSettingsScreen(intent: Intent, fallbackMessage: String) {
        try {
            startActivity(intent)
        } catch (_: Exception) {
            RingerController.ShowReplacingToast(this, fallbackMessage, Toast.LENGTH_LONG)
        }
    }

    /**
     * ライト/ダーク双方で視認できるセクションカード枠を生成する。
     */
    private fun CreateSectionCard(parent: LinearLayout, titleText: String): LinearLayout {
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val padding = Dp(14)
            setPadding(padding, padding, padding, padding)
            background = GradientDrawable().apply {
                cornerRadius = Dp(12).toFloat()
                setColor(0x14888888)
                setStroke(Dp(1), 0x33888888)
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = Dp(12)
            }
        }

        val titleView = TextView(this).apply {
            text = titleText
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, 0, 0, Dp(8))
        }
        card.addView(titleView)
        parent.addView(card)
        return card
    }

    /**
     * 横並び2ボタン用の行レイアウトを生成する。
     */
    private fun CreateButtonRow(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = Dp(6)
            }
        }
    }

    /**
     * 均等幅で配置するボタンを生成する。
     */
    private fun CreateWeightButton(label: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            layoutParams = LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            ).apply {
                marginEnd = Dp(4)
            }
            setOnClickListener { onClick() }
        }
    }

    /**
     * ラベル付き Switch 行を生成する。初期値を先に設定し、余分なコールバック発火を防ぐ。
     */
    private fun CreateLabeledSwitch(
        label: String,
        initialValue: Boolean,
        onChanged: (Boolean) -> Unit
    ): Switch {
        return Switch(this).apply {
            text = label
            isChecked = initialValue
            setPadding(0, Dp(6), 0, Dp(6))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setOnCheckedChangeListener { _, isChecked -> onChanged(isChecked) }
        }
    }

    /**
     * 親の触覚フィードバック設定に応じてミュート時極短バイブスイッチの操作可否を切り替える。
     */
    private fun UpdateSilentMicroVibeSwitchState(enabled: Boolean) {
        silentMicroVibeSwitch.isEnabled = enabled
        silentMicroVibeSwitch.alpha = if (enabled) 1.0f else 0.5f
    }

    /**
     * 親のメディア音量連動設定に応じて外部オーディオスキップスイッチの操作可否を切り替える。
     */
    private fun UpdateSkipMediaMuteSwitchState(enabled: Boolean) {
        skipMediaMuteOnExternalAudioSwitch.isEnabled = enabled
        skipMediaMuteOnExternalAudioSwitch.alpha = if (enabled) 1.0f else 0.5f
    }

    /**
     * パッケージ情報から現在のアプリバージョン名を取得する。
     */
    private fun GetAppVersionName(): String {
        return try {
            val packageInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                packageManager.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(packageName, 0)
            }
            packageInfo.versionName ?: "1.0.0"
        } catch (_: Exception) {
            "1.0.0"
        }
    }

    /**
     * dp 値をピクセル値へ変換する。
     */
    private fun Dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    companion object {
        private const val REQUEST_CODE_POST_NOTIFICATIONS = 1001
        private const val ADB_PIP_SAFE_INTENT =
            "intent:#Intent;action=android.intent.action.MAIN;category=android.intent.category.LAUNCHER;" +
                "launchFlags=0x10040000;package=com.switchmute.arrows;" +
                "component=com.switchmute.arrows/.ToggleActivity;i.extra_user_id=0;end"
    }
}
