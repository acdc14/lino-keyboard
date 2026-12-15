package io.github.acdc14.lino.layout

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** editing/R5: the symbol pages' currency keys follow the device region. */
@RunWith(RobolectricTestRunner::class)
class CurrencyKeyTest {
    private val currencies = CurrencyFixtures.shipped { error(it) }

    /** Page 1's currency key (the one after "#") and page 2's currency row (its first four keys). */
    private data class Shown(val main: String, val longPress: List<String>, val page2: List<String>, val a11y: String?)

    private fun shown(layout: Layout, region: String?): Shown {
        val resolved = currencies.resolve(layout, region)
        val row = resolved.rows(Layer.SYMBOLS)[1]
        val key = row[row.indexOfFirst { it.output == "#" } + 1]
        val page2 = resolved.rows(Layer.SYMBOLS_2)[1].take(4)
        assertTrue(page2.all { it.type == Key.Type.CHARACTER } && key.type == Key.Type.CHARACTER)
        return Shown(key.output, key.longPress, page2.map { it.output }, key.a11yKey)
    }

    @Test
    fun `mexico uses dollar`() {
        for (layout in listOf(LayoutFixtures.ES, LayoutFixtures.EN)) {
            assertEquals(Shown("$", listOf("€", "£", "¥"), listOf("€", "£", "¥", "¢"), "CURRENCY_DOLLAR"), shown(layout, "MX"))
        }
    }

    @Test
    fun `spain uses euro`() {
        assertEquals(Shown("€", listOf("$", "£", "¥"), listOf("$", "£", "¥", "¢"), "CURRENCY_EURO"), shown(LayoutFixtures.ES, "ES"))
    }

    @Test
    fun `great britain uses pound`() {
        assertEquals(Shown("£", listOf("$", "€", "¥"), listOf("$", "€", "¥", "¢"), "CURRENCY_POUND"), shown(LayoutFixtures.EN, "GB"))
    }

    @Test
    fun `united states uses dollar`() {
        assertEquals("$", shown(LayoutFixtures.EN, "US").main)
    }

    @Test
    fun `unknown region uses dollar`() {
        for (region in listOf(null, "", "ZZ", "1x", "españa", "e")) {
            assertEquals("$region", "$", shown(LayoutFixtures.ES, region).main)
        }
        // Lowercase codes are still codes.
        assertEquals("€", shown(LayoutFixtures.ES, "es").main)
    }

    @Test
    fun `region not keyboard language decides`() {
        assertEquals("£", shown(LayoutFixtures.ES, "GB").main)
        assertEquals("€", shown(LayoutFixtures.EN, "DE").main)
    }

    @Test
    fun `same region reuses the resolved layout`() {
        val layout = LayoutFixtures.ES
        assertTrue(currencies.resolve(layout, "MX") === currencies.resolve(layout, "US"))
        assertTrue(currencies.resolve(layout, "MX") !== currencies.resolve(layout, "ES"))
    }
}
