package com.taigashinohara.otonalevel100

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.animation.StateListAnimator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Paint
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/** One character per genre, shared by the bottles and the gondolas (Questions.categories order). */
internal val GENRE_GLYPHS = listOf("敬", "礼", "漢", "標", "社", "電", "防", "食", "諺", "健", "地", "家", "法", "天", "仕", "数", "経", "カ")
private val LIQUIDS = listOf("#C23B22", "#DDA02F", "#2F7F78", "#7A4B8C", "#D9772B", "#5C8A3A").map(::hex)

internal fun Context.motionOff(): Boolean =
    Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

/** Press depth is independent of the scale used by an answer or selected gondola. */
internal fun View.parkPress() {
    isSoundEffectsEnabled = false // SoundPool owns the timing, including silence on misses.
    stateListAnimator = if (context.motionOff()) null else StateListAnimator().apply {
        addState(intArrayOf(android.R.attr.state_enabled, android.R.attr.state_pressed),
            ObjectAnimator.ofFloat(null, View.TRANSLATION_Y, 2f * resources.displayMetrics.density).setDuration(55))
        addState(intArrayOf(), ObjectAnimator.ofFloat(null, View.TRANSLATION_Y, 0f).setDuration(90))
    }
}

/** A small, single arrival. No invisible controls or input lock during transitions. */
internal fun View.arrive(distanceDp: Float = 8f) {
    if (context.motionOff()) return
    animate().cancel()
    translationY = distanceDp * resources.displayMetrics.density
    alpha = 0.78f
    animate().translationY(0f).alpha(1f).setDuration(155).setInterpolator(DecelerateInterpolator()).start()
}

internal fun Pen.tornSky(level: Int) {
    if (level < Warden.FRACTURE.from) return
    val light = if (level == LevelSystem.MAX_LEVEL) hex("#FFF1A8") else hex("#A4E5ED")
    val tear = "M290 -5L324 36 299 49 365 105 321 46 346 37 321 -5Z"
    path(tear, light, hex("#241C35"), 3f)
    if (level >= Warden.DESPERATE.from)
        path("M323 36L259 62 272 77 229 95 281 80 271 64Z", light, hex("#241C35"), 2f)
    if (level == LevelSystem.MAX_LEVEL) glow(306f, 12f, 118f, light, 0.75f)
}

/** G — the tonic poster. The bottle fills up towards the next level. */
internal class TonicScene(
    context: Context, private val form: OwlForm, private val progress: Int,
    private val numbers: android.graphics.Typeface, private val dark: Boolean,
) : ArtStage(context, 414f) {
    private var nod = 0f

    fun greet() = accent { nod = it }

    override fun Pen.paint(x: Float, y: Float, w: Float, bottom: Float) {
        val line = hex("#143F45"); val tomato = hex("#C23B22")
        rect(x, y, w, bottom - y, if (dark) hex("#1D5156") else hex("#8DB9A0"))
        rays(150f, 290f, 480f + w, 16, if (dark) hex("#28646A") else hex("#A9CBAE"))
        halftone(150f, 420f, 210f, line, 0.28f)
        tornSky(form.level)
        owlJacket(form)
        // Pushed low enough that hat and crown stay clear of the level number.
        at(42f, 162f + 7f * nod, 1.1f) { owlHead(form, Costume.SALESMAN, look = 5f * nod) }
        owlTie(form)
        path("M232 430q6-50 40-66", null, tomato, 34f)
        at(268f, 122f, 1.12f) {
            bottle(if (form.level >= LevelSystem.MAX_LEVEL) 1f else 0.08f + progress / 100f * 0.88f, tomato, line, 5f) {
                rect(10f, 142f, 80f, 46f, hex("#EBDDB3"), stroke = line, sw = 4f)
                val next = "Lv.${min(form.level + 1, LevelSystem.MAX_LEVEL)}"
                val size = min(25f, 25f * 70f / textWidth(next, 25f, numbers))
                text(next, 50f, 174f, size, numbers, tomato)
            }
        }
        at(2f, 20f) {
            path("M262 334q20-12 36 2 14 2 10 14 8 8-2 16 2 12-12 12-26 6-38-10-10-20 6-34z", hex("#FFF9E3"), line, 5f)
            path("M284 350h22M284 366h20", null, line, 4f)
        }
        val n = "${form.level}"
        val size = if (n.length >= 3) 84f else 108f
        at(20f, 112f, rotate = -5f) {
            text("Lv.", 0f, 0f, 34f, numbers, if (dark) hex("#EBDDB3") else line, Paint.Align.LEFT)
            val nx = textWidth("Lv.", 34f, numbers) + 6f
            text(n, nx + 6f, 6f, size, numbers, line, Paint.Align.LEFT)
            text(n, nx + 3f, 3f, size, numbers, hex("#FFF9E3"), Paint.Align.LEFT)
            text(n, nx, 0f, size, numbers, tomato, Paint.Align.LEFT)
        }
        rect(x, 407f, w, bottom - 407f, if (dark) hex("#08191C") else line)
    }
}

