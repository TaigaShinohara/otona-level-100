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
        ) + story + ending + scraps + genrePages + conversations + doodles + finds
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

    fun unlock(events: Set<String>) {
        val old = ids("events")
        val fresh = events - old
        if (fresh.isNotEmpty()) prefs.edit {
            putStringSet("events", old + fresh)
            putStringSet("fresh", fresh)
        }
    }

    fun visited(today: Long) {
        val previous = prefs.getLong("visit", today)
        if (today - previous >= 2) unlock(setOf("back"))
        prefs.edit { putLong("visit", today) }
    }

    fun used(count: Int) {
        if (count > 0) unlock(if (count > 1) setOf("life", "life2") else setOf("life"))
    }

    fun answer(q: Question, right: Boolean, previous: ReviewLogic.State?, streak: Int,
               graduated: Boolean, attempted: Int, correct: Int, mode: Int) {
        val field = fields.firstOrNull { it.genre == q.category }
        val events = mutableSetOf(if (right) "right" else "miss")
        if (field != null) {
            val key = "count-${field.key}"
            val count = prefs.getInt(key, 0) + 1
            prefs.edit { putInt(key, count) }
            if (count >= 2) events += "repeat-${field.key}"
            if (count >= 10) events += "focus"
        }
        if (q.type == QType.CARD) {
            events += "card"
            if (!right) events += "forgot"
        }
        if (mode == 1) events += "weak"
        if (previous != null) {
            events += "review"
            if (previous.streak == 0) events += if (right) "recovered" else "twice"
        }
        if (graduated) events += "graduated"
        if (streak >= 3) events += "three"
        if (streak >= 5) events += "five"
        for (n in listOf(10, 50, 100, 200, 300, 500)) if (attempted >= n) events += "a$n"
        for (n in listOf(10, 50, 100)) if (correct >= n) events += "r$n"
        unlock(events)
    }

    fun finish(results: String, daily: Boolean) {
        val hits = results.count { it == '1' }
        val misses = results.count { it == '0' }
        if (hits + misses == 0) return
        unlock(buildSet {
            if ('-' in results) add("skip")
            if (hits == results.length) add("perfect")
            if (hits == 0 && misses == results.length) add("zero")
            if (hits >= 2 && misses == 1 && hits + misses == results.length) add("near")
            if (daily && results.length == 3) add("short")
        })
    }

    fun genreTip(genre: String, level: Int): String? {
        val key = fields.find { it.genre == genre }?.key ?: return null
        return available(level).lastOrNull { it.id == "tip-$key" || it.id == "use-$key" }?.id
    }

    fun suggestion(level: Int): Leaf? {
        val unread = available(level).filterNot { it.id in seen }
        if ("promise" !in seen) return unread.firstOrNull()
        if (level == 100) unread.firstOrNull { it.section == "終章" }?.let { return it }
        if (last == "found") unread.firstOrNull { it.id == "decoy" }?.let { return it }
        val fresh = ids("fresh")
        return unread.firstOrNull { it.event in fresh } ?: unread.firstOrNull()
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
