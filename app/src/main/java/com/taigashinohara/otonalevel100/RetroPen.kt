package com.taigashinohara.otonalevel100

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/** "#RRGGBB" in the notation the design boards use. */
internal fun hex(s: String): Int = Color.parseColor(s)

/**
 * Parses the path notation of the design boards (the SVG subset they use:
 * M L H V Q T C Z, absolute and relative). Parsed once per string.
 */
internal object Shapes {
    private val cache = HashMap<String, Path>()
    private val token = Regex("[A-Za-z]|-?(?:\\d+\\.?\\d*|\\.\\d+)")

    fun path(d: String): Path = cache.getOrPut(d) { parse(d) }

    private fun parse(d: String): Path {
        val out = Path()
        val t = token.findAll(d).map { it.value }.toList()
        var i = 0
        var cmd = 'M'
        var x = 0f; var y = 0f        // current point
        var sx = 0f; var sy = 0f      // start of the sub-path
        var qx = 0f; var qy = 0f      // last quadratic control point
        fun n() = t[i++].toFloat()
        while (i < t.size) {
            if (t[i][0].isLetter()) cmd = t[i++][0]
            val rel = cmd.isLowerCase()
            val bx = if (rel) x else 0f
            val by = if (rel) y else 0f
            var quad = false
            when (cmd.uppercaseChar()) {
                'M' -> {
                    x = bx + n(); y = by + n(); out.moveTo(x, y); sx = x; sy = y
                    cmd = if (rel) 'l' else 'L'
                }
                'L' -> { x = bx + n(); y = by + n(); out.lineTo(x, y) }
                'H' -> { x = bx + n(); out.lineTo(x, y) }
                'V' -> { y = by + n(); out.lineTo(x, y) }
                'Q', 'T' -> {
                    if (cmd.uppercaseChar() == 'Q') { qx = bx + n(); qy = by + n() } else { qx = 2 * x - qx; qy = 2 * y - qy }
                    x = bx + n(); y = by + n(); out.quadTo(qx, qy, x, y); quad = true
                }
                'C' -> {
                    val ax = bx + n(); val ay = by + n(); val cx = bx + n(); val cy = by + n()
                    x = bx + n(); y = by + n(); out.cubicTo(ax, ay, cx, cy, x, y)
                }
                'Z' -> { out.close(); x = sx; y = sy }
                else -> error("unsupported path command $cmd")
            }
            if (!quad) { qx = x; qy = y }
        }
        return out
    }
}