/** The genres as a shelf of bottles: each fills with the share of graduated questions. */
internal class BottleShelf(
    context: Context, private val rates: List<Float>, private val words: android.graphics.Typeface, private val dark: Boolean,
) : ArtStage(context, 212f, grain = 0f) {
    var onGenre: (Int) -> Unit = {}
    private var selection: Int? = null

    init {
        isClickable = true
        // The parent opens the accessible full-name list via the category screen.
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    internal fun genreAt(px: Float, py: Float): Int? {
        if (unit <= 0f) return null
        val x = (px - (width - 390f * unit) / 2f) / unit
        val y = (py - topInset) / unit
        if (x < 0 || x >= 390 || y < 0 || y >= 212) return null
        val columns = (rates.size + 1) / 2
        return ((y / 106).toInt() * columns + (x * columns / 390).toInt()).takeIf { it in rates.indices }
    }

    override fun onTouchEvent(event: android.view.MotionEvent): Boolean {
        when (event.actionMasked) {
            android.view.MotionEvent.ACTION_DOWN -> selection = genreAt(event.x, event.y)
            android.view.MotionEvent.ACTION_CANCEL -> selection = null
            android.view.MotionEvent.ACTION_UP -> if (selection != genreAt(event.x, event.y)) selection = null
        }
        return super.onTouchEvent(event)
    }

    override fun performClick(): Boolean {
        val index = selection ?: return super.performClick()
        selection = null
        super.performClick()
        onGenre(index)
        return true
    }

    override fun Pen.paint(x: Float, y: Float, w: Float, bottom: Float) {
        val line = hex("#143F45"); val board = if (dark) hex("#2B5F63") else line
        val perRow = (rates.size + 1) / 2
        val step = 390f / perRow
        rates.forEachIndexed { i, rate ->
            val row = i / perRow; val cx = (i % perRow + 0.5f) * step
            at(cx - 17f, 4f + row * 106f, 0.345f) {
                bottle(rate, LIQUIDS[i % LIQUIDS.size], line, 8f) {
                    rect(14f, 128f, 72f, 68f, hex("#FFF9E3"), stroke = line, sw = 5f)
                    text(GENRE_GLYPHS[i], 50f, 183f, 54f, words, line)
                }
            }
        }
        for (row in 0..1) rect(0f, 92f + row * 106f, 390f, 7f, board, r = 2f)
    }
}

/** F — the fortune teller's booth; the crystal ball holds today's review count. */
internal class FortuneScene(context: Context, private val form: OwlForm) : ArtStage(context, 400f, grain = 0.4f) {
    private val plum = hex("#1E0C18"); private val wine = hex("#8E1F2C"); private val wineDark = hex("#5A1220")
    private val brass = hex("#D3A24A"); private val green = hex("#8FE39A")

    private var gleam = 0f

    fun lightBall() = accent { gleam = it }

    private fun Pen.curtain(leftSide: Boolean) {
        val w = 84f; val h = 392f
        for (i in 0 until 5) {
            val x = if (leftSide) 20 + i * w / 5 else 370 - (i + 1) * w / 5
            val s = if (leftSide) 1 else -1
            val fold = android.graphics.Path()
            fold.moveTo(x, 24f); fold.rLineTo(w / 5 + 1, 0f)
            fold.quadTo(x + (if (leftSide) w / 5 else 0f) - s * i * 9, h * 0.6f, x + w / 10 - s * i * 8, h)
            fold.rLineTo(-w / 7, 0f)
            fold.quadTo(x, h * 0.5f, x, 24f); fold.close()
            path(fold, if (i % 2 == 0) wine else wineDark)
        }
    }

    override fun Pen.paint(x: Float, y: Float, w: Float, bottom: Float) {
        rect(x, y, w, bottom - y, plum)
        c.save(); c.clipRect(15f, 15f, 375f, 397f)
        rect(20f, 20f, 350f, 372f, hex("#0E1715"))
        glow(195f, 290f, 190f, green, 0.75f)
        path("M96 392q4-120 99-124t99 124z", hex("#3B2A52"))
        at(100f, 96f, 0.95f) { owlHead(form, Costume.SEER) }
        circle(195f, 334f, 62f, hex("#17332C"))
        glow(195f, 334f, 62f + 16f * gleam, green, 0.6f + 0.3f * gleam)
        circle(195f, 334f, 62f, null, hex("#B7F2B4"), 3f)
        for (s in floatArrayOf(1f, -1f)) {
            c.save(); c.translate(195f, 0f); c.scale(s, 1f); c.translate(-195f, 0f)
            path("M86 392q-8-38 10-52 10-8 22 4 14-6 18 8 12-2 12 12-4 24-22 28z", hex("#F3E9CF"), plum, 4f)
            path("M112 350l10 22M130 358l4 14", null, plum, 3f)
            c.restore()
        }
        tornSky(form.level)
        curtain(true); curtain(false)
        for (i in 0 until 7) path("M${20 + i * 50} 20h50v26q-25 30-50 0z", if (i % 2 == 0) wine else wineDark, brass, 3f)
        c.restore()
        rect(15f, 15f, 360f, 382f, null, 10f, brass, 10f)
        rect(15f, 15f, 360f, 382f, null, 10f, hex("#8A6022"), 2f)
        for (px in floatArrayOf(15f, 375f)) for (py in floatArrayOf(15f, 206f, 397f)) circle(px, py, 4f, hex("#6E4A16"))
    }
}

/** A tarot eye, for weak questions and for the front of memory cards. */
internal class EyeMark(context: Context, private val look: Look) : ArtStage(context, 230f, grain = 0f) {
    override fun Pen.paint(x: Float, y: Float, w: Float, bottom: Float) {
        oval(195f, 115f, 183f, 104f, look.cta)
        circle(195f, 115f, 69f, look.option.first)
        circle(195f, 115f, 34f, look.option.second)
    }
}

/**
 * H — the midnight wheel. Every genre is a gondola; picking one turns the
 * wheel until it hangs at the bottom. Lit gondolas are genres already tried.
 */
internal class WheelScene(
    context: Context, private val names: List<String>, private val level: Int, private val solved: List<Int>, private val totals: List<Int>,
    lit: List<Boolean>, selected: Int, words: android.graphics.Typeface, numbers: android.graphics.Typeface,
    private val onPick: (Int) -> Unit,
) : ArtStage(context, 480f, grain = 0.4f) {
    var selected = selected; private set
    private var turn = selected.toFloat()
    private var spin: ValueAnimator? = null
    private val cx = 195f; private val cy = 244f; private val r = 158f
    private val lamp = hex("#FFE9A0"); private val night = hex("#0C2326")
    private val nameText = lettering("", 127f, 184f, 136f, 56f, 21f, words, lamp).apply { maxLines = 2 }
    private val unitText = lettering("覚えた", 130f, 240f, 130f, 18f, 14f, words, lamp)
    private val countText = lettering("", 130f, 258f, 130f, 36f, 28f, numbers, lamp)
    private val gondolas = names.mapIndexed { i, name ->
        Gondola(context, GENRE_GLYPHS[i], i, lit[i], words).apply {
            isSoundEffectsEnabled = false
            setOnClickListener { pick(i) }
            contentDescription = "$name。覚えた問題 ${this@WheelScene.solved[i]}問 / 全${totals[i]}問"
        }.also { place(it, 171f, 222f, 48f, 48f) }
    }

    init { refresh() }

    private fun refresh() {
        val name = names[selected]
        nameText.text = if (name.length <= 6) name else {
            val split = name.indices.filter { name[it] == '・' }.minByOrNull { kotlin.math.abs(it * 2 - name.length) }
            if (split == null) name else name.replaceRange(split, split + 1, "\n")
        }
        nameText.contentDescription = name
        countText.text = "${solved[selected]}/${totals[selected]}"
        unitText.importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        gondolas.forEachIndexed { i, g -> g.isSelected = i == selected; g.invalidate() }
        arrange()
        invalidate()
    }

    private fun arrange() {
        gondolas.forEachIndexed { i, g ->
            val a = (90.0 + (i - turn) * 360.0 / names.size) * PI / 180
            g.translationX = (r * cos(a)).toFloat() * unit
            g.translationY = (r * sin(a)).toFloat() * unit
            val s = if (i == selected) 1.28f else 1f
            g.scaleX = s; g.scaleY = s
            g.translationZ = if (i == selected) 1f else 0f
        }
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        super.onLayout(changed, l, t, r, b)
        arrange()
    }

    // A direct hit belongs to the child. In the gaps, give the nearest gondola
    // up to 24dp on either side, even when the artwork has scaled down.
    private var nearTap: View? = null

    override fun performClick(): Boolean = nearTap?.performClick() ?: super.performClick()

    override fun onTouchEvent(event: MotionEvent): Boolean {
        fun nearest(): View? {
            val reach = 24f * resources.displayMetrics.density
            fun distance(v: View) = kotlin.math.hypot(
                event.x - v.x - v.width / 2f, event.y - v.y - v.height / 2f)
            return gondolas.minByOrNull(::distance)?.takeIf { distance(it) <= reach }
        }
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> nearTap = nearest()
            MotionEvent.ACTION_UP -> {
                val target = nearTap ?: return false
                if (target === nearest()) performClick()
                nearTap = null
                return true
            }
            MotionEvent.ACTION_CANCEL -> nearTap = null
        }
        return nearTap != null
    }

    fun pick(i: Int) {
        if (i == selected) return
        // A second tap can land halfway through the first spin. Start at the drawn angle.
        val n = names.size
        val from = turn
        val to = i + n * Math.round((from - i) / n).toFloat()
        selected = i
        spin?.cancel()
        if (context.motionOff()) { turn = to } else {
            spin = ValueAnimator.ofFloat(from, to).apply {
                duration = 180L + (abs(to - from) * 22).toLong()
                interpolator = DecelerateInterpolator(1.6f)
                addUpdateListener { turn = it.animatedValue as Float; arrange(); invalidate() }
                start()
            }
        }
        refresh()
        onPick(i)
    }

    override fun onDetachedFromWindow() {
        spin?.cancel()
        super.onDetachedFromWindow()
    }

    override fun Pen.paint(x: Float, y: Float, w: Float, bottom: Float) {
        val beam = hex("#4E7F78"); val ink = hex("#081819")
        rect(x, y, w, bottom - y, hex("#143438"))
        circle(318f, 62f, 44f, hex("#E9D98A"))
        circle(304f, 52f, 7f, hex("#CDBB6A")); circle(330f, 76f, 10f, hex("#CDBB6A"))
        tornSky(level)
        path("M-400 100H0q90-22 200 0t190-8h400v20H390q-90 16-190 4T0 120h-400z", hex("#1F4A4C"))
        path("M195 244L96 520M195 244L294 520", null, ink, 12f, round = false)
        path("M126 440h138", null, ink, 7f, round = false)
        for (i in names.indices) {
            val a = (90.0 + (i - turn) * 360.0 / names.size) * PI / 180
            val spoke = android.graphics.Path()
            spoke.moveTo(cx, cy); spoke.lineTo(cx + r * cos(a).toFloat(), cy + r * sin(a).toFloat())
            path(spoke, null, beam, 2f, round = false)
        }
        circle(cx, cy, r, null, hex("#B5462F"), 6f)
        circle(cx, cy, r - 20f, null, beam, 3f)
        circle(cx, cy, 78f, ink, hex("#2C4F4F"), 10f)
        val share = if (totals[selected] == 0) 0f else solved[selected] / totals[selected].toFloat()
        if (share > 0f) arc(cx, cy, 78f, 360f * share, hex("#E7B04A"), 10f)
        path("M-400 470H0q60-20 120-4t130-6 140 2h400v110H-400z", hex("#1F4A4C"), alpha = 0.85f)
        // The same owl, only a shadow here. It watches from below the wheel.
        at(0f, -44f) {
            val dark = hex("#071415")
            path("M262 560q2-92 58-92t60 92z", dark)
            path("M276 430q-4-18-6-30 18 4 26 12 24-8 48 0 10-8 26-12-2 14-6 30 8 14 6 28-4 34-50 34t-50-34q-2-16 6-28z", dark)
            path("M286 408l4-40h58l4 40z", dark)
            path("M272 410h94", null, dark, 9f)
            path("M289 396h62", null, hex("#B5462F"), 7f, round = false)
            for (ex in floatArrayOf(302f, 338f)) { circle(ex, 440f, 13f, lamp); circle(ex, 440f, 5f, dark) }
            if (level >= Warden.AFRAID.from) path("M296 470q24-16 48 0", null, lamp, 4f)
            else grin(294f, 346f, 458f, 34f, lamp, dark, 2.5f, 8)
        }
        path("M-400 466H0q80-22 180-4t210-6h400v80H-400z", night)
    }

    private class Gondola(
        context: Context, private val glyph: String, private val index: Int,
        private val lit: Boolean, private val face: android.graphics.Typeface,
    ) : View(context) {
        init { isClickable = true; isFocusable = true }

        override fun onInitializeAccessibilityNodeInfo(info: android.view.accessibility.AccessibilityNodeInfo) {
            super.onInitializeAccessibilityNodeInfo(info)
            info.className = android.widget.RadioButton::class.java.name
            info.isCheckable = true
            @Suppress("DEPRECATION")
            info.isChecked = isSelected
        }

        override fun onDraw(canvas: android.graphics.Canvas) {
            val u = width / 48f
            canvas.save(); canvas.scale(u, u)
            val pen = Pen(canvas)
            val on = lit || isSelected
            val roof = if (on) ROOFS[index % 3] else hex("#24494A")
            if (on) pen.glow(24f, 26f, 24f, hex("#FFE9A0"), 0.35f)
            pen.path("M24 2L43 14H5z", roof)
            pen.path("M8 14h32v18q0 9-9 9H17q-9 0-9-9z", if (on) hex("#FFE9A0") else hex("#0A1C1D"),
                if (isSelected) hex("#B5462F") else null, 2.5f)
            pen.text(glyph, 24f, 34f, 18f, face, if (on) hex("#0C2326") else hex("#B8CDBF"))
            canvas.restore()
        }
    }

    private companion object { val ROOFS = listOf("#B5462F", "#D99A35", "#3E8C84").map(::hex) }
}

