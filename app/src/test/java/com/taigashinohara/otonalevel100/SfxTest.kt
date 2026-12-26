package com.taigashinohara.otonalevel100

import android.media.AudioManager
import android.os.Looper
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSoundPool
import java.time.Duration

/** どの場面でどの音が鳴るか。間違いでは何も鳴らない。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-mdpi")
class SfxTest {
    @org.junit.Before
    fun onboardingAlreadySeen() {
        finishOnboarding()
        SoundPolicy.setEnabled(RuntimeEnvironment.getApplication(), true)
    }

    @After
    fun releaseSounds() {
        Music.release()
        Sounds.release()
    }

    @Test
    fun firstTapWaitsForItsSampleAndPlaysOnceWithOriginalSettings() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        a.getSystemService(AudioManager::class.java).ringerMode = AudioManager.RINGER_MODE_NORMAL
        val pool = shadowOf(requireNotNull(Sounds.pool)) as ShadowSoundPool
        tap(a, wait = false) { it == "今日の5問をはじめる" }
        pool.notifyResourceLoaded(Sfx.STAR.res, true)
        val start = Sfx.GRADUATE.res
        assertEquals(0, pool.getResourcePlaybacks(start).size)
        pool.notifyResourceLoaded(start, true)
        val sound = pool.getResourcePlaybacks(start).single()
        assertEquals(0.4f, sound.leftVolume)
        assertEquals(0.86f, sound.rate)
        pool.notifyResourceLoaded(start, true)
        assertEquals(1, pool.getResourcePlaybacks(start).size)
    }

    @Test
    fun pauseCancelsStartupSoundEvenAfterResume() {
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val a = controller.get()
        a.getSystemService(AudioManager::class.java).ringerMode = AudioManager.RINGER_MODE_NORMAL
        val pool = shadowOf(requireNotNull(Sounds.pool)) as ShadowSoundPool
        Sounds.play(a, Sfx.CARD_FLIP)
        controller.pause().resume()
        pool.notifyResourceLoaded(Sfx.CARD_FLIP.res, true)
        assertEquals(0, pool.getResourcePlaybacks(Sfx.CARD_FLIP.res).size)
    }

    @Test
    fun pendingSoundsRespectNewerCuesMuteAndLoadFailure() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val audio = a.getSystemService(AudioManager::class.java)
        audio.ringerMode = AudioManager.RINGER_MODE_NORMAL
        val pool = shadowOf(requireNotNull(Sounds.pool)) as ShadowSoundPool
        Sounds.play(a, Sfx.GRADUATE)
        Sounds.play(a, Sfx.CORRECT_A)
        pool.notifyResourceLoaded(Sfx.GRADUATE.res, true)
        audio.ringerMode = AudioManager.RINGER_MODE_SILENT
        pool.notifyResourceLoaded(Sfx.CORRECT_A.res, true)
        audio.ringerMode = AudioManager.RINGER_MODE_NORMAL
        Sounds.play(a, Sfx.CARD_FLIP)
        pool.notifyResourceLoaded(Sfx.CARD_FLIP.res, false)
        assertEquals(0, Sfx.entries.sumOf { pool.getResourcePlaybacks(it.res).size })
    }

    @Test
    fun turningOffDropsPendingEffectsEvenIfEnabledBeforeLoadingFinishes() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        a.getSystemService(AudioManager::class.java).ringerMode = AudioManager.RINGER_MODE_NORMAL
        val pool = shadowOf(requireNotNull(Sounds.pool)) as ShadowSoundPool
        Sounds.play(a, Sfx.GRADUATE)
        SoundPolicy.setEnabled(a, false)
        Sounds.play(a, Sfx.CARD_FLIP)
        SoundPolicy.setEnabled(a, true)
        pool.notifyResourceLoaded(Sfx.GRADUATE.res, true)
        pool.notifyResourceLoaded(Sfx.CARD_FLIP.res, true)
        assertEquals(0, Sfx.entries.sumOf { pool.getResourcePlaybacks(it.res).size })
        Sounds.play(a, Sfx.CARD_FLIP)
        assertEquals(1, pool.getResourcePlaybacks(Sfx.CARD_FLIP.res).size)
    }

    @Test
    fun wrongAnswerIsSilent() {
        assertNull(Sfx.forAnswer(false, leveledUp = false, earned = false, streak = 0, nth = 0))
        assertNull(Sfx.forResult(0, 5, titleUp = false, evolved = false))
    }

    @Test
    fun fiveRightInARow() {
        val heard = (1..5).map { Sfx.forAnswer(true, false, true, it, it) }
        assertEquals(listOf(Sfx.CORRECT_A, Sfx.CORRECT_B, Sfx.STREAK, Sfx.CORRECT_A, Sfx.STREAK), heard)
    }

    @Test
    fun practiceDoesNotRepeatTheStreakSound() {
        assertEquals(Sfx.CORRECT_A, Sfx.forAnswer(true, false, earned = false, streak = 3, nth = 4))
    }

    @Test
    fun theRarestThingWins() {
        assertEquals(Sfx.LEVEL_UP, Sfx.forAnswer(true, true, true, 3, 3))
        assertEquals(Sfx.EVOLVE, Sfx.forResult(5, 5, titleUp = true, evolved = true))
        assertEquals(Sfx.TITLE_UP, Sfx.forResult(5, 5, titleUp = true, evolved = false))
        assertEquals(Sfx.CORRECT_C, Sfx.forResult(1, 5, titleUp = false, evolved = false))
        assertEquals(Sfx.SET_DONE, Sfx.forResult(3, 3, titleUp = false, evolved = false))
    }

    @Test
    fun aSetFromFirstAnswerToResult() {
        val heard = playSet(AudioManager.RINGER_MODE_NORMAL)
        assertEquals(1, heard(Sfx.CORRECT_A))
        assertEquals("one star per right answer", 1, heard(Sfx.STAR))
        assertEquals(0, heard(Sfx.SET_DONE))
        assertEquals(1, heard(Sfx.CORRECT_C))
    }

    @Test
    fun eachGoldToothSoundsOnceBeforeTheCelebration() {
        val heard = playSet(AudioManager.RINGER_MODE_NORMAL, allRight = true)
        assertEquals(2, heard(Sfx.STAR))
        assertEquals(1, heard(Sfx.SET_DONE))
    }

    @Test
    fun vibrateModeSoundsLikeNormalMode() {
        val heard = playSet(AudioManager.RINGER_MODE_VIBRATE)
        assertEquals(1, heard(Sfx.CORRECT_A))
        assertEquals(1, heard(Sfx.STAR))
        assertEquals(1, heard(Sfx.CORRECT_C))
    }

    @Test
    fun wheelSoundsOnlyForNewPicksAndLimitsRapidTaps() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        a.getSystemService(AudioManager::class.java).ringerMode = AudioManager.RINGER_MODE_NORMAL
        tap(a) { it == "カテゴリ" }
        val pool = shadowOf(requireNotNull(Sounds.pool)) as ShadowSoundPool
        Sfx.entries.forEach { pool.notifyResourceLoaded(it.res, true) }
        pool.clearPlayed()
        val wheel = walk(a.window.decorView).filterIsInstance<WheelScene>().single()
        wheel.pick(1)
        wheel.pick(3)
        settle()
        wheel.pick(3)
        assertEquals(3, wheel.selected)
        assertEquals(1, pool.getResourcePlaybacks(Sfx.CARD_FLIP.res).size)
        wheel.pick(2)
        assertEquals(2, pool.getResourcePlaybacks(Sfx.CARD_FLIP.res).size)
    }

    @Test
    fun silentModeKeepsTheWholeSetQuiet() {
        val heard = playSet(AudioManager.RINGER_MODE_SILENT, allRight = true)
        assertEquals(0, Sfx.entries.sumOf { heard(it) })
    }

    @Test
    fun touchWorksInEveryRingerModeAndRespectsViewOptOut() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val view = a.window.decorView
        val audio = a.getSystemService(AudioManager::class.java)
        for (mode in listOf(AudioManager.RINGER_MODE_NORMAL, AudioManager.RINGER_MODE_VIBRATE, AudioManager.RINGER_MODE_SILENT)) {
            audio.ringerMode = mode
            view.pulse()
            assertEquals(HapticFeedbackConstants.VIRTUAL_KEY, shadowOf(view).lastHapticFeedbackPerformed())
            view.pulse(TouchCue.PRESS)
            assertEquals(HapticFeedbackConstants.CONTEXT_CLICK, shadowOf(view).lastHapticFeedbackPerformed())
            view.pulse(TouchCue.REWARD)
            assertEquals(HapticFeedbackConstants.CONFIRM, shadowOf(view).lastHapticFeedbackPerformed())
        }
        view.isHapticFeedbackEnabled = false
        view.pulse()
        assertEquals(HapticFeedbackConstants.CONFIRM, shadowOf(view).lastHapticFeedbackPerformed())
    }

    @Test
    fun successAccentsUseTouchAndBuildUpToThreeBeatsInSilentMode() {
        val a = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        a.getSystemService(AudioManager::class.java).ringerMode = AudioManager.RINGER_MODE_SILENT
        val view = a.window.decorView
        val motor = shadowOf(a.getSystemService(VibratorManager::class.java).defaultVibrator)
        motor.setHasVibrator(true)
        motor.setSupportedPrimitives(listOf(VibrationEffect.Composition.PRIMITIVE_CLICK))
        view.pulse(Sfx.CORRECT_A.answerCue())
        // On API 35 Robolectric records even predefined effects as composed segments.
        assertEquals(1, motor.pattern.size)
        view.pulse(Sfx.STREAK.answerCue())
        assertEquals(listOf(0, 50), motor.primitiveSegmentsInPrimitiveEffects.map { it.delay })
        view.pulse(Sfx.LEVEL_UP.answerCue())
        val beats = motor.primitiveSegmentsInPrimitiveEffects
        assertEquals(listOf(0, 50, 65), beats.map { it.delay })
        assertEquals(listOf(0.55f, 0.8f, 1f), beats.map { it.scale })
        val attributes = motor.vibrationAttributesFromLastVibration as VibrationAttributes
        assertEquals(VibrationAttributes.USAGE_TOUCH, attributes.usage)
        view.isHapticFeedbackEnabled = false
        view.pulse(TouchCue.CORRECT)
        assertEquals(3, motor.pattern.size)
    }

    @Test
    fun quickReturnDoesNotReplayTheResult() {
        val heard = playSet(AudioManager.RINGER_MODE_NORMAL, pauseAtResult = true, allRight = true)
        assertEquals(0, heard(Sfx.SET_DONE))
    }

    /** Two questions, with an optional miss on the second. Nothing may sound between the wrong answer and the result. */
    private fun playSet(ringer: Int, pauseAtResult: Boolean = false, allRight: Boolean = false): (Sfx) -> Int {
        val app = RuntimeEnvironment.getApplication()
        app.getSystemService(AudioManager::class.java).ringerMode = ringer
        val qs = Questions.all.filter { it.type != QType.CARD && it.figure.isEmpty() }.take(2)
        ProgressStore(app).saveSession(ProgressStore.SavedSession(
            qs.map { ProgressStore.SavedItem(it.id, it.choices.indices.toList()) },
            index = 0, correct = 0, xp = 0, streak = 0, startXp = 0, mode = 0,
            answered = false, chosen = -1, counted = false, results = "..", startLevel = 1))
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        val pool = shadowOf(requireNotNull(Sounds.pool)) as ShadowSoundPool
        Sfx.entries.forEach { pool.notifyResourceLoaded(it.res, true) }
        pool.clearPlayed()
        val heard = { s: Sfx -> pool.getResourcePlaybacks(s.res).size }
        settle()
        tap(activity) { it == qs[0].choices[qs[0].answerIndex] }
        tap(activity) { it == "次へ" || it.startsWith("次の") }
        val before = Sfx.entries.sumOf { heard(it) }
        val second = qs[1]
        val pick = if (allRight) second.answerIndex else (second.answerIndex + 1) % second.choices.size
        tap(activity) { it == second.choices[pick] }
        if (!allRight) assertEquals("a wrong answer is silent", before, Sfx.entries.sumOf { heard(it) })
        tap(activity, wait = false) { it == "結果を見る" }
        if (pauseAtResult) controller.pause().resume()
        repeat(80) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50)) }
        return heard
    }

    private fun settle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))

    private fun walk(v: View): List<View> = listOf(v) +
        if (v is ViewGroup) (0 until v.childCount).flatMap { walk(v.getChildAt(it)) } else emptyList()

    private fun tap(a: MainActivity, wait: Boolean = true, match: (String) -> Boolean) {
        val buttons = walk(a.window.decorView).filterIsInstance<TextView>().filter { it.isShown && it.hasOnClickListeners() }
        requireNotNull(buttons.firstOrNull { match(it.text.toString()) }) { "押せるのは ${buttons.map { it.text }}" }.performClick()
        if (wait) settle()
    }
}
