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

    fun result(correct: Int, attempted: Int, skipped: Int): String = when {
        attempted == 0 -> when {
            this == DEFEATED -> "お帰りですか？ 結構なことです。"
            this >= HOSTILE -> "そうだ。何も答えずに引き返せ。"
            else -> "そうそう、答えずに遊んでいよう。"
        }
        skipped == 0 && correct == attempted -> when {
            this == DEFEATED -> "全問正解。心よりお祝い申し上げ……たくもございません。"
            this >= FRACTURE -> "全問正解だと！？ 門が……門が開いてしまう！"
            this >= HOSTILE -> "全問正解だと？ 採点機まで裏切ったか！"
            this >= ANNOYED -> "全問正解……？ だれがこんな問題を仕込んだ。"
            else -> "全問正解？ ……もう一回数え直していい？"
        }
        correct == 0 -> wrong
        else -> gate
    }
}