/**
 * E — the gate. One tooth per question: gold for a right answer, ivory for a
 * miss, and a gap where a question was skipped. The gold arrives one by one.
 */
internal class GateScene(context: Context, private val results: String, private val level: Int) : ArtStage(context, 512f) {
    private var shown = results.length.toFloat()

    private var reveal: ValueAnimator? = null

    /** Misses and skips never play a chime. */
    fun reveal(onGold: () -> Unit, onFinish: () -> Unit) {
        if (context.motionOff() || '1' !in results) {
            onFinish()
            return
        }
        var next = 0
        shown = 0f
        reveal = ValueAnimator.ofFloat(0f, results.length.toFloat()).apply {
            startDelay = 80L
            duration = 150L * results.length
            interpolator = LinearInterpolator()
            addUpdateListener {
                shown = it.animatedValue as Float
                while (next < results.length && shown > next) {
                    if (results[next++] == '1') onGold()
                }
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) = onFinish()
            })
            start()
        }
    }

    override fun onDetachedFromWindow() {
        reveal?.removeAllListeners()
        reveal?.cancel()
        super.onDetachedFromWindow()
    }

    override fun Pen.paint(x: Float, y: Float, w: Float, bottom: Float) {
        val red = hex("#A82C22"); val cream = hex("#F2DFB2"); val ink = hex("#1C1210")
        val teal = hex("#2E716B"); val mustard = hex("#E0A22E"); val ivory = hex("#FFF3CF")
        rect(x, y, w, bottom - y, cream)
        at(23.4f, 0f, 0.88f) {
            rays(195f, 250f, 700f + w, 14, red)
            rect(-900f, 560f, 2200f, 200f, ink)
            path("M18 300Q-6 226-8 168q62 10 104 44 99-26 198 0 42-34 104-44-2 58-26 132 26 60 26 150 0 130-203 130T-8 450q0-90 26-150z", teal, ink, 7f)
            circle(38f, 352f, 22f, red); circle(352f, 352f, 22f, red)
            eye(120f, 282f, 62f, mustard, hex("#FFF8E2"), ink, 6f)
            eye(270f, 282f, 62f, mustard, hex("#FFF8E2"), ink, 6f)
            if (level >= Warden.HOSTILE.from) path("M65 208L166 246M325 208L224 246", null, ink, 14f)
            else path("M66 208q30-24 64-12M324 208q-30-24-64-12", null, ink, 10f)
            val mouth = "M32 372Q195 424 358 372Q372 528 195 532Q18 528 32 372z"
            path(mouth, ink)
            clip(mouth) {
                val n = results.length.coerceAtLeast(1)
                val step = min(64f, 318f / n)
                val x0 = 195f - step * n / 2 + 2f
                results.forEachIndexed { i, res ->
                    val tx = x0 + i * step; val drop = toothDrop(i, n)
                    val up = 104f - 26f * drop
                    val t = (shown - i).coerceIn(0f, 1f)
                    if (res != '-') rect(tx, 352f, step - 4f, up, ivory, 12f, ink, 3f)
                    if (res == '1' && t > 0f) {
                        val pop = OvershootInterpolator(2.5f).getInterpolation(t)
                        rect(tx, 352f, step - 4f, (up * pop).coerceAtLeast(1f), hex("#F0B429"), 12f, ink, 3f)
                        if (t >= 1f) path(android.graphics.Path().apply { moveTo(tx + 16f, up + 326f); rLineTo(0f, -30f) }, null, ivory, 7f)
                    }
                    rect(tx + 2f, 498f - 14f * drop, step - 8f, 60f, ivory, 10f, ink, 3f)
                }
            }
            path(mouth, null, red, 12f); path(mouth, null, ink, 3f)
            path("M195 300q27 14 23 44l-23 34-23-34q-4-30 23-44z", mustard, ink, 6f)
            tornSky(level)
            rect(75f, 18f, 240f, 134f, ink, 22f)
            rect(91f, 34f, 208f, 102f, red, 12f)
            val bulbs = (0 until 8).flatMap { listOf(96f + it * 28.3f to 26f, 96f + it * 28.3f to 144f) } +
                (1 until 4).flatMap { listOf(307f to 26f + it * 29.5f, 83f to 26f + it * 29.5f) }
            for ((bx, by) in bulbs) {
                circle(bx, by, 9f, mustard, alpha = 0.45f)
                circle(bx, by, 5.5f, hex("#FFF0B0"))
            }
        }
        // The clock and battery would get lost on the stripes.
        if (y < 0f) rect(x, y, w, -y, ink)
    }
}

