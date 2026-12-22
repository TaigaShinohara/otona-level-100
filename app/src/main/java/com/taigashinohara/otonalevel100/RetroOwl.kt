package com.taigashinohara.otonalevel100

import android.content.Context
import kotlin.math.abs

/** What the owl is playing today. Same bird, different costume. */
internal enum class Costume { SALESMAN, SEER }

/** Everything that decides how the owl looks. */
internal data class OwlForm(val stage: Int, val path: Int, val level: Int)

private class OwlInk(
    val body: Int, val shade: Int, val ring: Int, val white: Int, val beak: Int,
    val line: Int, val cheek: Int, val tooth: Int)

private val SALES_INK = OwlInk(hex("#D9772B"), hex("#8E4416"), hex("#F3C65A"), hex("#FFF9E3"),
    hex("#DDA02F"), hex("#143F45"), hex("#C23B22"), hex("#FFF9E3"))
private val SEER_INK = OwlInk(hex("#CF6E29"), hex("#8E4416"), hex("#C9DDA0"), hex("#F4FFE0"),
    hex("#D3A24A"), hex("#1E0C18"), hex("#A8442F"), hex("#F5EBC4"))

private val TOMATO = hex("#C23B22")
private val CREAM = hex("#EBDDB3")
private val GOLD = hex("#DDA02F")
private val SHELL = hex("#F8F1D6")
private val WINE = hex("#8E1F2C")
private val BRASS = hex("#D3A24A")
private val MINT = hex("#B7F2B4")

internal fun Pen.eye(x: Float, y: Float, r: Float, ring: Int, white: Int, line: Int, w: Float, look: Float = 0f) {
    val p = r * 0.46f
    circle(x, y, r, ring, line, w)
    circle(x, y, r * 0.76f, white, line, w * 0.7f)
    circle(x, y + look, p, line)
    // The pie-slice glint of 1930s-60s cartoons.
    val glint = android.graphics.Path()
    glint.moveTo(x, y + look)
    glint.lineTo(x + p * 1.1f, y + look - p * 0.9f)
    glint.lineTo(x + p * 0.35f, y + look - p * 1.4f)
    glint.close()
    path(glint, white)
}

internal fun Pen.grin(x0: Float, x1: Float, y: Float, d: Float, fill: Int, line: Int, w: Float, teeth: Int = 9, alpha: Float = 1f) {
    if (alpha <= 0f) return
    val m = (x0 + x1) / 2; val span = x1 - x0
    val mouth = android.graphics.Path()
    mouth.moveTo(x0, y); mouth.quadTo(m, y + d * 0.36f, x1, y); mouth.quadTo(m, y + d, x0, y); mouth.close()
    path(mouth, fill, line, w, alpha)
    for (i in 1 until teeth) {
        val f = i / teeth.toFloat(); val bow = 2 * f * (1 - f)
        val gap = android.graphics.Path()
        gap.moveTo(x0 + span * f, y + d * 0.36f * bow); gap.lineTo(x0 + span * f, y + d * bow)
        path(gap, null, line, w * 0.6f, alpha)
    }
    val ends = android.graphics.Path()
    ends.moveTo(x0 - 6, y + 5); ends.rQuadTo(2f, -9f, 12f, -9f)
    ends.moveTo(x1 + 6, y + 5); ends.rQuadTo(-2f, -9f, -12f, -9f)
    path(ends, null, line, w, alpha)
}

private fun Pen.topHat(ink: OwlInk, form: OwlForm) {
    if (OwlGrowth.accessoryFor(form.level) >= 2) {
        // From Lv. 50 the hat makes way for a crown.
        path("M46 22L36-34 70-12 100-44 130-12 164-34 154 22z", GOLD, ink.line, 5f)
        for ((x, y) in listOf(36f to -36f, 100f to -46f, 164f to -36f)) circle(x, y, 7f, TOMATO, ink.line, 4f)
        path("M40 22q60-18 120 0 5 12-6 12-54-14-108 0-11 0-6-12z", TOMATO, ink.line, 5f)
        return
    }
    path("M58 22 70-44h72l2 66z", TOMATO, ink.line, 5f)
    path("M62 2 64-10h79v12z", CREAM)
    path("M36 22q66-20 132 0 4 12-8 12-58-16-116 0-12 0-8-12z", TOMATO, ink.line, 5f)
}

