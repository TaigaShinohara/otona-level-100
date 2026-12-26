package com.taigashinohara.otonalevel100

/** 選んだ場面の問題をそのまま1問目にする。ジャンルが空なら残りは全ジャンルから。 */
internal enum class Worry(val choice: String, val genres: List<String>, val trialId: String) {
    MANNERS("上司を見送るとき", listOf("敬語", "マナー"), "keigo2"),
    PAPERS("給与明細を見たとき", listOf("社会・お金", "契約・法律"), "society8"),
    UNSURE("まだわからない", emptyList(), "society12"),
}

internal enum class Scene { HOOK, CHOICE, TRIAL, OUTCOME }

internal object Onboarding {
    /** すでに見終えた人には、短縮後も再表示しない。 */
    const val VERSION = 1

    /** 旧13ページ版の保存値にも対応。採点済みなら保存した問題の解説を優先する。 */
    fun resume(savedPage: Int, chosen: Boolean, tried: Boolean): Scene = when {
        tried -> Scene.OUTCOME
        savedPage <= 0 -> Scene.HOOK
        !chosen || savedPage == 1 -> Scene.CHOICE
        else -> Scene.TRIAL
    }

    /** スワイプでも未回答の解説へは進めない。 */
    fun reachable(chosen: Boolean, tried: Boolean): Int = when {
        tried -> Scene.entries.size
        chosen -> Scene.TRIAL.ordinal + 1
        else -> Scene.CHOICE.ordinal + 1
    }
}
