package com.taigashinohara.otonalevel100

import android.media.AudioManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** BGMは通常モードで、ほかの音楽が流れていないときだけ鳴らす。 */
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
    fun silentAndVibrateKeepBgmQuiet() {
        assertFalse(MusicPolicy.allows(AudioManager.RINGER_MODE_SILENT, otherMusicPlaying = false))
        assertFalse(MusicPolicy.allows(AudioManager.RINGER_MODE_VIBRATE, otherMusicPlaying = false))
    }
}
