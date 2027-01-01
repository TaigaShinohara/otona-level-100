package com.taigashinohara.otonalevel100

import android.graphics.Color
import android.graphics.Rect
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ScrollView
import android.widget.TextView
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlertDialog
import java.io.File
import java.io.FileOutputStream

/**
 * Pre-delivery UI verification (AGENTS.md standard, 2026-11-23): the main
 * screens are rendered on the JVM with Robolectric (native graphics), checked
 * for the layout-collapse failure mode (zero-height / missing content), driven
 * through the real tab/session navigation, and captured as PNG screenshots
 * (Roborazzi + a plain bitmap dump under build/outputs/ui-check/ for eyeball
 * review). Covered set: home (first screen), question, categories, review,
 * result. The first-run onboarding has its own OnboardingTest.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h640dp-xxhdpi")
class UiVerificationTest {
    @org.junit.Before
    fun onboardingAlreadySeen() = finishOnboarding()

    // Note: captures use the file overload of captureRoboImage. The
    // RoborazziRule + LastImage combination requires a Compose capture root
    // and throws for plain View hierarchies like this app's.

    private val tabLabels = setOf("ホーム", "復習", "カテゴリ")

    /** 出口が開くまでに要る必修を、[except] を除いて [count] 問ぶん卒業させておく。 */
    private fun learnMust(store: ProgressStore, count: Int, except: String) = MustKnow.ids.filter { it != except }.take(count)
        .forEach { store.saveState(it, ReviewLogic.State(3, ProgressStore.today() + 9, 3)) }

    @Test fun defeatingTheWardenSurvivesRestartAndChangesService() {
        val a = launchWithQuestion("keigo1", LevelSystem.totalXpToMax() - 10, 99, 99)
        learnMust(ProgressStore(a), MustKnow.EXIT, except = "keigo1")
        val q = requireNotNull(Questions.byId("keigo1"))
        click(a, q.choices[q.answerIndex])
        assertTrue(texts(a).contains(Warden.VERDICT))
        assertTrue(texts(a).any { Warden.SURRENDER in it })
        val b = launch()
        click(b, "結果を見る")
        assertTrue(texts(b).any { "二度とお越しに" in it })
        capture(b, "warden-defeat")
        click(b, "大人としてホームへ")
        assertTrue(texts(b).any { Warden.DEFEATED.home in it })
        capture(b, "warden-free")
        click(b, "園の案内")
        pressInNotice("夢の遊園地の掟")
        val rules = ShadowAlertDialog.getLatestAlertDialog()
        assertTrue(allViews(rules.window!!.decorView).filterIsInstance<TextView>().any { Warden.SURRENDER in it.text })
        pressInNotice("閉じる")
        click(b, "復習")
        assertTrue(texts(b).any { Warden.DEFEATED.review in it })
        click(b, "カテゴリ")
        assertTrue(texts(b).any { Warden.DEFEATED.wheel in it })
        capture(b, "warden-wheel")
    }

    @Test @Config(sdk = [36], qualifiers = "w411dp-h914dp-xxhdpi")
    fun adultMissCannotRevokeStatusOrReplayEnding() {
        val a = launchWithQuestion("keigo1", floor = 100, startLevel = 100)
        val q = requireNotNull(Questions.byId("keigo1"))
        click(a, q.choices[(q.answerIndex + 1) % q.choices.size])
        assertTrue(texts(a).any { Warden.DEFEATED.wrong in it })
        click(a, "結果を見る")
        assertTrue(texts(a).contains(Warden.DEFEATED.title))
        assertFalse(texts(a).contains(Warden.VERDICT))
        assertEquals(100, ProgressStore(a).levelFloor)
    }

    @Test @Config(sdk = [36], qualifiers = "w411dp-h914dp-xxhdpi")
    fun shelfMapsEveryBottleEvenWhenHeightConstrained() {
        val a = launch()
        val shelf = allViews(a.window.decorView).filterIsInstance<BottleShelf>().single()
        for (height in listOf(100, 320)) {
            shelf.maxHeight = height
            shelf.measure(View.MeasureSpec.makeMeasureSpec(600, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
            shelf.layout(0, 0, 600, shelf.measuredHeight)
            repeat(18) { i ->
                val x = 300f + (i % 9 - 4) * 390f / 9 * shelf.unit
                val y = (53 + i / 9 * 106) * shelf.unit
                assertEquals(i, shelf.genreAt(x, y))
            }
        }
    }

    @Test fun yesterdayExplanationAndRestoredResultDoNotCompleteToday() {
        val a = launchWithQuestion("keigo2")
        val store = ProgressStore(a)
        val yesterday = ProgressStore.today() - 1
        click(a, "お疲れ様でした")
        val answered = requireNotNull(store.loadSession())
        assertEquals(ProgressStore.today(), answered.lastAnswerDay)
        store.saveSession(answered.copy(lastAnswerDay = yesterday))
        a.finish()
        val b = launch()
        assertNoCollapse(b, "詳しく見る")
        click(b, "結果を見る")
        assertEquals(yesterday, store.lastDailyDay)
        assertNoCollapse(b, "日の記録", "前回のおさらい")
        assertFalse(texts(b).any { "今日の日課" in it })
        b.finish()
        val restored = launch()
        assertNoCollapse(restored, "日の記録", "今日の5問をはじめる")
        assertEquals(1, store.sessionsDone)
        assertEquals(1, store.totalAnswered)
        assertEquals(1, store.notebookSets)
        capture(restored, "previous-result")
        click(restored, "ホーム")
        assertButtonFullyVisible(restored, "今日の5問をはじめる")
        assertEquals(null, findButton(restored, "おかわり5問"))
    }

    @Test fun returningFromTheBackgroundRedatesTheVisibleResult() {
        val zone = java.util.TimeZone.getDefault()
        try {
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("GMT-12:00"))
            val day = ProgressStore.today()
            val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
            val a = controller.get()
            val store = ProgressStore(a)
            store.saveSession(ProgressStore.SavedSession(
                listOf(ProgressStore.SavedItem("keigo2", listOf(0, 1, 2, 3))),
                1, 1, 10, 1, 0, 0, false, -1, true, results = "1", lastAnswerDay = day
            ))
            store.lastDailyDay = day
            controller.recreate()
            val result = controller.get()
            settle(result)
            assertNoCollapse(result, "今日の日課")
            controller.pause().stop()
            java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("GMT+14:00"))
            assertTrue(ProgressStore.today() > day)
            controller.restart().start().resume().visible()
            settle(result)
            assertNoCollapse(result, "日の記録", "今日の5問をはじめる")
            assertFalse(texts(result).any { "今日の日課" in it })
            assertEquals(day, store.lastDailyDay)
            click(result, "今日の5問をはじめる")
            assertEquals(5, store.loadSession()!!.items.size)
            assertEquals(0, store.totalAnswered)
        } finally {
            java.util.TimeZone.setDefault(zone)
        }
    }

    @Test fun skipAfterMidnightAndLegacySaveNeverInventAnAnswerDay() {
        val a = launchWithQuestion("keigo1")
        val store = ProgressStore(a)
        val saved = store.loadSession()!!
        store.saveSession(saved.copy(items = saved.items + ProgressStore.SavedItem("keigo2", emptyList()),
            index = 1, results = "0.", lastAnswerDay = ProgressStore.today() - 1))
        val b = launch()
        click(b, "とばす\n間違えたことにはなりません")
        assertEquals(ProgressStore.today() - 1, store.lastDailyDay)
        store.saveSession(saved.copy(index = 1, results = "0"))
        b.getSharedPreferences("otona_progress", 0).edit().remove("s_answer_day").apply()
        val c = launch()
        assertNoCollapse(c, "前回の記録")
        assertEquals(ProgressStore.today() - 1, store.lastDailyDay)
        assertEquals(2, store.sessionsDone)
    }

    @Test fun legacyGradesKeepEarnedPointsAndDoNotAttributeRewordedChoicesToThePlayer() {
        val a = launchWithQuestion("keigo2")
        val store = ProgressStore(a)
        store.saveSession(store.loadSession()!!.copy(mode = 1, correct = 1, xp = 10, results = "1",
            answered = true, chosen = 1))
        a.getSharedPreferences("otona_progress", 0).edit().remove("s_answer_day").apply()
        val b = launch()
        assertNoCollapse(b, "更新前の採点記録です", Questions.byId("keigo2")!!.explanation)
        assertFalse(allViews(b.window.decorView).any { it.contentDescription?.startsWith("あなたの回答") == true })
        click(b, "結果を見る")
        assertNoCollapse(b, "+10 ポイント")
        assertFalse(texts(b).any { "加点なし" in it })
    }

    @Test fun earlyPracticeMissAndHitProtectGraduationAndLeaveDueItemsForReview() {
        val a = launch()
        val today = ProgressStore.today()
        val store = ProgressStore(a)
        val progress = ReviewLogic.State(2, today + 3, 2)
        store.saveState("keigo2", progress)
        store.saveState("keigo1", ReviewLogic.State(1, today, 1))
        click(a, "復習")
        assertNoCollapse(a, "加点なし・卒業に影響なし", "1問を復習する")
        click(a, "もう一度練習（1問）")
        assertNoCollapse(a, "加点なし・卒業に影響なし")
        assertEquals("keigo2", store.loadSession()!!.items.single().qid)
        click(a, "お先に失礼します")
        assertEquals(progress, store.stateFor("keigo2"))
        assertEquals(today + 1, store.recallDay("keigo2"))
        click(a, "結果を見る")
        assertNoCollapse(a, "加点なし")
        click(a, "復習")
        click(a, "もう一度練習（1問）")
        click(a, "お疲れ様でした")
        assertEquals(progress, store.stateFor("keigo2"))
        assertEquals(0, store.xp)
        assertTrue(ReviewLogic.isGraduated(ReviewLogic.onAnswer(store.stateFor("keigo2")!!, true, today + 3)))
    }

    @Test fun offScheduleMissNeverMovesPendingConfirmationOrStreak() {
        val a = launchWithQuestion("keigo2")
        val store = ProgressStore(a)
        val state = ReviewLogic.State(4, ProgressStore.today() + 2, 4)
        store.saveState("keigo2", state)
        store.setConfirm("keigo2", true)
        store.saveSession(store.loadSession()!!.copy(mode = 3, streak = 2))
        val b = launch()
        assertNoCollapse(b, "加点なし・卒業に影響なし")
        click(b, "お先に失礼します")
        assertEquals(2, store.loadSession()!!.streak)
        assertEquals(state, store.stateFor("keigo2"))
        assertTrue(store.isConfirm("keigo2"))
        assertEquals(Long.MIN_VALUE, store.lastSpotCheckDay)
    }

    @Test fun tomorrowGraduationLearningAndGraduatedStaySeparate() {
        val a = launch()
        val day = ProgressStore.today()
        val store = ProgressStore(a)
        store.totalAnswered = 6
        store.totalCorrect = 6
        store.xp = 80
        store.sessionsDone = 2
        store.saveState("keigo1", ReviewLogic.State(1, day + 1, 1))
        store.saveState("keigo2", ReviewLogic.State(2, day + 1, 2))
        store.saveState("keigo3", ReviewLogic.State(3, day + 5, 3))
        click(a, "ホーム")
        assertNoCollapse(a, "覚えた 1問　練習中 2問")
        capture(a, "learning-shelf")
        click(a, "カテゴリ")
        assertNoCollapse(a, "練習中 2問", "覚えた 1問")
        capture(a, "learning-wheel")
        click(a, "復習")
        assertNoCollapse(a, "明日の正解で卒業できる問題が1問", "加点なし・卒業に影響なし")
        capture(a, "learning-tomorrow")
    }

    @Test fun dailyRecallHidesChoicesUntilRequestedAndSurvivesRestart() {
        val a = launch()
        val q = Questions.byId("keigo53")!!
        val store = ProgressStore(a)
        store.saveState(q.id, ReviewLogic.State(2, ProgressStore.today(), 2))
        click(a, "今日の5問をはじめる")
        val start = store.loadSession()!!
        assertEquals(5, start.items.size)
        assertEquals(q.id, start.items.first().qid)
        assertNoCollapse(a, q.prompt, "4択を見る")
        q.choices.forEach { assertEquals(null, findButton(a, it)) }
        capture(a, "recall-before-choices")
        a.finish()
        val b = launch()
        click(b, "言えた・4択で確かめる")
        assertEquals(0, store.totalAnswered)
        assertEquals(start.items, store.loadSession()!!.items)
        b.finish()
        val c = launch()
        assertEquals(null, findButton(c, "言えた・4択で確かめる"))
        click(c, q.answerText)
        assertEquals(1, store.totalAnswered)
        assertTrue(ReviewLogic.isGraduated(store.stateFor(q.id)!!))
    }

    @Test fun reviewKeepsTheExactQuestionAcrossRevealAndShowsFiguresOnTheTicket() {
        val a = launch()
        val store = ProgressStore(a)
        val q = Questions.byId("sign5")!!
        store.saveState(q.id, ReviewLogic.State(1, ProgressStore.today(), 1))
        click(a, "復習")
        click(a, "1問を復習する")
        assertNoCollapse(a, q.prompt, "4択を見る")
        fun hasFigure() = allViews(a.window.decorView).any { it is SignView && it.isShown }
        assertTrue(hasFigure())
        capture(a, "recall-sign")
        click(a, "4択を見る")
        assertNoCollapse(a, q.prompt, q.answerText)
        assertTrue(hasFigure())
        click(a, q.answerText)
        click(a, "結果を見る")
        assertNoCollapse(a, q.scene, q.applicationAnswer)
        val example = allViews(a.window.decorView).filterIsInstance<TextView>().single { it.text == q.everydayUse }
        val bounds = Rect()
        assertTrue(example.getGlobalVisibleRect(bounds))
        assertEquals(example.height, bounds.height())
        assertTrue(hasFigure())
        capture(a, "ticket-sign")
    }

    @Test fun plannedSceneRemainsAvailableDuringAnInterruptedSet() {
        val a = launchWithQuestion("keigo2")
        val q = Questions.byId("keigo2")!!
        val store = ProgressStore(a)
        click(a, q.answerText)
        val saved = store.loadSession()
        store.planRecall(q.id, ProgressStore.today() - 1, independently = false)
        click(a, "ホーム")
        capture(a, "paused-recall")
        click(a, "思い出す練習　今日の予定 1問")
        val dialog = ShadowAlertDialog.getLatestAlertDialog()
        assertTrue(allViews(dialog.window!!.decorView).filterIsInstance<TextView>().any { it.text == turns.getValue(q.id).prompt })
        fun tapBoard(text: String) {
            allViews(dialog.window!!.decorView).first { it is Button && it.text == text && shown(it) }.performClick()
            settle(a)
        }
        tapBoard("答え合わせ")
        tapBoard("言えた")
        pressInNotice("閉じる")
        settle(a)
        assertEquals(ProgressStore.today() + 7, store.recallDay(q.id))
        assertEquals(null, findButton(a, "思い出す練習　今日の予定 1問"))
        assertNotNull(findButton(a, "思い出す練習"))
        assertEquals(saved, store.loadSession())
        click(a, "今日の1問のつづき（1/1・解説）")
        assertNoCollapse(a, q.explanation)
        assertEquals(1, store.totalAnswered)
    }

    @Test fun fiveCorrectAnswersDoNotRepeatTheSameReactionAndNeverShowTheConsolationTicket() {
        val a = launchWithQuestion("keigo2")
        val store = ProgressStore(a)
        val ids = listOf("keigo2", "manner9", "keigo53", "keigo1", "manner5")
        store.saveSession(store.loadSession()!!.copy(items = ids.map { ProgressStore.SavedItem(it, emptyList()) }))
        val screen = launch()
        val lines = mutableListOf<String>()
        ids.forEachIndexed { i, id ->
            click(screen, Questions.byId(id)!!.answerText)
            lines += texts(screen).filter { it.startsWith("管理人「") }
            click(screen, if (i == 4) "結果を見る" else "次へ")
        }
        lines += texts(screen).filter { it.startsWith("管理人「") }
        assertTrue(lines.isNotEmpty())
        assertEquals(lines.distinct(), lines)
        assertFalse(texts(screen).contains("ひまわりの切符"))
        assertEquals(80, store.xp)
        assertTrue(store.notebookFound)
        capture(screen, "first-perfect")
    }

    @Test @Config(sdk = [36], qualifiers = "w411dp-h914dp-xxhdpi")
    fun firstAllMissShowsOneFriendTicketAndNoRepeatedTauntEvenAfterRestore() {
        val a = launchWithQuestion("keigo2")
        val store = ProgressStore(a)
        val ids = listOf("keigo2", "manner9", "keigo53", "keigo1", "manner5")
        store.saveSession(store.loadSession()!!.copy(items = ids.map { ProgressStore.SavedItem(it, emptyList()) }))
        var screen = launch()
        var taunts = 0
        ids.forEachIndexed { i, id ->
            val q = Questions.byId(id)!!
            click(screen, q.choices[(q.answerIndex + 1) % 4])
            if (i == 0) {
                screen.finish()
                screen = launch()
            }
            taunts += texts(screen).count { Warden.NURSERY.wrong in it }
            click(screen, if (i == 4) "結果を見る" else "次へ")
        }
        assertEquals(1, taunts + texts(screen).count { Warden.NURSERY.wrong in it })
        assertNoCollapse(screen, "ひまわりの切符", "私も全部外した日がある", "お疲れ様でした")
        assertEquals(1, texts(screen).count { it == "ひまわりの切符" })
        assertFalse(store.notebookFound)
        assertEquals(0, store.xp)
        capture(screen, "first-zero")
    }

    @Test fun thirdScheduledSuccessCelebratesGraduationImmediately() {
        val a = launch()
        val store = ProgressStore(a)
        store.saveState("econ4", ReviewLogic.State(2, ProgressStore.today(), 2))
        click(a, "復習")
        click(a, "1問を復習する")
        click(a, "言えた・4択で確かめる")
        click(a, "貿易黒字")
        assertTrue(texts(a).any { it.contains("この問題は卒業") })
        assertTrue(ReviewLogic.isGraduated(store.stateFor("econ4")!!))
    }

    @Test fun dueReviewShowsGraduationAndRemembersMiss() {
        val a = launch()
        val store = ProgressStore(a)
        val today = ProgressStore.today()
        store.saveState("econ4", ReviewLogic.State(1, today - 1, 0))
        store.saveState("keigo1", ReviewLogic.State(2, today, 2))
        click(a, "復習")
        assertTrue(texts(a).any { it.contains("卒業できる問題が1問") })
        click(a, "2問を復習する")
        // 前の回に間違えた問題は、思い出す手順を挟まずに4択で確かめる。
        assertEquals(null, findButton(a, "4択を見る"))
        click(a, "貿易黒字")
        assertTrue(texts(a).any { it.contains("今度は思い出せた") })
        click(a, "次へ")
        click(a, "まだ迷う・4択を見る")
        click(a, "部長が申されました")
        click(a, "結果を見る")
        click(a, "今日のおさらい")
        var board = ShadowAlertDialog.getLatestAlertDialog()
        fun visible(text: String) = allViews(board.window!!.decorView).filterIsInstance<TextView>()
            .any { it.text == text && shown(it) }
        fun press(text: String) {
            allViews(board.window!!.decorView).first { it is Button && it.text.toString() == text && shown(it) }.performClick()
            settle(a)
        }
        val first = Questions.byId("keigo1")!!
        assertTrue(visible(first.scene))
        assertFalse(visible(first.explanation))
        val xp = store.xp
        assertFalse(visible(first.recallHint))
        press("ヒント")
        assertTrue(visible(first.recallHint))
        assertFalse(visible(first.applicationAnswer))
        press("答え合わせ")
        assertTrue(visible(first.everydayUse))
        assertFalse(visible(first.recallHint))
        press("言えた")
        assertEquals(today + 1, store.recallDay(first.id))
        press("次の場面へ")
        assertFalse(visible(first.explanation))
        assertFalse(visible(first.everydayUse))
        press("答え合わせ")
        val trade = Questions.byId("econ4")!!
        assertTrue(visible(trade.applicationAnswer))
        assertFalse(visible(trade.explanation))
        press("元の問題と比べる")
        val dialog = ShadowAlertDialog.getLatestAlertDialog()
        assertTrue(allViews(dialog.window!!.decorView).filterIsInstance<TextView>().any { it.text == trade.explanation })
        pressInNotice("場面に戻る")
        assertTrue(visible(trade.applicationAnswer))
        press("まだだった")
        assertEquals(today + 1, store.recallDay(trade.id))
        press("言えた")
        assertEquals(today + 7, store.recallDay(trade.id))
        assertTrue(store.usedIds().isEmpty())
        press("閉じる")
        click(a, "ジャンル別の内訳")
        assertEquals(2, allViews(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView)
            .count { it is TextView && it.text.contains("問中") })
        pressInNotice("閉じる")
        click(a, "ホームへ戻る")
        click(a, "思い出す練習")
        board = ShadowAlertDialog.getLatestAlertDialog()
        press("使った場面を探す")
        pressInNotice("経済・ニュース　1問")
        pressInNotice(Questions.byId("econ4")!!.scene)
        settle(a)
        assertTrue(visible(Questions.byId("econ4")!!.scene))
        press("実生活で使えたと記録")
        assertTrue("econ4" in ProgressStore(a).usedIds())
        assertEquals(1, store.usedIds().size)
        press("使えた記録を取り消す")
        assertTrue(store.usedIds().isEmpty())
        assertEquals(xp, store.xp)
    }

    @Test fun dueScenesComeFirstWithoutChangingQuizProgress() {
        val store = ProgressStore(launch())
        val items = Questions.pool.take(4)
        val day = 30000L
        store.planRecall(items[0].id, day, true)
        store.planRecall(items[1].id, day, false)
        assertEquals(items.drop(2), store.recallOrder(items, day).take(2))
        assertEquals(items[1], store.recallOrder(items, day + 1).first())
        assertEquals(items[1], store.recallOrder(items, day + 7).first())
        store.planRecall(items[1].id, day + 7, true)
        assertEquals(items[0], store.recallOrder(items, day + 7).first())
        assertTrue(store.allStates().isEmpty())
        assertTrue(store.usedIds().isEmpty())
    }

    @Test fun deferredTicketRemainsAvailableWithoutShorteningIndependentPractice() {
        val a = launchWithQuestion("keigo2")
        val day = ProgressStore.today()
        val store = ProgressStore(a)
        a.getSharedPreferences("otona_progress", 0).edit()
            .putLong("ticket_day", day - 1).putString("ticket_id", "keigo2").apply()
        val q = requireNotNull(Questions.byId("keigo2"))
        store.planRecall(q.id, day, true)
        click(a, q.answerText)
        click(a, "昨日の切符を開く")
        pressInNotice("あとで練習する")
        settle(a)
        assertEquals(day + 7, store.recallDay(q.id))
        assertEquals(q, store.dueTicket(day))
        assertEquals(q, store.dueTicket(day + 1))
        click(a, "ホームへ戻る")
        click(a, "思い出す練習　今日の予定 1問")
        val notice = ShadowAlertDialog.getLatestAlertDialog()
        fun tap(text: String) {
            allViews(notice.window!!.decorView).first { it is Button && it.text == text && shown(it) }.performClick()
            settle(a)
        }
        tap("ヒント")
        tap("答え合わせ")
        tap("言えた")
        assertTrue(store.stampedIds().isEmpty())
        assertEquals(null, store.dueTicket(day))
        assertEquals(day + 1, store.recallDay(q.id))
    }

    @Test fun theMissOnTheTicketWinsOverAnEarlierHitAndOtherDuePractice() {
        val a = launch()
        val day = ProgressStore.today()
        val store = ProgressStore(a)
        val ids = listOf("keigo2", "keigo39", "manner17")
        val items = ids.map { ProgressStore.SavedItem(it, listOf(0, 1, 2, 3)) }
        val session = ProgressStore.SavedSession(items, 3, 2, 20, 1, 0, 0, false, -1,
            true, results = "101", lastAnswerDay = day)
        store.planRecall("manner17", day - 2, false)
        store.saveSession(session, completed = true)
        assertEquals("keigo39", store.ticket(day)?.id)
        assertEquals(0L, store.recallDay("keigo2"))
        assertEquals(day + 1, store.recallDay("keigo39"))
        assertEquals(day - 1, store.recallDay("manner17"))
        assertEquals("keigo39", store.recallOrder(ids.mapNotNull(Questions::byId), day + 1).first().id)
        val preview = store.preview(day)
        val opening = store.opening(day + 1)
        store.saveSession(session.copy(counted = false))
        store.saveSession(session.copy(results = "011"), completed = true)
        assertEquals("keigo39", store.ticket(day)?.id)
        assertEquals(preview, store.preview(day))
        assertEquals(opening, store.opening(day + 1))
        store.markHint(day + 1)
        assertTrue(ProgressStore(a).ticketHinted(day + 1))
        assertFalse(ProgressStore(a).ticketHinted(day + 2))
    }

    @Test fun dailyCourseFinishesWithOneUnscoredTicketAndWritesANotebookStamp() {
        val a = launchWithQuestion("econ4")
        val store = ProgressStore(a)
        val day = ProgressStore.today()
        store.saveState("keigo2", ReviewLogic.State(1, day, 0))
        store.planRecall("keigo2", day - 1, false)
        a.getSharedPreferences("otona_progress", 0).edit()
            .putLong("ticket_day", day - 1).putString("ticket_id", "keigo2").apply()
        click(a, "貿易黒字")
        val xp = store.xp
        click(a, "昨日の切符を開く")
        val board = ShadowAlertDialog.getLatestAlertDialog()
        fun tap(text: String) {
            allViews(board.window!!.decorView).first { it is Button && it.text == text && shown(it) }.performClick()
            settle(a)
        }
        fun visible(text: String) = allViews(board.window!!.decorView).any {
            it is TextView && text in it.text && shown(it)
        }
        assertTrue(visible(turns.getValue("keigo2").prompt))
        assertFalse(visible("お先に失礼します。"))
        tap("答え合わせ")
        tap("言えた")
        assertTrue(visible("切符にスタンプ"))
        tap("結果を見る")
        assertEquals(day, store.lastDailyDay)
        assertEquals(day + 7, store.recallDay("keigo2"))
        assertEquals(setOf("keigo2"), store.stampedIds())
        assertEquals(1, store.totalAnswered)
        assertEquals(xp, store.xp)
        assertTrue(store.usedIds().isEmpty())
        store.toggleUsed("keigo2")
        val notebook = NotebookScreen(a, NotebookStore(a), 5)
        notebook.open()
        fun read(text: String) {
            allViews(notebook.window!!.decorView).first { it is Button && it.text == text && shown(it) }.performClick()
            settle(a)
        }
        read("自分")
        read("切符のスタンプ　1件")
        read("敬語　1件")
        assertTrue(allViews(notebook.window!!.decorView).any { it is TextView && "お先に失礼します。" in it.text })
        read("自分のページへ")
        read("暮らしで使えた　1件")
        read("敬語　1件")
        assertTrue(allViews(notebook.window!!.decorView).any { it is TextView && "お疲れ様でした" in it.text })
        assertTrue(JournalStore(a).entries(true).isEmpty())
        notebook.dismiss()
    }

    @Test fun yesterdayLetterOpensOnlyOnTheNextVisitDay() {
        val a = launch()
        val day = ProgressStore.today()
        val store = ProgressStore(a)
        store.totalAnswered = 5
        store.sessionsDone = 1
        store.lastDailyDay = day - 1
        click(a, "復習")
        click(a, "ホーム")
        assertNoCollapse(a, ParkLetters.opening(day))
        capture(a, "return-letter")
        store.lastDailyDay = day - 2
        click(a, "復習")
        click(a, "ホーム")
        assertFalse(texts(a).contains(ParkLetters.opening(day)))
    }

    @Test fun recognitionWithoutRecallKeepsTwoSuccessesUntilTomorrow() {
        val a = launch()
        val store = ProgressStore(a)
        val day = ProgressStore.today()
        store.saveState("econ4", ReviewLogic.State(2, day, 2))
        click(a, "復習")
        click(a, "1問を復習する")
        click(a, "まだ迷う・4択を見る")
        a.finish()
        val b = launch()
        click(b, "貿易黒字")
        assertEquals(ReviewLogic.State(2, day + 1, 2), store.stateFor("econ4"))
        assertEquals(1, store.totalCorrect)
        assertNoCollapse(b, "明日は4択を見る前に言えたら卒業")
    }

    @Test fun scheduledPracticeStopsAtItsOwnBoundary() {
        val a = launch()
        val store = ProgressStore(a)
        val day = ProgressStore.today()
        for (id in listOf("keigo2", "econ4", "keigo1"))
            store.saveState(id, ReviewLogic.State(1, day + 2, 1))
        store.planRecall("keigo2", day - 2, false)
        store.planRecall("econ4", day - 1, false)
        store.planRecall("keigo1", day, true)
        click(a, "復習")
        click(a, "思い出す練習　今日の予定 2問")
        val board = ShadowAlertDialog.getLatestAlertDialog()
        fun visible(text: String) = allViews(board.window!!.decorView).filterIsInstance<TextView>()
            .any { it.text == text && shown(it) }
        fun tap(text: String) {
            allViews(board.window!!.decorView).first { it is Button && it.text == text && shown(it) }.performClick()
            settle(a)
        }
        assertTrue(visible("今日の予定　1/2"))
        assertFalse(visible("次の場面へ"))
        tap("答え合わせ")
        assertTrue(visible("お先に失礼します。"))
        tap("言えた")
        tap("次の場面へ")
        assertTrue(visible("今日の予定　2/2"))
        tap("答え合わせ")
        tap("まだだった")
        assertTrue(visible("今日の予定 2問、完了！"))
        assertFalse(visible("最初の場面に戻る"))
        assertEquals(day + 7, store.recallDay("keigo1"))
        tap("おかわり・使った場面を探す")
        assertTrue(visible("使った場面を探す"))
        tap("閉じる")
        assertEquals(null, findButton(a, "思い出す練習　今日の予定 2問"))
    }

    /** 文字が枠の下で切れているボタン。 */
    private fun clippedButtons(activity: MainActivity): List<String> =
        allViews(activity.window.decorView).filterIsInstance<Button>()
            .filter { it.isShown && it.layout != null &&
                it.layout.height > it.height - it.compoundPaddingTop - it.compoundPaddingBottom }
            .map { it.text.toString() }

    @Test fun homeNamesThePracticeWithoutClippingBeforeTheDailySet() {
        val a = launch()
        val store = ProgressStore(a)
        val day = ProgressStore.today()
        store.saveState("keigo2", ReviewLogic.State(1, day + 2, 1))
        store.planRecall("keigo2", day - 1, false)
        click(a, "復習")
        click(a, "ホーム")
        assertNotNull(findButton(a, "思い出す練習"))
        assertEquals(emptyList<String>(), clippedButtons(a))
        capture(a, "home-practice")
    }

    @Test fun practiceStopsAtThreeScenesADayAndCarriesTheRestOver() {
        val a = launch()
        val store = ProgressStore(a)
        val day = ProgressStore.today()
        val items = Questions.pool.take(8)
        items.forEach { store.planRecall(it.id, day - 9, true) }
        // 前日に思い出せなかった場面は、古い予定より先に出す。
        store.planRecall(items.last().id, day - 1, false)
        val first = store.scheduled(items, day)
        assertEquals(ProgressStore.RECALLS_PER_DAY, first.size)
        assertEquals(items.last(), first.first())
        first.forEachIndexed { i, q ->
            store.rateRecall(q.id, day, true)
            assertEquals(ProgressStore.RECALLS_PER_DAY - i - 1, store.scheduled(items, day).size)
        }
        // 予定外の自主練は、今日の分を減らさない。翌日は残りから3問。
        store.rateRecall(first.first().id, day + 1, true)
        val next = store.scheduled(items, day + 1)
        assertEquals(ProgressStore.RECALLS_PER_DAY, next.size)
        assertTrue(next.none { it in first })
    }

    @Test fun ticketCountsTowardTheDaysPractice() {
        val a = launch()
        val store = ProgressStore(a)
        val day = ProgressStore.today()
        val items = Questions.pool.take(6)
        items.forEach { store.planRecall(it.id, day - 9, true) }
        a.getSharedPreferences("otona_progress", 0).edit()
            .putLong("ticket_day", day - 1).putString("ticket_id", items.last().id).apply()
        assertEquals(items.last(), store.scheduled(items, day).first())
        store.rateTicket(items.last().id, day, true)
        assertEquals(2, store.scheduled(items, day).size)
    }

    @Test fun disguiseIsOfferedOnOneResultAndStaysInTheGuide() {
        val a = launchWithQuestion("keigo2", xp = LevelSystem.cumulativeXp(30))
        val q = Questions.byId("keigo2")!!
        click(a, q.answerText)
        click(a, "結果を見る")
        assertNoCollapse(a, "管理人の変装を指定する", "「園の案内」でいつでも選べます。")
        capture(a, "disguise-offer")
        a.finish()
        val reopened = launch()
        click(reopened, "ホーム")
        click(reopened, "園の案内")
        assertTrue(allViews(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView)
            .any { it is Button && it.text == "管理人の変装" })
        reopened.finish()
        val next = launchWithQuestion("econ4", xp = LevelSystem.cumulativeXp(31))
        click(next, Questions.byId("econ4")!!.answerText)
        click(next, "結果を見る")
        assertFalse(texts(next).contains("管理人の変装を指定する"))
        assertNotNull(findButton(next, "ホームへ戻る"))
    }

    @Test fun levelNinetyNineTellsWhatIsStillNeeded() {
        val a = launchWithQuestion("econ4", xp = LevelSystem.totalXpToMax(), startLevel = 99)
        val store = ProgressStore(a)
        learnMust(store, 70, except = "econ4")
        store.evolutionPath = OwlGrowth.PATH_CUTE
        click(a, Questions.byId("econ4")!!.answerText)
        click(a, "結果を見る")
        assertEquals(99, store.levelFloor)
        assertNoCollapse(a, "出口まで、覚える必修はあと10問")
        click(a, "ホームへ戻る")
        assertNoCollapse(a, "出口まで、覚える必修はあと10問")
        capture(a, "exit-waiting")
        click(a, "園の案内")
        assertTrue(allViews(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView)
            .filterIsInstance<TextView>().any { it.text.toString() == "覚えた必修　70 / 100問" })
    }

    @Test fun longAbsenceIsWelcomedWithoutBlame() {
        val a = launch()
        val store = ProgressStore(a)
        store.totalAnswered = 20
        store.sessionsDone = 4
        store.saveState("keigo1", ReviewLogic.State(1, ProgressStore.today() - 6, 1))
        store.lastDailyDay = ProgressStore.today() - 7
        click(a, "ホーム")
        assertNoCollapse(a, "おかえり！ レベルも記録も、そのままだよ")
        capture(a, "welcome-back")
    }

    @Test fun answerScreenShowsReasonAndUseWithoutAnotherTap() {
        val q = Questions.byId("keigo9")!!
        val a = launchWithQuestion("keigo9")
        click(a, q.choices.first { it != q.answerText })
        assertNoCollapse(a, q.explanation, q.everydayUse)
    }

    @Test fun wordSearchOpensAnAnswerWithinThreeTaps() {
        val a = launch()
        click(a, "カテゴリ")
        click(a, "一覧から選ぶ")
        pressInNotice("言葉で探す")
        settle(a)
        val board = ShadowAlertDialog.getLatestAlertDialog().window!!.decorView
        allViews(board).filterIsInstance<android.widget.EditText>().single().setText("香典")
        settle(a)
        capture(a, "word-search")
        val q = Questions.byId("manner2")!!
        allViews(board).filterIsInstance<Button>().single { it.text.toString() == q.prompt }.performClick()
        settle(a)
        val shown = allViews(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView)
            .filterIsInstance<TextView>().map { it.text.toString() }
        assertTrue(q.answerText in shown && shown.any { q.everydayUse in it })
        assertEquals(null, ProgressStore(a).stateFor(q.id))
    }

    @Test fun searchFieldTextIsReadableAndAnswerCarriesTheCaution() {
        val a = launch()
        click(a, "カテゴリ")
        click(a, "一覧から選ぶ")
        pressInNotice("言葉で探す")
        settle(a)
        val board = ShadowAlertDialog.getLatestAlertDialog().window!!.decorView
        val field = allViews(board).filterIsInstance<android.widget.EditText>().single()
        val box = Look.of(World.WHEEL, dark = false).option.first
        assertTrue(contrastBetween(field.currentTextColor, box) >= 4.5)
        assertTrue(contrastBetween(androidx.core.graphics.ColorUtils.compositeColors(field.currentHintTextColor, box), box) >= 4.5)
        val caution = "制度は変わることがあります。使う前に最新の資料も確かめてください。"
        fun open(q: Question): List<String> {
            field.setText(q.prompt)
            settle(a)
            allViews(board).filterIsInstance<Button>().first { it.text.toString() == q.prompt }.performClick()
            settle(a)
            return allViews(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView)
                .filterIsInstance<TextView>().map { it.text.toString() }
        }
        val refs = Questions.all.associateWith(QuestionSources::referenceFor)
        val unchecked = refs.entries.first { it.value.priorityReview && it.value.reviewedOn == null }.key
        assertTrue(caution in open(unchecked))
        capture(a, "search-caution")
        pressInNotice("閉じる")
        val checked = refs.entries.first { it.value.reviewedOn != null }.key
        assertTrue(open(checked).any { "に、答えを出典で確かめました。" in it })
        pressInNotice("閉じる")
        val manners = refs.entries.first { it.key.category == "マナー" && it.value.url == null }.key
        assertTrue(open(manners).any { it.startsWith("作法は相手や地域によって異なります。") })
    }

    @Test @Config(sdk = [36], qualifiers = "w411dp-h914dp-xxhdpi")
    fun finishedDayReadsAsFinishedAndExtraSetsAreNamedAsExtra() {
        val a = launchWithQuestion("keigo1")
        val store = ProgressStore(a)
        click(a, Questions.byId("keigo1")!!.answerText)
        click(a, "結果を見る")
        assertNoCollapse(a, "今日の日課　1問完了")
        click(a, "ホームへ戻る")
        assertNoCollapse(a, "今日はここまで。また明日。")
        val filled = Look.of(World.TONIC, dark = false).ctaText
        val extra = requireNotNull(findButton(a, "おかわり5問"))
        assertFalse(extra.currentTextColor == filled)
        capture(a, "day-finished")
        extra.performClick()
        settle(a)
        click(a, "ホーム")
        assertNoCollapse(a, "今日の日課は完了。", "おかわり　残り5問")
        assertFalse(texts(a).any { "日課　残り" in it || "今日の5問" in it })
        assertFalse(findButton(a, "おかわりのつづき（1/5・問題）")!!.currentTextColor == filled)
        capture(a, "extra-in-progress")
        click(a, "おかわりを新しくはじめる")
        pressInNotice("新しくおかわり5問を始める")
        settle(a)
        // 1問だけのおかわりを最後まで進め、作り直しても「おかわり」のまま。
        val q = Questions.byId("keigo2")!!
        store.saveSession(requireNotNull(store.loadSession()).copy(
            items = listOf(ProgressStore.SavedItem(q.id, q.choices.indices.toList())), results = "."))
        a.finish()
        val b = launch()
        click(b, q.answerText)
        click(b, "結果を見る")
        assertNoCollapse(b, "おかわり　1問完了")
        b.finish()
        assertNoCollapse(launch(), "おかわり　1問完了")
    }

    @Test fun nextDayDailyIsNotMistakenForAnExtraSet() {
        val a = launchWithQuestion("keigo1")
        ProgressStore(a).lastDailyDay = ProgressStore.today() - 1
        click(a, Questions.byId("keigo1")!!.answerText)
        click(a, "結果を見る")
        assertNoCollapse(a, "今日の日課　1問完了")
    }

    @Test fun answeringAfterAHintExplainsWhyItReturnsTomorrow() {
        val a = launch()
        val store = ProgressStore(a)
        val today = ProgressStore.today()
        store.totalAnswered = 1; store.sessionsDone = 1
        store.saveState("keigo1", ReviewLogic.State(1, today + 1, 1))
        click(a, "ホーム")
        click(a, "思い出す練習")
        fun shownTexts() = allViews(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView)
            .filterIsInstance<TextView>().filter { shown(it) }.map { it.text.toString() }
        fun press(text: String) {
            allViews(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView)
                .first { it is Button && it.text.toString() == text && shown(it) }.performClick()
            settle(a)
        }
        press("ヒント"); press("答え合わせ"); press("言えた")
        assertTrue("ヒントで言えた。明日は、ヒントなしでもう一度。" in shownTexts())
        assertEquals(today + 1, store.recallDay("keigo1"))
        press("まだだった")
        assertTrue("明日、ホームでもう一度" in shownTexts())
    }

    @Test fun doubleTapOnNextDoesNotSkipTheFollowingQuestion() {
        val first = launchWithQuestion("keigo1")
        val store = ProgressStore(first)
        store.sessionsDone = 1
        store.saveSession(requireNotNull(store.loadSession()).copy(
            items = listOf("keigo1", "keigo2", "keigo3").map { ProgressStore.SavedItem(it, Questions.byId(it)!!.choices.indices.toList()) },
            results = "..."))
        first.finish()
        val a = launch()
        click(a, Questions.byId("keigo1")!!.answerText)
        click(a, "次へ")
        click(a, "とばす")
        assertEquals(1, store.loadSession()!!.index)
        assertEquals("1..", store.loadSession()!!.results)
        shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(600))
        click(a, "とばす")
        assertEquals(2, store.loadSession()!!.index)
        assertEquals("1-.", store.loadSession()!!.results)
    }

    @Test fun brokenBackupFileKeepsTheRecordAndGoodOneReplacesIt() {
        val a = launch()
        val store = ProgressStore(a)
        store.xp = 500
        val good = Backup.write(a)
        store.xp = 900
        val file = java.io.File(a.cacheDir, "backup.json")
        val uri = android.net.Uri.fromFile(file)
        file.writeText(good.dropLast(9))
        a.offerRestore(uri)
        pressInNotice("閉じる")
        assertEquals(900, store.xp)
        file.writeText(good)
        a.offerRestore(uri)
        pressInNotice("やめる")
        assertEquals(900, store.xp)
        a.offerRestore(uri)
        pressInNotice("控えに置き換える")
        assertEquals(500, store.xp)
    }

    @Test fun reachingLevelHundredShowsHowManyMustKnowQuestionsWereLearned() {
        val a = launchWithQuestion("keigo2", xp = LevelSystem.totalXpToMax() - 1, startLevel = 99)
        val store = ProgressStore(a)
        learnMust(store, 85, except = "keigo2")
        store.saveState("manner8", ReviewLogic.State(3, ProgressStore.today() + 9, 3))
        click(a, Questions.byId("keigo2")!!.answerText)
        click(a, "結果を見る")
        assertNoCollapse(a, "必修100問中　85問を覚えた", "残りは、これからの日課で。")
        capture(a, "adult-learned")
        a.finish()
        val b = launchWithQuestion("econ4", xp = LevelSystem.totalXpToMax(), startLevel = 100)
        click(b, Questions.byId("econ4")!!.answerText)
        click(b, "結果を見る")
        assertNoCollapse(b, "次の目標　必修をあと15問覚える")
        capture(b, "adult-later-result")
    }

    private fun launch(): MainActivity {
        Settings.Global.putFloat(RuntimeEnvironment.getApplication().contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        settle(activity)
        return activity
    }

    /** Idle the main looper and force a full measure/layout pass at phone size. */
    private fun settle(activity: MainActivity) {
        shadowOf(Looper.getMainLooper()).idle()
        val decor = activity.window.decorView
        val density = activity.resources.displayMetrics.density
        val w = (activity.resources.configuration.screenWidthDp * density).toInt()
        val h = (activity.resources.configuration.screenHeightDp * density).toInt()
        decor.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY),
        )
        decor.layout(0, 0, w, h)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun pressInNotice(label: String) {
        val notice = ShadowAlertDialog.getLatestAlertDialog()
        allViews(notice.window!!.decorView).first { it is TextView && it.text.toString() == label }.performClick()
        assertFalse("the notice stays open after $label", notice.isShowing)
    }

    /** ダイアログは窓に付いていても isShown が親の状態に左右されるので、自分から上の表示だけを見る。 */
    private fun shown(v: View): Boolean =
        generateSequence(v) { it.parent as? View }.all { it.visibility == View.VISIBLE }

    private fun allViews(root: View): List<View> {
        val out = ArrayList<View>()
        fun walk(v: View) {
            out += v
            if (v is ViewGroup) for (i in 0 until v.childCount) walk(v.getChildAt(i))
        }
        walk(root)
        return out
    }

    private fun texts(activity: MainActivity): List<String> =
        allViews(activity.window.decorView).filterIsInstance<TextView>().map { it.text.toString() }

    private fun findButton(activity: MainActivity, text: String): Button? =
        allViews(activity.window.decorView).filterIsInstance<Button>()
            .firstOrNull { it.text.toString() == text && it.isShown }

    private fun click(activity: MainActivity, text: String) {
        val b = findButton(activity, text)
            ?: throw AssertionError("button not found or not shown: $text (texts=${texts(activity)})")
        b.performClick()
        settle(activity)
    }

    /** The Migakeru guard: key visible labels must have real height. */
    private fun assertNoCollapse(activity: MainActivity, vararg labels: String) {
        val views = allViews(activity.window.decorView)
        assertTrue("decorView has no height", activity.window.decorView.height > 0)
        for (label in labels) {
            val v = views.filterIsInstance<TextView>().firstOrNull { it.text.toString().contains(label) && it.isShown }
            assertTrue("label not visible: $label (texts=${texts(activity)})", v != null)
            assertTrue("label has zero height (layout collapse?): $label", v!!.height > 0)
        }
    }

    /** Roborazzi capture + a plain PNG dump that always lands on disk. */
    private fun capture(activity: MainActivity, name: String) {
        val decor = activity.window.decorView
        // The test JVM runs with the app module dir as cwd (see run_tests.sh).
        val roboDir = File("build/outputs/roborazzi").apply { mkdirs() }
        decor.captureRoboImage(File(roboDir, "$name.png"))
        val dir = File("build/outputs/ui-check").apply { mkdirs() }
        val bmp = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
        decor.draw(Canvas(bmp))
        FileOutputStream(File(dir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun launchWithQuestion(id: String, xp: Int = 0, floor: Int = 1, startLevel: Int? = null): MainActivity {
        val before = launch()
        val store = ProgressStore(before)
        val question = requireNotNull(Questions.byId(id))
        store.xp = xp
        store.levelFloor = floor
        store.saveSession(ProgressStore.SavedSession(
            listOf(ProgressStore.SavedItem(id, question.choices.indices.toList())),
            index = 0, correct = 0, xp = 0, streak = 0, startXp = xp, mode = 0,
            answered = false, chosen = -1, counted = false, startLevel = startLevel,
        ))
        before.finish()
        return launch()
    }

    @Test
    fun aiDiagnosticsScreenOpensFromHomeChip() {
        val first = launch()
        assertFalse("cheer-on first launch must not offer the AI screen (texts=${texts(first)})",
            texts(first).any { it.contains("端末AI") })
        click(first, "園の案内")
        assertFalse(allViews(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView)
            .any { it is TextView && it.text.toString() == "管理人の独り言" })
        pressInNotice("閉じる")
        ProgressStore(first).sessionsDone = 1
        first.finish()
        val activity = launch()
        click(activity, "園の案内")
        pressInNotice("管理人の独り言")
        settle(activity)
        // Robolectric には AICore が無い。落ちずに、平易な状態表示になること。
        // 例外のクラス名は画面に出さない。
        assertNoCollapse(activity, "管理人の独り言", "状態：")
        assertTrue("verify button missing (texts=${texts(activity)})",
            texts(activity).any { it == "試しに一言出してみる" })
        assertFalse(texts(activity).any { it.contains("Exception") || it.contains("MlKit") || it.contains("考え中") })
        if (texts(activity).contains("状態：確認できませんでした")) {
            click(activity, "状態を再確認する")
            assertNoCollapse(activity, "状態：")
        }
        capture(activity, "ai-diagnostics")
    }

    @Test
    @Config(qualifiers = "w411dp-h914dp-xxhdpi")
    fun tallScreenPinsStartAboveTabs() {
        val a = launch()
        val root = a.window.decorView
        val action = requireNotNull(findButton(a, "今日の5問をはじめる"))
        val bounds = Rect()
        assertTrue(action.getGlobalVisibleRect(bounds))
        assertTrue("start too high", bounds.centerY() > root.height * 0.75f)
        val startBottom = bounds.bottom
        click(a, "復習")
        assertTrue(texts(a).contains("なし"))
        assertFalse(texts(a).contains("0問"))
        assertButtonFullyVisible(a, "今日の5問をはじめる")
        assertTrue(requireNotNull(findButton(a, "今日の5問をはじめる")).getGlobalVisibleRect(bounds))
        assertEquals(startBottom, bounds.bottom)
        click(a, "今日の5問をはじめる")
        repeat(5) {
            click(a, "とばす\n間違えたことにはなりません")
            shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(600))
        }
        val gate = allViews(root).filterIsInstance<GateScene>().single()
        assertTrue(gate.height < root.height * 0.4f)
        val level = allViews(root).filterIsInstance<LevelMeter>().single { it.isShown }
        assertTrue("growth should be visible", level.getGlobalVisibleRect(bounds))
        assertEquals(level.height, bounds.height())
    }

    @Test
    @Config(qualifiers = "w411dp-h914dp-xxhdpi")
    fun shortQuestionKeepsAllChoicesInView() {
        val a = launchWithQuestion("keigo1")
        val q = requireNotNull(Questions.byId("keigo1"))
        val prompt = allViews(a.window.decorView).filterIsInstance<TextView>().first { it.text == q.prompt }
        val col = prompt.parent as ViewGroup
        val last = requireNotNull(findButton(a, q.choices.last()))
        assertEquals(col.paddingTop, prompt.top)
        assertTrue(last.bottom <= col.height)
        q.choices.forEach { assertButtonFullyVisible(a, it) }
    }

    @Test
    fun shortQuizAtStandardSizeNeedsNoScrollBeforeOrAfterAnswer() {
        val a = launchWithQuestion("keigo1")
        val q = requireNotNull(Questions.byId("keigo1"))
        val body = allViews(a.window.decorView).filterIsInstance<ScrollView>().single()
        assertFalse(body.canScrollVertically(1))
        q.choices.forEach { assertButtonFullyVisible(a, it) }
        click(a, q.choices[q.answerIndex])
        assertEquals(0, body.scrollY)
        assertFalse(body.canScrollVertically(1))
        assertButtonFullyVisible(a, "結果を見る")
        assertButtonFullyVisible(a, "詳しく見る")
    }

    @Test
    fun homeStartAndResumeFitWithoutScrollingDuringSeason() {
        SystemClock.setCurrentTimeMillis(
            java.time.Instant.parse("2026-11-29T08:00:00Z").toEpochMilli())
        val activity = launch()
        click(activity, "園の案内")
        assertTrue(allViews(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView)
            .any { it is TextView && it.text.startsWith("今日は何の日") })
        pressInNotice("閉じる")
        assertButtonFullyVisible(activity, "今日の5問をはじめる")
        click(activity, "今日の5問をはじめる")
        click(activity, "ホーム")
        assertButtonFullyVisible(activity, "今日の5問のつづき（1/5・問題）")
        assertFalse(texts(activity).any { it.contains("季節の1問 入り") })
        capture(activity, "home-resume")
    }

    @Test
    fun homeStartAndResumeStayVisibleAtMaximumFontScale() {
        val previous = RuntimeEnvironment.getFontScale()
        try {
            RuntimeEnvironment.setFontScale(2f)
            val activity = launch()
            assertEquals(2f, activity.resources.configuration.fontScale, 0.01f)
            assertButtonFullyVisible(activity, "今日の5問をはじめる")
            assertTabLabelsFit(activity)
            click(activity, "今日の5問をはじめる")
            click(activity, "ホーム")
            assertButtonFullyVisible(activity, "今日の5問のつづき")
            capture(activity, "home-font200")
        } finally {
            RuntimeEnvironment.setFontScale(previous)
        }
    }

    private fun assertButtonFullyVisible(activity: MainActivity, text: String) {
        val button = requireNotNull(findButton(activity, text))
        val bounds = Rect()
        assertTrue("$text is outside the viewport", button.getGlobalVisibleRect(bounds))
        assertEquals("$text is clipped", button.height, bounds.height())
    }

    /** Tab words stay one line and are not cut off ("カテゴリ" must not become "カテゴ"). */
    private fun assertTabLabelsFit(activity: MainActivity) {
        for (name in tabLabels) {
            val tab = requireNotNull(findButton(activity, name)) { "tab missing: $name" }
            assertEquals("$name wrapped", 1, tab.lineCount)
            assertEquals("$name ellipsized", 0, tab.layout.getEllipsisCount(0))
            assertEquals("$name truncated", name.length, tab.layout.getLineEnd(0))
        }
    }

    @Test
    fun anotherSessionRequiresConfirmationAndResumeKeepsAnsweredQuestion() {
        val activity = launchWithQuestion("keigo1")
        val store = ProgressStore(activity)
        val question = requireNotNull(Questions.byId("keigo1"))
        click(activity, question.choices[question.answerIndex])
        val daily = requireNotNull(store.loadSession())

        fun chooseCategory() {
            click(activity, "カテゴリ")
            allViews(activity.window.decorView).first {
                it.contentDescription?.startsWith("地理・旅。") == true
            }.performClick()
            click(activity, "地理・旅に挑戦")
        }

        chooseCategory()
        assertEquals(daily, store.loadSession())
        val dialog = ShadowAlertDialog.getLatestAlertDialog()
        val message = allViews(dialog.window!!.decorView).filterIsInstance<TextView>().joinToString { it.text }
        assertFalse(message.contains("XP"))
        assertTrue(message.contains("残ります"))
        pressInNotice("キャンセル")
        assertEquals(daily, store.loadSession())

        chooseCategory()
        pressInNotice("つづきから")
        settle(activity)
        assertEquals(daily, store.loadSession())
        assertNotNull(findButton(activity, "結果を見る"))

        chooseCategory()
        pressInNotice("新しく地理・旅を始める")
        settle(activity)
        assertEquals(3, store.loadSession()?.mode)
        assertEquals(daily.xp, store.xp)
        assertTrue(requireNotNull(store.loadSession()).items.all { Questions.byId(it.qid)?.category == "地理・旅" })
    }

    @Test
    fun reviewAndBackLeaveDailySessionSaved() {
        val activity = launchWithQuestion("keigo1")
        val store = ProgressStore(activity)
        val saved = store.loadSession()
        val today = ProgressStore.today()
        store.saveState("keigo2", ReviewLogic.State(1, today, 0))

        click(activity, "復習")
        click(activity, "1問を復習する")
        assertNotNull(ShadowAlertDialog.getLatestAlertDialog())
        assertEquals(saved, store.loadSession())
        pressInNotice("キャンセル")
        click(activity, "ホーム")
        click(activity, "今日の1問のつづき（1/1・問題）")
        pressBack(activity)
        assertNotNull(findButton(activity, "今日の1問のつづき（1/1・問題）"))
        pressBack(activity)
        assertEquals(saved, store.loadSession())
        val reopened = launch()
        assertTrue(texts(reopened).contains("1 / 1"))
    }

    private fun pressBack(activity: MainActivity) {
        activity.onBackPressedDispatcher.onBackPressed()
        settle(activity)
    }

    @Test
    fun levelUpUpdatesQuestionAndResultEvenAfterReopening() {
        val activity = launchWithQuestion("keigo1", xp = 15)
        val store = ProgressStore(activity)
        val question = requireNotNull(Questions.byId("keigo1"))
        click(activity, question.choices[question.answerIndex])
        assertEquals(30, store.xp)
        assertEquals(2, store.levelFloor)
        assertEquals(1, store.loadSession()?.startLevel)
        assertTrue(texts(activity).contains("Lv. 2"))
        assertTrue(texts(activity).contains("正解！ Lv. 2 にアップ！"))

        val reopened = launch()
        click(reopened, "結果を見る")
        assertTrue(texts(reopened).containsAll(listOf("レベルアップ！", "Lv. 2")))
        assertEquals(1, texts(reopened).count { it.contains("問中") && it.contains("正解") })
        capture(reopened, "level-up")
    }

    @Test
    fun retainedHighestLevelDoesNotShowFalseLevelUp() {
        val activity = launchWithQuestion("keigo1", xp = 15, floor = 10, startLevel = 10)
        val question = requireNotNull(Questions.byId("keigo1"))
        click(activity, question.choices[question.answerIndex])
        click(activity, "結果を見る")
        assertTrue(texts(activity).any { it.startsWith("Lv. 10") })
        assertFalse(texts(activity).any { it.startsWith("レベルアップ！") })
    }

    @Test
    fun allGraduatedAndNothingDueStillStartsFiveDistinctQuestions() {
        val activity = launch()
        val store = ProgressStore(activity)
        val today = ProgressStore.today()
        Questions.pool.forEach { store.saveState(it.id, ReviewLogic.State(3, today + 7, 3)) }
        click(activity, "今日の5問をはじめる")
        val session = requireNotNull(store.loadSession())
        assertEquals(5, session.items.map { it.qid }.distinct().size)
        assertTrue(session.items.any { Questions.byId(it.qid)?.type == QType.CARD })
    }

    @Test
    fun visualQuestionsExposeDescriptionsAndSkipDoesNotRecordAWrongAnswer() {
        val activity = launchWithQuestion("sign1")
        val store = ProgressStore(activity)
        val instance = allViews(activity.window.decorView).filterIsInstance<SignView>().single()
        assertTrue(instance.contentDescription.contains("白い矢印"))
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_YES, instance.importantForAccessibility)
        Questions.pool.filter { it.figure.isNotEmpty() }.forEach {
            assertFalse(SignView(activity, it.figure).contentDescription.isNullOrBlank())
        }
        val skip = requireNotNull(findButton(activity, "とばす\n間違えたことにはなりません"))
        assertTrue("skip still looks like a choice button", skip.background == null)
        skip.performClick()
        settle(activity)
        assertEquals(0, store.totalAnswered)
        assertEquals(0, store.xp)
        assertEquals(null, store.stateFor("sign1"))
        assertEquals("-", store.loadSession()?.results)
        assertTrue(texts(activity).contains("全問スキップ"))
        assertEquals(0, store.sessionsDone)
        assertFalse(texts(activity).any { it.contains("完了") || it.contains("完璧") })
        assertButtonFullyVisible(activity, "もう一度挑戦する")
        capture(activity, "result-skipped")
        assertTrue(texts(activity).any { it.contains("スキップ 1問") })
    }

    @Test
    fun categoryAndAnswerTextMeetContrastMinimumAndOpenTheSource() {
        val category = launchWithQuestion("health8")
        val tag = allViews(category.window.decorView).filterIsInstance<TextView>()
            .first { it.text == "健康・医療" }
        // The genre is written straight onto the mint poster and its lighter rays.
        listOf("#8DB9A0", "#A9CBAE").forEach {
            assertTrue(contrastBetween(tag.currentTextColor, Color.parseColor(it)) >= 4.5)
        }

        val speed = launchWithQuestion("sign55")
        click(speed, "30km/h")
        val correct = requireNotNull(findButton(speed, "○ 30km/h"))
        val correctColor = requireNotNull((correct.background as android.graphics.drawable.GradientDrawable).color)
        assertTrue(contrastBetween(correct.currentTextColor, correctColor.defaultColor) >= 4.5)
        click(speed, "詳しく見る")
        val source = allViews(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView).filterIsInstance<Button>().first {
            it.text.toString().startsWith("出典を開く")
        }
        source.performClick()
        assertEquals(QuestionSources.referenceFor(requireNotNull(Questions.byId("sign55"))).url,
            shadowOf(speed).nextStartedActivity.dataString)
    }

    @Test
    fun graduatedSpotCheckIsOfferedOncePerDay() {
        val activity = launch()
        val store = ProgressStore(activity)
        val today = ProgressStore.today()
        store.saveState("keigo1", ReviewLogic.State(3, today - 2, 3))
        store.saveState("keigo2", ReviewLogic.State(3, today - 1, 3))
        click(activity, "復習")
        assertTrue(texts(activity).any { it.contains("今日は1問だけ戻っています") })
        click(activity, "1問を復習する")
        click(activity, "言えた・4択で確かめる")
        assertEquals("keigo1", store.loadSession()?.items?.single()?.qid)
        val question = requireNotNull(Questions.byId("keigo1"))
        click(activity, question.choices[question.answerIndex])
        assertEquals(today, store.lastSpotCheckDay)
        assertEquals(ReviewLogic.State(4, today + 21, 4), store.stateFor("keigo1"))
        assertFalse(store.isConfirm("keigo1"))
        click(activity, "結果を見る")
        click(activity, "復習")
        assertFalse(texts(activity).any { it.contains("今日は1問だけ戻っています") })
        assertEquals(today - 1, store.stateFor("keigo2")?.dueDay)
    }

    @Test
    fun aSpotCheckPickedFromTheChoicesComesBackInThreeDays() {
        val first = launch()
        val store = ProgressStore(first)
        val today = ProgressStore.today()
        val state = ReviewLogic.State(3, today - 2, 3)
        val q = requireNotNull(Questions.byId("keigo1"))
        store.saveState(q.id, state)
        click(first, "復習")
        click(first, "1問を復習する")
        assertFalse(texts(first).any { "卒業試験" in it })
        capture(first, "spot-check-before-choices")
        click(first, "まだ迷う・4択を見る")
        click(first, q.answerText)
        assertNoCollapse(first, "3日後にまた思い出そう")
        capture(first, "spot-check-unproven")
        // 覚えた数は減らず、点も入る。確かめたことにはしない。
        assertEquals(state.copy(dueDay = today + 3), store.stateFor(q.id))
        assertTrue(store.isConfirm(q.id) && ReviewLogic.isGraduated(store.stateFor(q.id)!!))
        assertEquals(today, store.lastSpotCheckDay)
        assertTrue(store.xp > 0)
        click(first, "結果を見る")
        first.finish()

        // 「要確認」で戻った回も同じ。言えて正解したときに、はじめて片づく。
        fun confirm(button: String): ReviewLogic.State {
            store.clearSession()
            store.saveState(q.id, state.copy(dueDay = today))
            val a = launch()
            click(a, "復習")
            click(a, "1問を復習する")
            click(a, button)
            click(a, q.answerText)
            click(a, "結果を見る")
            a.finish()
            return store.stateFor(q.id)!!
        }
        assertEquals(today + 3, confirm("まだ迷う・4択を見る").dueDay)
        assertTrue(store.isConfirm(q.id))
        assertEquals(today + 21, confirm("言えた・4択で確かめる").dueDay)
        assertFalse(store.isConfirm(q.id))
    }

    private fun contrastBetween(a: Int, b: Int): Double {
        val luma = listOf(Color.luminance(a).toDouble(), Color.luminance(b).toDouble()).sorted()
        return (luma[1] + 0.05) / (luma[0] + 0.05)
    }

    @Test
    fun earlyWeekCheerDoesNotSayTheLevelDrops() {
        val first = launch()
        val store = ProgressStore(first)
        store.sessionsDone = 3
        store.lastDailyDay = ProgressStore.today()
        first.finish()
        val home = launch()
        assertFalse(texts(home).any { it.contains("段が") })
        assertTrue(texts(home).any {
            it.contains("よく来たね") || it.contains("はじめの1週間") || it.contains("レベルは下がりません")
        })
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h914dp-xxhdpi")
    fun shelfOpensTheCategoryPickerWithoutStartingASet() {
        val activity = launch()
        val shelf = allViews(activity.window.decorView).single {
            it.contentDescription?.toString() == "覚えた 0問　練習中 0問。カテゴリを開く"
        }
        assertTrue(shelf.isFocusable && shelf.performClick())
        settle(activity)
        assertButtonFullyVisible(activity, "一覧から選ぶ")
        assertEquals(null, ProgressStore(activity).loadSession())
    }

    @Test
    fun home_firstScreen_renders() {
        val a = launch()
        assertNoCollapse(a, "今日の5問", "今日の5問をはじめる")
        assertTrue(texts(a).contains(Warden.WELCOME))
        click(a, "園の案内")
        pressInNotice("夢の遊園地の掟")
        pressInNotice("閉じる")
        settle(a)
        capture(a, "home")
    }

    @Test
    fun session_tabsStayEnabled_andSessionSurvivesTabLeave() {
        val a = launch()
        click(a, "今日の5問をはじめる")
        // Question screen is up (progress label "n / 5") ...
        assertTrue("question screen not shown: ${texts(a)}", texts(a).any { it.contains("/ 5") })
        // ... and the v0.9.0 fix: every tab is enabled mid-session.
        for (label in tabLabels) {
            val tab = findButton(a, label)
            assertTrue("tab missing mid-session: $label", tab != null)
            assertTrue("tab disabled mid-session (v0.9.0 regression): $label", tab!!.isEnabled)
        }
        capture(a, "question")
        // Leaving via a tab must keep the session: Home offers resume.
        click(a, "カテゴリ")
        assertNoCollapse(a, "カテゴリ")
        capture(a, "categories")
        click(a, "ホーム")
        assertTrue("resume not offered after tab leave: ${texts(a)}", texts(a).any { it.contains("のつづき") })
        // And resuming lands back on the question screen.
        click(a, texts(a).first { it.contains("のつづき") })
        assertTrue("resume did not return to the question: ${texts(a)}", texts(a).any { it.contains("/ 5") })
    }

    @Test
    fun reviewScreen_renders() {
        val a = launch()
        click(a, "復習")
        assertNoCollapse(a, "復習", "今日の復習", "今日の5問をはじめる")
        capture(a, "review")
    }

    @Test
    fun emptyReviewOffersStartThenResume() {
        val a = launch()
        click(a, "復習")
        assertFalse(texts(a).any { it.contains("苦手 0問") })
        click(a, "今日の5問をはじめる")
        val saved = requireNotNull(ProgressStore(a).loadSession())
        click(a, "復習")
        click(a, "今日の5問のつづき（1/5・問題）")
        assertEquals(saved, ProgressStore(a).loadSession())
        assertNotNull(findButton(a, "とばす\n間違えたことにはなりません"))
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-xxhdpi")
    fun wheelAcceptsNearTapOutsideSmallGondola() {
        val a = launch()
        click(a, "カテゴリ")
        val wheel = allViews(a.window.decorView).filterIsInstance<WheelScene>().single()
        val target = allViews(wheel).single { it.contentDescription?.startsWith("マナー。") == true }
        val reach = 23 * a.resources.displayMetrics.density
        assertTrue(reach > target.height / 2f)
        val x = target.x + target.width / 2f
        val y = target.y + target.height / 2f + reach
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(0, 0, action, x, y, 0)
            try { wheel.dispatchTouchEvent(event) } finally { event.recycle() }
        }
        settle(a)
        assertButtonFullyVisible(a, "マナーに挑戦")
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-xxhdpi")
    fun longQuestionScrollsInsideFixedActions() {
        val a = launchWithQuestion("law9")
        val q = requireNotNull(Questions.byId("law9"))
        val scroll = allViews(a.window.decorView).filterIsInstance<ScrollView>().single()
        val skip = "とばす\n間違えたことにはなりません"
        val bounds = Rect()
        assertTrue(requireNotNull(findButton(a, skip)).getGlobalVisibleRect(bounds))
        val bottom = bounds.bottom
        assertTrue(scroll.canScrollVertically(1))
        scroll.scrollTo(0, scroll.getChildAt(0).height)
        settle(a)
        assertButtonFullyVisible(a, q.choices.last())
        assertTrue(requireNotNull(findButton(a, skip)).getGlobalVisibleRect(bounds))
        assertEquals(bottom, bounds.bottom)
        click(a, q.choices.last())
        assertButtonFullyVisible(a, "結果を見る")
        assertButtonFullyVisible(a, "詳しく見る")
        scroll.scrollTo(0, scroll.getChildAt(0).height)
        assertButtonFullyVisible(a, "詳しく見る")
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-xxhdpi")
    fun longAnswerStartsAtTheHeadlineAfterScrollingToTheLastChoice() {
        val previous = RuntimeEnvironment.getFontScale()
        try {
            RuntimeEnvironment.setFontScale(2f)
            val a = launchWithQuestion("law9")
            val scroll = allViews(a.window.decorView).filterIsInstance<ScrollView>().single()
            scroll.scrollTo(0, scroll.getChildAt(0).height)
            settle(a)
            click(a, requireNotNull(Questions.byId("law9")).choices.last())
            val headline = allViews(scroll).filterIsInstance<TextView>().single { it.text.startsWith("正解は") }
            val visible = Rect()
            assertTrue(headline.getLocalVisibleRect(visible))
            assertEquals(0, visible.top)
            assertButtonFullyVisible(a, "詳しく見る")
            assertButtonFullyVisible(a, "結果を見る")
        } finally {
            RuntimeEnvironment.setFontScale(previous)
        }
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-xxhdpi")
    fun narrowGenreListSelectsBeforeStarting() {
        val a = launch()
        click(a, "カテゴリ")
        capture(a, "narrow-wheel")
        assertButtonFullyVisible(a, "一覧から選ぶ")
        click(a, "一覧から選ぶ")
        val rows = allViews(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView)
            .filterIsInstance<Button>().filter { it.text.contains("練習中") && it.text.contains("覚えた") }
        assertEquals(Questions.categories.size, rows.size)
        assertTrue(rows.all { it.minHeight >= 48 * a.resources.displayMetrics.density })
        pressInNotice(rows.single { it.text.contains("地理・旅") }.text.toString())
        settle(a)
        assertEquals(null, ProgressStore(a).loadSession())
        click(a, "地理・旅に挑戦")
        assertTrue(requireNotNull(ProgressStore(a).loadSession()).items.all {
            Questions.byId(it.qid)?.category == "地理・旅"
        })
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-xxhdpi")
    fun narrowCardAtMaximumFontScale() {
        val previous = RuntimeEnvironment.getFontScale()
        try {
            RuntimeEnvironment.setFontScale(2f)
            val card = launchWithQuestion("keigo3")
            click(card, "カードをめくる")
            val first = requireNotNull(findButton(card, "まだだった"))
            val second = requireNotNull(findButton(card, "思い出せた"))
            assertTrue(second.top >= first.bottom)
            assertButtonFullyVisible(card, "思い出せた")
            assertTrue(texts(card).containsAll(listOf("こたえ", "思い出せましたか？")))
            assertTabLabelsFit(card)
            capture(card, "narrow-card200")
            click(card, "思い出せた")
            assertButtonFullyVisible(card, "結果を見る")
            capture(card, "narrow-feedback200")
            val headline = allViews(card.window.decorView).filterIsInstance<TextView>()
                .first { it.isShown && it.isAccessibilityHeading && it.text.endsWith("！") }
            val rect = Rect()
            assertTrue("feedback heading is off-screen", headline.getGlobalVisibleRect(rect))
            assertEquals("feedback clipped: ${headline.text}", headline.height, rect.height())
            click(card, "結果を見る")
            assertButtonFullyVisible(card, "ホームへ戻る")
            capture(card, "narrow-result200")
        } finally {
            RuntimeEnvironment.setFontScale(previous)
        }
    }

    @Test
    fun fullSession_reachesResult() {
        val a = launch()
        click(a, "今日の5問をはじめる")
        var guard = 0
        while (guard++ < 30) {
            if (texts(a).any { it.contains("問中") && it.contains("正解") }) break
            val views = allViews(a.window.decorView).filterIsInstance<Button>().filter { it.isShown && it.isEnabled }
            val next = views.firstOrNull { it.text.toString() == "次へ" || it.text.toString() == "結果を見る" }
            val flip = views.firstOrNull { it.text.toString() == "カードをめくる" }
            when {
                next != null -> { next.performClick(); settle(a) }
                flip != null -> {
                    flip.performClick(); settle(a)
                    click(a, "思い出せた")
                }
                else -> {
                    val choice = views.firstOrNull {
                        val t = it.text.toString()
                        t !in tabLabels && t !in setOf(
                            "次へ", "結果を見る", "カードをめくる", "思い出せた", "まだだった",
                            "とばす\n間違えたことにはなりません", "ホームへ戻る")
                    } ?: throw AssertionError("no clickable choice on question screen: ${texts(a)}")
                    choice.performClick(); settle(a)
                }
            }
        }
        assertTrue("result screen not reached: ${texts(a)}", texts(a).any { it.contains("問中") && it.contains("正解") })
        assertNoCollapse(a, "今日の日課")
        assertFalse("placeholder must not cover the celebration: ${texts(a)}",
            texts(a).any { it.contains("考え中") || it.contains("端末AI") })
        assertButtonFullyVisible(a, "ホームへ戻る")
        capture(a, "result")
    }

    /**
     * Beginner-review evidence (font scale 1.3, the size a non-technical
     * user actually picks). Records whether the first-run start button is
     * fully on screen, then captures the screens a first session walks.
     */
    @Test
    fun beginner_font13_firstRunWalk() {
        val previous = RuntimeEnvironment.getFontScale()
        try {
            RuntimeEnvironment.setFontScale(1.3f)
            val home = launch()
            assertEquals(1.3f, home.resources.configuration.fontScale, 0.01f)
            assertButtonFullyVisible(home, "今日の5問をはじめる")
            assertButtonFullyVisible(home, "かるく3問")
            assertTrue(texts(home).any { it.contains("レベルは下がりません") })
            assertFalse(texts(home).any { it.contains("段が1つ下がる") || it.contains("レベルアップ") })
            assertTabLabelsFit(home)
            capture(home, "beginner-home-font13")
            click(home, "復習")
            assertTrue(texts(home).any { it == "今日の5問をはじめる" })
            capture(home, "beginner-review-font13")
            checkGolden(home, "review-font13")
            click(home, "ホーム")
            click(home, "復習")
            assertTrue("help disappeared on the second visit", texts(home).any { it.contains("3回続けて正解すると卒業") })
            click(home, "カテゴリ")
            assertTrue(texts(home).any { it == "練習中 0問" })
            capture(home, "beginner-categories-font13")
            click(home, "ホーム")
            click(home, "今日の5問をはじめる")
            assertNotNull(findButton(home, "とばす\n間違えたことにはなりません"))
            assertTabLabelsFit(home)
            capture(home, "beginner-question-font13")
        } finally {
            RuntimeEnvironment.setFontScale(previous)
        }
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xxhdpi")
    fun enlargedAnswerActionsStayVisibleInStudyAndPractice() {
        val previous = RuntimeEnvironment.getFontScale()
        try {
            RuntimeEnvironment.setFontScale(1.3f)
            for ((id, mode) in listOf("sign6" to 0, "biz2" to 0, "oseibo1" to 1)) {
                val first = launchWithQuestion(id)
                val store = ProgressStore(first)
                store.saveSession(requireNotNull(store.loadSession()).copy(mode = mode))
                first.finish()
                val a = launch()
                val question = requireNotNull(Questions.byId(id))
                assertEquals(null, findButton(a, "詳しく見る"))
                click(a, question.choices[if (mode == 0) question.answerIndex else 3])
                assertButtonFullyVisible(a, "詳しく見る")
                assertButtonFullyVisible(a, "結果を見る")
                val details = requireNotNull(findButton(a, "詳しく見る"))
                val scroll = allViews(a.window.decorView).filterIsInstance<ScrollView>().single()
                assertFalse(allViews(scroll).contains(details))
                a.finish()
            }
        } finally {
            RuntimeEnvironment.setFontScale(previous)
        }
    }

    @Test
    fun keyboardStartsOnTheQuestionActionAfterEachTransition() {
        val before = launchWithQuestion("keigo1")
        val store = ProgressStore(before)
        val saved = requireNotNull(store.loadSession())
        store.saveSession(saved.copy(items = saved.items + ProgressStore.SavedItem("keigo3", emptyList())))
        before.finish()
        val a = launch()
        val q = requireNotNull(Questions.byId("keigo1"))
        click(a, "ホーム")
        val resume = allViews(a.window.decorView).filterIsInstance<Button>()
            .single { it.text.contains("のつづき") && it.isShown }
        assertTrue(resume.requestFocusFromTouch())
        click(a, resume.text.toString())
        assertTrue(requireNotNull(findButton(a, q.choices.first())).hasFocus())
        click(a, q.choices.first())
        assertTrue(requireNotNull(findButton(a, "詳しく見る")).hasFocus())
        click(a, "次へ")
        assertTrue(requireNotNull(findButton(a, "カードをめくる")).hasFocus())
        click(a, "カードをめくる")
        assertTrue(requireNotNull(findButton(a, "まだだった")).hasFocus())
    }

    @Test
    fun fixedQuestionAtFont13_skipIsNotAChoice() {
        val previous = RuntimeEnvironment.getFontScale()
        try {
            RuntimeEnvironment.setFontScale(1.3f)
            val activity = launchWithQuestion("keigo1")
            val skip = requireNotNull(findButton(activity, "とばす\n間違えたことにはなりません"))
            assertTrue(skip.background == null)
            assertTabLabelsFit(activity)
            capture(activity, "question-keigo1-font13")
            requireNotNull(Questions.byId("keigo1")).choices.forEach { assertButtonFullyVisible(activity, it) }
            checkGolden(activity, "question-keigo1-font13")
        } finally {
            RuntimeEnvironment.setFontScale(previous)
        }
    }

    /**
     * Compares a rendered screen to a committed PNG. Home is not included:
     * the seasonal card changes the layout by date. Set UPDATE_GOLDENS=1 to
     * rewrite the files under src/test/resources/goldens.
     */
    private fun checkGolden(activity: MainActivity, name: String) {
        val decor = activity.window.decorView
        val actual = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
        decor.draw(Canvas(actual))
        val file = File("src/test/resources/goldens/$name.png")
        if (System.getenv("UPDATE_GOLDENS") == "1") {
            file.parentFile?.mkdirs()
            FileOutputStream(file).use { actual.compress(Bitmap.CompressFormat.PNG, 100, it) }
            return
        }
        val expected = BitmapFactory.decodeStream(
            javaClass.classLoader!!.getResourceAsStream("goldens/$name.png"))
        assertNotNull("golden missing: $name", expected)
        assertEquals(expected.width, actual.width)
        assertEquals(expected.height, actual.height)
        var diff = 0
        var seen = 0
        val step = 3
        var y = 0
        while (y < actual.height) {
            var x = 0
            while (x < actual.width) {
                seen++
                if (actual.getPixel(x, y) != expected.getPixel(x, y)) diff++
                x += step
            }
            y += step
        }
        assertTrue("$name changed on $diff of $seen samples", diff * 100 < seen)
    }

    @Test
    @Config(qualifiers = "w360dp-h800dp-xxhdpi")
    fun reviewCompressesArtworkForLongQuestions() {
        val first = launchWithQuestion("law5")
        val store = ProgressStore(first)
        store.saveSession(requireNotNull(store.loadSession()).copy(mode = 1))
        first.finish()
        val review = launch()
        val q = requireNotNull(Questions.byId("law5"))
        q.choices.forEach { assertButtonFullyVisible(review, it) }
        capture(review, "long-review")
        click(review, q.choices.last())
        assertButtonFullyVisible(review, "詳しく見る")
        assertButtonFullyVisible(review, "結果を見る")
        capture(review, "long-review-answered")
    }

    @Test
    @Config(qualifiers = "w411dp-h891dp-xxhdpi")
    fun maximumFontReviewKeepsNextVisibleAndDetailsReachable() {
        val previous = RuntimeEnvironment.getFontScale()
        try {
            RuntimeEnvironment.setFontScale(2f)
            val first = launchWithQuestion("sign32")
            val store = ProgressStore(first)
            store.saveSession(requireNotNull(store.loadSession()).copy(mode = 2))
            first.finish()
            val review = launch()
            val q = requireNotNull(Questions.byId("sign32"))
            q.choices.forEach { assertButtonFullyVisible(review, it) }
            click(review, q.choices.first())
            assertNotNull(findButton(review, "詳しく見る"))
            assertButtonFullyVisible(review, "結果を見る")
            click(review, "ホーム")
            assertButtonFullyVisible(review, "復習のつづき")
            click(review, "復習のつづき")
            assertNotNull(findButton(review, "詳しく見る"))
        } finally {
            RuntimeEnvironment.setFontScale(previous)
        }
    }

    @Test
    fun revealedCardReturnsToSelfAssessmentWithoutScoringOrRepeatingTheAnswer() {
        val card = launchWithQuestion("keigo3")
        val store = ProgressStore(card)
        assertFalse(requireNotNull(store.loadSession()).cardRevealed)
        click(card, "カードをめくる")
        assertTrue(requireNotNull(store.loadSession()).cardRevealed)
        click(card, "ホーム")
        click(card, texts(card).single { it.contains("つづき") && it.contains("自己評価") })
        assertEquals(null, findButton(card, "カードをめくる"))
        assertButtonFullyVisible(card, "思い出せた")
        assertEquals(0, store.totalAnswered)
        val restored = launch()
        assertEquals(null, findButton(restored, "カードをめくる"))
        click(restored, "まだだった")
        val q = requireNotNull(Questions.byId("keigo3"))
        assertEquals(1, texts(restored).count { it == q.cardBack })
        assertFalse(texts(restored).any { it.startsWith("正解は「") })
        assertTrue(texts(restored).contains(q.explanation))
        assertFalse(requireNotNull(store.loadSession()).cardRevealed)
        assertEquals(1, store.totalAnswered)
        assertEquals(0, store.xp)
    }

    @Test
    fun earlyPracticeExplainsZeroPointsWithoutChangingReviewDate() {
        val a = launchWithQuestion("keigo1")
        val store = ProgressStore(a)
        val state = ReviewLogic.State(1, ProgressStore.today() + 1, 1)
        val q = requireNotNull(Questions.byId("keigo1"))
        store.saveState(q.id, state)
        click(a, q.choices[q.answerIndex])
        click(a, "結果を見る")
        assertEquals(0, store.xp)
        assertEquals(state, store.stateFor(q.id))
        assertTrue(texts(a).any { it.contains("加点なし") })
        assertFalse(texts(a).any { it.contains("+0 ポイント") })
    }

    @Test
    @Config(qualifiers = "w411dp-h1000dp-xxhdpi")
    fun answerKeepsPromptAndReplacesChoicesWithoutScrolling() {
        val a = launchWithQuestion("kanji52")
        val q = requireNotNull(Questions.byId("kanji52"))
        val choice = q.choices[q.answerIndex]
        val row = allViews(a.window.decorView).filterIsInstance<TextView>().single { it.text == q.prompt }
        val before = Rect()
        assertTrue(row.getGlobalVisibleRect(before))
        click(a, choice)
        val after = Rect()
        assertTrue(row.getGlobalVisibleRect(after))
        assertEquals(before.top, after.top)
        assertTrue(q.choices.none { findButton(a, it) != null })
        assertButtonFullyVisible(a, "○ $choice")
        assertButtonFullyVisible(a, "詳しく見る")
        assertEquals(0, allViews(a.window.decorView).filterIsInstance<ScrollView>().single().scrollY)
        assertButtonFullyVisible(a, "結果を見る")
    }

    @Test
    fun beginner_cardAndWrongAnswer() {
        val card = launchWithQuestion("keigo3")
        capture(card, "beginner-card")
        click(card, "カードをめくる")
        assertTrue(texts(card).contains("思い出せましたか？"))
        assertFalse(texts(card).any { it.contains("めくってください") })
        capture(card, "beginner-card-flipped")
        val quiz = launchWithQuestion("keigo1")
        val question = requireNotNull(Questions.byId("keigo1"))
        val wrong = question.choices.first { it != question.choices[question.answerIndex] }
        click(quiz, wrong)
        assertButtonFullyVisible(quiz, "× $wrong")
        val verdict = allViews(quiz.window.decorView).filterIsInstance<TextView>()
            .single { it.text.startsWith("正解は「") }
        val bounds = Rect()
        assertTrue(verdict.getGlobalVisibleRect(bounds))
        assertEquals(verdict.height, bounds.height())
        val reason = allViews(quiz.window.decorView).filterIsInstance<TextView>()
            .single { it.text == question.explanation }
        assertTrue(reason.getGlobalVisibleRect(bounds))
        assertTrue(bounds.height() >= reason.lineHeight)
        capture(quiz, "beginner-wrong")
        assertEquals(0, allViews(quiz.window.decorView).filterIsInstance<ScrollView>().single().scrollY)
        assertButtonFullyVisible(quiz, "詳しく見る")
        val saved = ProgressStore(quiz).loadSession()
        click(quiz, "詳しく見る")
        val details = allViews(ShadowAlertDialog.getLatestAlertDialog().window!!.decorView)
        assertFalse("the reason is already on the question", details.filterIsInstance<TextView>().any { it.text == question.explanation })
        details.filterIsInstance<Button>().single {
            it.text.startsWith("出典を開く") || it.text.startsWith("関連資料を開く")
        }.performClick()
        pressInNotice("閉じる")
        assertEquals(saved, ProgressStore(quiz).loadSession())
        assertEquals(QuestionSources.referenceFor(question).url, shadowOf(quiz).nextStartedActivity.dataString)
    }

    @Test
    @Config(sdk = [36], qualifiers = "w360dp-h640dp-night-xxhdpi")
    fun beginner_night_homeAndReview() {
        val home = launch()
        capture(home, "beginner-home-night")
        click(home, "今日の5問をはじめる")
        capture(home, "beginner-question-night")
        click(home, "ホーム")
        click(home, "復習")
        capture(home, "beginner-review-night")
    }

    @Test
    fun loadSessionKeepsPositionsWhenAnItemIsCorrupt() {
        val activity = launch()
        val store = ProgressStore(activity)
        store.saveSession(ProgressStore.SavedSession(
            listOf(ProgressStore.SavedItem("keigo1", listOf(0, 1)), ProgressStore.SavedItem("keigo2", listOf(0, 1))),
            index = 1, correct = 1, xp = 0, streak = 0, startXp = 0, mode = 0,
            answered = false, chosen = -1, counted = false, results = "1.",
        ))
        // 先頭の項目だけ壊す（コロン区切り崩れ）。位置が保たれ、results と対応が崩れないこと。
        val prefs = activity.getSharedPreferences("otona_progress", android.content.Context.MODE_PRIVATE)
        prefs.edit().putString("s_items", "garbage;keigo2:0,1").commit()
        val loaded = requireNotNull(store.loadSession())
        assertEquals(2, loaded.items.size)
        assertEquals("keigo2", loaded.items[1].qid)
        assertEquals(1, loaded.index)
    }
}
