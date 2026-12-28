package com.taigashinohara.otonalevel100

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener

/**
 * 記録の控え。機種を変えても続けられるように、学習の記録・らくがきちょうの足あと・自分のページを
 * 一つのファイルにまとめる。解いている途中のセットと、端末ごとに違う設定は入れない。
 *
 * 読み込みは、ファイル全体を調べ終えてから書き込む。途中で失敗したら、今の記録に戻す。
 */
internal object Backup {
    const val FILE_NAME = "大人レベル100の記録.json"
    /** 本人の控えは数百KB。まちがえて選んだ大きなファイルを読み切らないための上限。 */
    const val MAX_BYTES = 8 * 1024 * 1024
    private const val APP = "otona-level-100"
    private const val FORMAT = 1
    private const val PROGRESS = "otona_progress"
    private const val NOTEBOOK = "park_notebook"
    private const val PAGES = "park_private_pages"

    class Contents internal constructor(internal val books: Map<String, Map<String, Any>>) {
        val level: Int get() = progress["level_floor"] as? Int ?: 1
        val remembered: Int get() = MustKnow.ids.count { id ->
            (progress["q_$id"] as? String)?.let(::state)?.let(ReviewLogic::isGraduated) == true
        }
        private val progress get() = books.getValue(PROGRESS)
    }

    fun write(context: Context): String {
        val books = JSONObject()
        for (name in listOf(PROGRESS, NOTEBOOK, PAGES)) {
            val book = JSONObject()
            open(context, name).all.toSortedMap().forEach { (key, value) ->
                if (value != null && valid(name, key, value)) book.put(key, wrap(value))
            }
            books.put(name, book)
        }
        return JSONObject().put("app", APP).put("format", FORMAT).put("books", books).toString()
    }

    /** 控えとして読めなければ null。このとき端末の記録には触れていない。 */
    fun read(raw: String): Contents? = try {
        val file = JSONTokener(raw).nextValue() as? JSONObject
        if (file == null || file.optString("app") != APP || file.optInt("format") != FORMAT) null
        else {
            val books = file.getJSONObject("books")
            val contents = Contents(listOf(PROGRESS, NOTEBOOK, PAGES).associateWith { name ->
                val book = books.getJSONObject(name)
                buildMap {
                    for (key in book.keys()) {
                        // 新しい版で増えた項目は読み飛ばす。知っている項目が壊れていたら、全体を断る。
                        if (kind(name, key) == null) continue
                        val value = unwrap(book.getJSONObject(key))
                        if (value == null || !valid(name, key, value)) return null
                        put(key, value)
                    }
                }
            })
            contents.takeIf { "xp" in it.books.getValue(PROGRESS) }
        }
    } catch (_: JSONException) { null }

    /** 今の記録を控えの中身に置き換える。書き込みに失敗したら元へ戻して false。 */
    fun restore(context: Context, contents: Contents): Boolean {
        val before = contents.books.keys.associateWith { open(context, it).all.toMap() }
        if (contents.books.all { (name, book) -> replace(open(context, name), book) }) return true
        before.forEach { (name, book) -> replace(open(context, name), book) }
        return false
    }

    private fun open(context: Context, name: String) = context.getSharedPreferences(name, Context.MODE_PRIVATE)

