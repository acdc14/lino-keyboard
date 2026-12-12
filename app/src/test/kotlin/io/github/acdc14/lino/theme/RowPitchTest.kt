package io.github.acdc14.lino.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class RowPitchTest {
    @Test
    fun `row pitch scale`() {
        assertEquals(listOf(44f, 48f, 54f), RowPitch.entries.map { it.pitchDp })
        assertEquals(listOf(38f, 42f, 48f), RowPitch.entries.map { it.plateDp })
        assertEquals(listOf(44f, 48f, 48f), RowPitch.entries.map { it.minHitDp })
    }
}
