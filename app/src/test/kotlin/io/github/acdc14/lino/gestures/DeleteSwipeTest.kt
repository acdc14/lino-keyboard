package io.github.acdc14.lino.gestures

import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DeleteSwipeTest {
    private fun harness(on: Boolean = true) = ImeHarness {
        if (on) prefs.putString(SettingsRepository.KEY_DELETE_GESTURE, "true")
    }

    @Test
    fun `deletes selected words`() {
        val ime = harness()
        ime.field("uno dos tres")
        ime.drag(Key.Type.DELETE, -ime.steps(1), -ime.steps(2), lift = false)
        // The selection shows in the field while sliding.
        assertEquals(4, ime.input.selStart)
        assertEquals(12, ime.input.selEnd)
        assertEquals("uno dos tres", ime.text)
        // Back right selects fewer; lift deletes what is selected.
        ime.onDelete(android.view.MotionEvent.ACTION_MOVE, -ime.steps(1))
        assertEquals(8, ime.input.selStart)
        ime.onDelete(android.view.MotionEvent.ACTION_UP, -ime.steps(1))
        assertEquals("uno dos ", ime.text)
        ime.field("uno dos tres")
        ime.drag(Key.Type.DELETE, -ime.steps(1), -ime.steps(2))
        assertEquals("uno ", ime.text)
    }

    @Test
    fun `returning cancels`() {
        val ime = harness()
        ime.field("uno dos tres")
        ime.drag(Key.Type.DELETE, -ime.steps(1), -ime.steps(2), 0f)
        assertEquals("uno dos tres", ime.text)
        assertEquals(12, ime.input.selStart)
        assertEquals(12, ime.input.selEnd)
    }

    @Test
    fun `off by default`() {
        val ime = harness(on = false)
        ime.field("uno dos tres")
        ime.drag(Key.Type.DELETE, -ime.steps(1), -ime.steps(2))
        assertTrue(ime.text, ime.text == "uno dos tres" || ime.text == "uno dos tre")
        assertEquals(ime.input.selStart, ime.input.selEnd)
    }

    @Test
    fun `word lengths`() {
        assertEquals(4, Gestures.wordsLength("uno dos tres", 1))
        assertEquals(8, Gestures.wordsLength("uno dos tres", 2))
        assertEquals(5, Gestures.wordsLength("uno dos  ", 1))
        assertEquals(12, Gestures.wordsLength("uno dos tres", 5))
        assertEquals(0, Gestures.wordsLength("uno", 0))
    }

    private fun ImeHarness.onDelete(action: Int, dx: Float) {
        val key = view.frame!!.keys[index(Key.Type.DELETE)].plate
        touch(action, 0, key.centerX() + dx, key.centerY())
    }
}
