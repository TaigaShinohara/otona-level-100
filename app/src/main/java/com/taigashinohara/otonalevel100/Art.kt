package com.taigashinohara.otonalevel100

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.view.View
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

// Printed-poster versions of the sign colours: still plainly red, blue and yellow.
private val INK = Color.rgb(0x1C, 0x12, 0x10)
private val SIGN_RED = Color.rgb(0xC4, 0x2A, 0x20)
private val SIGN_BLUE = Color.rgb(0x1F, 0x4F, 0x8F)
private val SIGN_YELLOW = Color.rgb(0xF2, 0xBC, 0x2E)
private val SIGN_WHITE = Color.rgb(0xFF, 0xF9, 0xE3)

// Road signs for figure questions, and the tab icons. The park itself is in Retro*.kt.

/**
 * A road sign drawn in code, for figure questions (v0.7.0). Keys:
 * "sign_stop" （止まれ）, "sign_arrow" （指定方向以外進行禁止）, "sign_warning" （警戒）.
 * Stylised after the real signs (警察庁 道路標識）.
 */
class SignView(context: Context, private val key: String) : View(context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    init {
        contentDescription = when (key) {
            "sign_stop" -> "赤い下向きの三角形に、白い文字で「止まれ」と書かれています。"
            "sign_arrow" -> "青い円の中に、上を向く白い矢印があります。"
            "sign_warning" -> "黄色のひし形に、黒い感嘆符があります。"
            "sign_noparking" -> "青い円を赤い縁が囲み、赤い斜線が1本あります。"
            "sign_speed" -> "白い円を赤い縁が囲み、中央に数字の50があります。"
            "sign_oneway" -> "青い横長の長方形に、右を向く白い矢印があります。"
            else -> null
        }
        importantForAccessibility = if (contentDescription == null)
            IMPORTANT_FOR_ACCESSIBILITY_NO else IMPORTANT_FOR_ACCESSIBILITY_YES
    }

    /** The same ink line the rest of the park is drawn with. */
    private fun outline(canvas: Canvas, r: Float, shape: Path) {
        p.color = INK
        p.style = Paint.Style.STROKE
        p.strokeJoin = Paint.Join.ROUND
        p.strokeWidth = r * 0.07f
        canvas.drawPath(shape, p)
        p.style = Paint.Style.FILL
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val r = min(width, height) / 2f * 0.92f
        when (key) {
            "sign_stop" -> {
                // White border triangle, red inside, white 止まれ.
                val outer = Path()
                outer.moveTo(cx, cy + r)
                outer.lineTo(cx - r, cy - r * 0.82f)
                outer.lineTo(cx + r, cy - r * 0.82f)
                outer.close()
                p.color = SIGN_WHITE
                p.style = Paint.Style.FILL
                canvas.drawPath(outer, p)
                outline(canvas, r, outer)
                val inner = Path()
                inner.moveTo(cx, cy + r * 0.86f)
                inner.lineTo(cx - r * 0.84f, cy - r * 0.68f)
                inner.lineTo(cx + r * 0.84f, cy - r * 0.68f)
                inner.close()
                p.color = SIGN_RED
                canvas.drawPath(inner, p)
                p.color = SIGN_WHITE
                p.textAlign = Paint.Align.CENTER
                p.typeface = Typeface.DEFAULT_BOLD
                p.textSize = r * 0.37f
                val fm = p.fontMetrics
                canvas.drawText("止まれ", cx, cy - r * 0.36f - (fm.ascent + fm.descent) / 2, p)
            }
            "sign_arrow" -> {
                p.color = SIGN_BLUE
                p.style = Paint.Style.FILL
                canvas.drawCircle(cx, cy, r, p)
                // White arrow pointing up: shaft + head.
                p.color = SIGN_WHITE
                canvas.drawRect(cx - r * 0.13f, cy - r * 0.05f, cx + r * 0.13f, cy + r * 0.62f, p)
                val head = Path()
                head.moveTo(cx, cy - r * 0.68f)
                head.lineTo(cx + r * 0.42f, cy - r * 0.02f)
                head.lineTo(cx - r * 0.42f, cy - r * 0.02f)
                head.close()
                canvas.drawPath(head, p)
                outline(canvas, r, Path().apply { addCircle(cx, cy, r * 0.97f, Path.Direction.CW) })
            }
            "sign_noparking" -> {
                // Blue disc, red ring and diagonal slash = 駐車禁止.
                p.color = SIGN_BLUE
                p.style = Paint.Style.FILL
                canvas.drawCircle(cx, cy, r, p)
                p.color = SIGN_RED
                p.style = Paint.Style.STROKE
                p.strokeWidth = r * 0.24f
                canvas.drawCircle(cx, cy, r * 0.86f, p)
                // v0.9.0 audit fix: the slash must be a filled bar — the paint
                // was still in STROKE style, which drew only its outline.
                p.style = Paint.Style.FILL
                canvas.save()
                canvas.rotate(45f, cx, cy)
                canvas.drawRect(cx - r * 0.10f, cy - r * 0.95f, cx + r * 0.10f, cy + r * 0.95f, p)
                canvas.restore()
                outline(canvas, r, Path().apply { addCircle(cx, cy, r * 0.97f, Path.Direction.CW) })
            }
            "sign_speed" -> {
                // White disc, red ring, black number = 最高速度.
                p.color = SIGN_WHITE
                p.style = Paint.Style.FILL
                canvas.drawCircle(cx, cy, r, p)
                p.color = SIGN_RED
                p.style = Paint.Style.STROKE
                p.strokeWidth = r * 0.20f
                canvas.drawCircle(cx, cy, r * 0.88f, p)
                p.color = INK
                p.style = Paint.Style.FILL
                p.textAlign = Paint.Align.CENTER
                p.typeface = Typeface.DEFAULT_BOLD
                p.textSize = r * 0.95f
                val fm2 = p.fontMetrics
                canvas.drawText("50", cx, cy - (fm2.ascent + fm2.descent) / 2, p)
                outline(canvas, r, Path().apply { addCircle(cx, cy, r * 0.97f, Path.Direction.CW) })
            }
            "sign_oneway" -> {
                // Blue rounded rectangle, white arrow to the right = 一方通行.
                val rect = android.graphics.RectF(cx - r, cy - r * 0.62f, cx + r, cy + r * 0.62f)
                p.color = SIGN_BLUE
                p.style = Paint.Style.FILL
                canvas.drawRoundRect(rect, r * 0.18f, r * 0.18f, p)
                p.color = SIGN_WHITE
                canvas.drawRect(cx - r * 0.62f, cy - r * 0.14f, cx + r * 0.18f, cy + r * 0.14f, p)
                val head = Path()
                head.moveTo(cx + r * 0.72f, cy)
                head.lineTo(cx + r * 0.12f, cy - r * 0.40f)
                head.lineTo(cx + r * 0.12f, cy + r * 0.40f)
                head.close()
                canvas.drawPath(head, p)
                outline(canvas, r, Path().apply { addRoundRect(rect, r * 0.18f, r * 0.18f, Path.Direction.CW) })
            }
            else -> { // sign_warning: yellow diamond with black "!"
                val dia = Path()
                dia.moveTo(cx, cy - r)
                dia.lineTo(cx + r, cy)
                dia.lineTo(cx, cy + r)
                dia.lineTo(cx - r, cy)
                dia.close()
                p.color = SIGN_YELLOW
                p.style = Paint.Style.FILL
                canvas.drawPath(dia, p)
                p.color = INK
                p.style = Paint.Style.STROKE
                p.strokeWidth = r * 0.07f
                canvas.drawPath(dia, p)
                p.style = Paint.Style.FILL
                p.textAlign = Paint.Align.CENTER
                p.typeface = Typeface.DEFAULT_BOLD
                p.textSize = r * 1.05f
                val fm = p.fontMetrics
                canvas.drawText("!", cx, cy - (fm.ascent + fm.descent) / 2, p)
            }
        }
    }
}

