package com.taigashinohara.otonalevel100

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.Switch
import androidx.core.content.edit
import androidx.lifecycle.Lifecycle
import java.util.EnumMap

/** 園内の音は初回オフ。手動でオンにした人も端末のサイレントを優先。触覚は端末の設定に従う。 */
object SoundPolicy {
    private fun settings(context: Context) = context.getSharedPreferences("park_audio", Context.MODE_PRIVATE)

    fun isEnabled(context: Context): Boolean = settings(context).getBoolean("enabled", false)

    fun setEnabled(context: Context, enabled: Boolean) {
        settings(context).edit { putBoolean("enabled", enabled) }
        if (!enabled) {
            Music.pause()
            Sounds.stop()
        }
    }

    fun allowsSound(context: Context): Boolean =
        isEnabled(context) && ringer(context) != AudioManager.RINGER_MODE_SILENT

    private fun ringer(context: Context): Int = try {
        (context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)?.ringerMode
            ?: AudioManager.RINGER_MODE_SILENT
    } catch (e: Exception) {
        AudioManager.RINGER_MODE_SILENT
    }
}

/** 案内とホームで同じ設定を操作する。読み上げではスイッチとして状態を伝える。 */
internal fun MainActivity.soundToggle(): Button {
    fun label() = if (SoundPolicy.isEnabled(this)) "音 ON" else "音 OFF"
    lateinit var button: Button
    button = quietButton(label()) {
        val enabled = !SoundPolicy.isEnabled(this)
        SoundPolicy.setEnabled(this, enabled)
        button.text = label()
        button.pulse()
        if (enabled && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            Sounds.load(this)
            Music.start(this)
        }
    }
    button.contentDescription = "BGMと効果音"
    button.accessibilityDelegate = object : View.AccessibilityDelegate() {
        override fun onInitializeAccessibilityNodeInfo(host: View, info: AccessibilityNodeInfo) {
            super.onInitializeAccessibilityNodeInfo(host, info)
            info.className = Switch::class.java.name
            info.isCheckable = true
            info.isChecked = SoundPolicy.isEnabled(host.context)
        }
    }
    return button
}

internal enum class TouchCue { STEP, PRESS, CORRECT, REWARD, LEVEL_UP }

internal fun Sfx.answerCue(): TouchCue = when (this) {
    Sfx.LEVEL_UP -> TouchCue.LEVEL_UP
    Sfx.STREAK -> TouchCue.REWARD
    else -> TouchCue.CORRECT
}

internal fun View.pulse(cue: TouchCue = TouchCue.STEP) {
    if (!isAttachedToWindow || !isHapticFeedbackEnabled) return
    val effect = when (cue) {
        TouchCue.STEP -> HapticFeedbackConstants.VIRTUAL_KEY
        TouchCue.PRESS -> HapticFeedbackConstants.CONTEXT_CLICK
        else -> {
            if (Build.VERSION.SDK_INT >= 33 && playAccent(cue)) return
            if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM
            else HapticFeedbackConstants.CONTEXT_CLICK
        }
    }
    performHapticFeedback(effect)
}

// USAGE_TOUCH keeps the system's touch intensity and opt-out in effect even in silent mode.
@androidx.annotation.RequiresApi(33)
private fun View.playAccent(cue: TouchCue): Boolean {
    val vibrator = context.getSystemService(VibratorManager::class.java)?.defaultVibrator ?: return false
    if (!vibrator.hasVibrator()) return false
    val effect = when (cue) {
        TouchCue.CORRECT -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK)
        TouchCue.REWARD, TouchCue.LEVEL_UP -> {
            val click = VibrationEffect.Composition.PRIMITIVE_CLICK
            if (!vibrator.areAllPrimitivesSupported(click)) return false
            val rhythm = VibrationEffect.startComposition()
            if (cue == TouchCue.LEVEL_UP) {
                rhythm.addPrimitive(click, 0.55f)
                    .addPrimitive(click, 0.8f, 50)
                    .addPrimitive(click, 1f, 65)
            } else {
                rhythm.addPrimitive(click, 0.7f)
                    .addPrimitive(click, 1f, 50)
            }
            rhythm.compose()
        }
        else -> return false
    }
    vibrator.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
    return true
}

