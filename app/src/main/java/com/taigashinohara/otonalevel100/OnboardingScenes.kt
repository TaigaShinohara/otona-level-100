package com.taigashinohara.otonalevel100

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Path
import android.graphics.Typeface
import android.view.View
import android.view.animation.DecelerateInterpolator
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * オンボーディングの絵（docs/ONBOARDING.md）。動きは主張を伝えるための1回だけで、
 * くり返さない。[t] は 0 が動く前、1 が動き終わり。どちらで止めても主張が読める。
 */
internal abstract class OnceScene(
    context: Context, designH: Float = 330f, private val ms: Long = 700L,
) : ArtStage(context, designH) {
    protected var t = if (context.motionOff()) 1f else 0f
        private set
    private var motion: ValueAnimator? = null

    fun play() {
        if (t > 0f) return
        motion = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = ms
            interpolator = DecelerateInterpolator()
            addUpdateListener { t = it.animatedValue as Float; invalidate() }
            start()
        }
    }

    /** もう見たページは、動き終わった姿で見せる。 */
    fun settle() { motion?.cancel(); t = 1f; invalidate() }

    override fun onDetachedFromWindow() {
        if (motion != null) settle()
        super.onDetachedFromWindow()
    }
}

private val LINE = hex("#143F45")
private val TOMATO = hex("#C23B22")
private val MUSTARD = hex("#DDA02F")
private val PAPER = hex("#FFF9E3")
private val CREAM = hex("#EBDDB3")

private fun Pen.poster(x: Float, y: Float, w: Float, bottom: Float, dark: Boolean, floor: Float = 318f) {
    rect(x, y, w, bottom - y, if (dark) hex("#1D5156") else hex("#8DB9A0"))
    rays(195f, 190f, 480f + w, 16, if (dark) hex("#28646A") else hex("#A9CBAE"))
    halftone(195f, 330f, 190f, LINE, 0.22f)
    rect(x, floor, w, bottom - floor, if (dark) hex("#08191C") else LINE)
}

/** 選んだ悩みの半券と、大人レベル100の半券が合わさって1枚になる。 */
internal class MatchScene(
    context: Context, private val glyphs: List<String>,
    private val words: Typeface, private val numbers: Typeface, private val dark: Boolean,
) : OnceScene(context) {
    private fun half(left: Boolean): Path = Path().apply {
        val outer = if (left) 55f else 335f
        moveTo(outer, 92f); lineTo(195f, 92f)
        for (i in 1..10) lineTo(if (i % 2 == 1) 207f else 195f, 92f + i * 14f)
        lineTo(outer, 232f); lineTo(outer, 178f)
        // 切符の端の半円の切り欠き。
        quadTo(if (left) outer + 22f else outer - 22f, 162f, outer, 146f)
        close()
    }

    override fun Pen.paint(x: Float, y: Float, w: Float, bottom: Float) {
        poster(x, y, w, bottom, dark)
        val gap = 46f * (1f - t)
        at(-gap, 0f, rotate = -3f * (1f - t)) {
            path(half(true), PAPER, LINE, 5f)
            glyphs.forEachIndexed { i, g ->
                val cx = 130f + (i - (glyphs.size - 1) / 2f) * 58f
                text(g, cx, 182f, if (glyphs.size == 1) 78f else 54f, words, LINE)
            }
        }
        at(gap, 0f, rotate = 3f * (1f - t)) {
            path(half(false), TOMATO, LINE, 5f)
            text("Lv.", 270f, 138f, 26f, numbers, CREAM)
            text("100", 268f, 196f, 56f, numbers, PAPER)
        }
        if (t >= 1f) path("M195 74v-26M160 76l-12-20M230 76l12-20", null, if (dark) CREAM else LINE, 6f)
    }
}

/** 瓶が Lv.1 から Lv.100 まで満ちる。ホームの瓶と同じ瓶。 */
internal class GoalScene(
    context: Context, private val form: OwlForm, private val numbers: Typeface, private val dark: Boolean,
) : OnceScene(context, ms = 900L) {
    override fun Pen.paint(x: Float, y: Float, w: Float, bottom: Float) {
        poster(x, y, w, bottom, dark)
        at(22f, 178f, 0.72f) { owlHead(form, Costume.SALESMAN) }
        at(180f, 34f, 1.1f) {
            bottle(0.04f + 0.96f * t, TOMATO, LINE, 5f) {
                rect(8f, 142f, 84f, 46f, CREAM, stroke = LINE, sw = 4f)
                val label = "Lv.${1 + (99 * t).roundToInt()}"
                text(label, 50f, 174f, min(27f, 27f * 74f / textWidth(label, 27f, numbers)), numbers, TOMATO)
            }
            val ink = if (dark) CREAM else LINE
            for ((level, f) in listOf(1 to 0.04f, 50 to 0.5f, 100 to 1f)) {
                val ty = 254f - 194f * f
                path("M100 ${ty}h14", null, ink, 5f)
                text("$level", 120f, ty + 8f, 24f, numbers, ink, android.graphics.Paint.Align.LEFT)
            }
        }
    }
}

