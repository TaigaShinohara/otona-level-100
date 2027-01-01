package com.taigashinohara.otonalevel100

import android.content.Context
import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.text.TextPaint
import android.text.style.MetricAffectingSpan

/** The four attractions of the park. Each screen belongs to exactly one. */
enum class World { TONIC, FORTUNE, WHEEL, GATE }

/** Tab bar colours: the one fixture that never changes between worlds. */
internal object Park {
    val TEAL = hex("#143F45")
    val MUSTARD = hex("#DDA02F")
    val CREAM = hex("#EBDDB3")
}

/** Colours and type of one world. The canonical values behind docs/ART_DIRECTION.md. */
internal class Look(
    val world: World,
    val bg: Int, val text: Int, val sub: Int, val accent: Int,
    /** Choice buttons: face, text, outline — at rest, right, not quite, and the others. */
    val option: Triple<Int, Int, Int>, val right: Triple<Int, Int, Int>,
    val miss: Triple<Int, Int, Int>, val dim: Triple<Int, Int, Int>,
    val cta: Int, val ctaText: Int, val ctaEdge: Int,
    val track: Int, val fill: Int, val barLine: Int,
    val radius: Int, val ctaRadius: Int, val lineWidth: Int,
    val lightStatusIcons: Boolean,
) {
    /** 入力欄の案内文。欄（option）の上で読める濃さ。 */
    val fieldHint: Int get() = option.second and 0xFFFFFF or (0xB8 shl 24)

    companion object {
        private fun c(a: String, b: String, d: String) = Triple(hex(a), hex(b), hex(d))

        private val tonicDay = Look(World.TONIC, hex("#EBDDB3"), hex("#143F45"), hex("#3A595B"), hex("#A82E18"),
            c("#FFF9E3", "#143F45", "#143F45"), c("#DDA02F", "#143F45", "#143F45"),
            c("#FFF9E3", "#143F45", "#C23B22"), c("#EBDDB3", "#4F6460", "#B9B18E"),
            hex("#C23B22"), hex("#FFF9E3"), hex("#74200F"), hex("#F8F1D6"), hex("#C23B22"), hex("#143F45"),
            12, 12, 3, lightStatusIcons = false)

        private val tonicNight = Look(World.TONIC, hex("#0D272B"), hex("#EBDDB3"), hex("#A9BDAE"), hex("#F2B84B"),
            c("#173C42", "#F3E9C8", "#6E9C94"), c("#DDA02F", "#143F45", "#F3E9C8"),
            c("#173C42", "#F3E9C8", "#EE7A5E"), c("#112F34", "#9DB3A8", "#2B5055"),
            hex("#C23B22"), hex("#FFF9E3"), hex("#74200F"), hex("#08191C"), hex("#DDA02F"), hex("#6E9C94"),
            12, 12, 3, lightStatusIcons = true)

        private val fortune = Look(World.FORTUNE, hex("#1E0C18"), hex("#F0E0B6"), hex("#D9C9A8"), hex("#D3A24A"),
            c("#FFF7DD", "#1E0C18", "#8A6022"), c("#1F5A3C", "#FFF7DD", "#1F5A3C"),
            c("#FFF7DD", "#1E0C18", "#B3242F"), c("#E8D6A8", "#5F493B", "#C9B583"),
            hex("#D3A24A"), hex("#1E0C18"), hex("#7A5418"), hex("#0E1715"), hex("#7FD98A"), hex("#6E4A16"),
            6, 8, 2, lightStatusIcons = true)

        /** Inside a fortune question the text sits on a slip of paper. */
        private val fortunePaper = Look(World.FORTUNE, hex("#F0E0B6"), hex("#1E0C18"), hex("#5F4636"), hex("#8E1F2C"),
            fortune.option, fortune.right, fortune.miss, fortune.dim,
            hex("#8E1F2C"), hex("#FFF7DD"), hex("#4A0E18"), hex("#0E1715"), hex("#7FD98A"), hex("#6E4A16"),
            6, 8, 2, lightStatusIcons = true)

        private val wheel = Look(World.WHEEL, hex("#0C2326"), hex("#F1E8C8"), hex("#B8CDBF"), hex("#E7B04A"),
            c("#F1E8C8", "#0C2326", "#F1E8C8"), c("#E7B04A", "#0C2326", "#FFE9A0"),
            c("#F1E8C8", "#0C2326", "#DA5A3E"), c("#1B3C3E", "#B8CDBF", "#1B3C3E"),
            hex("#E7B04A"), hex("#0C2326"), hex("#E7B04A"), hex("#2C4F4F"), hex("#E7B04A"), hex("#2C4F4F"),
            4, 4, 2, lightStatusIcons = true)

        private val gate = Look(World.GATE, hex("#1C1210"), hex("#F2DFB2"), hex("#C9B48E"), hex("#FFE08A"),
            c("#F2DFB2", "#1C1210", "#F2DFB2"), c("#E0A22E", "#1C1210", "#FFF0B0"),
            c("#F2DFB2", "#1C1210", "#E0513F"), c("#3A2A24", "#C9B48E", "#3A2A24"),
            hex("#E0A22E"), hex("#1C1210"), hex("#8C5D10"), hex("#5A453A"), hex("#FFE08A"), hex("#5A453A"),
            20, 30, 2, lightStatusIcons = true)

        fun of(world: World, dark: Boolean, question: Boolean = false): Look = when (world) {
            World.TONIC -> if (dark) tonicNight else tonicDay
            World.FORTUNE -> if (question) fortunePaper else fortune
            World.WHEEL -> wheel
            World.GATE -> gate
        }

        /** The world a set is played in follows the place it was started from. */
        fun worldForMode(mode: Int): World = when (mode) {
            1, 2 -> World.FORTUNE
            3 -> World.WHEEL
            else -> World.TONIC
        }

        val all: List<Look> get() = listOf(tonicDay, tonicNight, fortune, fortunePaper, wheel, gate)
    }
}

