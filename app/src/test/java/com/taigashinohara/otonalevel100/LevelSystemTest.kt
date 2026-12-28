package com.taigashinohara.otonalevel100

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class LevelSystemTest {
    @Test fun reviewXpEqualsNewXp() {
        // v0.18.0 (design review 案2): mastery must not pay less.
        assertEquals(LevelSystem.XP_NEW_CORRECT, LevelSystem.XP_REVIEW_CORRECT)
    }

    @Test fun level1AtZeroXp() {
        assertEquals(1, LevelSystem.levelForXp(0))
        assertEquals("おちびちゃん", LevelSystem.titleForLevel(1))
    }

    @Test fun earlyLevelsAreFast() {
        // Lv1 -> Lv2 needs 20 XP (v0.19.0 curve: about 2 correct answers).
        assertEquals(20, LevelSystem.xpToNext(1))
        assertEquals(2, LevelSystem.levelForXp(20))
        assertEquals(1, LevelSystem.levelForXp(19))
    }

    @Test fun level100ReachableAndCapped() {
        val total = LevelSystem.totalXpToMax()
        assertEquals(100, LevelSystem.levelForXp(total))
        assertEquals(100, LevelSystem.levelForXp(total + 100000))
        assertEquals("大人・管理対象外", LevelSystem.titleForLevel(100))
        // Design target (v0.19.0): about 3 months of daily play to max.
        assertTrue("total=$total", total in 3800..4600)
    }

    @Test fun progressStaysInRange() {
        for (xp in listOf(0, 49, 50, 500, 3650, 9000)) {
            val p = LevelSystem.progressInLevel(xp)
            assertTrue("xp=$xp progress=$p", p in 0..100)
        }
    }

    @Test fun titlesAdvance() {
        assertEquals("おちびちゃん", LevelSystem.titleForLevel(10))
        assertEquals("要警戒の挑戦者", LevelSystem.titleForLevel(45))
        assertEquals("管理人の天敵", LevelSystem.titleForLevel(65))
        assertEquals("夢を破る者", LevelSystem.titleForLevel(85))
    }

    @Test fun curveReachesMaxInAboutThreeMonths() {
        // v0.19.0 (user request): the top rank in about 3 months of daily
        // play. Bands still match the title bands; total 4,140 XP is about
        // 92 days at ~45 XP/day (one daily set, most answers correct).
        assertEquals(20, LevelSystem.xpToNext(1))
        assertEquals(28, LevelSystem.xpToNext(10))
        assertEquals(36, LevelSystem.xpToNext(25))
        assertEquals(44, LevelSystem.xpToNext(45))
        assertEquals(52, LevelSystem.xpToNext(65))
        assertEquals(60, LevelSystem.xpToNext(85))
        assertEquals(180, LevelSystem.cumulativeXp(10))
        assertEquals(600, LevelSystem.cumulativeXp(25))
        assertEquals(1320, LevelSystem.cumulativeXp(45))
        assertEquals(2200, LevelSystem.cumulativeXp(65))
        assertEquals(3240, LevelSystem.cumulativeXp(85))
        assertEquals(4140, LevelSystem.totalXpToMax())
    }

    @Test fun levelFloorNeverLowersLevel() {
        // Migration rule (v1.3 §3.5): a reached level is kept as a floor.
        assertEquals(50, LevelSystem.levelForXp(0, floor = 50))
        assertEquals(50, LevelSystem.levelForXp(1000, floor = 50))
        assertTrue(LevelSystem.progressInLevel(1000, floor = 50) in 0..100)
        assertTrue(LevelSystem.xpToNextLevel(1000, floor = 50) > 0)
        assertEquals(100, LevelSystem.levelForXp(LevelSystem.totalXpToMax(), floor = 50))
    }
}

class XpGainTest {
    @Test fun baseGainWithoutBonuses() {
        assertEquals(LevelSystem.XP_NEW_CORRECT, LevelSystem.xpGain(false, 1, 20))
        assertEquals(LevelSystem.XP_REVIEW_CORRECT, LevelSystem.xpGain(true, 2, 20))
    }

    @Test fun streakBonusEveryThirdCorrect() {
        assertEquals(LevelSystem.XP_NEW_CORRECT + LevelSystem.XP_STREAK_BONUS, LevelSystem.xpGain(false, 3, 20))
        assertEquals(LevelSystem.XP_NEW_CORRECT + LevelSystem.XP_STREAK_BONUS, LevelSystem.xpGain(false, 6, 20))
    }

