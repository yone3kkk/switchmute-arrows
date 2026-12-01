# SwitchMute Arrows 仕様書

## 1. 概要・背景・ゴール

### 1.1 背景
FCNT 製スマートフォン **arrows Alpha（M08 / Android 15）** の本体左側面には物理ボタン「**アクションキー**」（ハードウェア上は `KEY_ASSISTANT` / 管理パッケージ `com.motorola.mykey`）が搭載されており、「1回押し」「2回押し」「長押し」に対して任意のアプリや AI 機能を割り当てられる。

一方で、iPhone のアクションボタンのような **「マナーモード（通知バイブ / ミュート / ミュート解除）の直接切り替え」** は標準プリセットとして用意されていない。

### 1.2 ゴール
「アクションキーを押すだけで、画面遷移や常駐アプリなしで **通知バイブ / ミュート / ミュート解除** を切り替えられるようにする」ため、**アプローチ1（起動した瞬間にモードを切り替えて即終了する超軽量アプリ）** として構築・実機最適化する。

### 1.3 設計方針
- **ランタイム依存ゼロ・極小構成**: AndroidX や外部ライブラリを一切使わず純粋な Android SDK のみで構成し、APK サイズとコールドスタート遅延を最小限にする。
- **常駐サービス不要**: バックグラウンドサービスを持たず、バッテリー消費をほぼゼロにする。
- **実機仕様への最適化**: Android 15 の `ZenModeHelper` / `MODES_API` / `NotificationService` 制約、および arrows Alpha の `MyKeyTriggerService` 起動フラグ挙動に適合させる。

---

## 2. 機能要件

### 2.1 トグル起動（1ボタン巡回方式）
- ランチャー名: **`SwitchMute`**（エントリ: `ToggleActivity`）
- 起動すると UI を表示せず、現在のリンガーモード（`AudioManager.ringerMode`）を参照し、設定された巡回パターンに従って次のモードへ即座に切り替え、履歴を残さず終了する。
- 選択可能な巡回パターン（`CyclePattern`）:
  1. **通常 → バイブ → ミュート（3段階）**（既定値）
  2. **通常 → ミュート → バイブ（3段階・逆順）**
  3. **通常 ↔ バイブ（2段階）**
  4. **バイブ ↔ ミュート（2段階）**
  5. **通常 ↔ ミュート（2段階）**

### 2.2 設定・テスト・診断ログ画面
- ランチャー名: **`SwitchMute 設定`**（エントリ: `SettingsActivity`）
- 提供機能:
  1. **現在の状態と権限表示**: 現在のリンガーモード、DND（「通知を鳴らさない」）アクセス権限、Toast 抑止防止用の通知権限（`POST_NOTIFICATIONS`）、バッテリー最適化除外状態（「制限なし」）の確認および設定・許可導線。
  2. **動作テスト（即時実行）**: 画面上から「トグル / 解除（通常） / 通知バイブ / ミュート」を単体テスト可能。
  3. **トグル巡回パターン選択**: ラジオボタンで 5 パターン（3段階正順／3段階逆順／各種2段階）から選択。
  4. **切り替え・連動設定**:
     - 触覚フィードバック ON/OFF（既定 ON）
     - ミュート切替時の極短バイブ `[0, 20]` ms ON/OFF（既定 OFF）
     - 画面点灯中の Toast 表示 ON/OFF（既定 ON）
     - ミュート時のメディア音量（動画・ゲーム）連動ミュート＆解除時復元 ON/OFF（既定 OFF）
     - イヤホン・Bluetooth 接続中はメディア音量連動をスキップする ON/OFF（既定 ON）
  5. **YouTube PiP 防止案内**: `tap_app_quick_single` に `FLAG_ACTIVITY_NO_USER_ACTION`（`launchFlags=0x10040000`）を設定するための ADB コマンド案内（シェル分割防止のシングルクォート付き）。
  6. **起動診断ログ（最新15件・既定 OFF）**: 記録 ON/OFF スイッチでトラブル確認時のみ有効化でき、通常運用時のストレージ書き込みをゼロに抑制。ON 時はトリガー種別、切替前後のモード、成否、画面ロック状態（`isKeyguardLocked`）、画面点灯状態（`isInteractive`）、DND 権限・フィルタ変化、メディア音量連動結果を時系列表示。

