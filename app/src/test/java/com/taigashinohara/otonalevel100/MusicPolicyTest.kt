package com.taigashinohara.otonalevel100

import android.media.AudioManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** アプリで音を有効にした場合も、端末のサイレントと他の音楽を優先する。 */
class MusicPolicyTest {

    @Test
    fun offBlocksMusicEvenWithoutAnotherTrack() {
        for (mode in listOf(AudioManager.RINGER_MODE_NORMAL, AudioManager.RINGER_MODE_VIBRATE)) {
            assertFalse(MusicPolicy.allows(mode, otherMusicPlaying = false, enabled = false))
        }
    }

    @Test
    fun normalModeWithoutOtherMusicPlays() {
        assertTrue(MusicPolicy.allows(AudioManager.RINGER_MODE_NORMAL, otherMusicPlaying = false, enabled = true))
    }

    @Test
    fun otherMusicKeepsBgmQuiet() {
        assertFalse(MusicPolicy.allows(AudioManager.RINGER_MODE_NORMAL, otherMusicPlaying = true, enabled = true))
    }

    @Test
    fun vibratePlaysAndSilentKeepsBgmQuiet() {
        assertTrue(MusicPolicy.allows(AudioManager.RINGER_MODE_VIBRATE, otherMusicPlaying = false, enabled = true))
        assertFalse(MusicPolicy.allows(AudioManager.RINGER_MODE_VIBRATE, otherMusicPlaying = true, enabled = true))
        assertFalse(MusicPolicy.allows(AudioManager.RINGER_MODE_SILENT, otherMusicPlaying = false, enabled = true))
    }
}
