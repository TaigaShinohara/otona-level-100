package com.taigashinohara.otonalevel100

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** 必修（docs/MUST_KNOW.md）。問題を入れ替えても壊れない条件だけを確かめる。 */
class MustKnowTest {
    private val today = 100L
    private val must = setOf("m1", "m2", "m3", "m4", "m5", "m6")

    private fun q(id: String, type: QType = QType.QUIZ) =
        Questions.all.first { it.type == type }.copy(id = id, difficulty = 1)

    private val pool = must.map { q(it) } + (1..30).map { q("r$it") } + (1..30).map { q("n$it") }

    private fun due(count: Int) = (1..count).associate { "r$it" to ReviewLogic.State(1, today - it, 0) }

    private fun daily(
        pool: List<Question>, states: Map<String, ReviewLogic.State>, size: Int = 5,
        seasonal: List<Question> = emptyList(), seed: Int = 1,
        lastSpot: Long = today,
    ) = SessionDesign.pickDaily(pool, states,
        SessionDesign.reviewQueue(pool, states, emptySet(), today, lastSpot),
        seasonal, size, 20, 20, false, Random(seed), must).map { it.id }

    private val alumni = mapOf("n1" to ReviewLogic.State(3, today - 9, 3))

    @Test fun aSpotCheckTakesAReviewPlaceEveryOtherDayAndNeverAMustPlace() {
        for (seed in 1..20) {
            val before = daily(pool, due(8), seed = seed)
            val picked = daily(pool, due(8) + alumni, seed = seed, lastSpot = today - 2)
            assertTrue("n1" in picked)
            assertEquals(before.count { it in must }, picked.count { it in must })
            assertEquals(before.count { it in due(8) } - 1, picked.count { it in due(8) })
            assertTrue("n1" !in daily(pool, due(8) + alumni, seed = seed, lastSpot = today - 1))
            assertTrue("n1" !in daily(pool, due(8) + alumni, seed = seed, lastSpot = today))
        }
    }

    @Test fun theSpotCheckRestsOnHeavyDaysAndInShortSets() {
        assertTrue("n1" in daily(pool, due(15) + alumni, lastSpot = Long.MIN_VALUE))
        assertTrue("n1" !in daily(pool, due(16) + alumni, lastSpot = Long.MIN_VALUE))
        assertTrue("n1" !in daily(pool, due(8) + alumni, size = 3, lastSpot = Long.MIN_VALUE))
    }

    @Test fun everyIdIsABaseQuestion() {
        val known = Questions.all.map { it.id }.toSet()
        assertEquals(emptySet<String>(), MustKnow.ids - known)
    }

    @Test fun theListStaysSmallEnoughToMeetBeforeLevel100() {
        assertTrue("必修は${MustKnow.ids.size}問", MustKnow.ids.size in 1..110)
    }

    @Test fun unmetMustKnowComesBeforeOtherNewQuestions() {
        assertTrue(daily(pool, emptyMap()).all { it in must })
    }

    @Test fun reviewsCannotTakeEverySlot() {
        val set = daily(pool, due(8))
        assertEquals(5, set.distinct().size)
        assertEquals(2, set.count { it in must })
        // The oldest reviews keep the other places.
        assertEquals(setOf("r8", "r7", "r6"), set.filter { it !in must }.toSet())
        assertEquals(1, daily(pool, due(8), size = 3).count { it in must })
    }

    @Test fun aReviewBacklogGetsOneMoreSlot() {
        val busy = MustKnow.BUSY_REVIEWS
        assertEquals(2, daily(pool, due(busy)).count { it in must })
        assertEquals(1, daily(pool, due(busy + 1)).count { it in must })
        assertEquals(0, daily(pool, due(busy + 1), size = 3).count { it in must })
    }

    @Test fun aSeasonalQuestionDoesNotTakeAMustKnowSlot() {
        val season = q("s1")
        assertEquals(2, daily(pool, due(8), seasonal = listOf(season)).count { it in must })
        assertTrue("s1" in daily(pool, due(2), seasonal = listOf(season)))
    }

    @Test fun addingACardKeepsTheMustKnowSlots() {
        val cards = pool + (1..5).map { q("c$it", QType.CARD) }
        repeat(20) { seed -> assertEquals(2, daily(cards, due(8), seed = seed).count { it in must }) }
    }

    @Test fun onceAllAreMetTheUsualRulesReturn() {
        val met = must.associateWith { ReviewLogic.State(1, today + 5, 1) }
        assertTrue(daily(pool, met + due(8)).all { it.startsWith("r") })
        assertEquals(5, daily(pool, met).count { it.startsWith("r") || it.startsWith("n") })
    }
}
