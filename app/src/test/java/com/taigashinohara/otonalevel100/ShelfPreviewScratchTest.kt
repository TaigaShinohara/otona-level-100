package com.taigashinohara.otonalevel100

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h640dp-xxhdpi")
class ShelfPreviewScratchTest {
    @Test fun renderBookshelfStates() {
        val ctx = RuntimeEnvironment.getApplication()
        val d = ctx.resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()

        val catColors = intArrayOf(
            Color.rgb(0x1C, 0xB0, 0xF6), Color.rgb(0xFF, 0x86, 0xD0), Color.rgb(0xA5, 0x60, 0xF5),
            Color.rgb(0xFF, 0x96, 0x00), Color.rgb(0x12, 0xA5, 0x94), Color.rgb(0x4C, 0x6F, 0xFF),
            Color.rgb(0xEF, 0x53, 0x50), Color.rgb(0x7C, 0xB3, 0x42), Color.rgb(0x8D, 0x6E, 0x63),
            Color.rgb(0xFF, 0xCA, 0x28), Color.rgb(0x26, 0xC6, 0xDA), Color.rgb(0xFF, 0x70, 0x43),
            Color.rgb(0x5C, 0x6B, 0xC0), Color.rgb(0x00, 0x97, 0xA7), Color.rgb(0x45, 0x5A, 0x64),
            Color.rgb(0x2E, 0x7D, 0x32), Color.rgb(0xD8, 0x1B, 0x60), Color.rgb(0xAB, 0x47, 0xBC),
        )

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(dp(20), dp(16), dp(20), dp(16))
        }

        fun addCard(title: String, books: IntArray, complete: BooleanArray, owlStage: Int, owlPath: Int, level: Int) {
            val panel = LinearLayout(ctx).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(24), dp(12), dp(24), dp(20))
                background = GradientDrawable().apply {
                    cornerRadius = dp(24).toFloat()
                    setColor(Color.rgb(0x22, 0x35, 0x5E))
                }
            }
            panel.addView(TextView(ctx).apply {
                text = title
                textSize = 13f
                setTextColor(Color.WHITE)
            })
            val scene = FrameLayout(ctx)
            scene.addView(
                ShelfSceneView(ctx, books, complete, catColors, dark = false),
                FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            )
            val owlLp = FrameLayout.LayoutParams(dp(62), dp(68)).apply {
                gravity = Gravity.BOTTOM or Gravity.END
                marginEnd = dp(14)
                bottomMargin = if (owlStage == 0) dp(3) else dp(8)
            }
            scene.addView(MascotView(ctx, owlStage, owlPath, level), owlLp)
            panel.addView(scene, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(216)).apply {
                topMargin = dp(14)
            })
            root.addView(panel, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(16)
            })
        }

        // 1. 0 books (egg)
        addCard("0冊・初期状態（たまご）", IntArray(18), BooleanArray(18), owlStage = 0, owlPath = 0, level = 1)
        // 2. 22 books across genres + 1 completed gold genre (young owl)
        val midBooks = intArrayOf(10, 4, 3, 2, 1, 2, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0)
        val midComplete = BooleanArray(18) { it == 0 }
        addCard("22冊・中盤（1ジャンル制覇・わかばフクロウ）", midBooks, midComplete, owlStage = 2, owlPath = 0, level = 15)
        // 3. Full 180 books (all 18 genres completed, adult cool owl Lv.50)
        val fullBooks = IntArray(18) { 10 }
        val fullComplete = BooleanArray(18) { true }
        addCard("180冊・全18ジャンル制覇（Lv.50）", fullBooks, fullComplete, owlStage = 4, owlPath = OwlGrowth.PATH_COOL, level = 50)

        val w = dp(360)
        root.measure(
            View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED),
        )
        root.layout(0, 0, w, root.measuredHeight)
        val bmp = Bitmap.createBitmap(w, root.measuredHeight, Bitmap.Config.ARGB_8888)
        root.draw(Canvas(bmp))
        val dir = File("build/outputs/ui-check").apply { mkdirs() }
        FileOutputStream(File(dir, "shelf-preview.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
