package io.github.acdc14.lino.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class RowPitchTest {
    @Test
    fun `row pitch scale`() {
        assertEquals(listOf(48f, 54f, 60f), RowPitch.entries.map { it.pitchDp })
        assertEquals(listOf(42f, 48f, 54f), RowPitch.entries.map { it.plateDp })
    }

    @Test
    fun `strip and number row heights`() {
        assertEquals(40f, Strip.HEIGHT)
        assertEquals(44f, KeyGeometry.NUMBER_ROW_PITCH)
    }
}
