package com.taigashinohara.otonalevel100

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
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
        for (t in listOf("スキップ").mapNotNull(::button)) assertEquals("$where: 1行に入らない", 1, t.lineCount)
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
        assertEquals("称賛を読む間は進まない", 1, pager().currentItem)
        assertTrue(worry.praise.any(::sees))
        page("01-choice-reacted", false)
        settle(1200)
        assertTrue(sees(worry.match)); assertTrue(sees(worry.reason))
        page("02-match"); press("次へ")
        assertTrue(sees("大人レベル100")); page("03-goal"); press("次へ")
        val values = listOf("使う場面ごと", "レベルは下がらない").let { if (worry == Worry.UNSURE) it.reversed() else it }
        for ((i, v) in values.withIndex()) { assertTrue(v, sees(v)); page("0${4 + i}-value"); press("次へ") }
        for ((i, s) in Step.entries.withIndex()) { assertTrue(sees(s.title)); page("0${6 + i}-step"); press("次へ") }
        assertTrue(button("あとで試す") != null)
        page("09-trial", false)
        val q = answerTrial(worry, right)
        page("09-trial-reacted", false)
        settle(1200)
        assertTrue(sees(q.explanation)); page("10-outcome")
        press("もどる")
        assertNull("答えは変えられない", shown().filterIsInstance<Button>().firstOrNull { it.tag in q.choices && it.isEnabled })
        press("答え合わせを見る"); press("次へ")
        assertTrue(sees("夢の遊園地の外へ")); page("11-dawn"); press("次へ")
        assertTrue(sees("残り4問")); page("12-start"); press("残り4問を解く")
        assertTrue(Onboarding.READY.any(::sees))
        settle(1200)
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
        capture("13-second-question")
    }

    @Test
    fun まだわからない人には価値の順を変え_誤答でも先へ進める() {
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
        settle(300)
        touch(x, y)
        assertEquals("触れたらすぐ進む", 2, pager().currentItem)
        settle(2000)
        assertEquals("時間切れでもう一度進まない", 2, pager().currentItem)
    }

    @Test
    fun あとで試すは記録を残さずホームへ渡す() {
        launch(); press("もう子供じゃない"); press(Worry.PAPERS.choice); settle(1200)
        repeat(Scene.TRIAL.ordinal - Scene.MATCH.ordinal) { press("次へ") }
        press("あとで試す")
        assertTrue(onHome())
        assertEquals(0, store.totalAnswered)
        assertNull(store.loadSession())
        launch()
        assertTrue("二度は出ない", onHome())
        press("今日の5問をはじめる")
        assertTrue(store.loadSession()!!.items.all { Questions.byId(it.qid)!!.category in Worry.PAPERS.genres })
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
        assertTrue(sees(Worry.UNSURE.match))
        press("もどる"); press("もどる")
        assertEquals(0, pager().currentItem)
        assertFalse("最初のページでは端末の動きに任せる", a.onBackPressedDispatcher.hasEnabledCallbacks())
    }

    @Test
    fun 答えたあとに閉じても続きから始まり_二重に採点しない() {
        launch(); press("もう子供じゃない"); press(Worry.MANNERS.choice); settle(1200)
        repeat(Scene.TRIAL.ordinal - Scene.MATCH.ordinal) { press("次へ") }
        answerTrial(Worry.MANNERS, right = true)
        val xp = store.xp
        launch()
        assertEquals(Scene.TRIAL.ordinal, pager().currentItem)
        assertNull("答えたあとの「あとで試す」はない", button("あとで試す"))
        capture("trial-restored")
        press("答え合わせを見る"); press("次へ"); press("次へ"); press("残り4問を解く"); settle(1200)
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
        assertTrue(sees(Worry.MANNERS.match))
        assertEquals("入場後は見出しが見えている", 1f, shown().first { it.text.toString() == Worry.MANNERS.match }.alpha)
        capture("motion-match")
    }

    @Test
    fun 窓ドットは5つまでで_端では止まる() {
        assertEquals(0f, WindowDots.start(0f, 13))
        assertEquals(0f, WindowDots.start(2f, 13))
        assertEquals(1f, WindowDots.start(3f, 13))
        assertEquals(4.5f, WindowDots.start(6.5f, 13))
        assertEquals(8f, WindowDots.start(12f, 13))
        assertEquals(0f, WindowDots.start(2f, 3))
    }

    @Test
    fun 文言は決まりを守る() {
        for (w in Worry.entries) {
            assertEquals(3, w.praise.toSet().size)
            assertTrue(Questions.byId(w.trialId)!!.difficulty == 1)
            assertTrue(w.reason, w.genres.all { it in Questions.categories })
        }
        assertEquals(3, Step.entries.size)
        assertEquals(3, Onboarding.RIGHT.size); assertEquals(3, Onboarding.MISSED.size); assertEquals(3, Onboarding.READY.size)
        assertEquals(Scene.entries.toSet(), Onboarding.leaves(Worry.UNSURE).toSet())
    }
}
