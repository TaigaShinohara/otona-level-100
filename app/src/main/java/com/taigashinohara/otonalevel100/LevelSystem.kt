package com.taigashinohara.otonalevel100

/** Adult level 1..100 and its XP curve (design v1.3 §1/§3.5). Levels never go down. */
object LevelSystem {
    const val MAX_LEVEL = 100
    const val XP_NEW_CORRECT = 10
    // v0.18.0 (design review 案2): review corrects earn the same as new
    // ones — mastery must not slow the level down.
    const val XP_REVIEW_CORRECT = 10
    const val XP_STREAK_BONUS = 5
    // v0.18.0 (案7 序盤ブースト): while the player is a beginner (below
    // BEGINNER_LEVEL), every counted correct answer earns a bonus so the
    // first evolution arrives within the first few days.
    const val XP_BEGINNER_BONUS = 5
    const val BEGINNER_LEVEL = 10

    /**
     * XP needed to advance from [level] to level+1. v0.19.0 (user request): retuned so a steady daily player
     * (one 5-question set a day, roughly 45 XP/day) reaches the top rank in
     * about 3 months — the v1.3 curve (10,350 XP, ~8.5 months) made Lv.100
     * feel out of sight. Total to Lv100 is now 4,140 XP. The floor rule in
     * [levelForXp] keeps existing players from ever dropping.
     */
    fun xpToNext(level: Int): Int = when {
        level >= MAX_LEVEL -> 0
        level < 10 -> 20
        level < 25 -> 28
        level < 45 -> 36
        level < 65 -> 44
        level < 85 -> 52
        else -> 60
    }

    /**
     * XP for one counted correct answer: base (review/new), +streak bonus on
     * every 3rd correct in a row ([streakAfter] already includes this answer),
     * +beginner bonus while [levelBefore] is below [BEGINNER_LEVEL].
     */
    fun xpGain(isReview: Boolean, streakAfter: Int, levelBefore: Int): Int {
        var gain = if (isReview) XP_REVIEW_CORRECT else XP_NEW_CORRECT
        if (streakAfter % 3 == 0) gain += XP_STREAK_BONUS
        if (levelBefore < BEGINNER_LEVEL) gain += XP_BEGINNER_BONUS
        return gain
    }

    /** Result of [addXp]: new total XP and the never-decrease level floor. */
    data class Progress(val xp: Int, val levelFloor: Int)

    /** Adds [gain] XP and raises the floor to the level reached (never lowers it). */
    fun addXp(xp: Int, floor: Int, gain: Int): Progress {
        val newXp = xp + gain
        return Progress(newXp, levelForXp(newXp, floor))
    }

    /** Cumulative XP at which [level] starts (level 1 starts at 0). */
    fun cumulativeXp(level: Int): Int {
        var sum = 0
        for (l in 1 until level.coerceIn(1, MAX_LEVEL)) sum += xpToNext(l)
        return sum
    }

    /**
     * Level for [xp], never below [floor]. The floor is the highest level the
     * user has ever reached; design v1.3 §3.5 requires that a curve change
     * (like the v1.3 smoothing itself) can never lower an existing level.
     */
    fun levelForXp(xp: Int, floor: Int = 1): Int {
        var level = 1
        while (level < MAX_LEVEL && xp >= cumulativeXp(level + 1)) level++
        return maxOf(level, floor.coerceIn(1, MAX_LEVEL))
    }

    /** Progress 0..100 inside the current (floor-aware) level. */
    fun progressInLevel(xp: Int, floor: Int = 1): Int {
        val level = levelForXp(xp, floor)
        if (level >= MAX_LEVEL) return 100
        val base = cumulativeXp(level)
        val span = xpToNext(level)
        return ((xp - base) * 100 / span).coerceIn(0, 100)
    }

    fun xpToNextLevel(xp: Int, floor: Int = 1): Int {
        val level = levelForXp(xp, floor)
        if (level >= MAX_LEVEL) return 0
        return cumulativeXp(level + 1) - xp
    }

