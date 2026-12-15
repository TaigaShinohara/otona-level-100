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

/** 音と振動は、スマホのマナーに従う。 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SoundPolicyTest {

    @Test
    fun silentModePlaysNothing() {
        val context = RuntimeEnvironment.getApplication()
        ringer(context).ringerMode = AudioManager.RINGER_MODE_SILENT
        assertFalse(SoundPolicy.allowsSound(context))
        assertFalse(SoundPolicy.allowsHaptic(context))
    }

    @Test
    fun vibrateModeHapticOnly() {
        val context = RuntimeEnvironment.getApplication()
        ringer(context).ringerMode = AudioManager.RINGER_MODE_VIBRATE
        assertFalse(SoundPolicy.allowsSound(context))
        assertTrue(SoundPolicy.allowsHaptic(context))
    }

    @Test
    fun normalModeAllowsBoth() {
        val context = RuntimeEnvironment.getApplication()
        ringer(context).ringerMode = AudioManager.RINGER_MODE_NORMAL
        assertTrue(SoundPolicy.allowsSound(context))
        assertTrue(SoundPolicy.allowsHaptic(context))
    }

    private fun ringer(context: Context): AudioManager =
        context.getSystemService(AudioManager::class.java)
}
