package io.github.acdc14.lino.layout

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LayoutsTest {
    private fun outputs(row: List<Key>) = row.filter { it.type == Key.Type.CHARACTER }.joinToString("") { it.output }

    @Test
    fun `es has enye and en does not`() {
        assertEquals("ñ", LayoutFixtures.ES.rows[1].last().output)
        assertFalse(LayoutFixtures.EN.rows.flatten().any { it.output == "ñ" })
    }

    @Test
    fun `qwerty rows and bottom row`() {
        for (layout in listOf(LayoutFixtures.ES, LayoutFixtures.EN)) {
            val rows = layout.rows
            assertEquals("qwertyuiop", outputs(rows[0]))
            assertTrue(outputs(rows[1]).startsWith("asdfghjkl"))
            assertEquals(Key.Type.SHIFT, rows[2].first().type)
            assertEquals("zxcvbnm", outputs(rows[2]))
            assertEquals(Key.Type.DELETE, rows[2].last().type)
            assertEquals(listOf(Key.Type.CHARACTER, Key.Type.SPACE, Key.Type.CHARACTER, Key.Type.ENTER), rows[3].map { it.type })
            assertEquals(",", rows[3][0].output)
            assertEquals(".", rows[3][2].output)
            val space = rows[3][1]
            assertTrue(rows.flatten().all { it === space || it.width < space.width })
        }
    }
}