    fun titleForLevel(level: Int): String = Warden.at(level).title

    /** Total XP required to reach Lv100 (for design checks in tests). */
    fun totalXpToMax(): Int = cumulativeXp(MAX_LEVEL)
}

/** Leitner spaced repetition (design v1.1 §3). Days are epoch days. */
object ReviewLogic {
    /** Interval in days after a correct answer, indexed by the box reached. */
    private val intervalDays = mapOf(1 to 1, 2 to 3, 3 to 7, 4 to 21, 5 to 21)
    const val GRADUATE_BOX = 5

    data class State(val box: Int, val dueDay: Long, val streak: Int)

    fun initial(today: Long): State = State(box = 0, dueDay = today, streak = 0)

    fun onAnswer(state: State, correct: Boolean, today: Long): State {
        return if (correct) {
            val newBox = (state.box + 1).coerceAtMost(GRADUATE_BOX)
            State(box = newBox, dueDay = today + (intervalDays[newBox] ?: 21), streak = state.streak + 1)
        } else {
            // v0.18.0 (design review 案1): a miss costs ONE box, not the
            // whole ladder — the question still returns tomorrow so the
            // correction lands while it is fresh.
            State(box = maxOf(1, state.box - 1), dueDay = today + 1, streak = 0)
        }
    }

    /** Days until a missed spot check asks for confirmation (v0.18.0, 案1). */
    const val SPOT_CONFIRM_DAYS = 3L

    /**
     * A graduated question missed its spot check (v0.18.0, 案1): graduation
     * is KEPT — the bookshelf never loses a book — and the question simply
     * comes back in a few days to confirm. Answering it correctly then
     * resumes the normal spot-check cycle via [onAnswer]; missing again just
     * reschedules the confirmation. A correct pick made only after seeing the
     * choices takes the same road: it does not show the answer is remembered.
     */
    fun onSpotCheckMiss(state: State, today: Long): State =
        state.copy(dueDay = today + SPOT_CONFIRM_DAYS)

    /** Only a scheduled check can reschedule an already graduated question. */
    fun isSpotCheckMiss(state: State?, correct: Boolean, today: Long): Boolean =
        !correct && state != null && isSpotCheckDue(state, today)

    fun canGraduateTomorrow(state: State, today: Long): Boolean =
        state.dueDay == today + 1 && !isGraduated(state) && isGraduated(onAnswer(state, true, today + 1))

    /**
     * Graduated after 3 consecutive correct answers AND reaching box 3
     * (UX review IR-6: streak alone let same-day repeats graduate instantly,
     * which broke the spacing of the intervals).
     */
    fun isGraduated(state: State): Boolean = state.streak >= 3 && state.box >= 3
    fun isWeak(state: State): Boolean = state.box in 1..2

    /**
     * Due for regular review. Graduated questions are excluded (UX review
     * IR2-2: graduation must remove a question from the review pool, or the
     * review load never shrinks and the "卒業" count contradicts behaviour).
     */
    fun isDue(state: State, today: Long): Boolean =
        state.box > 0 && state.dueDay <= today && !isGraduated(state)

    /**
     * Spot check (design: 卒業後は「たまに抜き打ちで再登場」). A graduated
     * question becomes spot-check due when its dueDay arrives (7 days
     * after graduating without a miss, in box 3; 21 days when the question was
     * missed on the way, because it then graduates from box 4). Recalled
     * correctly it stays graduated and the next spot check is scheduled +21
     * days via [onAnswer]; answered wrong
     * it stays graduated too (v0.18.0, 案1) and only asks for a confirmation
     * a few days later — see [onSpotCheckMiss].
     */
    fun isSpotCheckDue(state: State, today: Long): Boolean =
        isGraduated(state) && state.dueDay <= today
}

