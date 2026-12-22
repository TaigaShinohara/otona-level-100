package com.taigashinohara.otonalevel100

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup.LayoutParams.*
import android.view.Window
import android.view.WindowManager
import android.widget.*
import androidx.activity.ComponentDialog
import androidx.activity.addCallback
import androidx.core.view.ViewCompat
import kotlin.math.abs

/** A separate window keeps the live quiz, selected answer and scroll position intact. */
internal class NotebookScreen(
    host: Activity, private val book: NotebookStore, private val level: Int,
    private val practice: ((Boolean) -> Unit)? = null
) : ComponentDialog(host) {
    private val type = Lettering(context)
    private val sheet = Sheet(context)
    private val scroll = ScrollView(context)
    private val dark = hex("#183F40")
    private val paper = hex("#FFF5D9")
    private val density = context.resources.displayMetrics.density
    private fun dp(n: Int) = (n * density).toInt()
    private val pages get() = book.available(level)
    private var current: String? = null
    private var goBack: () -> Unit = { dismiss() }
    private var turn: ((Int) -> Unit)? = null
    private var x = 0f
    private var y = 0f

    init {
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(dark)
            setPadding(dp(5), dp(4), dp(5), dp(5))
        }
        val top = LinearLayout(context)
        top.addView(button("もくじ") { index() }, weight())
        top.addView(button("しおり") { index(true) }, weight())
        top.addView(button("閉じる") { dismiss() }, weight())
        layout.addView(top)
        sheet.setPadding(dp(34), dp(16), dp(16), dp(26))
        scroll.addView(sheet)
        scroll.isFillViewport = true
        layout.addView(scroll, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        setContentView(layout)
        onBackPressedDispatcher.addCallback(this) { goBack() }
    }

    fun open(target: String? = null) {
        show()
        window?.setLayout(minOf(context.resources.displayMetrics.widthPixels - dp(16), dp(560)), MATCH_PARENT)
        val id = if (book.seen.isEmpty()) "cover" else target ?: book.last
        page(pages.find { it.id == id } ?: pages.first())
    }

    private fun weight() = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
    private fun button(title: String, primary: Boolean = false, action: () -> Unit) =
        Button(context).apply {
            text = title
            textSize = 15f
            typeface = type.words(World.TONIC)
            isAllCaps = false
            minWidth = 0
            minHeight = dp(48)
            setTextColor(if (primary) paper else dark)
            setPadding(dp(6), dp(6), dp(6), dp(6))
            background = android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(hex("#CB8B42")), GradientDrawable().apply {
                    cornerRadius = dp(6).toFloat()
                    setColor(if (primary) dark else hex("#F4D78A"))
                    setStroke(dp(1), dark)
                }, null)
            setOnClickListener { action() }
        }
    private fun add(view: View, height: Int = WRAP_CONTENT) {
        sheet.addView(view, LinearLayout.LayoutParams(MATCH_PARENT, height).apply { topMargin = dp(9) })
    }
    private fun text(value: String, size: Int = 17, ink: Int = dark, author: Writer? = null) =
        TextView(context).apply {
            text = value
            textSize = size.toFloat()
            setTextColor(ink)
            setLineSpacing(dp(4).toFloat(), 1.15f)
            typeface = type.words(if (author == Writer.M || author == Writer.X || size >= 21) World.FORTUNE else World.TONIC)
            if (author == Writer.R) setTypeface(typeface, Typeface.BOLD)
            if (author == Writer.S) paint.textSkewX = -.08f
        }
    private fun start(title: String, back: () -> Unit = { dismiss() }) {
        goBack = back
        turn = null
        sheet.removeAllViews()
        scroll.scrollTo(0,0)
        ViewCompat.setAccessibilityPaneTitle(sheet, title)
        add(text(title, 23).apply { ViewCompat.setAccessibilityHeading(this, true) })
    }
    private fun index(stars: Boolean = false) {
        start(if (stars) "しおり" else "もくじ") { resumePage() }
        add(button("続きから読む") { resumePage() })
        if (!stars) pages.firstOrNull { it.id !in book.seen }?.let { unread ->
            add(button("未読へ　" + unread.title, true) { page(unread) })
        }
        val shown = pages.filter { !stars || it.id in book.stars }
        if (shown.isEmpty()) add(text("気になるページの「しおりを挟む」を押すと、ここに残せます。"))
        for ((section, group) in shown.groupBy { it.section }) {
            add(text(section, 19))
            for (leaf in group) {
                val mark = if (leaf.id in book.seen) "" else "未読　"
                add(button(mark + leaf.title) { page(leaf) })
            }
        }
        add(text("仲間の記録は物語のために書かれたものです。実際の投稿や通信はありません。",14))
    }

    private fun resumePage() = page(pages.find { it.id == current } ?: pages.first())

    private fun page(leaf: Leaf) {
        current = leaf.id
        book.read(leaf.id)
        start(leaf.title)
        val list = pages
        val pos = list.indexOf(leaf)
        val cover = leaf.id == "cover"
        if (cover || leaf.id == "sun") add(Scribble(context, !cover), dp(148))
        add(text(leaf.body, 18, hex(leaf.author.ink), leaf.author))
        add(text("― " + leaf.author.sign, 15, hex(leaf.author.ink), leaf.author).apply { gravity = Gravity.END })
        leaf.reply?.let { (writer, note) ->
            add(text("↳ $note\n　― ${writer.sign}", 16, hex(writer.ink), writer).apply {
                setBackgroundColor(hex("#F9E4A5"))
                setPadding(dp(12), dp(10), dp(10), dp(10))
            })
        }
        if (practice != null && (leaf.event == "back" || leaf.section == "覚える工夫")) {
            val short = leaf.event == "back"
            add(button(if (short) "かるく3問へ" else "復習を見に行く") {
                dismiss()
                practice.invoke(short)
            })
        }
        if (cover) add(text("物語に登場する仲間たちの記録です。通信は行いません。",14))
        fun move(step: Int) {
            val next = list.getOrNull(pos + step) ?: return
            page(next)
            if (!context.motionOff()) {
                sheet.translationX = step * dp(36).toFloat()
                sheet.animate().translationX(0f).setDuration(180).start()
            }
            Sounds.play(context, Sfx.CARD_FLIP, .5f)
        }
        turn = ::move
        add(text("${leaf.section}　·　${pos+1} / ${list.size}", 14))
        val row = LinearLayout(context)
        if (!cover) row.addView(button("前の頁") { move(-1) }, weight())
        if (pos < list.lastIndex) row.addView(button(if (cover) "表紙をめくる" else "次の頁", true) { move(1) }, weight())
        else row.addView(button("もくじへ", true) { index() }, weight())
        add(row)
        add(button(if (leaf.id in book.stars) "しおりを外す" else "しおりを挟む") {
            book.star(leaf.id)
            page(leaf)
        })
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> { x = event.x; y = event.y }
            MotionEvent.ACTION_UP -> {
                val dx = event.x - x
                if (turn != null && abs(dx) > dp(64) && abs(dx) > 2 * abs(event.y - y)) {
                    val cancel = MotionEvent.obtain(event)
                    cancel.action = MotionEvent.ACTION_CANCEL
                    super.dispatchTouchEvent(cancel)
                    cancel.recycle()
                    turn?.invoke(if (dx < 0) 1 else -1)
                    return true
                }
            }
        }
        return super.dispatchTouchEvent(event)
    }
}