### 2.3 切り替えフィードバック仕様
画面を見ずにポケットや机の上で押したとき、現在の状態を判別できるようにする。

| 切替後のモード | 触覚フィードバック（既定ON） | Toast（画面点灯時かつ既定ON） |
| :--- | :--- | :--- |
| **通常（音あり）** | 短い2回振動（`[0, 35, 60, 35]` ms） | `通常（音あり）` |
| **通知バイブ** | しっかり1回振動（`[0, 110]` ms） | `通知バイブ` |
| **ミュート（完全消音）** | 既定は振動なし（設定ON時のみ極短 `[0, 20]` ms） | `ミュート（完全消音）` |

- **振動制御**: Android 13（API 33）以降では `VibrationAttributes.USAGE_HARDWARE_FEEDBACK` を指定し、`VIBRATE` や `SILENT` 直後でも OS に振動が抑制されないようにしている。
- **Toast 即時更新**: 連続押下時に古い Toast が待ち行列に残って切り替え表示が遅れないよう、`currentToast?.cancel()` 後に新規 `Toast` を生成して表示する。また、画面消灯中（`!isScreenOn`）は Toast を発行しない。

### 2.4 メディア音量連動仕様（オプション）
- `MediaVolumeSyncLogic` および `MediaOutputRoute`（`SPEAKER` / `EXTERNAL_AUDIO`）により、以下の方針で `AudioManager.STREAM_MUSIC` を制御する。
  - **外部オーディオ接続判定**: `AudioManager.getDevices(GET_DEVICES_OUTPUTS)` で有線ヘッドセット/ヘッドホン、USB ヘッドセット、Bluetooth A2DP / SCO、BLE Headset、Hearing Aid が接続されている場合は `EXTERNAL_AUDIO` と判定する。
  - **ミュート（`SILENT`）へ切り替えるとき**:
    - 「イヤホン・Bluetooth 接続中はメディア音量連動をスキップ」が ON かつ `EXTERNAL_AUDIO` の場合は音量を変更せずスキップする。
    - それ以外で現在のメディア音量が `1` 以上なら、音量と当時の出力経路（`SPEAKER` / `EXTERNAL_AUDIO`）を同時保存して `0` に下げる（既に `0` なら保存値を上書きしない）。
  - **ミュート以外（`NORMAL` / `VIBRATE`）へ切り替えるとき**:
    - 退避時の出力経路と現在の出力経路が異なる場合（例：スピーカーでミュート後にイヤホン接続して解除、またはその逆）、および出力経路未記録の旧版データで外部オーディオ接続中かつスキップ ON の場合は、誤復元（爆音事故）を防ぐため音量を変更せず保存値のみ消去する。
    - 同一出力経路かつ保存音量が存在し、現在のメディア音量がまだ `0` の場合のみ元の音量（`0..maxVolume` でクランプ）へ復元して保存値をクリアする。ユーザーが手動で音量を上げ済み（`currentVolume > 0`）の場合は上書きせず保存値のみクリアする。

---

## 3. 技術設計

### 3.1 パッケージ・ビルド構成
- `applicationId` / `namespace`: `com.switchmute.arrows`
- `versionCode`: `2` / `versionName`: `1.1.0`
- `minSdk`: `31`（Android 12）
- `compileSdk`: `35`（Android 15）
- `targetSdk`: **`34`（Android 14）**
  - ※Android 15（`targetSdk = 35`）では `MODES_API` の制限により `NotificationManager.setInterruptionFilter()` が暗黙の `AutomaticZenRule` 操作へリダイレクトされ、`AudioManager.setRingerMode(RINGER_MODE_SILENT)` が生成したグローバル `manualRule` を解除できなくなるため、`targetSdk = 34` を採用している。
- 署名・圧縮構成: プロジェクトルートに `keystore.properties` がある場合は `signingConfigs.release` を適用し、R8 難読化・リソース圧縮（`isMinifyEnabled = true`, `isShrinkResources = true`）を有効にした署名付き `release` APK（`62,312 bytes` / 約 61 KB）を生成する。
- 言語・ビルド: Kotlin `2.1.20` / AGP `8.9.1` / Gradle `8.11.1` / JDK 17

