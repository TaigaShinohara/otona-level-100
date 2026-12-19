package com.taigashinohara.otonalevel100

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.util.EnumMap

/**
 * Celebration effects (v0.13.0, user request): haptics and sounds.
 * Everything is best-effort and wrapped so a missing vibrator or a busy
 * audio device can never break the quiz flow. Wrong answers get nothing —
 * celebration is a reward, never a punishment signal.
 */
/**
 * スマホのマナーに合わせる。サイレントでは音も振動も出さない。
 * マナー（バイブ）では振動だけ。音を出すのは通常モードのときだけ。
 * 設定画面は足さない。端末のモードが正です。
 */
object SoundPolicy {
    fun allowsSound(context: Context): Boolean = ringer(context) == AudioManager.RINGER_MODE_NORMAL

    fun allowsHaptic(context: Context): Boolean = ringer(context) != AudioManager.RINGER_MODE_SILENT

    private fun ringer(context: Context): Int = try {
        (context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager)?.ringerMode
            ?: AudioManager.RINGER_MODE_NORMAL
    } catch (e: Exception) {
        AudioManager.RINGER_MODE_NORMAL
    }
}

object Haptics {
    private fun vibrator(context: Context): Vibrator? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    } catch (e: Exception) {
        null
    }

    /** Short happy tick for a correct answer. */
    fun tick(context: Context) {
        if (!SoundPolicy.allowsHaptic(context)) return
        try {
            val v = vibrator(context) ?: return
            if (!v.hasVibrator()) return
            v.vibrate(VibrationEffect.createOneShot(35, VibrationEffect.DEFAULT_AMPLITUDE))
        } catch (e: Exception) {
            // Best effort only.
        }
    }

    /** Little fanfare pattern for level-ups and perfect sets. */
    fun fanfare(context: Context) {
        if (!SoundPolicy.allowsHaptic(context)) return
        try {
            val v = vibrator(context) ?: return
            if (!v.hasVibrator()) return
            v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 60, 70, 60, 70, 160), -1))
        } catch (e: Exception) {
            // Best effort only.
        }
    }
}

/** Every sound in the park. [ms] is how long it rings, so the next one can wait its turn. */
enum class Sfx(val res: Int, val ms: Long) {
    CORRECT_A(R.raw.sfx_correct_a, 500),
    CORRECT_B(R.raw.sfx_correct_b, 500),
    CORRECT_C(R.raw.sfx_correct_c, 500),
    STREAK(R.raw.sfx_streak, 750),
    LEVEL_UP(R.raw.sfx_level_up, 850),
    SET_DONE(R.raw.sfx_perfect, 1400),
    STAR(R.raw.sfx_star, 480),
    CARD_FLIP(R.raw.sfx_card_flip, 110),
    TITLE_UP(R.raw.sfx_title_up, 2150),
    EVOLVE(R.raw.sfx_evolve, 1450),
    MILESTONE(R.raw.sfx_milestone, 800),
    GRADUATE(R.raw.sfx_graduate, 180),
    PATH_CHOSEN(R.raw.sfx_path_chosen, 460);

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

    /** Silent and vibrate modes stay quiet. */
    fun play(context: Context, sfx: Sfx) {
        if (!SoundPolicy.allowsSound(context)) return
        pool?.play(ids[sfx] ?: return, 1f, 1f, 1, 0, 1f)
    }
}
