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
}