    @Test fun beginnerBonusOnlyBelowBeginnerLevel() {
        assertEquals(LevelSystem.XP_NEW_CORRECT + LevelSystem.XP_BEGINNER_BONUS,
            LevelSystem.xpGain(false, 1, LevelSystem.BEGINNER_LEVEL - 1))
        assertEquals(LevelSystem.XP_NEW_CORRECT, LevelSystem.xpGain(false, 1, LevelSystem.BEGINNER_LEVEL))
        assertEquals(LevelSystem.XP_NEW_CORRECT + LevelSystem.XP_STREAK_BONUS + LevelSystem.XP_BEGINNER_BONUS,
            LevelSystem.xpGain(false, 3, 1))
    }

    @Test fun addXpRaisesFloorWhenLevelUp() {
        val p = LevelSystem.addXp(15, 1, 10) // 25 XP >= 20 -> Lv2
        assertEquals(25, p.xp)
        assertEquals(2, p.levelFloor)
    }

    @Test fun addXpKeepsHigherFloor() {
        val p = LevelSystem.addXp(0, 30, 10)
        assertEquals(10, p.xp)
        assertEquals(30, p.levelFloor)
    }
}

class WardenTest {
    @Test fun everyLevelUsesItsBand() {
        val starts = listOf(1, 11, 21, 31, 41, 51, 61, 71, 81, 91, 100)
        for (level in 1..100) {
            val w = Warden.at(level)
            assertEquals(starts.last { it <= level }, w.from)
            assertEquals(w.wrong, w.answer(false, false, 0, 1))
            assertTrue(w.answer(true, true, 1, 2).isNotBlank())
            assertTrue(w.answer(true, false, 2, 1) != w.right)
            assertTrue(w.result(5, 5, 0).contains("全問正解"))
            for (attempted in 0..4) for (correct in 0..attempted)
                assertFalse(w.result(correct, attempted, 5 - attempted).contains("全問正解"))
        }
    }
}

class OwlGrowthTest {
    @Test fun accessoriesArriveAt40And50() {
        // v0.18.0 (案5): small rewards inside the Lv.30 -> 60 stretch.
        assertEquals(0, OwlGrowth.accessoryFor(39))
        assertEquals(1, OwlGrowth.accessoryFor(40))
        assertEquals(1, OwlGrowth.accessoryFor(49))
        assertEquals(2, OwlGrowth.accessoryFor(50))
        assertEquals(2, OwlGrowth.accessoryFor(100))
    }

    @Test fun stagesFollowLevel() {
        assertEquals(0, OwlGrowth.stageForLevel(1))
        assertEquals(0, OwlGrowth.stageForLevel(4))
        assertEquals(1, OwlGrowth.stageForLevel(5))
        assertEquals(1, OwlGrowth.stageForLevel(14))
        assertEquals(2, OwlGrowth.stageForLevel(15))
        assertEquals(2, OwlGrowth.stageForLevel(29))
        assertEquals(3, OwlGrowth.stageForLevel(30))
        assertEquals(3, OwlGrowth.stageForLevel(59))
        assertEquals(4, OwlGrowth.stageForLevel(60))
        assertEquals(4, OwlGrowth.stageForLevel(100))
    }

    @Test fun branchAndNextStage() {
        assertTrue(!OwlGrowth.canBranch(29))
        assertTrue(OwlGrowth.canBranch(30))
        assertEquals(5, OwlGrowth.nextStageLevel(1))
        assertEquals(15, OwlGrowth.nextStageLevel(5))
        assertEquals(30, OwlGrowth.nextStageLevel(15))
        assertEquals(60, OwlGrowth.nextStageLevel(30))
        assertEquals(null, OwlGrowth.nextStageLevel(60))
        assertEquals("おめかし正装", OwlGrowth.stageName(4, OwlGrowth.PATH_CUTE))
        assertEquals("りりしい正装", OwlGrowth.stageName(4, OwlGrowth.PATH_COOL))
        assertEquals("支配人姿", OwlGrowth.stageName(3, OwlGrowth.PATH_NONE))
        assertEquals("金の蝶ネクタイ姿", OwlGrowth.stageName(4, OwlGrowth.PATH_NONE))
        assertEquals("たまご姿", OwlGrowth.stageName(0, OwlGrowth.PATH_NONE))
    }
}

class SeasonalTest {
    private fun active(y: Int, m: Int, d: Int) = Seasonal.activeOn(java.time.LocalDate.of(y, m, d))?.first?.id

