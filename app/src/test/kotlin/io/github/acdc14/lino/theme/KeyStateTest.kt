package io.github.acdc14.lino.theme

import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class KeyStateTest {
    @Test
    fun `caps lock differs from shift by glyph`() {
        val icons = ShiftState.entries.map(Icons::shift)
        assertEquals(ShiftState.entries.size, icons.map { it.res }.toSet().size)
        val paths = icons.map { IconFiles.pathData(it) }
        assertEquals("shift states share path data", paths.size, paths.toSet().size)
    }
}
