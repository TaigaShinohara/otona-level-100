package com.taigashinohara.otonalevel100

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.net.Uri
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.AccessibilityDelegateCompat
import androidx.core.view.ViewCompat
import androidx.core.view.accessibility.AccessibilityNodeInfoCompat
import androidx.core.view.doOnLayout
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.time.LocalDate
import kotlin.random.Random
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Otona Level 100.
 * v0.25.0: recorded sound effects (docs/SOUND.md) replace the synthesized
 * chimes: answers, streaks, card flips, the result reveal and the owl.
 *
 * v0.24.1: the rest of the park — notices, the cheer screen, the calendar
 * leaf, memory cards, road signs and tab icons drawn in the same hand.
 *
 * v0.24.0: the park (ART_DIRECTION v3.0). Home and the daily set are a tonic
 * poster, review a fortune teller's booth, genres a midnight wheel, and the
 * result the park gate. Drawing lives in Retro*.kt; this file only arranges
 * it. Learning logic is unchanged.
 * v0.14.0: the home screen grows a bookshelf (concept D, chosen by the user
 * from a 4-concept board): one shelf per category, books in the category
 * colour fill in with the graduation ratio, empty slots stay as faint
 * outlines, and a completed category's last book turns gold. It replaces
 * the dots + mini bars (UX3-06) that showed the same data; percentages
 * remain available in the card's content description.
 * v0.13.0: celebration release (user request: praise the user much more,
 * with every delightful reaction available). Correct answers get rotating
 * verdicts and the warden’s reactions, a haptic tick, a soft
 * synthesized chime, a bounce on the winning button, a pop-in banner and a
 * popping "+N XP" label. Level-ups and perfect sets get a haptic fanfare
 * and a rising chime. The result screen celebrates in words at every score,
 * earned stars pop in one by one, the level-up pill pops, and the confetti
 * amount scales with the score. Wrong answers deliberately get none of it.
 * Adds the VIBRATE permission (the app's only permission).
 * v0.12.0: level design (design v1.3 §3.5) implemented. Every question now
 * carries a difficulty tag (1 easy / 2 normal / 3 hard; approved tagging
 * pass, 48/34/22). Daily new questions are picked by the level band's
 * difficulty mix with closest-difficulty fallback (SessionDesign.pickNew),
 * and the daily set is ordered into the wave — review opener, new questions,
 * the hardest at position 4, review closer (SessionDesign.orderWave) —
 * instead of a plain shuffle. The XP curve is smoothed to the title bands
 * (+20 XP per band, 10,350 total) and a stored level floor guarantees a
 * curve change never lowers an existing level. A title change on level-up
 * gets its own line on the result screen (the milestone treatment).
 * v0.11.0: UX review round 3 fixes (docs/UX_REVIEW_v0-10-0.md; verdict was
 * pass with recommendations). All six recommendations resolved: level-bar
 * fill is gold on every screen (UX3-04), card questions no longer repeat
 * their prompt/figure above the card (UX3-02), the question header states
 * the category once (UX3-03), the category rate is the bar plus exact
 * counts only (UX3-01), the review mechanics text shows in full once and
 * then behind a toggle (UX3-05), and Home gains the small category-balance
 * dots + mini bars the design specifies (UX3-06). Plus three light
 * optionals: no duplicated Lv/title line on a level-up result (UX3-08),
 * the categories footer wording matches what is counted (UX3-10), and the
 * mascot gets a pale outline so its silhouette reads on the midnight
 * card (UX3-11).
 * v0.10.0: recolour to Midnight + Gold (ART_DIRECTION v2.1, user picked
 * proposal A2 on 2026-11-25). Brand green/blue/yellow replaced by midnight
 * navy #22355E / deep shade #182747 / gold #C9A86A; correct-feedback green
 * stays as a semantic colour; the social category colour moves to teal so
 * it no longer reads as the old brand green. Mascot recoloured to match.
 * v0.2.0: UX review fixes (bar animation, gold reserved for level-up, session
 * persistence, shuffled choices, graduation box condition, due-review entry,
 * four font tiers, category mini bars, decluttered home, fixed next footer).
 * v0.3.3: UX review v0.3.2 must-fixes — IR2-1 local calendar day (was UTC,
 * which rolled over at 09:00 JST), IR2-2 graduation now leaves the review
 * pool with spot-check reappearance in the daily set; bundled small fixes:
 * IR2-7 darker yamabuki accent, IR2-8 blur radius in dp, IR2-11 production
 * memo removed from a question, IR2-12 weak-session label shows real count.
 * v0.3.2: principle revision from the Simple Glass chat — colour comes
 * through the glass as light; surfaces are not painted. Category chips and
 * the quiz pill are glass again; category colour remains only in functional
 * points (glyph, dot, progress fill).
 * v0.3.1: fixes from on-device screenshots (via the Simple Glass chat, user
 * approved): status-bar insets in both modes, category bars show the solved
 * ratio in per-category accent colours with glyph chips, the secondary button
 * no longer reads as disabled, tint/accent points added against monotony.
 * v0.3.0: Simple Glass applied app-wide (skill v1.1 canonical values).
 * v0.9.0: full bug-fix pass (user report + audit). Main fix: tabs were dead
 * during a session (showQuestion disabled them and onTabClicked early-returned)
 * — tabs now work mid-session and never discard the saved session implicitly.
 * Audit fixes: off-schedule correct answers no longer earn XP (level farming
 * via repeated genre challenges), the review screen/session now include
 * spot-check-due questions, a short daily set still gets its card, an
 * all-graduated pool falls back to a practice set instead of bouncing tabs,
 * corrupted per-question state can no longer crash stateFor, an emptied
 * restored session is dropped cleanly, and the no-parking sign's slash is
 * filled again (paint style leak in SignView).
 * v0.8.1: cross-model source check (pipeline step 3, Gemini) ran on the keigo
 * pilot batch: 16 OK, 4 flagged. keigo12 replaced (its "correct" answer had
 * divided opinion), explanations of keigo13/14/19 softened/corrected.
 * v0.8.0: question pool 20 -> 104 (user's request) — the keigo pilot batch
 * (keigo5-24, docs/問題データ_パイロット_敬語20.md) plus 16 new questions in
 * each other category, and three more code-drawn signs (noparking / speed /
 * oneway). Note: the pilot's cross-model source check (pipeline step 3) is
 * still pending; treat those 20 as pre-verification content.
 * v0.7.0: figure questions (user's request) — questions whose type needs a
 * picture now draw it in code (SignView in Art.kt): the three sign questions
 * show the actual sign (stop / arrow / warning diamond) and their prompts
 * became "この標識の意味は？". Question.figure carries the figure key.
 * v0.6.0: genre challenge (user's request) — tapping a category starts a
 * session of only that genre (due first, then new, then seen; graduated fill
 * the rest), and each category shows its completion rate (graduated share)
 * as a big % and bar. Genre sessions do not mark the daily set as done.
 * v0.5.0: drawn artwork everywhere (user: "make it exciting with
 * illustrations, shapes and icons") — a drawn owl mascot with a daily speech
 * bubble on Home, confetti + star row on the result, drawn category
 * pictograms (bubble / heart / glyph / sign / coin) and tab icons. All
 * vector-drawn in Art.kt; no image assets.
 * v0.4.0: full visual redesign to a Duolingo-style UI (user's direction;
 * ART_DIRECTION v2.0 supersedes the glass direction for this app): flat vivid
 * colours, chunky 3D-edge buttons, green unit-header home card, coloured
 * category units, green/red tint feedback banners, night-theme dark mode.
 * Logic (XP, Leitner, sessions) is unchanged from v0.3.3.
 */
class MainActivity : ComponentActivity() {
    private companion object {
        /** 案内で選んだ困りごとを優先して出す、日課の回数。約2週間。 */
        const val WORRY_SETS = 14
        /** 久しぶりの人を迎える日数。 */
        const val LONG_AWAY = 7
        /** 「次へ」と同じ位置に「とばす」が出る。続けて押した2回目を受け付けない時間。 */
        const val SKIP_GUARD_MS = 500L
    }

    // ---------- Look: four worlds, one per place (ART_DIRECTION v3.0) ----------
    private val dark: Boolean by lazy {
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
    }
    private val type by lazy { Lettering(this) }
    /** The world on screen now. Every shared part below takes its colours from here. */
    internal var look: Look = Look.of(World.TONIC, dark = false)
        private set
    private var watcher: WatcherStrip? = null
    private var topInset = 0
    private var bottomInset = 0
    private lateinit var tabBar: LinearLayout
    /** 初回の案内を見ている間だけ入っている。 */
    private var onboarding: OnboardingScreen? = null
    private var onTopInset: (Int) -> Unit = {}
    private var feedbackEpoch = 0

    private fun stopFeedback() {
        feedbackEpoch++
        Sounds.stop()
    }

    private var renderedDay = ProgressStore.today()
    private var onNewDay: (() -> Unit)? = null

    private fun refreshDate() {
        val day = ProgressStore.today()
        if (day == renderedDay) return
        renderedDay = day
        book.visited(day)
        onNewDay?.invoke()
    }

    private val ringerWatcher = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == AudioManager.RINGER_MODE_CHANGED_ACTION) Music.followRinger(this@MainActivity)
            else refreshDate()
        }
    }

    override fun onResume() {
        super.onResume()
        registerReceiver(ringerWatcher, IntentFilter(AudioManager.RINGER_MODE_CHANGED_ACTION).apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        })
        refreshDate()
        Music.start(this)
    }

    override fun onPause() {
        unregisterReceiver(ringerWatcher)
        stopFeedback()
        Music.pause()
        super.onPause()
    }

    override fun onDestroy() {
        if (isFinishing) Music.release()
        super.onDestroy()
    }

    private var pickedGenre = 0

    // Font tiers (UX IR-8): heading / body / small. Numerals belong to the artwork.
    private val largeText get() = resources.configuration.fontScale > 1.3f
    private val sizeHead = 22f
    private val sizeBody = 16f
    private val sizeSmall = 14f

    private lateinit var root: FrameLayout
    private lateinit var content: FrameLayout
    private lateinit var tabButtons: List<Button>
    private val store by lazy { ProgressStore(this) }

    // Session state (persisted via ProgressStore after every step, IR-4)
    private data class SItem(val q: Question, val order: List<Int>, val choices: List<String>, val answerIndex: Int)
    private var sItems: List<SItem> = emptyList()
    private var sIndex = 0
    private var sCorrect = 0
    private var sXp = 0
    private var sStreak = 0
    private var sStartXp = 0
    private var sStartLevel = 1
    private var sMode = 0 // 0 daily, 1 weak-only, 2 due-review, 3 genre challenge
    private var sAnswered = false
    private var sCardRevealed = false
    private var sChosen = -1
    private var sCounted = false
    private var sLastAnswerDay: Long? = null
    private var sReactions: Set<String> = emptySet()
    private var sCurrentReaction: String? = null
    private var sRecallId: String? = null
    private var sIndependent = false
    private var sPractice = false
    private var sExtra = false
    private var sShownAt = -SKIP_GUARD_MS
    // Result-screen growth (v0.17.0): per-item correctness and the
    // per-category graduated counts as they were when the session started.
    private var sResults = CharArray(0)
    private var sStartGrads: List<Int> = emptyList()
    private var showingResult = false
    // 端末AI（v0.22.0）：結果画面の「ひとこと」。生成は端末AIに任せ、
    // 使えない端末では枠ごと出さない（管理人の台詞がそのまま残る）。
    private val aiScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val onDeviceAi by lazy {
        OnDeviceAi(MlKitOnDeviceClient(), { store.aiStatusCache }, { store.aiStatusCache = it })
    }
    private var sAiComment: String? = null
    private var sAiRequested = false
    private val backToHome = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() { onboarding?.goBack() ?: showScreen(0) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        onBackPressedDispatcher.addCallback(this, backToHome)
        root = FrameLayout(this)

        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content = FrameLayout(this)
        column.addView(content, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        // The tab bar is the one fixture shared by all four worlds.
        val tabSide = dp(if (resources.configuration.screenWidthDp < 350) 4 else 16)
        tabBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(tabSide, dp(8), tabSide, dp(8))
            setBackgroundColor(Park.TEAL)
        }
        val names = listOf("ホーム", "復習", "カテゴリ")
        tabButtons = names.mapIndexed { i, name ->
            Button(this).apply {
                text = name
                foreground = focusRing()
                textSize = tabTextSizeSp()
                typeface = type.words(World.TONIC)
                maxLines = 1
                gravity = Gravity.CENTER
                background = null
                parkPress()
                // アイコンは文字の上。横に置くと、文字を大きくしたとき「カテゴリ」が途中で割れる。
                setCompoundDrawables(null, tabIcon(i, Park.CREAM), null, null)
                compoundDrawablePadding = dp(2)
                setPadding(dp(4), dp(6), dp(4), dp(6))
                setOnClickListener { onTabClicked(i) }
            }
        }
        tabButtons.forEachIndexed { i, b ->
            tabBar.addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                if (i > 0) leftMargin = dp(8)
            })
        }
        column.addView(tabBar, matchWrap())
        root.addView(column, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        setContentView(root)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = false

        // Edge-to-edge: the tab bar runs under the navigation bar, and the
        // artwork runs under the status bar. Each screen places its own
        // content below [topInset].
        column.setOnApplyWindowInsetsListener { v, insets ->
            val l: Int; val t: Int; val r: Int; val b: Int
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val edges = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                l = edges.left; t = edges.top; r = edges.right; b = edges.bottom
            } else {
                @Suppress("DEPRECATION")
                run {
                    l = insets.systemWindowInsetLeft; t = insets.systemWindowInsetTop
                    r = insets.systemWindowInsetRight; b = insets.systemWindowInsetBottom
                }
            }
            v.setPadding(l, 0, r, 0)
            tabBar.setPadding(tabSide, dp(8), tabSide, dp(8) + b)
            topInset = t
            bottomInset = b
            onTopInset(t)
            insets
        }
        root.requestApplyInsets()
        // Start sound decoding after the first frame. Early taps can still initialise it.
        root.postOnAnimation { root.post { if (!isDestroyed) Sounds.load(applicationContext) } }

        book.visited(ProgressStore.today())
        book.used(store.usedIds().size)
        rememberWorry()
        val saved = store.loadSession()
        if (store.needsOnboarding) {
            // 試しの1問に答えたあとで閉じた場合は、そのセットも一緒に戻す。
            if (saved != null && saved.items.isNotEmpty()) restoreSession(saved)
            showOnboarding()
        } else if (saved != null && saved.items.isNotEmpty()) {
            restoreSession(saved)
            when {
                // All saved questions vanished from the pool (data update):
                // drop the stale session instead of showing an empty result.
                sItems.isEmpty() -> { store.clearSession(); showScreen(0) }
                sIndex < sItems.size -> showQuestion()
                else -> showResult()
            }
        } else {
            showScreen(0)
        }
    }

    private fun matchWrap(top: Int = 0) = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(top) }

    private fun column(side: Int = 20, top: Int = 0, bottom: Int = 0) = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(side), dp(top), dp(side), dp(bottom))
    }

    private fun solid(color: Int, radius: Int, stroke: Int? = null, strokeDp: Int = 0): GradientDrawable =
        GradientDrawable().apply {
            cornerRadius = dp(radius).toFloat(); setColor(color)
            if (stroke != null) setStroke(dp(strokeDp), stroke)
        }

    // A foreground ring survives state changes such as skip → next and tab selection.
    private fun focusRing() = StateListDrawable().apply {
        val outer = solid(Color.TRANSPARENT, 8, Park.TEAL, 4)
        val inner = solid(Color.TRANSPARENT, 6, Park.CREAM, 2)
        addState(intArrayOf(android.R.attr.state_focused), LayerDrawable(arrayOf(outer, inner)).apply {
            setLayerInset(1, dp(2), dp(2), dp(2), dp(2))
        })
    }

    private fun pressable(normal: Drawable, pressed: Drawable) = StateListDrawable().apply {
        addState(intArrayOf(android.R.attr.state_pressed), pressed)
        addState(intArrayOf(), normal)
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun reduceMotion(): Boolean = motionOff()

    private fun onTabClicked(index: Int) {
        val tab = tabButtons[index]
        if (!tab.isSelected || showingResult || watcher != null) {
            tab.pulse()
            bounce(tab)
        }
        showScreen(index)
    }

    /** 文字倍率を掛けたあとも、タブ1個の幅に4文字が1行で収まる大きさ。 */
    private fun tabTextSizeSp(): Float = when {
        resources.configuration.fontScale >= 1.8f && resources.configuration.screenWidthDp < 350 -> 10f
        resources.configuration.fontScale >= 1.8f -> 11f
        resources.configuration.fontScale >= 1.3f -> 12f
        else -> 13f
    }

    private fun tabIcon(index: Int, color: Int): Drawable {
        val icon = TabIconDrawable(index, color)
        val size = dp(26)
        icon.setBounds(0, 0, size, size)
        return icon
    }

    /** 答える前は「とばす」。答えたあとは「次へ」か「結果を見る」。 */
    private fun advanceLabel(): String = when {
        // 誤答にならないことは、最初のセットの間だけ添える。
        !sAnswered && store.sessionsDone > 0 -> "とばす"
        !sAnswered && largeText -> "とばす（誤答なし）"
        !sAnswered -> "とばす\n間違えたことにはなりません"
        sIndex + 1 < sItems.size -> "次へ"
        sMode == 0 && sLastAnswerDay == ProgressStore.today() && store.dueTicket(ProgressStore.today()) != null -> "昨日の切符を開く"
        else -> "結果を見る"
    }

    private fun selectTab(index: Int) {
        tabButtons.forEachIndexed { i, b ->
            val selected = i == index
            val ink = if (selected) Park.TEAL else Park.CREAM
            b.isSelected = selected
            b.setTextColor(ink)
            b.setCompoundDrawables(null, tabIcon(i, ink), null, null)
            b.background = if (selected) solid(Park.MUSTARD, 28) else null
        }
    }

    private fun showScreen(index: Int) {
        if (showingResult) store.clearSession()
        showingResult = false
        backToHome.isEnabled = index != 0
        selectTab(index)
        when (index) {
            1 -> showReview()
            2 -> showCategories()
            else -> showHome()
        }
    }

    /** Switch worlds: call before building a screen, so its parts pick up the colours. */
    private fun enter(world: World, question: Boolean = false) {
        look = Look.of(world, dark, question)
        watcher = null
    }

    private fun setContent(view: View, ground: Int = look.bg, inset: (Int) -> Unit) {
        stopFeedback()
        onNewDay = null
        content.removeAllViews()
        content.addView(view)
        root.setBackgroundColor(ground)
        onTopInset = inset
        inset(topInset)
        val darkIcons = !look.lightStatusIcons
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val flag = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
            window.insetsController?.setSystemBarsAppearance(if (darkIcons) flag else 0, flag)
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = if (darkIcons)
                window.decorView.systemUiVisibility or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
            else window.decorView.systemUiVisibility and View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR.inv()
        }
    }

    private fun setPage(page: HeroPage, hero: ArtStage, actions: View) {
        val changed = content.childCount > 0
        val outer = column(side = 0)
        outer.addView(ScrollView(this).apply { isFillViewport = true; addView(page) },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        outer.addView(actions, matchWrap(8).apply {
            leftMargin = dp(20); rightMargin = dp(20); bottomMargin = dp(12)
        })
        setContent(outer) { hero.topInset = it }
        if (changed) when (hero) {
            is TonicScene -> hero.greet()
            is BarkerScene -> hero.greet()
            is FortuneScene -> hero.lightBall()
        }
    }

    // ---------- Level meter: a bar, or a row of light bulbs at the gate ----------
    private inner class LevelBar(private val levelLabel: TextView? = null, bulbs: Boolean = false) {
        val root = LevelMeter(this@MainActivity, look, bulbs)
        fun describeLevel(level: Int, questionsLeft: Int) {
            levelLabel?.text = "Lv. $level"
            root.contentDescription = levelDescription(level, questionsLeft)
        }
        fun set(progress: Int) { root.progress = progress / 100f }
        // The old level owns the fill to 100%. Switch labels only when the meter rolls over.
        fun animate(from: Int, to: Int, leveledUp: Boolean, updateLabel: () -> Unit = {}) {
            if (reduceMotion() || (!leveledUp && from == to)) {
                updateLabel()
                set(to)
                return
            }
            fun fill(start: Int, end: Int, ms: Long, done: () -> Unit) {
                set(start)
                ValueAnimator.ofInt(start, end).apply {
                    duration = ms
                    addUpdateListener { set(it.animatedValue as Int) }
                    addListener(object : AnimatorListenerAdapter() {
                        override fun onAnimationEnd(animation: Animator) = done()
                    })
                    start()
                }
            }
            if (leveledUp) {
                fill(from, 100, 175) {
                    updateLabel()
                    levelLabel?.let { bounce(it) }
                    fill(0, to, 145) {}
                }
            } else {
                updateLabel()
                fill(from, to, 240) {}
            }
        }
    }

    private fun levelDescription(level: Int, questionsLeft: Int) =
        if (level == LevelSystem.MAX_LEVEL) "レベル$level。最高レベル到達"
        else if (store.waitingAtExit) "レベル$level。" + goal(level, store.allStates())
        else "レベル$level。次のレベルまであと約${questionsLeft}問"

    private fun approxQuestionsLeft(xp: Int): Int =
        (LevelSystem.xpToNextLevel(xp, store.levelFloor) + LevelSystem.XP_NEW_CORRECT - 1) / LevelSystem.XP_NEW_CORRECT

    /** Current level with the never-decrease floor (design v1.3 §3.5). */
    private fun currentLevel(xp: Int = store.xp): Int {
        val lv = store.levelFor(xp)
        if (lv > store.levelFloor) store.levelFloor = lv
        return lv
    }

    private fun owlForm(level: Int) = OwlForm(OwlGrowth.stageForLevel(level), store.evolutionPath, level)

    // ---------- Home (G): the tonic fills up towards the next level ----------
    // Preview and launch use the same draw until the learning state changes.
    private fun dailySet(today: Long, states: Map<String, ReviewLogic.State>,
                         reviews: SessionDesign.ReviewQueue, size: Int): List<Question> {
        if (store.sessionsDone == 0 && states.isEmpty()) {
            store.worry?.firstSet(size)?.let { return it }
        }
        // 昨日の切符は日課の最後に思い出す。同じ問題を途中で先に出さない。
        val ticket = store.dueTicket(today)
        val due = reviews.copy(required = reviews.required - setOfNotNull(ticket))
        val returning = store.lastDailyDay >= 0 && today - store.lastDailyDay >= 2
        // 最初のセットは、案内で選んだ困りごとのジャンルだけから出す。季節の問題は次から。
        val genres = store.worry?.genres.orEmpty().takeIf { store.sessionsDone == 0 }.orEmpty()
        val seasonal = if (genres.isEmpty()) Seasonal.activeOn(LocalDate.ofEpochDay(today))?.first?.questionIds
            .orEmpty().mapNotNull(Questions::byId) else emptyList()
        val pool = if (genres.isEmpty()) Questions.all else Questions.all.filter { it.category in genres }
        val picked = SessionDesign.pickDaily(pool, states, due, seasonal, size,
            currentLevel(), store.sessionsDone, returning, Random(today * 31 + store.sessionsDone),
            must = MustKnow.ids,
            worries = store.worry?.genres.orEmpty().takeIf { store.sessionsDone < WORRY_SETS }.orEmpty())
        val first = store.deferredTrialId?.let(Questions::byId)?.takeIf { it.id !in states } ?: return picked
        return (listOf(first) + picked.filterNot { it.id == first.id }).take(size)
    }

    private fun voice(line: String) = label("管理人「$line」", sizeBody, look.text, bodyLeading = true)

    private fun verdict() = heading(Warden.VERDICT, Park.TEAL).apply {
        background = solid(Park.CREAM, 6, Park.MUSTARD, 2)
        setPadding(dp(12), dp(8), dp(12), dp(8))
        gravity = Gravity.CENTER
    }

    /** 次に目指すもの。Lv.99からは、レベルの代わりに覚えた数で伝える。 */
    private fun goal(level: Int, states: Map<String, ReviewLogic.State>): String? {
        val learned = MustKnow.remembered(states)
        val left = MustKnow.ids.size - learned
        return when {
            level == LevelSystem.MAX_LEVEL - 1 && learned < MustKnow.EXIT ->
                "出口まで、覚える必修はあと${MustKnow.EXIT - learned}問"
            level < LevelSystem.MAX_LEVEL -> null
            left > 0 -> "次の目標　必修をあと${left}問覚える"
            else -> {
                val rest = Questions.all.count { q -> states[q.id]?.let(ReviewLogic::isGraduated) != true }
                if (rest > 0) "次の目標　全${Questions.all.size}問まで、あと${rest}問" else "全${Questions.all.size}問を覚えた"
            }
        }
    }

    /** レベルは解いた量。大人になった日には、覚えた量も伝える。 */
    private fun mustKnowCount(): View {
        val total = MustKnow.ids.size
        val done = MustKnow.remembered(store.allStates())
        return column(side = 0).apply {
            addView(heading(if (done == 0) "必修${total}問は、これから。" else "必修${total}問中　${done}問を覚えた", look.accent))
            if (done in 1 until total) addView(label("残りは、これからの日課で。", sizeBody, look.text))
        }
    }

    private val book by lazy { NotebookStore(this) }

    private fun notebookButton(target: (() -> String?)? = null, label: String? = null, quiet: Boolean = false): Button {
        fun title() = label ?: when {
            book.seen.isEmpty() -> "落としもの　らくがきちょうを開く"
            book.available(currentLevel()).any { it.id !in book.seen } -> "らくがきちょう　新しい書き込み"
            else -> "らくがきちょう　続きから読む"
        }
        lateinit var entry: Button
        val decorated = label == null || label == "仲間の最後のページを開く"
        fun refresh() {
            if (!decorated) return
            entry.text = title()
            val unread = book.available(currentLevel()).any { it.id !in book.seen }
            val icon = BookIcon(unread).apply { setBounds(0, 0, dp(42), dp(42)) }
            entry.setCompoundDrawablesRelative(icon, null, null, null)
        }
        val open: () -> Unit = {
            val next = target?.invoke() ?: book.suggestion(currentLevel())?.id
            val practice: ((Boolean) -> Unit)? = if (store.loadSession()?.counted == false) null else { short ->
                if (short) requestSession(0, size = 3) else showScreen(1)
            }
            NotebookScreen(this, book, currentLevel(), practice).apply {
                setOnDismissListener { refresh() }
                open(next)
            }
        }
        entry = if (quiet) quietButton(title(), open) else secondaryButton(title(), open)
        if (decorated) {
            entry.compoundDrawablePadding = dp(8)
            entry.setTextColor(Park.TEAL)
            entry.background = pressable(solid(hex("#F6E3AF"), 6, Park.TEAL, 2), solid(Park.MUSTARD, 6))
            refresh()
        }
        return entry
    }

    private fun showHome() {
        enter(World.TONIC)
        val xp = store.xp
        val level = currentLevel(xp)
        val today = ProgressStore.today()
        val doneToday = store.lastDailyDay == today
        val saved = store.loadSession()
        val form = owlForm(level)

        val hero = TonicScene(this, form, LevelSystem.progressInLevel(xp, store.levelFloor),
            type.numbers(World.TONIC), dark)
        hero.contentDescription = levelDescription(level, approxQuestionsLeft(xp)) +
            "。管理人のフクロウ。現在の姿は${OwlGrowth.stageName(form.stage, form.path)}"

        val actions = column(side = 0)
        val main = column(top = 14, bottom = 12)
        val warden = Warden.at(level)
        val firstVisit = store.totalAnswered == 0 && level == 1 && saved == null
        val extra = saved?.takeIf(::isExtra)
        // 終えた日は、称号より先に終わったことを伝える。
        main.addView(heading(when {
            firstVisit -> Warden.WELCOME
            extra != null -> "今日の日課は完了。"
            doneToday && (saved == null || saved.counted) ->
                // 大きな文字で「また明／日。」と割れないよう、文の切れ目で改行する。
                if (resources.configuration.fontScale >= 1.3f) "今日はここまで。\nまた明日。" else "今日はここまで。また明日。"
            else -> warden.title
        }).apply {
            if (firstVisit) {
                gravity = Gravity.CENTER_HORIZONTAL
                breakStrategy = android.text.Layout.BREAK_STRATEGY_BALANCED
            }
        }, matchWrap())
        // 管理人の一言は一つだけ。休んだあとと、昨日の続きがある日は、園の仲間が迎える。
        val away = if (store.lastDailyDay >= 0) today - store.lastDailyDay else 0
        main.addView(if (away >= LONG_AWAY) label("ひまわり「おかえり！ レベルも記録も、そのままだよ」", sizeBody, look.text, bodyLeading = true)
        else if (away == 1L && !firstVisit) label(store.opening(today), sizeBody, look.text, bodyLeading = true)
        else voice(when {
            firstVisit -> "大人になりたい？ 夢の遊園地から出てみせてよ。"
            book.seen.isEmpty() -> warden.home
            warden == Warden.ALERT -> "キミ、最近……誰かと話してる？"
            warden == Warden.TEMPT -> "そのノートと、この特別なお菓子、交換しない？"
            warden == Warden.HOSTILE && "decoy" in book.seen -> "あの落書き帳……全部ボクの似顔絵じゃないか！"
            warden == Warden.FRACTURE -> "誰だ……誰がお前にそんなことを教えた？"
            else -> warden.home
        }))
        val states = store.allStates()
        if (store.deferredTrialId != null && saved == null)
            main.addView(label("3問でも5問でも、保留した1問から始まります。", sizeBody, look.text))
        if (saved != null && !saved.counted && saved.index < saved.items.size) {
            if (largeText) {
                val step = saved.positionLabel()
                main.addView(label("全${saved.items.size}問・${saved.index + 1}問目の$step", sizeSmall, look.sub))
            }
            actions.addView(mainOrExtra(extra != null, resumeLabel(saved)) { resumeSavedSession() }, matchWrap(6))
            actions.addView(quietButton(when {
                largeText -> "新しく5問を始める"
                doneToday -> "おかわりを新しくはじめる"
                else -> "今日の5問を新しくはじめる"
            }) { requestSession(0) }, 0, matchWrap())
        } else {
            actions.addView(mainOrExtra(doneToday, if (doneToday) "おかわり5問" else "今日の5問をはじめる") { requestSession(0) }, matchWrap(6))
            val shortSet = quietButton(if (doneToday) "おかわり3問" else "かるく3問") {
                requestSession(0, size = 3)
            }.apply {
                contentDescription = if (doneToday) "時間がなければ、3問だけおかわりする" else "時間がなければ、3問だけ始める"
            }
            actions.addView(pairedActions(shortSet, soundToggle()), 0, matchWrap())
        }

        val rest = column()
        // 初めての人にだけ、安心して始められることを伝える。以後は「掟」で読める。
        if (store.totalAnswered == 0) rest.addView(label("間違えてもレベルは下がりません。", sizeSmall, look.sub))
        // 帳面は、新しい書き込みがある日だけ出す。続きは園の案内から読める。
        val newPages = store.notebookFound && book.available(level).any { it.id !in book.seen }
        // 絵が途中で切れないように、低い画面では棚を、練習の予定がある日は帳面を最初の画面に出さない。
        val room = resources.configuration.run { screenHeightDp / fontScale }
        val low = room < 720
        val practiceDue = (doneToday || saved != null && !saved.counted) &&
            store.scheduled(Questions.pool.filter { it.id in states }, today).isNotEmpty()
        val bannerShown = newPages && room >= 560 && !practiceDue
        if (bannerShown) rest.addView(notebookButton(), matchWrap(6))
        val baseStates = Questions.all.mapNotNull { states[it.id] }
        val graduated = baseStates.count(ReviewLogic::isGraduated)
        val progress = "覚えた ${graduated}問　練習中 ${baseStates.size - graduated}問"
        val rates = Questions.categories.map { cat ->
            val qs = Questions.all.filter { it.category == cat }
            if (qs.isEmpty()) 0f else qs.count { it.id in states } / qs.size.toFloat()
        }
        val shelf = column(side = 0).apply {
            foreground = focusRing()
            isFocusable = true
            contentDescription = "$progress。カテゴリを開く"
            parkPress()
            setOnClickListener { pulse(); showScreen(2) }
        }
        if (!low) shelf.addView(BottleShelf(this, rates, type.words(World.TONIC), dark).apply {
            onGenre = { index ->
                pickedGenre = index
                pulse()
                showScreen(2)
            }
            maxHeight = dp((resources.configuration.screenHeightDp - 540).coerceIn(96, 212))
        }, matchWrap())
        if (baseStates.isNotEmpty()) shelf.addView(caption(progress).apply {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, 0, matchWrap())
        if (shelf.childCount > 0) rest.addView(shelf, matchWrap(16))

        // 変装は結果画面で選ぶ。あとから変えるときは、フクロウか園の案内から。
        val branches = OwlGrowth.canBranch(level)
        if (branches) hero.place(View(this).apply {
            isClickable = true
            isFocusable = true
            contentDescription = "管理人のフクロウ。タップで変装を指定できます"
            isSoundEffectsEnabled = false
            setOnClickListener { pulse(); chooseDisguise(form) }
        }, 42f, 112f, 220f, 290f)

        val guide = quietButton("園の案内") {
            notice("園の案内") { close ->
                val remembered = MustKnow.remembered(states)
                addView(label("覚えた必修　$remembered / ${MustKnow.ids.size}問", sizeBody, look.text))
                if (level < LevelSystem.MAX_LEVEL)
                    addView(label("${MustKnow.EXIT}問覚えると、Lv.100の出口が開きます。", sizeSmall, look.sub))
                Seasonal.activeOn(LocalDate.ofEpochDay(today))?.let { (event, window) ->
                    addView(secondaryButton("今日は何の日　${event.name}") {
                        close(); showSeason(event, window.second, today)
                    }, matchWrap(10))
                }
                addView(secondaryButton("夢の遊園地の掟") { close(); showRules(warden) }, matchWrap(10))
                if (branches) addView(secondaryButton("管理人の変装") { close(); chooseDisguise(form) }, matchWrap(10))
                // 独り言は、1セット終えてから。準備（受け取り）は、この画面からだけ。
                if (store.sessionsDone > 0) addView(secondaryButton("管理人の独り言") {
                    close()
                    backToHome.isEnabled = true
                    showAiDiagnostics()
                }, matchWrap(10))
                if (store.notebookFound && !bannerShown) addView(notebookButton(), matchWrap(10))
                addView(secondaryButton("記録の控え") { close(); showBackup() }, matchWrap(10))
                addView(quietButton("閉じる") { close() }, matchWrap(4))
            }
        }
        val learned = Questions.pool.filter { it.id in states }
        val reviews = reviewQueue(today, states)
        val courseTicket = store.dueTicket(today)
        if (learned.isNotEmpty()) {
            val daily = when {
                extra != null && extra.answered && extra.index == extra.items.lastIndex -> "おかわり　最後の解説"
                extra != null -> "おかわり　残り${extra.items.size - extra.index - if (extra.answered) 1 else 0}問"
                saved != null && !saved.counted && saved.mode == 0 && saved.answered && saved.index == saved.items.lastIndex -> "日課　最後の解説"
                saved != null && !saved.counted && saved.mode == 0 -> "日課　残り${saved.items.size - saved.index - if (saved.answered) 1 else 0}問"
                doneToday -> null // 見出しで伝えている。
                else -> {
                    val count = dailySet(today, states, reviews, 5).count { it in reviews.questions }
                    val included = if (count > 0) "（復習${count}問を含む）" else ""
                    val finale = if (courseTicket == null) "" else "＋ 昨日の切符1枚"
                    "今日のコース　5問$included$finale"
                }
            }
            daily?.let { main.addView(label(it, sizeSmall, look.sub)) }
        }
        goal(level, states)?.let { main.addView(label(it, sizeBody, look.text)) }
        if (saved != null && !saved.counted && saved.index < saved.items.size)
            main.addView(soundToggle(), matchWrap(4))
        if (learned.isNotEmpty()) {
            fun practiceTitle(): String {
                val now = ProgressStore.today()
                val count = store.scheduled(learned, now).size
                return if (count > 0) "思い出す練習　今日の予定 ${count}問" else "思い出す練習"
            }
            val practice = quietButton(practiceTitle()) {
                showRecall(learned, ProgressStore.today()) { showHome() }
            }
            if (practiceDue) {
                main.addView(practice, matchWrap(4))
                rest.addView(guide, matchWrap(12))
            } else {
                // 横に並べると件数まで入りきらない。日課の前は名前だけを出す。
                practice.text = "思い出す練習"
                rest.addView(pairedActions(practice, guide), matchWrap(12))
            }
        } else rest.addView(guide, matchWrap(12))
        setPage(HeroPage(this, hero, main, rest).apply {
            minHero = 0.18f
            maxHero = if (largeText) 0.26f else 0.32f
        }, hero, actions)
        onNewDay = ::showHome
    }

    private fun showRules(warden: Warden) = notice("夢の遊園地の掟") { close ->
        addView(label("一　新しい問題や期日の来た復習に正解すると、レベルが進みます。\n二　間違えても、休んでも、レベルは下がりません。\n三　Lv.100の出口は、必修${MustKnow.EXIT}問を覚えると開きます。\n四　出口に着いた客を、園は引き止められません。", sizeBody, look.text, bodyLeading = true))
        if (warden == Warden.DEFEATED) {
            addView(verdict(), matchWrap(10))
            addView(voice(Warden.SURRENDER), matchWrap(6))
        } else addView(voice(warden.gate), matchWrap(10))
        addView(quietButton("閉じる") { close() })
    }

    private fun showSeason(event: SeasonalEvent, until: LocalDate, today: Long) = notice(event.name) { close ->
        val now = LocalDate.ofEpochDay(today)
        val row = LinearLayout(this@MainActivity).apply { gravity = Gravity.CENTER_VERTICAL }
        row.addView(DayLeaf(this@MainActivity, now.monthValue, now.dayOfMonth, type.words(World.TONIC), type.numbers(World.TONIC)),
            LinearLayout.LayoutParams(dp(72), dp(81)))
        row.addView(label("${until.monthValue}月${until.dayOfMonth}日まで", sizeBody, look.sub).apply { setPadding(dp(14), 0, 0, 0) })
        addView(row, matchWrap(8))
        addView(label(event.note, sizeBody, look.text, bodyLeading = true), matchWrap(8))
        addView(quietButton("閉じる") { close() })
    }

    private fun chooseDisguise(form: OwlForm) = notice("管理人の変装", "かわいい姿を選んでも、敵意は変わりません。") { close ->
        addView(evolutionOptions(form) { close(); showScreen(0) }, matchWrap(8))
        addView(quietButton("閉じる") { close() }, matchWrap(4))
    }

    /** 学んだことを別の場面で思い出す。使えた記録もここに置く。 */
    private fun showRecall(learned: List<Question>, today: Long, onDismiss: () -> Unit) =
        notice("思い出す練習", onDismiss = onDismiss) { close ->
            val tally = label(usedCountLabel(store.usedIds().size), sizeSmall, look.sub)
            addView(tally)
            val ordered = store.recallOrder(learned, today)
            val scheduled = store.scheduled(ordered, today)
            val deck = column(side = 0)
            addView(deck, matchWrap(8))
            fun extra() {
                deck.removeAllViews()
                deck.addView(applicationCards(ordered, tally))
            }
            if (scheduled.isEmpty()) extra() else {
                val status = label("", sizeBody, look.text).apply {
                    accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
                }
                deck.addView(status)
                val extraButton = quietButton("学んだ場面を探す") { extra() }
                val cards = column(side = 0)
                deck.addView(cards)
                fun present(index: Int) {
                    cards.removeAllViews()
                    status.text = "今日の予定　${index + 1}/${scheduled.size}"
                    val last = index == scheduled.lastIndex
                    val next = secondaryButton("次の場面へ") { present(index + 1) }
                    next.visibility = View.GONE
                    if (scheduled[index].id == store.dueTicket(today)?.id)
                        cards.addView(label("昨日の切符", sizeSmall, look.accent))
                    val card = applicationCards(listOf(scheduled[index]), tally) {
                        if (last) {
                            status.text = "今日の予定 ${scheduled.size}問、完了！"
                            extraButton.text = "おかわり・使った場面を探す"
                        } else next.visibility = View.VISIBLE
                    }
                    cards.addView(card)
                    if (!last) cards.addView(next)
                    if (cards.isAttachedToWindow) status.revealInScroll()
                }
                present(0)
                deck.addView(extraButton, matchWrap(8))
            }
            addView(quietButton("閉じる") { close() })
        }

    private fun evolutionOptions(form: OwlForm, onPicked: () -> Unit): View {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(OwlGrowth.PATH_CUTE to "かわいく", OwlGrowth.PATH_COOL to "りりしく").forEach { (path, name) ->
            val selected = form.path == path
            val paint = if (selected) look.right else look.option
            val opt = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(8), dp(10), dp(8), dp(10))
                background = solid(paint.first, look.radius, paint.third, look.lineWidth)
                isClickable = true
                isFocusable = true
                contentDescription = if (selected) "${name}変装（選択中）" else "${name}変装させる"
                parkPress()
                setOnClickListener {
                    if (selected) return@setOnClickListener
                    pulse(TouchCue.REWARD)
                    store.evolutionPath = path
                    onPicked()
                    Sounds.play(this@MainActivity, Sfx.PATH_CHOSEN)
                }
            }
            opt.addView(OwlPortrait(this, OwlForm(maxOf(3, form.stage), path, form.level)),
                LinearLayout.LayoutParams(dp(104), dp(104)))
            opt.addView(label(if (selected) "$name（選択中）" else name, sizeBody, paint.second).apply { gravity = Gravity.CENTER })
            row.addView(opt, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                if (path == OwlGrowth.PATH_COOL) leftMargin = dp(10)
            })
        }
        return row
    }

    /**
     * 端末AIの診断画面（v0.22.0、組み込みガイドの3点セット）：
     * 状態確認／モデルを準備（DLはここからだけ）／生成を試す。
     * 画面には状態の言葉だけを出す。
     */
    private fun showAiDiagnostics() {
        enter(World.TONIC)
        val hero = BarkerScene(this, owlForm(currentLevel()), dark)
        val col = column(top = 14, bottom = 12)
        col.addView(heading("管理人の独り言"))
        col.addView(label(
            "対応しているスマホでは、結果のあとに管理人の独り言が漏れます。スマホの中で動くため、記録を外に送ることはありません。",
            sizeSmall, look.sub, bodyLeading = true))
        val statusLabel = label("状態：確認中…", sizeBody, look.text)
        statusLabel.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        col.addView(statusLabel, matchWrap(8))
        val resultLabel = label("", sizeBody, look.accent)
        resultLabel.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        col.addView(resultLabel)
        val prepareNote = label("準備では、独り言用のデータをこのスマホに受け取ります。", sizeSmall, look.sub)
        prepareNote.visibility = View.GONE
        col.addView(prepareNote)

        fun statusText(status: AiStatus): String = when (status) {
            AiStatus.AVAILABLE -> "状態：使えます"
            AiStatus.NEEDS_DOWNLOAD -> "状態：準備が必要です"
            AiStatus.DOWNLOADING -> "状態：準備しています"
            AiStatus.UNAVAILABLE -> "状態：このスマホでは使えません"
            AiStatus.CHECK_FAILED -> "状態：確認できませんでした"
        }
        val prepareBtn = primaryButton("独り言の準備を始める") {}
        val tryBtn = secondaryButton("試しに一言出してみる") {}
        val retryBtn = secondaryButton("状態を再確認する") {}
        val actions = listOf(prepareBtn, retryBtn, tryBtn)
        listOf(retryBtn, tryBtn).forEach { col.addView(it, matchWrap(10)) }
        col.addView(quietButton("ホームへ戻る") { showScreen(0) }, matchWrap(10))

        fun update(status: AiStatus?, result: String? = null) {
            statusLabel.text = status?.let(::statusText) ?: "状態：確認中…"
            resultLabel.text = result
            resultLabel.visibility = if (result == null) View.GONE else View.VISIBLE
            prepareBtn.visibility = if (status == AiStatus.NEEDS_DOWNLOAD) View.VISIBLE else View.GONE
            prepareNote.visibility = prepareBtn.visibility
            // Some devices can generate even if the availability check fails.
            tryBtn.visibility = if (status == AiStatus.AVAILABLE || status == AiStatus.CHECK_FAILED)
                View.VISIBLE else View.GONE
            retryBtn.visibility = if (status == AiStatus.CHECK_FAILED || status == AiStatus.DOWNLOADING)
                View.VISIBLE else View.GONE
        }

        fun check(useCache: Boolean) {
            update(null)
            aiScope.launch {
                val cached = if (useCache) onDeviceAi.cachedStatus() else null
                update(cached ?: onDeviceAi.diagnose())
            }
        }
        retryBtn.setOnClickListener { check(false) }
        prepareBtn.setOnClickListener {
            update(AiStatus.DOWNLOADING)
            retryBtn.visibility = View.GONE
            aiScope.launch {
                if (onDeviceAi.prepareModel()) {
                    update(AiStatus.AVAILABLE, "これからは、結果のあとに管理人の独り言が漏れます。")
                } else {
                    update(onDeviceAi.diagnose(), "準備できませんでした。")
                }
            }
        }
        tryBtn.setOnClickListener {
            actions.forEach { it.isEnabled = false }
            resultLabel.visibility = View.VISIBLE
            resultLabel.text = "呼びかけています…"
            aiScope.launch {
                val text = onDeviceAi.verifyGeneration()
                if (text != null) update(AiStatus.AVAILABLE, "聞こえました：「$text」")
                else resultLabel.text = "返事がありませんでした。"
                actions.forEach { it.isEnabled = true }
            }
        }
        check(true)
        // An empty third part keeps the text right under the artwork.
        setPage(HeroPage(this, hero, col, View(this)).apply {
            minHero = 0.18f
            maxHero = if (largeText) 0.23f else 0.32f
        }, hero, prepareBtn)
    }

    // ---------- Buttons ----------
    private fun primaryFace(): Drawable {
        if (look.world == World.WHEEL) {
            return pressable(TicketDrawable(look.cta, dp(11).toFloat(), dp(4).toFloat()),
                TicketDrawable(look.accent and 0xFFFFFF or (0xCC shl 24), dp(11).toFloat(), dp(4).toFloat()))
        }
        // A thick lower edge; pressing drops the face onto it.
        val raised = LayerDrawable(arrayOf(solid(look.ctaEdge, look.ctaRadius), solid(look.cta, look.ctaRadius)))
        raised.setLayerInset(1, 0, 0, 0, dp(5))
        val pushed = LayerDrawable(arrayOf(solid(look.cta, look.ctaRadius)))
        pushed.setLayerInset(0, 0, dp(5), 0, 0)
        return pressable(raised, pushed)
    }

    private fun button(text: String, onClick: () -> Unit): Button = Button(this).apply {
        this.text = text
        foreground = focusRing()
        textSize = sizeBody
        typeface = type.words(look.world)
        isAllCaps = false
        parkPress()
        setPadding(dp(16), dp(8), dp(16), dp(8))
        setOnClickListener { onClick() }
    }

    private fun asPrimary(b: Button) {
        b.textSize = 18f
        b.minHeight = dp(58)
        b.minimumHeight = dp(58)
        b.setTextColor(look.ctaText)
        b.background = primaryFace()
        b.setPadding(dp(16), dp(8), dp(16), if (look.world == World.WHEEL) dp(8) else dp(13))
    }

    internal fun primaryButton(text: String, onClick: () -> Unit): Button = button(text, onClick).also(::asPrimary)

    /** Secondary action: an outline, never filled, so it stays behind the main button. */
    private fun secondaryButton(text: String, onClick: () -> Unit): Button = button(text, onClick).apply {
        val line = if (look.world == World.TONIC) look.text else look.accent
        setTextColor(look.text)
        minHeight = dp(50)
        background = pressable(solid(Color.TRANSPARENT, look.ctaRadius, line, 2),
            solid(line and 0xFFFFFF or (0x33 shl 24), look.ctaRadius, line, 2))
    }

    /** 日課は塗り、終えたあとのおかわりは枠線。続けるよう急かさない。 */
    private fun mainOrExtra(extra: Boolean, text: String, onClick: () -> Unit): Button =
        if (extra) secondaryButton(text, onClick) else primaryButton(text, onClick)

    internal fun choiceFace(paint: Triple<Int, Int, Int>) = solid(paint.first, look.radius, paint.third, look.lineWidth)

    internal fun choiceButton(text: String, onClick: () -> Unit): Button = button(text, onClick).apply {
        setTextColor(look.option.second)
        minHeight = dp(56)
        background = pressable(choiceFace(look.option), solid(look.dim.first, look.radius, look.option.third, look.lineWidth))
    }

    /** 選択肢ではない静かな操作。枠を付けないので、答えのボタンと並んで見えない。 */
    internal fun quietButton(text: String, onClick: () -> Unit): Button = button(text, onClick).apply {
        textSize = sizeSmall
        setTextColor(look.sub)
        background = null
        minHeight = dp(48)
    }

    // ---------- Session ----------
    private fun buildItems(questions: List<Question>): List<SItem> = questions.map { q ->
        if (q.type == QType.CARD) {
            SItem(q, emptyList(), q.choices, -1)
        } else {
            val order = q.choices.indices.shuffled(Random)
            SItem(q, order, order.map { q.choices[it] }, order.indexOf(q.answerIndex))
        }
    }

    /** Graduated count per category right now (Questions.categories order). */
    private fun currentGradsSnapshot(): List<Int> {
        val states = store.allStates()
        return Questions.categories.map { cat ->
            Questions.all.count { q -> q.category == cat && states[q.id]?.let { ReviewLogic.isGraduated(it) } == true }
        }
    }

    private fun persistSession(completed: Boolean = false) {
        store.saveSession(
            ProgressStore.SavedSession(
                sItems.map { ProgressStore.SavedItem(it.q.id, it.order) },
                sIndex, sCorrect, sXp, sStreak, sStartXp, sMode, sAnswered, sChosen, sCounted,
                sStartGrads, sResults.concatToString(), startLevel = sStartLevel, cardRevealed = sCardRevealed,
                lastAnswerDay = sLastAnswerDay, reactions = sReactions, currentReaction = sCurrentReaction,
                recallId = sRecallId, practice = sPractice, independent = sIndependent, extra = sExtra
            ), completed
        )
    }

    private fun restoreSession(saved: ProgressStore.SavedSession) {
        // 消えた問題IDは項目・results・index を同じ位置で一緒に詰める（SessionRestore）。
        val resolved = saved.items.map { item ->
            val q = Questions.byId(item.qid) ?: return@map null
            if (q.type == QType.CARD || item.order.size != q.choices.size ||
                item.order.toSet() != q.choices.indices.toSet()) {
                SItem(q, emptyList(), q.choices, q.answerIndex)
            } else {
                SItem(q, item.order, item.order.map { q.choices[it] }, item.order.indexOf(q.answerIndex))
            }
        }
        val compact = SessionRestore.compact(
            { resolved[it] != null }, resolved.size, saved.index, saved.results, saved.correct
        )
        sItems = compact.keptPositions.map { resolved[it]!! }
        sIndex = compact.index; sCorrect = compact.correct; sXp = saved.xp
        sStreak = saved.streak; sStartXp = saved.startXp; sMode = saved.mode
        // A floor above today's raw level was carried over from an earlier XP curve.
        val currentRawLevel = LevelSystem.levelForXp(store.xp)
        sStartLevel = saved.startLevel ?: if (store.levelFloor > currentRawLevel) store.levelFloor
            else store.levelFor(sStartXp)
        // 現在の問題が消えた場合、その回答状態は別の問題に引き継がない。
        sAnswered = saved.answered && !compact.currentDropped
        sCardRevealed = saved.cardRevealed && !sAnswered && !compact.currentDropped &&
            sItems.getOrNull(sIndex)?.q?.type == QType.CARD
        sChosen = if (compact.currentDropped) -1 else saved.chosen
        sCounted = saved.counted
        sLastAnswerDay = saved.lastAnswerDay
        sReactions = saved.reactions
        sCurrentReaction = saved.currentReaction.takeIf { sAnswered }
        sRecallId = saved.recallId
        sPractice = saved.practice
        sIndependent = saved.independent && !compact.currentDropped
        sExtra = saved.extra
        // Saves from before v0.17.0 have no snapshot: fall back to "now", so
        // the growth section simply reports no delta for a resumed session.
        sStartGrads = if (saved.startGrads.size == Questions.categories.size) saved.startGrads
            else currentGradsSnapshot()
        sResults = compact.results.toCharArray()
    }

    private fun sessionName(mode: Int, genre: String?, size: Int) = when (mode) {
        1 -> "くり返し練習"
        2 -> "復習"
        3 -> genre ?: "ジャンル練習"
        else -> if (dailyDone()) "おかわり${size}問" else "今日の${size}問"
    }

    private fun dailyDone() = store.lastDailyDay == ProgressStore.today()

    /** 日課を終えた日に続けているセット。 */
    private fun isExtra(saved: ProgressStore.SavedSession) = !saved.counted && saved.mode == 0 && dailyDone()

    private fun savedName(saved: ProgressStore.SavedSession): String {
        if (isExtra(saved)) return "おかわり"
        if (saved.mode == 0 && saved.lastAnswerDay != null && saved.lastAnswerDay != ProgressStore.today())
            return "前回の${saved.items.size}問"
        return sessionName(saved.mode, saved.items.firstOrNull()?.let { Questions.byId(it.qid)?.category }, saved.items.size)
    }

    private fun ProgressStore.SavedSession.positionLabel() = when {
        answered -> "解説"
        cardRevealed -> "自己評価"
        else -> "問題"
    }

    private fun resumeLabel(saved: ProgressStore.SavedSession): String {
        val progress = "${saved.index + 1}/${saved.items.size}"
        val position = saved.positionLabel()
        return "${savedName(saved)}のつづき" + if (largeText) "" else "（$progress・$position）"
    }

    private fun resumeSavedSession() {
        val saved = store.loadSession() ?: return
        content.pulse()
        restoreSession(saved)
        when {
            sItems.isEmpty() -> { store.clearSession(); showScreen(0) }
            sIndex < sItems.size -> showQuestion()
            else -> showResult()
        }
    }

    private fun requestSession(mode: Int, category: String? = null, size: Int = 5) {
        val saved = store.loadSession()
        if (saved == null || saved.counted || saved.index >= saved.items.size) {
            startSession(mode, category, size)
            return
        }
        val target = sessionName(mode, category, size)
        notice("${savedName(saved)}の途中です",
            "「$target」を始めると、途中のセットは終わります。記録は残ります。") { close ->
            addView(primaryButton("つづきから") { close(); resumeSavedSession() }, matchWrap(14))
            addView(secondaryButton("新しく${target}を始める") { close(); startSession(mode, category, size) }, matchWrap(10))
            addView(quietButton("キャンセル") { close() }, matchWrap(4))
        }
    }

    /** A board in the colours of the current place, with the owl looking over the top. */
    private fun notice(title: String, message: String? = null, onDismiss: (() -> Unit)? = null,
                       buttons: LinearLayout.(close: () -> Unit) -> Unit) {
        val place = look
        look = Look.of(place.world, dark, question = true)
        val line = if (look.world == World.TONIC) look.text else look.accent
        val board = column(side = 20, top = 16, bottom = 8).apply {
            background = solid(look.bg, maxOf(look.ctaRadius, 10), line, 3)
        }
        board.addView(heading(title))
        message?.let { board.addView(label(it, sizeBody, look.sub, bodyLeading = true)) }
        val dialog = AlertDialog.Builder(this).create()
        if (onDismiss != null) dialog.setOnDismissListener { onDismiss() }
        board.buttons { dialog.dismiss() }
        val sheet = column(side = 0)
        sheet.addView(PeekingOwl(this, look.world, owlForm(currentLevel())), matchWrap())
        sheet.addView(board, matchWrap())
        look = place
        dialog.setView(ScrollView(this).apply { isVerticalScrollBarEnabled = false; addView(sheet) })
        dialog.window?.setTitle(title)
        dialog.show()
        sheet.arrive()
        dialog.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))
        dialog.window?.setLayout(minOf(resources.displayMetrics.widthPixels - dp(40), dp(400)), ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun reviewQueue(today: Long, states: Map<String, ReviewLogic.State>) =
        SessionDesign.reviewQueue(Questions.pool, states, store.confirmationIds(),
            today, store.lastSpotCheckDay)

    private fun practicePool(states: Map<String, ReviewLogic.State>, today: Long) =
        Questions.pool.filter { q -> states[q.id]?.let { ReviewLogic.isWeak(it) && it.dueDay > today } == true }

    private fun startSession(mode: Int, category: String? = null, size: Int = 5) {
        val today = ProgressStore.today()
        val states = store.allStates()
        val reviews = reviewQueue(today, states)
        val picked = when (mode) {
            1 -> practicePool(states, today)
                .shuffled().sortedBy { states.getValue(it.id).streak }.take(size)
            2 -> reviews.questions.take(size)
            3 -> {
                val questions = Questions.all.filter { it.category == category }
                val due = reviews.questions.filter { it in questions }
                val practice = questions.filter { it !in due }.shuffled().sortedBy { question ->
                    val state = states[question.id]
                    when {
                        state == null -> 0
                        !ReviewLogic.isGraduated(state) -> 1
                        else -> 2
                    }
                }
                (due + practice).take(size)
            }
            else -> dailySet(today, states, reviews, size)
        }
        if (picked.isEmpty()) { showScreen(if (mode == 3) 2 else 1); return }
        openSession(buildItems(picked), mode)
        sRecallId = picked.first().takeIf(::recallFirst)?.id
        persistSession()
        showQuestion()
        content.pulse(TouchCue.PRESS)
        Sounds.play(this, Sfx.GRADUATE, volume = 0.4f, rate = 0.86f)
    }

    /** 一度正解した問題の復習は、選択肢を見る前に思い出す。間違えた次の回は、すぐ4択で確かめられる。 */
    private fun recallFirst(q: Question): Boolean {
        if (sMode == 1 || q.type != QType.QUIZ) return false
        val state = store.stateFor(q.id) ?: return false
        return state.streak > 0 && countsForProgress(q, state, ProgressStore.today())
    }

    private fun graduationQuiz(q: Question): Boolean {
        if (sMode == 1 || q.type != QType.QUIZ) return false
        val state = store.stateFor(q.id) ?: return false
        val today = ProgressStore.today()
        return ReviewLogic.isDue(state, today) && ReviewLogic.isGraduated(ReviewLogic.onAnswer(state, true, today))
    }

    /** 卒業した問題の確認。加点される回だけが当たる。 */
    private fun spotQuiz(q: Question): Boolean {
        if (q.type != QType.QUIZ) return false
        val state = store.stateFor(q.id) ?: return false
        return ReviewLogic.isGraduated(state) && countsForProgress(q, state, ProgressStore.today())
    }

    private fun openSession(items: List<SItem>, mode: Int) {
        sItems = items
        sIndex = 0; sCorrect = 0; sXp = 0; sStreak = 0
        sCardRevealed = false
        sStartXp = store.xp; sMode = mode; sAnswered = false; sChosen = -1; sCounted = false
        sAiComment = null; sAiRequested = false
        sLastAnswerDay = null
        sReactions = emptySet()
        sCurrentReaction = null
        sRecallId = null
        sPractice = false
        sIndependent = false
        sExtra = false
        sShownAt = -SKIP_GUARD_MS
        sStartLevel = currentLevel(sStartXp)
        sStartGrads = currentGradsSnapshot()
        sResults = CharArray(sItems.size) { '.' }
    }

    // ---------- Onboarding (docs/ONBOARDING.md) ----------
    private fun showOnboarding() {
        enter(World.TONIC)
        tabBar.visibility = View.GONE
        val first = sItems.firstOrNull()?.takeIf { sAnswered && sIndex == 0 }
        val screen = OnboardingScreen(this, store, type, dark, first?.let {
            Trial(it.q, it.order, sChosen, legacy = sLastAnswerDay == null)
        })
        onboarding = screen
        setContent(screen) { screen.setInsets(it, bottomInset) }
    }

    internal fun onboardingMoved(page: Int) { backToHome.isEnabled = page > 0 }

    /** 試しの1問は本物。今日の5問の1問目として採点し、残り4問も決めておく。 */
    internal fun answerTrial(trial: Trial) {
        val today = ProgressStore.today()
        val states = store.allStates()
        val rest = dailySet(today, states, reviewQueue(today, states), 5).filter { it.id != trial.question.id }.take(4)
        val first = SItem(trial.question, trial.order, trial.choices, trial.order.indexOf(trial.question.answerIndex))
        openSession(listOf(first) + buildItems(rest), 0)
        sAnswered = true
        sChosen = trial.chosen
        applyAnswer(trial.question, trial.correct)
        persistSession()
    }

    /** スキップと「あとで試す」。祝わず、責めず、ホームへ渡す。 */
    internal fun leaveOnboarding(later: Boolean = false) {
        if (later) store.deferredTrialId = store.worry?.trialId
        store.finishOnboarding()
        closeOnboarding()
        showScreen(0)
    }

    internal fun startFromOnboarding() {
        closeOnboarding()
        if (sAnswered && sIndex == 0 && sItems.size > 1) goNext() else requestSession(0)
    }

    private fun closeOnboarding() {
        onboarding = null
        tabBar.visibility = View.VISIBLE
        rememberWorry()
    }

    /** 最初のセットを終えるまで、観覧車も選んだ困りごとのジャンルで待つ。 */
    private fun rememberWorry() {
        if (store.sessionsDone > 0) return
        store.worry?.genres?.firstOrNull()?.let { pickedGenre = Questions.categories.indexOf(it) }
    }

    private fun showQuestion() {
        showingResult = false
        backToHome.isEnabled = true
        val world = Look.worldForMode(sMode)
        enter(world, question = true)
        selectTab(when (world) { World.FORTUNE -> 1; World.WHEEL -> 2; else -> 0 })
        val item = sItems[sIndex]
        val q = item.q
        val xpNow = store.xp
        val levelNow = currentLevel(xpNow)
        val paper = world == World.FORTUNE

        // Header: genre, position in the set, and the level.
        val header = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val count = label("${sIndex + 1} / ${sItems.size}", sizeBody, look.text)
        val genre = label(q.category, sizeBody, if (world == World.TONIC) look.text else look.accent)
        val season = if (Seasonal.eventOf(q.id) != null) label("季節", sizeSmall, look.text) else null
        val headRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val free = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        val tail = listOfNotNull(season, count)
        val headWidth = if (largeText || paper) resources.displayMetrics.widthPixels - dp(52) else (resources.displayMetrics.widthPixels * 0.56f).toInt()
        val remaining = headWidth - tail.sumOf { it.measure(free, free); it.measuredWidth + dp(12) }
        genre.measure(free, free)
        val separate = genre.measuredWidth > remaining
        if (separate) {
            genre.maxWidth = headWidth
            header.addView(genre)
        } else {
            headRow.addView(genre)
        }
        if ((paper || largeText) && !separate) headRow.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        tail.forEachIndexed { index, view ->
            headRow.addView(view, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                if (!separate || index > 0) leftMargin = dp(12)
            })
        }
        header.addView(headRow)
        val barRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val levelLabel = label("", sizeBody, look.text, number = true)
        barRow.addView(levelLabel)
        val miniBar = LevelBar(levelLabel)
        miniBar.describeLevel(levelNow, approxQuestionsLeft(xpNow))
        miniBar.set(LevelSystem.progressInLevel(xpNow, store.levelFloor))
        barRow.addView(miniBar.root, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(10) })
        // In a shallow window, scroll the header with the prompt to leave room for answers.
        val shallow = resources.configuration.screenHeightDp < 480
        val headerBelowArt = largeText || paper || shallow
        // レベルは動くときに見せる。答える前は、問いを先に読めるように場所だけ空けておく。
        barRow.visibility = if (sAnswered) View.VISIBLE else View.INVISIBLE
        header.addView(barRow, LinearLayout.LayoutParams(
            if (paper) ViewGroup.LayoutParams.MATCH_PARENT else headWidth, ViewGroup.LayoutParams.WRAP_CONTENT))

        // Keep the question at the same height when answers give way to the explanation.
        val short = resources.configuration.screenHeightDp < 700
        val enlarged = resources.configuration.fontScale >= 1.3f
        val quizInset = ((resources.configuration.screenHeightDp - 700) / 4).coerceIn(4, 64)
        val scrollCol = column(side = 0, top = if (enlarged || q.figure.isNotEmpty() || q.type == QType.CARD) 4 else quizInset, bottom = 4).apply {
            if (q.type == QType.CARD) gravity = Gravity.CENTER_VERTICAL
        }
        if (sMode == 0 && store.sessionsDone == 0) {
            store.worry?.transition(sItems.map { it.q.id }, sIndex)?.let {
                scrollCol.addView(label(it, sizeSmall, look.sub), matchWrap(4))
            }
        }
        val practice = if (sAnswered) sPractice else !countsForProgress(q, store.stateFor(q.id), ProgressStore.today())
        if (practice) scrollCol.addView(label("自主練　加点なし・卒業に影響なし", sizeSmall, look.sub))
        val recall = sRecallId == q.id && !sAnswered
        if (recall) scrollCol.addView(label("先に、選択肢を見ずに思い出そう。", sizeSmall, look.sub))
        // Keep the prompt and figure unchanged. The scene can ask for a different answer.
        if (q.type != QType.CARD) {
            if (q.figure.isNotEmpty()) {
                // UX3-02: a card carries its own prompt and figure, so this is quiz-only.
                val side = dp(if (short || enlarged) 76 else 104)
                scrollCol.addView(SignView(this, q.figure), LinearLayout.LayoutParams(side, side).apply {
                    gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(6)
                })
            }
            scrollCol.addView(heading(q.prompt).apply { setLineSpacing(0f, if (enlarged) 1.05f else 1.2f) })
        }

        val feedback = AnswerFeedback(q)
        val nextBtn = quietButton(advanceLabel()) { goNext() }
        val controls = if (q.type == QType.CARD) column(side = 0) else null
        val focus = if (recall) {
            fun revealChoices(independent: Boolean) {
                sIndependent = independent
                sRecallId = null
                persistSession()
                showQuestion()
            }
            val finalTry = graduationQuiz(q)
            val asksFirst = finalTry || spotQuiz(q)
            val spoken = if (asksFirst) {
                if (finalTry) scrollCol.addView(label("卒業試験　迷ったら明日また挑戦できるよ。", sizeSmall, look.sub))
                primaryButton("言えた・4択で確かめる") { revealChoices(true) }.also {
                    scrollCol.addView(it, matchWrap(8))
                }
            } else null
            val reveal = secondaryButton(if (asksFirst) "まだ迷う・4択を見る" else "4択を見る") { revealChoices(false) }
            scrollCol.addView(reveal, matchWrap(8))
            QuestionFocus(spoken ?: reveal, scrollCol.getChildAt(0))
        } else if (controls != null) {
            buildCard(item, scrollCol, feedback, nextBtn, miniBar, controls)
        } else {
            QuestionFocus(buildQuiz(item, scrollCol, feedback, nextBtn, miniBar), scrollCol.getChildAt(0))
        }
        scrollCol.addView(feedback)

        val body = column(side = if (enlarged) 14 else 20,
            top = if (enlarged) 4 else if (paper) 12 else if (short) 4 else 10,
            bottom = if (enlarged) 8 else if (paper) 20 else 12)
        // Measure all four options before restoring a saved answer so both states use
        // the same space. Reserve the tabs, system insets, header and action row first.
        val denseQuiz = if (controls == null) {
            val width = resources.displayMetrics.widthPixels - body.paddingLeft - body.paddingRight
            scrollCol.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY), free)
            val fixed = dp(if (headerBelowArt) 280 else 220)
            scrollCol.measuredHeight + fixed + dp(132) > resources.displayMetrics.heightPixels
        } else false
        if (denseQuiz) scrollCol.setPadding(0, dp(4), 0, dp(4))
        if (shallow || (largeText && short)) {
            scrollCol.addView(header, 0)
        } else if (headerBelowArt) body.addView(header)
        body.addView(ScrollView(this).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = true
            isScrollbarFadingEnabled = false
            addView(scrollCol)
            // The old choice offset can land midway through a long answer.
            // Wait for the first visible layout of the initially hidden feedback.
            feedback.doOnLayout {
                if (scrollY > it.top || it.bottom > scrollY + height) {
                    scrollTo(0, it.top)
                }
            }
        }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        body.addView(feedback.details, matchWrap(4))
        body.addView(nextBtn, matchWrap(6))
        if (controls != null) body.addView(controls, matchWrap())

        val strip = WatcherStrip(this, world, owlForm(levelNow), dark)
        val top = FrameLayout(this)
        top.addView(strip, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        if (headerBelowArt) {
            // Leave the paper its room on small phones and with large type.
            strip.maxHeight = dp(when {
                shallow -> 16
                enlarged || denseQuiz -> 42
                resources.configuration.screenHeightDp < 720 -> 80
                else -> 132
            })
        } else {
            if (short || enlarged || denseQuiz) strip.maxHeight = dp(84)
            top.addView(header, FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        val ground = FrameLayout(this)
        ground.addView(QuestionGround(this, world), FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        ground.addView(body, FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        val page = column(side = 0)
        page.addView(top, matchWrap())
        page.addView(ground, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        watcher = strip
        setContent(page, ground = Look.of(world, dark).bg) {
            strip.topInset = it
            if (!headerBelowArt) {
                val compact = short || enlarged || denseQuiz
                header.setPadding(dp(20), dp(if (compact) 4 else 14) + it, 0, dp(if (compact) 8 else 20))
            }
        }

        onNewDay = { if (!sAnswered) showQuestion() }
        if (sAnswered) renderAnswered(item, feedback, nextBtn, scrollCol, animateBar = false)
        else if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) scrollCol.arrive()

        // Removing the previous page otherwise transfers keyboard focus to the tab bar.
        val action = if (sAnswered) feedback.details else focus.action
        action.isFocusedByDefault = true
        action.doOnLayout {
            if (!it.isInTouchMode) it.requestFocus()
        }
        // Mark the new pane and suggest a reading start without overriding TalkBack.
        val start = if (sAnswered) feedback.getChildAt(0) else focus.prompt
        ViewCompat.setAccessibilityDelegate(start, object : AccessibilityDelegateCompat() {
            override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfoCompat) {
                super.onInitializeAccessibilityNodeInfo(host, info)
                info.setRequestInitialAccessibilityFocus(true)
            }
        })
        ViewCompat.setAccessibilityPaneTitle(page, "${q.category}、${sIndex + 1}問目")
    }

    private data class QuestionFocus(val action: Button, val prompt: View)

    private fun buildQuiz(item: SItem, col: LinearLayout, feedback: AnswerFeedback, nextBtn: Button, miniBar: LevelBar): Button {
        val buttons = mutableListOf<Button>()
        item.choices.forEachIndexed { i, choice ->
            val b = choiceButton(choice) { onQuizAnswered(item, i, buttons, feedback, nextBtn, miniBar) }
            b.gravity = Gravity.CENTER_VERTICAL
            buttons += b
            col.addView(b, matchWrap(8))
        }
        col.tag = buttons
        return buttons.first()
    }

    private fun buildCard(item: SItem, col: LinearLayout, feedback: AnswerFeedback, nextBtn: Button, miniBar: LevelBar, controls: LinearLayout): QuestionFocus {
        val q = item.q
        val hint = caption("答えを思い浮かべてみよう").apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        col.addView(hint)
        val cardBox = LinearLayout(this).apply {
            tag = "card-answer"
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            val inset = dp(if (largeText) 12 else 24)
            setPadding(dp(16), inset, dp(16), inset)
            background = choiceFace(look.option)
        }
        // The mark is only on the front; it goes once the answer is face up.
        val mark = when {
            q.figure.isNotEmpty() -> null
            look.world == World.FORTUNE -> EyeMark(this, look)
            else -> CardMark(this, look, type.numbers(look.world))
        }
        if (mark != null && !largeText) cardBox.addView(mark, LinearLayout.LayoutParams(
            if (mark is EyeMark) dp(64) else dp(96), if (mark is EyeMark) dp(38) else dp(74)).apply { bottomMargin = dp(10) })
        if (q.figure.isNotEmpty()) {
            cardBox.addView(SignView(this, q.figure), LinearLayout.LayoutParams(dp(104), dp(104)).apply { bottomMargin = dp(10) })
        }
        val frontText = heading(q.prompt, look.option.second).apply { gravity = Gravity.CENTER }
        val backText = heading(q.cardBack, look.option.second).apply { gravity = Gravity.CENTER; visibility = View.GONE }
        cardBox.addView(frontText); cardBox.addView(backText)
        col.addView(cardBox, matchWrap(12))

        val stacked = resources.configuration.screenWidthDp < if (largeText) 540 else 350
        val judgeRow = LinearLayout(this).apply {
            isBaselineAligned = false
            orientation = if (stacked) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
            visibility = View.GONE
        }
        val notYet = secondaryButton("まだだった") { }
        val remembered = secondaryButton("思い出せた") { }
        listOf(notYet, remembered).forEachIndexed { i, button ->
            val gap = if (i == 0) 0 else if (stacked) 6 else 12
            judgeRow.addView(button, if (stacked) matchWrap(gap) else
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(gap) })
        }
        val judgePrompt = label("思い出せましたか？", sizeBody, look.text).apply {
            visibility = View.GONE
            gravity = Gravity.CENTER_HORIZONTAL
        }
        col.addView(judgePrompt, matchWrap(12))
        controls.addView(judgeRow, matchWrap(6))

        fun hideJudgement() {
            judgePrompt.visibility = View.GONE
            controls.visibility = View.GONE
            if (largeText) {
                hint.visibility = View.GONE
                (cardBox.layoutParams as LinearLayout.LayoutParams).topMargin = 0
                cardBox.setPadding(dp(12), dp(4), dp(12), dp(4))
            }
        }

        fun judge(remembered: Boolean) {
            hideJudgement()
            onCardJudged(item, remembered, feedback, nextBtn, miniBar)
        }
        notYet.setOnClickListener { judge(false) }
        remembered.setOnClickListener { judge(true) }

        lateinit var flip: Button
        val showBack = {
            flip.visibility = View.GONE
            hint.text = "こたえ"
            judgePrompt.visibility = View.VISIBLE
            cardBox.background = solid(look.option.first, 2)
            if (stacked) cardBox.setPadding(dp(12), dp(8), dp(12), dp(8))
            frontText.visibility = View.GONE
            mark?.visibility = View.GONE
            backText.visibility = View.VISIBLE
            judgeRow.visibility = View.VISIBLE
            if (controls.isAttachedToWindow && !controls.isInTouchMode) notYet.requestFocus()
        }
        flip = primaryButton("カードをめくる") {
            sCardRevealed = true
            persistSession()
            flip.visibility = View.INVISIBLE
            cardBox.pulse()
            Sounds.play(this, Sfx.CARD_FLIP)
            if (reduceMotion()) {
                showBack()
            } else {
                cardBox.cameraDistance = 8000f * resources.displayMetrics.density
                cardBox.animate().rotationY(90f).setDuration(85)
                    .setInterpolator(android.view.animation.AccelerateInterpolator()).withEndAction {
                        showBack()
                        cardBox.rotationY = -90f
                        cardBox.animate().rotationY(0f).setDuration(105)
                            .setInterpolator(android.view.animation.DecelerateInterpolator()).start()
                    }.start()
            }
        }
        controls.addView(flip, matchWrap(6))
        if (sAnswered || sCardRevealed) showBack()
        if (sAnswered) hideJudgement()
        return if (sCardRevealed) QuestionFocus(notYet, backText) else QuestionFocus(flip, frontText)
    }

    private fun onQuizAnswered(item: SItem, chosen: Int, buttons: List<Button>, feedback: AnswerFeedback, nextBtn: Button, miniBar: LevelBar) {
        if (sAnswered) return
        sAnswered = true
        sChosen = chosen
        val xpBefore = store.xp
        val levelBefore = currentLevel(xpBefore)
        val message = applyAnswer(item.q, chosen == item.answerIndex)
        persistSession()
        renderAnswered(item, feedback, nextBtn, null, message = message, animateBar = true, xpBefore = xpBefore, levelBefore = levelBefore, buttons = buttons, miniBar = miniBar)
    }

    private fun onCardJudged(item: SItem, remembered: Boolean, feedback: AnswerFeedback, nextBtn: Button, miniBar: LevelBar) {
        if (sAnswered) return
        sAnswered = true
        sCardRevealed = false
        sChosen = if (remembered) 1 else 0
        val xpBefore = store.xp
        val levelBefore = currentLevel(xpBefore)
        val message = applyAnswer(item.q, remembered)
        persistSession()
        renderAnswered(item, feedback, nextBtn, null, message = message, animateBar = true, xpBefore = xpBefore, levelBefore = levelBefore, miniBar = miniBar)
    }

    private fun renderAnswered(
        item: SItem, feedback: AnswerFeedback, nextBtn: Button, scrollCol: LinearLayout?,
        animateBar: Boolean, xpBefore: Int = store.xp, levelBefore: Int = currentLevel(xpBefore),
        buttons: List<Button>? = null, miniBar: LevelBar? = null, message: String? = null,
    ) {
        val q = item.q
        val levelNow = currentLevel()
        val correct = when (sResults.getOrNull(sIndex)) {
            '1' -> true
            '0' -> false
            else -> if (q.type == QType.CARD) sChosen == 1 else sChosen == item.answerIndex
        }
        // Celebration (v0.13.0): correct answers feel good — a bounce on the
        // winning button, a haptic tick and a chime; a level-up earns
        // the fanfare. Wrong answers get none of it (never a punishment).
        if (correct && animateBar) {
            val target = if (q.type == QType.CARD) feedback else buttons?.getOrNull(item.answerIndex)
            if (target != null) bounce(target)
            Sfx.forAnswer(true, levelNow > levelBefore, store.xp > xpBefore, sStreak, sCorrect)?.let {
                content.pulse(it.answerCue())
                Sounds.play(this, it)
            }
        }
        watcher?.react(correct, animateBar)
        if (q.type != QType.CARD) {
            val btns = buttons ?: (scrollCol?.tag as? List<*>)?.filterIsInstance<Button>() ?: emptyList()
            btns.forEachIndexed { i, b ->
                b.isEnabled = false
                // Old saves have indices only. Never attribute revised choice text to a past answer.
                if (i != sChosen || sLastAnswerDay == null) {
                    b.visibility = View.GONE
                    return@forEachIndexed
                }
                val paint = if (correct) look.right else look.miss
                b.text = (if (correct) "○ " else "× ") + item.choices[i]
                b.contentDescription = "あなたの回答：${item.choices[i]}"
                b.setTextColor(paint.second)
                b.background = choiceFace(paint)
            }
        }
        if (miniBar != null) {
            (miniBar.root.parent as View).visibility = View.VISIBLE
            val endProgress = LevelSystem.progressInLevel(store.xp, levelNow)
            val startProgress = LevelSystem.progressInLevel(xpBefore, levelBefore)
            miniBar.animate(startProgress, endProgress, levelNow > levelBefore) {
                miniBar.describeLevel(levelNow, approxQuestionsLeft(store.xp))
            }
        }
        showFeedback(item, correct, feedback, store.xp - xpBefore,
            levelNow.takeIf { it > levelBefore }, animateBar, message)
        nextBtn.text = advanceLabel()
        asPrimary(nextBtn)
        if (animateBar && !nextBtn.isInTouchMode) {
            feedback.details.doOnLayout { it.requestFocus() }
        }
    }

    /** Small celebratory bounce (v0.13.0); skipped when motion is reduced. */
    internal fun bounce(view: View) {
        if (reduceMotion()) return
        view.animate().scaleX(1.025f).scaleY(1.025f).setDuration(80)
            .withEndAction { view.animate().scaleX(1f).scaleY(1f).setDuration(140).start() }
            .start()
    }

    /** The label and grading use the same rule. A practice set stays practice across midnight. */
    private fun countsForProgress(q: Question, state: ReviewLogic.State?, today: Long): Boolean {
        if (sMode == 1) return false
        if (state == null || ReviewLogic.isDue(state, today)) return true
        if (!ReviewLogic.isSpotCheckDue(state, today)) return false
        return store.isConfirm(q.id) || (store.lastSpotCheckDay != today &&
            reviewQueue(today, store.allStates()).spotCheck?.id == q.id)
    }

    private fun applyAnswer(q: Question, correct: Boolean): String? {
        val today = ProgressStore.today()
        sLastAnswerDay = today
        sRecallId = sRecallId?.takeUnless { it == q.id }
        if (store.deferredTrialId == q.id) store.deferredTrialId = null
        val before = store.stateFor(q.id)
        val isConfirmation = store.isConfirm(q.id)
        sPractice = !countsForProgress(q, before, today)
        val assisted = correct && !sIndependent && graduationQuiz(q)
        // 覚えた問題は、選択肢を見る前に言えたときだけ確かめたことにする。
        val unproven = correct && !sIndependent && spotQuiz(q)
        var graduated = false
        if (sPractice) {
            // An early miss can bring back the scene, never the graded question.
            val recall = store.recallDay(q.id)
            if (!correct && (recall == 0L || recall > today + 1))
                store.planRecall(q.id, today, independently = false)
        } else {
            if (before != null && !isConfirmation && ReviewLogic.isSpotCheckDue(before, today))
                store.lastSpotCheckDay = today
            if (before != null && (unproven || ReviewLogic.isSpotCheckMiss(before, correct, today))) {
                store.saveState(q.id, ReviewLogic.onSpotCheckMiss(before, today))
                store.setConfirm(q.id, true)
            } else {
                // A correct recognition still earns points. Keep the two successes for tomorrow.
                val after = if (assisted) requireNotNull(before).copy(dueDay = today + 1)
                    else ReviewLogic.onAnswer(before ?: ReviewLogic.initial(today), correct, today)
                store.saveState(q.id, after)
                graduated = before != null && !ReviewLogic.isGraduated(before) && ReviewLogic.isGraduated(after)
                if (correct && isConfirmation) store.setConfirm(q.id, false)
            }
            sStreak = if (correct) sStreak + 1 else 0
            if (correct) sXp += store.addXp(before != null && before.box > 0, sStreak)
        }
        store.totalAnswered += 1
        sResults[sIndex] = if (correct) '1' else '0'
        if (correct) {
            store.totalCorrect += 1
            sCorrect += 1
        }
        book.answer(q, correct, before, sStreak, graduated, store.totalAnswered, store.totalCorrect, sMode)
        if (onboarding == null) {
            val line = Warden.at(currentLevel()).answer(correct, q.type == QType.CARD, sStreak, store.totalAnswered)
            sCurrentReaction = line.takeUnless { it in sReactions }
            sReactions = sReactions + line
        }
        return when {
            assisted -> "正解！ 明日は4択を見る前に言えたら卒業。"
            unproven -> "正解！ 3日後にまた思い出そう。"
            graduated -> "この問題は卒業！"
            !sPractice && correct && (isConfirmation || before?.streak == 0) -> "今度は思い出せた！"
            else -> null
        }
    }

    private fun showFeedback(
        item: SItem, correct: Boolean, feedback: AnswerFeedback, xpGain: Int,
        newLevel: Int?, animate: Boolean, message: String?,
    ) {
        val q = item.q
        feedback.removeAllViews()
        feedback.visibility = View.VISIBLE
        val short = resources.configuration.screenHeightDp < 700
        feedback.setPadding(0, dp(if (short) 2 else 8), 0, 0)
        val headline = when {
            message != null -> message +
                (newLevel?.let { "\nLv. $it にアップ！" } ?: "")
            newLevel != null -> if (q.type == QType.CARD) "思い出せた！ Lv. $newLevel にアップ！"
                else "正解！ Lv. $newLevel にアップ！"
            q.type == QType.CARD -> if (correct) "思い出せた！" else "まだだった"
            correct -> "正解！"
            else -> "正解は「${item.choices[item.answerIndex]}」"
        }
        if (sLastAnswerDay == null) feedback.addView(label("更新前の採点記録です。解説は現在の内容です。", sizeSmall, look.sub))
        val gained = if (correct && xpGain > 0)
            label("+$xpGain ポイント" + if (sStreak >= 2) "　${sStreak}連続正解" else "", sizeSmall, look.sub) else null
        if (gained == null || largeText) {
            feedback.addView(heading(headline, look.accent))
            gained?.let { feedback.addView(it) }
        } else feedback.addView(LinearLayout(this).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(heading(headline, look.accent), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(gained)
        })
        val explanation = label(q.explanation, sizeBody, look.text, bodyLeading = true)
        feedback.addView(explanation)
        if (q.everydayUse.isNotBlank())
            feedback.addView(label("使うとき　${q.everydayUse}", sizeSmall, look.sub, bodyLeading = true))
        if (sPractice && !correct) {
            feedback.addView(label("ホームの「思い出す練習」で、もう一度。", sizeSmall, look.sub))
        }
        if (newLevel == LevelSystem.MAX_LEVEL) {
            feedback.addView(voice("認めない。お前なんかが、大人になれるはずが――"))
            feedback.addView(verdict(), matchWrap(6))
            feedback.addView(voice(Warden.SURRENDER), matchWrap(6))
        } else {
            // 小さい画面で間違えたときは、理由と使い方を読む場所を先に取る。
            sCurrentReaction?.takeIf { correct || !short }
                ?.let { feedback.addView(voice(it), matchWrap(if (short) 0 else 6)) }
        }
        if (animate && !reduceMotion()) explanation.arrive(4f)
        feedback.details.visibility = View.VISIBLE
    }

    /** 答えを使う前の注意。解説の「詳しく見る」と「言葉で探す」で同じものを出す。 */
    private fun LinearLayout.addSourceNotes(q: Question, reference: QuestionReference) {
        if (reference.url == null) {
            val note = when (q.category) {
                "マナー" -> "作法は相手や地域によって異なります。招待状や主催者の案内があれば、そちらを優先しましょう。"
                "敬語" -> "相手との関係や、社内か社外かによって言い方が変わります。"
                else -> "参考　${reference.title}"
            }
            addView(label(note, sizeSmall, look.sub, bodyLeading = true), matchWrap(12))
        }
        val reviewNote = when {
            reference.reviewedOn != null -> "${reference.reviewedOn.let { "${it.year}年${it.monthValue}月${it.dayOfMonth}日" }}に、答えを出典で確かめました。"
            reference.priorityReview -> "制度は変わることがあります。使う前に最新の資料も確かめてください。"
            else -> null
        }
        if (reviewNote != null) addView(label(reviewNote, sizeSmall, look.sub, bodyLeading = true), matchWrap(6))
        if (reference.reviewedOn != null && reference.needsReview(LocalDate.now()))
            addView(label("時間がたっています。最新の資料も確かめてください。", sizeSmall, look.sub))
        if (reference.url != null && !reference.isSource) addView(label("参考の資料です。答えの出典ではありません。", sizeSmall, look.sub))
    }

    // Keep both actions outside the scrolling explanation, including on session restore.
    private inner class AnswerFeedback(q: Question) : LinearLayout(this@MainActivity) {
        init {
            orientation = VERTICAL
            visibility = View.GONE
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }

        val details = quietButton("詳しく見る") {
            val reference = QuestionSources.referenceFor(q)
            val prefix = if (reference.isSource) "出典" else "関連資料"
            // 解説は問題の画面で読めるので、ここでは繰り返さない。
            notice("もっと詳しく") { close ->
                addView(applicationCards(listOf(q)), matchWrap(4))
                reference.url?.let { url ->
                    addView(secondaryButton("${prefix}を開く　${reference.title}") { openPage(url) }, matchWrap(16))
                }
                addSourceNotes(q, reference)
                if (store.notebookFound) addView(pairedActions(notebookButton({
                    book.genreTip(q.category, currentLevel())
                }, "仲間のメモ", quiet = true), quietButton("自分のページに貼る") {
                    NotebookScreen(this@MainActivity, book, currentLevel()).attach(q)
                }), matchWrap(8))
                addView(quietButton("閉じる") { close() })
            }
        }.apply { visibility = View.GONE }
    }

    private fun goNext() {
        if (!sAnswered && SystemClock.uptimeMillis() - sShownAt < SKIP_GUARD_MS) return
        content.pulse()
        if (!sAnswered) {
            sResults[sIndex] = '-'
            sStreak = 0
        }
        sIndex++
        sItems.getOrNull(sIndex)?.q?.let { sRecallId = it.id.takeIf { _ -> recallFirst(it) } }
        sCurrentReaction = null
        sPractice = false
        sIndependent = false
        sCardRevealed = false
        sAnswered = false
        sChosen = -1
        persistSession()
        sShownAt = SystemClock.uptimeMillis()
        if (sIndex < sItems.size) showQuestion() else showResult()
    }

    // ---------- Result (E): one tooth per question ----------
    private fun genreRow(cat: String, score: String?, graduated: Int): View {
        if (largeText || (graduated > 0 && resources.configuration.screenWidthDp < 360)) {
            return column(side = 0, top = 8).apply {
                addView(label(cat, sizeBody, look.text))
                if (score != null) addView(label(score, sizeSmall, look.sub))
                if (graduated > 0) addView(label("卒業 +$graduated", sizeSmall, look.accent))
            }
        }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(label(cat, sizeBody, look.text), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        if (score != null) row.addView(label(score, sizeBody, look.text))
        if (graduated > 0) row.addView(label("卒業 +$graduated", sizeBody, look.accent), LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(12) })
        return row
    }

    private fun usedCountLabel(count: Int) = "暮らしで使えた　${count}問"

    // Limit the requested rectangle so large type never scrolls past the start of the answer.
    private fun View.revealInScroll() {
        doOnLayout { view ->
            view.post {
                if (view.isShown) view.requestRectangleOnScreen(
                    android.graphics.Rect(0, 0, view.width, minOf(view.height, dp(210))), reduceMotion()
                )
            }
        }
    }

    private fun pairedActions(first: Button, second: Button) = LinearLayout(this).apply {
        orientation = if (largeText) LinearLayout.VERTICAL else LinearLayout.HORIZONTAL
        listOf(first, second).forEachIndexed { i, child ->
            addView(child, if (largeText) matchWrap(4) else
                LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = dp(i * 8)
                })
        }
    }

    private fun recallPrompt(q: Question, position: String, onRated: (() -> Unit)?): LinearLayout {
        val panel = column(side = 0)
        val day = store.recallDay(q.id)
        val due = if (day in 1..ProgressStore.today()) "もう一度　" else ""
        panel.addView(label("$due${q.category}　$position", sizeSmall, look.sub))
        val turn = if (onRated != null) turns[q.id] else null
        val ticketDay = ProgressStore.today()
        val fromTicket = onRated != null && store.dueTicket(ticketDay)?.id == q.id
        if (q.figure.isNotEmpty() && turn == null) {
            panel.addView(SignView(this, q.figure), LinearLayout.LayoutParams(dp(80), dp(80)))
        }
        if (turn != null) panel.addView(label("場面を変えて", sizeSmall, look.accent))
        val prompt = label(turn?.prompt ?: q.scene, sizeBody, look.text, bodyLeading = true)
        prompt.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        panel.addView(prompt, matchWrap(4))
        val hint = label(turn?.hint ?: q.recallHint, sizeBody, look.text).apply {
            visibility = View.GONE
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        val answer = column(side = 0).apply {
            visibility = View.GONE
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
            addView(label(turn?.answer ?: q.applicationAnswer, sizeBody, look.accent))
            val example = if (turn == null) q.everydayUse else "元の場面　${q.scene}　${q.applicationAnswer}"
            addView(label(example, sizeBody, look.text, bodyLeading = true), matchWrap(6))
        }
        val scheduled = label("", sizeSmall, look.sub).apply {
            visibility = View.GONE
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        var usedHint = fromTicket && store.ticketHinted(ticketDay)
        lateinit var ratings: View
        var rated = false
        fun rate(remembered: Boolean) {
            if (rated && onRated != null) return
            rated = true
            if (onRated != null) ratings.visibility = View.GONE
            val independent = remembered && !usedHint
            if (fromTicket) store.rateTicket(q.id, ProgressStore.today(), independent)
            else store.rateRecall(q.id, ProgressStore.today(), independent)
            scheduled.text = when {
                fromTicket && independent -> "★ 切符にスタンプ！　ひまわり「昨日のこと、覚えてたね」"
                independent -> "7日後から、またホームで"
                remembered -> "ヒントで言えた。明日は、ヒントなしでもう一度。"
                else -> "明日、ホームでもう一度"
            }
            scheduled.visibility = View.VISIBLE
            onRated?.invoke()
            scheduled.revealInScroll()
        }
        ratings = pairedActions(secondaryButton("言えた") { rate(true) },
            secondaryButton("まだだった") { rate(false) })
        answer.addView(ratings, matchWrap(8))
        answer.addView(scheduled)
        answer.addView(quietButton("元の問題と比べる") {
            notice("元の問題", q.prompt) { close ->
                if (q.figure.isNotEmpty()) {
                    addView(SignView(this@MainActivity, q.figure), LinearLayout.LayoutParams(dp(80), dp(80)))
                }
                addView(label(q.answerText, sizeBody, look.accent), matchWrap(6))
                addView(label(q.explanation, sizeBody, look.text, bodyLeading = true))
                addView(primaryButton("場面に戻る") { close() }, matchWrap(8))
            }
        })
        val help = quietButton("ヒント") {
            usedHint = true
            if (fromTicket) store.markHint(ticketDay)
            hint.visibility = View.VISIBLE
            hint.revealInScroll()
        }
        lateinit var reveal: Button
        reveal = secondaryButton("答え合わせ") {
            val opening = answer.visibility == View.GONE
            answer.visibility = if (opening) View.VISIBLE else View.GONE
            hint.visibility = View.GONE
            help.isEnabled = !opening
            reveal.text = if (opening) "答えを隠す" else "答え合わせ"
            if (opening) answer.revealInScroll() else prompt.revealInScroll()
        }
        panel.addView(pairedActions(help, reveal), matchWrap(4))
        panel.addView(hint, matchWrap(6))
        panel.addView(answer, matchWrap(6))
        return panel
    }

    private fun applicationCards(items: List<Question>, tally: TextView? = null, onRated: (() -> Unit)? = null): LinearLayout {
        val box = column(side = 0)
        var index = 0
        // お知らせの中でも、作り直したカードの色を最初と揃える。
        val board = look
        fun render() {
            val place = look
            look = board
            box.removeAllViews()
            val q = items[index]
            val position = if (items.size > 1) "${index + 1}/${items.size}" else ""
            val card = recallPrompt(q, position, onRated)
            box.addView(card, matchWrap())
            if (box.isAttachedToWindow) card.revealInScroll()
            var search: Button? = null
            if (tally != null) {
                fun useLabel() = if (q.id in store.usedIds()) "使えた記録を取り消す" else "実生活で使えたと記録"
                lateinit var record: Button
                record = quietButton(useLabel()) {
                    store.toggleUsed(q.id)
                    book.used(store.usedIds().size)
                    tally.text = usedCountLabel(store.usedIds().size)
                    record.text = useLabel()
                }
                box.addView(record)
                if (items.size > 1) search = quietButton("使った場面を探す") {
                    notice("学んだジャンル", "実際に使った場面を選べます") { close ->
                        items.groupBy { it.category }.forEach { (name, group) ->
                            addView(choiceButton("$name　${group.size}問") {
                                close()
                                notice(name, "✓ は記録済みです") { done ->
                                    val used = store.usedIds()
                                    group.forEach { item ->
                                        val mark = if (item.id in used) "✓ " else ""
                                        addView(choiceButton(mark + item.scene) {
                                            done()
                                            index = items.indexOf(item)
                                            render()
                                        }, matchWrap(6))
                                    }
                                    addView(quietButton("閉じる") { done() })
                                }
                            }, matchWrap(6))
                        }
                        addView(quietButton("閉じる") { close() })
                    }
                }
            }
            if (items.size > 1) {
                val next = quietButton(if (index == items.lastIndex) "最初の場面に戻る" else "次の場面へ") {
                    index = (index + 1) % items.size
                    render()
                }
                box.addView(search?.let { pairedActions(it, next) } ?: next)
            }
            look = place
        }
        render()
        return box
    }

    /** A single loose ticket. It does not open the notebook or mark any page as read. */
    private fun takeaway(q: Question, allMissed: Boolean): View = column(side = 14, top = 8, bottom = 10).apply {
        background = solid(Park.CREAM, 6, Park.MUSTARD, 2)
        if (allMissed) {
            val note = scraps.first { it.id == "again" }
            addView(label("ひまわりの切符", sizeSmall, Park.TEAL))
            addView(label("「${note.title}。${note.body}」", sizeBody, Park.TEAL, bodyLeading = true))
        } else {
            addView(label("おみやげの切符　${q.category}", sizeSmall, Park.TEAL))
        }
        if (q.figure.isNotEmpty()) {
            val side = dp(if (resources.configuration.screenHeightDp < 700) 56 else 72)
            addView(SignView(this@MainActivity, q.figure),
                LinearLayout.LayoutParams(side, side).apply { gravity = Gravity.CENTER_HORIZONTAL })
        }
        addView(label(q.scene, sizeSmall, Park.TEAL), matchWrap(4))
        addView(label(q.applicationAnswer, sizeBody, Park.TEAL))
        if (q.everydayUse.isNotBlank() && q.applicationAnswer !in q.everydayUse)
            addView(label(q.everydayUse, sizeSmall, Park.TEAL, bodyLeading = true), matchWrap(2))
    }

    private fun showResult(ticketOffered: Boolean = false) {
        // 採点を終えたあとで応用を開く。本問の答えを先に見せない。
        if (!ticketOffered && !sCounted && sMode == 0 && sLastAnswerDay == ProgressStore.today()) {
            store.dueTicket(ProgressStore.today())?.let { q ->
                onNewDay = {}
                notice("昨日の切符　${q.category}", "ひまわり「昨日の切符、まだ持ってる？」",
                    onDismiss = { if (!isFinishing && !isDestroyed) showResult(ticketOffered = true) }) { close ->
                    val finish = primaryButton("結果を見る") { close() }
                    finish.visibility = View.GONE
                    val later = quietButton("あとで練習する") { close() }
                    addView(applicationCards(listOf(q)) {
                        finish.visibility = View.VISIBLE
                        later.visibility = View.GONE
                    })
                    addView(finish, matchWrap(8))
                    addView(later)
                }
                return
            }
        }
        showingResult = true
        backToHome.isEnabled = true
        val justFinished = !sCounted
        if (!sCounted) {
            book.finish(sResults.concatToString(), sMode == 0)
            sCounted = true
            // 日課の日付を書き換える前に見る。同じ日の2セット目からは、日課ではなくおかわり。
            sExtra = sMode == 0 && sLastAnswerDay != null && store.lastDailyDay == sLastAnswerDay
            persistSession(completed = true)
        }
        enter(World.GATE)
        selectTab(when (Look.worldForMode(sMode)) { World.FORTUNE -> 1; World.WHEEL -> 2; else -> 0 })
        val newLevel = currentLevel(store.xp)
        val startLevel = sStartLevel
        val leveledUp = newLevel > startLevel
        val skipped = sResults.count { it == '-' }
        val attempted = sItems.size - skipped
        val today = ProgressStore.today()
        val answerDay = sLastAnswerDay
        val previous = attempted > 0 && answerDay != today
        val recap = learningRecap(sItems.map { it.q }, sResults)
        val title = LevelSystem.titleForLevel(newLevel)

        val warden = Warden.at(newLevel)
        val escaped = leveledUp && warden == Warden.DEFEATED
        val hero = GateScene(this, sResults.concatToString(), newLevel)
        // The marquee is now smaller. Keep the full accessible score in scalable text below.
        val gentle = attempted > 0 && sCorrect == 0
        val marquee = if (attempted == 0 || gentle) "★" else "$sCorrect/$attempted"
        hero.lettering(marquee, 103f, 30f, 184f, 88f, 48f, type.numbers(World.GATE),
            hex("#FFF0B0")).importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO

        // Make the score and growth visible before the per-genre breakdown.
        val main = column(top = 14, bottom = 4)
        val rest = column(top = 14, bottom = 20)
        if (escaped) {
            main.addView(verdict())
            main.addView(voice("出口はあちらでございます。……二度とお越しになりませんように。"), matchWrap(6))
            main.addView(mustKnowCount(), matchWrap(8))
        }
        val score = if (attempted == 0) "全問スキップ" else "${attempted}問中 ${sCorrect}問正解"
        if (gentle) {
            main.addView(heading("ひとつ、持って帰ろう。", look.accent))
            recap.firstOrNull()?.let { main.addView(takeaway(it, allMissed = true), matchWrap(8)) }
        } else (if (escaped) rest else main).addView(if (escaped) label(score, sizeBody, look.text) else heading(score, look.accent))
        val levelRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        levelRow.addView(label(if (leveledUp) "レベルアップ！" else title, sizeBody, look.text),
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        levelRow.addView(label("Lv. $newLevel", 20f, look.text, number = true))
        val growth = if (escaped) rest else main
        if (!gentle || warden == Warden.DEFEATED) growth.addView(levelRow)
        val bar = LevelBar(bulbs = true)
        bar.describeLevel(newLevel, approxQuestionsLeft(store.xp))
        if (!gentle) growth.addView(bar.root, matchWrap(4))
        val summary = listOfNotNull(
            when {
                attempted == 0 -> null
                sXp == 0 && (sMode == 1 || sCorrect > 0) -> "自主練は加点なし"
                sXp == 0 -> null
                else -> "+$sXp ポイント"
            },
            if (skipped > 0) "スキップ ${skipped}問" else null,
            when {
                attempted == 0 -> null
                answerDay == null -> "前回の記録"
                previous -> LocalDate.ofEpochDay(answerDay).let { "${it.monthValue}月${it.dayOfMonth}日の記録" }
                sMode == 0 -> (if (sExtra) "おかわり" else "今日の日課") + "　${sItems.size}問完了"
                else -> null
            }
        )
        if (summary.isNotEmpty()) growth.addView(label(summary.joinToString("　"), sizeSmall, look.sub), matchWrap(6))
        if (!escaped) {
            if (leveledUp && title != LevelSystem.titleForLevel(startLevel))
                main.addView(label("園での称号：「$title」", sizeBody, look.accent))
            val line = warden.result(sCorrect, attempted, skipped, answerDay ?: today)
            if (line !in sReactions && (attempted == 0 || sCorrect > 0))
                main.addView(voice(line), matchWrap(6))
            goal(newLevel, store.allStates())?.let { main.addView(label(it, sizeBody, look.text), matchWrap(6)) }
        }
        val afterGrads = currentGradsSnapshot()
        if (gentle) rest.addView(label(score, sizeSmall, look.sub))
        if (escaped && store.notebookFound) main.addView(notebookButton({ "win" }, "仲間の最後のページを開く"), matchWrap(8))
        // 管理人の独り言は、言葉ができたときだけ出す。「考え中」は出さない。
        // できなければ、上の台詞だけが残る。
        if (!escaped && sCorrect > 0 && skipped == 0) {
            val aiBody = label(sAiComment?.let { "管理人の独り言「$it」" } ?: "", sizeBody, look.text)
            aiBody.visibility = if (sAiComment != null) View.VISIBLE else View.GONE
            rest.addView(aiBody)
            if (justFinished && sAiComment == null && !sAiRequested) {
                sAiRequested = true
                val bestGenre = Questions.categories.maxByOrNull { cat ->
                    sItems.indices.count { sItems[it].q.category == cat && sResults.getOrNull(it) == '1' }
                }?.takeIf { cat ->
                    sItems.indices.any { sItems[it].q.category == cat && sResults.getOrNull(it) == '1' }
                }
                val stats = SessionStats(sCorrect, attempted, bestGenre, newLevel, title, leveledUp)
                val session = sItems
                aiScope.launch {
                    val text = onDeviceAi.sessionComment(stats)
                    if (text != null && showingResult && sItems === session) {
                        sAiComment = text
                        aiBody.text = "管理人の独り言「$text」"
                        aiBody.visibility = View.VISIBLE
                    }
                }
            }
        }


        // The owl — did it evolve? (v0.17.0)
        val form = owlForm(newLevel)
        val evolved = form.stage > OwlGrowth.stageForLevel(startLevel)
        val owlRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val owlView = OwlPortrait(this, form)
        owlView.contentDescription = "管理人のフクロウ。現在の姿は${OwlGrowth.stageName(form.stage, form.path)}"
        val portraitSize = dp(if (largeText) 54 else 68)
        owlRow.addView(owlView, LinearLayout.LayoutParams(portraitSize, portraitSize))
        val owlTexts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, 0, 0) }
        val branchReady = !escaped && attempted > 0 && OwlGrowth.canBranch(newLevel) &&
            form.path == OwlGrowth.PATH_NONE && store.offerDisguise()
        if (evolved) {
            owlTexts.addView(heading("管理人が変装した！", look.accent))
            owlTexts.addView(label("${OwlGrowth.stageName(form.stage, form.path)}に着替えた", sizeBody, look.text))
        }
        // v0.18.0 (案5): Lv.40 / Lv.50 earn the owl a new accessory.
        val beforeAcc = OwlGrowth.accessoryFor(startLevel)
        val afterAcc = OwlGrowth.accessoryFor(newLevel)
        if (afterAcc > beforeAcc) {
            val accText = when {
                beforeAcc == 0 && afterAcc >= 2 -> "胸の金バッジと王冠をつけた"
                afterAcc >= 2 -> "帽子が王冠に替わった"
                else -> "胸に金のバッジをつけた"
            }
            owlTexts.addView(label(accText, sizeSmall, look.accent))
        }
        owlRow.addView(owlTexts, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        // 姿が変わった日だけ見せる。選べる日は、選択肢そのものが新しい姿を見せる。
        val newLook = evolved || afterAcc > beforeAcc
        if (newLook && !branchReady) main.addView(owlRow, matchWrap(10))
        if (branchReady) {
            main.addView(heading("管理人の変装を指定する"), matchWrap(8))
            main.addView(evolutionOptions(form) { showResult() }, matchWrap(6))
            main.addView(label("「園の案内」でいつでも選べます。", sizeSmall, look.sub), matchWrap(6))
        }
        if (!gentle) recap.firstOrNull()?.let { growth.addView(takeaway(it, allMissed = false), matchWrap(10)) }
        if (sMode == 0 && attempted > 0 && !escaped) {
            val note = when {
                !previous -> store.preview(today)
                answerDay == today - 1 && store.ticket(answerDay) != null -> store.opening(today)
                else -> null
            }
            if (note != null) main.addView(label(note, sizeBody, look.text, bodyLeading = true), matchWrap(8))
        }
        // 結果には卒業だけを出し、ジャンルごとの点数は内訳にまとめる。
        val scores = Questions.categories.mapIndexedNotNull { idx, cat ->
            val answered = sItems.indices.filter { sItems[it].q.category == cat && sResults.getOrNull(it) != '-' }
            if (answered.isEmpty()) return@mapIndexedNotNull null
            val graduated = afterGrads[idx] - sStartGrads.getOrElse(idx) { afterGrads[idx] }
            if (graduated > 0) rest.addView(genreRow(cat, null, graduated))
            val correct = answered.count { sResults.getOrNull(it) == '1' }
            cat to "${answered.size}問中 ${correct}問正解"
        }
        val recapTitle = if (previous) "前回のおさらい" else "今日のおさらい"
        val more = listOfNotNull(
            if (recap.isEmpty()) null else quietButton(recapTitle) {
                notice(recapTitle) { close ->
                    addView(applicationCards(recap), matchWrap(4))
                    addView(quietButton("閉じる") { close() })
                }
            },
            // A single genre already has its score in the heading.
            if (scores.size < 2) null else quietButton("ジャンル別の内訳") {
                notice("ジャンル別の内訳") { close ->
                    scores.forEach { (cat, score) -> addView(genreRow(cat, score, 0)) }
                    addView(quietButton("閉じる") { close() }, matchWrap(8))
                }
            })
        if (more.size == 2) rest.addView(pairedActions(more[0], more[1]), matchWrap(8))
        else more.forEach { rest.addView(it, matchWrap(8)) }

        val page = HeroPage(this, hero, main, rest).apply {
            minHero = 0.18f
            maxHero = if (branchReady || largeText) 0.23f else 0.28f
        }
        val finish = when {
            escaped -> primaryButton("大人としてホームへ") { showScreen(0) }
            previous && store.lastDailyDay != today -> primaryButton("今日の5問をはじめる") { requestSession(0) }
            branchReady -> secondaryButton("あとで選ぶ") { showScreen(0) }
            attempted == 0 -> primaryButton("もう一度挑戦する") {
                startSession(sMode, sItems.firstOrNull()?.q?.category, sItems.size)
            }
            else -> primaryButton("ホームへ戻る") { showScreen(0) }
        }
        setPage(page, hero, finish)
        onNewDay = { showResult() }

        val endProgress = LevelSystem.progressInLevel(store.xp, newLevel)
        if (!justFinished) {
            bar.set(endProgress)
            return
        }
        if (!reduceMotion()) {
            owlRow.arrive()
            rest.arrive(5f)
        }
        val startProgress = LevelSystem.progressInLevel(sStartXp, startLevel)
        // The result already names the final level. Show only its own progress.
        bar.animate(if (leveledUp) 0 else startProgress, endProgress, leveledUp = false)

        // A pause invalidates queued sounds even if we return to the same view.
        val epoch = feedbackEpoch
        fun live() = epoch == feedbackEpoch && onStage(hero)
        fun cue(delay: Long, action: () -> Unit) = hero.postDelayed({ if (live()) action() }, delay)
        val graduated = afterGrads.indices.any { afterGrads[it] > sStartGrads.getOrElse(it) { _ -> afterGrads[it] } }
        val big = Sfx.forResult(sCorrect, sItems.size, leveledUp && title != LevelSystem.titleForLevel(startLevel), evolved)
        val fanfare = leveledUp || (attempted > 0 && skipped == 0 && sCorrect == attempted)
        val milestone = !evolved && leveledUp && (newLevel % 10 == 0 || OwlGrowth.accessoryFor(newLevel) > OwlGrowth.accessoryFor(startLevel))
        // A slow frame can reveal several teeth at once. Keep their notes distinct.
        var earned = 0
        var played = 0
        var finished = false
        var ringing = false
        fun playNext() {
            if (!live() || ringing) return
            if (played < earned) {
                ringing = true
                Sounds.play(this, Sfx.STAR, volume = 0.52f, rate = 0.94f + 0.06f * played)
                played++
                cue(95) {
                    ringing = false
                    playNext()
                }
            } else if (finished) {
                if (graduated) Sounds.play(this, Sfx.GRADUATE)
                val delay = if (graduated) Sfx.GRADUATE.ms else 50L
                cue(delay) {
                    if (fanfare) hero.pulse(TouchCue.REWARD)
                    if (evolved && !reduceMotion()) {
                        owlView.animate().scaleX(1.12f).scaleY(1.12f).setDuration(110)
                            .withEndAction {
                                owlView.animate().scaleX(1f).scaleY(1f).setDuration(180).start()
                            }.start()
                    }
                    when (big) {
                        null -> Unit
                        Sfx.CORRECT_C -> Sounds.play(this, big, volume = 0.7f, rate = 0.92f)
                        else -> Sounds.play(this, big)
                    }
                }
                if (milestone) cue(delay + (big?.ms ?: 0L)) { Sounds.play(this, Sfx.MILESTONE) }
            }
        }
        hero.reveal(onGold = {
            earned++
            playNext()
        }, onFinish = {
            finished = true
            playNext()
        })
    }

    /** Still the screen the person is looking at? Late sounds check this first. */
    private fun onStage(v: View): Boolean = v.isAttachedToWindow && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)

    // ---------- Review (F): the crystal ball knows what comes back today ----------
    private fun showReview() {
        enter(World.FORTUNE)
        val today = ProgressStore.today()
        val states = store.allStates()
        val reviews = reviewQueue(today, states)
        val due = reviews.questions
        val weak = practicePool(states, today)

        val level = currentLevel()
        val hero = FortuneScene(this, owlForm(level))
        val glass = hex("#F4FFE0")
        val learned = Questions.pool.filter { it.id in states }
        val planned = store.scheduled(learned, today).size
        hero.lettering(if (planned > 0) "問題の復習" else "今日の復習", 115f, 288f, 160f, 20f, 16f, type.words(World.FORTUNE), glass)
        if (due.isEmpty()) {
            hero.lettering("なし", 145f, 312f, 100f, 54f, 30f, type.words(World.FORTUNE), glass)
        } else {
            val n = SpannableStringBuilder("${due.size}")
            n.setSpan(FaceSpan(type.numbers(World.FORTUNE), 2.7f), 0, n.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            n.append("問")
            hero.lettering(n, 115f, 308f, 160f, 64f, 21f, type.words(World.FORTUNE), glass)
        }

        val actions = column(side = 0)
        val main = column(top = 14, bottom = 8)
        val saved = store.loadSession()?.takeIf { !it.counted && it.index < it.items.size }
        if (planned > 0) main.addView(secondaryButton("思い出す練習　今日の予定 ${planned}問") {
            showRecall(learned, ProgressStore.today()) { showReview() }
        })
        if (due.isEmpty()) {
            // 水晶玉の「なし」は文字を大きくしても変わらないので、そのときだけ本文でも伝える。
            if (largeText) main.addView(heading(if (planned > 0) "問題の復習はありません" else "今日の復習はありません"))
        } else if (largeText) {
            main.addView(heading("今日の復習　${due.size}問"))
        }
        if (due.isNotEmpty()) {
            val count = minOf(due.size, 5)
            val near = due.take(count).count { q ->
                val state = states.getValue(q.id)
                !ReviewLogic.isGraduated(state) && ReviewLogic.isGraduated(ReviewLogic.onAnswer(state, true, today))
            }
            if (near > 0) main.addView(label("今回の正解で卒業できる問題が${near}問", sizeBody, look.text))
            actions.addView(primaryButton(if (due.size > count) "まず${count}問を復習する" else "${count}問を復習する") { requestSession(2) })
        } else if (weak.isEmpty()) {
            if (saved != null) {
                actions.addView(mainOrExtra(isExtra(saved), resumeLabel(saved)) { resumeSavedSession() })
            } else {
                val done = store.lastDailyDay == today
                actions.addView(mainOrExtra(done, if (done) "おかわり5問" else "今日の5問をはじめる") {
                    requestSession(0)
                })
            }
        } else {
            actions.addView(primaryButton("もう一度練習（${minOf(weak.size, 5)}問）") { requestSession(1) })
        }
        val tomorrow = states.values.count { ReviewLogic.canGraduateTomorrow(it, today) }
        if (tomorrow > 0) main.addView(label("明日の正解で卒業できる問題が${tomorrow}問", sizeBody, look.text))
        if (weak.isNotEmpty() && due.isEmpty()) main.addView(label("自主練　加点なし・卒業に影響なし", sizeBody, look.text))
        val prediction = when {
            states.isEmpty() && level == 1 -> "キミの未来？ ずっと子供と出てるよ。"
            due.isEmpty() && level < 31 -> "今日はこのまま遊んでいこうよ。"
            else -> Warden.at(level).review
        }
        main.addView(voice(prediction))
        if (reviews.spotCheck != null) main.addView(label("覚えた問題が、今日は1問だけ戻っています", sizeSmall, look.sub), matchWrap(6))
        val rest = column(top = 4, bottom = 20)
        val cycle = "間違えた問題は翌日以降に出ます。3回続けて正解すると卒業です。"
        val guide = quietButton("復習のしくみ") {
            notice("復習のしくみ", cycle + "覚えた問題も、ときどき1問だけ戻ります。卒業の回と戻ってきた回は、選択肢を見る前に言えたら「言えた」を選んで答えよう。") { close ->
                if (weak.isNotEmpty()) addView(label("自主練は加点なし。正解しても間違えても、卒業までの回数と復習日は変わりません。", sizeBody, look.sub, bodyLeading = true))
                if (store.notebookFound) addView(notebookButton({
                    book.available(level).lastOrNull { it.section == "覚える工夫" }?.id
                }, "仲間の覚え方を読む"), matchWrap(12))
                addView(quietButton("閉じる") { close() }, matchWrap(4))
            }
        }
        when {
            // 初めての人には、押さなくても読めるように出しておく。
            states.isEmpty() -> rest.addView(label(cycle, sizeBody, look.sub, bodyLeading = true))
            due.isNotEmpty() && weak.isNotEmpty() -> {
                rest.addView(label("自主練　加点なし・卒業に影響なし", sizeSmall, look.sub))
                rest.addView(pairedActions(quietButton("もう一度練習（${minOf(weak.size, 5)}問）") {
                    requestSession(1)
                }, guide), matchWrap(8))
            }
            else -> rest.addView(guide, matchWrap(8))
        }
        setPage(HeroPage(this, hero, main, rest).apply {
            minHero = 0.2f
            maxHero = when {
                largeText -> 0.26f
                else -> 0.5f
            }
        }, hero, actions)
        onNewDay = ::showReview
    }

    // ---------- Categories (H): one gondola per genre ----------
    private fun showCategories() {
        enter(World.WHEEL)
        val states = store.allStates()
        val byGenre = Questions.categories.map { cat -> Questions.all.filter { it.category == cat } }
        val solved = byGenre.map { qs -> qs.count { q -> states[q.id]?.let(ReviewLogic::isGraduated) == true } }
        val learning = byGenre.mapIndexed { i, qs -> qs.count { it.id in states } - solved[i] }
        fun progress(i: Int) = "覚えた ${solved[i]}問　練習中 ${learning[i]}問"
        fun ticket() = "${Questions.categories[pickedGenre]}に挑戦"
        val start = primaryButton(ticket()) { requestSession(3, Questions.categories[pickedGenre]) }
        start.accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        val level = currentLevel()
        val hero = WheelScene(this, Questions.categories, level = level,
            solved = solved,
            totals = byGenre.map { it.size },
            learning = learning,
            selected = pickedGenre, words = type.words(World.WHEEL),
        ) {
            pickedGenre = it
            start.text = ticket()
            start.pulse()
            Sounds.wheel(this)
            bounce(start)
        }
        hero.lettering("カテゴリ", 20f, 16f, 110f, 34f, 24f, type.words(World.WHEEL), look.text)
        val main = column(top = 12, bottom = 8)
        main.addView(voice(Warden.at(level).wheel))
        val list = secondaryButton("一覧から選ぶ") {
            notice("ジャンルを選ぶ", "3回続けて正解すると卒業です。最後は選択肢を見ずに答えてから正解しよう。") { close ->
                addView(secondaryButton("言葉で探す") { close(); showSearch() }, matchWrap(8))
                Questions.categories.forEachIndexed { i, genre ->
                    val prefix = if (i == pickedGenre) "✓ " else ""
                    addView(choiceButton("$prefix$genre　全${byGenre[i].size}問\n${progress(i)}") {
                        close()
                        hero.pick(i)
                    }.apply { isSelected = i == pickedGenre }, matchWrap(8))
                }
                addView(quietButton("キャンセル") { close() }, matchWrap(4))
            }
        }
        main.addView(if (store.notebookFound) pairedActions(list, notebookButton({
            book.genreTip(Questions.categories[pickedGenre], level)
        }, "仲間のメモ")) else list, matchWrap(12))
        setPage(HeroPage(this, hero, main, null).apply { minHero = 0.6f }, hero, start)
    }

    /** 困ったその場で引く。問題を解かなくても、答えと使い方をすぐ読める。 */
    private fun showSearch() = notice("言葉で探す") { close ->
        val status = label("例　香典　敷金　AED", sizeSmall, look.sub).apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        val results = column(side = 0)
        val board = look
        val field = EditText(this@MainActivity).apply {
            hint = "調べたい言葉"
            textSize = sizeBody
            // 文字は欄の色に合わせる。お知らせの地の色に合わせると、欄と同じ色になる場所がある。
            setTextColor(board.option.second)
            setHintTextColor(board.fieldHint)
            typeface = type.words(board.world)
            setSingleLine()
            minHeight = dp(52)
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            background = solid(board.option.first, board.radius, board.option.third, board.lineWidth)
            setPadding(dp(14), dp(10), dp(14), dp(10))
        }
        field.doAfterTextChanged { typed ->
            val found = QuestionSearch.find(typed.toString())
            results.removeAllViews()
            status.text = when {
                typed.isNullOrBlank() -> "例　香典　敷金　AED"
                found.isEmpty() -> "見つかりませんでした。短い言葉で試してください。"
                found.size > QuestionSearch.LIMIT -> "${found.size}件のうち${QuestionSearch.LIMIT}件"
                else -> "${found.size}件"
            }
            val place = look
            look = board
            found.take(QuestionSearch.LIMIT).forEach { q ->
                results.addView(choiceButton(q.prompt) { showAnswer(q) }, matchWrap(6))
            }
            look = place
        }
        addView(field, matchWrap(8))
        addView(status, matchWrap(4))
        addView(results)
        addView(quietButton("閉じる") { close() }, matchWrap(4))
    }

    private fun showAnswer(q: Question) = notice(q.category, q.prompt) { close ->
        if (q.figure.isNotEmpty())
            addView(SignView(this@MainActivity, q.figure), LinearLayout.LayoutParams(dp(80), dp(80)))
        addView(heading(q.answerText, look.accent), matchWrap(6))
        addView(label(q.explanation, sizeBody, look.text, bodyLeading = true))
        if (q.everydayUse.isNotBlank())
            addView(label("使うとき　${q.everydayUse}", sizeBody, look.text, bodyLeading = true), matchWrap(6))
        val source = QuestionSources.referenceFor(q)
        addSourceNotes(q, source)
        source.url?.let { url -> addView(quietButton("${if (source.isSource) "出典" else "関連資料"}を開く") { openPage(url) }) }
        addView(quietButton("閉じる") { close() })
    }

    private fun openPage(url: String) = try {
        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, "ブラウザが見つかりません", Toast.LENGTH_SHORT).show()
    }

    // ---------- 記録の控え ----------
    private val saveBackup = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@registerForActivityResult
        val saved = try {
            contentResolver.openOutputStream(uri, "wt")?.use { it.write(Backup.write(this).toByteArray()) } != null
        } catch (_: IOException) { false } catch (_: SecurityException) { false }
        tell(if (saved) "控えを保存しました" else "控えを保存できませんでした",
            if (saved) null else "保存先を変えて、もう一度試してください。")
    }

    private val openBackup = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) offerRestore(uri)
    }

    private fun tell(title: String, message: String? = null) = notice(title, message) { close ->
        addView(primaryButton("閉じる") { close() }, matchWrap(12))
    }

    private fun showBackup() = notice("記録の控え",
        "機種を変えても続けられます。らくがきちょうに書いたことも入るので、置き場所に気をつけてください。") { close ->
        addView(secondaryButton("控えを保存する") { close(); pickFile { saveBackup.launch(Backup.FILE_NAME) } }, matchWrap(12))
        addView(secondaryButton("控えから戻す") { close(); pickFile { openBackup.launch(arrayOf("*/*")) } }, matchWrap(10))
        addView(quietButton("閉じる") { close() }, matchWrap(4))
    }

    private fun pickFile(open: () -> Unit) = try { open() } catch (_: ActivityNotFoundException) {
        tell("ファイルを選ぶ画面を開けませんでした")
    }

    internal fun offerRestore(uri: Uri) {
        val contents = try {
            contentResolver.openInputStream(uri)?.use { input ->
                val bytes = ByteArrayOutputStream()
                val buffer = ByteArray(64 * 1024)
                while (bytes.size() <= Backup.MAX_BYTES) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    bytes.write(buffer, 0, count)
                }
                if (bytes.size() > Backup.MAX_BYTES) null else Backup.read(bytes.toString("UTF-8"))
            }
        } catch (_: IOException) { null } catch (_: SecurityException) { null }
        if (contents == null) {
            tell("控えを読み込めませんでした", "今の記録は、そのまま残っています。")
            return
        }
        notice("この控えに戻しますか？",
            "控え　Lv.${contents.level}・覚えた必修 ${contents.remembered}問\n" +
                "今の記録　Lv.${currentLevel()}・覚えた必修 ${MustKnow.remembered(store.allStates())}問\n今の記録は、控えの内容に置き換わります。") { close ->
            addView(primaryButton("やめる") { close() }, matchWrap(14))
            addView(secondaryButton("控えに置き換える") {
                close()
                if (Backup.restore(this@MainActivity, contents)) {
                    showingResult = false
                    closeOnboarding()
                    showScreen(0)
                    tell("記録を戻しました")
                } else tell("記録を戻せませんでした", "今の記録は、そのまま残っています。")
            }, matchWrap(10))
        }
    }

    private fun caption(text: String) = label(text, sizeSmall, look.sub).apply {
        gravity = Gravity.CENTER_HORIZONTAL
    }

    internal fun heading(text: String, color: Int = look.text) = label(text, sizeHead, color).apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) isAccessibilityHeading = true
    }

    internal fun label(text: String, sizeSp: Float, color: Int, bodyLeading: Boolean = false, number: Boolean = false): TextView =
        TextView(this).apply {
            this.text = text
            textSize = sizeSp
            setTextColor(color)
            typeface = if (number) type.numbers(look.world) else type.words(look.world)
            if (bodyLeading) setLineSpacing(0f, 1.35f)
            setPadding(0, dp(3), 0, dp(3))
        }
}