/**
 * The strip above a question. The eyes drop to the answer once it is given;
 * the toothy smile appears when the warden wins.
 */
internal class WatcherStrip(
    context: Context, private val world: World, private val form: OwlForm, private val dark: Boolean,
) : ArtStage(context, when (world) { World.TONIC -> 131f; World.FORTUNE -> 164f; else -> 96f },
    grain = if (world == World.TONIC) 0.4f else 0f) {
    private var look = 0f
    private var smile = 0f

    fun react(correct: Boolean, animate: Boolean) {
        val goal = if (correct) 0f else 1f
        if (!animate || context.motionOff()) { look = 7f; smile = goal; invalidate(); return }
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 240L; interpolator = DecelerateInterpolator()
            addUpdateListener { val t = it.animatedValue as Float; look = 7f * t; smile = goal * t; invalidate() }
            start()
        }
    }

    override fun Pen.paint(x: Float, y: Float, w: Float, bottom: Float) {
        when (world) {
            World.TONIC -> {
                rect(x, y, w, bottom - y, if (dark) hex("#1D5156") else hex("#8DB9A0"))
                // The owl leans in from the right edge of the screen, however wide it is.
                val shift = -x
                rays(310f + shift, 90f, 420f + w, 16, if (dark) hex("#28646A") else hex("#A9CBAE"))
                at(246f + shift, bottom - 109f, 0.68f) { owlHead(form, Costume.SALESMAN, look, smile, 1f - smile) }
                rect(x, bottom - 7f, w, 7f, if (dark) hex("#08191C") else hex("#143F45"))
            }
            World.FORTUNE -> {
                val plum = hex("#1E0C18"); val wine = hex("#8E1F2C"); val brass = hex("#D3A24A")
                rect(x, y, w, bottom - y, hex("#0E1715"))
                oval(195f, 90f, 120f, 60f, hex("#8FE39A"), 0.14f)
                for (ex in floatArrayOf(160f, 230f)) {
                    circle(ex, 84f, 27f, hex("#C9DDA0")); circle(ex, 84f, 20f, hex("#F4FFE0")); circle(ex, 84f + look, 11f, plum)
                }
                path("M195 92l10 14-10 14-10-14z", brass)
                grin(140f, 250f, 122f, 56f, hex("#F5EBC4"), plum, 3f, 9, smile)
                val right = x + w
                at(x, 0f) { path("M0 40q50 60 10 120H0z", wine) }
                at(right, 0f) { path("M0 40q-50 60-10 120H0z", wine) }
                val n = (w / 56f).toInt().coerceAtLeast(1); val step = w / n
                for (i in 0 until n) {
                    val sx = x + i * step
                    val scallop = android.graphics.Path()
                    scallop.moveTo(sx, y); scallop.lineTo(sx + step, y); scallop.lineTo(sx + step, 28f)
                    scallop.quadTo(sx + step / 2, 58f, sx, 28f); scallop.close()
                    path(scallop, if (i % 2 == 0) wine else hex("#5A1220"), brass, 3f)
                }
                rect(x, 158f, w, 6f, brass)
            }
            else -> {
                val lamp = hex("#FFE9A0"); val night = hex("#0C2326")
                for (ex in floatArrayOf(300f - x, 332f - x)) { circle(ex, 44f, 11f, lamp); circle(ex, 41f + look * 0.7f, 4.5f, night) }
                grin(290f - x, 342f - x, 62f, 30f, lamp, night, 2.5f, 8, smile)
            }
        }
    }
}

