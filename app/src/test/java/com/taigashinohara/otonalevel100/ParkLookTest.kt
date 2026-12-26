package com.taigashinohara.otonalevel100

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import org.junit.Assert.assertEquals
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

/** The four worlds: readable in every state, and drawn out to PNGs for the eye. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
class ParkLookTest {
    @org.junit.Before
    fun onboardingAlreadySeen() = finishOnboarding()

    private fun contrast(a: Int, b: Int): Double {
        val l = listOf(Color.luminance(a).toDouble(), Color.luminance(b).toDouble()).sorted()
        return (l[1] + 0.05) / (l[0] + 0.05)
    }

    @Test fun everyTextColourIsReadableOnItsGround() {
        for (k in Look.all) {
            val pairs = mapOf(
                "text" to (k.text to k.bg), "sub" to (k.sub to k.bg), "accent" to (k.accent to k.bg),
                "option" to (k.option.second to k.option.first), "right" to (k.right.second to k.right.first),
                "miss" to (k.miss.second to k.miss.first), "dim" to (k.dim.second to k.dim.first),
                "cta" to (k.ctaText to k.cta))
            for ((name, p) in pairs) {
                val c = contrast(p.first, p.second)
                assertTrue("${k.world} $name is %.2f".format(c), c >= 4.5)
            }
        }
        assertTrue(contrast(Park.CREAM, Park.TEAL) >= 4.5)
        assertTrue(contrast(Park.TEAL, Park.MUSTARD) >= 4.5)
    }

    @Test fun everyGenreHasItsOwnGlyph() {
        assertEquals(Questions.categories.size, GENRE_GLYPHS.size)
        assertEquals(GENRE_GLYPHS.size, GENRE_GLYPHS.distinct().size)
    }

    private fun save(v: View, name: String) {
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(Canvas(bmp))
        val dir = File("build/outputs/ui-check").apply { mkdirs() }
        FileOutputStream(File(dir, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun smallParts() {
        val ctx = RuntimeEnvironment.getApplication()
        val type = Lettering(ctx)
        val row = LinearLayout(ctx).apply { setBackgroundColor(Color.parseColor("#FFF9E3")) }
        listOf("sign_stop", "sign_arrow", "sign_warning", "sign_noparking", "sign_speed", "sign_oneway")
            .forEach { row.addView(SignView(ctx, it), LinearLayout.LayoutParams(220, 220).apply { setMargins(10, 10, 10, 10) }) }
        row.addView(DayLeaf(ctx, 12, 28, type.words(World.TONIC), type.numbers(World.TONIC)), LinearLayout.LayoutParams(220, 248))
        for (i in 0..2) row.addView(android.widget.ImageView(ctx).apply {
            setImageDrawable(TabIconDrawable(i, Park.CREAM)); setBackgroundColor(Park.TEAL)
        }, LinearLayout.LayoutParams(220, 220))
        row.addView(android.widget.ImageView(ctx).apply {
            setImageResource(R.drawable.ic_owl_monochrome); setBackgroundColor(Park.TEAL)
        }, LinearLayout.LayoutParams(260, 260))
        row.measure(View.MeasureSpec.makeMeasureSpec(2700, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(260, View.MeasureSpec.EXACTLY))
        row.layout(0, 0, 2700, 260)
        save(row, "park-parts")
    }

    @Test fun owlForms() {
        val ctx = RuntimeEnvironment.getApplication()
        val type = Lettering(ctx)
        val forms = listOf(1 to 0, 8 to 0, 18 to 0, 32 to 0, 32 to 1, 32 to 2, 42 to 1, 55 to 2, 65 to 1, 100 to 2)
        val grid = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        forms.chunked(5).forEach { part ->
            val row = LinearLayout(ctx)
            part.forEach { (lv, path) ->
                row.addView(TonicScene(ctx, OwlForm(OwlGrowth.stageForLevel(lv), path, lv), 60,
                    type.numbers(World.TONIC), false), LinearLayout.LayoutParams(400, ViewGroup.LayoutParams.WRAP_CONTENT))
            }
            grid.addView(row)
            val seers = LinearLayout(ctx)
            part.forEach { (lv, path) ->
                seers.addView(FortuneScene(ctx, OwlForm(OwlGrowth.stageForLevel(lv), path, lv)),
                    LinearLayout.LayoutParams(400, ViewGroup.LayoutParams.WRAP_CONTENT))
            }
            grid.addView(seers)
        }
        grid.measure(View.MeasureSpec.makeMeasureSpec(2000, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
        grid.layout(0, 0, 2000, grid.measuredHeight)
        save(grid, "park-owls")
    }

    // ---- Screens at the size the boards were drawn at ----

    private fun screen(name: String, setUp: (ProgressStore) -> Unit, go: (MainActivity) -> Unit = {}) {
        val app = RuntimeEnvironment.getApplication()
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        setUp(ProgressStore(app))
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        settle(a); go(a); settle(a)
        save(a.window.decorView, name)
        ProgressStore(app).clearSession()
        a.finish()
    }

    private fun settle(a: MainActivity) {
        shadowOf(Looper.getMainLooper()).idle()
        val v = a.window.decorView
        v.measure(View.MeasureSpec.makeMeasureSpec(780, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(1688, View.MeasureSpec.EXACTLY))
        v.layout(0, 0, 780, 1688)
        shadowOf(Looper.getMainLooper()).idle()
    }

    private fun all(v: View): List<View> =
        listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { all(v.getChildAt(it)) } else emptyList()

    private fun tap(a: MainActivity, text: String) {
        all(a.window.decorView).first {
            (it is android.widget.TextView && it.isShown && it.text.toString() == text) ||
                it.contentDescription?.startsWith(text) == true
        }.performClick()
        settle(a)
    }

    private fun tapNotice(text: String) {
        val board = requireNotNull(org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog()).window!!.decorView
        all(board).first { it is android.widget.TextView && it.text.toString() == text }.performClick()
    }

    private fun progress(s: ProgressStore) {
        s.xp = 1000; s.levelFloor = 18; s.sessionsDone = 12; s.lastDailyDay = ProgressStore.today() - 1
        val today = ProgressStore.today()
        Questions.categories.forEachIndexed { g, cat ->
            if (g % 5 != 4) Questions.all.filter { it.category == cat }.forEachIndexed { i, q ->
                if (i < g * 2 + 3) s.saveState(q.id, ReviewLogic.State(3, today + 5, 3))
            }
        }
        listOf("proverb1", "proverb2", "keigo1", "keigo2").filter { Questions.byId(it) != null }
            .forEach { s.saveState(it, ReviewLogic.onAnswer(ReviewLogic.State(1, today, 0), false, today - 2)) }
    }

    private fun session(s: ProgressStore, mode: Int, results: String, ids: List<String>, index: Int = ids.size - 1) =
        s.saveSession(ProgressStore.SavedSession(
            ids.map { ProgressStore.SavedItem(it, requireNotNull(Questions.byId(it)).choices.indices.toList()) },
            index = index, correct = results.count { it == '1' }, xp = 45, streak = 2, startXp = s.xp - 45, mode = mode,
            answered = false, chosen = -1, counted = false, results = results, startLevel = s.levelFloor, lastAnswerDay = ProgressStore.today()))

    private fun quiz(n: Int) = Questions.all.filter { it.type != QType.CARD && it.figure.isEmpty() }.take(n).map { it.id }

    /** The notice over an unfinished set, in the colours of the place it was asked from. */
    private fun notice(name: String, tab: String, vararg taps: String) =
        screen(name, { progress(it); session(it, 0, "1.", quiz(2)) }) { a ->
            tap(a, tab); taps.forEach { tap(a, it) }
            val v = requireNotNull(org.robolectric.shadows.ShadowAlertDialog.getLatestAlertDialog()).window!!.decorView
            v.measure(View.MeasureSpec.makeMeasureSpec(700, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(1688, View.MeasureSpec.AT_MOST))
            v.layout(0, 0, 700, v.measuredHeight)
            save(v, "$name-board")
        }

    private fun walk(suffix: String) {
        notice("park-notice0$suffix", "ホーム", "今日の5問を新しくはじめる")
        notice("park-notice1$suffix", "復習", "4問を復習する")
        notice("park-notice2$suffix", "カテゴリ", "ことわざ。", "ことわざに挑戦")
        notice("park-genre-list$suffix", "カテゴリ", "一覧から選ぶ")
        screen("park-warden$suffix", ::progress) { tap(it, "園の案内"); tapNotice("管理人の独り言") }
        screen("park-home$suffix", ::progress)
        screen("park-review$suffix", ::progress) { tap(it, "復習") }
        screen("park-wheel$suffix", ::progress) { tap(it, "カテゴリ"); tap(it, "ことわざ。") }
        val card = Questions.all.first { it.type == QType.CARD }.id
        for (mode in listOf(0, 2, 3)) {
            screen("park-q$mode$suffix", { progress(it); session(it, mode, "1.", quiz(2)) })
            val q = requireNotNull(Questions.byId(quiz(2)[1]))
            screen("park-q$mode-right$suffix", { progress(it); session(it, mode, "1.", quiz(2)) }) { tap(it, q.choices[q.answerIndex]) }
            screen("park-q$mode-miss$suffix", { progress(it); session(it, mode, "1.", quiz(2)) }) {
                tap(it, q.choices.filterIndexed { i, _ -> i != q.answerIndex }.first())
            }
            screen("park-card$mode$suffix", { progress(it); session(it, mode, ".", listOf(card)) })
        }
        screen("park-result$suffix", { progress(it); session(it, 0, "1101-", quiz(5), index = 5) })
    }

    @Test fun screensByDay() = walk("")

    @Test @Config(sdk = [35], qualifiers = "w390dp-h844dp-night-xhdpi")
    fun screensByNight() = walk("-night")
}
