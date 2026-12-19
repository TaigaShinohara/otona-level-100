package com.taigashinohara.otonalevel100

import android.media.AudioManager
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

    @Test
    fun wrongAnswerIsSilent() {
        assertNull(Sfx.forAnswer(false, leveledUp = false, earned = false, streak = 0, nth = 0))
        assertNull(Sfx.forResult(0, titleUp = false, evolved = false))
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
        assertEquals(Sfx.EVOLVE, Sfx.forResult(5, titleUp = true, evolved = true))
        assertEquals(Sfx.TITLE_UP, Sfx.forResult(5, titleUp = true, evolved = false))
        assertEquals(Sfx.SET_DONE, Sfx.forResult(1, titleUp = false, evolved = false))
    }

    @Test
    fun aSetFromFirstAnswerToResult() {
        val heard = playSet(AudioManager.RINGER_MODE_NORMAL)
        assertEquals(1, heard(Sfx.CORRECT_A))
        assertEquals("one star per right answer", 1, heard(Sfx.STAR))
        assertEquals(1, heard(Sfx.SET_DONE))
    }

    @Test
    fun mannerModeKeepsTheWholeSetQuiet() {
        val heard = playSet(AudioManager.RINGER_MODE_VIBRATE)
        assertEquals(0, Sfx.entries.sumOf { heard(it) })
    }

    /** Two questions: the first right, the second wrong. Nothing may sound between the wrong answer and the result. */
    private fun playSet(ringer: Int): (Sfx) -> Int {
        val app = RuntimeEnvironment.getApplication()
        app.getSystemService(AudioManager::class.java).ringerMode = ringer
        val qs = Questions.all.filter { it.type != QType.CARD && it.figure.isEmpty() }.take(2)
        ProgressStore(app).saveSession(ProgressStore.SavedSession(
            qs.map { ProgressStore.SavedItem(it.id, it.choices.indices.toList()) },
            index = 0, correct = 0, xp = 0, streak = 0, startXp = 0, mode = 0,
            answered = false, chosen = -1, counted = false, results = "..", startLevel = 1))
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        val pool = shadowOf(requireNotNull(Sounds.pool)) as ShadowSoundPool
        pool.clearPlayed()
        val heard = { s: Sfx -> pool.getResourcePlaybacks(s.res).size }
        settle()
        tap(activity) { it == qs[0].choices[qs[0].answerIndex] }
        tap(activity) { it == "次へ" || it.startsWith("次の") }
        val before = Sfx.entries.sumOf { heard(it) }
        tap(activity) { it == qs[1].choices[(qs[1].answerIndex + 1) % qs[1].choices.size] }
        assertEquals("a wrong answer is silent", before, Sfx.entries.sumOf { heard(it) })
        tap(activity) { it == "結果を見る" }
        repeat(80) { shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50)) }
        return heard
    }

    private fun settle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(600))

    private fun tap(a: MainActivity, match: (String) -> Boolean) {
        fun walk(v: View): List<View> = listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { walk(v.getChildAt(it)) } else emptyList()
        val buttons = walk(a.window.decorView).filterIsInstance<TextView>().filter { it.isShown && it.hasOnClickListeners() }
        requireNotNull(buttons.firstOrNull { match(it.text.toString()) }) { "押せるのは ${buttons.map { it.text }}" }.performClick()
        settle()
    }
}