### 3.2 ファイル構成
- `app/src/main/AndroidManifest.xml`: 権限（`ACCESS_NOTIFICATION_POLICY`, `VIBRATE`, `POST_NOTIFICATIONS`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`）および `ToggleActivity`, `SettingsActivity` の定義
- `app/src/main/java/com/switchmute/arrows/`:
  - `RingerModeType.kt`: モード定義（`RingerModeType`）および 5 種類の巡回パターン定義（`CyclePattern`）
  - `ModeCycleLogic.kt`: 次モード計算の純粋関数
  - `MediaVolumeSyncLogic.kt`: メディア音量連動および出力経路保護判定の純粋関数
  - `AppPreferences.kt`: `SharedPreferences` による設定値・退避メディア音量/出力経路・DND 有効化フラグ・診断ログ（JSON配列・最大15件）永続化
  - `RingerController.kt`: Android 15/16 対応のミュート切替、DND/通知権限チェック、出力経路判定、メディア音量連動、触覚フィードバック、即時差し替え Toast、Logcat/診断ログ記録
  - `ToggleActivity.kt`: トグル用透明即時終了 Activity
  - `SettingsActivity.kt`: 純粋 Android View による設定・テスト・権限管理・診断ログ画面
- `app/src/test/java/com/switchmute/arrows/`:
  - `ModeCycleLogicTest.kt`: 巡回ロジックの JUnit4 テスト（6件）
  - `MediaVolumeSyncLogicTest.kt`: メディア音量連動・出力経路保護ロジックの JUnit4 テスト（12件）

### 3.3 AndroidManifest 設計と透明即時終了規約
`ToggleActivity` には以下の属性を付与し、前面アプリや最近使ったアプリ一覧を汚さず、画面消灯中も無点灯で実行できるようにする。

- `android:theme="@style/Theme.SwitchMute.NoDisplay"`（`@android:style/Theme.NoDisplay` 継承 + `windowAnimationStyle=@null`）
- `android:excludeFromRecents="true"`
- `android:launchMode="singleInstance"`
- `android:taskAffinity=""`
- `android:showWhenLocked="true"`
- `android:turnScreenOn="false"`

> **重要規約**: `Theme.NoDisplay` を適用した Activity は、`onCreate()` が返るまでに必ず `finish()` 系メソッドを呼ばないと `IllegalStateException` が発生する。そのため必ず `try { ... } finally { finishAndRemoveTask() }` で保護し、Toast 呼び出しは `finishAndRemoveTask()` より前に実行する（確実に自己終了するため `android:noHistory="true"` は不要であり、OS 内部 `mNoHistoryActivities` への履歴残存を避けるため付与しない）。

### 3.4 実機固有の仕様と対策（arrows Alpha / Android 15・16）
1. **AOSP `ZenModeHelper` 対策（Android 15 以前の純粋ミュートと Android 16 以降の DND 連動ミュート）**
   - **Android 15（API 35）以前**: `VIBRATE` 状態から直接 `AudioManager.setRingerMode(RINGER_MODE_SILENT)` を呼ぶと、AOSP 内部で `ringerModeInternal` が `VIBRATE` のまま `ZEN_MODE_IMPORTANT_INTERRUPTIONS`（DND）が有効化される。対策として `SetRingerModeSafely` 内で `VIBRATE -> NORMAL -> SILENT` を経由し、直後に `setInterruptionFilter(INTERRUPTION_FILTER_ALL)` を呼ぶことで **DND オフのままの純粋ミュート（`internal=SILENT`, `external=SILENT`, `ZEN_MODE_OFF`）** を実現している。
   - **Android 16（API 36）以降**: `RINGER_MODE_SILENT` 設定時に `ZenModeHelper` が `manualRule`（`ZEN_MODE_IMPORTANT_INTERRUPTIONS`）を `STATE_TRUE` として有効化し、直後に `setInterruptionFilter(INTERRUPTION_FILTER_ALL)` を呼ぶと数 10ms 後に非同期で **`silent -> normal` へ強制差し戻し** する挙動になる。そのため `Build.VERSION.SDK_INT >= 36` では `setInterruptionFilter(INTERRUPTION_FILTER_ALL)` を呼ばず **DND 連動ミュート** を維持し、`SILENT` 突入時に本アプリが DND を有効化した事実を `AppPreferences` に記録したうえで、`NORMAL` / `VIBRATE` へ戻す際に確実に DND を自動 OFF（`INTERRUPTION_FILTER_ALL`）へ戻す。
2. **YouTube PiP 誤発動の防止（`FLAG_ACTIVITY_NO_USER_ACTION`）**
   - arrows Alpha の `MyKeyTriggerService` は `settings system tap_app_quick_single` に `launchFlags=0x10000000`（`FLAG_ACTIVITY_NEW_TASK` のみ）でインテントを保存するため、他アプリ上で起動すると AOSP `ActivityStarter` が `mUserLeaving = true` と判定し、YouTube の `onUserLeaveHint()` → PiP 遷移を引き起こす。
   - `launchFlags` に `FLAG_ACTIVITY_NO_USER_ACTION`（`0x00040000`）を加えた `0x10040000` を設定することで、YouTube に離脱ヒントを送らず切り替えられる。
3. **応答オーバーヘッド削減と凍結遅延対策（対策3）**
   - `AppPreferences` の書き込みを非同期の `.apply()` へ統一し、メインスレッド上のディスク同期待機（`fsync`）を排除。
   - `RingerController` では冗長なモード再取得 IPC を削減しつつ、切替直後に触覚バイブ・Toast を先行実行し、その後段でメディア音量連動・診断ログ記録を行う。
   - 放置後のプロセス凍結解除（`sync unfroze`）や再起動による初回遅延を減らすため、バッテリー最適化除外（「制限なし」）への許可導線を備えている。

---

## 4. ビルド・ADB 導入・実機検証結果

### 4.1 ビルド & インストール手順
複数端末が接続されている場合は `-s <DEVICE_SERIAL>` を明示する（1台のみ接続時は `-s <DEVICE_SERIAL>` を省略可能）。

```powershell
# 1. ユニットテストと署名付き Release APK ビルド（keystore.properties がある場合）
.\gradlew.bat testDebugUnitTest testReleaseUnitTest assembleRelease --console=plain