    @Test fun windowsFollowTheCalendar() {
        assertEquals("oseibo", active(2026, 11, 25))
        assertEquals("oseibo", active(2026, 12, 10))
        assertEquals("oseibo", active(2026, 12, 20))
        assertEquals("nenmatsu", active(2026, 12, 21))
        assertEquals("nenmatsu", active(2026, 12, 31))
        assertEquals("nenmatsu", active(2027, 1, 5))
        assertEquals("nenmatsu", active(2027, 1, 7))
        // 2027 Coming-of-Age Day is Jan 11 (second Monday); window starts a week before.
        assertEquals("seijin", active(2027, 1, 8))
        assertEquals("seijin", active(2027, 1, 11))
        assertEquals("setsubun", active(2027, 2, 2))
        assertEquals("shinkoku", active(2027, 2, 20))
        // Overlap: hinamatsuri (ends Mar 3) wins over shinkoku (ends Mar 15).
        assertEquals("hinamatsuri", active(2027, 3, 1))
        assertEquals("shinkoku", active(2027, 3, 10))
        assertEquals(null, active(2027, 6, 1))
        assertEquals(null, active(2027, 1, 20))
    }

    @Test fun seasonalPoolIsValidAndSeparate() {
        assertEquals(24, Questions.seasonal.size)
        assertEquals(564, Questions.all.size)
        assertEquals(588, Questions.pool.size)
        assertEquals(588, Questions.pool.map { it.scene }.distinct().size)
        assertEquals("20億円の貿易赤字（50−70＝−20）", Questions.byId("econ4")!!.applicationAnswer)
        Questions.seasonal.forEach { q ->
            assertEquals("q=${q.id}", 4, q.choices.size)
            assertTrue("q=${q.id}", q.answerIndex in q.choices.indices)
            assertTrue("q=${q.id}", q.category in Questions.categories)
            assertTrue("q=${q.id}", Seasonal.eventOf(q.id) != null)
        }
        Seasonal.events.forEach { ev ->
            assertEquals("ev=${ev.id}", 4, ev.questionIds.size)
            ev.questionIds.forEach { id -> assertTrue("id=$id", Questions.byId(id) != null) }
        }
        assertEquals(Questions.pool.size, Questions.pool.map { it.id }.distinct().size)
    }
}

class SessionDesignTest {
    private fun q(id: String, difficulty: Int) = Question(
        id, "敬語", QType.QUIZ, "p", listOf("a", "b", "c", "d"), 0,
        explanation = "e", scene = "s", source = "src", difficulty = difficulty
    )

    @Test fun mixFollowsLevelBands() {
        assertEquals(Triple(70, 30, 0), SessionDesign.difficultyMix(1))
        assertEquals(Triple(40, 50, 10), SessionDesign.difficultyMix(10))
        assertEquals(Triple(20, 55, 25), SessionDesign.difficultyMix(25))
        assertEquals(Triple(10, 50, 40), SessionDesign.difficultyMix(45))
        assertEquals(Triple(0, 50, 50), SessionDesign.difficultyMix(65))
        assertEquals(Triple(0, 40, 60), SessionDesign.difficultyMix(85))
    }

    @Test fun pickNewRespectsMixWhenPoolIsPlentiful() {
        val pool = (1..10).map { q("e$it", 1) } + (1..10).map { q("n$it", 2) } + (1..10).map { q("h$it", 3) }
        val low = SessionDesign.pickNew(pool, 3, level = 1, random = kotlin.random.Random(7))
        assertEquals(3, low.size)
        assertEquals(2, low.count { it.difficulty == 1 })
        assertEquals(1, low.count { it.difficulty == 2 })
        assertEquals(0, low.count { it.difficulty == 3 })
        val high = SessionDesign.pickNew(pool, 3, level = 90, random = kotlin.random.Random(7))
        assertEquals(2, high.count { it.difficulty == 3 })
        assertEquals(1, high.count { it.difficulty == 2 })
    }

    @Test fun pickNewFallsBackToClosestDifficulty() {
        // No hard questions in the pool: a high-level pick must still fill up.
        val pool = (1..5).map { q("e$it", 1) } + (1..5).map { q("n$it", 2) }
        val picked = SessionDesign.pickNew(pool, 3, level = 90, random = kotlin.random.Random(7))
        assertEquals(3, picked.size)
        assertTrue(picked.all { it.difficulty <= 2 })
    }

    @Test fun wavePutsPeakFourthAndReviewAtBothEnds() {
        val r1 = q("r1", 2); val r2 = q("r2", 1)
        val f1 = q("f1", 1); val f2 = q("f2", 2); val f3 = q("f3", 3)
        val ordered = SessionDesign.orderWave(listOf(r1, r2), listOf(f1, f2, f3), kotlin.random.Random(7))
        assertEquals(5, ordered.size)
        assertEquals("r1", ordered[0].id) // opener = a review
        assertEquals("f3", ordered[3].id) // peak = hardest, at position 4
        assertEquals("r2", ordered[4].id) // closer = the other review
    }

