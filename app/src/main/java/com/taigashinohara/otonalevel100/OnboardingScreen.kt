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
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.viewpager.widget.PagerAdapter
import androidx.viewpager.widget.ViewPager

/** 試しの1問。答えたあとは、今日の5問の1問目としてそのまま記録に残っている。 */
internal data class Trial(val question: Question, val order: List<Int>, val chosen: Int) {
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
    private var leaves = Onboarding.leaves(worry)
    private var tried = answered != null
    private val seen = mutableSetOf<Scene>()
    private var lastPraise = ""
    private var stale = false

    private val back = host.quietButton("もどる") { goBack() }
    private val skip = host.quietButton("スキップ") { cancelWait(); host.leaveOnboarding() }
    private val dots = WindowDots(host, Scene.entries.size, look)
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
        bar.addView(dots, LayoutParams(dp(96), dp(24)))
        bar.addView(skip, LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        for (b in listOf(back, skip)) {
            b.maxLines = 1
            b.setPadding(dp(4), dp(8), dp(4), dp(8))
            // 大きな文字でも、狭い画面の端で切れない大きさまでにとどめる。
            b.setTextSize(TypedValue.COMPLEX_UNIT_PX, minOf(b.textSize, dp(22).toFloat()))
        }
        addView(bar, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        addView(pages, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        addView(foot, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0))

        val first = store.onboardingPage.coerceIn(0, book.count - 1)
        // 途中から開いたとき、前のページの動きは済んだものとして扱う。
        leaves.take(first).forEach { seen += it }
        pages.adapter = book
        pages.addOnPageChangeListener(object : ViewPager.SimpleOnPageChangeListener() {
            override fun onPageScrolled(position: Int, offset: Float, px: Int) { dots.position = position + offset }
            override fun onPageSelected(position: Int) = arrived(position)
            override fun onPageScrollStateChanged(state: Int) { if (state == ViewPager.SCROLL_STATE_IDLE) refresh() }
        })
        pages.setCurrentItem(first, false)
        dots.position = first.toFloat()
        post { arrived(first) }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    fun setInsets(top: Int, bottom: Int) {
        setPadding(0, top, 0, 0)
        foot.layoutParams = foot.layoutParams.apply { height = bottom }
    }

    /** 端末の「戻る」も同じ道を通る。最初のページでは画面側が処理しない。 */
    fun goBack() {
        cancelWait()
        if (pages.currentItem > 0) turnTo(pages.currentItem - 1)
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
        val page = pages.findViewWithTag<Page>(leaves[position]) ?: return
        page.enter()
        if (touchExploring()) page.title.post {
            page.title.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null)
        }
    }

    private fun touchExploring() = host.getSystemService(AccessibilityManager::class.java)
        ?.let { it.isEnabled && it.isTouchExplorationEnabled } == true

    // ---------- 反応 → 余韻 → 遷移 ----------
    private fun linger(then: () -> Unit) {
        val base = if (touchExploring()) 4000 else 1100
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

    private fun praise(lines: List<String>): String =
        lines.filter { it != lastPraise }.random().also { lastPraise = it }

    /** 反応のあとに開くページだけ、見出し → 絵 → 補足の順に入れる。 */
    private fun openResult(leaf: Scene) {
        pages.findViewWithTag<Page>(leaf)?.hold()
        stale = true
        turnTo(leaves.indexOf(leaf))
        if (host.motionOff()) refresh()
    }

    /** 反応を見せ終えた質問ページを、答え済みの姿に作り直す。戻ったときに先へ進めるようにする。 */
    private fun refresh() {
        if (!stale) return
        stale = false
        book.notifyDataSetChanged()
    }

    private fun choose(picked: Worry, button: Button, all: List<Button>, note: TextView) {
        if (wait != null) return
        if (worry != picked) {
            worry = picked
            store.worry = picked
            leaves = Onboarding.leaves(picked)
            if (!tried) trial = freshTrial()
        }
        seen.removeAll { it.ordinal > Scene.CHOICE.ordinal }
        mark(button, all)
        react(button, note, praise(picked.praise), TouchCue.CORRECT)
        Sounds.play(host, Sfx.GRADUATE, volume = 0.4f, rate = 0.86f)
        book.notifyDataSetChanged()
        linger { openResult(Scene.MATCH) }
    }

    private fun answer(index: Int, button: Button, all: List<Button>, note: TextView, strip: WatcherStrip) {
        if (tried || wait != null) return
        tried = true
        trial = trial.copy(chosen = index)
        host.answerTrial(trial)
        val right = trial.correct
        all.forEach { it.isEnabled = false }
        mark(button, all, if (right) "○ " else "× ", if (right) look.right else look.miss)
        strip.react(right, true)
        react(button, note, praise(if (right) Onboarding.RIGHT else Onboarding.MISSED),
            if (right) TouchCue.CORRECT else TouchCue.STEP)
        if (right) Sounds.play(host, Sfx.CORRECT_A)
        book.notifyDataSetChanged()
        linger { openResult(Scene.OUTCOME) }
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

    private fun react(target: View, note: TextView, line: String, cue: TouchCue) {
        target.pulse(cue)
        host.bounce(target)
        note.text = line
        note.visibility = View.VISIBLE
        note.arrive(4f)
    }

    // ---------- ページ ----------
    /** 絵、見出し、補足、操作。どのページも同じ並び。 */
    private inner class Page(val leaf: Scene, val art: ArtStage, val title: TextView, val note: View?,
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
                    minHero = if (strip) 0.14f else 0.3f
                    maxHero = if (strip) 0.26f else 0.68f
                })
            }
            addView(scroll, LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
            action?.let {
                addView(it, wide(8).apply { leftMargin = dp(20); rightMargin = dp(20); bottomMargin = dp(12) })
            }
            if (leaf in seen) (art as? OnceScene)?.settle()
        }

        private var held = false

        fun hold() {
            if (host.motionOff()) return
            held = true
            listOfNotNull(title, art, note).forEach { it.alpha = 0f }
        }

        fun enter() {
            val fresh = seen.add(leaf)
            val lead = if (held) 220L else 0L
            if (held) listOfNotNull(title, art, note).forEachIndexed { i, v ->
                v.animate().alpha(1f).setStartDelay(lead + i * 150L).setDuration(200L).start()
            }
            held = false
            if (!fresh) return
            postDelayed({
                if (!isAttachedToWindow) return@postDelayed
                when (art) {
                    is OnceScene -> art.play()
                    is BarkerScene -> art.greet()
                    is GateScene -> art.reveal({}, {})
                }
                if (leaf == Scene.START) nudge()
            }, lead + if (lead > 0) 150L else 0L)
        }

        /** 次に押す場所を1回だけ知らせる。 */
        private fun nudge() { findViewWithTag<View>(PRIMARY)?.let(host::bounce) }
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

    private fun next(text: String = "次へ") = host.primaryButton(text) {
        pages.pulse()
        turnTo(pages.currentItem + 1)
    }.apply { tag = PRIMARY }

    /** 称賛が入る場所。出たときに他の要素が動かないよう、先に空けておく。 */
    private fun praiseLine() = host.label("", 16f, look.accent, bodyLeading = true).apply {
        gravity = Gravity.CENTER
        phrased()
        // 文字が大きいときは、選択肢を読める広さを優先して場所を空けない。
        val roomy = resources.configuration.fontScale <= 1.3f
        if (roomy) minLines = 2
        visibility = if (roomy) View.INVISIBLE else View.GONE
        accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
    }

    private fun options(labels: List<String>, onPick: (Int, Button, List<Button>) -> Unit): Pair<LinearLayout, List<Button>> {
        val column = LinearLayout(host).apply { orientation = VERTICAL }
        lateinit var all: List<Button>
        all = labels.mapIndexed { i, text ->
            host.choiceButton(text) { onPick(i, all[i], all) }.apply { tag = text }
        }
        all.forEach { column.addView(it, wide(8)) }
        return column to all
    }

    private fun build(leaf: Scene): Page {
        val words = type.words(World.TONIC)
        val numbers = type.numbers(World.TONIC)
        val mood = worry ?: Worry.UNSURE
        fun step(n: Int, s: Step) = Page(leaf, StepScene(host, n, words, numbers, dark),
            title(s.title, s.spoken), note(s.note), null, next())
        return when (leaf) {
            Scene.HOOK -> Page(leaf, BarkerScene(host, form, dark), title(Warden.WELCOME),
                note("管理人「キミの切符、\n子供料金にしておいたよ。」"), null, next("もう子供じゃない"))
            Scene.CHOICE -> {
                val line = praiseLine()
                val (list, all) = options(Worry.entries.map { it.choice }) { i, b, all -> choose(Worry.entries[i], b, all, line) }
                worry?.let { mark(all[it.ordinal], all) }
                all.forEach { it.accessibilityHint("選ぶと次のページへ進みます") }
                Page(leaf, WatcherStrip(host, World.TONIC, form, dark), title("ヒヤッとしたのは、\nどんなとき？"), null, list, line)
            }
            Scene.MATCH -> Page(leaf, MatchScene(host, mood.genres.map { GENRE_GLYPHS[Questions.categories.indexOf(it)] }
                .ifEmpty { listOf("？") }, words, numbers, dark), title(mood.match), note(mood.reason), null, next())
            Scene.GOAL -> Page(leaf, GoalScene(host, form, numbers, dark), title("1日5問で、\nめざせ大人レベル100"),
                note("暮らしの常識を、クイズと暗記カードで少しずつ。"), null, next())
            Scene.SCENE -> Page(leaf, PhraseScene(host, mood.phrase, words, dark), title("使う場面ごと、覚えられる"),
                note(mood.scene), null, next())
            Scene.STEADY -> Page(leaf, SteadyScene(host, form, dark), title("間違えても、\nレベルは下がらない"),
                note("何日か休んでも、そのままです。"), null, next())
            Scene.STEP1 -> step(1, Step.CHOOSE)
            Scene.STEP2 -> step(2, Step.READ)
            Scene.STEP3 -> step(3, Step.RISE)
            Scene.TRIAL -> trialPage()
            Scene.OUTCOME -> {
                val q = trial.question
                val right = "正解は「${q.choices[q.answerIndex]}」。"
                val gate = GateScene(host, (if (trial.correct) "1" else "0") + "----", 1)
                gate.lettering("1問め", 103f, 30f, 184f, 88f, 44f, type.words(World.GATE), hex("#FFF0B0"))
                    .importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                Page(leaf, gate,
                    title(if (trial.correct) "最初の1問、正解！" else "これで、もう知っている1問"),
                    note(if (trial.correct) q.explanation else right + q.explanation), null, next())
            }
            Scene.DAWN -> Page(leaf, DawnScene(host, form), title("Lv.100で、\n夢の遊園地の外へ"),
                note("管理人「やめろ。空の裂け目を見るな。」"), null, next())
            Scene.START -> {
                val line = praiseLine()
                val foot = LinearLayout(host).apply { orientation = VERTICAL }
                lateinit var go: Button
                go = host.primaryButton("残り4問を解く") {
                    if (wait == null) {
                        store.finishOnboarding()
                        react(go, line, praise(Onboarding.READY), TouchCue.REWARD)
                        Sounds.play(host, Sfx.MILESTONE)
                        linger { host.startFromOnboarding() }
                    }
                }.apply { tag = PRIMARY }
                foot.addView(line, wide()); foot.addView(go, wide(4))
                Page(leaf, PunchCardScene(host, words, numbers, dark), title("残り4問で、\n今日のぶんは完了"),
                    note("1〜2分で終わります。"), null, foot)
            }
        }
    }

    private fun trialPage(): Page {
        val strip = WatcherStrip(host, World.TONIC, form, dark)
        val line = praiseLine()
        val later = host.quietButton("あとで試す") { cancelWait(); host.leaveOnboarding(later = true) }
        val (list, all) = options(trial.choices) { i, b, all ->
            later.visibility = View.GONE
            answer(i, b, all, line, strip)
        }
        val foot = FrameLayout(host)
        if (tried) {
            all.forEach { it.isEnabled = false }
            all.getOrNull(trial.chosen)?.let {
                mark(it, all, if (trial.correct) "○ " else "× ", if (trial.correct) look.right else look.miss)
            }
            strip.react(trial.correct, false)
            foot.addView(next("答え合わせを見る"))
        } else {
            foot.addView(line, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
            foot.addView(later, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        }
        return Page(Scene.TRIAL, strip, title(trial.question.prompt, "試しに1問"), null, list, foot)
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
            build(leaves[position]).also { container.addView(it) }
        override fun destroyItem(container: ViewGroup, position: Int, item: Any) = container.removeView(item as View)
        // 答えで変わるページは作り直す。反応を見せている今のページだけは残す。
        override fun getItemPosition(item: Any): Int =
            if ((item as Page).leaf == leaves[pages.currentItem]) POSITION_UNCHANGED else POSITION_NONE
    }

    /** 余韻の間に触れたら、待たずに進む。その指の動きは次のページへ渡さない。 */
    private inner class Pages : ViewPager(host) {
        private var swallowing = false

        override fun dispatchTouchEvent(e: MotionEvent): Boolean {
            val down = e.actionMasked == MotionEvent.ACTION_DOWN
            val now = wait
            if (down && now != null) {
                swallowing = true
                // 選んだ直後の二度押しでは、称賛を飛ばさない。
                if (SystemClock.uptimeMillis() - now.from > 250) now.run()
                return true
            }
            if (down) swallowing = false
            return if (swallowing) true else super.dispatchTouchEvent(e)
        }
    }

    companion object { const val PRIMARY = "onboarding-primary" }
}