/** 言葉に詰まっていた吹き出しに、使う言葉が入る。 */
internal class PhraseScene(
    context: Context, private val phrase: String, private val words: Typeface, private val dark: Boolean,
) : OnceScene(context) {
    private fun Pen.person(cx: Float, coat: Int) {
        path("M${cx - 62} 318q-2-84 62-84t62 84z", coat, LINE, 5f)
        circle(cx, 196f, 36f, CREAM, LINE, 5f)
        path("M${cx - 14} 236l14 26 14-26z", PAPER, LINE, 4f)
    }

    override fun Pen.paint(x: Float, y: Float, w: Float, bottom: Float) {
        poster(x, y, w, bottom, dark)
        person(100f, TOMATO)
        person(300f, hex("#2F7F78"))
        for (ex in floatArrayOf(110f, 124f, 276f, 290f)) circle(ex, 194f, 4f, LINE)
        path("M50 40h270q18 0 18 18v58q0 18-18 18H150l-26 24-2-24H50q-18 0-18-18V58q0-18 18-18z", PAPER, LINE, 5f)
        if (t < 0.5f) {
            for (i in 0..2) circle(157f + i * 28f, 88f, 7f, LINE)
        } else {
            text(phrase, 185f, 102f, min(38f, 38f * 270f / textWidth(phrase, 38f, words)), words, LINE)
        }
    }
}

/** ×の札が落ちてきても、瓶の中身は減らない。 */
internal class SteadyScene(
    context: Context, private val form: OwlForm, private val dark: Boolean,
) : OnceScene(context, ms = 620L) {
    override fun Pen.paint(x: Float, y: Float, w: Float, bottom: Float) {
        poster(x, y, w, bottom, dark)
        at(18f, 178f, 0.72f) { owlHead(form, Costume.SALESMAN) }
        at(150f, 34f, 1.1f) { bottle(0.6f, TOMATO, LINE, 5f) }
        val level = 34f + 1.1f * (254f - 194f * 0.6f)
        path("M272 ${level}h44M272 ${level}l12-9M272 ${level}l12 9", null, if (dark) CREAM else LINE, 6f)
        at(322f, -50f + 320f * t, rotate = -40f + 52f * t) {
            rect(-32f, -40f, 64f, 80f, PAPER, 8f, LINE, 5f)
            path("M-15-15L15 15M15-15L-15 15", null, TOMATO, 9f)
        }
    }
}

/** 使い方の3枚。同じ札の上で、変わる部分だけが動く。 */
internal class StepScene(
    context: Context, private val step: Int, private val words: Typeface,
    private val numbers: Typeface, private val dark: Boolean,
) : OnceScene(context) {
    private fun Pen.row(y: Float, picked: Boolean) {
        rect(132f, y, 196f, 40f, if (picked) MUSTARD else PAPER, 9f, LINE, 4f)
        rect(150f, y + 16f, if (picked) 118f else 92f, 8f, LINE, 4f, alpha = if (picked) 1f else 0.5f)
    }

    override fun Pen.paint(x: Float, y: Float, w: Float, bottom: Float) {
        poster(x, y, w, bottom, dark)
        rect(112f, 22f, 236f, 272f, CREAM, 14f, LINE, 5f)
        when (step) {
            1 -> {
                rect(132f, 46f, 160f, 10f, LINE, 5f)
                for (i in 0..3) row(74f + i * 52f, i == 1 && t > 0.8f)
                at(262f, 148f + 110f * (1f - t)) {
                    path("M-9 2q9-10 18 0v40h26q18 2 18 22v24q0 22-22 22H6q-16-2-22-18l-16-30q4-14 18-6l5 7z", PAPER, LINE, 5f)
                    path("M22 44v16M37 45v15", null, LINE, 4f)
                }
            }
            2 -> {
                row(46f, true)
                circle(304f, 66f, 10f, null, TOMATO, 5f)
                rect(132f, 104f, 196f, 170f, PAPER, 9f, LINE, 4f)
                for (i in 0..4) {
                    val shown = (t * 5f - i).coerceIn(0f, 1f)
                    val full = if (i == 4) 92f else 160f
                    if (shown > 0f) rect(150f, 126f + i * 28f, full * shown, 9f, LINE, 4f)
                }
            }
            else -> {
                at(132f, 44f, 0.9f) { bottle(0.4f + 0.6f * t, TOMATO, LINE, 5f) }
                text("Lv.", 286f, 132f, 30f, numbers, LINE)
                text(if (t >= 1f) "2" else "1", 284f, 212f, 84f, numbers, TOMATO)
            }
        }
        circle(66f, 74f, 44f, TOMATO, LINE, 5f)
        text("$step", 64f, 95f, 58f, numbers, PAPER)
    }
}

