package com.taigashinohara.otonalevel100

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit

/** On-device progress: XP, per-question Leitner state, totals. No account, no network. */
class ProgressStore(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("otona_progress", Context.MODE_PRIVATE)

    // Self-reported use outside the app is independent of scores and review intervals.
    fun usedIds(): Set<String> = prefs.getStringSet("used_in_life", emptySet()).orEmpty().toSet()

    fun toggleUsed(id: String) {
        val ids = usedIds()
        prefs.edit { putStringSet("used_in_life", if (id in ids) ids - id else ids + id) }
    }

    // Optional recall of a different situation. Never alters quiz XP or graduation.
    fun recallDay(id: String) = prefs.getLong("recall_$id", 0L)

    fun planRecall(id: String, today: Long, independently: Boolean) {
        prefs.edit {
            putLong("recall_$id", today + if (independently) 7 else 1)
            putRecallAgain(id, independently)
        }
    }

    /** 「思い出す練習」での自己評価。期日の来ていた場面だけを、今日の分として数える。 */
    internal fun rateRecall(id: String, today: Long, independently: Boolean) {
        if (recallDay(id) in 1..today) prefs.edit { putPracticed(id, today) }
        if (independently) creditRecall(id, today)
        planRecall(id, today, independently)
    }

    /**
     * 選択肢なしで思い出せたら、期日の来ている復習を1回済ませたことにする。
     * 自己評価なので加点はなく、卒業の回だけは必ず問題を解いて決める。
     */
    private fun creditRecall(id: String, today: Long) {
        val state = stateFor(id)?.takeIf { ReviewLogic.isDue(it, today) } ?: return
        val next = ReviewLogic.onAnswer(state, true, today)
        if (!ReviewLogic.isGraduated(next)) saveState(id, next)
    }

    private fun recallAgain(): Set<String> = prefs.getStringSet("recall_again", null).orEmpty()

    private fun SharedPreferences.Editor.putRecallAgain(id: String, independently: Boolean) {
        putStringSet("recall_again", if (independently) recallAgain() - id else recallAgain() + id)
    }

    private fun practiced(day: Long): Set<String> =
        if (prefs.getLong("practiced_day", -1) == day) prefs.getStringSet("practiced_ids", null).orEmpty()
        else emptySet()

    private fun SharedPreferences.Editor.putPracticed(id: String, day: Long) {
        val ids = practiced(day) + id
        putLong("practiced_day", day)
        putStringSet("practiced_ids", ids)
    }

    internal fun ticket(day: Long): Question? =
        if (prefs.getLong("ticket_day", -1) == day)
            prefs.getString("ticket_id", null)?.let(Questions::byId)
        else null

    internal fun preview(day: Long) = if (ticket(day) == null) ParkLetters.preview(day)
        else prefs.getString("ticket_preview", null) ?: ParkLetters.preview(day)

    private fun recentStories() = prefs.getString("story_recent", null).orEmpty().split(",").filter { it.isNotEmpty() }

    internal fun opening(day: Long) = if (ticket(day - 1) == null) ParkLetters.opening(day)
        else prefs.getString("ticket_opening", null) ?: ParkLetters.opening(day)

    // 今日の切符を受け取ったあとも、保留した昨日の一枚は日付が変わるまで有効。
    internal fun dueTicket(day: Long): Question? {
        if (prefs.getLong("ticket_rated", -1) == day) return null
        if (prefs.getLong("deferred_day", -1) == day)
            return prefs.getString("deferred_ticket", null)?.let(Questions::byId)
        return ticket(day - 1)
    }

    /**
     * 今日の「思い出す練習」。期日が来た場面がいくつあっても、一日に[RECALLS_PER_DAY]問まで。
     * 昨日の切符、思い出せなかった場面、期日の古い順に選び、残りは次の日に回す。
     */
    internal fun scheduled(items: List<Question>, day: Long): List<Question> {
        val pending = dueTicket(day)?.id
        val again = recallAgain()
        val dates = items.associate { it.id to recallDay(it.id) }
        return items.filter { it.id == pending || dates.getValue(it.id) in 1..day }
            .sortedWith(compareBy({ it.id != pending }, { it.id !in again }, { dates.getValue(it.id) }))
            .take(maxOf(0, RECALLS_PER_DAY - practiced(day).size))
    }

    internal fun stampedIds(): Set<String> = prefs.getStringSet("ticket_stamps", null).orEmpty().toSet()

    internal fun ticketHinted(day: Long) = prefs.getLong("ticket_hint", -1) == day

    internal fun markHint(day: Long) = prefs.edit { putLong("ticket_hint", day) }

    internal fun rateTicket(id: String, day: Long, independent: Boolean) {
        if (independent) creditRecall(id, day)
        prefs.edit {
            putLong("ticket_rated", day)
            putLong("recall_$id", day + if (independent) 7 else 1)
            putRecallAgain(id, independent)
            putPracticed(id, day)
            if (independent) putStringSet("ticket_stamps", stampedIds() + id)
        }
    }

    fun recallOrder(items: List<Question>, today: Long): List<Question> {
        if (items.isEmpty()) return emptyList()
        val start = Math.floorMod(today, items.size.toLong()).toInt()
        val rotated = items.drop(start) + items.take(start)
        // Read each date only once. Equal dates keep the daily rotation.
        val dates = rotated.associate { it.id to recallDay(it.id) }
        val first = dueTicket(today)?.id
        return rotated.sortedBy { q ->
            val due = dates.getValue(q.id)
            when {
                q.id == first -> Long.MIN_VALUE
                due == 0L -> today
                due <= today -> due - 1
                else -> due
            }
        }
    }

    // --- Onboarding (docs/ONBOARDING.md). Finishing it and answering the first
    // question are separate facts: the latter is totalAnswered / the session. ---

    internal var deferredTrialId: String?
        get() = prefs.getString("deferred_trial", null)
        set(v) = prefs.edit { putString("deferred_trial", v) }

    var onboardingPage: Int
        get() = prefs.getInt("onboarding_page", 0)
        set(v) = prefs.edit { putInt("onboarding_page", v) }

    internal var worry: Worry?
        get() = Worry.entries.find { it.name == prefs.getString("onboarding_worry", null) }
        set(v) = prefs.edit { putString("onboarding_worry", v?.name) }

    /** People who already have a record here never see it, even after an update. */
    val needsOnboarding: Boolean
        get() = prefs.getInt("onboarding_done", 0) < Onboarding.VERSION &&
            (onboardingPage > 0 || (totalAnswered == 0 && !hasSession()))

    fun finishOnboarding() = prefs.edit {
        putInt("onboarding_done", Onboarding.VERSION)
        remove("onboarding_page")
    }

    var xp: Int
        get() = prefs.getInt("xp", 0)
        set(v) = prefs.edit().putInt("xp", v).apply()

    var totalAnswered: Int
        get() = prefs.getInt("total_answered", 0)
        set(v) = prefs.edit().putInt("total_answered", v).apply()

    var totalCorrect: Int
        get() = prefs.getInt("total_correct", 0)
        set(v) = prefs.edit().putInt("total_correct", v).apply()

    /** 変装の選択は、選べるようになった最初の結果でだけ出す。同じ結果を開き直したときは残す。 */
    internal fun offerDisguise(): Boolean {
        val offered = prefs.getInt("disguise_offered", -1)
        if (offered == -1) prefs.edit { putInt("disguise_offered", notebookSets) }
        return offered == -1 || offered == notebookSets
    }

    var sessionsDone: Int
        get() = prefs.getInt("sessions_done", 0)
        set(v) = prefs.edit().putInt("sessions_done", v).apply()

    /** Epoch day of the last completed daily set, -1 if none. */
    var lastDailyDay: Long
        get() = prefs.getLong("last_daily_day", -1L)
        set(v) = prefs.edit().putLong("last_daily_day", v).apply()

    /**
     * 以前は復習の説明を1回見たあとに隠すため使っていた。
     * 説明は毎回出すようにしたので、もう読まない。保存済みの値は消さない。
     */
    var reviewIntroSeen: Boolean
        get() = prefs.getBoolean("review_intro_seen", false)
        set(v) = prefs.edit().putBoolean("review_intro_seen", v).apply()

    /**
     * Highest level ever reached (design v1.3 §3.5 migration rule): when the
     * XP curve changes, levels are recomputed but never lowered, so the
     * reached level is kept as a floor.
     */
    var levelFloor: Int
        get() = prefs.getInt("level_floor", 1)
        set(v) = prefs.edit().putInt("level_floor", v).apply()

    /**
     * 今のレベル。Lv.100だけは、必修を[MustKnow.EXIT]問覚えるまで開かない。
     * 一度着いた人を戻すことはない。
     */
    internal fun levelFor(points: Int): Int {
        val level = LevelSystem.levelForXp(points, levelFloor)
        val waiting = level == LevelSystem.MAX_LEVEL && levelFloor < level &&
            MustKnow.remembered(allStates()) < MustKnow.EXIT
        return if (waiting) level - 1 else level
    }

    /** ポイントは足りていて、覚えた必修の数だけを待っているか。 */
    internal val waitingAtExit: Boolean
        get() = levelFor(xp) == LevelSystem.MAX_LEVEL - 1 && LevelSystem.levelForXp(xp) == LevelSystem.MAX_LEVEL

    /**
     * Adds XP and raises [levelFloor] in a single atomic edit, so the two
     * values can never be persisted out of step. Returns the XP actually added.
     */
    fun addXp(isReview: Boolean, streakAfter: Int): Int {
        val gain = LevelSystem.xpGain(isReview, streakAfter, levelFor(xp))
        val total = xp + gain
        prefs.edit().putInt("xp", total).putInt("level_floor", levelFor(total)).apply()
        return gain
    }

    /** Mascot evolution path (v0.14.0): 0 undecided / 1 cute / 2 cool. */
    var evolutionPath: Int
        get() = prefs.getInt("evolution_path", 0)
        set(v) = prefs.edit().putInt("evolution_path", v).apply()

    /**
     * 端末AIの確定状態キャッシュ（v0.22.0）：""=未確定 /
     * "available" / "needs_download" / "unavailable"。
     * 確定状態では状態確認APIの呼び出しを省く（組み込みガイドの型）。
     */
    var aiStatusCache: String
        get() = prefs.getString("ai_status_cache", "") ?: ""
        set(v) = prefs.edit().putString("ai_status_cache", v).apply()

    fun stateFor(id: String): ReviewLogic.State? {
        val raw = prefs.getString("q_$id", null) ?: return null
        val parts = raw.split(",")
        if (parts.size != 3) return null
        // Guarded parse (v0.9.0 audit): corrupted data must not crash the app.
        val box = parts[0].toIntOrNull() ?: return null
        val due = parts[1].toLongOrNull() ?: return null
        val streak = parts[2].toIntOrNull() ?: return null
        return ReviewLogic.State(box, due, streak)
    }

    fun saveState(id: String, state: ReviewLogic.State) {
        prefs.edit().putString("q_$id", "${state.box},${state.dueDay},${state.streak}").apply()
    }

    // --- Spot-check confirmations (v0.18.0, design review 案1): graduated
    // questions that missed a spot check. They stay graduated (the shelf
    // keeps its books); the flag only marks "awaiting a confirmation
    // answer" so a repeat miss reschedules instead of demoting. ---
    private fun confirmIdSet(): Set<String> =
        prefs.getString("confirm_ids", "")?.split(",")?.filter { it.isNotEmpty() }?.toSet() ?: emptySet()

    fun confirmationIds(): Set<String> = confirmIdSet()

    fun isConfirm(id: String): Boolean = id in confirmIdSet()

    var lastSpotCheckDay: Long
        get() = prefs.getLong("last_spot_check_day", Long.MIN_VALUE)
        set(v) = prefs.edit().putLong("last_spot_check_day", v).apply()

    fun setConfirm(id: String, on: Boolean) {
        val set = confirmIdSet().toMutableSet()
        if (on) set += id else set -= id
        prefs.edit().putString("confirm_ids", set.joinToString(",")).apply()
    }

    fun allStates(): Map<String, ReviewLogic.State> =
        Questions.pool.mapNotNull { q -> stateFor(q.id)?.let { q.id to it } }.toMap()

    // --- Session persistence (UX review IR-4: a session must survive rotation
    // and tab/back interruptions, so the result screen is always reachable). ---

    /** One session question with its (possibly shuffled) choice order. */
    data class SavedItem(val qid: String, val order: List<Int>)

    data class SavedSession(
        val items: List<SavedItem>,
        val index: Int,
        val correct: Int,
        val xp: Int,
        val streak: Int,
        val startXp: Int,
        val mode: Int, // 0 daily, 1 weak-only, 2 due-review, 3 genre
        val answered: Boolean,
        val chosen: Int, // shuffled choice index, or card: 1 remembered / 0 not; -1 none
        val counted: Boolean,
        // Result-screen growth (v0.17.0): graduated count per category at
        // session start (Questions.categories order), and per-item results
        // as a "101-.." string aligned with items (a hyphen is a skip).
        val startGrads: List<Int> = emptyList(),
        val results: String = "",
        val startLevel: Int? = null,
        val cardRevealed: Boolean = false,
        val lastAnswerDay: Long? = null,
        val reactions: Set<String> = emptySet(),
        val currentReaction: String? = null,
        val recallId: String? = null,
        val practice: Boolean = false,
        val independent: Boolean = false,
        /** 終えたとき、その日の日課がもう済んでいたセット。 */
        val extra: Boolean = false
    )

    // Older installs recorded daily sets only. Never estimate unrecorded sets.
    val notebookSets get() = prefs.getInt("book_sets", sessionsDone)
    val notebookFound get() = levelFor(xp) >= 5 || notebookSets >= 2

    fun saveSession(s: SavedSession, completed: Boolean = false) {
        prefs.edit()
            .also { editor ->
                if (completed && !prefs.getBoolean("s_counted", false) && s.results.any { it == '0' || it == '1' }) {
                    editor.putInt("book_sets", notebookSets + 1)
                    if (s.mode == 0) {
                        editor.putInt("sessions_done", sessionsDone + 1)
                        // Closing an explanation, skipping and reopening are not answers.
                        s.lastAnswerDay?.let { day ->
                            editor.putLong("last_daily_day", day)
                            // 初回の日課で渡した切符を固定。おかわりで差し替えない。
                            if (lastDailyDay != day && day == today()) {
                                val answered = s.items.mapIndexedNotNull { i, item ->
                                    Questions.byId(item.qid)?.let { it to (s.results.getOrNull(i) ?: '-') }
                                }
                                val ticket = learningRecap(answered.map { it.first },
                                    answered.map { it.second }.toCharArray()).firstOrNull()
                                if (ticket != null) {
                                    dueTicket(day)?.let { previous ->
                                        editor.putLong("deferred_day", day).putString("deferred_ticket", previous.id)
                                    }
                                    editor.putLong("ticket_day", day).putString("ticket_id", ticket.id)
                                    val due = recallDay(ticket.id)
                                    if (due == 0L) editor.putLong("recall_${ticket.id}", day + 1)
                                    val story = ParkPost.write(day, ticket, s.results, levelFor(xp),
                                        sessionsDone, stampedIds().size, usedIds().size, recentStories())
                                    editor.putString("ticket_preview", story.preview).putString("ticket_opening", story.opening)
                                        .putString("story_recent", (recentStories() + story.id).takeLast(ParkPost.REST).joinToString(","))
                                }
                            }
                        }
                    }
                }
            }
            .putString("s_items", s.items.joinToString(";") { it.qid + ":" + it.order.joinToString(",") })
            .putInt("s_index", s.index).putInt("s_correct", s.correct).putInt("s_xp", s.xp)
            .putInt("s_streak", s.streak).putInt("s_startXp", s.startXp).putInt("s_mode", s.mode)
            .putBoolean("s_cardRevealed", s.cardRevealed)
            .putLong("s_answer_day", s.lastAnswerDay ?: Long.MIN_VALUE)
            .putStringSet("s_reactions", s.reactions.toSet())
            .putString("s_reaction", s.currentReaction)
            .putString("s_recall", s.recallId)
            .putBoolean("s_practice", s.practice)
            .putBoolean("s_independent", s.independent).putBoolean("s_extra", s.extra)
            .putBoolean("s_answered", s.answered).putInt("s_chosen", s.chosen)
            .putBoolean("s_counted", s.counted)
            .putString("s_startGrads", s.startGrads.joinToString(","))
            .putString("s_results", s.results)
            .putInt("s_startLevel", s.startLevel ?: 0)
            .apply()
    }

    fun loadSession(): SavedSession? {
        val raw = prefs.getString("s_items", null) ?: return null
        if (raw.isBlank()) return null
        val items = raw.split(";").map { part ->
            val kv = part.split(":")
            // 壊れた項目も位置を保つ（results は位置対応）。復元側で未解決IDとして除かれる。
            if (kv.size != 2) return@map SavedItem("", emptyList())
            val order = if (kv[1].isBlank()) emptyList()
                else kv[1].split(",").mapNotNull { it.toIntOrNull() }
            SavedItem(kv[0], order)
        }
        if (items.isEmpty()) return null
        return SavedSession(
            items,
            prefs.getInt("s_index", 0), prefs.getInt("s_correct", 0), prefs.getInt("s_xp", 0),
            prefs.getInt("s_streak", 0), prefs.getInt("s_startXp", 0), prefs.getInt("s_mode", 0),
            prefs.getBoolean("s_answered", false), prefs.getInt("s_chosen", -1),
            prefs.getBoolean("s_counted", false),
            prefs.getString("s_startGrads", "")?.split(",")?.mapNotNull { it.toIntOrNull() } ?: emptyList(),
            prefs.getString("s_results", "") ?: "",
            prefs.getInt("s_startLevel", 0).takeIf { it in 1..LevelSystem.MAX_LEVEL },
            prefs.getBoolean("s_cardRevealed", false),
            // A legacy completed daily has a recorded date. Never guess one for an unfinished set.
            if (prefs.contains("s_answer_day")) prefs.getLong("s_answer_day", Long.MIN_VALUE)
                .takeUnless { it == Long.MIN_VALUE }
            else lastDailyDay.takeIf { it >= 0 && prefs.getBoolean("s_counted", false) && prefs.getInt("s_mode", 0) == 0 },
            prefs.getStringSet("s_reactions", emptySet()).orEmpty().toSet(),
            prefs.getString("s_reaction", null),
            prefs.getString("s_recall", null),
            prefs.getBoolean("s_practice", false),
            prefs.getBoolean("s_independent", false),
            prefs.getBoolean("s_extra", false)
        )
    }

    fun clearSession() {
        prefs.edit()
            .remove("s_answer_day").remove("s_reactions").remove("s_reaction").remove("s_recall").remove("s_practice").remove("s_independent").remove("s_extra")
            .remove("s_items").remove("s_index").remove("s_correct").remove("s_xp")
            .remove("s_streak").remove("s_startXp").remove("s_mode")
            .remove("s_cardRevealed").remove("s_answered").remove("s_chosen").remove("s_counted")
            .remove("s_startGrads").remove("s_results").remove("s_startLevel")
            .apply()
    }

    fun hasSession(): Boolean = prefs.getString("s_items", null)?.isNotBlank() == true

    companion object {
        const val RECALLS_PER_DAY = 3

        /** Local calendar day (IR2-1). Stored dueDay values from before this
         *  change were UTC days, so they may shift by at most one day, once. */
        fun today(): Long = LocalDay.today()
    }
}
