package com.taigashinohara.otonalevel100

import java.text.Normalizer

/** 困ったその場で引く、言葉での検索。まだ出会っていない問題も探せる。 */
internal object QuestionSearch {
    const val LIMIT = 20

    /** 全角と半角、大文字と小文字、ひらがなとカタカナの違いを気にせず探す。 */
    fun fold(text: String): String = buildString {
        for (c in Normalizer.normalize(text, Normalizer.Form.NFKC).lowercase())
            append(if (c in 'ァ'..'ヶ') c - ('ァ' - 'ぁ') else c)
    }

    private val index by lazy {
        Questions.pool.map { q ->
            Entry(q, fold(q.answerText + " " + q.prompt),
                fold(listOf(q.category, q.scene, q.applicationAnswer, q.explanation, q.everydayUse).joinToString(" ")))
        }
    }

    private class Entry(val question: Question, val head: String, val body: String)

    /** 空白で区切った語をすべて含む問題。問いと答えに出てくるものを先に並べる。 */
    fun find(query: String): List<Question> {
        val words = fold(query).split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        return index.filter { entry -> words.all { it in entry.head || it in entry.body } }
            .sortedBy { entry -> words.count { it !in entry.head } }
            .map { it.question }
    }
}
