# オトナレベル100 のUIカタログ

2026-12-19　基準は [アート方針 v3.1](ART_DIRECTION.md)。部品を変えるときは同じ変更でここも見直す。寸法、配色、描画の正本はコード。

## 操作と読み順

[MainActivity.kt](../app/src/main/java/com/taigashinohara/otonalevel100/MainActivity.kt) の共通関数を使う。色と書体は [Look](../app/src/main/java/com/taigashinohara/otonalevel100/RetroLook.kt) で現在地に合わせる。

|部品|使う場面と状態|意図と使わない場面|
|---|---|---|
|primaryButton / asPrimary|開始、再開、めくる、次へ、結果から戻る。通常と押下|その時点の次の一手。4択や自己評価に優劣を付けない|
|choiceButton|4択、自己評価。未回答、正解、選択した誤答、その他|読む面を揃える。「とばす」は含めない|
|secondaryButton|資料を開く、別の練習、試す。輪郭線|主操作から離れる選択を識別。正解の強調には使わない|
|quietButton|軽いセット、とばす、戻る。枠なし|選択肢と区別。注意事項や状態の本文には使わない|
|notice|途中のセットの扱いなど、決定前に確認する場面|やめる道を残す。通常の解説は画面内に置く|
|selectTab|現在地と移動先。選択中と非選択|夜の場所でもGの色を保つ。回答ボタンには転用しない|

## 絵が伝える情報

[RetroPen.kt](../app/src/main/java/com/taigashinohara/otonalevel100/RetroPen.kt) の HeroPage は絵、必須部分、続きの順に並べる。ArtStage の文字は絵の寸法に追従するため、拡大して読む必要のある情報を絵だけに置かない。

|[RetroScenes.kt](../app/src/main/java/com/taigashinohara/otonalevel100/RetroScenes.kt) の部品|状態と役割|使い分け|
|---|---|---|
|TonicScene / BottleShelf|手元の瓶は次のレベルまで、棚はジャンル別の卒業率|今日の開始を先に置き、棚は続きに置く|
|FortuneScene|水晶玉に復習の件数。0件と出題あり|苦手の件数と混ぜない|
|WheelScene / Gondola|着手、選択、卒業数。選択で回転|選ぶ段階に使い、挑戦は別の切符で確定|
|WatcherStrip|出題、正解、誤答|問いを読む余地を残す。誤答を罰する演出を足さない|
|GateScene|金歯、通常の歯、欠けた歯で結果を表す|飛ばした分を誤答として数えない|
|BarkerScene|応援機能の案内|利用可否や準備状況は本文で伝える|

## 今回の流用

- ジャンル一覧は notice の中に choiceButton を並べ、選択中の行に印を付ける。確定は観覧車の primaryButton に戻す。途中のセットを置き換える確認は従来どおり別に出す。
- heading は問い、解説、結果などの読み始めに使う。Android 9以降では見出しとして公開する。focusRing はタブと共通ボタンのキーボードフォーカスに使い、選択済みの色と区別する。