    @Test fun requiredReviewsTakeTheOldestFirstAndAlumniDoNotFloodTheQueue() {
        val questions = (1..9).map { q("q$it", 1) }
        val states = mapOf(
            "q1" to ReviewLogic.State(3, 1, 3),
            "q2" to ReviewLogic.State(3, 2, 3),
            "q3" to ReviewLogic.State(1, 8, 0),
            "q4" to ReviewLogic.State(2, 4, 2),
            "q5" to ReviewLogic.State(3, 3, 3),
            "q6" to ReviewLogic.State(1, 5, 0),
            "q7" to ReviewLogic.State(2, 6, 2),
            "q8" to ReviewLogic.State(2, 7, 2),
        )
        val confirmations = setOf("q5")
        val queue = SessionDesign.reviewQueue(questions, states, confirmations, 10, allowSpotCheck = true)
        assertEquals(listOf("q5", "q4", "q6", "q7", "q8", "q3"), queue.required.map { it.id })
        assertEquals("q1", queue.spotCheck?.id)
        assertEquals(null, SessionDesign.reviewQueue(questions, states, confirmations, 10, false).spotCheck)

        val daily = SessionDesign.pickDaily(questions, states, queue, emptyList(), 5, 1, 0, false)
        assertEquals(listOf("q5", "q4", "q6", "q7", "q8"), daily.map { it.id })
    }

    @Test fun aGraduatedSpotCheckFitsWhenRegularReviewsAreLight() {
        val questions = (1..8).map { q("q$it", 1) }
        val states = mapOf("q1" to ReviewLogic.State(3, 1, 3), "q2" to ReviewLogic.State(3, 2, 3))
        val queue = SessionDesign.reviewQueue(questions, states, emptySet(), 10, true)
        val daily = SessionDesign.pickDaily(questions, states, queue, emptyList(), 5, 1, 0, false)
        assertEquals(5, daily.distinct().size)
        assertEquals(listOf("q1"), daily.map { it.id }.filter { it in states })
    }

    @Test fun gentleMixForTheFirstWeek() {
        // v0.18.0 (案7): the first session is all-easy, the rest of the
        // first week stays easy-centred, then the level bands take over.
        assertEquals(Triple(100, 0, 0), SessionDesign.difficultyMix(1, sessionsDone = 0))
        assertEquals(Triple(85, 15, 0), SessionDesign.difficultyMix(50, sessionsDone = 3))
        assertEquals(Triple(10, 50, 40), SessionDesign.difficultyMix(50, sessionsDone = 7))
        assertEquals(Triple(70, 30, 0), SessionDesign.difficultyMix(1))
    }

    @Test fun wavePeakPrefersFreshOverHardReview() {
        // v0.18.0 (案6): a difficulty-3 review the player keeps missing
        // must not become the peak; the hardest NEW question takes slot 4.
        val rHard = q("rh", 3); val rEasy = q("re", 1)
        val f1 = q("f1", 1); val f2 = q("f2", 2); val f3 = q("f3", 1)
        val ordered = SessionDesign.orderWave(listOf(rHard, rEasy), listOf(f1, f2, f3), kotlin.random.Random(7))
        assertEquals(5, ordered.size)
        assertEquals("f2", ordered[3].id)
    }

    @Test fun waveWithoutReviewOpensAndClosesOnEasy() {
        val f1 = q("f1", 1); val f2 = q("f2", 1); val f3 = q("f3", 2); val f4 = q("f4", 2); val f5 = q("f5", 3)
        val ordered = SessionDesign.orderWave(emptyList(), listOf(f1, f2, f3, f4, f5), kotlin.random.Random(7))
        assertEquals(5, ordered.size)
        assertEquals(1, ordered[0].difficulty)
        assertEquals("f5", ordered[3].id)
        assertEquals(1, ordered[4].difficulty)
    }
}

class ReviewLogicTest {
    @Test fun wrongAnswerDropsOneBoxDueTomorrow() {
        // v0.18.0 (design review 案1): a miss costs one box, not the ladder.
        val s = ReviewLogic.onAnswer(ReviewLogic.State(3, 100L, 2), correct = false, today = 100L)
        assertEquals(2, s.box)
        assertEquals(101L, s.dueDay)
        assertEquals(0, s.streak)
        assertTrue(ReviewLogic.isWeak(s))
        val s4 = ReviewLogic.onAnswer(ReviewLogic.State(4, 100L, 3), correct = false, today = 100L)
        assertEquals(3, s4.box)
        // Box 1 is the floor.
        val s1 = ReviewLogic.onAnswer(ReviewLogic.State(1, 100L, 0), correct = false, today = 100L)
        assertEquals(1, s1.box)
    }