/** 夜の書き割りが裂けて、朝の光が入る。Lv.81からの空と同じ裂け目。 */
internal class DawnScene(context: Context, private val form: OwlForm) : OnceScene(context, 360f, 800L) {
    override fun Pen.paint(x: Float, y: Float, w: Float, bottom: Float) {
        rect(x, y, w, bottom - y, hex("#143438"))
        val beam = hex("#2B5F63")
        circle(110f, 190f, 118f, null, beam, 6f)
        for (i in 0 until 12) at(110f, 190f, rotate = i * 30f) {
            path("M0 0V-118", null, beam, 2.5f)
            rect(-9f, -128f, 18f, 18f, beam, 4f)
        }
        glow(300f, 40f, 60f + 200f * t, hex("#FFF1A8"), 0.25f + 0.5f * t)
        // 裂け目は、上の縁から下へ伸びる。
        at(306f * (1f - 1.5f) , 0f, 1.5f) {
            c.save(); c.scale(1f, 0.25f + 0.75f * t); tornSky(LevelSystem.MAX_LEVEL); c.restore()
        }
        path("M-400 318H0q90-30 200-6t190-10h400v120H-400z", hex("#0C2326"))
        at(48f, 176f, 0.88f) { owlHead(form, Costume.SALESMAN, look = -8f, grin = 0f) }
        // 出口へ歩く客。
        at(300f, 250f) {
            path("M-17 62q-3-46 17-46t17 46z", TOMATO, hex("#081819"), 4f)
            circle(0f, 4f, 13f, CREAM, hex("#081819"), 4f)
        }
    }
}

/** 今日の5問の切符。1問目にはもう判が押してある。 */
internal class PunchCardScene(
    context: Context, private val words: Typeface, private val numbers: Typeface, private val dark: Boolean,
) : OnceScene(context, 300f, 320L) {
    override fun Pen.paint(x: Float, y: Float, w: Float, bottom: Float) {
        poster(x, y, w, bottom, dark, floor = 288f)
        at(195f, 150f, rotate = -4f) {
            path("M-165-92h330v66q-20 26 0 52v66h-330v-66q20-26 0-52z", PAPER, LINE, 6f)
            text("今日の5問", 0f, -36f, 40f, words, LINE)
            for (i in 0..4) {
                val cx = (i - 2) * 58f
                circle(cx, 32f, 23f, CREAM, LINE, 4f)
                if (i > 0) text("${i + 1}", cx, 42f, 28f, numbers, LINE)
            }
            val stamp = 1.7f - 0.7f * t
            at(-116f, 32f, stamp, rotate = -10f) {
                circle(0f, 0f, 23f, MUSTARD, LINE, 4f)
                path("M-10 1l7 8L11-8", null, TOMATO, 6f)
            }
        }
    }
}

/**
 * 進み具合の窓ドット。見えるのは最大5つで、総ページ数は出さない。
 * [position] はページャーのスクロール位置で、指に合わせて窓が流れる。
 */
internal class WindowDots(context: Context, private val pages: Int, private val look: Look) : View(context) {
    var position = 0f
        set(v) { field = v; invalidate() }

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    override fun onDraw(canvas: android.graphics.Canvas) {
        val d = resources.displayMetrics.density
        canvas.scale(d, d)
        val pen = Pen(canvas)
        val shown = min(WINDOW, pages)
        val start = start(position, pages)
        val step = 15f
        val x0 = width / d / 2f - (shown - 1) * step / 2f
        val cy = height / d / 2f
        for (i in 0 until pages) {
            val slot = i - start
            // 窓の外へ出るドットは、縮みながら消える。
            val inside = (1f - maxOf(-slot, slot - (shown - 1), 0f)).coerceIn(0f, 1f)
            if (inside == 0f) continue
            val lit = (1f - abs(i - position)).coerceIn(0f, 1f)
            val near = (1f - abs(i - position) / 3f).coerceIn(0f, 1f)
            val r = (2.4f + 2f * near) * inside
            val half = r + 5f * lit
            val cx = x0 + slot * step
            pen.rect(cx - half, cy - r, half * 2, r * 2, look.sub, r, alpha = 0.55f * (1f - lit))
            pen.rect(cx - half, cy - r, half * 2, r * 2, look.cta, r, alpha = lit)
        }
    }

    companion object {
        const val WINDOW = 5
        fun start(position: Float, pages: Int): Float =
            (position - WINDOW / 2).coerceIn(0f, (pages - WINDOW).coerceAtLeast(0).toFloat())
    }
}
