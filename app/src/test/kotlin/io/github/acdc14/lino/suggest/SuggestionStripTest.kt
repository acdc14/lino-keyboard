package io.github.acdc14.lino.suggest

import android.text.InputType
import android.view.View
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.ime.ImeHarness
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SuggestionStripTest {
    private fun ImeHarness.typeAndWait(text: String) {
        type(text)
        idle()
    }

    /** Taps slot [i] through the frame, so the touch must reach the strip under the keyboard's popup band. */
    private fun ImeHarness.tapSlot(i: Int) {
        val strip = frame.strip
        val slot = strip.slot(i)
        tapIn(frame, strip.left + slot.centerX(), strip.top + slot.centerY())
    }

    @Test
    fun `tap commits candidate`() {
        val ime = SuggestFixtures.harness()
        ime.typeAndWait("cancio")
        assertEquals("cancio", ime.input.composing)
        assertEquals(listOf("cancio", "canción", "canciones"), ime.frame.strip.slots)
        ime.tapSlot(1)
        assertEquals("canción ", ime.text)
        assertNull(ime.input.composing)
        ime.idle()
        assertEquals(listOf("", "", ""), ime.frame.strip.slots)
        // The typed word commits as typed.
        ime.typeAndWait("casx")
        ime.tapSlot(0)
        assertEquals("canción casx ", ime.text)
    }

    @Test
    fun `typed word not duplicated`() {
        val ime = SuggestFixtures.harness()
        ime.typeAndWait("hola")
        assertEquals(listOf("hola", "holanda", ""), ime.frame.strip.slots)
        ime.typeAndWait("n")
        assertEquals(listOf("holan", "holanda", ""), ime.frame.strip.slots)
    }

    @Test
    fun `hidden when policy disables suggestions`() {
        val text = SuggestFixtures.harness()
        val stripHeight = text.frame.strip.height
        assertEquals(View.VISIBLE, text.frame.strip.visibility)
        assertEquals(text.frame.keysTop - stripHeight, text.frame.contentTop)
        for (type in listOf(
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        )) {
            val ime = SuggestFixtures.harness(EditorInfo().apply { inputType = type })
            assertEquals(View.GONE, ime.frame.strip.visibility)
            assertEquals(ime.frame.keysTop, ime.frame.contentTop)
            ime.typeAndWait("cancio")
            assertEquals("cancio", ime.text)
            assertNull("no composing text in a private field", ime.input.composing)
            assertEquals(listOf("", "", ""), ime.frame.strip.slots)
        }
        // The visible keyboard is shorter by the strip's height.
        val plain = SuggestFixtures.harness(
            EditorInfo().apply {
                inputType =
                    InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            }
        )
        assertEquals(stripHeight, (text.frame.height - text.frame.contentTop) - (plain.frame.height - plain.frame.contentTop))
    }
}
