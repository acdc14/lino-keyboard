package io.github.acdc14.lino.gestures

import android.view.MotionEvent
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
        ime.onDelete(MotionEvent.ACTION_MOVE, -ime.steps(1))
        assertEquals(8, ime.input.selStart)
        ime.onDelete(MotionEvent.ACTION_UP, -ime.steps(1))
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
    fun `starting selection is deleted first`() {
        val cases =
            listOf(
                Triple(0 to 12, 1, ""),
                Triple(0 to 12, 2, ""),
                Triple(4 to 7, 1, "uno  tres"),
                Triple(4 to 7, 2, " tres"),
                Triple(8 to 12, 1, "uno dos "),
                Triple(8 to 12, 2, "uno "),
                // Ends reversed, as some editors report them.
                Triple(7 to 4, 2, " tres")
            )
        val ime = harness()
        for ((selection, words, expected) in cases) {
            ime.field("uno dos tres", minOf(selection.first, selection.second), maxOf(selection.first, selection.second))
            if (selection.first > selection.second) {
                ime.service.onUpdateSelection(0, 0, selection.first, selection.second, -1, -1)
            }
            ime.drag(Key.Type.DELETE, *FloatArray(words) { -ime.steps(it + 1) })
            assertEquals("$selection, $words steps", expected, ime.text)
        }
    }

    @Test
    fun `selection grows from the starting one`() {
        val ime = harness()
        ime.field("uno dos tres", 8, 12)
        ime.drag(Key.Type.DELETE, -ime.steps(1), lift = false)
        assertEquals(8 to 12, ime.input.selStart to ime.input.selEnd)
        ime.onDelete(MotionEvent.ACTION_MOVE, -ime.steps(2))
        assertEquals(4 to 12, ime.input.selStart to ime.input.selEnd)
        ime.onDelete(MotionEvent.ACTION_MOVE, -ime.steps(1))
        assertEquals(8 to 12, ime.input.selStart to ime.input.selEnd)
        assertEquals("uno dos tres", ime.text)
    }

    @Test
    fun `returning restores the starting selection`() {
        for (end in listOf(MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL)) {
            val ime = harness()
            ime.field("uno dos tres", 4, 7)
            ime.drag(Key.Type.DELETE, -ime.steps(1), -ime.steps(2), lift = false)
            // Lifted back at the start, or cancelled where it was.
            if (end == MotionEvent.ACTION_UP) ime.onDelete(MotionEvent.ACTION_MOVE, 0f)
            ime.onDelete(end, if (end == MotionEvent.ACTION_UP) 0f else -ime.steps(2))
            assertEquals("uno dos tres", ime.text)
            assertEquals(4 to 7, ime.input.selStart to ime.input.selEnd)
        }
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
