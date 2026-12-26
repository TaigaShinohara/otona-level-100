# 効果音

ElevenLabsのフロー「オトナレベル100 効果音（優先1）」（`IIexCGWdggu7tdBTUSD1`）で「採用」の印が付いた13種類を使う。
鳴らす条件は `Effects.kt` の `Sfx`、再生は `Sounds`。確かめるテストは `SfxTest.kt`。

## 音の設定
- 初回は「音 OFF」。案内の上部とホームに同じ切替を置き、BGMと効果音をまとめて操作する。選択を端末内に保存し、次回も引き継ぐ。
- 「音 OFF」に戻すとその場でBGMと効果音を止め、BGMの再試行と読み込み待ちの効果音を取り消す。すぐオンに戻しても古い効果音は鳴らさない。
- 「音 ON」でもスマホがサイレントなら鳴らさない。通常とバイブではメディア音量に従う。端末のタッチ操作の振動設定は変えない。
- ほかの音楽を聴いているときは、園のBGMを重ねない。「音 ON」の効果音はそのまま鳴る。

## 効果音の決まり
- 間違いには音を付けない。
- 画面を離れたら再生中の効果音を止め、復帰しても予約していた音は鳴らさない。
- 大きな音は1セットに1つ。進化、称号、全問正解の順に優先する。進化の瞬間にフクロウの動きと音を合わせ、節目の追奏を省く。

## BGM
`res/raw/bgm_park_waltz.ogg`。Sunoで作った「夜のメリーゴーランド」から、くり返しがそろう64.1秒を切り出したループ（Ogg Vorbis、48kHz、-20 LUFS）。
3拍子のワルツ、Aメジャー、リードオルガンとウッドベース。効果音と同じキーで、効果音の楽器（ビブラフォン、チェレスタ、鉄琴）は入れていない。
鳴らす条件は `Music.kt` の `MusicPolicy`、再生は `Music`。確かめるテストは `MusicPolicyTest.kt` と `MusicTest.kt`。

- アプリが前面にある間だけ流す。離れたら止め、次に開いたら続きから流す。
- 開いたまま着信モードをサイレントに変えたら、その場で止める。「音 ON」のときにバイブか通常モードに戻したら続きから流す。
- 開いたときにスマホがほかの音楽を流していたら鳴らさない。音を出すアプリから切り替えた直後に備え、3秒だけ確かめ直し、止まれば流し始める。音声フォーカスは取らない。
- 音量は0.2。正解のチャイムがBGMより一段上に聞こえる目安。開くたびに0.8秒でフェードインする。

## 操作の手応え
- タブや「次へ」は短いクリック。Android 13以降の対応端末では、正解は強めの1拍、連続正解の特別音や進化の選択は2拍、レベルアップの瞬間は段階的に強まる3拍。非対応の端末では標準の触覚を使う。サイレントやマナーモードでも端末標準の触覚を使う。端末のタッチ操作の振動がオフなら振動させない。
- 観覧車は選び直した瞬間に8番を小さく短く鳴らす。90ms以内の連打と同じジャンルの再選択は鳴らさない。新しいセットの開始には12番を低く小さく使う。
- 結果では金歯が増えるたびに少しずつ音を高くする。端末のアニメーションがオフなら金歯は最初から表示し、連続音を省く。どちらもすぐ次に進める。

## 音と場面

| フロー番号 | ファイル | 鳴る場面 | 採用した候補 |
| --- | --- | --- | --- |
| 1 正解A | `sfx_correct_a` | 正解。A・B・Cの順に替わる | `cnea4sy6asoi7b52Innt` |
| 2 正解B | `sfx_correct_b` | 同上 | `o322BK8vLtblpEKR7fTa` |
| 3 正解C | `sfx_correct_c` | 正解。部分正解での完走にも低く短い和音として使う | `g6iW5QFRWyCt6ph5EiNy` |
| 4 連続正解 | `sfx_streak` | 3・5・7…問目の連続正解 | `2v4P8Pu70UiKSrqLy17O` |
| 5 問題中のレベルアップ | `sfx_level_up` | 正解でレベルが上がった | `9Ienrj89bB2LjaulnmKJ` |
| 6 全問正解 | `sfx_perfect` | スキップも誤答もなくセットを終えた | `9AMvWte9QKeu3gm7rJHM` |
| 7 結果画面の星 | `sfx_star` | 結果で、正解の歯が金色になるたび | `rnrBVF3gSFz5Mdd42d3u` |
| 8 暗記カードをめくる | `sfx_card_flip` | 「カードをめくる」 | `E3GQAFY736yF39aP9Gxb` |
| 9 称号が上がった | `sfx_title_up` | 結果で称号が変わった | `56l4jm7HCpgAdsvGvy0y` |
| 10 フクロウが進化 | `sfx_evolve` | 結果でフクロウが進化した | `DzkysrB4EccG1ukMvwJx` |
| 11 Lv.10の節目・飾り | `sfx_milestone` | 10の倍数のレベル、新しい飾り。進化時は省略 | `cln46GmWr76CIn7nAct9` |
| 12 卒業 | `sfx_graduate` | 結果で、卒業した問題がある | `ATVNlbptrXmVokEMSnio` |
| 13 進化の方向を選んだ | `sfx_path_chosen` | 「かわいく」「かっこよく」を選んだ | `gfqkyM1hYHramIZ1WyT7` |

## 加工
元のMP3をモノラルのFLACにし、頭の無音を詰め、場面の大きさに合わせて音量を揃えた。
頭を大きく詰めたのは `card_flip`（241ms）と `graduate`（329ms）。`star` は約10dB上げた。

## 足りない音
フローには14番から足す。採用したものに「採用」の印を付ける。

| 番号 | 場面 | 長さ | プロンプト |
| --- | --- | --- | --- |
| 14 全問正解 | 全問正解専用の別案。現在は6番を全問正解専用に使用 | 2.0秒 | Triumphant little fairground flourish in A major, vibraphone and celesta run up to a bright glockenspiel chord, one soft hand bell on top, warm, joyful, close-mic, small room, no drums, no synth |
| 15 瓶が満ちる | 卒業。棚が本から瓶に変わったので12番と差し替える | 0.8秒 | Thick syrup poured into a small glass bottle, pitch rising as it fills, ending with a tiny glass clink, close-mic, dry, no music |
| 16 セット開始 | 「今日の5問をはじめる」など。いまは12番を加工 | 0.5秒 | Cork popping softly out of a small glass medicine bottle, round and gentle, close-mic, dry, no music |
| 17 観覧車 | カテゴリの観覧車でジャンルを選んだ。いまは8番を加工 | 0.5秒 | Single soft wooden ratchet click of an old fairground wheel stopping at a notch, close-mic, dry, no music |
| 18 Lv.100到達 | 一度だけの到達。いまは9番と11番 | 3.5秒 | Grand but gentle finale in A major, old fairground music box melody blooming into vibraphone, celesta and warm strings, resolving on a long shimmering chord, no drums, no synth |

間違い、とばす、タブの切り替え、お知らせには、音を足さない。

## らくがきちょう

上記13種に加え、帳面専用にローカル合成した5種の短いWAVを同梱する。表紙（book_cover）、紙をめくる音（book_paper）、鉛筆（book_pencil）、しおり（book_peel）、最後の白紙を通る風（book_wind）。既存の再生・消音制御を通す。音を聞かなくても本文と操作だけで進める。