private fun Pen.turban(ink: OwlInk, form: OwlForm) {
    path("M30 46Q24-34 100-38T170 46Q100 10 30 46z", WINE, ink.line, 5f)
    path("M34 30Q90-14 164 24M48 2q50-24 108 34", null, BRASS, 5f, round = false)
    path("M100-38q-4-30 18-40-2 24-8 40z", BRASS)
    circle(100f, 10f, 13f, MINT, BRASS, 5f)
    if (form.stage >= 4) { circle(62f, 18f, 7f, TOMATO, BRASS, 4f); circle(138f, 18f, 7f, TOMATO, BRASS, 4f) }
}

/**
 * The owl's head in a 200 x 190 box. [look] lowers the pupils towards the
 * answers, [grin] fades the toothy smile in and [calm] the closed one.
 */
internal fun Pen.owlHead(form: OwlForm, costume: Costume, look: Float = 0f,
                         grin: Float = if (form.level >= Warden.AFRAID.from) 0f else 1f, calm: Float = 1f - grin) {
    val ink = if (costume == Costume.SALESMAN) SALES_INK else SEER_INK
    fun dress() { if (costume == Costume.SALESMAN) topHat(ink, form) else turban(ink, form) }

    if (form.stage == 0) {
        // An egg that has already decided to sell you something.
        path("M100-4C158-4 186 66 186 110 186 160 150 190 100 190 50 190 14 160 14 110 14 66 42-4 100-4z", SHELL, ink.line, 5f)
        for ((x, y, r) in listOf(Triple(44f, 150f, 6f), Triple(158f, 144f, 8f), Triple(146f, 168f, 4f), Triple(60f, 170f, 4f)))
            circle(x, y, r, GOLD, alpha = 0.6f)
        path("M20 80L38 50 60 62 82 42 102 58 124 42 144 62 164 48 181 82 176 112 158 104 140 120 118 106 100 122 80 106 60 120 40 104 22 112z",
            ink.line, ink.line, 4f)
        eye(66f, 82f, 25f, ink.ring, ink.white, ink.line, 3f, look * 0.6f)
        eye(134f, 82f, 25f, ink.ring, ink.white, ink.line, 3f, look * 0.6f)
        grin(58f, 142f, 136f, 58f, ink.tooth, ink.line, 4f, 7, grin)
        if (calm > 0f) path(if (look > 0f) "M70 154q30-16 60 0" else "M70 144q30 16 60 0", null, ink.line, 5f, calm)
        dress()
        return
    }
    if (form.stage == 1) {
        path("M100 10C158 10 190 56 190 106 190 162 152 188 100 188 48 188 10 162 10 106 10 56 42 10 100 10z", hex("#EDA93A"), ink.line, 5f)
    } else {
        path("M30 62Q18 26 14 4q34 8 54 22 32-9 64 0Q152 12 186 4q-4 22-16 58 16 26 16 56 0 70-86 70T14 118q0-30 16-56z", ink.body, ink.line, 5f)
        if (form.stage >= 3 && form.path == OwlGrowth.PATH_COOL) {
            path("M30 62Q12 14 0-22 44-8 68 26zM170 62Q188 14 200-22 156-8 132 26z", ink.body, ink.line, 5f)
            path("M12-6q18 14 32 36M188-6q-18 14-32 36", null, ink.shade, 7f)
        } else {
            path("M20 12q16 8 28 22M180 12q-16 8-28 22", null, ink.shade, 7f)
        }
    }
    val cute = form.stage >= 3 && form.path == OwlGrowth.PATH_CUTE
    val cool = form.stage >= 3 && form.path == OwlGrowth.PATH_COOL
    val cheek = if (cute) 17f else 12f
    circle(36f, 128f, cheek, ink.cheek); circle(164f, 128f, cheek, ink.cheek)
    eye(64f, 80f, 36f, ink.ring, ink.white, ink.line, 4f, look)
    eye(136f, 80f, 36f, ink.ring, ink.white, ink.line, 4f, look)
    if (cute) path("M30 62l-14-8M28 76l-16-2M170 62l14-8M172 76l16-2", null, ink.line, 5f)
    if (cool || form.level >= Warden.HOSTILE.from) {
        path("M30 40L88 58M170 40L112 58", null, ink.line, 10f)
    } else {
        path("M40 34q16-14 34-4M160 34q-16-14-34-4", null, ink.line, 6f)
    }
    grin(40f, 160f, 126f, 84f, ink.tooth, ink.line, 4f, 9, grin)
    if (grin > 0f && form.stage >= 4) path("M109 149l12-1.600v15l-12 2z", GOLD, ink.line, 2.4f, grin)
    if (calm > 0f) path("M56 154q44-26 88 0", null, ink.line, 5f, calm)
    path("M100 88q15 8 13 24l-13 18-13-18q-2-16 13-24z", ink.beak, ink.line, 4f)
    if (form.stage == 1 && costume == Costume.SALESMAN) {
        // The chick still wears its eggshell.
        path("M34 54Q36-18 100-18T166 54L146 38 128 54 110 38 90 54 72 38 54 54z", SHELL, ink.line, 5f)
        path("M96-18q-10-18-2-30M104-18q4-14 16-20", null, ink.line, 6f)
    } else dress()
    if (cute) {
        path("M150 8l30-20v40zM150 8l-30-20v40z", hex("#F0A7A0"), ink.line, 4f)
        circle(150f, 8f, 8f, TOMATO, ink.line, 4f)
    }
}

