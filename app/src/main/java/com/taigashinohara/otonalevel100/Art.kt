package com.taigashinohara.otonalevel100

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.view.View
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

private val INK = Color.rgb(0x3C, 0x3C, 0x3C)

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
                p.color = Color.WHITE
                p.style = Paint.Style.FILL
                canvas.drawPath(outer, p)
                val inner = Path()
                inner.moveTo(cx, cy + r * 0.86f)
                inner.lineTo(cx - r * 0.84f, cy - r * 0.68f)
                inner.lineTo(cx + r * 0.84f, cy - r * 0.68f)
                inner.close()
                p.color = Color.rgb(0xE6, 0x00, 0x12)
                canvas.drawPath(inner, p)
                p.color = Color.WHITE
                p.textAlign = Paint.Align.CENTER
                p.typeface = Typeface.DEFAULT_BOLD
                p.textSize = r * 0.52f
                val fm = p.fontMetrics
                canvas.drawText("止まれ", cx, cy - r * 0.05f - (fm.ascent + fm.descent) / 2, p)
            }
            "sign_arrow" -> {
                p.color = Color.rgb(0x00, 0x4B, 0xA5)
                p.style = Paint.Style.FILL
                canvas.drawCircle(cx, cy, r, p)
                // White arrow pointing up: shaft + head.
                p.color = Color.WHITE
                canvas.drawRect(cx - r * 0.13f, cy - r * 0.05f, cx + r * 0.13f, cy + r * 0.62f, p)
                val head = Path()
                head.moveTo(cx, cy - r * 0.68f)
                head.lineTo(cx + r * 0.42f, cy - r * 0.02f)
                head.lineTo(cx - r * 0.42f, cy - r * 0.02f)
                head.close()
                canvas.drawPath(head, p)
            }
            "sign_noparking" -> {
                // Blue disc, red ring and diagonal slash = 駐車禁止.
                p.color = Color.rgb(0x00, 0x4B, 0xA5)
                p.style = Paint.Style.FILL
                canvas.drawCircle(cx, cy, r, p)
                p.color = Color.rgb(0xE6, 0x00, 0x12)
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
            }
            "sign_speed" -> {
                // White disc, red ring, black number = 最高速度.
                p.color = Color.WHITE
                p.style = Paint.Style.FILL
                canvas.drawCircle(cx, cy, r, p)
                p.color = Color.rgb(0xE6, 0x00, 0x12)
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
            }
            "sign_oneway" -> {
                // Blue rounded rectangle, white arrow to the right = 一方通行.
                val rect = android.graphics.RectF(cx - r, cy - r * 0.62f, cx + r, cy + r * 0.62f)
                p.color = Color.rgb(0x00, 0x4B, 0xA5)
                p.style = Paint.Style.FILL
                canvas.drawRoundRect(rect, r * 0.18f, r * 0.18f, p)
                p.color = Color.WHITE
                canvas.drawRect(cx - r * 0.62f, cy - r * 0.14f, cx + r * 0.18f, cy + r * 0.14f, p)
                val head = Path()
                head.moveTo(cx + r * 0.72f, cy)
                head.lineTo(cx + r * 0.12f, cy - r * 0.40f)
                head.lineTo(cx + r * 0.12f, cy + r * 0.40f)
                head.close()
                canvas.drawPath(head, p)
            }
            else -> { // sign_warning: yellow diamond with black "!"
                val dia = Path()
                dia.moveTo(cx, cy - r)
                dia.lineTo(cx + r, cy)
                dia.lineTo(cx, cy + r)
                dia.lineTo(cx - r, cy)
                dia.close()
                p.color = Color.rgb(0xFF, 0xD2, 0x00)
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

/** Small white/grey pictograms for the tab bar. kind: 0 home, 1 review, 2 grid. */
class TabIconDrawable(private val kind: Int, private val color: Int) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun draw(canvas: Canvas) {
        val b = bounds
        val cx = b.exactCenterX()
        val cy = b.exactCenterY()
        val u = min(b.width(), b.height()) / 100f
        p.color = color
        p.style = Paint.Style.FILL
        when (kind) {
            0 -> { // house
                val roof = Path()
                roof.moveTo(cx - 38 * u, cy - 2 * u)
                roof.lineTo(cx, cy - 36 * u)
                roof.lineTo(cx + 38 * u, cy - 2 * u)
                roof.lineTo(cx + 26 * u, cy - 2 * u)
                roof.lineTo(cx, cy - 24 * u)
                roof.lineTo(cx - 26 * u, cy - 2 * u)
                roof.close()
                canvas.drawPath(roof, p)
                // The door is a gap, so the tab colour shows through.
                canvas.drawRect(cx - 24 * u, cy - 2 * u, cx - 7 * u, cy + 32 * u, p)
                canvas.drawRect(cx + 7 * u, cy - 2 * u, cx + 24 * u, cy + 32 * u, p)
                canvas.drawRect(cx - 7 * u, cy - 2 * u, cx + 7 * u, cy + 10 * u, p)
            }
            1 -> { // circular arrows (review)
                p.style = Paint.Style.STROKE
                p.strokeWidth = 13 * u
                p.strokeCap = Paint.Cap.ROUND
                canvas.drawArc(RectF(cx - 28 * u, cy - 28 * u, cx + 28 * u, cy + 28 * u), -40f, 280f, false, p)
                p.style = Paint.Style.FILL
                val arrow = Path()
                arrow.moveTo(cx + 30 * u, cy - 40 * u)
                arrow.lineTo(cx + 44 * u, cy - 12 * u)
                arrow.lineTo(cx + 12 * u, cy - 14 * u)
                arrow.close()
                canvas.drawPath(arrow, p)
            }
            else -> { // 2x2 grid (categories)
                val r = 12 * u
                for (dx in listOf(-20f, 20f)) for (dy in listOf(-20f, 20f)) {
                    canvas.drawRoundRect(RectF(cx + dx * u - 16 * u, cy + dy * u - 16 * u,
                        cx + dx * u + 16 * u, cy + dy * u + 16 * u), r, r, p)
                }
            }
        }
    }

    override fun setAlpha(alpha: Int) { p.alpha = alpha }
    override fun setColorFilter(filter: android.graphics.ColorFilter?) { p.colorFilter = filter }
    @Deprecated("Drawable opacity")
    override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT
}