/** Thin drawing helper over Canvas: fill, then outline, in design units. */
internal class Pen(val c: Canvas) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun fill(color: Int, alpha: Float): Paint = p.apply {
        shader = null; style = Paint.Style.FILL; this.color = color
        this.alpha = (Color.alpha(color) * alpha).roundToInt()
    }

    private fun line(color: Int, w: Float, alpha: Float, round: Boolean): Paint = p.apply {
        shader = null; style = Paint.Style.STROKE; strokeWidth = w; this.color = color
        this.alpha = (Color.alpha(color) * alpha).roundToInt()
        strokeJoin = Paint.Join.ROUND
        strokeCap = if (round) Paint.Cap.ROUND else Paint.Cap.BUTT
    }

    fun path(d: String, fill: Int? = null, stroke: Int? = null, w: Float = 0f, alpha: Float = 1f, round: Boolean = true) =
        path(Shapes.path(d), fill, stroke, w, alpha, round)

    fun path(d: Path, fill: Int? = null, stroke: Int? = null, w: Float = 0f, alpha: Float = 1f, round: Boolean = true) {
        if (fill != null) c.drawPath(d, fill(fill, alpha))
        if (stroke != null) c.drawPath(d, line(stroke, w, alpha, round))
    }

    fun circle(x: Float, y: Float, r: Float, fill: Int? = null, stroke: Int? = null, w: Float = 0f, alpha: Float = 1f) {
        if (fill != null) c.drawCircle(x, y, r, fill(fill, alpha))
        if (stroke != null) c.drawCircle(x, y, r, line(stroke, w, alpha, false))
    }

    fun oval(x: Float, y: Float, rx: Float, ry: Float, fill: Int, alpha: Float = 1f) =
        c.drawOval(RectF(x - rx, y - ry, x + rx, y + ry), fill(fill, alpha))

    fun rect(x: Float, y: Float, w: Float, h: Float, fill: Int? = null, r: Float = 0f, stroke: Int? = null, sw: Float = 0f, alpha: Float = 1f) {
        val box = RectF(x, y, x + w, y + h)
        if (fill != null) c.drawRoundRect(box, r, r, fill(fill, alpha))
        if (stroke != null) c.drawRoundRect(box, r, r, line(stroke, sw, alpha, false))
    }

    fun arc(x: Float, y: Float, r: Float, sweep: Float, color: Int, w: Float) =
        c.drawArc(RectF(x - r, y - r, x + r, y + r), -90f, sweep, false, line(color, w, 1f, false))

    fun glow(x: Float, y: Float, r: Float, color: Int, alpha: Float) {
        p.style = Paint.Style.FILL; p.color = Color.BLACK; p.alpha = 255
        val inner = Color.argb((alpha * 255).roundToInt(), Color.red(color), Color.green(color), Color.blue(color))
        p.shader = RadialGradient(x, y, r, inner, color and 0x00FFFFFF, Shader.TileMode.CLAMP)
        c.drawCircle(x, y, r, p)
        p.shader = null
    }

    /** Alternating sun rays; [r] must reach past the visible corners. */
    fun rays(x: Float, y: Float, r: Float, n: Int, color: Int) {
        val paint = fill(color, 1f)
        for (i in 0 until n) {
            val a = 2 * PI * i / n; val b = a + PI / n
            val wedge = Path()
            wedge.moveTo(x, y)
            wedge.lineTo(x + r * cos(a).toFloat(), y + r * sin(a).toFloat())
            wedge.lineTo(x + r * cos(b).toFloat(), y + r * sin(b).toFloat())
            wedge.close()
            c.drawPath(wedge, paint)
        }
    }

    /** Coarse print dots inside a circle. */
    fun halftone(x: Float, y: Float, r: Float, color: Int, alpha: Float) {
        val pts = ArrayList<Float>()
        var gy = y - r
        while (gy < y + r) {
            var gx = x - r
            while (gx < x + r) {
                if ((gx - x) * (gx - x) + (gy - y) * (gy - y) < r * r) { pts += gx; pts += gy }
                gx += 9f
            }
            gy += 9f
        }
        c.drawPoints(pts.toFloatArray(), line(color, 3.6f, alpha, true))
    }

    fun text(s: String, x: Float, y: Float, size: Float, face: Typeface, color: Int, align: Paint.Align = Paint.Align.CENTER) {
        fill(color, 1f)
        p.typeface = face; p.textSize = size; p.textAlign = align
        c.drawText(s, x, y, p)
    }

    fun textWidth(s: String, size: Float, face: Typeface): Float {
        p.typeface = face; p.textSize = size
        return p.measureText(s)
    }

    inline fun at(x: Float, y: Float, scale: Float = 1f, rotate: Float = 0f, draw: () -> Unit) {
        c.save()
        c.translate(x, y); c.rotate(rotate); c.scale(scale, scale)
        draw()
        c.restore()
    }

    inline fun clip(d: String, draw: () -> Unit) {
        c.save(); c.clipPath(Shapes.path(d)); draw(); c.restore()
    }
}

