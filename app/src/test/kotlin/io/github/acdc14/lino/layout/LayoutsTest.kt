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
            assertEquals(
                listOf(Key.Type.LAYER, Key.Type.CHARACTER, Key.Type.LANGUAGE, Key.Type.SPACE, Key.Type.CHARACTER, Key.Type.ENTER),
                rows[3].map { it.type }
            )
            assertEquals(Layer.SYMBOLS, rows[3][0].target)
            assertEquals(",", rows[3][1].output)
            assertEquals(".", rows[3][4].output)
            val space = rows[3][3]
            assertTrue(rows.flatten().all { it === space || it.width < space.width })
        }
    }

    private fun outputs(layout: Layout, layer: Layer) = layout.rows(layer).flatten().map { it.output }

    @Test
    fun `es symbols page has spanish marks`() {
        val page = outputs(LayoutFixtures.ES, Layer.SYMBOLS)
        assertTrue(page.containsAll(listOf("¿", "¡", "€")))
        assertTrue(page.containsAll((0..9).map(Int::toString)))
        assertFalse("$" in page)
    }

    @Test
    fun `en symbols page has dollar and both currencies on page 2`() {
        val en = LayoutFixtures.EN
        assertTrue("$" in outputs(en, Layer.SYMBOLS))
        assertFalse("¿" in outputs(en, Layer.SYMBOLS))
        for (layout in listOf(LayoutFixtures.ES, en)) {
            assertTrue(outputs(layout, Layer.SYMBOLS_2).containsAll(listOf("€", "$")))
            assertEquals(layout.rows.size, layout.rows(Layer.SYMBOLS).size)
        }
    }

    @Test
    fun `es and en share long-press sets`() {
        val sets = mapOf("a" to "áàäâ", "e" to "éèëê", "i" to "íïìî", "o" to "óòöô", "u" to "úüùû", "n" to "ñ", "c" to "ç")
        for (layout in listOf(LayoutFixtures.ES, LayoutFixtures.EN)) {
            val keys = layout.rows.flatten().associateBy { it.output }
            sets.forEach { (k, alts) -> assertEquals("${layout.language} $k", alts.map(Char::toString), keys.getValue(k).longPress) }
            assertEquals(listOf(",", ";", ":", "!", "?", "'", "\"", "-", "…"), keys.getValue(".").longPress)
            val symbols = layout.rows(Layer.SYMBOLS).flatten().associateBy { it.output }
            assertEquals(listOf("¿"), symbols.getValue("?").longPress)
            assertEquals(listOf("¡"), symbols.getValue("!").longPress)
        }
    }
}