/** Tab pictograms, one piece of the park each. kind: 0 tent, 1 crystal ball, 2 big wheel. */
class TabIconDrawable(private val kind: Int, private val color: Int) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun draw(canvas: Canvas) {
        val b = bounds
        val cx = b.exactCenterX()
        val cy = b.exactCenterY()
        val u = min(b.width(), b.height()) / 100f
        p.color = color
        p.style = Paint.Style.FILL
        canvas.save()
        canvas.translate(cx, cy)
        canvas.scale(u, u)
        when (kind) {
            0 -> canvas.drawPath(TENT, p)
            1 -> {
                canvas.drawPath(STAND, p)
                line(9f)
                canvas.drawCircle(0f, -9f, 28f, p)
                canvas.drawArc(RectF(-14f, -23f, 14f, 5f), 180f, 90f, false, p)
            }
            else -> {
                line(5f)
                canvas.drawCircle(0f, -8f, 29f, p)
                canvas.drawLine(0f, -8f, -17f, 43f, p)
                canvas.drawLine(0f, -8f, 17f, 43f, p)
                p.style = Paint.Style.FILL
                canvas.drawCircle(0f, -8f, 6f, p)
                for (i in 0 until 6) {
                    val a = Math.PI * i / 3
                    canvas.drawCircle((29 * cos(a)).toFloat(), (-8 + 29 * sin(a)).toFloat(), 10f, p)
                }
            }
        }
        canvas.restore()
    }

    private fun line(w: Float) { p.style = Paint.Style.STROKE; p.strokeWidth = w; p.strokeCap = Paint.Cap.ROUND }

    override fun setAlpha(alpha: Int) { p.alpha = alpha }
    override fun setColorFilter(filter: android.graphics.ColorFilter?) { p.colorFilter = filter }
    @Deprecated("Drawable opacity")
    override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT

    private companion object {
        /** Pennant, striped-tent roof, and two flaps held open. */
        val TENT: Path = Shapes.path("M-2-46L18-38-2-30zM0-32L42 4H-42zM-34 10H-2L-12 40H-38zM34 10H2L12 40H38z")
        val STAND: Path = Shapes.path("M-22 27H22L32 42H-32z")
    }
}
