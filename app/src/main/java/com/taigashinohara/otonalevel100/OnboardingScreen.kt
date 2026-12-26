package com.taigashinohara.otonalevel100

import android.os.Build
import android.os.SystemClock
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.viewpager.widget.PagerAdapter
import androidx.viewpager.widget.ViewPager

/** 試しの1問。答えたあとは、今日の5問の1問目としてそのまま記録に残っている。 */
internal data class Trial(val question: Question, val order: List<Int>, val chosen: Int, val legacy: Boolean = false) {
    val choices get() = order.map { question.choices[it] }
    val correct get() = order.getOrNull(chosen) == question.answerIndex
}

/**
 * 初回だけの案内。ページの主張と順番の正本は docs/ONBOARDING.md。
 * 色とボタンは [MainActivity] の共通部品を使い、ここは並びと反応の順番だけを持つ。
 */
internal class OnboardingScreen(
    private val host: MainActivity,
    private val store: ProgressStore,
    private val type: Lettering,
    private val dark: Boolean,
    answered: Trial?,
) : LinearLayout(host) {
    private val look = host.look
    private val form = OwlForm(0, OwlGrowth.PATH_NONE, 1)
    private var worry = store.worry
    private var trial = answered ?: freshTrial()
    private var tried = answered != null
    private val seen = mutableSetOf<Scene>()
    private var stale = false

    private val back = host.quietButton("もどる") { goBack() }
    private val skip = host.quietButton("スキップ") { cancelWait(); host.leaveOnboarding() }
    private val dots = WindowDots(host, look)
    private val foot = View(host).apply { setBackgroundColor(Park.TEAL) }
    private val pages = Pages()
    private val book = PageBook()

    /** 反応の余韻。終わるか、画面に触れたら [then] を1回だけ実行する。 */
    private inner class Wait(val then: () -> Unit) : Runnable {
        val from = SystemClock.uptimeMillis()
        override fun run() { if (wait === this) { cancelWait(); then() } }
    }
    private var wait: Wait? = null

    init {
        orientation = VERTICAL
        val bar = LinearLayout(host).apply { orientation = HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        bar.addView(back, LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        // 狭い画面では操作を優先し、飾りの窓は省く。
        val sound = host.soundToggle()
        if (resources.configuration.screenWidthDp >= 360 && resources.configuration.fontScale <= 1.3f)
            bar.addView(dots, LayoutParams(dp(68), dp(24)))
        bar.addView(sound, LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        bar.addView(skip, LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        for (b in listOf(back, sound, skip)) {
            b.maxLines = 1
            b.setPadding(dp(4), dp(8), dp(4), dp(8))
            // 大きな文字でも、狭い画面の端で切れない大きさまでにとどめる。
            b.setTextSize(TypedValue.COMPLEX_UNIT_PX, minOf(b.textSize, dp(22).toFloat()))
        }
        addView(bar, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        addView(pages, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        addView(foot, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0))

        val first = Onboarding.resume(store.onboardingPage, worry != null, tried).ordinal
        // 途中から開いたとき、前のページの動きは済んだものとして扱う。
        Scene.entries.take(first).forEach { seen += it }
        pages.adapter = book
        pages.addOnPageChangeListener(object : ViewPager.SimpleOnPageChangeListener() {
            override fun onPageScrolled(position: Int, offset: Float, px: Int) { dots.position = position + offset }
            override fun onPageSelected(position: Int) = arrived(position)
            override fun onPageScrollStateChanged(state: Int) { if (state == ViewPager.SCROLL_STATE_IDLE) refresh() }
        })
        pages.setCurrentItem(first, false)
        dots.position = first.toFloat()
        post { if (isAttachedToWindow) arrived(pages.currentItem) }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    fun setInsets(top: Int, bottom: Int) {
        setPadding(0, top, 0, 0)
        foot.layoutParams = foot.layoutParams.apply { height = bottom }
    }

    /** 端末の「戻る」も同じ道を通る。最初のページでは画面側が処理しない。 */
    fun goBack() {
        cancelWait()
        if (pages.currentItem > 0) advanceTo(Scene.entries[pages.currentItem - 1])
    }

    private fun freshTrial(): Trial {
        val q = requireNotNull(Questions.byId((worry ?: Worry.UNSURE).trialId))
        return Trial(q, q.choices.indices.shuffled(), -1)
    }

    private fun turnTo(index: Int) = pages.setCurrentItem(index, !host.motionOff())

    private fun arrived(position: Int) {
        cancelWait()
        store.onboardingPage = position
        host.onboardingMoved(position)
        // 押せないだけでなく、読み上げでも出てこないようにする。場所は空けておく。
        back.visibility = if (position == 0) View.INVISIBLE else View.VISIBLE
        val page = pages.findViewWithTag<Page>(Scene.entries[position]) ?: return
        page.enter()
        if (touchExploring()) page.title.post {
            page.title.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null)
        }
    }

    private fun touchExploring() = host.getSystemService(AccessibilityManager::class.java)
        ?.let { it.isEnabled && it.isTouchExplorationEnabled } == true

    // ---------- 反応 → 余韻 → 遷移 ----------
    private fun linger(then: () -> Unit) {
        val base = if (touchExploring()) 1600 else if (tried) 600 else 300
        val ms = if (Build.VERSION.SDK_INT >= 29) host.getSystemService(AccessibilityManager::class.java)
            ?.getRecommendedTimeoutMillis(base, AccessibilityManager.FLAG_CONTENT_TEXT) ?: base else base
        val next = Wait(then)
        wait = next
        postDelayed(next, ms.toLong())
    }

    private fun cancelWait() {
        wait?.let(::removeCallbacks)
        wait = null
    }

    override fun onDetachedFromWindow() {
        cancelWait()
        super.onDetachedFromWindow()
    }

    private fun advanceTo(leaf: Scene) {
        stale = true
        turnTo(leaf.ordinal)
        if (host.motionOff()) refresh()
    }

    /** 反応を見せ終えた質問ページを、答え済みの姿に作り直す。戻ったときに先へ進めるようにする。 */
    private fun refresh() {
        if (!stale) return
        stale = false
        book.notifyDataSetChanged()
    }

    private fun choose(picked: Worry, button: Button, all: List<Button>) {
        if (tried || wait != null) return
        if (worry != picked) {
            worry = picked
            store.worry = picked
            trial = freshTrial()
        }
        mark(button, all)
        button.pulse(TouchCue.PRESS)
        Sounds.play(host, Sfx.GRADUATE, volume = 0.4f, rate = 0.86f)
        book.notifyDataSetChanged()
        linger { advanceTo(Scene.TRIAL) }
    }

    private fun answer(index: Int, button: Button, all: List<Button>, strip: WatcherStrip) {
        if (tried || wait != null) return
        tried = true
        trial = trial.copy(chosen = index)
        host.answerTrial(trial)
        val right = trial.correct
        all.forEach { it.isEnabled = false }
        mark(button, all, if (right) "○ " else "× ", if (right) look.right else look.miss)
        strip.react(right, true)
        button.pulse(if (right) TouchCue.CORRECT else TouchCue.STEP)
        if (right) {
            host.bounce(button)
            Sounds.play(host, Sfx.CORRECT_A)
        }
        book.notifyDataSetChanged()
        linger { advanceTo(Scene.OUTCOME) }
    }

    private fun mark(button: Button, all: List<Button>, sign: String = "✓ ", paint: Triple<Int, Int, Int> = look.right) {
        for (b in all) {
            val on = b === button
            val label = b.tag as String
            b.text = if (on) sign + label else label
            b.isSelected = on
            val face = if (on) paint else look.option
            b.setTextColor(face.second)
            b.background = host.choiceFace(face)
            b.alpha = 1f
        }
    }

    // ---------- ページ ----------
    /** 絵、見出し、補足、操作。どのページも同じ並び。 */
    private inner class Page(val leaf: Scene, val art: ArtStage, val title: TextView, note: View?,
                             extra: View?, action: View?) : LinearLayout(host) {
        init {
            orientation = VERTICAL
            tag = leaf
            art.importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
            val main = LinearLayout(host).apply {
                orientation = VERTICAL
                setPadding(dp(24), dp(12), dp(24), dp(4))
                addView(title, wide())
                note?.let { addView(it, wide(4)) }
                extra?.let { addView(it, wide(8)) }
            }
            val strip = art is WatcherStrip
            val scroll = ScrollView(host).apply {
                isFillViewport = true
                addView(HeroPage(host, art, main, null).apply {
                    minHero = if (strip) 0.12f else 0.22f
                    maxHero = when {
                        strip -> 0.24f
                        art is GateScene -> 0.32f
                        else -> 0.58f
                    }
                })
            }
            addView(scroll, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
            action?.let {
                addView(it, wide(8).apply { leftMargin = dp(20); rightMargin = dp(20); bottomMargin = dp(12) })
            }
        }

        fun enter() {
            if (!seen.add(leaf)) return
            post {
                if (!isAttachedToWindow) return@post
                when (art) {
                    is BarkerScene -> art.greet()
                    is GateScene -> art.reveal({}, {})
                }
            }
        }
    }

    private fun wide(top: Int = 0) = LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(top) }

    private fun title(text: String, chapter: String? = null) = host.heading(text).apply {
        textSize = 25f
        gravity = Gravity.CENTER_HORIZONTAL
        phrased()
        if (chapter != null) contentDescription = "$chapter。$text"
    }

    private fun note(text: String) = host.label(text, 16f, look.sub, bodyLeading = true).apply {
        gravity = Gravity.CENTER_HORIZONTAL
        phrased()
    }

    /** 言葉の途中で折り返さない。古い端末では、文言に入れた改行だけが効く。 */
    private fun TextView.phrased() {
        breakStrategy = android.graphics.text.LineBreaker.BREAK_STRATEGY_BALANCED
        if (Build.VERSION.SDK_INT >= 33) lineBreakWordStyle = android.graphics.text.LineBreakConfig.LINE_BREAK_WORD_STYLE_PHRASE
    }

    private fun next(text: String) = host.primaryButton(text) {
        pages.pulse()
        turnTo(pages.currentItem + 1)
    }.apply { tag = PRIMARY }

    private fun options(labels: List<String>, onPick: (Int, Button, List<Button>) -> Unit): Pair<LinearLayout, List<Button>> {
        val column = LinearLayout(host).apply { orientation = VERTICAL }
        lateinit var all: List<Button>
        all = labels.mapIndexed { i, text ->
            host.choiceButton(text) { onPick(i, all[i], all) }.apply { tag = text }
        }
        all.forEach { column.addView(it, wide(8)) }
        return column to all
    }

    private fun build(leaf: Scene): Page = when (leaf) {
        Scene.HOOK -> Page(leaf, BarkerScene(host, form, dark), title(Warden.WELCOME),
            note("管理人「キミの切符、\n子供料金にしておいたよ。」"),
            note("暮らしの常識を5問ずつ。Lv.100で園の外へ。"), next("もう子供じゃない"))
        Scene.CHOICE -> {
            val (list, all) = options(Worry.entries.map { it.choice }) { i, b, all -> choose(Worry.entries[i], b, all) }
            worry?.let { mark(all[it.ordinal], all) }
            all.forEach {
                if (tried) it.isEnabled = false else it.accessibilityHint("選んだ場面の1問目へ進みます")
            }
            Page(leaf, WatcherStrip(host, World.TONIC, form, dark), title("ヒヤッとしたのは、\nどんなとき？"),
                null, list, if (tried) next("1問目を見る") else null)
        }
        Scene.TRIAL -> trialPage()
        Scene.OUTCOME -> {
            val q = trial.question
            val gate = GateScene(host, (if (trial.correct) "1" else "0") + "----", 1)
            gate.lettering("1問め", 103f, 30f, 184f, 88f, 44f, type.words(World.GATE), hex("#FFF0B0"))
                .importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            val go = host.primaryButton("残り4問を解く") {
                store.finishOnboarding()
                host.startFromOnboarding()
            }.apply { tag = PRIMARY }
            val explanation = when {
                trial.legacy -> "更新前の採点記録です。現在の解説はこちらです。\n${q.explanation}"
                trial.correct -> q.explanation
                else -> "正解は「${q.answerText}」。\n${q.explanation}"
            }
            Page(leaf, gate, title(if (trial.correct) "最初の1問、正解！" else "これで、もう知っている1問"),
                note(explanation), note(q.everydayUse).apply { setTextColor(look.text) }, go)
        }
    }

    private fun trialPage(): Page {
        val strip = WatcherStrip(host, World.TONIC, form, dark)
        val later = host.quietButton("あとで試す") { cancelWait(); host.leaveOnboarding(later = true) }
        val (list, all) = options(trial.choices) { i, b, all ->
            later.visibility = View.INVISIBLE
            answer(i, b, all, strip)
        }
        if (tried) {
            all.forEach { it.isEnabled = false }
            if (!trial.legacy) all.getOrNull(trial.chosen)?.let {
                mark(it, all, if (trial.correct) "○ " else "× ", if (trial.correct) look.right else look.miss)
            }
            strip.react(trial.correct, false)
        }
        val prompt = title(trial.question.prompt, "今日の5問、1問目")
        val guide = note(if (trial.legacy) "更新前に回答済みです。" else "間違えてもレベルは下がりません。")
        // Leave the first answer in view on small screens with enlarged text.
        val guideBelow = resources.configuration.fontScale > 1.3f && !trial.legacy
        if (guideBelow) {
            prompt.textSize = 22f
            list.addView(guide, wide(6))
        }
        return Page(Scene.TRIAL, strip, prompt, guide.takeUnless { guideBelow }, list,
            if (tried) next("答え合わせを見る") else later)
    }

    private fun View.accessibilityHint(text: String) {
        accessibilityDelegate = object : AccessibilityDelegate() {
            override fun onInitializeAccessibilityNodeInfo(view: View, info: AccessibilityNodeInfo) {
                super.onInitializeAccessibilityNodeInfo(view, info)
                info.addAction(AccessibilityNodeInfo.AccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK, text))
            }
        }
    }

    // ---------- ページャー ----------
    private inner class PageBook : PagerAdapter() {
        override fun getCount() = Onboarding.reachable(worry != null, tried)
        override fun isViewFromObject(view: View, item: Any) = view === item
        override fun instantiateItem(container: ViewGroup, position: Int): Any =
            build(Scene.entries[position]).also { container.addView(it) }
        override fun destroyItem(container: ViewGroup, position: Int, item: Any) = container.removeView(item as View)
        // 答えで変わるページは作り直す。反応を見せている今のページだけは残す。
        override fun getItemPosition(item: Any): Int =
            if ((item as Page).leaf == Scene.entries[pages.currentItem]) POSITION_UNCHANGED else POSITION_NONE
    }

    /** 余韻の間に触れたら、待たずに進む。その指の動きは次のページへ渡さない。 */
    private inner class Pages : ViewPager(host) {
        private var swallowing = false

        override fun dispatchTouchEvent(e: MotionEvent): Boolean {
            val down = e.actionMasked == MotionEvent.ACTION_DOWN
            val now = wait
            if (down && now != null) {
                swallowing = true
                // 選んだ直後の二度押しでは、反応を飛ばさない。
                if (SystemClock.uptimeMillis() - now.from > 250) now.run()
                return true
            }
            if (down) swallowing = false
            return if (swallowing) true else super.dispatchTouchEvent(e)
        }
    }

    companion object { const val PRIMARY = "onboarding-primary" }
}