/** Bundled typefaces (SIL OFL, texts in assets/licenses). */
internal class Lettering(context: Context) {
    private val res = context.resources
    // Asking for bold keeps kanji (drawn by the system font) as heavy as the kana.
    private val rounded by lazy { Typeface.create(res.getFont(R.font.tsukimi_rounded_bold), Typeface.BOLD) }
    private val decol by lazy { res.getFont(R.font.kaisei_decol_bold) }
    private val shrikhand by lazy { res.getFont(R.font.shrikhand) }
    private val rye by lazy { res.getFont(R.font.rye) }
    private val limelight by lazy { res.getFont(R.font.limelight) }
    private val chango by lazy { res.getFont(R.font.chango) }

    fun words(world: World): Typeface = if (world == World.TONIC) rounded else decol
    fun numbers(world: World): Typeface = when (world) {
        World.TONIC -> shrikhand
        World.FORTUNE -> rye
        World.WHEEL -> limelight
        World.GATE -> chango
    }
}

/** TypefaceSpan(Typeface) needs API 28; this works from 26. */
internal class FaceSpan(private val face: Typeface, private val scale: Float) : MetricAffectingSpan() {
    override fun updateMeasureState(p: TextPaint) = apply(p)
    override fun updateDrawState(p: TextPaint) = apply(p)
    private fun apply(p: TextPaint) { p.typeface = face; p.textSize *= scale }
}

/** Fairground ticket: a half-circle punched out of each short side. */
internal class TicketDrawable(private val color: Int, private val notch: Float, private val corner: Float) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun draw(canvas: Canvas) {
        val b = bounds
        val shape = Path()
        shape.addRoundRect(b.left.toFloat(), b.top.toFloat(), b.right.toFloat(), b.bottom.toFloat(), corner, corner, Path.Direction.CW)
        val holes = Path()
        holes.addCircle(b.left.toFloat(), b.exactCenterY(), notch, Path.Direction.CW)
        holes.addCircle(b.right.toFloat(), b.exactCenterY(), notch, Path.Direction.CW)
        shape.op(holes, Path.Op.DIFFERENCE)
        p.color = color
        canvas.drawPath(shape, p)
    }
    override fun setAlpha(alpha: Int) { p.alpha = alpha }
    override fun setColorFilter(filter: ColorFilter?) { p.colorFilter = filter }
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