/** Local calendar day as an epoch-day number (UX review IR2-1). */
object LocalDay {
    /**
     * Days since epoch in the device's local timezone. The previous UTC-based
     * count rolled the date over at 09:00 JST, which let a question missed in
     * the morning reappear as "next day" review the same day.
     */
    fun today(nowMillis: Long = System.currentTimeMillis()): Long {
        val offset = java.util.TimeZone.getDefault().getOffset(nowMillis)
        return Math.floorDiv(nowMillis + offset, 86_400_000L)
    }
}

/**
 * The mascot's growth (v0.14.0, concept B added by the user): stages follow
 * the level (any category counts — just keep playing), and from the branch
 * stage on, the user picks a cute or cool evolution path. Pure mapping,
 * unit-testable; the drawing lives in Art.kt's MascotView.
 */
object OwlGrowth {
    const val PATH_NONE = 0
    const val PATH_CUTE = 1
    const val PATH_COOL = 2

    /** Level at which the evolution-path choice opens. */
    const val BRANCH_LEVEL = 30

    /** 0 egg / 1 chick / 2 young / 3 branch stage / 4 final form. */
    fun stageForLevel(level: Int): Int = when {
        level >= 60 -> 4
        level >= BRANCH_LEVEL -> 3
        level >= 15 -> 2
        level >= 5 -> 1
        else -> 0
    }

    fun canBranch(level: Int): Boolean = level >= BRANCH_LEVEL

    /** Level at which the next stage arrives, or null at the final form. */
    fun nextStageLevel(level: Int): Int? = when (stageForLevel(level)) {
        0 -> 5
        1 -> 15
        2 -> BRANCH_LEVEL
        3 -> 60
        else -> null
    }

    /**
     * Mid-game milestone accessories (v0.18.0, design review 案5): the long
     * Lv.30 -> 60 stretch gets small visible rewards — 0 none, 1 a gold
     * badge (Lv.40), 2 badge + a small crown (Lv.50).
     */
    fun accessoryFor(level: Int): Int = when {
        level >= 50 -> 2
        level >= 40 -> 1
        else -> 0
    }

    fun stageName(stage: Int, path: Int): String = when (stage) {
        0 -> "たまご姿"
        1 -> "ヒナ姿"
        2 -> "呼び込み姿"
        3 -> when (path) {
            PATH_CUTE -> "おめかし姿"
            PATH_COOL -> "りりしい姿"
            else -> "支配人姿"
        }
        else -> when (path) {
            PATH_CUTE -> "おめかし正装"
            PATH_COOL -> "りりしい正装"
            else -> "金の蝶ネクタイ姿"
        }
    }
}

/**
 * Daily-set design (design v1.3 §3.5): the difficulty mix per level band and
 * the wave ordering of a set. Pure functions so they are unit-testable.
 */
object SessionDesign {

    /**
     * Percent of new questions per difficulty (1 easy, 2 normal, 3 hard).
     * By level band normally; the first week is deliberately gentle
     * (v0.18.0, 案7 序盤ブースト): the very first session is all-easy, and
     * sessions 2-7 stay easy-centred whatever the level band says, so a new
     * player meets success before difficulty.
     */
    fun difficultyMix(level: Int, sessionsDone: Int = -1): Triple<Int, Int, Int> = when {
        sessionsDone == 0 -> Triple(100, 0, 0)
        sessionsDone in 1..6 -> Triple(85, 15, 0)
        level < 10 -> Triple(70, 30, 0)
        level < 25 -> Triple(40, 50, 10)
        level < 45 -> Triple(20, 55, 25)
        level < 65 -> Triple(10, 50, 40)
        level < 85 -> Triple(0, 50, 50)
        else -> Triple(0, 40, 60)
    }

