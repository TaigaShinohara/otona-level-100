package com.taigashinohara.otonalevel100

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import androidx.core.graphics.drawable.toDrawable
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
import androidx.core.widget.doAfterTextChanged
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
    private val previousPage = book.last
    private var current: String? = null
    private var goBack: () -> Unit = { dismiss() }
    private var turn: ((Int) -> Unit)? = null
    private var x = 0f
    private var y = 0f

    init {
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        window?.setBackgroundDrawable(Color.TRANSPARENT.toDrawable())
        @Suppress("DEPRECATION")
        window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(dark)
            setPadding(dp(5), dp(4), dp(5), dp(5))
        }
        val top = LinearLayout(context)
        top.addView(button("もくじ") { index() }, weight())
        top.addView(button("しおり") { index(true) }, weight())
        top.addView(button("自分") { journalIndex() }, weight())
        top.addView(button("閉じる") { dismiss() }, weight())
        for (i in 0 until top.childCount) {
            val tab = top.getChildAt(i) as Button
            tab.setTextColor(if (i == 3) paper else dark)
            tab.background = GradientDrawable().apply {
                cornerRadius = dp(5).toFloat()
                setColor(listOf(hex("#F4D78A"),hex("#C6DCC4"),hex("#ECA583"),dark)[i])
            }
            (tab.layoutParams as LinearLayout.LayoutParams).setMargins(dp(1),0,dp(1),dp(3))
        }
        layout.addView(top)
        sheet.setPadding(dp(34), dp(16), dp(16), dp(26))
        scroll.addView(sheet)
        scroll.isFillViewport = true
        layout.addView(scroll, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
        setContentView(layout)
        onBackPressedDispatcher.addCallback(this) { goBack() }
    }

    private val journal = JournalStore(context)
    private fun stamp(entry: JournalEntry) =
        "${java.time.LocalDate.ofEpochDay(entry.date)}　Lv.${entry.level}"

    fun attach(q: Question) {
        show()
        sizeWindow()
        val draft = journal.entries(true).firstOrNull { it.question == q.id }
        edit(draft ?: journal.newPage(level, q.id))
    }

    private fun journalIndex() {
        start("自分のページ") { resumePage() }
        add(text("この端末だけに保存します。", 15))
        add(button("新しく書く", true) { edit(journal.newPage(level)) })
        val progress = ProgressStore(context)
        val learned = progress.allStates().keys
        if (learned.isNotEmpty()) {
            add(row("学んだ問題を貼る") { picker(learned) })
            val used = progress.usedIds()
            val stamps = progress.stampedIds()
            val graduated = progress.allStates().filterValues(ReviewLogic::isGraduated).keys
            add(text("できるようになったこと", 20, hex(Writer.H.ink)))
            if (used.isEmpty() && stamps.isEmpty() && graduated.isEmpty()) {
                add(text("暮らしで試せたら、思い出す練習で「実生活で使えたと記録」を押そう。", 15))
            }
            listOf("暮らしで使えた" to used, "切符のスタンプ" to stamps, "卒業した問題" to graduated)
                .filter { it.second.isNotEmpty() }.forEach { (name, ids) ->
                    add(row("$name　${ids.size}件") { achievements(name, ids) })
                }
        }
        for (draft in listOf(true, false)) {
            val entries = journal.entries(draft)
            if (entries.isNotEmpty()) add(text(if (draft) "下書き" else "残した記録", 20))
            entries.forEach { entry ->
                val preview = entry.body.ifBlank { Questions.byId(entry.question)?.prompt.orEmpty() }.take(30)
                add(row(entry.heading + "　" + stamp(entry) + "\n" + preview) {
                    if (draft) edit(entry) else readEntry(entry)
                })
            }
        }
    }

    /** 閲覧だけで下書きは作らない。自己申告・応用・卒業の区別を保つ。 */
    private fun achievements(name: String, ids: Set<String>, category: String? = null) {
        start(category ?: name) { if (category == null) journalIndex() else achievements(name, ids) }
        val groups = ids.mapNotNull(Questions::byId).groupBy { it.category }
        if (category == null) {
            groups.toSortedMap().forEach { (genre, items) ->
                add(row("$genre　${items.size}件") { achievements(name, ids, genre) })
            }
        } else {
            add(text(name, 15, hex(Writer.H.ink)))
            groups[category].orEmpty().sortedBy { it.id }.forEach { q ->
                val turn = if (name == "切符のスタンプ") turns[q.id] else null
                if (turn == null && q.figure.isNotEmpty()) add(SignView(context, q.figure), dp(90))
                add(text(turn?.prompt ?: q.scene, 16))
                add(text("✓ " + (turn?.answer ?: q.applicationAnswer), 18, hex(Writer.M.ink)))
                if (turn == null) add(text(q.everydayUse, 15))
                add(plain("元の問題に書き込む") { attach(q) })
            }
        }
        add(plain("自分のページへ") { journalIndex() })
    }

    private fun picker(ids: Set<String>, genre: String? = null) {
        start(genre ?: "分野を選ぶ") { if (genre == null) journalIndex() else picker(ids) }
        val groups = ids.mapNotNull(Questions::byId).groupBy { it.category }
        if (genre == null) groups.forEach { (category, rows) ->
            add(row("$category　${rows.size}問") { picker(ids, category) })
        } else groups[genre].orEmpty().forEach { q ->
            add(row(q.scene) { attach(q) })
        }
        add(plain("自分のページへ") { journalIndex() })
    }

    private fun clipping(id: String) {
        if (id.isEmpty()) return
        val q = Questions.byId(id)
        if (q == null) {
            add(text("この問題の収録は終了しました。"))
            return
        }
        add(text("切り抜き　" + q.category, 15))
        if (q.figure.isNotEmpty()) add(SignView(context, q.figure), dp(90))
        add(text(q.prompt))
        val answer = if (q.type == QType.CARD) q.cardBack else q.choices[q.answerIndex]
        add(text("答え　$answer", 17, hex(Writer.M.ink)))
        add(text(q.explanation, 15))
        if (id in ProgressStore(context).usedIds()) add(text("暮らしで使えた　✓"))
    }

    private fun readEntry(entry: JournalEntry) {
        start(entry.heading) { journalIndex() }
        add(text(stamp(entry), 14))
        clipping(entry.question)
        add(text(entry.body, 18, hex(entry.pen.ink), entry.pen))
        add(text("― " + entry.name.ifBlank { "署名なし" }, 15, hex(entry.pen.ink)))
        val draft = journal.entries(true).find { it.id == entry.id }
        add(button(if (draft == null) "編集する" else "下書きを再開") { edit(draft ?: entry) })
        add(pair(plain("自分のページへ") { journalIndex() }, plain("記録を削除") { confirmDelete(entry, false) }))
    }

    private fun confirmDelete(entry: JournalEntry, draft: Boolean) {
        fun cancel() { if (draft) edit(entry) else readEntry(entry) }
        start(if (draft) "下書きを破棄しますか？" else "この記録と下書きを削除しますか？") { cancel() }
        add(text(stamp(entry) + "\n" + entry.body.take(80)))
        add(text("学習履歴は残ります。削除した内容は戻せません。", 15))
        add(button("キャンセル", true) { cancel() })
        add(button("削除する") {
            journal.delete(entry.id, draft)
            journalIndex()
        })
    }

    private fun edit(initial: JournalEntry) {
        start(if (initial.farewell) "次の誰かへ" else "書き込み") { journalIndex() }
        add(text("この端末だけに保存。入力中は下書きが残ります。署名はこのページ専用です。", 14))
        if (initial.farewell) add(text("最初のページを見つけた日の自分に、どんな言葉をかけたい？"))
        clipping(initial.question)
        var entry = initial
        fun update(value: JournalEntry) {
            entry = value
            journal.draft(value)
        }
        fun field(label: String, value: String, max: Int, change: (String) -> Unit): EditText {
            val control = EditText(context).apply {
                hint = label
                setHintTextColor(hex("#625544"))
                setTextColor(dark)
                setText(value)
                minHeight = dp(52)
                setBackgroundColor(hex("#F7E9C2"))
                setPadding(dp(10), dp(10), dp(10), dp(10))
                filters = arrayOf(android.text.InputFilter.LengthFilter(max))
                doAfterTextChanged { change(it.toString()) }
            }
            add(control)
            return control
        }
        field("署名（任意・20文字まで）", entry.name, 20) { update(entry.copy(name = it)) }.setSingleLine()
        val body = field("本文（2000文字まで）", entry.body, 2000) { update(entry.copy(body = it)) }
        body.minLines = 4
        body.gravity = Gravity.TOP
        body.setTextColor(hex(entry.pen.ink))
        val pens = Writer.entries.take(5)
        val selector = RadioGroup(context).apply { visibility = View.GONE }
        fun toolLabel() = "筆記用具　${entry.pen.tool}"
        lateinit var tool: Button
        tool = row(toolLabel()) {
            val opening = selector.visibility != View.VISIBLE
            selector.visibility = if (opening) View.VISIBLE else View.GONE
            tool.text = toolLabel() + if (opening) "　▲" else "　▼"
        }
        tool.text = toolLabel() + "　▼"
        add(tool)
        pens.forEach { pen ->
            val radio = RadioButton(context).apply {
                id = View.generateViewId()
                text = pen.tool
                setTextColor(hex(pen.ink))
                buttonTintList = android.content.res.ColorStateList.valueOf(dark)
                minHeight = dp(48)
                isChecked = entry.pen == pen
                setOnCheckedChangeListener { _, checked ->
                    if (checked) {
                        update(entry.copy(pen = pen))
                        body.setTextColor(hex(pen.ink))
                        selector.visibility = View.GONE
                        tool.text = toolLabel() + "　▼"
                    }
                }
            }
            selector.addView(radio)
        }
        add(selector)
        add(button("記録を保存", true) {
            if (entry.body.isBlank() && entry.question.isEmpty()) body.error = "本文を入力してください"
            else {
                journal.save(entry)
                Sounds.play(context, Sfx.PENCIL, .48f)
                readEntry(entry)
            }
        })
        add(plain("下書きを保存して戻る") { update(entry); journalIndex() })
        add(plain("下書きを破棄") { confirmDelete(entry, true) })
    }

    private fun sizeWindow() {
        window?.setLayout(minOf(context.resources.displayMetrics.widthPixels - dp(16), dp(560)), MATCH_PARENT)
    }

    fun open(target: String? = null) {
        show()
        sizeWindow()
        val first = book.seen.isEmpty()
        val id = target ?: book.last ?: "cover"
        Sounds.play(context, if (first) Sfx.COVER else Sfx.PAPER, .5f)
        page(pages.find { it.id == id } ?: pages.first())
    }

    private fun weight() = LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f)
    private fun button(title: String, primary: Boolean = false, action: () -> Unit) =
        Button(context).apply {
            text = title
            isSoundEffectsEnabled = false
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
    /** 主な操作から一歩引いた操作。塗りも枠も付けない。 */
    private fun plain(title: String, action: () -> Unit) = button(title, action = action).apply {
        background = android.graphics.drawable.RippleDrawable(
            android.content.res.ColorStateList.valueOf(hex("#CB8B42")), null, Color.WHITE.toDrawable())
    }
    private fun row(title: String, action: () -> Unit) = plain(title, action).apply {
        gravity = Gravity.START or Gravity.CENTER_VERTICAL
        textSize = 17f
    }
    private fun pair(first: View, second: View) = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        addView(first, weight()); addView(second, weight())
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
        currentFocus?.let {
            context.getSystemService(android.view.inputmethod.InputMethodManager::class.java)
                ?.hideSoftInputFromWindow(it.windowToken, 0)
        }
        sheet.animate().cancel()
        sheet.translationX = 0f
        goBack = back
        turn = null
        sheet.removeAllViews()
        scroll.scrollTo(0,0)
        ViewCompat.setAccessibilityPaneTitle(sheet, title)
        add(text(title, 23).apply {
            breakStrategy = android.text.Layout.BREAK_STRATEGY_BALANCED
            ViewCompat.setAccessibilityHeading(this, true)
        })
    }
    private fun index(stars: Boolean = false, selected: String? = null) {
        start(selected ?: if (stars) "しおり" else "もくじ") { if (selected == null) resumePage() else index() }
        if (!stars && selected == null) pages.find { it.id == previousPage && it.id != current }?.let { previous ->
            add(row("前回の頁　" + previous.title) { page(previous) })
        }
        if (!stars) pages.firstOrNull { it.id !in book.seen }?.let { unread ->
            add(button("未読へ　" + unread.title, true) { page(unread) })
        }
        add(row("続きから読む") { resumePage() })
        val shown = pages.filter { (!stars || it.id in book.stars) && (selected == null || it.section == selected) }
        if (shown.isEmpty()) add(text("気になるページの「しおりを挟む」を押すと、ここに残せます。"))
        for ((section, group) in shown.groupBy { it.section }) {
            if (!stars && selected == null) {
                val mark = if (group.any { it.id !in book.seen }) "　●" else ""
                val heading = if (section.startsWith("第")) "　" + group.first().title else ""
                add(row(section + heading + mark) { index(selected = section) }.apply {
                    if (mark.isNotEmpty()) contentDescription = "$section$heading　未読あり"
                })
                continue
            }
            if (stars) add(text(section, 19))
            for (leaf in group) {
                val mark = if (leaf.id in book.seen) "" else "未読　"
                add(row(mark + leaf.title) { page(leaf) })
            }
        }
    }

    private fun resumePage() = page(pages.find { it.id == current } ?: pages.first())

    private fun page(leaf: Leaf) {
        current = leaf.id
        val fresh = leaf.id !in book.seen
        book.read(leaf.id)
        start(leaf.title)
        val list = pages
        val pos = list.indexOf(leaf)
        val cover = leaf.id == "cover"
        if (cover) {
            add(text("遊 園 地 備 品　／　No. 001", 14, hex(Writer.R.ink)).apply {
                gravity = Gravity.CENTER
            })
        }
        if (cover || leaf.id == "sun") add(Scribble(context, !cover), dp(148))
        if (leaf.id == "found") {
            add(text(leaf.body, 30, hex(Writer.R.ink), Writer.R).apply {
                gravity = Gravity.CENTER
                setPadding(0,dp(40),0,dp(40))
            })
            add(text("― 管理人の筆跡。表紙の写し", 15))
            if (fresh) Sounds.play(context, Sfx.PENCIL, .65f, .72f)
        } else {
            add(text(leaf.body, 18, hex(leaf.author.ink), leaf.author))
            add(text("― " + leaf.author.sign + "　·　" + leaf.author.tool, 15, hex(leaf.author.ink), leaf.author).apply { gravity = Gravity.END })
        }
        if (leaf.id == "blank") {
            add(text("書いた言葉はこの端末だけに残ります。",15))
            add(button("白紙に書き残す", true) {
                edit(journal.entries(true).firstOrNull { it.farewell } ?: journal.newPage(level, farewell = true))
            })
            add(button("書かずに閉じる") { dismiss() })
            if (fresh) Sounds.play(context, Sfx.WIND, .55f)
        }
        leaf.reply?.let { (writer, note) ->
            add(text("↳ $note\n　― ${writer.sign}", 16, hex(writer.ink), writer).apply {
                rotation = -1f
                elevation = dp(2).toFloat()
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
        if (cover) add(text("仲間の記録は物語です。実際の投稿や通信はありません。",14))
        fun move(step: Int) {
            val next = list.getOrNull(pos + step) ?: return
            page(next)
            if (!context.motionOff()) {
                sheet.translationX = step * dp(36).toFloat()
                sheet.animate().translationX(0f).setDuration(180).start()
            }
            if (next.id != "found" && next.id != "blank") Sounds.play(context, Sfx.PAPER, .45f)
        }
        turn = ::move
        val row = LinearLayout(context)
        if (!cover) row.addView(button("前の頁") { move(-1) }, weight())
        if (pos < list.lastIndex) row.addView(button(if (cover) "表紙をめくる" else "次の頁", true) { move(1) }, weight())
        else row.addView(button("もくじへ", true) { index() }, weight())
        add(row)
        add(pair(text("${pos+1} / ${list.size}", 14).apply { gravity = Gravity.CENTER },
            plain(if (leaf.id in book.stars) "しおりを外す" else "しおりを挟む") {
                Sounds.play(context, Sfx.PEEL, .5f)
                book.star(leaf.id)
                page(leaf)
            }))
    }

    override fun onStop() {
        Sounds.stop()
        super.onStop()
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
