# SwitchMute Arrows

FCNT **arrows Alpha（M08 / Android 15）** の左側面にある物理「アクションキー」に、**通知バイブ / ミュート（完全消音）/ ミュート解除（通常）** の切り替えを割り当てるための超軽量 Android アプリです。

アクションキーから起動された瞬間にマナーモードを切り替えて即座に終了する設計のため、画面遷移やバックグラウンド常駐なしで快適に動作します。

---

## 主な特徴

- **常駐なし・超軽量（Release APK 約 61 KB）**: AndroidX や外部ライブラリ依存ゼロ、純粋な Android SDK のみで構成。待機中のバックグラウンドサービスや定期実行を持たず、バッテリー消費を実質ゼロに抑えています。
- **画面消灯スリープ中・ロック中も即座に動作**: `Theme.NoDisplay` + `showWhenLocked="true"` + `turnScreenOn="false"` により、画面を点けずにポケットの中でも切り替えと触覚フィードバックを実行できます。
- **Android 15 / 16 それぞれに最適化されたミュート制御**:
  - **Android 15 以下**: `ZenModeHelper` 対策により、おやすみ時間（DND）をオンにせず端末標準と同等の「純粋ミュート」へ切り替えます。
  - **Android 16 以降**: Android 16 の `ZenModeHelper` 仕様変更（DND 解除による非同期 `NORMAL` 差し戻し）を回避するため **DND 連動ミュート** を採用し、バイブや通常へ戻すと DND も自動で OFF になります（通知バナーや例外着信の挙動を変えたい場合は、端末の「設定 → サイレントモード」側で調整可能です）。
- **5 種類のトグル巡回パターン**:
  - 通常 → バイブ → ミュート（3段階・既定値）
  - 通常 → ミュート → バイブ（3段階・逆順）
  - 通常 ↔ バイブ（2段階）
  - バイブ ↔ ミュート（2段階）
  - 通常 ↔ ミュート（2段階）
- **状態判別フィードバック & 出力経路対応メディア音量連動**:
  - モードごとに異なる触覚バイブ（通常: 短い2回、バイブ: しっかり1回、ミュート: なし／設定で極短 20ms）
  - 画面点灯中の即時差し替え Toast 表示
  - ミュート時に動画・ゲームのメディア音量も自動で 0 にし、解除時に元の音量へ戻す連動オプション（既定 OFF）
  - **イヤホン・Bluetooth 接続時の保護（既定 ON）**: 外部オーディオ機器接続中はメディア音量連動をスキップでき、さらにスピーカー⇄イヤホン切り替え時の誤復元（爆音事故）も自動で防止します
- **日常運用向けの省負荷設計**:
  - 長時間放置後の凍結解除による初回遅延を抑えるバッテリー最適化除外（「制限なし」）の案内導線を搭載
  - 起動診断ログは既定 OFF のため、通常運用時はボタン押下ごとのストレージ書き込みを発生させません

---

## インストール・初期設定手順

1. **[GitHub Releases](https://github.com/yone3kkk/switchmute-arrows/releases)** から最新版の APK（`SwitchMute-Arrows-v*.apk`）をダウンロードし、端末へインストールします。
2. アプリ一覧から **`SwitchMute 設定`** を開き、セクション「1. 現在の状態と権限」から以下を設定します。
   - **「通知を鳴らさない」（DND）アクセス権限**: 許可（完全ミュート／解除の切り替えに**必須**）
   - **通知権限**: 許可（画面点灯時の Toast 表示抑止を防ぐため推奨）
   - **バッテリー最適化の除外（「制限なし」）**: 許可（長時間放置後の初回反応遅延を抑えるため推奨）
3. セクション「2. 動作テスト」で切替が動作することを確認し、お好みで巡回パターンやメディア音量連動を設定します。
4. 端末の **「設定」→「アクションキー」**（1回押し・2回押し・長押しなど）で、起動するアプリに **`SwitchMute`** を割り当てます。

> **ヒント**: ランチャーにはトグル起動用の **`SwitchMute`** と設定用の **`SwitchMute 設定`** の 2 つのアイコンが追加されます。誤操作を防ぐため、アクションキーには **`SwitchMute`** を割り当ててください。

---

## YouTube PiP 誤発動の防止（任意・ADB 設定）

arrows Alpha 標準のアクションキー設定では `launchFlags=0x10000000`（`FLAG_ACTIVITY_NEW_TASK` のみ）で起動されるため、YouTube 再生中にアクションキーを押すとアプリ離脱扱いとなり、ピクチャーインピクチャー（PiP）が自動発動する場合があります。

PC と USB デバッグで接続し、`FLAG_ACTIVITY_NO_USER_ACTION` を含む `launchFlags=0x10040000` を設定すると PiP の誤発動を抑止できます（シェルによるセミコロン分割を防ぐため、外側を必ずシングルクォートで囲んで実行してください）。

```powershell
# 1回押し（tap_app_quick_single）へ SwitchMute を PiP 防止フラグ付きで設定する例
adb shell 'settings put system tap_app_quick_single "intent:#Intent;action=android.intent.action.MAIN;category=android.intent.category.LAUNCHER;launchFlags=0x10040000;package=com.switchmute.arrows;component=com.switchmute.arrows/.ToggleActivity;i.extra_user_id=0;end"'
```

※ OS の設定画面からアクションキーの割り当てを変更し直すとフラグが標準値へ上書きされるため、変更した場合は再度実行してください。

---

## ソースからのビルド方法

### 要件
- JDK 17
- Android SDK（`compileSdk 35`）

### コマンド

```powershell
# ユニットテストの実行（Debug / Release）
.\gradlew.bat testDebugUnitTest testReleaseUnitTest

# デバッグ APK のビルド
.\gradlew.bat assembleDebug

# 署名付きリリース APK のビルド（keystore.properties 配置後）
.\gradlew.bat assembleRelease
```

署名付き `release` APK をビルドする場合は、プロジェクトルートに `keystore.properties`（`.gitignore` 対象）を作成し、以下の形式で設定してください。

```properties
storeFile=keystore/switchmute-release.jks
storePassword=<キーストアのパスワード>
keyAlias=<エイリアス>
keyPassword=<鍵のパスワード>
```

### プロジェクト構成

- `app/src/main/java/com/switchmute/arrows/`: Kotlin 実装一式
- `app/src/test/java/com/switchmute/arrows/`: JVM ユニットテスト（`ModeCycleLogicTest`, `MediaVolumeSyncLogicTest`）
- [docs/SPEC.md](docs/SPEC.md): 詳細仕様書・実機検証結果・ADB 観測コマンド

---

## 技術仕様・補足

- **`targetSdk = 34` を意図的に採用**: Android 15（`targetSdk = 35`）の `MODES_API` 仕様変更により、`NotificationManager.setInterruptionFilter()` が `AutomaticZenRule` 操作へリダイレクトされ、`AudioManager.setRingerMode(RINGER_MODE_SILENT)` が生成したグローバル `manualRule` を解除できなくなるため、`targetSdk = 34` に設定しています。
- 動作検証は **FCNT arrows Alpha（M08 / Android 15 および Android 16）** にて行っています。

---

## 免責事項

本アプリは個人開発による非公式ツールであり、FCNT 株式会社および Motorola Mobility 等とは一切関係ありません。本アプリおよび ADB コマンドの利用によって生じたいかなる損害についても、開発者は責任を負いかねます。自己責任にてご利用ください。

---

## ライセンス

[MIT License](LICENSE)
