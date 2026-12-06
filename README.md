# オトナレベル100

スキマ時間に、日常で役立つ常識を1セットずつ学ぶAndroidアプリです。

- 4択クイズと暗記カード。標準5問、軽めのセットは3問です。
- レベルは1〜100。間違えてもレベルは下がりません。
- 期限が来た復習は古いものから出題し、復習が多い日は新規の枠を回します。卒業した問題は、通常の復習に余裕がある日に抜き打ちで最大1問戻ります。間違えた抜き打ちは「要確認」として再出題します。
- 基本問題424問・全11ジャンルと、季節問題24問を収録しています。解説では、特定した出典資料と、問題単位の出典が未照合のときの関連資料を区別して表示します。

## 技術とビルド

- Android（Kotlin、View）、minSdk 26 / compileSdk・targetSdk 36。v0.21.2。
- アプリ本体はアカウント不要でネットワーク通信を行いません。出典・関連資料のリンクは、タップした場合に外部ブラウザで開きます。
- 進捗は端末内のSharedPreferencesに保存し、クラウドバックアップと端末間の移行から除外します。正解時の振動に通常権限 `VIBRATE` を使います。
- JDK、Gradle 8.14.6、Android SDK 36を使用します。アプリのビルドは JDK 17 以上で行えます（コードのJVMターゲットは17固定、`app/build.gradle.kts`）。ただし、Robolectricで Android SDK 36 を動かす `UiVerificationTest` は JDK 21 を要求するため、ユニットテスト全件を通すには JDK 21 が必要です。JDK 17 だけの環境では、このテストが `Android SDK 36 requires Java 21` で失敗し、ほかのテストは通ります。
- ビルドは `./build.sh :app:assembleDebug :app:lintDebug`。`build.sh` は上記VMでは専用のJDK・SDK・ミラー・排他ロックを設定し、無い環境ではそのまま `gradle` を実行します（パスは `GRADLE_BIN`、JDKは `JAVA_HOME`、SDKは `ANDROID_HOME` で指定）。
- テストは `./run_tests.sh`。ビルドVM（JDK 21を同梱）では Gradle のテスト実行が失敗するため、JUnitCore を直接実行します。それ以外の環境（Macなど）では `./build.sh :app:testDebugUnitTest` に切り替わるので、`JAVA_HOME` に JDK 21 を指定してください。
- 署名鍵はリポジトリに含めません。