/** A slip of paper torn off along the bottom (F), or a hill at night (H). */
internal class QuestionGround(context: Context, private val world: World) : View(context) {
    override fun onDraw(canvas: android.graphics.Canvas) {
        val d = resources.displayMetrics.density
        val w = width / d; val h = height / d
        canvas.save(); canvas.scale(d, d)
        val pen = Pen(canvas)
        val shape = android.graphics.Path()
        if (world == World.FORTUNE) {
            shape.moveTo(12f, 8f); shape.lineTo(w - 12f, 8f); shape.lineTo(w - 12f, h - 8f)
            val n = ((w - 24f) / 15f).toInt(); val step = (w - 24f) / n
            for (k in 0 until n) {
                shape.lineTo(w - 12f - (k + 0.5f) * step, h - 18f); shape.lineTo(w - 12f - (k + 1) * step, h - 8f)
            }
            shape.close()
            pen.path(shape, hex("#F0E0B6"))
        } else if (world == World.WHEEL) {
            shape.moveTo(0f, h - 74f); shape.quadTo(w * .2f, h - 98f, w * .46f, h - 78f)
            shape.quadTo(w * .72f, h - 58f, w, h - 86f); shape.lineTo(w, h); shape.lineTo(0f, h); shape.close()
            pen.path(shape, hex("#143438"))
        }
        canvas.restore()
    }
}

