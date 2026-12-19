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

/**
 * Drawn artwork for v0.5.0 (no image assets): the mascot, confetti, stars and
 * the category / tab icons. Everything is vector shapes painted on Canvas, in
 * the Duolingo-style palette of ART_DIRECTION v2.0.
 */

// Midnight + Gold brand (v0.10.0): GREEN/GREEN_DARK now hold the midnight
// pair (mascot body/wings), ORANGE holds the gold (beak/feet, confetti).
private val GREEN = Color.rgb(0x22, 0x35, 0x5E)
private val GREEN_DARK = Color.rgb(0x18, 0x27, 0x47)
private val OUTLINE = Color.rgb(0x93, 0xA9, 0xD1) // pale steel: mascot silhouette on the midnight card (UX3-11)
private val ORANGE = Color.rgb(0xC9, 0xA8, 0x6A)
private val YELLOW = Color.rgb(0xFF, 0xC8, 0x00)
private val BLUE = Color.rgb(0x1C, 0xB0, 0xF6)
private val PINK = Color.rgb(0xFF, 0x86, 0xD0)
private val PURPLE = Color.rgb(0xA5, 0x60, 0xF5)
private val INK = Color.rgb(0x3C, 0x3C, 0x3C)

private val WOOD = Color.rgb(0x92, 0x6C, 0x42)
private val WOOD_LIGHT = Color.rgb(0xA8, 0x7E, 0x50)
private val WOOD_DARK = Color.rgb(0x69, 0x4A, 0x2A)
private val WOOD_DEEP = Color.rgb(0x4E, 0x36, 0x1E)
private val GHOST = Color.rgb(0xC9, 0xCF, 0xD8)

/**
 * The owl's study bookshelf scene: a 3-shelf wooden bookcase inside the
 * Midnight + Gold home panel. Earned books stack left-to-right as tall
 * hardcover spines in harmonized leather/cloth hues derived from each genre's
 * accent color (completed genres earn a gold-foiled spine), supported by brass
 * bookends. Cozy study props (a warm brass desk lamp on the top-right and a
 * small potted plant when space permits) keep the study inviting even at zero
 * books, while the bottom-right alcove is reserved for the owl with a grounded
 * contact shadow so no earned book is ever hidden behind the mascot.
 */
