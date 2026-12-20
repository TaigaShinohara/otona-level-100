package com.taigashinohara.otonalevel100

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.Build
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View
import java.util.EnumMap

/**
 * スマホのマナーに合わせる。サイレントでは音も振動も出さない。
 * マナー（バイブ）では振動だけ。音を出すのは通常モードのときだけ。
 * 設定画面は足さない。端末のモードが正です。
 */
object SoundPolicy {
    fun allowsSound(context: Context): Boolean = ringer(context) == AudioManager.RINGER_MODE_NORMAL

    fun allowsHaptic(context: Context): Boolean =
        ringer(context) != AudioManager.RINGER_MODE_SILENT // View respects system touch settings.

    private fun ringer(context: Context): Int = try {
        (context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)?.ringerMode
            ?: AudioManager.RINGER_MODE_SILENT
    } catch (e: Exception) {
        AudioManager.RINGER_MODE_SILENT
    }
}

/** Use the device's own tactile patterns, including its intensity and accessibility settings. */
internal enum class TouchCue { STEP, PRESS, REWARD }

internal fun View.pulse(cue: TouchCue = TouchCue.STEP) {
    if (!isAttachedToWindow || !isHapticFeedbackEnabled || !SoundPolicy.allowsHaptic(context)) return
    val effect = when (cue) {
        TouchCue.STEP -> HapticFeedbackConstants.CLOCK_TICK
        TouchCue.PRESS -> HapticFeedbackConstants.VIRTUAL_KEY
        TouchCue.REWARD -> if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM
            else HapticFeedbackConstants.CONTEXT_CLICK
    }
    performHapticFeedback(effect)
}

/** Every sound in the park. [ms] is how long it rings, so the next one can wait its turn. */
enum class Sfx(val res: Int, val ms: Long) {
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
        fun forResult(correct: Int, titleUp: Boolean, evolved: Boolean): Sfx? = when {
            evolved -> EVOLVE
            titleUp -> TITLE_UP
            correct > 0 -> SET_DONE
            else -> null
        }
    }
}

/** Plays [Sfx] over whatever the phone is already playing. Best effort, like the haptics. */
object Sounds {
    internal var pool: SoundPool? = null
        private set
    private val ids = EnumMap<Sfx, Int>(Sfx::class.java)
    private val streams = mutableListOf<Int>()
    private var lastWheelTick: Long? = null

    /** Decoding takes a moment, so this runs when the app opens. */
    fun load(context: Context) {
        if (pool != null) return
        try {
            val p = SoundPool.Builder().setMaxStreams(6).setAudioAttributes(
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
            ).build()
            for (s in Sfx.entries) ids[s] = p.load(context.applicationContext, s.res, 1)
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
        if (!SoundPolicy.allowsSound(context)) return
        val p = pool ?: return
        val id = ids[sfx] ?: return
        val stream = p.play(id, volume, volume, 1, 0, rate)
        if (stream != 0) {
            if (streams.size == 6) p.stop(streams.removeAt(0))
            streams.add(stream)
        }
    }

    /** Stop only this app's effects when navigating away or leaving the app. */
    fun stop() {
        streams.forEach { pool?.stop(it) }
        streams.clear()
        lastWheelTick = null
    }
}
