package com.taigashinohara.otonalevel100

/**
 * 必修：Lv.100になるまでに一度は出会ってほしい問題（docs/MUST_KNOW.md）。
 *
 * 仮の一覧で、使いながら入れ替える。外すときは番号を消し、足すときは番号を書くだけでよい。
 * 学習の記録は問題ごとに残っているので、入れ替えても消えない。
 * 100問を大きく超えると、Lv.100までに出会いきれなくなる。
 */
object MustKnow {
    private val numbers: Map<String, List<Int>> = mapOf(
        "keigo" to listOf(1, 2, 3, 4, 7, 9, 14, 15, 18, 19, 23, 51, 53, 55),
        "manner" to listOf(2, 3, 7, 12, 15, 18, 20, 21, 22, 24, 25, 32, 54, 58),
        "kanji" to listOf(1, 3, 5, 10, 31, 40, 49),
        "sign" to listOf(3, 5, 12, 19, 37, 55, 60),
        "society" to listOf(1, 4, 5, 8, 9, 11, 27, 30, 40, 51),
        "digital" to listOf(1, 2, 3, 5, 6, 11, 13),
        "safety" to listOf(1, 3, 6, 7, 8, 10, 11, 13, 20),
        "food" to listOf(1, 2, 12),
        "proverb" to listOf(20),
        "health" to listOf(1, 7, 8, 17, 18, 20),
        "geo" to listOf(19),
        "life" to listOf(2, 8, 11, 18, 20),
        "law" to listOf(1, 2, 3, 4, 5, 20),
        "sci" to listOf(1),
        "biz" to listOf(1, 4, 5),
        "num" to listOf(13, 15),
        "econ" to listOf(1, 2, 7),
        "kata" to listOf(8),
    )

    val ids: Set<String> = numbers.flatMap { (genre, list) -> list.map { "$genre$it" } }.toSet()

    /** 必修のうち、卒業まで進んだ数。 */
    fun remembered(states: Map<String, ReviewLogic.State>): Int =
        ids.count { id -> states[id]?.let(ReviewLogic::isGraduated) == true }

    /** 出口が開くまでに覚えたい必修の数。レベルは解いた量で進むが、最後の一つだけは覚えた量で決まる。 */
    const val EXIT = 80

    /** 復習がこの数を超えてたまったら、新しい必修を1問減らして復習に回す。 */
    const val BUSY_REVIEWS = 10

    /**
     * まだ出会っていない必修のために空けておく問題数。復習で全部の枠が埋まる日が続くと、
     * 新しい必修にいつまでも出会えないため。5問なら2問、3問なら1問。
     */
    fun slots(size: Int, dueReviews: Int): Int {
        val slots = if (size >= 5) 2 else if (size >= 3) 1 else 0
        return if (dueReviews > BUSY_REVIEWS) maxOf(0, slots - 1) else slots
    }
}
