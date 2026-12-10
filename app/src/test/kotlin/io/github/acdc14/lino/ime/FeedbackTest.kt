package io.github.acdc14.lino.ime

import android.provider.Settings
import android.view.MotionEvent
import io.github.acdc14.lino.layout.Key
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FeedbackTest {
    private class Recorder : FeedbackOutput {
        var vibrations = 0
        val clicks = mutableListOf<Key.Type>()

        override fun vibrate() {
            vibrations++
        }

        override fun click(type: Key.Type) {
            clicks += type
        }
    }

    @Suppress("DEPRECATION") // the system's touch feedback switch (see LinoInputMethodService)
    private fun pressA(haptics: Int, sounds: Int): Recorder {
        val ime = ImeHarness()
        val resolver = ime.service.contentResolver
        Settings.System.putInt(resolver, Settings.System.HAPTIC_FEEDBACK_ENABLED, haptics)
        Settings.System.putInt(resolver, Settings.System.SOUND_EFFECTS_ENABLED, sounds)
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
    }
}