/** Speckled print texture. Laid over artwork only, never over reading text. */
internal object Grain {
    private const val N = 128
    private val tile: Bitmap by lazy {
        val rnd = Random(7)
        val a = FloatArray(N * N) { rnd.nextFloat() }
        val px = IntArray(N * N)
        for (y in 0 until N) for (x in 0 until N) {
            // Average a pixel with its neighbours: specks, not static.
            var sum = 0f
            for (dy in 0..1) for (dx in 0..1) sum += a[(y + dy) % N * N + (x + dx) % N]
            val v = ((sum / 4f - 0.52f) * 3.2f).coerceIn(0f, 1f)
            px[y * N + x] = Color.argb((v * 255).roundToInt(), 31, 18, 10)
        }
        Bitmap.createBitmap(px, N, N, Bitmap.Config.ARGB_8888)
    }

    fun draw(canvas: Canvas, w: Float, h: Float, cell: Float, strength: Float) {
        val shader = BitmapShader(tile, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        shader.setLocalMatrix(Matrix().apply { setScale(cell, cell) })
        canvas.drawRect(0f, 0f, w, h, Paint(Paint.FILTER_BITMAP_FLAG).apply {
            this.shader = shader; alpha = (strength * 255).roundToInt()
        })
    }
}

/**
 * A piece of artwork laid out in the boards' 390-unit-wide coordinates.
 * The drawing scales to the width, or shrinks to [maxHeight] and lets its
 * background run past both sides. Children are placed in the same units.
 */
internal open class ArtStage(
    context: Context,
    private val designH: Float,
    private val grain: Float = 0.45f,
) : ViewGroup(context) {
    var maxHeight = Int.MAX_VALUE
        set(v) { if (field != v) { field = v; requestLayout() } }
    /** Space under the status bar: painted, but nothing important is placed there. */
    var topInset = 0
        set(v) { if (field != v) { field = v; requestLayout(); invalidate() } }

    var unit = 1f; private set
    private var left = 0f

    private class Spot(val x: Float, val y: Float, val w: Float, val h: Float, val text: Float) : LayoutParams(0, 0)

    init {
        setWillNotDraw(false)
        clipChildren = true
        // Rasterise once; only redrawn when something in the scene moves.
        setLayerType(LAYER_TYPE_HARDWARE, null)
    }

    private var accentAnimation: ValueAnimator? = null

    protected fun accent(update: (Float) -> Unit) {
        if (context.motionOff()) return
        accentAnimation?.cancel()
        accentAnimation = ValueAnimator.ofFloat(0f, 1f, 0f).apply {
            duration = 340
            addUpdateListener { update(it.animatedValue as Float); invalidate() }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        accentAnimation?.cancel()
        super.onDetachedFromWindow()
    }

    fun place(v: View, x: Float, y: Float, w: Float, h: Float) = addView(v, Spot(x, y, w, h, 0f))

    /** Lettering that belongs to the artwork: sized with it, not by the font setting. */
    fun lettering(s: CharSequence, x: Float, y: Float, w: Float, h: Float, size: Float, face: Typeface, color: Int): TextView {
        val t = TextView(context).apply {
            text = s; typeface = face; setTextColor(color); gravity = Gravity.CENTER; includeFontPadding = false
        }
        addView(t, Spot(x, y, w, h, size))
        return t
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val w = MeasureSpec.getSize(widthSpec)
        val full = (w / 390f * designH).roundToInt()
        val h = if (MeasureSpec.getMode(heightSpec) == MeasureSpec.EXACTLY) MeasureSpec.getSize(heightSpec)
            else min(full, maxHeight) + topInset
        unit = min(w / 390f, (h - topInset) / designH)
        left = (w - 390f * unit) / 2f
        for (i in 0 until childCount) {
            val v = getChildAt(i); val s = v.layoutParams as Spot
            if (v is TextView && s.text > 0f) v.setTextSize(TypedValue.COMPLEX_UNIT_PX, s.text * unit)
            v.measure(MeasureSpec.makeMeasureSpec((s.w * unit).roundToInt(), MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec((s.h * unit).roundToInt(), MeasureSpec.EXACTLY))
        }
        setMeasuredDimension(w, h)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        for (i in 0 until childCount) {
            val v = getChildAt(i); val s = v.layoutParams as Spot
            val x = (left + s.x * unit).roundToInt(); val y = (topInset + s.y * unit).roundToInt()
            v.layout(x, y, x + v.measuredWidth, y + v.measuredHeight)
        }
    }

    final override fun onDraw(canvas: Canvas) {
        canvas.save()
        canvas.translate(left, topInset.toFloat())
        canvas.scale(unit, unit)
        val side = left / unit
        Pen(canvas).paint(-side, -topInset / unit, 390f + 2 * side, (height - topInset) / unit)
        canvas.restore()
        if (grain > 0f) Grain.draw(canvas, width.toFloat(), height.toFloat(), resources.displayMetrics.density * 0.55f, grain * 0.8f)
    }

    /** Draw in design units. [x],[y],[w] and [bottom] describe the visible area. */
    protected open fun Pen.paint(x: Float, y: Float, w: Float, bottom: Float) {}
}

/**
 * A scrolling page that opens with artwork: the artwork takes up to the height
 * the essential controls below it leave free, so the main button is on screen
 * without scrolling on small phones too.
 */
internal class HeroPage(context: Context, private val hero: ArtStage, private val essential: View, rest: View?) : ViewGroup(context) {
    var minHero = 0.42f
    // Reserve space for the learning content even when the essential controls are short.
    var maxHero = 1f
    init {
        addView(hero); addView(essential); rest?.let { addView(it) }
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val w = MeasureSpec.getSize(widthSpec)
        val viewport = MeasureSpec.getSize(heightSpec)
        val exact = MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY)
        val free = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED)
        for (i in 1 until childCount) getChildAt(i).measure(exact, free)
        val room = viewport - essential.measuredHeight - hero.topInset
        hero.maxHeight = if (viewport == 0) Int.MAX_VALUE else room.coerceIn(
            (viewport * minHero).roundToInt(), (viewport * maxHero).roundToInt()
        )
        hero.measure(exact, free)
        var h = 0
        for (i in 0 until childCount) h += getChildAt(i).measuredHeight
        setMeasuredDimension(w, maxOf(h, viewport))
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        var y = 0
        for (i in 0 until childCount) {
            val v = getChildAt(i)
            // With nothing below it, the main action sits in the middle of the free space.
            if (v === essential && childCount == 2) y += (b - t - y - v.measuredHeight) / 2
            v.layout(0, y, v.measuredWidth, y + v.measuredHeight); y += v.measuredHeight
        }
    }
}

/** Progress towards the next level: a bar, or (at the gate) a row of light bulbs. */
internal class LevelMeter(context: Context, private val look: Look, private val bulbs: Boolean) : View(context) {
    var progress = 0f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }

