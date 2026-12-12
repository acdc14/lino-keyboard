package io.github.acdc14.lino.ime

import android.os.VibrationEffect
import android.provider.Settings
import android.view.MotionEvent
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.settings.Intensity
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FeedbackTest {
    private class Recorder : FeedbackOutput {
        var vibrations = 0
        val intensities = mutableListOf<Intensity?>()
        val clicks = mutableListOf<Key.Type>()
        val forced = mutableListOf<Boolean>()

        override fun vibrate(intensity: Intensity?) {
            vibrations++
            intensities += intensity
        }

        override fun click(type: Key.Type, forced: Boolean) {
            clicks += type
            this.forced += forced
        }
    }

    @Suppress("DEPRECATION") // the system's touch feedback switch (see LinoInputMethodService)
    private fun pressA(haptics: Int, sounds: Int, settings: Map<String, String> = emptyMap()): Recorder {
        val ime = ImeHarness()
        val resolver = ime.service.contentResolver
        Settings.System.putInt(resolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, haptics)
        Settings.System.putInt(resolver, Settings.System.SOUND_EFFECTS_ENABLED, sounds)
        settings.forEach { (key, value) -> ime.service.prefs.putString(key, value) }
        ime.service.onStartInputView(ImeHarness.textField(), false)
        val recorder = Recorder()
        ime.service.feedback.output = recorder
        val (x, y) = ime.center("a")
        // Feedback comes on touch down, with the pressed state, before the lift.
        ime.touch(MotionEvent.ACTION_DOWN, 0, x, y)
        assertEquals(true, ime.view.isKeyPressed(ime.index("a")))
        return recorder
    }

    @Test
    fun `feedback follows system settings`() {
        val off = pressA(haptics = 0, sounds = 0)
        assertEquals(0, off.vibrations)
        assertEquals(emptyList<Key.Type>(), off.clicks)

        val on = pressA(haptics = 1, sounds = 1)
        assertEquals(1, on.vibrations)
        assertEquals(listOf(Key.Type.CHARACTER), on.clicks)
        // Following the system: its own key feedback, no forced sound.
        assertEquals(listOf<Intensity?>(null), on.intensities)
        assertEquals(listOf(false), on.forced)
    }

    @Test
    fun `overrides beat system settings`() {
        val forcedOn =
            pressA(
                haptics = 0,
                sounds = 0,
                mapOf(
                    SettingsRepository.KEY_VIBRATION to "on",
                    SettingsRepository.KEY_INTENSITY to "strong",
                    SettingsRepository.KEY_SOUND to "on"
                )
            )
        assertEquals(listOf<Intensity?>(Intensity.STRONG), forcedOn.intensities)
        assertEquals(listOf(true), forcedOn.forced)
        assertEquals(VibrationEffect.EFFECT_HEAVY_CLICK, LinoInputMethodService.VIBRATION_EFFECTS[Intensity.STRONG])
        assertEquals(VibrationEffect.EFFECT_TICK, LinoInputMethodService.VIBRATION_EFFECTS[Intensity.SOFT])
        assertEquals(VibrationEffect.EFFECT_CLICK, LinoInputMethodService.VIBRATION_EFFECTS[Intensity.MEDIUM])

        val forcedOff =
            pressA(haptics = 1, sounds = 1, mapOf(SettingsRepository.KEY_VIBRATION to "off", SettingsRepository.KEY_SOUND to "off"))
        assertEquals(0, forcedOff.vibrations)
        assertEquals(emptyList<Key.Type>(), forcedOff.clicks)
    }
}