    // 結果を確かめてから次へ進むので、apply ではなく commit を使う。
    @SuppressLint("ApplySharedPref")
    private fun replace(prefs: SharedPreferences, book: Map<String, Any?>): Boolean {
        val editor = prefs.edit().clear()
        for ((key, value) in book) when (value) {
            is Int -> editor.putInt(key, value)
            is Long -> editor.putLong(key, value)
            is Boolean -> editor.putBoolean(key, value)
            is String -> editor.putString(key, value)
            is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toSet())
        }
        return editor.commit()
    }

    private enum class Kind { INT, LONG, FLAG, TEXT, TEXTS }

    private val progressKinds = mapOf(
        Kind.INT to listOf("xp", "level_floor", "total_answered", "total_correct", "sessions_done", "book_sets",
            "disguise_offered", "evolution_path", "onboarding_done", "onboarding_page"),
        Kind.LONG to listOf("last_daily_day", "last_spot_check_day", "practiced_day", "deferred_day",
            "ticket_day", "ticket_hint", "ticket_rated"),
        Kind.FLAG to listOf("review_intro_seen"),
        Kind.TEXT to listOf("confirm_ids", "deferred_ticket", "deferred_trial", "onboarding_worry",
            "ticket_id", "ticket_opening", "ticket_preview", "story_recent"),
        Kind.TEXTS to listOf("practiced_ids", "recall_again", "ticket_stamps", "used_in_life"),
    ).flatMap { (kind, keys) -> keys.map { it to kind } }.toMap()

    private val notebookKinds = mapOf("last" to Kind.TEXT, "visit" to Kind.LONG,
        "events" to Kind.TEXTS, "fresh" to Kind.TEXTS, "read" to Kind.TEXTS, "stars" to Kind.TEXTS)

    private fun kind(book: String, key: String): Kind? = when (book) {
        PROGRESS -> progressKinds[key] ?: when {
            key.startsWith("q_") -> Kind.TEXT
            key.startsWith("recall_") -> Kind.LONG
            else -> null
        }
        NOTEBOOK -> notebookKinds[key] ?: if (key.startsWith("count-")) Kind.INT else null
        else -> if (key == "ink" || key.startsWith("page/") || key.startsWith("draft/")) Kind.TEXT else null
    }

    private fun valid(book: String, key: String, value: Any): Boolean {
        val fits = when (kind(book, key)) {
            Kind.INT -> value is Int
            Kind.LONG -> value is Long
            Kind.FLAG -> value is Boolean
            Kind.TEXT -> value is String
            Kind.TEXTS -> value is Set<*> && value.all { it is String }
            null -> false
        }
        return fits && when {
            key == "level_floor" -> value in 1..LevelSystem.MAX_LEVEL
            key == "evolution_path" -> value in OwlGrowth.PATH_NONE..OwlGrowth.PATH_COOL
            key == "disguise_offered" -> value as Int >= -1
            value is Int -> value in 0..10_000_000
            book == PROGRESS && key.startsWith("q_") -> state(value as String) != null
            key.startsWith("page/") || key.startsWith("draft/") ->
                JournalEntry.decode(value as String)?.id == key.substringAfter('/')
            else -> true
        }
    }

    private fun state(raw: String): ReviewLogic.State? {
        val parts = raw.split(",")
        if (parts.size != 3) return null
        val box = parts[0].toIntOrNull()?.takeIf { it in 0..ReviewLogic.GRADUATE_BOX } ?: return null
        val due = parts[1].toLongOrNull() ?: return null
        val streak = parts[2].toIntOrNull()?.takeIf { it >= 0 } ?: return null
        return ReviewLogic.State(box, due, streak)
    }

    private fun wrap(value: Any): JSONObject = when (value) {
        is Int -> JSONObject().put("int", value)
        // JSONの数は大きい整数を丸めることがあるので、文字で持つ。
        is Long -> JSONObject().put("long", value.toString())
        is Boolean -> JSONObject().put("flag", value)
        is Set<*> -> JSONObject().put("texts", JSONArray(value.filterIsInstance<String>().sorted()))
        else -> JSONObject().put("text", value.toString())
    }

    private fun unwrap(json: JSONObject): Any? = when (json.keys().asSequence().singleOrNull()) {
        "int" -> json.get("int") as? Int
        "long" -> (json.get("long") as? String)?.toLongOrNull()
        "flag" -> json.get("flag") as? Boolean
        "text" -> json.get("text") as? String
        "texts" -> json.getJSONArray("texts").let { list ->
            (0 until list.length()).map { list.get(it) as? String ?: return null }.toSet()
        }
        else -> null
    }
}
