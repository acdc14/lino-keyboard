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
}