    /**
     * Pick [count] new questions from [candidates] following the band mix.
     * Each slot is assigned a difficulty proportionally; when that difficulty
     * is unavailable the slot falls back to the closest available difficulty
     * (design: 手ごわい不足→ふつう、やさしい不足→ふつう). Never blocks: if the
     * pool runs dry the result is simply shorter.
     */
    fun pickNew(
        candidates: List<Question>,
        count: Int,
        level: Int,
        random: kotlin.random.Random = kotlin.random.Random,
        sessionsDone: Int = -1
    ): List<Question> {
        if (count <= 0 || candidates.isEmpty()) return emptyList()
        val (easyPct, _, hardPct) = difficultyMix(level, sessionsDone)
        val wants = mutableListOf<Int>()
        repeat(Math.round(count * easyPct / 100.0).toInt()) { wants += 1 }
        repeat(Math.round(count * hardPct / 100.0).toInt()) { wants += 3 }
        while (wants.size < count) wants += 2
        val pool = candidates.shuffled(random).toMutableList()
        val picked = mutableListOf<Question>()
        for (want in wants) {
            val order = listOf(want, 2, 1, 3).distinct()
                .sortedBy { kotlin.math.abs(it - want) }
            val idx = order.firstNotNullOfOrNull { d ->
                pool.indexOfFirst { it.difficulty == d }.takeIf { it >= 0 }
            }
            if (idx != null) picked += pool.removeAt(idx)
        }
        return picked
    }

    /** この数を超えて復習がたまった日は、抜き打ちの優先枠を休む。 */
    const val SPOT_REST_REVIEWS = 15

    /** [spotFirst]：今日の5問のうち1問を、通常の復習より先に抜き打ちへ回す日。 */
    data class ReviewQueue(val required: List<Question>, val spotCheck: Question?, val spotFirst: Boolean = false) {
        val questions: List<Question> get() = required + listOfNotNull(spotCheck)
    }

    fun reviewQueue(
        pool: List<Question>,
        states: Map<String, ReviewLogic.State>,
        confirmations: Set<String>,
        today: Long,
        lastSpotCheckDay: Long,
    ): ReviewQueue {
        val due = pool.filter { question -> states[question.id]?.let { state ->
            ReviewLogic.isDue(state, today) || ReviewLogic.isSpotCheckDue(state, today)
        } == true }.sortedBy { states.getValue(it.id).dueDay }
        val (required, alumni) = due.partition { question ->
            question.id in confirmations || !ReviewLogic.isGraduated(states.getValue(question.id))
        }
        // 抜き打ちは1日1問まで。優先枠は、前回から2日以上たった日だけ。
        val spotCheck = if (lastSpotCheckDay == today) null else alumni.firstOrNull()
        val rested = lastSpotCheckDay != today - 1
        return ReviewQueue(required, spotCheck,
            spotFirst = spotCheck != null && rested && required.size <= SPOT_REST_REVIEWS)
    }