    @Test fun correctAnswersWidenIntervals() {
        var s = ReviewLogic.initial(0L)
        s = ReviewLogic.onAnswer(s, correct = true, today = 0L)
        assertEquals(1L, s.dueDay) // box1 -> +1 day
        s = ReviewLogic.onAnswer(s, correct = true, today = 1L)
        assertEquals(4L, s.dueDay) // box2 -> +3 days
        s = ReviewLogic.onAnswer(s, correct = true, today = 4L)
        assertEquals(11L, s.dueDay) // box3 -> +7 days
    }

    @Test fun threeConsecutiveCorrectGraduates() {
        var s = ReviewLogic.initial(0L)
        repeat(2) { s = ReviewLogic.onAnswer(s, correct = true, today = it.toLong()) }
        assertFalse(ReviewLogic.isGraduated(s))
        s = ReviewLogic.onAnswer(s, correct = true, today = 2L)
        assertTrue(ReviewLogic.isGraduated(s))
    }

    @Test fun streakAloneDoesNotGraduateBeforeBox3() {
        // IR-6: 3 in a row while still in box 1-2 must not graduate.
        assertFalse(ReviewLogic.isGraduated(ReviewLogic.State(2, 10L, 3)))
        assertTrue(ReviewLogic.isGraduated(ReviewLogic.State(3, 10L, 3)))
    }

    @Test fun dueOnlyAfterAnswered() {
        assertFalse(ReviewLogic.isDue(ReviewLogic.initial(5L), 5L))
        val s = ReviewLogic.onAnswer(ReviewLogic.initial(5L), correct = false, today = 5L)
        assertFalse(ReviewLogic.isDue(s, 5L))
        assertTrue(ReviewLogic.isDue(s, 6L))
    }

    @Test fun graduatedIsNotDueButBecomesSpotCheckDue() {
        // IR2-2: graduation removes the question from the regular review pool;
        // when its dueDay arrives it is a spot check instead.
        val g = ReviewLogic.State(box = 3, dueDay = 10L, streak = 3)
        assertTrue(ReviewLogic.isGraduated(g))
        assertFalse(ReviewLogic.isDue(g, 10L))
        assertFalse(ReviewLogic.isSpotCheckDue(g, 9L))
        assertTrue(ReviewLogic.isSpotCheckDue(g, 10L))
    }

    @Test fun spotCheckCorrectKeepsGraduationAndReschedules() {
        val g = ReviewLogic.State(box = 5, dueDay = 10L, streak = 5)
        val s = ReviewLogic.onAnswer(g, correct = true, today = 10L)
        assertTrue(ReviewLogic.isGraduated(s))
        assertEquals(31L, s.dueDay) // box5 interval: +21 days
    }

    @Test fun spotCheckMissKeepsGraduationAndAsksConfirmation() {
        // v0.18.0 (design review 案1): a missed spot check never revokes
        // graduation — it only reschedules a confirmation a few days out.
        val g = ReviewLogic.State(box = 5, dueDay = 10L, streak = 5)
        val s = ReviewLogic.onSpotCheckMiss(g, today = 10L)
        assertTrue(ReviewLogic.isGraduated(s))
        assertEquals(5, s.box)
        assertEquals(13L, s.dueDay)
        assertFalse(ReviewLogic.isDue(s, 13L))
        assertTrue(ReviewLogic.isSpotCheckDue(s, 13L))
    }

    // 期日外の練習ミスは抜き打ちミスにしない（予定の前倒し・確認待ちを作らない）
    @Test fun dueSpotCheckMissIsASpotCheckMiss() {
        val g = ReviewLogic.State(box = 5, dueDay = 10L, streak = 5)
        assertTrue(ReviewLogic.isSpotCheckMiss(g, correct = false, today = 10L))
    }

    @Test fun offScheduleMissOfGraduatedIsPracticeNotSpotCheckMiss() {
        val g = ReviewLogic.State(box = 5, dueDay = 31L, streak = 5)
        assertFalse(ReviewLogic.isSpotCheckMiss(g, correct = false, today = 20L))
    }

    @Test fun confirmationMissOnlyCountsFromTheScheduledDay() {
        val g = ReviewLogic.State(box = 5, dueDay = 13L, streak = 5)
        assertFalse(ReviewLogic.isSpotCheckMiss(g, correct = false, today = 11L))
        assertTrue(ReviewLogic.isSpotCheckMiss(g, correct = false, today = 13L))
    }

    @Test fun correctAnswerIsNeverASpotCheckMiss() {
        val g = ReviewLogic.State(box = 5, dueDay = 10L, streak = 5)
        assertFalse(ReviewLogic.isSpotCheckMiss(g, correct = true, today = 10L))
    }

