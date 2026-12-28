package com.taigashinohara.otonalevel100

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.media.AudioManager
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.viewpager.widget.ViewPager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.time.Duration

/** 案内を済ませた状態にする。ホームから始まるテストの前提。 */
internal fun finishOnboarding() = ProgressStore(RuntimeEnvironment.getApplication()).finishOnboarding()

/** 初回の案内（docs/ONBOARDING.md）。並び、反応、記録、本体への引き継ぎを確かめる。 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w360dp-h640dp-xxhdpi")
class OnboardingTest {
    private lateinit var a: MainActivity
    private val store get() = ProgressStore(a)

    private fun launch(motion: Boolean = false) {
        Settings.Global.putFloat(RuntimeEnvironment.getApplication().contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE, if (motion) 1f else 0f)
        a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        settle()
    }

    private fun settle(ms: Long = 0) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
        val d = a.resources.displayMetrics.density
        val c = a.resources.configuration
        val w = (c.screenWidthDp * d).toInt()
        val h = (c.screenHeightDp * d).toInt()
        a.window.decorView.apply {
            measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
            layout(0, 0, w, h)
        }
        shadowOf(Looper.getMainLooper()).idle()
    }

    /** 送りの動きは描画のたびに進むので、時間を刻みながら描く。 */
    private fun play(ms: Long) {
        val decor = a.window.decorView
        val canvas = Canvas(Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888))
        repeat((ms / 50).toInt()) { settle(50); decor.draw(canvas) }
    }

    private fun views(root: View = a.window.decorView): List<View> =
        listOf(root) + ((root as? ViewGroup)?.let { g -> (0 until g.childCount).flatMap { views(g.getChildAt(it)) } } ?: emptyList())

    /** 隣のページも木の中にいるので、画面に入っているものだけを見る。 */
    private fun shown() = views().filterIsInstance<TextView>().filter { it.isShown && it.getGlobalVisibleRect(Rect()) }
    private fun sees(text: String) = shown().any { text in it.text }
    private fun button(text: String) = shown().filterIsInstance<Button>().firstOrNull { it.text.toString() == text }
    private fun press(text: String) {
        val b = button(text) ?: scrollTo(text) ?: throw AssertionError("$text がない: ${shown().map { it.text }}")
        b.performClick()
        settle()
    }
    /** 小さい画面では、人と同じように下へ送ってから押す。 */
    private fun scrollTo(text: String): Button? {
        val width = a.window.decorView.width
        val at = IntArray(2)
        views().filterIsInstance<Button>().firstOrNull {
            it.getLocationInWindow(at)
            it.isShown && it.text.toString() == text && at[0] in 0 until width
        }?.run { requestRectangleOnScreen(Rect(0, 0, this.width, height), true) }
        settle()
        return button(text)
    }
    private fun pager() = views().filterIsInstance<ViewPager>().first()
    private fun onHome() = views().none { it is OnboardingScreen } && button("ホーム") != null

    private fun touch(x: Float, y: Float) {
        val now = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val e = MotionEvent.obtain(now, now, action, x, y, 0)
            a.window.decorView.dispatchTouchEvent(e)
            e.recycle()
        }
        settle()
    }

    private fun capture(name: String) {
        val decor = a.window.decorView
        val bmp = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
        decor.draw(Canvas(bmp))
        val dir = File("build/outputs/ui-check").apply { mkdirs() }
        FileOutputStream(File(dir, "onboarding-$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** そのページの操作が、画面の中に欠けずに入っている。 */
    private fun assertActionFits(where: String) {
        val b = shown().filterIsInstance<Button>().first { it.tag == OnboardingScreen.PRIMARY }
        val r = Rect()
        assertTrue(b.getGlobalVisibleRect(r))
        assertEquals("$where: 操作が欠けている", b.height, r.height())
        for (name in listOf("スキップ", "音 OFF")) {
            val t = requireNotNull(button(name))
            assertEquals("$where: 1行に入らない", 1, t.lineCount)
            assertTrue("$where: 欠けている", t.layout.getLineWidth(0) <= t.width - t.compoundPaddingLeft - t.compoundPaddingRight)
        }
    }

    private fun answerTrial(worry: Worry, right: Boolean): Question {
        val q = requireNotNull(Questions.byId(worry.trialId))
        press(q.choices[if (right) q.answerIndex else (q.answerIndex + 1) % q.choices.size])
        return q
    }

    /** 最初から最後まで通し、残り4問の1問目に着く。 */
    private fun walk(worry: Worry, right: Boolean, shot: String?) {
        fun page(n: String, primary: Boolean = true) {
            if (primary) assertActionFits(n)
            if (shot != null) capture("$shot-$n")
        }
        launch()
        assertTrue(sees("大人になれない子供たち"))
        assertNull("最初のページに「もどる」は出ない", button("もどる"))
        page("00-hook"); press("もう子供じゃない")
        page("01-choice", false)
        press(worry.choice)
        assertEquals(1, pager().currentItem)
        settle(400)
        assertEquals("挑発と場面選択の直後に本物の1問", 2, pager().currentItem)
        assertTrue(sees(requireNotNull(Questions.byId(worry.trialId)).prompt))
        assertTrue(button("あとで試す") != null)
        val choices = Questions.byId(worry.trialId)!!.choices
        assertTrue("最初の選択肢を見つけられる", choices.any { button(it) != null })
        page("02-trial", false)
        val q = answerTrial(worry, right)
        page("02-trial-reacted", false)
        settle(700)
        assertEquals(3, pager().currentItem)
        assertTrue(sees(q.explanation))
        assertTrue(views().filterIsInstance<TextView>().any { it.text.toString() == q.everydayUse })
        page("03-outcome")
        press("もどる")
        assertNull("答えは変えられない", shown().filterIsInstance<Button>().firstOrNull { it.tag in q.choices && it.isEnabled })
        press("答え合わせを見る")
        press("残り4問を解く")
    }

    @Test
    fun 選んだ悩みで進み_試した1問が今日の1問目になる() {
        walk(Worry.MANNERS, right = true, shot = "manners")
        assertFalse(store.needsOnboarding)
        assertEquals(1, store.totalAnswered)
        val saved = requireNotNull(store.loadSession())
        assertEquals(5, saved.items.size)
        assertEquals(1, saved.index)
        assertEquals(1, saved.correct)
        assertEquals(Worry.MANNERS.trialId, saved.items[0].qid)
        assertEquals("同じ問題は二度出ない", 5, saved.items.map { it.qid }.toSet().size)
        assertTrue(saved.items.all { Questions.byId(it.qid)!!.category in Worry.MANNERS.genres })
        assertTrue(sees(Questions.byId(saved.items[1].qid)!!.prompt))
        capture("04-second-question")
    }

    @Test
    @Config(sdk = [36], qualifiers = "w411dp-h914dp-xxhdpi")
    fun 入園から全問外しても初回にひまわりと見送りの言葉に会える() {
        walk(Worry.MANNERS, right = false, shot = null)
        val items = store.loadSession()!!.items
        var taunts = 0
        for (i in 1 until items.size) {
            val q = Questions.byId(items[i].qid)!!
            if (q.type == QType.CARD) {
                press("カードをめくる")
                press("まだだった")
            } else {
                press(q.choices[(q.answerIndex + 1) % 4])
            }
            if (sees(Warden.NURSERY.wrong)) taunts++
            press(if (i == items.lastIndex) "結果を見る" else "次へ")
        }
        assertEquals(1, taunts)
        assertTrue(sees("ひまわりの切符"))
        assertTrue(sees("明日の予告"))
        assertFalse(sees("おちびちゃん"))
        assertEquals(ProgressStore.today() + 1, store.recallDay("keigo2"))
        assertTrue(sees("お疲れ様でした"))
        assertFalse(store.notebookFound)
        assertEquals("00000", store.loadSession()!!.results)
        assertEquals(0, store.xp)
        assertEquals(1, store.sessionsDone)
        capture("first-five-misses")
    }

    @Test
    fun まだわからないを選んで間違えても先へ進める() {
        walk(Worry.UNSURE, right = false, shot = "unsure")
        val saved = requireNotNull(store.loadSession())
        assertEquals(0, saved.correct)
        assertEquals(1, saved.index)
        assertTrue("レベルは下がらない", store.levelFloor >= 1)
    }

    @Test
    @Config(qualifiers = "w320dp-h568dp-night-xhdpi", fontScale = 2f)
    fun 小さい画面で文字200パーセントの夜でも操作が欠けない() = walk(Worry.PAPERS, right = false, shot = "small200")

    @Test
    @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    fun タブレットでも通せる() = walk(Worry.PAPERS, right = true, shot = "tablet")

    @Test
    fun 選ぶ前と答える前は_スワイプでも先へ進めない() {
        launch()
        assertEquals(Scene.CHOICE.ordinal + 1, pager().adapter!!.count)
        press("もう子供じゃない"); press(Worry.MANNERS.choice); settle(1200)
        assertEquals(Scene.TRIAL.ordinal + 1, pager().adapter!!.count)
        assertTrue(Onboarding.reachable(chosen = true, tried = true) == Scene.entries.size)
    }

    @Test
    fun 余韻は画面に触れると終わり_二度押しでは飛ばず_選択は1回だけ() {
        launch(); press("もう子供じゃない")
        press(Worry.MANNERS.choice)
        button(Worry.PAPERS.choice)?.performClick()
        assertEquals("二度目の選択は無視", Worry.MANNERS, store.worry)
        val x = pager().width / 2f
        val y = a.window.decorView.height / 2f
        touch(x, y)
        assertEquals("直後の二度押しでは進まない", 1, pager().currentItem)
        settle(260)
        touch(x, y)
        assertEquals("触れたらすぐ進む", 2, pager().currentItem)
        settle(2000)
        assertEquals("時間切れでもう一度進まない", 2, pager().currentItem)
    }

    @Test
    fun あとで試すは記録を残さずホームへ渡す() {
        launch(); press("もう子供じゃない"); press(Worry.PAPERS.choice); settle(1200)
        press("あとで試す")
        assertTrue(onHome())
        assertEquals(0, store.totalAnswered)
        assertNull(store.loadSession())
        launch()
        assertTrue("二度は出ない", onHome())
        press("今日の5問をはじめる")
        val items = requireNotNull(store.loadSession()).items
        assertEquals(Worry.PAPERS.trialId, items.first().qid)
        assertEquals(5, items.map { it.qid }.distinct().size)
        assertTrue(items.all { Questions.byId(it.qid)!!.category in Worry.PAPERS.genres })
    }

    @Test
    fun あとで試すから3問でも保留した問いが最初に戻る() {
        launch(); press("もう子供じゃない"); press(Worry.UNSURE.choice); settle(400)
        press("あとで試す")
        press("かるく3問")
        val items = requireNotNull(store.loadSession()).items
        assertEquals(Worry.UNSURE.trialId, items.first().qid)
        assertEquals(3, items.map { it.qid }.distinct().size)
    }

    @Test
    fun 音は初回オフで_案内とホームが同じ選択を共有する() {
        RuntimeEnvironment.getApplication().getSystemService(AudioManager::class.java).ringerMode =
            AudioManager.RINGER_MODE_SILENT
        launch()
        val toggle = requireNotNull(button("音 OFF"))
        assertTrue(toggle.createAccessibilityNodeInfo().isCheckable)
        assertFalse(toggle.createAccessibilityNodeInfo().isChecked)
        press("音 OFF")
        assertTrue(toggle.createAccessibilityNodeInfo().isChecked)
        assertTrue(SoundPolicy.isEnabled(a))
        assertFalse("手動でオンでも端末のサイレントを優先", SoundPolicy.allowsSound(a))
        press("スキップ")
        assertTrue(onHome())
        press("音 ON")
        assertFalse(SoundPolicy.isEnabled(a))
    }

    @Test
    fun スキップは完了として扱い_称賛しない() {
        launch(); press("スキップ")
        assertTrue(onHome())
        assertFalse(store.needsOnboarding)
        capture("home-after-skip")
    }

    @Test
    fun 端末の戻るは前のページへ戻り_選び直せる() {
        launch(); press("もう子供じゃない"); press(Worry.MANNERS.choice); settle(1200)
        a.onBackPressedDispatcher.onBackPressed(); settle()
        assertEquals(1, pager().currentItem)
        assertTrue(button("✓ ${Worry.MANNERS.choice}") != null)
        press(Worry.UNSURE.choice); settle(1200)
        assertTrue(sees(requireNotNull(Questions.byId(Worry.UNSURE.trialId)).prompt))
        press("もどる"); press("もどる")
        assertEquals(0, pager().currentItem)
        assertFalse("最初のページでは端末の動きに任せる", a.onBackPressedDispatcher.hasEnabledCallbacks())
    }

    @Test
    fun 答えたあとに閉じても続きから始まり_二重に採点しない() {
        launch(); press("もう子供じゃない"); press(Worry.MANNERS.choice); settle(1200)
        answerTrial(Worry.MANNERS, right = true)
        val xp = store.xp
        launch()
        assertEquals(Scene.OUTCOME.ordinal, pager().currentItem)
        assertTrue(sees(requireNotNull(Questions.byId(Worry.MANNERS.trialId)).explanation))
        capture("outcome-restored")
        press("もどる")
        assertNull("答えたあとの「あとで試す」はない", button("あとで試す"))
        press("もどる")
        assertFalse(requireNotNull(button(Worry.PAPERS.choice)).isEnabled)
        assertEquals(Worry.MANNERS, store.worry)
        press("1問目を見る"); press("答え合わせを見る"); press("残り4問を解く")
        assertEquals(xp, store.xp)
        assertEquals(1, store.totalAnswered)
        assertEquals(1, store.loadSession()!!.index)
    }

    @Test
    fun 使っていた人には更新後も出さない() {
        ProgressStore(RuntimeEnvironment.getApplication()).totalAnswered = 12
        launch()
        assertTrue(onHome())
    }

    @Test
    fun 動きがあるときも_反応のあとに次のページが入場する() {
        launch(motion = true)
        play(800); press("もう子供じゃない"); play(800)
        press(Worry.MANNERS.choice); play(3000)
        assertTrue(sees(requireNotNull(Questions.byId(Worry.MANNERS.trialId)).prompt))
        capture("motion-trial")
        answerTrial(Worry.MANNERS, true)
        play(1800)
        assertTrue(sees("最初の1問、正解！"))
        press("もどる"); play(800)
        assertTrue(button("答え合わせを見る") != null)
    }

    @Test
    fun 旧13面でどのページまで進めても保存した回答があれば解説へ() {
        assertEquals(1, Onboarding.VERSION)
        assertEquals(Scene.HOOK, Onboarding.resume(0, false, false))
        for (page in 1..12) {
            assertEquals(Scene.OUTCOME, Onboarding.resume(page, true, true))
            assertEquals(Scene.CHOICE, Onboarding.resume(page, false, false))
            assertEquals(if (page == 1) Scene.CHOICE else Scene.TRIAL, Onboarding.resume(page, true, false))
        }
        val old = ProgressStore(RuntimeEnvironment.getApplication())
        old.worry = Worry.PAPERS
        old.onboardingPage = 8
        launch()
        assertTrue(sees(requireNotNull(Questions.byId("society8")).prompt))
        assertEquals(0, store.totalAnswered)
    }

    @Test
    fun 旧版で別の問題に答えていたら差し替えずその解説に戻る() {
        val old = ProgressStore(RuntimeEnvironment.getApplication())
        old.worry = Worry.PAPERS
        old.onboardingPage = 12
        val questions = listOf("society30", "society8", "society12", "society9", "society6")
            .map { requireNotNull(Questions.byId(it)) }
        val q = questions.first()
        old.saveSession(ProgressStore.SavedSession(
            questions.map { ProgressStore.SavedItem(it.id, it.choices.indices.toList()) },
            index = 0, correct = 1, xp = 15, streak = 1, startXp = 0, mode = 0,
            answered = true, chosen = q.answerIndex, counted = false, results = "1....", startLevel = 1))
        old.totalAnswered = 1
        old.xp = 15
        launch()
        assertTrue(sees("更新前の採点記録です。現在の解説はこちらです。\n${q.explanation}"))
        press("残り4問を解く")
        assertEquals(15, store.xp)
        assertEquals(1, store.totalAnswered)
        assertEquals(q.id, store.loadSession()!!.items.first().qid)
        assertEquals(1, store.loadSession()!!.index)
    }

    @Test
    fun 選んだ場面から4択の1問を出す() {
        assertEquals(listOf("keigo2", "society8", "society12"), Worry.entries.map { it.trialId })
        for (w in Worry.entries) {
            val q = requireNotNull(Questions.byId(w.trialId))
            assertEquals(QType.QUIZ, q.type)
            assertEquals(4, q.choices.size)
            assertEquals(1, q.difficulty)
            assertTrue(w.genres.isEmpty() || q.category in w.genres)
            assertTrue(w.genres.all { it in Questions.categories })
        }
        assertEquals(4, Scene.entries.size)
    }
}
