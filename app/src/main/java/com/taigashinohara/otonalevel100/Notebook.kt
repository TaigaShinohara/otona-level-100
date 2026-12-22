package com.taigashinohara.otonalevel100

import android.content.Context
import androidx.core.content.edit

internal enum class Writer(val sign: String, val ink: String, val tool: String) {
    N("No.17", "#243641", "黒ボールペン"),
    H("ひまわり", "#97470C", "橙の色鉛筆"),
    R("反抗期", "#A02A25", "赤マーカー"),
    M("メガネ", "#185783", "青インク"),
    S("ねぼすけ", "#555146", "鉛筆"),
    X("名無し", "#55505D", "薄墨")
}

internal data class Leaf(
    val id: String, val section: String, val title: String, val author: Writer, val body: String,
    val level: Int = 1, val event: String? = null, val reply: Pair<Writer, String>? = null,
    val after: String? = null
)

internal object Notebook {
    val pages by lazy {
        listOf(
            Leaf("cover", "序章", "みんなのらくがきちょう", Writer.S, "おえかきは、うらまでつかってね。"),
            Leaf("sun", "序章", "おひさまの絵", Writer.H, "赤い色鉛筆が短くなるまで、朝を描いた。", reply = Writer.S to "朝って、こんな色だっけ。"),
            Leaf("secret", "序章", "このページを見つけた君へ", Writer.N,
                "ここから先を、絶対にあいつに見せるな。\n\n僕のゴンドラには僕しかいない。でも昨日、ここに描いた太陽に、今朝は顔がついてた。\n\n君にも見える？",
                reply = Writer.H to "見えるよ。窓の向こうに誰もいなくても、ここなら会える。"),
            Leaf("proof", "序章", "六つの筆跡", Writer.M,
                "別々の夢にいる僕らに共通するのは、この一冊だけ。管理人はただの落書きだと思ってる。\n\n表紙はそのままにしておこう。",
                reply = Writer.R to "あの鳥のヒゲを描いたのは俺。消すなよ。"),
            Leaf("promise", "序章", "約束", Writer.X,
                "門の前で途方に暮れたら、ここへ戻っておいで。\n\n答えを一つ覚えた人は、次の誰かに覚え方を残す。それがこの帳面の約束。")
        )
    }
}

internal class NotebookStore(context: Context) {
    private val prefs = context.getSharedPreferences("park_notebook", Context.MODE_PRIVATE)
    private fun ids(key: String) = prefs.getStringSet(key, emptySet()).orEmpty()
    val seen get() = ids("read")
    val stars get() = ids("stars")
    val last get() = prefs.getString("last", null)
    fun read(id: String) = prefs.edit {
        putString("last", id)
        putStringSet("read", seen + id)
    }
    fun star(id: String) = prefs.edit {
        putStringSet("stars", if (id in stars) stars - id else stars + id)
    }

    fun available(level: Int): List<Leaf> {
        val events = ids("events")
        val read = seen
        return Notebook.pages.filter {
            level >= it.level && (it.event == null || it.event in events) &&
                (it.after == null || it.after in read)
        }
    }
}
