package com.taigashinohara.otonalevel100

import androidx.core.graphics.withTranslation
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View
import android.widget.LinearLayout
import kotlin.math.cos
import kotlin.math.sin

/** A ruled sheet, with the binding and a red margin outside the text column. */
internal class Sheet(context: Context) : LinearLayout(context) {
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG)
    init {
        orientation = VERTICAL
        setBackgroundColor(hex("#FFF5D9"))
        setWillNotDraw(false)
    }
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val d = resources.displayMetrics.density
        pen.strokeWidth = d
        pen.color = hex("#E7AD98")
        canvas.drawLine(24*d, 0f, 24*d, height.toFloat(), pen)
        for (i in 0..(height / (32*d)).toInt()) {
            val y = (i + .5f)*32*d
            pen.color = hex("#D9DFCD")
            canvas.drawLine(0f, y, width.toFloat(), y, pen)
            pen.color = hex("#745E43")
            canvas.drawCircle(10*d, y, 3.6f*d, pen)
            pen.color = hex("#C9B89B")
            canvas.drawLine(0f, y, 10*d, y, pen)
        }
    }
}

/** Crayon sun, an owl with a moustache and the ticket tucked in the cover. */
internal class Scribble @JvmOverloads constructor(context: Context, private val sun: Boolean = false) : View(context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val face = Path().apply {
        moveTo(81f, 57f); lineTo(72f, 15f); lineTo(109f, 31f)
        quadTo(132f, 21f, 154f, 30f); lineTo(188f, 12f); lineTo(183f, 57f)
        cubicTo(205f, 148f, 56f, 142f, 81f, 57f)
    }
    init {
        contentDescription = if (sun) "赤い太陽に笑った顔が描き足されている" else "切符を貼った表紙。フクロウにひげの落書き"
    }
    override fun onDraw(c: Canvas) {
        val scale = minOf(width/260f, height/142f)
        c.translate((width-260*scale)/2f, 0f)
        c.scale(scale, scale)
        p.strokeWidth = 4f
        p.color = hex("#C64526")
        if (sun) {
            c.drawCircle(130f, 70f, 39f, p)
            for (i in 0..15) {
                val a = i * Math.PI / 8
                val x = cos(a).toFloat(); val y = sin(a).toFloat()
                c.drawLine(130+47*x, 70+47*y, 130+63*x, 70+63*y, p)
            }
            p.color = hex("#215680")
            c.drawArc(113f, 67f, 148f, 92f, 8f, 165f, false, p)
            c.drawPoint(117f, 60f, p); c.drawPoint(143f, 60f, p)
            return
        }
        c.rotate(-6f, 130f, 68f)
        p.color = hex("#14605B")
        c.drawPath(face,p)
        for (x in listOf(106f,154f)) {
            c.drawCircle(x, 60f, 21f, p)
            c.drawCircle(x-2f, 61f, 7f, p)
        }
        p.color = hex("#AD302B")
        c.drawLine(130f, 83f, 65f, 73f, p); c.drawLine(130f,83f,196f,73f,p)
        c.drawLine(130f, 83f, 69f, 102f, p); c.drawLine(130f,83f,192f,102f,p)
        c.rotate(21f, 206f, 106f)
        p.style = Paint.Style.FILL
        p.color = hex("#F4BD55")
        c.drawRect(167f, 88f, 250f, 122f, p)
        p.color = hex("#693D23"); p.textSize = 16f
        c.drawText("No. 017", 178f, 111f, p)
        p.style = Paint.Style.STROKE
    }
}

/** A pocket-sized copy of the book. The loose red slip means unread mail. */
internal class BookIcon(private val unread: Boolean) : android.graphics.drawable.Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val star = Path().apply {
        moveTo(23f, 15f); lineTo(26f, 22f); lineTo(34f, 23f); lineTo(28f, 28f)
        lineTo(30f, 35f); lineTo(23f, 31f); lineTo(16f, 35f); lineTo(18f, 28f)
        lineTo(12f, 23f); lineTo(20f, 22f); close()
    }
    override fun draw(c: Canvas) = c.withTranslation(bounds.left.toFloat(), bounds.top.toFloat()) {
        c.scale(bounds.width()/48f, bounds.height()/48f)
        c.rotate(-9f,24f,24f)
        p.color = hex("#143F45")
        c.drawRoundRect(4f,5f,39f,45f,4f,4f,p)
        p.color = hex("#FFF5D9")
        c.drawRoundRect(7f,7f,37f,43f,3f,3f,p)
        p.color = hex("#217573")
        c.drawRect(9f,7f,36f,40f,p)
        p.color = hex("#E6AF43")
        c.drawPath(star,p)
        if (unread) {
            p.color = hex("#BC3721")
            c.drawRect(30f,11f,47f,20f,p)
        }
    }
    override fun setAlpha(alpha: Int) { p.alpha = alpha }
    override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) { p.colorFilter = colorFilter }
    @Deprecated("Required by Drawable")
    override fun getOpacity() = android.graphics.PixelFormat.TRANSLUCENT
}
