package com.taigashinohara.otonalevel100

import android.content.DialogInterface
import android.graphics.Color
import android.graphics.Rect
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.Button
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
 * review). This app has no onboarding yet (pre-store backlog), so the covered
 * set is: home (first screen), question, categories, review, result.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h640dp-xxhdpi")
class UiVerificationTest {

    // Note: captures use the file overload of captureRoboImage. The
    // RoborazziRule + LastImage combination requires a Compose capture root
    // and throws for plain View hierarchies like this app's.

    private val tabLabels = setOf("ホーム", "復習", "カテゴリ")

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
        val w = (360 * density).toInt()
        val h = (640 * density).toInt()
        decor.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY),
        )
        decor.layout(0, 0, w, h)
        shadowOf(Looper.getMainLooper()).idle()
    }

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
        val activity = launch()
        val chip = allViews(activity.window.decorView).filterIsInstance<TextView>()
            .firstOrNull { it.text.toString() == "端末AIの状態を確認" }
        assertTrue("AI chip not found on home (texts=${texts(activity)})", chip != null)
        chip!!.performClick()
        settle(activity)
        // 診断画面が開き、3点セットのボタンと状態表示があること。
        // Robolectric には AICore が無いので状態は「使えません／確認できません」
        // のどちらかになるが、画面が落ちずに表示されることが本質。
        assertNoCollapse(activity, "端末AI", "状態：")
        assertTrue("prepare button missing (texts=${texts(activity)})",
            texts(activity).any { it == "モデルを準備" })
        assertTrue("verify button missing (texts=${texts(activity)})",
            texts(activity).any { it == "生成を試す" })
        capture(activity, "ai-diagnostics")
    }

    @Test
    fun homeStartAndResumeFitWithoutScrollingDuringSeason() {
        SystemClock.setCurrentTimeMillis(
            java.time.Instant.parse("2026-11-29T08:00:00Z").toEpochMilli())
        val activity = launch()
        assertTrue(texts(activity).contains("今日は何の日"))
        assertButtonFullyVisible(activity, "今日の5問をはじめる")
        click(activity, "今日の5問をはじめる")
        click(activity, "ホーム")
        assertButtonFullyVisible(activity, "つづきから（1問目）")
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
            click(activity, "今日の5問をはじめる")
            click(activity, "ホーム")
            assertButtonFullyVisible(activity, "つづきから（1問目）")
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
                it.contentDescription?.startsWith("地理・旅 に挑戦") == true
            }.performClick()
        }

        chooseCategory()
        assertEquals(daily, store.loadSession())
        ShadowAlertDialog.getLatestAlertDialog().getButton(DialogInterface.BUTTON_NEGATIVE).performClick()
        assertEquals(daily, store.loadSession())

        chooseCategory()
        ShadowAlertDialog.getLatestAlertDialog().getButton(DialogInterface.BUTTON_POSITIVE).performClick()
        settle(activity)
        assertEquals(daily, store.loadSession())
        assertNotNull(findButton(activity, "結果を見る"))

        chooseCategory()
        ShadowAlertDialog.getLatestAlertDialog().getButton(DialogInterface.BUTTON_NEUTRAL).performClick()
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
        click(activity, "今日の復習をはじめる（1問）")
        assertNotNull(ShadowAlertDialog.getLatestAlertDialog())
        assertEquals(saved, store.loadSession())
        ShadowAlertDialog.getLatestAlertDialog().getButton(DialogInterface.BUTTON_NEGATIVE).performClick()
        click(activity, "ホーム")
        click(activity, "つづきから（1問目）")
        pressBack(activity)
        assertNotNull(findButton(activity, "つづきから（1問目）"))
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

        val reopened = launch()
        click(reopened, "結果を見る")
        assertTrue(texts(reopened).any { it.startsWith("レベルアップ！ Lv. 2") })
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
        click(activity, "この問題をスキップ")
        assertEquals(0, store.totalAnswered)
        assertEquals(0, store.xp)
        assertEquals(null, store.stateFor("sign1"))
        assertEquals("-", store.loadSession()?.results)
        assertTrue(texts(activity).any { it.contains("スキップ 1問") })
    }

    @Test
    fun categoryAndAnswerTextMeetContrastMinimumAndOpenTheSource() {
        val category = launchWithQuestion("health8")
        val tag = allViews(category.window.decorView).filterIsInstance<TextView>()
            .first { it.text == "健康・医療" }
        val categoryColors = requireNotNull((tag.background as android.graphics.drawable.GradientDrawable).colors)
        assertTrue(categoryColors.all { contrastBetween(tag.currentTextColor, it) >= 4.5 })

        val speed = launchWithQuestion("sign55")
        click(speed, "30km/h")
        val correct = requireNotNull(findButton(speed, "○ 30km/h"))
        val correctColor = requireNotNull((correct.background as android.graphics.drawable.GradientDrawable).color)
        assertTrue(contrastBetween(correct.currentTextColor, correctColor.defaultColor) >= 4.5)
        val source = allViews(speed.window.decorView).filterIsInstance<Button>().first {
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
        click(activity, "今日の復習をはじめる（1問）")
        assertEquals("keigo1", store.loadSession()?.items?.single()?.qid)
        val question = requireNotNull(Questions.byId("keigo1"))
        click(activity, question.choices[question.answerIndex])
        assertEquals(today, store.lastSpotCheckDay)
        click(activity, "結果を見る")
        click(activity, "復習")
        assertFalse(texts(activity).any { it.contains("抜き打ちが1問") })
        assertEquals(today - 1, store.stateFor("keigo2")?.dueDay)
    }

    private fun contrastBetween(a: Int, b: Int): Double {
        val luma = listOf(Color.luminance(a).toDouble(), Color.luminance(b).toDouble()).sorted()
        return (luma[1] + 0.05) / (luma[0] + 0.05)
    }

    @Test
    fun home_firstScreen_renders() {
        val a = launch()
        assertNoCollapse(a, "今日の5問", "今日の5問をはじめる")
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
        assertTrue("resume not offered after tab leave: ${texts(a)}", texts(a).any { it.contains("つづきから") })
        // And resuming lands back on the question screen.
        click(a, texts(a).first { it.contains("つづきから") })
        assertTrue("resume did not return to the question: ${texts(a)}", texts(a).any { it.contains("/ 5") })
    }

    @Test
    fun reviewScreen_renders() {
        val a = launch()
        click(a, "復習")
        assertNoCollapse(a, "復習", "今日の復習", "苦手")
        capture(a, "review")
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
                        t !in tabLabels && t !in setOf("次へ", "結果を見る", "カードをめくる", "思い出せた", "まだだった")
                    } ?: throw AssertionError("no clickable choice on question screen: ${texts(a)}")
                    choice.performClick(); settle(a)
                }
            }
        }
        assertTrue("result screen not reached: ${texts(a)}", texts(a).any { it.contains("問中") && it.contains("正解") })
        assertNoCollapse(a, "今日の分は完了")
        capture(a, "result")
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
