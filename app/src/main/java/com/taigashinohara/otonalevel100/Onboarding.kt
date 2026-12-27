package com.taigashinohara.otonalevel100

/** 1問目の場面から、同じ夜の出来事を追う。3問で切り上げても一区切りつく順にする。 */
internal enum class Worry(
    val choice: String,
    val genres: List<String>,
    val trialId: String,
    private vararg val continuation: Pair<String, String>,
) {
    MANNERS("上司を見送るとき", listOf("敬語", "マナー"), "keigo2",
        "keigo39" to "見送ったとたん、取引先から電話が入る。",
        "manner17" to "資料を確認して答えた。そろそろ電話を切ろう。",
        "keigo14" to "報告すると、上司から資料送付の依頼が届く。",
        "manner10" to "資料を添付した。あとは件名を入れて送信。",
    ),
    PAPERS("給与明細を見たとき", listOf("社会・お金", "契約・法律"), "society8",
        "society49" to "明細の次の行にも、保険料がある。",
        "society25" to "介護保険料の欄は、まだ空っぽだ。",
        "society1" to "保険料の下に、所得税と書いてある。",
        "society10" to "最後の欄は住民税。いつの分だろう？",
    ),
    UNSURE("まだわからない", emptyList(), "society12",
        "food1" to "売店を出て、弁当のラベルに目をやる。",
        "health10" to "観覧車の下の手洗い場に寄っていこう。",
        "life5" to "休憩所のレンジで弁当を温めよう。",
        "manner9" to "月を眺めて、いよいよいただきます。",
    );

    private val ids = listOf(trialId) + continuation.map { it.first }

    fun firstSet(size: Int): List<Question>? {
        if (size != 3 && size != ids.size) return null
        return ids.take(size).map { Questions.byId(it) ?: return null }
    }

    /** 旧版の途中データには、別の筋書きの語りを重ねない。 */
    fun transition(savedIds: List<String>, index: Int): String? {
        if (savedIds.size != 3 && savedIds.size != ids.size) return null
        if (savedIds != ids.take(savedIds.size) || index !in 1..savedIds.lastIndex) return null
        return continuation[index - 1].second
    }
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