/** The salesman's jacket and bow tie, drawn behind and over the chin of a head placed at (42,162) x 1.1. */
internal fun Pen.owlJacket(form: OwlForm) {
    val line = SALES_INK.line
    path("M50 430q-8-96 100-96t100 96z", TOMATO, line, 5f)
    path("M120 340h60l-14 90h-32z", CREAM)
    if (form.stage >= 4) path("M118 338l-30 22 22 12-8 58M182 338l30 22-22 12 8 58", null, GOLD, 6f)
}

internal fun Pen.owlTie(form: OwlForm) {
    val line = SALES_INK.line
    path("M152 366l-38-20v40zM152 366l38-20v40z", if (form.stage >= 4) GOLD else line, line, if (form.stage >= 4) 4f else 0.1f)
    circle(152f, 366f, 9f, if (form.stage >= 4) TOMATO else GOLD)
    if (OwlGrowth.accessoryFor(form.level) >= 1) {
        path("M76 382l10 22 10-22z", line)
        circle(86f, 380f, 13f, GOLD, line, 4f)
        path("M86 372l2.500 5.500 6 .6-4.500 4 1.300 6-5.300-3-5.300 3 1.300-6-4.500-4 6-.6z", SHELL)
    }
}

/** A small portrait of the owl, for the result and the evolution choice. */
internal class OwlPortrait(context: Context, private val form: OwlForm) : ArtStage(context, 390f, grain = 0f) {
    override fun Pen.paint(x: Float, y: Float, w: Float, bottom: Float) {
        at(15f, 80f, 1.6f) { owlHead(form, Costume.SALESMAN) }
    }
}

/** A road-side bottle: how full it is says how far you have come. */
internal fun Pen.bottle(fill: Float, liquid: Int, line: Int, outline: Float, drawLabel: (Pen.() -> Unit)? = null) {
    val glass = "M36 0h28v10h-4v34q0 14 16 26 14 12 14 32v138q0 14-14 14H24q-14 0-14-14V102q0-20 14-32 16-12 16-26V10h-4z"
    path(glass, SHELL)
    if (fill > 0f) clip(glass) {
        val top = 254f - 194f * fill.coerceIn(0f, 1f)
        val wave = android.graphics.Path()
        wave.moveTo(0f, top); wave.rQuadTo(25f, -10f, 50f, 0f); wave.rQuadTo(25f, 10f, 50f, 0f)
        wave.lineTo(100f, 260f); wave.lineTo(0f, 260f); wave.close()
        path(wave, liquid)
    }
    path("M22 110v60", null, hex("#FFFFFF"), 6f, 0.7f)
    path(glass, null, line, outline)
    drawLabel?.invoke(this)
}

/** Heights of the gate's teeth fall off towards the corners of the mouth. */
internal fun toothDrop(i: Int, n: Int): Float = if (n <= 1) 0f else abs(i - (n - 1) / 2f) / ((n - 1) / 2f)