    @Test fun nonGraduatedAndUnseenMissesAreNotSpotCheckMisses() {
        val learning = ReviewLogic.State(box = 2, dueDay = 5L, streak = 1)
        assertFalse(ReviewLogic.isSpotCheckMiss(learning, correct = false, today = 9L))
        assertFalse(ReviewLogic.isSpotCheckMiss(null, correct = false, today = 9L))
    }
}

class LocalDayTest {
    @Test fun todayUsesLocalCalendarDay() {
        // 2026-11-18T16:30:00Z is 2026-11-19 01:30 in Asia/Tokyo:
        // the UTC epoch day is Nov 18, the local day must be Nov 19.
        val original = java.util.TimeZone.getDefault()
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Tokyo"))
            val instant = java.time.Instant.parse("2026-11-18T16:30:00Z").toEpochMilli()
            val expected = java.time.LocalDate.of(2026, 11, 19).toEpochDay()
            assertEquals(expected, LocalDay.today(instant))
        } finally {
            java.util.TimeZone.setDefault(original)
        }
    }
}

class QuestionsTest {
    @Test fun sourceReviewReport() {
        val today = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Tokyo"))
        val report = java.io.File("build/reports/source-review.tsv")
        requireNotNull(report.parentFile).mkdirs()
        val rows = Questions.pool.map { it to QuestionSources.referenceFor(it) }
        assertEquals(QuestionSources.reviewedIds, rows.filter { it.second.reviewedOn != null }.map { it.first.id }.toSet())
        report.bufferedWriter().use { out ->
            out.appendLine("集計日\t優先度\tID\t区分\t正答照合日\t再確認日\t状態\t資料名\tURL\t設問\t正答")
            for ((q, ref) in rows.sortedByDescending { it.second.priorityReview }) {
                val type = when {
                    ref.isSource -> "出典"
                    ref.url != null -> "関連資料"
                    else -> "リンクなし"
                }
                val state = when {
                    ref.reviewedOn == null -> "照合日なし"
                    ref.needsReview(today) -> "再確認"
                    else -> "期限内"
                }
                val fields = listOf(today, if (ref.priorityReview) "優先" else "通常", q.id, type,
                    ref.reviewedOn, ref.reviewDueOn, state, ref.title, ref.url, q.prompt, q.answerText)
                out.appendLine(fields.joinToString("\t") { it?.toString().orEmpty().replace('\t', ' ').replace('\n', ' ') })
                if (ref.reviewedOn != null) assertTrue(q.id, ref.isSource && requireNotNull(ref.reviewedOn) <= today)
            }
        }
    }

    @Test fun sourceReviewIncludesUndatedReferencesAndDeadlineItself() {
        fun ref(id: String) = QuestionSources.referenceFor(requireNotNull(Questions.byId(id)))
        val source = ref("society39")
        val due = requireNotNull(source.reviewedOn).plusMonths(6)
        assertFalse(source.needsReview(due.minusDays(1)))
        assertTrue(source.needsReview(due))
        assertTrue(ref("manner11").needsReview(due))
        assertTrue(ref("sign26").url.orEmpty().endsWith("#page=59"))
        assertTrue(ref("society47").url.orEmpty().endsWith("#Mp-At_155"))
    }

    @Test fun recapPrioritizesMistakesAndNeverTeachesSkippedItemsAsCompleted() {
        val set = Questions.pool.take(5)
        assertEquals(listOf(set[1], set[3], set[4], set[0]), learningRecap(set, "10-00".toCharArray()))
        assertEquals(listOf(set[2], set[3]), learningRecap(set, "--11-".toCharArray()))
        assertTrue(learningRecap(set, "-----".toCharArray()).isEmpty())
        assertEquals("申し上げます", Questions.byId("keigo3")!!.answerText)
    }

    @Test fun choicesAndExplanationsCoverTheEntirePool() {
        assertEquals(588, Questions.pool.size)
        assertEquals(588, Questions.pool.map { it.scene }.distinct().size)
        assertEquals(588, Questions.pool.map { it.recallHint }.distinct().size)
        assertEquals(588, Questions.pool.map { it.everydayUse }.distinct().size)
        Questions.pool.forEach { q ->
            assertTrue(q.id, q.recallHint.isNotBlank() && q.everydayUse.isNotBlank())
            assertFalse(q.id, q.recallHint.contains(q.applicationAnswer))
        }
        assertEquals("20億円の貿易赤字（50−70＝−20）", Questions.byId("econ4")!!.applicationAnswer)
        Questions.pool.forEach { q ->
            assertTrue(q.id, q.scene.endsWith("？") && q.applicationAnswer.isNotBlank())
            assertTrue(q.id, q.explanation.isNotBlank() && q.answerText.isNotBlank() && q.scene.isNotBlank())
            if (q.type == QType.QUIZ) {
                assertEquals(q.id, 4, q.choices.map { it.trim() }.distinct().size)
                assertFalse(q.id, q.prompt.contains(q.answerText))
            }
        }
        assertEquals("10年用のみ", Questions.byId("society31")!!.answerText)
        assertEquals("20g", Questions.byId("health12")!!.answerText)
    }