    /**
     * The daily set. While [pool] still holds questions from [must] the player
     * has never met, they come before other new questions and keep
     * [MustKnow.slots] places free, so a run of heavy review days cannot lock
     * them out. The oldest reviews still fill the rest; any left over stay due.
     * The first new place goes to the genre met least, the others to [worries].
     * On a [ReviewQueue.spotFirst] day one place of a five-question set checks a
     * graduated question. It comes out of the reviews, never the must-know places.
     */
    fun pickDaily(
        pool: List<Question>,
        states: Map<String, ReviewLogic.State>,
        reviews: ReviewQueue,
        seasonal: List<Question>,
        size: Int,
        level: Int,
        sessionsDone: Int,
        returning: Boolean,
        random: kotlin.random.Random = kotlin.random.Random,
        must: Set<String> = emptySet(),
        worries: List<String> = emptyList(),
    ): List<Question> {
        val mustFresh = pool.filter { it.id in must && it.id !in states }
        val mustSlots = minOf(MustKnow.slots(size, reviews.required.size), mustFresh.size)
        val openSlots = size - mustSlots
        val usualReviewSlots = minOf(if (returning) 3 else 2, openSlots)
        val spotFirst = reviews.spotFirst && size >= 5
        val required = reviews.required.take(if (spotFirst) openSlots - 1 else openSlots)
        val reviewItems = if (spotFirst || required.size < usualReviewSlots) {
            required + listOfNotNull(reviews.spotCheck)
        } else required
        val selected = reviewItems.toMutableList()
        val seasonalPick = seasonal.firstOrNull { it.id !in states }
        if (selected.size < openSlots && seasonalPick != null) selected += seasonalPick

        val fresh = pool.filter { it.id !in states && it !in selected }
        val room = size - selected.size
        repeat(room) { slot ->
            val open = fresh.filter { it !in selected }
            val near = if (slot == 0) neglected(open, mustFresh, pool, states, selected)
                else open.filter { it in mustFresh && it.category in worries }
            val from = near.ifEmpty { open.filter { it in mustFresh } }.ifEmpty { open }
            selected += pickNew(from, 1, level, random, sessionsDone)
        }

        val practice = pool.filter { it !in selected }.shuffled(random)
            .sortedBy { states[it.id]?.let(ReviewLogic::isGraduated) == true }
        selected += practice.take(size - selected.size)

        if (selected.none { it.type == QType.CARD }) {
            // A card adds variety if a new or practice slot is available.
            // Keep scheduled reviews and the seasonal pick in the set.
            val replace = selected.indexOfLast { it !in reviewItems && it != seasonalPick }
            if (replace >= 0) {
                // Unmet must-know questions give way only to each other.
                val cards = if (selected[replace] in mustFresh) mustFresh.shuffled(random) else fresh + practice
                val card = cards.firstOrNull { it.type == QType.CARD && it !in selected }
                if (card != null) selected[replace] = card
            }
        }
        return orderWave(reviewItems, selected.filter { it !in reviewItems }, random)
    }

    /** 出会いの少ない分野から一問。必修が尽きた分野も、[GENRE_FLOOR]問までは必修以外で補う。 */
    private fun neglected(open: List<Question>, mustFresh: List<Question>, pool: List<Question>,
                          states: Map<String, ReviewLogic.State>, selected: List<Question>): List<Question> {
        if (mustFresh.isEmpty()) return emptyList()
        val met = pool.filter { it.id in states || it in selected }.groupingBy { it.category }.eachCount()
        val byGenre = open.groupBy { it.category }.mapNotNull { (genre, questions) ->
            val count = met[genre] ?: 0
            val must = questions.filter { it in mustFresh }
            val choice = must.ifEmpty { if (count < GENRE_FLOOR) questions else emptyList() }
            if (choice.isEmpty()) null else count to choice
        }
        val least = byGenre.minOfOrNull { it.first } ?: return emptyList()
        return byGenre.filter { it.first == least }.flatMap { it.second }
    }

    const val GENRE_FLOOR = 3

    /**
     * Order a daily set into the wave (design v1.3 §3.5): an opener (a review
     * question, or the easiest new one), new questions in the middle, the
     * hardest question at position 4 (index 3), and a closer (the second
     * review, or the easiest remaining) so the set ends on a success.
     */
    fun orderWave(
        review: List<Question>,
        fresh: List<Question>,
        random: kotlin.random.Random = kotlin.random.Random
    ): List<Question> {
        val all = review + fresh
        if (fresh.isEmpty()) return review
        if (all.size < 3) return all.shuffled(random)
        val remaining = all.toMutableList()
        // v0.18.0 (design review 案6): the peak slot is for a NEW question.
        // A difficulty-3 review (one the player keeps missing) must not
        // become the set's climax — it stays in the safe middle instead.
        val peak = fresh.maxBy { it.difficulty }
        remaining.remove(peak)
        val opener = review.firstOrNull() ?: remaining.minByOrNull { it.difficulty }!!
        remaining.remove(opener)
        val closer = review.getOrNull(1) ?: remaining.minByOrNull { it.difficulty }!!
        remaining.remove(closer)
        val result = mutableListOf<Question>()
        result += opener
        result += remaining.shuffled(random)
        result.add(minOf(3, result.size), peak)
        result += closer
        return result
    }
}
