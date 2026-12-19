package io.github.acdc14.lino.theme

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ContrastTest {
    @Test
    fun `ratio matches WCAG reference values`() {
        assertEquals(21.0, Contrast.ratio(0xFF000000.toInt(), 0xFFFFFFFF.toInt()), 0.01)
        assertEquals(1.0, Contrast.ratio(0xFF777777.toInt(), 0xFF777777.toInt()), 0.001)
        assertEquals(4.48, Contrast.ratio(0xFF777777.toInt(), 0xFFFFFFFF.toInt()), 0.01)
    }

    @Test
    fun `all token pairs meet AA`() {
        val failures =
            ThemeFixtures.shippedRepository().all.flatMap { palette ->
                ContrastPairs.failures(palette.light).map { "${palette.id} light: $it" } +
                    ContrastPairs.failures(palette.dark).map { "${palette.id} dark: $it" }
            }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun `settings text pairs are checked as text`() {
        val pairs =
            listOf(
                ColorRole.SECONDARY_TEXT to ColorRole.POPUP_SURFACE,
                ColorRole.ACCENT to ColorRole.APP_BACKGROUND,
                ColorRole.ACCENT to ColorRole.CARD,
                ColorRole.ACCENT to ColorRole.POPUP_SURFACE
            )
        for ((foreground, background) in pairs) {
            val min = ContrastPairs.ALL.filter { it.foreground == foreground && it.background == background }.map { it.min }
            assertEquals("${foreground.key} on ${background.key}", listOf(4.5), min)
        }
    }

    @Test
    fun `dynamic mapping meets AA`() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val samples =
            mapOf(
                "robolectric defaults" to checkNotNull(AndroidTheme.dynamicSource(context).read()),
                "warm fixture" to ThemeFixtures.systemPalettes(hue = 40.0, accentChroma = 48.0),
                "green fixture" to ThemeFixtures.systemPalettes(hue = 140.0, accentChroma = 40.0)
            )
        val failures =
            samples.flatMap { (name, palettes) ->
                listOf(false, true).flatMap { dark ->
                    val colors = checkNotNull(DynamicToneMapping.map(palettes, dark)) { "$name: shade missing" }
                    ContrastPairs.failures(colors).map { "$name ${if (dark) "dark" else "light"}: $it" }
                }
            }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    @Test
    fun `number row tones meet contrast and difference`() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val dynamic =
            mapOf(
                "robolectric defaults" to checkNotNull(AndroidTheme.dynamicSource(context).read()),
                "warm fixture" to ThemeFixtures.systemPalettes(hue = 40.0, accentChroma = 48.0),
                "green fixture" to ThemeFixtures.systemPalettes(hue = 140.0, accentChroma = 40.0)
            ).flatMap { (name, palettes) ->
                listOf(false, true).map { dark ->
                    "$name ${if (dark) "dark" else "light"}" to
                        checkNotNull(DynamicToneMapping.map(palettes, dark))
                }
            }
        val shipped =
            ThemeFixtures.shippedRepository().all.flatMap { listOf("${it.id} light" to it.light, "${it.id} dark" to it.dark) }
        val failures =
            (shipped + dynamic).flatMap { (name, c) ->
                val band = Contrast.ratio(c[ColorRole.NUMBER_ROW], c[ColorRole.KEYBOARD_BACKGROUND])
                val pressed = Contrast.ratio(c[ColorRole.NUMBER_ROW_PRESSED], c[ColorRole.NUMBER_ROW])
                listOfNotNull(
                    "$name band vs background ${"%.2f".format(band)}".takeIf { band < BAND_MIN || band > BAND_MAX },
                    "$name pressed vs band ${"%.2f".format(pressed)}".takeIf { pressed < PRESSED_MIN },
                    "$name text on band".takeIf { Contrast.ratio(c[ColorRole.TEXT], c[ColorRole.NUMBER_ROW]) < Contrast.TEXT_MIN },
                    "$name text on pressed".takeIf {
                        Contrast.ratio(c[ColorRole.TEXT], c[ColorRole.NUMBER_ROW_PRESSED]) < Contrast.TEXT_MIN
                    }
                )
            }
        assertTrue(failures.joinToString("\n"), failures.isEmpty())
    }

    private companion object {
        const val BAND_MIN = 1.05
        const val BAND_MAX = 1.25
        const val PRESSED_MIN = 1.2
    }
}