    @Test fun etiquetteQuestionsDistinguishThePracticeFromItsNameAndSetting() {
        val chopsticks = Questions.byId("manner9")!!
        assertTrue("刺し箸" in chopsticks.prompt && "突き刺" in chopsticks.answerText)
        assertTrue("寄せ箸" in chopsticks.explanation && "嫌い箸" in chopsticks.explanation)
        val toast = Questions.byId("manner5")!!
        assertTrue("ジョッキを合わせる" in toast.prompt && "公式" in toast.explanation)
        assertEquals("お疲れ様でした", Questions.byId("keigo2")!!.answerText)
        assertTrue("お先に失礼します" in Questions.byId("keigo2")!!.explanation)
    }

    @Test fun correctChoicesCannotSystematicallyStandOutByPunctuationOrLength() {
        val quiz = Questions.all.filter { it.type == QType.QUIZ }
        val alone = quiz.filter { q -> q.choices.count { '、' in it } == 1 }
        val longest = quiz.filter { q -> q.choices.count { it.length == q.choices.maxOf(String::length) } == 1 }
        val longestCorrect = longest.count { q -> q.answerText.length == q.choices.maxOf(String::length) }
        // Monitor aggregate clues, without prescribing the wording or lengths of individual answers.
        assertTrue("unique comma often gives the answer away", alone.count { '、' in it.answerText } * 2 <= alone.size)
        assertTrue("unique longest is right $longestCorrect/${longest.size}", longestCorrect * 3 <= longest.size)
    }

    @Test fun poolIdsAreUniqueAndByIdResolvesEveryQuestion() {
        val dup = Questions.pool.groupBy { it.id }.filterValues { it.size > 1 }.keys
        assertTrue("duplicate ids: $dup", dup.isEmpty())
        Questions.pool.forEach { q -> assertSame("id=${q.id}", q, Questions.byId(q.id)) }
        assertNull(Questions.byId("__no_such_id__"))
    }

    @Test fun poolHasFourPerCategoryAndOneCardMinimum() {
        // 18 categories: 5 core + 13 additional at 20 each = 564 base questions.
        assertEquals(564, Questions.all.size)
        val expected = mapOf(
            "敬語" to 64, "マナー" to 60, "漢字" to 60, "標識・交通" to 60, "社会・お金" to 60,
            "デジタル・ネット" to 20, "防災・安全" to 20, "食べ物・グルメ" to 20,
            "ことわざ" to 20, "健康・医療" to 20, "地理・旅" to 20,
            "暮らし・家事" to 20, "契約・法律" to 20, "生活の科学・天気" to 20, "仕事・ビジネス" to 20,
            "数字・単位・データ" to 20, "経済・ニュース" to 20, "カタカナ語・和製英語" to 20)
        Questions.categories.forEach { cat ->
            assertEquals("cat=$cat", expected[cat], Questions.all.count { it.category == cat })
        }
        // Figure questions exist and their keys are known to SignView.
        val figures = Questions.all.filter { it.figure.isNotEmpty() }
        assertEquals(6, figures.size)
        assertTrue(figures.all { it.figure in setOf("sign_stop", "sign_arrow", "sign_warning", "sign_noparking", "sign_speed", "sign_oneway") })
        assertTrue(Questions.all.any { it.type == QType.CARD })
        Questions.all.filter { it.type == QType.QUIZ }.forEach { q ->
            assertEquals("q=${q.id}", 4, q.choices.size)
            assertTrue(q.answerIndex in q.choices.indices)
        }
        assertEquals(Questions.all.size, Questions.all.map { it.id }.distinct().size)
    }

    @Test fun promptsAreDistinctAndReferencesNeverSubstituteASearchHomePage() {
        assertEquals(Questions.pool.size, Questions.pool.map { it.prompt to it.figure }.distinct().size)
        Questions.pool.forEach { question ->
            val reference = QuestionSources.referenceFor(question)
            assertTrue("q=${question.id}", reference.title.isNotBlank())
            if (reference.isSource) assertTrue("q=${question.id}", reference.url != null)
            reference.url?.let {
                assertTrue("q=${question.id}", it.startsWith("https://"))
                assertFalse("q=${question.id}", it.contains("ndlsearch.ndl.go.jp"))
            }
        }
        val unverified = QuestionSources.referenceFor(requireNotNull(Questions.byId("manner11")))
        assertFalse(unverified.isSource)
        assertEquals(null, unverified.url)
        (MustKnow.ids + listOf("society12", "manner9", "manner5", "manner49")).forEach { id ->
            assertTrue(id, QuestionSources.referenceFor(requireNotNull(Questions.byId(id))).isSource)
        }
    }

