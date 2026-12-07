# KaimonoLogger Android

買い物リスト・消耗品管理・購入ログ記録用のAndroidアプリ（Kotlin + Jetpack Compose）です。

## ローカルビルド手順

1. `android/local.properties` にAndroid SDKパスを設定します（gitignore済み）。

   ```properties
   sdk.dir=/path/to/Android/Sdk
   ```

2. ユニットテストとデバッグAPKビルドを実行します。

   ```bash
   cd android
   ./gradlew testDebugUnitTest assembleDebug
   ```

## Firebase App Distribution による自分端末向け配布

[`.github/workflows/android-distribute.yml`](../.github/workflows/android-distribute.yml) を使って、GitHub Actions から Release APK をビルドし、Firebase App Distribution の `testers` グループ（自分の端末）へ配布できます。

### 1. Firebase 側の準備

1. Firebase Console で既存または新規の Firebase プロジェクトを開く。
2. **Project Settings > Your apps** から Android アプリを追加し、パッケージ名に `org.tirasweel.kaimonologger` を登録してアプリID（`1:...:android:...`）を取得する。
3. **App Distribution > Testers & Groups** で `testers` グループを作成し、自分のメールアドレスを追加する。
4. 配布用サービスアカウント（`Firebase App Distribution Admin` 権限）の JSON キーを用意する（既存の配布用サービスアカウントがあれば流用可能）。

### 2. 署名用 Keystore の準備（未作成の場合）

```bash
keytool -genkeypair -v -keystore release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias kaimono
base64 -w 0 release.jks
```

### 3. GitHub Secrets の設定

リポジトリの **Settings > Secrets and variables > Actions** に以下を登録します。

| Secret名 | 内容 |
| :--- | :--- |
| `RELEASE_KEYSTORE_BASE64` | Base64エンコードした署名用 Keystore |
| `RELEASE_STORE_PASSWORD` | Keystore のパスワード |
| `RELEASE_KEY_ALIAS` | 鍵のエイリアス名 |
| `RELEASE_KEY_PASSWORD` | 鍵のパスワード |
| `FIREBASE_APP_ID` | `org.tirasweel.kaimonologger` の Firebase App ID |
| `GCP_SA_KEY` | Firebase配布用サービスアカウント JSON の中身 |
| `GOOGLE_SERVICES_JSON` | （任意）Firebase SDK導入後に `google-services.json` を使う場合のみ設定 |

> [!NOTE]
> 他アプリと同じ Firebase プロジェクトや署名鍵を共有する場合、`RELEASE_*` と `GCP_SA_KEY` は同じ値を登録でき、異なるのは主に `FIREBASE_APP_ID`（アプリごと）のみです。

### 4. 配布の実行

GitHub の **Actions > Android App Distribution > Run workflow** から手動実行すると、署名済み APK がビルドされ、`testers` グループの端末に配布通知が届きます（運用方針に応じて後から `push` トリガへ変更可能です）。
