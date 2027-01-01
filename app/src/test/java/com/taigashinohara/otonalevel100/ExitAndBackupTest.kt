package com.taigashinohara.otonalevel100

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import java.time.LocalDate
import kotlin.random.Random
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Lv.100の出口、出題の偏り、思い出した復習の扱い、検索、記録の控え。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExitAndBackupTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val today get() = ProgressStore.today()
    private fun prefs(name: String) = context.getSharedPreferences(name, Context.MODE_PRIVATE)
    private fun learn(store: ProgressStore, count: Int) = MustKnow.ids.take(count)
        .forEach { store.saveState(it, ReviewLogic.State(3, today + 9, 3)) }

    @Test fun exitWaitsForLearnedMustKnowQuestions() {
        val store = ProgressStore(context)
        store.xp = LevelSystem.totalXpToMax() + 500
        learn(store, MustKnow.EXIT - 1)
        assertEquals(99, store.levelFor(store.xp))
        assertTrue(store.waitingAtExit)
        store.addXp(isReview = true, streakAfter = 1)
        assertEquals(99, store.levelFloor)
        learn(store, MustKnow.EXIT)
        store.addXp(isReview = true, streakAfter = 1)
        assertEquals(100, store.levelFloor)
        assertFalse(store.waitingAtExit)
    }

    @Test fun peopleAlreadyOutsideStayOutside() {
        val store = ProgressStore(context)
        store.levelFloor = 100
        assertEquals(100, store.levelFor(0))
        assertFalse(store.waitingAtExit)
    }

    @Test fun recallCountsAsOneReviewButNeverGraduates() {
        val store = ProgressStore(context)
        store.saveState("keigo1", ReviewLogic.State(1, today, 1))
        store.rateTicket("keigo1", today, independent = true)
        assertEquals(ReviewLogic.State(2, today + 3, 2), store.stateFor("keigo1"))
        assertEquals(0, store.xp)
        // 期日の前、ヒントを見た回、卒業がかかる回は動かさない。
        store.rateRecall("keigo1", today, independently = true)
        assertEquals(ReviewLogic.State(2, today + 3, 2), store.stateFor("keigo1"))
        store.saveState("keigo2", ReviewLogic.State(1, today, 1))
        store.rateRecall("keigo2", today, independently = false)
        assertEquals(ReviewLogic.State(1, today, 1), store.stateFor("keigo2"))
        store.saveState("keigo2", ReviewLogic.State(2, today, 2))
        store.rateRecall("keigo2", today, independently = true)
        assertEquals(ReviewLogic.State(2, today, 2), store.stateFor("keigo2"))
    }

    @Test fun thirtyDaysMeetEveryGenre() {
        val states = mutableMapOf<String, ReviewLogic.State>()
        for (day in 1..30L) {
            val queue = SessionDesign.reviewQueue(Questions.pool, states, emptySet(), day, Long.MIN_VALUE)
            SessionDesign.pickDaily(Questions.all, states, queue, emptyList(), 5, 20, day.toInt(), false, Random(day), MustKnow.ids)
                .forEach { q -> states[q.id] = ReviewLogic.onAnswer(states[q.id] ?: ReviewLogic.initial(day), true, day) }
        }
        val met = Questions.all.filter { it.id in states }.map { it.category }.toSet()
        assertEquals(Questions.categories.toSet(), met)
    }

    @Test fun chosenWorryComesFirstAndUnsureHasNoBias() {
        val worry = Worry.PAPERS.genres
        val none = SessionDesign.ReviewQueue(emptyList(), null)
        fun fresh(genres: List<String>) = (1..20).flatMap { seed ->
            SessionDesign.pickDaily(Questions.all, emptyMap(), none, emptyList(), 5, 5, 3, false, Random(seed), MustKnow.ids, genres)
        }.count { it.category in worry } / 100f
        assertTrue(fresh(worry) >= 0.6f)
        assertTrue(fresh(Worry.UNSURE.genres) < 0.4f)
    }

    @Test fun previewsRestForSevenDailySets() {
        val question = Questions.byId("keigo1")!!
        for (results in listOf("11111", "11011", "1-111", "00000")) for (level in listOf(5, 50, 80, 100)) {
            val history = mutableListOf<String>()
            val shown = (0 until 40).map { visit ->
                val story = ParkPost.write(LocalDate.of(2026, 12, 1).toEpochDay() + visit, question, results, level, visit, 3, 2,
                    history.takeLast(ParkPost.REST))
                history += story.id
                story.preview
            }
            shown.windowed(ParkPost.REST + 1).forEach { assertEquals(it.size, it.toSet().size) }
        }
    }

    @Test fun wardenDoesNotRepeatTheResultLineOnConsecutiveDays() {
        for (warden in Warden.entries) for ((correct, attempted) in listOf(3 to 5, 5 to 5, 0 to 0))
            for (day in 0L..12L) assertFalse(warden.result(correct, attempted, 5 - attempted, day) ==
                warden.result(correct, attempted, 5 - attempted, day + 1))
    }

    @Test fun searchFindsEverydayWordsInAnyWriting() {
        assertTrue(QuestionSearch.find("香典").any { it.id == "manner2" })
        assertEquals(QuestionSearch.find("AED"), QuestionSearch.find("ａｅｄ"))
        assertTrue(QuestionSearch.find("aed").any { it.id == "safety13" })
        assertEquals(QuestionSearch.find("インフレ"), QuestionSearch.find("いんふれ"))
        assertTrue(QuestionSearch.find("敷金　返").any { it.id == "law3" })
        assertTrue(QuestionSearch.find("  ").isEmpty())
        assertTrue(QuestionSearch.find("ぬるぽ").isEmpty())
    }

    private fun fill() {
        val store = ProgressStore(context)
        store.xp = 1234; store.levelFloor = 40; store.lastDailyDay = today
        learn(store, 12)
        store.toggleUsed("keigo1")
        store.rateRecall("keigo2", today, independently = false)
        NotebookStore(context).read("cover")
        JournalStore(context).save(JournalEntry(id = "a", level = 40, body = "今日のこと\"引用\""))
    }

    private fun snapshot() = listOf("otona_progress", "park_notebook", "park_private_pages").map { prefs(it).all.toMap() }

    @Test fun backupReturnsEveryRecord() {
        fill()
        val before = snapshot()
        val file = Backup.write(context)
        listOf("otona_progress", "park_notebook", "park_private_pages").forEach { prefs(it).edit().clear().putString("s_items", "old").commit() }
        val contents = assertNotNull(Backup.read(file)).let { Backup.read(file)!! }
        assertEquals(40, contents.level)
        assertEquals(12, contents.remembered)
        assertTrue(Backup.restore(context, contents))
        assertEquals(before, snapshot())
    }

    @Test fun brokenBackupIsRefusedWithoutTouchingRecords() {
        fill()
        val before = snapshot()
        val good = Backup.write(context)
        fun edit(change: (JSONObject) -> Unit) = JSONObject(good).also(change).toString()
        fun progress(file: JSONObject) = file.getJSONObject("books").getJSONObject("otona_progress")
        val broken = listOf(
            "", "x", "[]", "null", good.dropLast(20), good.take(good.length / 2),
            edit { it.put("app", "other") }, edit { it.put("format", 9) },
            edit { it.getJSONObject("books").remove("park_notebook") },
            edit { progress(it).remove("xp") },
            edit { progress(it).put("xp", JSONObject().put("text", "12")) },
            edit { progress(it).put("level_floor", JSONObject().put("int", 900)) },
            edit { progress(it).put("q_keigo1", JSONObject().put("text", "3,x,3")) },
            edit { progress(it).put("last_daily_day", JSONObject().put("int", 3)) },
            edit { it.getJSONObject("books").getJSONObject("park_private_pages").put("page/a", JSONObject().put("text", "{")) },
        )
        broken.forEach { assertNull(it.take(80), Backup.read(it)) }
        assertEquals(before, snapshot())
        // 新しい版で増えた項目は、読み飛ばして戻せる。
        assertNotNull(Backup.read(edit { progress(it).put("future", JSONObject().put("int", 1)) }))
    }

    @Test fun mustKnowQuestionsAskForUseNotGrammarTerms() {
        val terms = Regex("尊敬語|謙譲語|丁寧語|二重敬語|どの動詞|が表す動作|の意味は？")
        MustKnow.ids.map { Questions.byId(it)!! }.forEach { q ->
            assertFalse(q.id + q.prompt, terms.containsMatchIn(q.prompt))
            assertTrue(q.id, q.everydayUse.isNotBlank())
        }
    }

    @Test fun everyMustKnowQuestionHasACheckedSource() {
        for (id in MustKnow.ids) {
            val ref = QuestionSources.referenceFor(Questions.all.first { it.id == id })
            assertTrue(id, ref.isSource && ref.reviewedOn != null)
        }
    }
}
