package com.taigashinohara.otonalevel100

import android.content.Intent
import android.media.AudioManager
import android.os.Looper
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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
    fun onboardingAlreadySeen() = finishOnboarding()

    @Before
    fun fakeTrack() {
        ShadowMediaPlayer.setMediaInfoProvider { ShadowMediaPlayer.MediaInfo(64_000, 0) }
    }

    @After
    fun releaseAll() {
        Music.release()
        Sounds.release()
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
