package io.github.acdc14.lino.ime

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TypingTest {
    @Test
    fun `taps commit characters`() {
        val ime = ImeHarness()
        ime.type("hola")
        assertEquals("hola", ime.text)
    }

    @Test
    fun `space and punctuation commit`() {
        val ime = ImeHarness()
        ime.type("a, b.")
        assertEquals("a, b.", ime.text)
    }

    @Test
    fun `shift, delete and enter are inactive`() {
        val ime = ImeHarness()
        for (key in ime.view.frame!!.keys.filter { it.key.output.isEmpty() }) {
            val (x, y) = key.plate.centerX() to key.plate.centerY()
            ime.touch(android.view.MotionEvent.ACTION_DOWN, 0, x, y)
            ime.touch(android.view.MotionEvent.ACTION_UP, 0, x, y)
        }
        assertEquals("", ime.text)
    }
}
