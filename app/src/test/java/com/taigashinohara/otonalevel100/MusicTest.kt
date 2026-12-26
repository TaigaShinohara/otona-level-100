package com.taigashinohara.otonalevel100

import android.content.Intent
import android.media.AudioManager
import android.os.Looper
import android.view.View
import android.widget.Button
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertSame
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowMediaPlayer
import java.time.Duration

/** BGMは、アプリを開いたまま着信モードを変えてもその場で従う。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-mdpi")
class MusicTest {
    @org.junit.Before
    fun onboardingAlreadySeen() {
        finishOnboarding()
        SoundPolicy.setEnabled(RuntimeEnvironment.getApplication(), true)
    }

    @Before
    fun fakeTrack() {
        ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(64_000, 0) }
    }

    @After
    fun releaseAll() {
        Music.release()
        Sounds.release()
    }

    private fun toggle(activity: MainActivity, label: String) {
        val matches = ArrayList<View>()
        activity.window.decorView.findViewsWithText(matches, label, View.FIND_VIEWS_WITH_TEXT)
        matches.filterIsInstance<Button>().single { it.text.toString() == label }.performClick()
    }

    @Test
    fun homeChangesMusicImmediatelyAndKeepsTheSettingAfterRestart() {
        SoundPolicy.setEnabled(RuntimeEnvironment.getApplication(), false)
        ringer(AudioManager.RINGER_MODE_VIBRATE)
        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        settle()
        assertFalse(playing())
        toggle(activity, "音 OFF")
        settle()
        assertTrue(playing())
        val player = requireNotNull(Music.player)
        toggle(activity, "音 ON")
        assertFalse(playing())
        toggle(activity, "音 OFF")
        settle()
        assertTrue(playing())
        assertSame(player, Music.player)
        controller.pause().stop().destroy()
        Music.release()
        val next = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        settle()
        assertTrue(playing())
        toggle(next, "音 ON")
        ringer(AudioManager.RINGER_MODE_NORMAL)
        assertFalse(playing())
    }

    @Test
    fun turningOffWhileWaitingForOtherAudioCancelsTheRetry() {
        ringer(AudioManager.RINGER_MODE_NORMAL)
        otherMusic(true)
        val activity = Robolectric.buildActivity(MainActivity::class.java).setup().get()
        toggle(activity, "音 ON")
        otherMusic(false)
        repeat(4) { settle() }
        assertFalse(playing())
    }

    @Test
    fun ringerChangeWhileOpenStopsAndResumesMusic() {
        ringer(AudioManager.RINGER_MODE_NORMAL)
        Robolectric.buildActivity(MainActivity::class.java).setup()
        settle()
        assertTrue(playing())
        for (audible in listOf(AudioManager.RINGER_MODE_VIBRATE, AudioManager.RINGER_MODE_NORMAL)) {
            ringer(audible)
            assertTrue(playing())
            ringer(AudioManager.RINGER_MODE_SILENT)
            assertFalse(playing())
            ringer(audible)
            assertTrue(playing())
        }
    }

    @Test
    fun openedInVibratePlaysMusic() {
        ringer(AudioManager.RINGER_MODE_VIBRATE)
        Robolectric.buildActivity(MainActivity::class.java).setup()
        settle()
        assertTrue(playing())
    }

    @Test
    fun openedInSilentStartsWhenBackToNormal() {
        ringer(AudioManager.RINGER_MODE_SILENT)
        Robolectric.buildActivity(MainActivity::class.java).setup()
        settle()
        assertFalse(playing())
        ringer(AudioManager.RINGER_MODE_NORMAL)
        assertTrue(playing())
    }

    @Test
    fun ringerChangeAfterLeavingDoesNotStartMusic() {
        ringer(AudioManager.RINGER_MODE_SILENT)
        Robolectric.buildActivity(MainActivity::class.java).setup().pause()
        ringer(AudioManager.RINGER_MODE_NORMAL)
        assertFalse(playing())
    }

    @Test
    fun startsOnceThePreviousAppStopsItsSound() {
        ringer(AudioManager.RINGER_MODE_VIBRATE)
        otherMusic(true)
        Robolectric.buildActivity(MainActivity::class.java).setup()
        settle()
        assertFalse(playing())
        otherMusic(false)
        settle()
        assertTrue(playing())
    }

    @Test
    fun musicThatKeepsPlayingIsLeftAlone() {
        ringer(AudioManager.RINGER_MODE_NORMAL)
        otherMusic(true)
        Robolectric.buildActivity(MainActivity::class.java).setup()
        repeat(4) { settle() }
        otherMusic(false)
        settle()
        assertFalse(playing())
    }

    @Test
    fun leavingWhileWaitingDoesNotStartMusic() {
        ringer(AudioManager.RINGER_MODE_NORMAL)
        otherMusic(true)
        Robolectric.buildActivity(MainActivity::class.java).setup().pause()
        otherMusic(false)
        settle()
        assertFalse(playing())
    }

    private fun otherMusic(active: Boolean) {
        val app = RuntimeEnvironment.getApplication()
        shadowOf(app.getSystemService(AudioManager::class.java)).setIsMusicActive(active)
    }

    private fun playing() = Music.player?.isPlaying == true

    private fun ringer(mode: Int) {
        val app = RuntimeEnvironment.getApplication()
        app.getSystemService(AudioManager::class.java).ringerMode = mode
        app.sendBroadcast(Intent(AudioManager.RINGER_MODE_CHANGED_ACTION))
        settle()
    }

    private fun settle() = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1_000))
}
