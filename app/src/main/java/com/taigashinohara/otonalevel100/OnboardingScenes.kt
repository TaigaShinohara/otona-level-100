package com.taigashinohara.otonalevel100

import android.content.Context
import android.view.View
import kotlin.math.abs

/** 4枚のうち今いる場所。隣の窓へ指の動きに合わせて光を移す。 */
internal class WindowDots(context: Context, private val look: Look) : View(context) {
    var position = 0f
        set(v) { field = v; invalidate() }

    init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }

    override fun onDraw(canvas: android.graphics.Canvas) {
        val d = resources.displayMetrics.density
        canvas.scale(d, d)
        val pen = Pen(canvas)
        val step = 15f
        val x0 = width / d / 2f - (Scene.entries.size - 1) * step / 2f
        val cy = height / d / 2f
        for (i in Scene.entries.indices) {
            val lit = (1f - abs(i - position)).coerceIn(0f, 1f)
            val half = 4f + 5f * lit
            val x = x0 + i * step - half
            pen.rect(x, cy - 4f, half * 2, 8f, look.sub, 4f, alpha = 0.55f * (1f - lit))
            pen.rect(x, cy - 4f, half * 2, 8f, look.cta, 4f, alpha = lit)
        }
    }
}
