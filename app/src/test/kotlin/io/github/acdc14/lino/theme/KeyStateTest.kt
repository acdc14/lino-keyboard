package io.github.acdc14.lino.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class KeyStateTest {
    @Test
    fun `caps lock differs from shift by glyph`() {
        assertNotEquals(ShiftState.ON.glyph, ShiftState.CAPS_LOCK.glyph)
        assertEquals(ShiftState.entries.size, ShiftState.entries.map { it.glyph }.toSet().size)
    }
}