class ShelfSceneView(
    context: Context,
    private val booksPerGenre: IntArray,
    private val completePerGenre: BooleanArray,
    private val colorsPerGenre: IntArray,
    private val dark: Boolean,
) : View(context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val gold = Color.rgb(0xC9, 0xA8, 0x6A)
    private val goldLight = Color.rgb(0xEC, 0xDA, 0xAC)
    private val goldDark = Color.rgb(0x8A, 0x6B, 0x32)
    private val hsvBuf = FloatArray(3)

    private data class Spine(val genre: Int, val color: Int, val isGold: Boolean, val seed: Int)

    /** Harmonize a vivid genre accent into a rich leather/linen bookbinding tone. */
    private fun bindColor(raw: Int): Int {
        Color.colorToHSV(raw, hsvBuf)
        hsvBuf[1] = min(hsvBuf[1], 0.56f)
        hsvBuf[2] = hsvBuf[2].coerceIn(0.42f, 0.72f)
        return Color.HSVToColor(hsvBuf)
    }

    /** Build the list of spines to display across the 3 shelves. */
    private fun buildSpines(maxCapacity: Int): List<Spine> {
        if (booksPerGenre.isEmpty() || maxCapacity <= 0) return emptyList()
        val totalEarned = booksPerGenre.sum()
        if (totalEarned <= 0) return emptyList()

        val counts = IntArray(booksPerGenre.size)
        if (totalEarned <= maxCapacity) {
            for (g in booksPerGenre.indices) counts[g] = booksPerGenre[g].coerceAtLeast(0)
        } else {
            // Proportional compression: guarantee at least 1 spine for every genre with >= 1 book.
            var assigned = 0
            for (g in booksPerGenre.indices) {
                val b = booksPerGenre[g]
                if (b > 0) {
                    val scaled = max(1, (b * maxCapacity) / totalEarned)
                    counts[g] = scaled
                    assigned += scaled
                }
            }
            // Trim excess from the largest genres if rounding pushed us over capacity.
            while (assigned > maxCapacity) {
                var maxIdx = -1
                var maxVal = 1
                for (g in counts.indices) {
                    if (counts[g] > maxVal) {
                        maxVal = counts[g]
                        maxIdx = g
                    }
                }
                if (maxIdx < 0) break
                counts[maxIdx]--
                assigned--
            }
            // Fill any remaining slots up to maxCapacity from genres with the most earned books.
            while (assigned < maxCapacity) {
                var bestIdx = -1
                var bestRem = -1f
                for (g in counts.indices) {
                    val b = booksPerGenre[g]
                    if (b > 0 && counts[g] < b) {
                        val rem = b.toFloat() / (counts[g] + 1)
                        if (rem > bestRem) {
                            bestRem = rem
                            bestIdx = g
                        }
                    }
                }
                if (bestIdx < 0) break
                counts[bestIdx]++
                assigned++
            }
        }

        val result = ArrayList<Spine>(min(totalEarned, maxCapacity))
        for (g in counts.indices) {
            val c = counts[g]
            if (c <= 0) continue
            val rawColor = if (colorsPerGenre.isNotEmpty()) colorsPerGenre[g % colorsPerGenre.size] else GREEN
            val boundColor = bindColor(rawColor)
            val complete = g < completePerGenre.size && completePerGenre[g]
            for (i in 0 until c) {
                val isGoldBook = complete && i == c - 1
                result.add(Spine(g, if (isGoldBook) gold else boundColor, isGoldBook, g * 37 + i * 17 + 5))
            }
        }
        return result
    }

    private fun drawBookSpine(canvas: Canvas, rect: RectF, spine: Spine, density: Float) {
        val r = min(2.2f * density, rect.width() * 0.22f)
        val w = rect.width()
        val h = rect.height()

        // Drop shadow to the right of the spine so neighbouring books separate cleanly.
        p.style = Paint.Style.FILL
        p.shader = null
        p.color = Color.argb(56, 0, 0, 0)
        canvas.drawRoundRect(
            RectF(rect.left + 1.2f * density, rect.top + 0.8f * density, rect.right + 1.4f * density, rect.bottom),
            r, r, p
        )

        // Main spine body
        p.color = spine.color
        canvas.drawRoundRect(rect, r, r, p)

        // Subtle cylindrical shading: left edge highlight + right edge depth shadow.
        p.color = if (spine.isGold) Color.argb(95, 255, 250, 225) else Color.argb(48, 255, 255, 255)
        canvas.drawRect(
            rect.left + w * 0.10f, rect.top + r * 0.6f,
            rect.left + w * 0.25f, rect.bottom - r * 0.6f, p
        )
        p.color = Color.argb(52, 0, 0, 0)
        canvas.drawRect(
            rect.right - w * 0.18f, rect.top + r * 0.4f,
            rect.right, rect.bottom, p
        )

        // Embossed gold / blind-tooled decorative bands (varied deterministically).
        val trimColor = if (spine.isGold) goldDark else Color.argb(155, 0xE6, 0xCE, 0x94)
        val dimBand = if (spine.isGold) goldLight else Color.argb(65, 0, 0, 0)
        val padX = w * 0.10f
        when (spine.seed % 4) {
            0 -> { // Classic twin bands top & bottom
                p.color = trimColor
                canvas.drawRect(rect.left + padX, rect.top + h * 0.14f, rect.right - padX, rect.top + h * 0.19f, p)
                canvas.drawRect(rect.left + padX, rect.top + h * 0.23f, rect.right - padX, rect.top + h * 0.26f, p)
                canvas.drawRect(rect.left + padX, rect.bottom - h * 0.20f, rect.right - padX, rect.bottom - h * 0.15f, p)
            }
            1 -> { // Wide top label plate + bottom rule
                p.color = dimBand
                canvas.drawRect(rect.left + padX, rect.top + h * 0.16f, rect.right - padX, rect.top + h * 0.34f, p)
                p.color = trimColor
                canvas.drawRect(rect.left + padX, rect.top + h * 0.16f, rect.right - padX, rect.top + h * 0.19f, p)
                canvas.drawRect(rect.left + padX, rect.top + h * 0.31f, rect.right - padX, rect.top + h * 0.34f, p)
            }
            2 -> { // Raised-cord ribs
                p.color = trimColor
                for (f in floatArrayOf(0.15f, 0.23f, 0.77f, 0.85f)) {
                    canvas.drawRect(rect.left + padX, rect.top + h * f, rect.right - padX, rect.top + h * (f + 0.035f), p)
                }
            }
            else -> { // Minimal spine with central emblem dot
                p.color = trimColor
                canvas.drawRect(rect.left + padX, rect.top + h * 0.12f, rect.right - padX, rect.top + h * 0.16f, p)
                canvas.drawCircle(rect.centerX(), rect.top + h * 0.44f, min(w * 0.20f, 2.2f * density), p)
                canvas.drawRect(rect.left + padX, rect.bottom - h * 0.16f, rect.right - padX, rect.bottom - h * 0.12f, p)
            }
        }

        // Bottom shelf-contact occlusion
        p.color = Color.argb(46, 0, 0, 0)
        canvas.drawRect(rect.left, rect.bottom - h * 0.10f, rect.right, rect.bottom, p)
    }

    /** Small brass L-shaped bookend supporting the end of a partial row of books. */
    private fun drawBookend(canvas: Canvas, x: Float, boardTop: Float, density: Float) {
        p.style = Paint.Style.FILL
        p.shader = null
        val uprightW = 2.6f * density
        val uprightH = 18f * density
        val footW = 8.5f * density
        val footH = 2.4f * density
        p.color = goldDark
        canvas.drawRoundRect(RectF(x, boardTop - uprightH, x + uprightW, boardTop), 1f * density, 1f * density, p)
        canvas.drawRoundRect(RectF(x, boardTop - footH, x + footW, boardTop), 1f * density, 1f * density, p)
        p.color = gold
        canvas.drawRect(x + 0.5f * density, boardTop - uprightH + 1f * density, x + uprightW - 0.6f * density, boardTop - footH, p)
        p.color = goldLight
        canvas.drawCircle(x + uprightW * 0.5f, boardTop - uprightH + 3.5f * density, 1.0f * density, p)
    }

    /** Cozy brass study lamp on the top-right shelf casting a warm amber glow. */
    private fun drawStudyLamp(canvas: Canvas, cx: Float, boardTop: Float, density: Float) {
        val glowR = 34f * density
        val glowCy = boardTop - 22f * density
        p.style = Paint.Style.FILL
        p.shader = RadialGradient(
            cx, glowCy, glowR,
            intArrayOf(Color.argb(82, 0xFF, 0xD2, 0x7A), Color.argb(28, 0xFF, 0xB8, 0x4D), Color.argb(0, 0xFF, 0xB8, 0x4D)),
            floatArrayOf(0f, 0.52f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, glowCy, glowR, p)
        p.shader = null

        // Ground shadow
        p.color = Color.argb(65, 0, 0, 0)
        canvas.drawOval(RectF(cx - 9f * density, boardTop - 1.5f * density, cx + 9f * density, boardTop + 1.5f * density), p)

        // Brass base + stem
        p.color = goldDark
        canvas.drawRoundRect(RectF(cx - 8f * density, boardTop - 3.5f * density, cx + 8f * density, boardTop), 2f * density, 2f * density, p)
        p.color = gold
        canvas.drawRect(cx - 1.4f * density, boardTop - 21f * density, cx + 1.4f * density, boardTop - 3.5f * density, p)

        // Warm glowing bulb peek under shade
        p.color = Color.rgb(0xFF, 0xE8, 0xA8)
        canvas.drawOval(RectF(cx - 5f * density, boardTop - 22f * density, cx + 5f * density, boardTop - 17.5f * density), p)

        // Tapered lampshade (warm brass tone)
        val shade = Path().apply {
            moveTo(cx - 6.5f * density, boardTop - 31f * density)
            lineTo(cx + 6.5f * density, boardTop - 31f * density)
            lineTo(cx + 11f * density, boardTop - 20f * density)
            lineTo(cx - 11f * density, boardTop - 20f * density)
            close()
        }
        p.color = gold
        canvas.drawPath(shade, p)
        // Shade top highlight & bottom trim
        p.color = goldLight
        canvas.drawRect(cx - 6.5f * density, boardTop - 31.5f * density, cx + 6.5f * density, boardTop - 29.8f * density, p)
        p.color = goldDark
        canvas.drawRect(cx - 11f * density, boardTop - 21.4f * density, cx + 11f * density, boardTop - 19.8f * density, p)
    }

    /** Small potted plant sitting quietly on the middle shelf when room permits. */
    private fun drawPottedPlant(canvas: Canvas, cx: Float, boardTop: Float, density: Float) {
        p.style = Paint.Style.FILL
        p.shader = null
        // Contact shadow
        p.color = Color.argb(60, 0, 0, 0)
        canvas.drawOval(RectF(cx - 8f * density, boardTop - 1.2f * density, cx + 8f * density, boardTop + 1.4f * density), p)

        // Leaves (sage green)
        p.color = Color.rgb(0x4E, 0x8C, 0x62)
        canvas.save()
        canvas.rotate(-24f, cx - 1f * density, boardTop - 13f * density)
        canvas.drawOval(RectF(cx - 6f * density, boardTop - 24f * density, cx + 1f * density, boardTop - 11f * density), p)
        canvas.restore()

        canvas.save()
        canvas.rotate(24f, cx + 1f * density, boardTop - 13f * density)
        canvas.drawOval(RectF(cx - 1f * density, boardTop - 24f * density, cx + 6f * density, boardTop - 11f * density), p)
        canvas.restore()

        p.color = Color.rgb(0x64, 0xA8, 0x76)
        canvas.drawOval(RectF(cx - 3.2f * density, boardTop - 27f * density, cx + 3.2f * density, boardTop - 12f * density), p)

        // Terracotta pot
        val pot = Path().apply {
            moveTo(cx - 6.8f * density, boardTop - 12f * density)
            lineTo(cx + 6.8f * density, boardTop - 12f * density)
            lineTo(cx + 5.0f * density, boardTop)
            lineTo(cx - 5.0f * density, boardTop)
            close()
        }
        p.color = Color.rgb(0xB8, 0x6B, 0x4B)
        canvas.drawPath(pot, p)
        p.color = Color.rgb(0xCE, 0x7E, 0x5B)
        canvas.drawRoundRect(RectF(cx - 7.6f * density, boardTop - 14f * density, cx + 7.6f * density, boardTop - 11f * density), 1.5f * density, 1.5f * density, p)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val density = resources.displayMetrics.density

        val postW = 7.5f * density
        val corniceH = 9f * density
        val plinthH = 7f * density
        val innerL = postW
        val innerR = w - postW
        val innerW = (innerR - innerL).coerceAtLeast(1f)
        val innerTop = corniceH
        val innerBottom = h - plinthH
        val innerH = (innerBottom - innerTop).coerceAtLeast(1f)

        val shelfCount = 3
        val rowH = innerH / shelfCount
        val boardT = 6f * density

        // 1. Recessed bookcase backplate (deep midnight study wood)
        p.style = Paint.Style.FILL
        p.shader = LinearGradient(
            0f, innerTop, 0f, innerBottom,
            if (dark) Color.rgb(0x0E, 0x18, 0x2C) else Color.rgb(0x14, 0x22, 0x3D),
            if (dark) Color.rgb(0x09, 0x10, 0x1F) else Color.rgb(0x0F, 0x1A, 0x30),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(innerL, innerTop, innerR, innerBottom, p)
        p.shader = null

        // Subtle vertical back-panel wood plank seams
        val plankCount = 5
        val plankW = innerW / plankCount
        for (i in 1 until plankCount) {
            val px = innerL + plankW * i
            p.color = Color.argb(38, 0, 0, 0)
            canvas.drawRect(px, innerTop, px + 1f * density, innerBottom, p)
            p.color = Color.argb(12, 255, 255, 255)
            canvas.drawRect(px + 1f * density, innerTop, px + 1.8f * density, innerBottom, p)
        }

        // 2. Plan shelf widths & reserves (top-right lamp, bottom-right owl alcove)
        val sidePad = 6f * density
        val lampReserve = 32f * density
        val owlReserve = 82f * density
        val shelfUsable = floatArrayOf(
            (innerW - sidePad * 2f - lampReserve).coerceAtLeast(0f),
            (innerW - sidePad * 2f).coerceAtLeast(0f),
            (innerW - sidePad * 2f - owlReserve).coerceAtLeast(0f)
        )
        val avgSlotW = 10.9f * density
        val shelfCaps = IntArray(shelfCount) { s -> (shelfUsable[s] / avgSlotW).toInt().coerceAtLeast(0) }
        val totalCap = shelfCaps.sum()
        val spines = buildSpines(totalCap)

        // 3. Draw each shelf cavity: inner shadow, ambient props, books, and bevelled board
        var spineCursor = 0
        for (s in 0 until shelfCount) {
            val rowTop = innerTop + rowH * s
            val rowBottom = innerTop + rowH * (s + 1)
            val boardTop = rowBottom - boardT
            val bookMaxH = (boardTop - rowTop - 7f * density).coerceAtLeast(8f * density)

            // Recessed top shadow inside each shelf cavity
            p.shader = LinearGradient(
                0f, rowTop, 0f, rowTop + 9f * density,
                Color.argb(95, 0, 0, 0), Color.argb(0, 0, 0, 0),
                Shader.TileMode.CLAMP
            )
            canvas.drawRect(innerL, rowTop, innerR, rowTop + 9f * density, p)
            p.shader = null

            // Ambient warm glow behind the owl in the bottom-right alcove
            if (s == 2) {
                val owlCx = w - 14f * density - 31f * density
                val glowCy = boardTop - 26f * density
                p.shader = RadialGradient(
                    owlCx, glowCy, 38f * density,
                    intArrayOf(Color.argb(46, 0xC9, 0xA8, 0x6A), Color.argb(0, 0xC9, 0xA8, 0x6A)),
                    null, Shader.TileMode.CLAMP
                )
                canvas.drawCircle(owlCx, glowCy, 38f * density, p)
                p.shader = null
            }

            // Top-right brass study lamp on shelf 0
            if (s == 0 && innerW > lampReserve + 20f * density) {
                drawStudyLamp(canvas, innerR - lampReserve * 0.52f, boardTop, density)
            }

            // Lay out spines left-to-right on this shelf
            val maxX = innerL + sidePad + shelfUsable[s]
            var curX = innerL + sidePad
            var placedOnShelf = 0
            val shelfLimit = shelfCaps[s]
            while (spineCursor < spines.size && placedOnShelf < shelfLimit) {
                val sp = spines[spineCursor]
                val varW = ((sp.seed * 13) % 10) / 10f
                val varH = ((sp.seed * 29) % 10) / 10f
                val bookW = (8.8f + 3.2f * varW) * density
                val bookH = bookMaxH * (0.76f + 0.24f * varH)
                val gap = 1.2f * density
                if (curX + bookW > maxX + 1f * density) break

                val isLastOverall = spineCursor == spines.size - 1
                val leanOffset = bookH * 0.155f
                val spaceAfterLean = maxX - (curX + leanOffset + bookW)

                if (isLastOverall && placedOnShelf >= 1 && spaceAfterLean >= 14f * density) {
                    // Place the trailing book so its top-left rests cleanly against the previous
                    // upright spine with zero overlap, and its base is held by the brass bookend.
                    val leanLeft = curX + leanOffset
                    val rect = RectF(leanLeft, boardTop - bookH, leanLeft + bookW, boardTop + 0.8f * density)
                    canvas.save()
                    canvas.rotate(-9f, rect.left, boardTop)
                    drawBookSpine(canvas, rect, sp, density)
                    canvas.restore()
                    curX = rect.right + 1.0f * density
                } else {
                    val rect = RectF(curX, boardTop - bookH, curX + bookW, boardTop + 0.8f * density)
                    drawBookSpine(canvas, rect, sp, density)
                    curX += bookW + gap
                }
                spineCursor++
                placedOnShelf++
            }

            // Add a brass bookend only on genuinely partial shelves with breathing room
            if (placedOnShelf > 0 && curX + 16f * density <= maxX) {
                drawBookend(canvas, curX + 0.5f * density, boardTop, density)
            }

            // Potted plant on the middle shelf right corner when books haven't reached it
            if (s == 1 && curX + 30f * density <= innerR - sidePad) {
                drawPottedPlant(canvas, innerR - sidePad - 13f * density, boardTop, density)
            }

            // Wooden shelf board (cast shadow, bevelled body, top catchlight, bottom lip)
            p.shader = null
            p.color = Color.argb(85, 0, 0, 0)
            canvas.drawRect(innerL, rowBottom - 0.5f * density, innerR, rowBottom + 3.5f * density, p)

            p.shader = LinearGradient(
                0f, boardTop, 0f, rowBottom,
                WOOD_LIGHT, WOOD_DARK, Shader.TileMode.CLAMP
            )
            canvas.drawRect(innerL - 1f, boardTop, innerR + 1f, rowBottom, p)
            p.shader = null

            p.color = Color.argb(74, 255, 240, 214)
            canvas.drawRect(innerL, boardTop, innerR, boardTop + 1.3f * density, p)
            p.color = WOOD_DEEP
            canvas.drawRect(innerL, rowBottom - 1.5f * density, innerR, rowBottom, p)

            // Grounded contact shadow directly on the bottom wood shelf under the owl
            if (s == 2) {
                val owlCx = w - 14f * density - 31f * density
                p.color = Color.argb(95, 0, 0, 0)
                canvas.drawOval(
                    RectF(owlCx - 20f * density, boardTop - 1.6f * density, owlCx + 20f * density, boardTop + 2.0f * density),
                    p
                )
            }
        }

        // 4. Outer bookcase frame: side posts, bottom plinth, and top cornice
        p.shader = null
        // Side posts
        p.color = WOOD_DARK
        canvas.drawRect(0f, corniceH, postW, h, p)
        canvas.drawRect(w - postW, corniceH, w, h, p)
        p.color = WOOD
        canvas.drawRect(1.2f * density, corniceH, postW - 1.8f * density, h, p)
        canvas.drawRect(w - postW + 1.8f * density, corniceH, w - 1.2f * density, h, p)
        p.color = Color.argb(52, 255, 240, 214)
        canvas.drawRect(postW - 1.2f * density, corniceH, postW, h - plinthH, p)
        canvas.drawRect(w - postW, corniceH, w - postW + 1.2f * density, h - plinthH, p)

        // Bottom plinth
        p.color = WOOD_DEEP
        canvas.drawRect(0f, innerBottom, w, h, p)
        p.color = Color.argb(38, 255, 240, 214)
        canvas.drawRect(postW, innerBottom, w - postW, innerBottom + 1f * density, p)

        // Top cornice (crown molding)
        p.color = WOOD
        canvas.drawRoundRect(RectF(0f, 0f, w, corniceH), 2.5f * density, 2.5f * density, p)
        p.color = Color.argb(72, 255, 242, 218)
        canvas.drawRect(1f * density, 0.8f * density, w - 1f * density, 2.2f * density, p)
        p.color = WOOD_DEEP
        canvas.drawRect(0f, corniceH - 2.2f * density, w, corniceH, p)
    }
}

/**
 * The mascot owl (v0.14.0: grows with the level — OwlGrowth). stage 0 is
 * the egg, 1 the chick, 2 the young owl, 3-4 the branch forms: cute
 * (rounder, ribbon, cheeks, flower) or cool (tall tufts, stern brows, gold
 * scarf, emblem), with the plain adult as the undecided form.
 */
class MascotView(context: Context, private val stage: Int = 2, private val path: Int = 0, private val level: Int = 0) : View(context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun drawEgg(canvas: Canvas, w: Float, h: Float) {
        val cx = w / 2f
        val u = min(w, h)
        val eggR = u * 0.30f
        val eggCy = h * 0.56f
        // Egg first, nest strokes layered over its base.
        p.color = Color.rgb(0xFF, 0xF8, 0xEC)
        canvas.drawOval(RectF(cx - eggR * 0.82f, eggCy - eggR, cx + eggR * 0.82f, eggCy + eggR * 0.9f), p)
        p.style = Paint.Style.STROKE
        p.strokeWidth = u * 0.02f
        p.color = Color.rgb(0xCB, 0xB8, 0x96)
        canvas.drawOval(RectF(cx - eggR * 0.82f, eggCy - eggR, cx + eggR * 0.82f, eggCy + eggR * 0.9f), p)
        val crack = Path()
        crack.moveTo(cx - eggR * 0.30f, eggCy - eggR * 0.52f)
        crack.lineTo(cx - eggR * 0.10f, eggCy - eggR * 0.38f)
        crack.lineTo(cx + eggR * 0.08f, eggCy - eggR * 0.54f)
        crack.lineTo(cx + eggR * 0.28f, eggCy - eggR * 0.40f)
        canvas.drawPath(crack, p)
        p.strokeCap = Paint.Cap.ROUND
        for (i in 0 until 3) {
            p.color = if (i % 2 == 0) WOOD else WOOD_DARK
            p.strokeWidth = u * 0.05f
            val yy = eggCy + eggR * (0.52f + i * 0.17f)
            canvas.drawLine(cx - eggR * 1.28f, yy, cx + eggR * 1.28f, yy - u * 0.02f, p)
        }
        p.style = Paint.Style.FILL
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val cx = w / 2f
        if (stage <= 0) { drawEgg(canvas, w, h); return }
        val stageScale = when { stage == 1 -> 0.66f; stage == 2 -> 0.9f; else -> 1f }
        val bodyR = min(w, h) * 0.40f * stageScale
        val bodyCy = if (stage == 1) h * 0.60f else h * 0.54f

        // Cool path (stage 3+): extra tall, sharp tufts behind the usual ones.
        if (path == OwlGrowth.PATH_COOL && stage >= 3) {
            p.color = GREEN_DARK
            val spike = Path()
            spike.moveTo(cx - bodyR * 0.86f, bodyCy - bodyR * 0.55f)
            spike.lineTo(cx - bodyR * 0.60f, bodyCy - bodyR * 1.12f)
            spike.lineTo(cx - bodyR * 0.34f, bodyCy - bodyR * 0.52f)
            spike.close()
            canvas.drawPath(spike, p)
            val spike2 = Path()
            spike2.moveTo(cx + bodyR * 0.86f, bodyCy - bodyR * 0.55f)
            spike2.lineTo(cx + bodyR * 0.60f, bodyCy - bodyR * 1.12f)
            spike2.lineTo(cx + bodyR * 0.34f, bodyCy - bodyR * 0.52f)
            spike2.close()
            canvas.drawPath(spike2, p)
        }

        // Ear tufts
        p.color = GREEN_DARK
        val tuft = Path()
        tuft.moveTo(cx - bodyR * 0.78f, bodyCy - bodyR * 0.62f)
        tuft.lineTo(cx - bodyR * 0.42f, bodyCy - bodyR * 0.78f)
        tuft.lineTo(cx - bodyR * 0.55f, bodyCy - bodyR * 0.30f)
        tuft.close()
        canvas.drawPath(tuft, p)
        val tuft2 = Path()
        tuft2.moveTo(cx + bodyR * 0.78f, bodyCy - bodyR * 0.62f)
        tuft2.lineTo(cx + bodyR * 0.42f, bodyCy - bodyR * 0.78f)
        tuft2.lineTo(cx + bodyR * 0.55f, bodyCy - bodyR * 0.30f)
        tuft2.close()
        canvas.drawPath(tuft2, p)

        // Wings
        p.color = GREEN_DARK
        canvas.drawOval(RectF(cx - bodyR * 1.08f, bodyCy - bodyR * 0.05f, cx - bodyR * 0.62f, bodyCy + bodyR * 0.72f), p)
        canvas.drawOval(RectF(cx + bodyR * 0.62f, bodyCy - bodyR * 0.05f, cx + bodyR * 1.08f, bodyCy + bodyR * 0.72f), p)

        // Body
        p.color = GREEN
        canvas.drawCircle(cx, bodyCy, bodyR, p)
        // Silhouette outline (UX3-11): the body shares the header card's
        // midnight, so without this ring only the belly and eyes would read.
        p.style = Paint.Style.STROKE
        p.strokeWidth = bodyR * 0.09f
        p.color = OUTLINE
        canvas.drawCircle(cx, bodyCy, bodyR - p.strokeWidth / 2f, p)
        p.style = Paint.Style.FILL
        // Belly
        p.color = Color.rgb(0xF5, 0xED, 0xD8)
        canvas.drawOval(RectF(cx - bodyR * 0.52f, bodyCy + bodyR * 0.18f, cx + bodyR * 0.52f, bodyCy + bodyR * 0.98f), p)

        // Eyes (bigger for the chick and the cute path)
        val eyeY = bodyCy - bodyR * 0.22f
        val eyeDx = bodyR * 0.38f
        val eyeR = bodyR * 0.30f * if (stage == 1 || path == OwlGrowth.PATH_CUTE) 1.18f else 1f
        p.color = Color.WHITE
        canvas.drawCircle(cx - eyeDx, eyeY, eyeR, p)
        canvas.drawCircle(cx + eyeDx, eyeY, eyeR, p)
        p.color = INK
        canvas.drawCircle(cx - eyeDx, eyeY + eyeR * 0.08f, eyeR * 0.52f, p)
        canvas.drawCircle(cx + eyeDx, eyeY + eyeR * 0.08f, eyeR * 0.52f, p)
        p.color = Color.WHITE
        canvas.drawCircle(cx - eyeDx - eyeR * 0.16f, eyeY - eyeR * 0.10f, eyeR * 0.16f, p)
        canvas.drawCircle(cx + eyeDx - eyeR * 0.16f, eyeY - eyeR * 0.10f, eyeR * 0.16f, p)

        // Beak
        p.color = ORANGE
        val beak = Path()
        beak.moveTo(cx - bodyR * 0.16f, bodyCy + bodyR * 0.10f)
        beak.lineTo(cx + bodyR * 0.16f, bodyCy + bodyR * 0.10f)
        beak.lineTo(cx, bodyCy + bodyR * 0.34f)
        beak.close()
        canvas.drawPath(beak, p)

        // Feet
        p.color = ORANGE
        canvas.drawOval(RectF(cx - bodyR * 0.48f, bodyCy + bodyR * 0.94f, cx - bodyR * 0.12f, bodyCy + bodyR * 1.10f), p)
        canvas.drawOval(RectF(cx + bodyR * 0.12f, bodyCy + bodyR * 0.94f, cx + bodyR * 0.48f, bodyCy + bodyR * 1.10f), p)

        // Chick: a two-leaf sprout on the head.
        if (stage == 1) {
            p.color = Color.rgb(0x58, 0xA8, 0x5A)
            canvas.drawOval(RectF(cx - bodyR * 0.30f, bodyCy - bodyR * 1.22f, cx - bodyR * 0.02f, bodyCy - bodyR * 0.98f), p)
            canvas.drawOval(RectF(cx + bodyR * 0.02f, bodyCy - bodyR * 1.22f, cx + bodyR * 0.30f, bodyCy - bodyR * 0.98f), p)
        }

        // Cute path (stage 3+): pink cheeks and a ribbon; final form adds a
        // flower and sparkles.
        if (path == OwlGrowth.PATH_CUTE && stage >= 3) {
            p.color = Color.argb(150, 0xFF, 0x86, 0xD0)
            canvas.drawCircle(cx - bodyR * 0.68f, eyeY + bodyR * 0.36f, bodyR * 0.16f, p)
            canvas.drawCircle(cx + bodyR * 0.68f, eyeY + bodyR * 0.36f, bodyR * 0.16f, p)
            val rx = cx + bodyR * 0.52f
            val ry = bodyCy - bodyR * 0.94f
            p.color = PINK
            val wing1 = Path()
            wing1.moveTo(rx, ry); wing1.lineTo(rx - bodyR * 0.30f, ry - bodyR * 0.16f); wing1.lineTo(rx - bodyR * 0.30f, ry + bodyR * 0.16f); wing1.close()
            canvas.drawPath(wing1, p)
            val wing2 = Path()
            wing2.moveTo(rx, ry); wing2.lineTo(rx + bodyR * 0.30f, ry - bodyR * 0.16f); wing2.lineTo(rx + bodyR * 0.30f, ry + bodyR * 0.16f); wing2.close()
            canvas.drawPath(wing2, p)
            p.color = Color.rgb(0xE0, 0x5B, 0xA8)
            canvas.drawCircle(rx, ry, bodyR * 0.10f, p)
            if (stage >= 4) {
                val fx = cx - bodyR * 0.55f
                val fy = bodyCy - bodyR * 0.97f
                p.color = PURPLE
                for (k in 0 until 5) {
                    val a = Math.toRadians(-90.0 + k * 72.0)
                    canvas.drawCircle(fx + (bodyR * 0.14f * cos(a)).toFloat(), fy + (bodyR * 0.14f * sin(a)).toFloat(), bodyR * 0.10f, p)
                }
                p.color = ORANGE
                canvas.drawCircle(fx, fy, bodyR * 0.09f, p)
                p.color = ORANGE
                for (sx in floatArrayOf(cx - bodyR * 1.22f, cx + bodyR * 1.22f)) {
                    val spark = Path()
                    val sy = bodyCy - bodyR * 0.10f
                    val sr = bodyR * 0.13f
                    spark.moveTo(sx, sy - sr); spark.lineTo(sx + sr * 0.3f, sy - sr * 0.3f); spark.lineTo(sx + sr, sy)
                    spark.lineTo(sx + sr * 0.3f, sy + sr * 0.3f); spark.lineTo(sx, sy + sr); spark.lineTo(sx - sr * 0.3f, sy + sr * 0.3f)
                    spark.lineTo(sx - sr, sy); spark.lineTo(sx - sr * 0.3f, sy - sr * 0.3f); spark.close()
                    canvas.drawPath(spark, p)
                }
            }
        }

        // Cool path (stage 3+): stern brows and a gold scarf following the
        // body's curve; the final form adds a gold emblem on the belly.
        if (path == OwlGrowth.PATH_COOL && stage >= 3) {
            p.color = INK
            p.style = Paint.Style.STROKE
            p.strokeCap = Paint.Cap.ROUND
            p.strokeWidth = bodyR * 0.09f
            canvas.drawLine(cx - eyeDx - eyeR * 0.85f, eyeY - eyeR * 1.05f, cx - eyeDx + eyeR * 0.75f, eyeY - eyeR * 0.62f, p)
            canvas.drawLine(cx + eyeDx + eyeR * 0.85f, eyeY - eyeR * 1.05f, cx + eyeDx - eyeR * 0.75f, eyeY - eyeR * 0.62f, p)
            p.color = ORANGE
            p.strokeWidth = bodyR * 0.20f
            canvas.drawArc(RectF(cx - bodyR, bodyCy - bodyR, cx + bodyR, bodyCy + bodyR), 35f, 110f, false, p)
            p.style = Paint.Style.FILL
            p.color = ORANGE
            canvas.drawCircle(cx + bodyR * 0.66f, bodyCy + bodyR * 0.80f, bodyR * 0.13f, p)
            if (stage >= 4) {
                p.color = ORANGE
                canvas.drawCircle(cx, bodyCy + bodyR * 0.52f, bodyR * 0.21f, p)
                p.color = Color.WHITE
                val star = Path()
                val scx = cx; val scy = bodyCy + bodyR * 0.52f; val sr2 = bodyR * 0.13f
                for (i in 0 until 10) {
                    val rad = if (i % 2 == 0) sr2 else sr2 * 0.45f
                    val ang = Math.toRadians(-90.0 + i * 36.0)
                    val x = scx + (rad * cos(ang)).toFloat()
                    val y = scy + (rad * sin(ang)).toFloat()
                    if (i == 0) star.moveTo(x, y) else star.lineTo(x, y)
                }
                star.close()
                canvas.drawPath(star, p)
            }
        }

        // Milestone accessories (v0.18.0, design review 案5): a gold badge
        // from Lv.40 and a small crown from Lv.50, on every path — small
        // rewards inside the long Lv.30 -> 60 stretch.
        val accessory = OwlGrowth.accessoryFor(level)
        if (accessory >= 1 && stage >= 3) {
            // Gold badge with a white star, low on the belly, offset so the
            // cool final form's centre emblem keeps its place.
            val bx = cx - bodyR * 0.30f
            val by = bodyCy + bodyR * 0.55f
            p.color = Color.rgb(0xC9, 0xA8, 0x6A)
            canvas.drawCircle(bx, by, bodyR * 0.13f, p)
            p.color = Color.WHITE
            val bStar = Path()
            val bR = bodyR * 0.08f
            for (i in 0 until 10) {
                val rad = if (i % 2 == 0) bR else bR * 0.45f
                val ang = Math.toRadians(-90.0 + i * 36.0)
                val x = bx + (rad * cos(ang)).toFloat()
                val y = by + (rad * sin(ang)).toFloat()
                if (i == 0) bStar.moveTo(x, y) else bStar.lineTo(x, y)
            }
            bStar.close()
            canvas.drawPath(bStar, p)
        }
        if (accessory >= 2 && stage >= 3) {
            // Small gold crown between the ear tufts.
            val cw = bodyR * 0.34f
            val cyTop = bodyCy - bodyR * 1.06f
            val cyBase = bodyCy - bodyR * 0.86f
            p.color = Color.rgb(0xC9, 0xA8, 0x6A)
            val crown = Path()
            crown.moveTo(cx - cw, cyBase)
            crown.lineTo(cx - cw, cyTop + bodyR * 0.10f)
            crown.lineTo(cx - cw * 0.5f, cyTop + bodyR * 0.02f)
            crown.lineTo(cx, cyTop + bodyR * 0.12f)
            crown.lineTo(cx + cw * 0.5f, cyTop + bodyR * 0.02f)
            crown.lineTo(cx + cw, cyTop + bodyR * 0.10f)
            crown.lineTo(cx + cw, cyBase)
            crown.close()
            canvas.drawPath(crown, p)
        }
    }
}

/** A single star, filled or empty (track colour). */
class StarView(context: Context, private val filledColor: Int, private val filled: Boolean) : View(context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val r = min(width, height) / 2f * 0.92f
        val path = Path()
        for (i in 0 until 10) {
            val rad = if (i % 2 == 0) r else r * 0.45f
            val ang = Math.toRadians(-90.0 + i * 36.0)
            val x = cx + (rad * cos(ang)).toFloat()
            val y = cy + (rad * sin(ang)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        p.color = filledColor
        canvas.drawPath(path, p)
    }
}

/** Scattered celebration confetti (seeded, so a redraw looks the same). */
class ConfettiView(context: Context, seed: Int, count: Int = 42) : View(context) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rnd = Random(seed)
    private val colors = intArrayOf(GREEN, YELLOW, BLUE, PINK, PURPLE, ORANGE)
    private data class Piece(val fx: Float, val fy: Float, val size: Float, val rot: Float, val color: Int, val shape: Int)
    private val pieces = List(count) {
        Piece(rnd.nextFloat(), rnd.nextFloat(), 0.5f + rnd.nextFloat(), rnd.nextFloat() * 360f,
            colors[it % colors.size], it % 3)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val unit = min(width, height) / 9f
        for (pc in pieces) {
            val x = pc.fx * width
            val y = pc.fy * height
            val s = unit * pc.size
            p.color = pc.color
            canvas.save()
            canvas.translate(x, y)
            canvas.rotate(pc.rot)
            when (pc.shape) {
                0 -> canvas.drawRect(-s / 2, -s / 4, s / 2, s / 4, p)
                1 -> canvas.drawCircle(0f, 0f, s / 3, p)
                else -> {
                    val tri = Path()
                    tri.moveTo(0f, -s / 2); tri.lineTo(s / 2, s / 2); tri.lineTo(-s / 2, s / 2); tri.close()
                    canvas.drawPath(tri, p)
                }
            }
            canvas.restore()
        }
    }
}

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

/** White pictogram drawn over a category colour circle. kind = category index. */
class CategoryIconDrawable(private val kind: Int, private val accent: Int) : Drawable() {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun draw(canvas: Canvas) {
        val b = bounds
        val cx = b.exactCenterX()
        val cy = b.exactCenterY()
        val u = min(b.width(), b.height()) / 100f // unit: 100 = full size
        p.color = Color.WHITE
        p.style = Paint.Style.FILL
        when (kind) {
            0 -> { // 敬語: speech bubble with dots
                val rect = RectF(cx - 34 * u, cy - 26 * u, cx + 34 * u, cy + 16 * u)
                canvas.drawRoundRect(rect, 14 * u, 14 * u, p)
                val tail = Path()
                tail.moveTo(cx - 14 * u, cy + 14 * u)
                tail.lineTo(cx - 4 * u, cy + 32 * u)
                tail.lineTo(cx + 8 * u, cy + 14 * u)
                tail.close()
                canvas.drawPath(tail, p)
                p.color = accent
                for (dx in listOf(-18f, 0f, 18f)) canvas.drawCircle(cx + dx * u, cy - 5 * u, 5.5f * u, p)
            }
            1 -> { // マナー: heart
                val heart = Path()
                heart.moveTo(cx, cy + 30 * u)
                heart.cubicTo(cx - 52 * u, cy + 2 * u, cx - 30 * u, cy - 34 * u, cx, cy - 14 * u)
                heart.cubicTo(cx + 30 * u, cy - 34 * u, cx + 52 * u, cy + 2 * u, cx, cy + 30 * u)
                canvas.drawPath(heart, p)
            }
            2 -> { // 漢字: the glyph 文 in white
                p.textAlign = Paint.Align.CENTER
                p.typeface = Typeface.DEFAULT_BOLD
                p.textSize = 62 * u
                val fm = p.fontMetrics
                canvas.drawText("文", cx, cy - (fm.ascent + fm.descent) / 2, p)
            }
            3 -> { // 標識: warning triangle with "!"
                val tri = Path()
                tri.moveTo(cx, cy - 34 * u)
                tri.lineTo(cx + 36 * u, cy + 28 * u)
                tri.lineTo(cx - 36 * u, cy + 28 * u)
                tri.close()
                canvas.drawPath(tri, p)
                p.color = accent
                canvas.drawRect(cx - 3.5f * u, cy - 8 * u, cx + 3.5f * u, cy + 12 * u, p)
                canvas.drawCircle(cx, cy + 20 * u, 4 * u, p)
            }
            4 -> { // 社会: yen coin
                canvas.drawCircle(cx, cy, 32 * u, p)
                p.color = accent
                p.textAlign = Paint.Align.CENTER
                p.typeface = Typeface.DEFAULT_BOLD
                p.textSize = 56 * u
                val fm = p.fontMetrics
                canvas.drawText("¥", cx, cy - (fm.ascent + fm.descent) / 2, p)
            }
            5 -> { // デジタル: smartphone
                canvas.drawRoundRect(RectF(cx - 20 * u, cy - 34 * u, cx + 20 * u, cy + 34 * u), 7 * u, 7 * u, p)
                p.color = accent
                canvas.drawRect(cx - 13 * u, cy - 24 * u, cx + 13 * u, cy + 16 * u, p)
                canvas.drawCircle(cx, cy + 25 * u, 4.5f * u, p)
            }
            6 -> { // 防災: shield with a check
                val shield = Path()
                shield.moveTo(cx, cy - 36 * u)
                shield.lineTo(cx + 30 * u, cy - 24 * u)
                shield.lineTo(cx + 30 * u, cy + 2 * u)
                shield.cubicTo(cx + 30 * u, cy + 24 * u, cx + 16 * u, cy + 32 * u, cx, cy + 38 * u)
                shield.cubicTo(cx - 16 * u, cy + 32 * u, cx - 30 * u, cy + 24 * u, cx - 30 * u, cy + 2 * u)
                shield.lineTo(cx - 30 * u, cy - 24 * u)
                shield.close()
                canvas.drawPath(shield, p)
                p.color = accent
                p.style = Paint.Style.STROKE
                p.strokeWidth = 8 * u
                p.strokeCap = Paint.Cap.ROUND
                p.strokeJoin = Paint.Join.ROUND
                val check = Path()
                check.moveTo(cx - 14 * u, cy - 2 * u)
                check.lineTo(cx - 4 * u, cy + 9 * u)
                check.lineTo(cx + 16 * u, cy - 14 * u)
                canvas.drawPath(check, p)
                p.style = Paint.Style.FILL
            }
            7 -> { // 食べ物: rice bowl
                canvas.drawRect(cx - 34 * u, cy - 16 * u, cx + 34 * u, cy - 8 * u, p)
                canvas.drawArc(RectF(cx - 34 * u, cy - 38 * u, cx + 34 * u, cy + 30 * u), 0f, 180f, false, p)
                canvas.drawRect(cx - 14 * u, cy + 26 * u, cx + 14 * u, cy + 33 * u, p)
                p.color = accent
                canvas.drawRect(cx - 34 * u, cy - 2 * u, cx + 34 * u, cy + 4 * u, p)
            }
            8 -> { // ことわざ: the glyph 言 in white
                p.textAlign = Paint.Align.CENTER
                p.typeface = Typeface.DEFAULT_BOLD
                p.textSize = 62 * u
                val fm = p.fontMetrics
                canvas.drawText("言", cx, cy - (fm.ascent + fm.descent) / 2, p)
            }
            9 -> { // 健康: medical cross
                canvas.drawRect(cx - 11 * u, cy - 32 * u, cx + 11 * u, cy + 32 * u, p)
                canvas.drawRect(cx - 32 * u, cy - 11 * u, cx + 32 * u, cy + 11 * u, p)
            }
            10 -> { // 地理: map pin
                val pin = Path()
                pin.moveTo(cx, cy + 38 * u)
                pin.cubicTo(cx - 4 * u, cy + 18 * u, cx - 30 * u, cy + 6 * u, cx - 30 * u, cy - 12 * u)
                pin.cubicTo(cx - 30 * u, cy - 30 * u, cx - 16 * u, cy - 38 * u, cx, cy - 38 * u)
                pin.cubicTo(cx + 16 * u, cy - 38 * u, cx + 30 * u, cy - 30 * u, cx + 30 * u, cy - 12 * u)
                pin.cubicTo(cx + 30 * u, cy + 6 * u, cx + 4 * u, cy + 18 * u, cx, cy + 38 * u)
                pin.close()
                canvas.drawPath(pin, p)
                p.color = accent
                canvas.drawCircle(cx, cy - 13 * u, 11 * u, p)
            }
            11 -> { // 暮らし・家事: house
                val roof = Path()
                roof.moveTo(cx - 36 * u, cy - 2 * u)
                roof.lineTo(cx, cy - 34 * u)
                roof.lineTo(cx + 36 * u, cy - 2 * u)
                roof.close()
                canvas.drawPath(roof, p)
                canvas.drawRect(cx - 24 * u, cy - 4 * u, cx + 24 * u, cy + 30 * u, p)
                p.color = accent
                canvas.drawRect(cx - 8 * u, cy + 8 * u, cx + 8 * u, cy + 30 * u, p)
            }
            12 -> { // 契約・法律: balance scales
                canvas.drawRect(cx - 3.5f * u, cy - 28 * u, cx + 3.5f * u, cy + 28 * u, p)
                canvas.drawRect(cx - 20 * u, cy + 24 * u, cx + 20 * u, cy + 31 * u, p)
                canvas.drawRect(cx - 32 * u, cy - 22 * u, cx + 32 * u, cy - 16 * u, p)
                p.style = Paint.Style.STROKE
                p.strokeWidth = 3.5f * u
                canvas.drawLine(cx - 26 * u, cy - 16 * u, cx - 34 * u, cy + 4 * u, p)
                canvas.drawLine(cx - 26 * u, cy - 16 * u, cx - 18 * u, cy + 4 * u, p)
                canvas.drawLine(cx + 26 * u, cy - 16 * u, cx + 18 * u, cy + 4 * u, p)
                canvas.drawLine(cx + 26 * u, cy - 16 * u, cx + 34 * u, cy + 4 * u, p)
                p.style = Paint.Style.FILL
                canvas.drawArc(RectF(cx - 38 * u, cy - 6 * u, cx - 14 * u, cy + 16 * u), 0f, 180f, false, p)
                canvas.drawArc(RectF(cx + 14 * u, cy - 6 * u, cx + 38 * u, cy + 16 * u), 0f, 180f, false, p)
            }
            13 -> { // 生活の科学・天気: sun + cloud
                canvas.drawCircle(cx + 14 * u, cy - 16 * u, 14 * u, p)
                canvas.drawCircle(cx - 14 * u, cy + 8 * u, 14 * u, p)
                canvas.drawCircle(cx + 2 * u, cy + 2 * u, 17 * u, p)
                canvas.drawCircle(cx + 18 * u, cy + 10 * u, 12 * u, p)
                canvas.drawRect(cx - 14 * u, cy + 8 * u, cx + 18 * u, cy + 22 * u, p)
            }
            14 -> { // 仕事・ビジネス: briefcase
                p.style = Paint.Style.STROKE
                p.strokeWidth = 6 * u
                canvas.drawRoundRect(RectF(cx - 14 * u, cy - 30 * u, cx + 14 * u, cy - 12 * u), 5 * u, 5 * u, p)
                p.style = Paint.Style.FILL
                canvas.drawRoundRect(RectF(cx - 34 * u, cy - 14 * u, cx + 34 * u, cy + 28 * u), 8 * u, 8 * u, p)
                p.color = accent
                canvas.drawRect(cx - 34 * u, cy + 1 * u, cx + 34 * u, cy + 6 * u, p)
                canvas.drawRoundRect(RectF(cx - 6 * u, cy - 2 * u, cx + 6 * u, cy + 10 * u), 2 * u, 2 * u, p)
            }
            15 -> { // 数字・単位・データ: 3-bar chart
                canvas.drawRoundRect(RectF(cx - 30 * u, cy + 4 * u, cx - 14 * u, cy + 30 * u), 4 * u, 4 * u, p)
                canvas.drawRoundRect(RectF(cx - 8 * u, cy - 12 * u, cx + 8 * u, cy + 30 * u), 4 * u, 4 * u, p)
                canvas.drawRoundRect(RectF(cx + 14 * u, cy - 28 * u, cx + 30 * u, cy + 30 * u), 4 * u, 4 * u, p)
            }
            16 -> { // 経済・ニュース: rising trend line
                p.style = Paint.Style.STROKE
                p.strokeWidth = 8 * u
                p.strokeCap = Paint.Cap.ROUND
                p.strokeJoin = Paint.Join.ROUND
                val line = Path()
                line.moveTo(cx - 32 * u, cy + 22 * u)
                line.lineTo(cx - 10 * u, cy + 2 * u)
                line.lineTo(cx + 4 * u, cy + 12 * u)
                line.lineTo(cx + 28 * u, cy - 20 * u)
                canvas.drawPath(line, p)
                p.style = Paint.Style.FILL
                val head = Path()
                head.moveTo(cx + 34 * u, cy - 28 * u)
                head.lineTo(cx + 12 * u, cy - 24 * u)
                head.lineTo(cx + 28 * u, cy - 6 * u)
                head.close()
                canvas.drawPath(head, p)
            }
            17 -> { // カタカナ語・和製英語: Aa
                p.textAlign = Paint.Align.CENTER
                p.typeface = Typeface.DEFAULT_BOLD
                p.textSize = 48 * u
                val fm = p.fontMetrics
                canvas.drawText("Aa", cx, cy - (fm.ascent + fm.descent) / 2, p)
            }
            else -> { // fallback: yen coin
                canvas.drawCircle(cx, cy, 32 * u, p)
                p.color = accent
                p.textAlign = Paint.Align.CENTER
                p.typeface = Typeface.DEFAULT_BOLD
                p.textSize = 56 * u
                val fm = p.fontMetrics
                canvas.drawText("¥", cx, cy - (fm.ascent + fm.descent) / 2, p)
            }
        }
    }

    override fun setAlpha(alpha: Int) { p.alpha = alpha }
    override fun setColorFilter(filter: android.graphics.ColorFilter?) { p.colorFilter = filter }
    @Deprecated("Drawable opacity")
    override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT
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
                canvas.drawRect(cx - 24 * u, cy - 2 * u, cx + 24 * u, cy + 32 * u, p)
                p.color = Color.WHITE
                canvas.drawRect(cx - 7 * u, cy + 10 * u, cx + 7 * u, cy + 32 * u, p)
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
