package com.taigashinohara.otonalevel100

import android.content.Context
import androidx.core.content.edit
import org.json.JSONObject
import java.util.UUID

/** Local pages are independent of scores. Each has its own recoverable draft. */
internal data class JournalEntry(
    val id: String = UUID.randomUUID().toString(),
    val date: Long = ProgressStore.today(),
    val level: Int,
    val name: String = "",
    val pen: Writer = Writer.N,
    val body: String = "",
    val question: String = "",
    val farewell: Boolean = false
) {
    val heading get() = when {
        farewell -> "次の誰かへ"
        question.isNotEmpty() -> Questions.byId(question)?.category ?: "貼った問題"
        else -> "自由帳"
    }

    fun encode(): String = JSONObject().apply {
        put("id", id); put("date",date); put("level",level); put("name",name)
        put("pen",pen.name); put("body",body); put("question",question); put("farewell",farewell)
    }.toString()

    companion object {
        fun decode(raw: String): JournalEntry? = try {
            val json = JSONObject(raw)
            JournalEntry(json.getString("id"), json.getLong("date"), json.getInt("level"),
                json.optString("name"), Writer.entries.find { it.name == json.optString("pen") } ?: Writer.N,
                json.optString("body"), json.optString("question"), json.optBoolean("farewell"))
        } catch (_: org.json.JSONException) { null }
    }
}

internal class JournalStore(context: Context) {
    private val prefs = context.getSharedPreferences("park_private_pages", Context.MODE_PRIVATE)

    init {
        // Keep signatures only on the pages and drafts that the writer signed.
        if (prefs.contains("signature")) prefs.edit { remove("signature") }
    }

    fun entries(drafts: Boolean = false): List<JournalEntry> {
        val prefix = if (drafts) "draft/" else "page/"
        return prefs.all.mapNotNull { (key, value) ->
            if (key.startsWith(prefix) && value is String) JournalEntry.decode(value) else null
        }.sortedByDescending { it.date }
    }
    fun newPage(level: Int, question: String = "", farewell: Boolean = false) =
        JournalEntry(level = level,
            pen = Writer.entries.find { it.name == prefs.getString("ink", null) } ?: Writer.N,
            question = question, farewell = farewell)

    fun draft(entry: JournalEntry) = prefs.edit { putString("draft/" + entry.id, entry.encode()) }
    fun save(entry: JournalEntry) = prefs.edit {
        putString("page/" + entry.id, entry.encode())
        putString("ink",entry.pen.name)
        remove("draft/" + entry.id)
    }
    fun delete(id: String, draftOnly: Boolean) = prefs.edit {
        remove("draft/$id")
        if (!draftOnly) remove("page/$id")
    }
}