/** G — the salesman with a megaphone, for the cheer after a set. */
internal class BarkerScene(context: Context, private val form: OwlForm, private val dark: Boolean) : ArtStage(context, 414f) {
    private var nod = 0f

    fun greet() = accent { nod = it }

    override fun Pen.paint(x: Float, y: Float, w: Float, bottom: Float) {
        val line = hex("#143F45"); val tomato = hex("#C23B22"); val cream = hex("#FFF9E3")
        rect(x, y, w, bottom - y, if (dark) hex("#1D5156") else hex("#8DB9A0"))
        rays(300f, 250f, 480f + w, 16, if (dark) hex("#28646A") else hex("#A9CBAE"))
        halftone(130f, 420f, 210f, line, 0.28f)
        at(-14f, -12f) {
            owlJacket(form)
            at(42f, 162f + 7f * nod, 1.1f) { owlHead(form, Costume.SALESMAN, look = 5f * nod) }
            owlTie(form)
        }
        path("M196 440q14-52 52-66", null, line, 44f)
        path("M196 440q14-52 52-66", null, tomato, 34f)
        at(274f, 318f, rotate = -24f) {
            path("M-58-15L52-62V62L-58 15z", tomato, line, 5f)
            path("M-22-30.500L0-40V40L-22 30.500z", cream, line, 4f)
            path("M52-62q18 24 18 62t-18 62q-18-24-18-62t18-62z", hex("#DDA02F"), line, 5f)
            path("M-58-18v36", null, line, 9f)
            path("M80-50l14-11M84 0h16M80 50l14 11", null, if (dark) cream else line, 7f)
        }
        at(-42f, 6f) {
            path("M262 334q20-12 36 2 14 2 10 14 8 8-2 16 2 12-12 12-26 6-38-10-10-20 6-34z", cream, line, 5f)
            path("M284 350h22M284 366h20", null, line, 4f)
        }
        rect(x, 407f, w, bottom - 407f, if (dark) hex("#08191C") else line)
    }
}

