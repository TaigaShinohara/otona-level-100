package com.taigashinohara.otonalevel100

import android.media.AudioManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** BGMはサイレント以外で、ほかの音楽が流れていないときだけ鳴らす。 */
class MusicPolicyTest {

    @Test
    fun normalModeWithoutOtherMusicPlays() {
        assertTrue(MusicPolicy.allows(AudioManager.RINGER_MODE_NORMAL, otherMusicPlaying = false))
    }

    @Test
    fun otherMusicKeepsBgmQuiet() {
        assertFalse(MusicPolicy.allows(AudioManager.RINGER_MODE_NORMAL, otherMusicPlaying = true))
    }

    @Test
    fun vibratePlaysAndSilentKeepsBgmQuiet() {
        assertTrue(MusicPolicy.allows(AudioManager.RINGER_MODE_VIBRATE, otherMusicPlaying = false))
        assertFalse(MusicPolicy.allows(AudioManager.RINGER_MODE_VIBRATE, otherMusicPlaying = true))
        assertFalse(MusicPolicy.allows(AudioManager.RINGER_MODE_SILENT, otherMusicPlaying = false))
    }
}