    private val heightDp = if (bulbs) 10f else when (look.world) { World.TONIC -> 16f; World.FORTUNE -> 14f; else -> 8f }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) = setMeasuredDimension(
        MeasureSpec.getSize(widthSpec), (heightDp * resources.displayMetrics.density).roundToInt())

    override fun onDraw(canvas: Canvas) {
        val d = resources.displayMetrics.density
        canvas.scale(d, d)
        val pen = Pen(canvas); val w = width / d; val h = heightDp
        if (bulbs) {
            val n = 18; val lit = (progress * n).roundToInt()
            for (i in 0 until n) pen.circle(5f + (w - 10f) * i / (n - 1), 5f, 5f, if (i < lit) look.fill else look.track)
            return
        }
        val edge = if (look.world == World.WHEEL) 0f else 2f
        val r = if (look.world == World.WHEEL) 0f else h / 2
        val frame = Path().apply { addRoundRect(RectF(0f, 0f, w, h), r, r, Path.Direction.CW) }
        canvas.save(); canvas.clipPath(frame)
        pen.rect(0f, 0f, w, h, look.track)
        pen.rect(0f, 0f, w * progress, h, look.fill)
        canvas.restore()
        if (edge > 0f) pen.rect(edge / 2, edge / 2, w - edge, h - edge, null, r - edge / 2, look.barLine, edge)
    }
}
