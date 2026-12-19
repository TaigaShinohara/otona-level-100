# オトナレベル100

スキマ時間に、日常で役立つ常識を1セットずつ学ぶAndroidアプリです。

- 4択クイズと暗記カード。標準5問、軽めのセットは3問です。
- レベルは1〜100。間違えてもレベルは下がりません。
- 期限が来た復習は古いものから出題し、復習が多い日は新規の枠を回します。卒業した問題は、通常の復習に余裕がある日に抜き打ちで最大1問戻ります。間違えた抜き打ちは「要確認」として再出題します。
- 基本問題564問・全18ジャンルと、季節問題24問を収録しています。解説では、特定した出典資料と、問題単位の出典が未照合のときの関連資料を区別して表示します。

## 技術とビルド

- Android（Kotlin、View）、minSdk 26 / compileSdk・targetSdk 36。v0.25.0。
- 見た目の方針は `docs/ART_DIRECTION.md`。同梱の書体6つは SIL OFL 1.1 で、全文は `app/src/main/assets/licenses/` にあります。
- 効果音は `docs/SOUND.md`。ElevenLabsで作った13種類を `app/src/main/res/raw/` に同梱しています。スマホがサイレントやマナーのときは鳴りません。
- アプリ本体はアカウント不要でネットワーク通信を行いません。出典・関連資料のリンクは、タップした場合に外部ブラウザで開きます。
- 進捗は端末内のSharedPreferencesに保存し、クラウドバックアップと端末間の移行から除外します。正解時の振動に通常権限 `VIBRATE` を使います。
- JDK、Gradle 8.14.6、Android SDK 36を使用します。アプリのビルドは JDK 17 以上で行えます（コードのJVMターゲットは17固定、`app/build.gradle.kts`）。ただし、Robolectricで Android SDK 36 を動かす `UiVerificationTest` は JDK 21 を要求するため、ユニットテスト全件を通すには JDK 21 が必要です。JDK 17 だけの環境では、このテストが `Android SDK 36 requires Java 21` で失敗し、ほかのテストは通ります。
- ビルドは `./build.sh :app:assembleDebug :app:lintDebug`。`build.sh` は上記VMでは専用のJDK・SDK・ミラー・排他ロックを設定し、無い環境ではそのまま `gradle` を実行します（パスは `GRADLE_BIN`、JDKは `JAVA_HOME`、SDKは `ANDROID_HOME` で指定）。
- テストは `./run_tests.sh`。ビルドVM（JDK 21を同梱）では Gradle のテスト実行が失敗するため、JUnitCore を直接実行します。それ以外の環境（Macなど）では `./build.sh :app:testDebugUnitTest` に切り替わるので、`JAVA_HOME` に JDK 21 を指定してください。
- 署名鍵はリポジトリに含めません。
- releaseビルドはR8（コード縮小・難読化）とリソース縮小を有効にしています。ルールは `app/proguard-rules.pro` です。

## 署名鍵（debugとreleaseは別の鍵）

鍵と設定は `.local/`（git管理外）だけに置きます。値はコミット・表示・記録しないでください。

- debug用: `.local/otona.keystore`。`.local/signing.properties` の `storePassword` / `keyAlias` / `keyPassword` で指定します。端末を替えても同じ鍵で上書きインストールできます。
- release用: 別の鍵 `.local/release.keystore`（置き場所は `release.storeFile` で変更可）。同じ `signing.properties` に次のキーを書きます。
  - `release.storeFile`（省略時は `.local/release.keystore`）
  - `release.storePassword`
  - `release.keyAlias`
  - `release.keyPassword`
- release用の鍵が未設定なら、`assembleRelease` は署名なしAPK（`app-release-unsigned.apk`）になります。debug鍵では署名しません。
- 鍵の作成例（`.local/` の中で一度だけ実行。既存の鍵は上書きしないこと）:

```bash
keytool -genkeypair -v -keystore .local/release.keystore -alias <alias> -keyalg RSA -keysize 4096 -validity 10000
```

- Google Playに出すときはPlay App Signingを使い、この鍵はアップロード鍵として扱うのを推奨します。鍵はパスワード管理ツールにもバックアップしてください。
