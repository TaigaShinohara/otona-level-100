# 問題と選択肢の点検

通常564問と季節24問の計588問を対象に、問題文と採点される答えを並べて確認した。四択545問は残り３択も並べ、同時に成り立つ答え、条件の不足、用語の取り違えを探した。カード43問は裏面を答えとして読んだ。図付き６問は図のキーと `Art.kt` の標識の説明を参照した。応用場面に専用の答えがある151問は、その組み合わせも確認した。

50問で問題文、選択肢、解説、応用場面、出典のいずれかを変更した。ID、並び順、分類、難易度、正答位置は維持した。既存の学習履歴は引き続き同じIDを参照する。

## 判断の根拠

| 問題 | 見つかった問題と対応 |
| --- | --- |
| life3、food8 | [厚労省](https://www.mhlw.go.jp/stf/seisakunitsuite/bunya/kenkou_iryou/shokuhin/syokuchu/01_00008.html)は冷凍庫にも詰めすぎへの注意を示す。冷蔵室と冷凍室を二者択一にせず、食品の置き方を問う。冷蔵室の10℃以下は温度の上限の目安と明示した。 |
| safety4、hina4 | 避難対象の「全員」に高齢者も含まれるため、選択肢で範囲を区別した。ひな人形の収納時期には地域差があるので、湿気を避ける条件を問う。 |
| law4、law17 | 連帯保証の違いを民法452・454条の催告の抗弁権に絞った。[相続放棄](https://www.courts.go.jp/saiban/syurui/syurui_kazi/kazi_06_13/index.html)は自分について相続が開始したと知ったときが起点。債務超過は要件にしない。 |
| society10、society23、society53 | 住民税は給与に対する所得割に限定。[繰下げ](https://www.nenkin.go.jp/service/jukyu/seido/roureinenkin/kuriage-kurisage/20140421-02.html)には生年・受給権発生時期による違いがあるので事例を固定。[無期転換](https://www.mhlw.go.jp/stf/newpage_21917.html)は同一使用者との契約更新を条件に含めた。 |
| shinkoku4、biz16 | [還付申告](https://www.nta.go.jp/taxes/shiraberu/taxanswer/shotoku/2030.htm)の対象年と提出年を分け、2025年分を2026年１月１日から５年間と具体化。[フリーランス法](https://www.jftc.go.jp/file/flpamph.pdf)の支払期日規制を適用する場面に絞り、受領日からの計算を示した。 |
| health2、health6、food3 | [後発医薬品](https://www.mhlw.go.jp/bunya/iryou/kouhatu-iyaku/dl/02_120713.pdf)で同一性が求められる部分を問う。[家庭血圧](https://www.jpnsh.jp/data/jsh2019_gen.pdf)の目安と[食肉の加熱条件](https://www.mhlw.go.jp/content/11130500/000365043.pdf)には該当資料を追加。 |
| keigo33、keigo47、biz19、biz20 | 「ます」を切り分け、引用にない表現を尋ねていた例文を修正。SLAは水準についての合意を指す。「相見積もり」の読みと略称を区別した。 |
| kanji18、kanji23、kanji42、kanji43、kanji45、kanji59 | 文脈や異読が問題になるものは用例や「本来の読み」「読みの一つ」を明記し、異読と紛らわしい誤答を差し替えた。 |
| sign43、sign55、geo13、geo16、num1〜4、num15 | [標識の正式名](https://www.mlit.go.jp/road/sign/sign/douro/ichiran.pdf)と[法定速度の改正時期](https://www.npa.go.jp/bureau/traffic/seikatsudouro/seikatsudoro.html)を明示。年の途中で変わる登録件数は年末に固定。[調理用計量器](https://www.kikkoman.co.jp/homecook/basic/measure/tools.html)と米用カップを区別。徒歩５分の道路距離は端数切り上げで320m超400m以下なので上限を問う。 |

## 再確認と限界

- 集計時に、四択の重複、正答位置の範囲、問題文への正答の丸写し、ヒントへの応用解答の丸写し、場面・ヒント・使用例の重複を確認した。通常問題で１つだけ長い選択肢がある258問のうち、それが正答だったのは44問。継続的な確認には既存の `QuestionsTest` を使える。
- 公的機関や学会等の公開資料は検索で取得した該当箇所を中心に照合した。追加した出典は15問分、参照先を変更したものは１問分。全588問の全文・全URLの到達性や最新性まで確認したものではない。とくに家庭血圧の表は2019年版で、治療目標とは区別する。
- 地域や宗派で異なる慣習、辞書による異読、法改正の経過措置は引き続き個別確認が必要。今回の機械確認では、意味の重複や言い換えによる答えの漏れまでは判定できない。

## 出典の更新管理（2026年12月27日）

[出典台帳](../app/src/main/java/com/taigashinohara/otonalevel100/QuestionSources.kt)で、正答を照合した64問に資料名・該当箇所へのリンク・照合日を記録した。例として、sign26は[警察庁の教則59ページ](https://www.npa.go.jp/bureau/traffic/20261106kyousoku.pdf#page=59)、society47は[地方税法155条](https://laws.e-gov.go.jp/law/325AC0000000226#Mp-At_155)、health4は[厚生労働省の子ども医療電話相談事業](https://www.mhlw.go.jp/topics/2006/10/tp1010-3.html)を参照した。法令はe-Gov法令APIの条文を照合した。閲覧環境によってはページや条への移動が効かないため、資料名にも位置を記した。

全588問のうち出典347問（照合日あり64問、日付なし283問）、関連資料39問、リンクなし202問。照合日は正答を原文に照らした日を表す。解説の補足や例外の網羅性、リンクの稼働は別途確認する。過去の登録やコミットの日付から照合日は推定しない。

1. リポジトリ直下で `./build.sh :app:testDebugUnitTest --tests '*QuestionsTest.sourceReview*' --rerun-tasks` を実行する。全テストを行う `./run_tests.sh` でも同じテストを実行できる。再集計時はGradleのキャッシュに注意する。
2. `app/build/reports/source-review.tsv` を表計算ソフトで開き、「再確認」「照合日なし」を抽出する。「優先」は制度・安全・健康・統計等に関わる分野で6か月、それ以外は12か月を点検の目安とする。法改正や指針の変更時は期日前でも確認する。「関連資料」「リンクなし」は該当箇所が分かる資料を探す。
3. 問題文や正答を変えたときも再照合する。台帳の `reviews` では該当IDだけを新たな照合日の記録へ移す。既存の一括登録の日付をまとめて書き換えない。照合できなければ日付付きの記録を外し、出典・関連資料の分類を見直す。再実行して該当行の正答・資料・日付を確認する。

点検表の生成はオフラインで行い、外部サイトへの自動照会はしない。
