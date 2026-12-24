package com.taigashinohara.otonalevel100

/**
 * 最初のページで選ぶ困りごと。答えは、続くページの文言と順番、試しの1問、
 * 最初のセットの出題ジャンルに使う。保存は端末内だけ。
 */
internal enum class Worry(
    val choice: String,
    /** 最初のセットで優先するジャンル。空なら全ジャンルから選ぶ。 */
    val genres: List<String>,
    val trialId: String,
    val match: String,
    val phrase: String,
    val scene: String,
    val praise: List<String>,
) {
    MANNERS("敬語や作法に自信がなかった", listOf("敬語", "マナー"), "manner5",
        "敬語や作法が\n不安なあなたに、\nぴったりの遊園地", "お疲れ様でした",
        "帰る上司には「お疲れ様でした」。\n言葉を場面と一緒に覚えます。", RECEIVED),
    PAPERS("お金や書類の話で困った", listOf("社会・お金", "契約・法律"), "society30",
        "お金や書類で\n困ったあなたに、\nぴったりの遊園地", "会社と折半です",
        "給与明細の健康保険料は「会社と折半」。\n言葉を場面と一緒に覚えます。", RECEIVED),
    UNSURE("まだわからない", emptyList(), "society12",
        "わからないままで、\n大丈夫", "お疲れ様でした",
        "帰る上司には「お疲れ様でした」。\n言葉を場面と一緒に覚えます。",
        listOf("それで大丈夫です。\nいろいろな場面を混ぜておきます。",
            "受け取りました。\nまずは幅広く見ていきましょう。",
            "大丈夫です。\n苦手は、解きながら見つけましょう。"));

    /** ぴったりの根拠は、選んだ悩みに効くものを1つだけ。 */
    val reason: String get() = if (genres.isEmpty()) "まずは18ジャンルを、\n少しずつ見ていきましょう。"
        else "${genres.joinToString("と")}の問題を、\n${Questions.all.count { it.category in genres }}問そろえています。"
}

private val RECEIVED = listOf(
    "受け取りました。\n最初の5問に入れておきます。",
    "その場面から始めましょう。\n切符を用意しました。",
    "確かに受け取りました。\n最初の出題に組み込みます。",
)

internal enum class Step(val title: String, val note: String, val spoken: String) {
    CHOOSE("答えを選ぶ", "4つから1つ。迷ったら、\nとばしても大丈夫です。", "使い方の1つめ"),
    READ("解説を読む", "正解でも不正解でも、\n理由がすぐにわかります。", "使い方の2つめ"),
    RISE("レベルを上げる", "正解して瓶が満ちると、\nレベルが1つ上がります。", "使い方の3つめ"),
}

/** ページの並び（docs/ONBOARDING.md のページ地図）。1ページ1主張。 */
internal enum class Scene { HOOK, CHOICE, MATCH, GOAL, SCENE, STEADY, STEP1, STEP2, STEP3, TRIAL, OUTCOME, DAWN, START }

internal object Onboarding {
    /** 流れを作り替えて、もう一度見せたいときだけ上げる。 */
    const val VERSION = 1

    /** 悩みを選んだ人には、その悩みに効く価値を先に見せる。 */
    fun leaves(worry: Worry?): List<Scene> =
        if (worry == Worry.UNSURE) Scene.entries.map {
            when (it) { Scene.SCENE -> Scene.STEADY; Scene.STEADY -> Scene.SCENE; else -> it }
        } else Scene.entries

    /** 進めるページ数。選ぶ前と答える前は、結果のページへスワイプでも進めない。 */
    fun reachable(chosen: Boolean, tried: Boolean): Int = when {
        !chosen -> Scene.CHOICE.ordinal + 1
        !tried -> Scene.TRIAL.ordinal + 1
        else -> Scene.entries.size
    }

    val RIGHT = listOf("正解です。\n知っていることが、1つ見つかりました。",
        "その答えで合っています。\n門の歯が、さっそく1本入ります。", "お見事です。\n大人への最初の一歩です。")
    val MISSED = listOf("大丈夫です。\n次のページで確かめましょう。",
        "いい挑戦です。\nさっそく答え合わせをしましょう。", "ここで出会えてよかった1問です。\n理由を見にいきましょう。")
    val READY = listOf("切符に最初の印が入りました。\nつづきへどうぞ。",
        "支度が整いました。\n残りも、この調子で。", "案内はここまでです。\nここからが本番です。")
}
