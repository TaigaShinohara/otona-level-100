package com.taigashinohara.otonalevel100

import android.content.Context
import android.media.AudioManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** 音を有効にした後も、端末側のサイレントを尊重する。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SoundPolicyTest {

    @Test
    fun startsQuietInEveryRingerMode() {
        val context = RuntimeEnvironment.getApplication()
        assertFalse(SoundPolicy.isEnabled(context))
        for (mode in listOf(AudioManager.RINGER_MODE_NORMAL, AudioManager.RINGER_MODE_VIBRATE, AudioManager.RINGER_MODE_SILENT)) {
            ringer(context).ringerMode = mode
            assertFalse(SoundPolicy.allowsSound(context))
            assertFalse(MusicPolicy.allowsMusic(context))
        }
    }

    @Test
    fun silentModeMutesSound() {
        val context = RuntimeEnvironment.getApplication()
        SoundPolicy.setEnabled(context, true)
        ringer(context).ringerMode = AudioManager.RINGER_MODE_SILENT
        assertFalse(SoundPolicy.allowsSound(context))
    }

    @Test
    fun vibrateModeAllowsSound() {
        val context = RuntimeEnvironment.getApplication()
        SoundPolicy.setEnabled(context, true)
        ringer(context).ringerMode = AudioManager.RINGER_MODE_VIBRATE
        assertTrue(SoundPolicy.allowsSound(context))
    }

    @Test
    fun normalModeAllowsSound() {
        val context = RuntimeEnvironment.getApplication()
        SoundPolicy.setEnabled(context, true)
        ringer(context).ringerMode = AudioManager.RINGER_MODE_NORMAL
        assertTrue(SoundPolicy.allowsSound(context))
    }

    private fun ringer(context: Context): AudioManager =
        context.getSystemService(AudioManager::class.java)
}