    @Test fun revisedTrafficAndGeographyQuestionsMatchTheCorrectedFacts() {
        fun question(id: String) = requireNotNull(Questions.byId(id))
        fun correct(id: String) = question(id).let { it.choices[it.answerIndex] }
        assertEquals("30km/h", correct("sign55"))
        assertEquals("5年", correct("sign39"))
        assertTrue(question("sign55").explanation.contains("2026年9月1日"))
        assertTrue(question("geo2").explanation.contains("長野県側では千曲川"))
        assertTrue(question("geo6").explanation.contains("2013年"))
        assertTrue(correct("nen1").contains("その年"))
        assertTrue(QuestionSources.referenceFor(question("sign55")).isSource)
    }

    @Test fun difficultyTagsCoverThePool() {
        // Design v1.3 §3.5: every question carries a tag (1 easy, 2 normal,
        // 3 hard); the counts are the approved tagging pass of 2026-11-26.
        assertTrue(Questions.all.all { it.difficulty in 1..3 })
        assertEquals(200, Questions.all.count { it.difficulty == 1 })
        assertEquals(225, Questions.all.count { it.difficulty == 2 })
        assertEquals(139, Questions.all.count { it.difficulty == 3 })
    }

    @Test fun shuffledChoicesKeepTheSameCorrectAnswer() {
        // IR-5: shuffling must preserve the choice set and the correct answer text.
        val random = kotlin.random.Random(42)
        Questions.all.filter { it.type == QType.QUIZ }.forEach { q ->
            repeat(5) {
                val (choices, answerIndex) = shuffledChoices(q, random)
                assertEquals("q=${q.id}", q.choices.sorted(), choices.sorted())
                assertEquals("q=${q.id}", q.choices[q.answerIndex], choices[answerIndex])
            }
        }
    }
}

class SessionRestoreTest {
    // --- SessionRestore: ID欠落ありの復元で results / index / 正解数が整合する ---

    @Test fun compactDropsResultsAndIndexTogether() {
        // 5問 "1 0 - 1 ." のうち位置1と3が消えた。残りは位置0,2,4。
        val c = SessionRestore.compact({ it != 1 && it != 3 }, 5, 4, "10-1.", 2)
        assertEquals(listOf(0, 2, 4), c.keptPositions)
        assertEquals("1-.", c.results)
        assertEquals(2, c.index) // 元の位置4(未回答)は新しい位置2
        assertEquals(1, c.correct) // 残った '1' は位置0のみ
        assertFalse(c.currentDropped)
    }

    @Test fun compactWhenCurrentItemDroppedPointsToNextKept() {
        val c = SessionRestore.compact({ it != 2 }, 4, 2, "11..", 2)
        assertEquals("11.", c.results)
        assertEquals(2, c.index) // 消えた現在項目の次(元3)を指す
        assertTrue(c.currentDropped)
    }

    @Test fun compactAllKeptIsIdentity() {
        val c = SessionRestore.compact({ true }, 3, 1, "1-.", 1)
        assertEquals("1-.", c.results)
        assertEquals(1, c.index)
        assertEquals(1, c.correct)
    }

    @Test fun compactFinishedSessionKeepsIndexAtEnd() {
        val c = SessionRestore.compact({ it != 0 }, 3, 3, "011", 2)
        assertEquals("11", c.results)
        assertEquals(2, c.index)
        assertEquals(2, c.correct)
        assertFalse(c.currentDropped)
    }

    @Test fun compactHandlesShortResultsAndLegacyEmpty() {
        val short = SessionRestore.compact({ it != 0 }, 3, 0, "1", 1)
        assertEquals("..", short.results)
        assertEquals(0, short.correct)
        val legacy = SessionRestore.compact({ it != 0 }, 3, 1, "", 1)
        assertEquals("..", legacy.results)
        assertEquals(1, legacy.correct) // 旧形式は保存値を使う
        assertEquals(0, SessionRestore.compact({ true }, 2, -5, "", -3).index)
        assertEquals(0, SessionRestore.compact({ true }, 2, -5, "", -3).correct)
    }

    @Test fun compactAllDroppedIsEmpty() {
        val c = SessionRestore.compact({ false }, 2, 1, "10", 1)
        assertTrue(c.keptPositions.isEmpty())
        assertEquals("", c.results)
        assertEquals(0, c.index)
    }
}