/** A leaf from a tear-off calendar: today, when the day means something. */
internal class DayLeaf(
    context: Context, private val month: Int, private val day: Int,
    private val words: android.graphics.Typeface, private val numbers: android.graphics.Typeface,
) : ArtStage(context, 440f, grain = 0f) {
    override fun Pen.paint(x: Float, y: Float, w: Float, bottom: Float) {
        val line = hex("#143F45"); val tomato = hex("#C23B22"); val paper = hex("#FFF9E3")
        rect(30f, 44f, 330f, 380f, paper, 22f, line, 16f)
        path("M30 160V66q0-22 22-22h286q22 0 22 22v94z", tomato, line, 16f)
        for (px in floatArrayOf(116f, 274f)) path("M$px 16v52", null, line, 22f)
        text("${month}月", 195f, 138f, 72f, words, paper)
        text("$day", 195f, 366f, 210f, numbers, line)
    }
}

/** What is printed on a memory card before it is turned, one mark per world. */
internal class CardMark(
    context: Context, private val look: Look, private val numbers: android.graphics.Typeface,
) : ArtStage(context, 300f, grain = 0f) {
    override fun Pen.paint(x: Float, y: Float, w: Float, bottom: Float) {
        val lamp = hex("#FFE9A0"); val night = hex("#0C2326"); val tomato = hex("#C23B22"); val line = hex("#143F45")
        if (look.world == World.WHEEL) {
            path("M195 8v40", null, night, 14f)
            rect(95f, 130f, 200f, 158f, night, 34f)
            path("M72 138L195 42l123 96z", hex("#DA5A3E"), night, 12f)
            text("?", 195f, 264f, 140f, numbers, lamp)
        } else at(137f, 4f, 1.14f) {
            bottle(0.62f, tomato, line, 7f) {
                rect(10f, 122f, 80f, 74f, hex("#EBDDB3"), stroke = line, sw = 6f)
                text("?", 50f, 182f, 68f, numbers, tomato)
            }
        }
    }
}

