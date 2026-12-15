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
            assertEquals(Key.Type.LAYER, rows[3][0].type)
            assertEquals(Layer.SYMBOLS, rows[3][0].target)
        }
    }

    @Test
    fun `bottom row order with emoji key`() {
        for (layout in listOf(LayoutFixtures.ES, LayoutFixtures.EN)) {
            for (globe in listOf(true, false)) {
                for (emoji in listOf(true, false)) {
                    val frame = KeyboardGeometry.place(
                        layout,
                        360f,
                        1f,
                        io.github.acdc14.lino.theme.RowPitch.NORMAL,
                        globe = globe,
                        emoji = emoji
                    )
                    val bottom = frame.keys.filter { it.hit.bottom == frame.height }
                    val expected =
                        listOfNotNull(
                            Key.Type.LAYER,
                            Key.Type.CHARACTER,
                            Key.Type.EMOJI.takeIf { emoji },
                            Key.Type.LANGUAGE.takeIf { globe },
                            Key.Type.SPACE,
                            Key.Type.CHARACTER,
                            Key.Type.ENTER
                        )
                    val where = "${layout.language} globe=$globe emoji=$emoji"
                    assertEquals(where, expected, bottom.map { it.key.type })
                    assertEquals(
                        where,
                        listOf("?123", ",", "."),
                        bottom.filter {
                            it.key.type == Key.Type.LAYER ||
                                it.key.type == Key.Type.CHARACTER
                        }.map { it.key.label }
                    )
                    val space = bottom.single { it.key.type == Key.Type.SPACE }
                    assertTrue(where, frame.keys.all { it === space || it.plate.width() < space.plate.width() })
                    assertTrue(where, frame.keys.all { it.hit.width() >= 32f && it.hit.height() >= 48f })
                }
            }
        }
    }

    private fun outputs(layout: Layout, layer: Layer) = layout.rows(layer).flatten().map { it.output }

    @Test
    fun `es symbols page has spanish marks`() {
        val page = LayoutFixtures.ES.rows(Layer.SYMBOLS).flatten()
        assertFalse(page.any { it.output == "¿" || it.output == "¡" })
        assertTrue(page.map { it.output }.containsAll((0..9).map(Int::toString)))
        val byOutput = page.associateBy { it.output }
        assertEquals(listOf("¿"), byOutput.getValue("?").longPress)
        assertEquals(listOf("¡"), byOutput.getValue("!").longPress)
    }

    @Test
    fun `symbol pages match across languages`() {
        for (layer in listOf(Layer.SYMBOLS, Layer.SYMBOLS_2)) {
            assertEquals(layer.name, LayoutFixtures.EN.rows(layer), LayoutFixtures.ES.rows(layer))
            assertEquals(LayoutFixtures.ES.rows.size, LayoutFixtures.ES.rows(layer).size)
        }
    }

    @Test
    fun `no symbol on both symbol pages`() {
        val currencies = CurrencyFixtures.shipped()
        for (layout in listOf(LayoutFixtures.ES, LayoutFixtures.EN)) {
            for (region in CurrencyFixtures.REGIONS) {
                val resolved = currencies.resolve(layout, region)

                // The bottom row (ABC, comma, space, period, Enter) is the pages' shared navigation row.
                fun page(layer: Layer) =
                    resolved.rows(layer).dropLast(1).flatten().filter { it.type == Key.Type.CHARACTER }.map { it.output }
                val first = page(Layer.SYMBOLS)
                val second = page(Layer.SYMBOLS_2)
                assertEquals("${layout.language} $region", emptySet<String>(), first.toSet() intersect second.toSet())
                assertEquals("${layout.language} $region: one key per output", first.size + second.size, (first + second).toSet().size)
            }
        }
    }

    @Test
    fun `period popup on every page`() {
        val expected = listOf(";", ":", "!", "?", "'", "\"", "-", "…")
        for (layout in listOf(LayoutFixtures.ES, LayoutFixtures.EN)) {
            for (layer in Layer.entries) {
                val periods = layout.rows(layer).flatten().filter { it.output == "." }
                assertEquals("${layout.language} $layer", 1, periods.size)
                assertEquals("${layout.language} $layer", expected, periods.single().longPress)
            }
        }
    }

    @Test
    fun `letters comma offers shortcuts only`() {
        for (layout in listOf(LayoutFixtures.ES, LayoutFixtures.EN)) {
            val commas = Layer.entries.associateWith { layer -> layout.rows(layer).flatten().single { it.output == "," } }
            assertEquals(listOf(Shortcut.SETTINGS, Shortcut.LANGUAGE), commas.getValue(Layer.LETTERS).shortcuts)
            commas.forEach { (layer, comma) ->
                assertEquals("$layer", emptyList<String>(), comma.longPress)
                if (layer != Layer.LETTERS) assertEquals("$layer", emptyList<Shortcut>(), comma.shortcuts)
            }
        }
    }

    @Test
    fun `es and en share long-press sets`() {
        val sets = mapOf("a" to "áàäâ", "e" to "éèëê", "i" to "íïìî", "o" to "óòöô", "u" to "úüùû", "n" to "ñ", "c" to "ç")
        for (layout in listOf(LayoutFixtures.ES, LayoutFixtures.EN)) {
            val keys = layout.rows.flatten().associateBy { it.output }
            sets.forEach { (k, alts) -> assertEquals("${layout.language} $k", alts.map(Char::toString), keys.getValue(k).longPress) }
            assertEquals(listOf(";", ":", "!", "?", "'", "\"", "-", "…"), keys.getValue(".").longPress)
            val symbols = layout.rows(Layer.SYMBOLS).flatten().associateBy { it.output }
            assertEquals(listOf("¿"), symbols.getValue("?").longPress)
            assertEquals(listOf("¡"), symbols.getValue("!").longPress)
        }
    }
}