/** Every sound in the park. [ms] is how long it rings, so the next one can wait its turn. */
enum class Sfx(val res: Int, val ms: Long) {
    COVER(R.raw.book_cover, 370),
    PAPER(R.raw.book_paper, 290),
    PEEL(R.raw.book_peel, 200),
    PENCIL(R.raw.book_pencil, 420),
    WIND(R.raw.book_wind, 1380),
    CORRECT_A(R.raw.sfx_correct_a, 540),
    CORRECT_B(R.raw.sfx_correct_b, 550),
    CORRECT_C(R.raw.sfx_correct_c, 505),
    STREAK(R.raw.sfx_streak, 800),
    LEVEL_UP(R.raw.sfx_level_up, 930),
    SET_DONE(R.raw.sfx_perfect, 1560),
    STAR(R.raw.sfx_star, 480),
    CARD_FLIP(R.raw.sfx_card_flip, 210),
    TITLE_UP(R.raw.sfx_title_up, 2310),
    EVOLVE(R.raw.sfx_evolve, 1710),
    MILESTONE(R.raw.sfx_milestone, 800),
    GRADUATE(R.raw.sfx_graduate, 275),
    PATH_CHOSEN(R.raw.sfx_path_chosen, 600);

    companion object {
        /** After an answer. A wrong one is always silent. [earned] is false for off-schedule practice. */
        fun forAnswer(correct: Boolean, leveledUp: Boolean, earned: Boolean, streak: Int, nth: Int): Sfx? = when {
            !correct -> null
            leveledUp -> LEVEL_UP
            // 3rd, 5th, 7th in a row; the plain chimes keep their turn in between.
            earned && streak >= 3 && streak % 2 == 1 -> STREAK
            else -> listOf(CORRECT_A, CORRECT_B, CORRECT_C)[Math.floorMod(nth - 1, 3)]
        }

        /** The one big sound of a finished set: the rarest thing that happened wins. */
        fun forResult(correct: Int, total: Int, titleUp: Boolean, evolved: Boolean): Sfx? = when {
            evolved -> EVOLVE
            titleUp -> TITLE_UP
            correct > 0 && correct == total -> SET_DONE
            correct > 0 -> CORRECT_C
            else -> null
        }
    }
}

/** Plays [Sfx] over whatever the phone is already playing. Best effort, like the haptics. */
object Sounds {
    internal var pool: SoundPool? = null
        private set
    private val ids = EnumMap<Sfx, Int>(Sfx::class.java)
    private val ready = mutableSetOf<Int>()
    private data class Pending(val id: Int, val volume: Float, val rate: Float)
    private var pending: Pending? = null
    private val streams = mutableListOf<Int>()
    private var lastWheelTick: Long? = null

    /** 解凍は音を使う人だけ。起動時と、案内やホームでオンにしたときに先読みする。 */
    fun load(context: Context) {
        if (pool != null || !SoundPolicy.isEnabled(context)) return
        try {
            val p = SoundPool.Builder().setMaxStreams(6).setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
            ).build()
            val app = context.applicationContext
            // Registered on the main thread, before any asynchronous decode starts.
            p.setOnLoadCompleteListener { source, id, status ->
                if (source !== pool) return@setOnLoadCompleteListener
                if (status == 0) ready.add(id) else ids.values.remove(id)
                val request = pending ?: return@setOnLoadCompleteListener
                if (request.id != id) return@setOnLoadCompleteListener
                pending = null
                if (status == 0 && SoundPolicy.allowsSound(app)) {
                    playReady(source, id, request.volume, request.rate)
                }
            }
            for (s in Sfx.entries) {
                val id = p.load(app, s.res, 1)
                if (id != 0) ids[s] = id
            }
            pool = p
        } catch (e: Exception) {
            // Best effort only.
        }
    }

    /** The soft paper tap belongs to a moving gondola, not every frame of the spin. */
    fun wheel(context: Context) {
        val now = SystemClock.uptimeMillis()
        if (lastWheelTick?.let { now - it in 0L..89L } == true) return
        lastWheelTick = now
        play(context, Sfx.CARD_FLIP, volume = 0.32f, rate = 1.55f)
    }

    fun play(context: Context, sfx: Sfx, volume: Float = 1f, rate: Float = 1f) {
        // Never replay an older interaction after a more recent cue.
        pending = null
        if (!SoundPolicy.allowsSound(context)) return
        if (pool == null) load(context)
        val p = pool ?: return
        val id = ids[sfx] ?: return
        if (id !in ready) {
            pending = Pending(id, volume, rate)
            return
        }
        playReady(p, id, volume, rate)
    }

    private fun playReady(p: SoundPool, id: Int, volume: Float, rate: Float) {
        val stream = p.play(id, volume, volume, 1, 0, rate)
        if (stream != 0) {
            if (streams.size == 6) p.stop(streams.removeAt(0))
            streams.add(stream)
        }
    }

    /** Stop only this app's effects when navigating away or leaving the app. */
    fun stop() {
        pending = null
        streams.forEach { pool?.stop(it) }
        streams.clear()
        lastWheelTick = null
    }

    internal fun release() {
        stop()
        pool?.release()
        pool = null
        ids.clear()
        ready.clear()
    }
}