/** The owl looking over the top edge of a notice. */
internal class PeekingOwl(context: Context, private val world: World, private val form: OwlForm) : ArtStage(context, 104f, grain = 0f) {
    override fun Pen.paint(x: Float, y: Float, w: Float, bottom: Float) {
        c.save(); c.clipRect(x, y, x + w, bottom)
        val seer = world == World.FORTUNE
        at(if (seer) 143f else 135f, if (seer) 45f else 32f, if (seer) 0.52f else 0.6f) {
            if (world == World.WHEEL) {
                val night = hex("#08181A")
                val rim = hex("#2C4F4F")
                val lamp = hex("#FFE9A0")
                path("M30 62Q18 26 14 4q34 8 54 22 32-9 64 0Q152 12 186 4q-4 22-16 58 16 26 16 56 0 70-86 70T14 118q0-30 16-56z", night, rim, 5f)
                path("M58 22 70-44h72l2 66z", night, rim, 5f)
                path("M36 22q66-20 132 0 4 12-8 12-58-16-116 0-12 0-8-12z", night, rim, 5f)
                for (ex in floatArrayOf(66f, 134f)) { circle(ex, 78f, 26f, lamp); circle(ex, 84f, 11f, night) }
            } else owlHead(form, if (seer) Costume.SEER else Costume.SALESMAN, look = 8f, grin = 0f, calm = 1f)
        }
        c.restore()
    }
}
