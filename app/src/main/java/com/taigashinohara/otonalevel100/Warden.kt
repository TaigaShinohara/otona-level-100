package com.taigashinohara.otonalevel100

/** The park has one voice. Derive it from the retained level, never from today's score. */
internal enum class Warden(
    val from: Int, val title: String, val home: String,
    val right: String, val wrong: String, val gate: String,
) {
    NURSERY(1, "おちびちゃん", "ずっと子供でいようねぇ。",
        "よくできまちたねぇ。", "やったぁ！ ……あ、残念。", "出口？ お昼寝のあとね。"),
    TEASE(11, "背伸びする子", "大人の切符？ 背伸びしても届かないよ。",
        "おや、拾った答えかな？", "お子様券、もう一枚！", "出口はキミにはまだ早いよ。"),
    FLUKE(21, "柵を越えた子", "あの柵、どうやって越えたの？",
        "まぐれ、まぐれ。", "ほら、やっぱりまぐれだ。", "門の鍵はボクが持ってるよ。"),
    ANNOYED(31, "招かれざる挑戦者", "また来たの？ 休園にすればよかった。",
        "……ちぇっ。", "やっと一息つける。", "誰だ、門の油を差したのは。"),
    ALERT(41, "要警戒の挑戦者", "全係員へ。こいつから目を離すな。",
        "なぜそれを知ってる？", "監視を続けろ。", "門番を倍にしろ。"),
    TEMPT(51, "誘惑を振り切る者", "一生分の綿あめと、その切符、交換しない？",
        "それより遊ぼうよ。", "ほら、木馬が空いたよ。", "出口より、もう一周どう？"),
    HOSTILE(61, "管理人の天敵", "お前はここで永遠に遊んでいればいい。",
        "誰がそこまで覚えろと？", "そうだ。そのまま忘れろ。", "大人になんて、させるものか。"),
    AFRAID(71, "鍵を奪う者", "その鍵をどこで……返せ！",
        "鍵が、もう一本……。", "まだ鍵は回ってないな。", "門が勝手に動いてる……。"),
    FRACTURE(81, "夢を破る者", "空の裂け目を見るな。あれは絵だ！",
        "また空が裂ける！", "今のうちに空を縫え。", "朝日を入れるな！ 幕を閉じろ！"),
    DESPERATE(91, "出口に立つ者", "やめろ。もう何も答えるな。",
        "認めない。認めないぞ。", "まだ間に合う……。", "門よ、閉じろ！ 命令だ！"),
    DEFEATED(100, "大人・管理対象外", "お帰りなさいませ。……もう来なくてもよろしいのに。",
        "ご正解でございます。忌々しい。", "おや。大人の方でも？", "出口はあちらです。今すぐどうぞ。");

    companion object {
        fun at(level: Int) = entries.last { level.coerceAtLeast(1) >= it.from }
        const val WELCOME = "ようこそ！\n大人になれない子供たち！！"
        const val VERDICT = "成人資格を確認。子供としての管理権限を剥奪します。"
        const val SURRENDER = "おめでとう……ございます。あなたは立派な大人です。\n……クソが。"
    }

    val review get() = when (this) {
        DEFEATED -> "記憶まで取り戻しに？ ご熱心なことで。"
        in FRACTURE..DESPERATE -> "思い出すな！ そのまま忘れていろ！"
        in HOSTILE..AFRAID -> "水晶玉よ、記憶を曇らせろ。"
        in ANNOYED..TEMPT -> "どうせ忘れてるよ。無駄足だね。"
        else -> "忘れちゃったって、水晶玉に出てるよ。"
    }
    val wheel get() = when (this) {
        DEFEATED -> "一周でお降りくださいませ。"
        in FRACTURE..DESPERATE -> "乗るな！ 上から空の裂け目が見える！"
        in HOSTILE..AFRAID -> "どの籠も出口には行かせない。"
        in ANNOYED..TEMPT -> "また乗るの？ 景色は同じだよ。"
        else -> "どれに乗っても、ここに戻るよ。"
    }

    fun answer(correct: Boolean, card: Boolean, streak: Int, turn: Int): String = when {
        !correct -> wrong
        this == DEFEATED -> when {
            streak >= 2 -> "またですか。実に腹立たしゅうございます。"
            card -> "お忘れになればよろしいのに。"
            else -> right
        }
        streak >= 2 -> when {
            this >= HOSTILE -> "止まれって言ってるだろ！"
            this >= ANNOYED -> "続けて当てるな。係員は何をしてる。"
            else -> "次は外してくれるよね？"
        }
        card -> when {
            this >= HOSTILE -> "忘れろと言ったのに。"
            this >= ANNOYED -> "まだ覚えてたのか……ちぇっ。"
            else -> "覚えてたの？ ちぇっ。"
        }
        turn % 2 == 0 -> when {
            this >= HOSTILE -> "そんなはずがない！"
            this >= ANNOYED -> "採点機、故障してないか？"
            else -> "今のは練習ってことにしない？"
        }
        else -> right
    }

    /** 何問か外した日の一言。同じ台詞が続かないように、日ごとに替える。 */
    private val partial get() = listOf(gate) + when (this) {
        NURSERY -> listOf("お昼寝する？ お布団あるよ。", "むずかしかったねぇ。もうおしまい。")
        TEASE -> listOf("爪先立ち、疲れない？", "惜しい惜しい。子供にしてはね。")
        FLUKE -> listOf("柵、もう一段高くしておくね。", "今日の運は、もう使い切ったでしょ。")
        ANNOYED -> listOf("看板を「本日休園」に替えてこよう。", "毎日来る客なんて、キミくらいだよ。")
        ALERT -> listOf("こいつの答案、金庫にしまっておけ。", "見張り台から報告。まだ帰りません。")
        TEMPT -> listOf("風船もつけるよ。帰らないならね。", "外は雨だよ。ここは毎日お祭り。")
        HOSTILE -> listOf("出口の矢印は、全部逆に向けておいた。", "その頭から、答えを返してもらおうか。")
        AFRAID -> listOf("錠前を替えたのに、まだ開くのか……。", "足音が近い。明かりを消せ。")
        FRACTURE -> listOf("縫っても縫っても、光が漏れる……。", "外の音を聞くな。あれは風だ！")
        DESPERATE -> listOf("頼む、明日は来ないでくれ。", "もう幕がない。空が、全部見えてしまう。")
        DEFEATED -> listOf("お見送りの係は、本日もボクでございます。", "まだお忘れ物がございましたか。")
    }

    fun result(correct: Int, attempted: Int, skipped: Int, day: Long = 0): String = when {
        attempted == 0 -> when {
            this == DEFEATED -> listOf("お帰りですか？ 結構なことです。", "見るだけのお客様も、歓迎いたしかねます。")
            this >= HOSTILE -> listOf("そうだ。何も答えずに引き返せ。", "白紙か。それでいい。")
            else -> listOf("そうそう、答えずに遊んでいよう。", "問題なんて、見なかったことにしよう。")
        }.on(day)
        skipped == 0 && correct == attempted -> when {
            this == DEFEATED -> listOf("全問正解。心よりお祝い申し上げ……たくもございません。", "全問正解。係員一同、歯ぎしりしております。")
            this >= FRACTURE -> listOf("全問正解だと！？ 門が……門が開いてしまう！", "全問正解の鐘を鳴らすな！ 空に響く！")
            this >= HOSTILE -> listOf("全問正解だと？ 採点機まで裏切ったか！", "全問正解……。誰だ、こいつに教えたのは！")
            this >= ANNOYED -> listOf("全問正解……？ だれがこんな問題を仕込んだ。", "全問正解？ 花火は上げないからね。")
            else -> listOf("全問正解？ ……もう一回数え直していい？", "全問正解？ 答え、透けて見えてた？")
        }.on(day)
        correct == 0 -> wrong
        else -> partial.on(day)
    }

    private fun List<String>.on(day: Long) = this[Math.floorMod(day, size.toLong()).toInt()]
}
