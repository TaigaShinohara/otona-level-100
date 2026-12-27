# オトナレベル100

[朝の来ない遊園地](docs/WORLD.md)で、あなたを永遠に子供扱いしたい管理人に挑みます。Lv.100で大人としての待遇を勝ち取っても、管理人は敵のままです。

Lv.5または回答を含む2セットで[ひみつのらくがきちょう](docs/NOTEBOOK.md)が見つかります。別々の夢に閉じ込められた6人の記録を読み、学んだ問題や自分の言葉を端末内に残せます。

スキマ時間に、日常で役立つ常識を1セットずつ学ぶAndroidアプリです。

- 4択クイズと暗記カード。標準5問、軽めのセットは3問です。
- レベルは1〜100。間違えてもレベルは下がりません。
- 初めて開いたときは、[短い案内](docs/ONBOARDING.md)の中で本物の1問に答え、そのまま今日の残り4問へ進みます。いつでもスキップできます。「あとで試す」で保留した問いは、次の3問または5問の先頭に戻ります。
- Lv.100までに出会ってほしい[必修100問](docs/MUST_KNOW.md)を、新しい問題の中で先に出します。一覧は仮で、使いながら入れ替えます。
- 期限が来た復習は古いものから出題し、復習が多い日は新規の枠を回します。まだ出会っていない必修の枠だけは残します。卒業した問題は、通常の復習に余裕がある日に抜き打ちで最大1問戻ります。間違えた抜き打ちは「要確認」として再出題します。
- 日課の完了日は最後に回答した日です。結果を開いた日には移りません。復習があるセットでは、最初の対象クイズで選択肢を開く前に答えを思い出せます。
- 予定前の自主練は加点なし。正誤ともに卒業までの回数と復習日は変わりません。ホームの「思い出す練習」はセットの途中でも利用できます。予定は昨日の切符を含めて1日3問までで、残りは次の日に回ります。
- 結果には生活で使える答えを一つ、切符にして載せます。正解が一つもなかった日は、らくがきちょうを見つける前でもひまわりの言葉が届きます。[変更点と確認方法](docs/UX_IMPROVEMENTS.md)
- 基本問題564問・全18ジャンルと、季節問題24問を収録しています。解説では、特定した出典資料と、問題単位の出典が未照合のときの関連資料を区別して表示します。

## 技術とビルド

- Android（Kotlin、View）、minSdk 26 / compileSdk・targetSdk 36。v0.25.0。
- 見た目の方針は `docs/ART_DIRECTION.md`。同梱の書体6つは SIL OFL 1.1 で、全文は `app/src/main/assets/licenses/` にあります。
- 効果音は `docs/SOUND.md`。ElevenLabsで作った13種類を `app/src/main/res/raw/` に同梱しています。初回はBGM・効果音ともにオフ。案内とホームで切り替えられ、設定はこの端末に残ります。オンのときもサイレントでは鳴らず、バイブではメディア音量に従います。BGMは1曲のループ（`bgm_park_waltz.ogg`）で、アプリが前面にあり、ほかの音楽が流れていないときだけ鳴ります。
- アプリ本体はアカウント不要でネットワーク通信を行いません。出典・関連資料のリンクは、タップした場合に外部ブラウザで開きます。
- 進捗は端末内のSharedPreferencesに保存し、クラウドバックアップと端末間の移行から除外します。正解時の振動に通常権限 `VIBRATE` を使います。
- JDK、Gradle 8.14.6、Android SDK 36を使用します。アプリのビルドは JDK 17 以上で行えます（コードのJVMターゲットは17固定、`app/build.gradle.kts`）。ただし、Robolectricで Android SDK 36 を動かす `UiVerificationTest` は JDK 21 を要求するため、ユニットテスト全件を通すには JDK 21 が必要です。JDK 17 だけの環境では、このテストが `Android SDK 36 requires Java 21` で失敗し、ほかのテストは通ります。
- ビルドは `./build.sh :app:assembleDebug :app:lintDebug`。`build.sh` は上記VMでは専用のJDK・SDK・ミラー・排他ロックを設定し、無い環境ではそのまま `gradle` を実行します（パスは `GRADLE_BIN`、JDKは `JAVA_HOME`、SDKは `ANDROID_HOME` で指定）。
- テストは `./run_tests.sh`。ビルドVM（JDK 21を同梱）では Gradle のテスト実行が失敗するため、JUnitCore を直接実行します。それ以外の環境（Macなど）では `./build.sh :app:testDebugUnitTest` に切り替わるので、`JAVA_HOME` に JDK 21 を指定してください。
- 署名鍵はリポジトリに含めません。
- 端末AIとの互換性のため、releaseビルドではR8とリソース縮小を無効にしています。

## Androidの署名鍵

開発用と配布用の鍵を分けています。Google Play App Signing を利用する場合、release 用の鍵をアップロード鍵として使います。

| 用途 | 1Password の Developer 保管庫の項目名 | 鍵ファイル |
| --- | --- | --- |
| debug | `otona-level-100-debug / Android署名 / 現役` | `.local/debug/otona-level-100-debug.keystore` |
| release | `otona-level-100 / Android署名 / 現役` | `.local/otona-level-100.keystore` |

### 証明書の SHA-256

- debug `ffa82b0db42169e4fc5875f94b01b46783dee0426adc94b5dd80d9cefbbf43e3`
- release `f96b236a6083e73f3d9170bb249ef50cd91a017c034cc425fe7c0bce7a1e0caf`

### 別の環境での復元

1. 必要な用途の項目から添付ファイル `keystore` を表の場所に復元します。既存の鍵は上書きしないでください。
2. 鍵と同じディレクトリに `signing.properties` を作ります。`keyAlias` は同名のフィールド、`storePassword` と `keyPassword` は同じ項目の `credential` を使います。鍵と設定は本人だけが読み書きできるようにし、ログやGitに残さないでください。
3. `./build.sh :app:assembleDebug :app:assembleRelease` でビルドします。鍵と設定の片方だけがある場合や、証明書の指紋が異なる場合はビルドが停止します。生成したAPKの指紋は `apksigner verify --print-certs` で確認できます。

各用途の鍵と設定が両方ともない場合、debug は Android SDK の標準開発鍵を使い、release は未署名になります。旧版や別の鍵で署名したAPKに上書き更新はできません。学習履歴を残す場合は既存版をアンインストールしないでください。