# 2. 実機へインストール（ストリームハング回避のため --no-streaming を推奨）
adb install --no-streaming -r app\build\outputs\apk\release\app-release.apk

# 3. 必要権限・最適化除外の付与（設定画面から GUI でも許可可能）
adb shell cmd notification allow_dnd com.switchmute.arrows
adb shell pm grant com.switchmute.arrows android.permission.POST_NOTIFICATIONS
adb shell dumpsys deviceidle whitelist +com.switchmute.arrows

# 4. YouTube PiP 防止フラグ付きでアクションキー（1回押し）へ登録（セミコロン分割を防ぐため外側をシングルクォートで囲む）
adb shell 'settings put system tap_app_quick_single "intent:#Intent;action=android.intent.action.MAIN;category=android.intent.category.LAUNCHER;launchFlags=0x10040000;package=com.switchmute.arrows;component=com.switchmute.arrows/.ToggleActivity;i.extra_user_id=0;end"'
```

> **署名設定 (`keystore.properties`) の書式**:
> ```properties
> storeFile=keystore/switchmute-release.jks
> storePassword=<キーストアのパスワード>
> keyAlias=switchmute
> keyPassword=<鍵のパスワード>
> ```

### 4.2 4状態マトリクス検証結果（arrows Alpha M08 実機確認済み）

| 検証状態 | 診断ログ上の判定 | モード切替 | バイブ出力 | 確認事項 |
| :--- | :--- | :---: | :---: | :--- |
| **① ホーム画面表示中** | `lock=false, screenOn=true` | ◯ | ◯ | `dnd=1->1`, 純粋ミュート正常動作 |
| **② 他アプリ使用中** | `lock=false, screenOn=true` | ◯ | ◯ | `launchFlags=0x10040000` 適用後 YouTube PiP 再確認 |
| **③ ロック画面表示中** | `lock=true, screenOn=true` | ◯ | ◯ | ロック解除要求なしで即時切替 |
| **④ 画面消灯スリープ中** | `lock=true, screenOn=false` | **◎** | **◎** | 画面無点灯のまま約 140ms で切替＆振動完了 |

### 4.3 観測コマンド

```powershell
# アプリ診断ログ・Toast 抑制・Activity 遷移の監視
adb logcat -d -s SwitchMuteArrows:V NotificationService:E AndroidRuntime:E

# 現在の Audio / DND 状態確認
adb shell "dumpsys audio" | Select-String -Pattern "Ringer mode:" -Context 0,3
adb shell "dumpsys notification" | Select-String -Pattern "mInterruptionFilter|mZenMode"
```
