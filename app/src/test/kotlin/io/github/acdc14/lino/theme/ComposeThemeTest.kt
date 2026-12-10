package io.github.acdc14.lino.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ComposeThemeTest {
    @Test
    fun `m3 scheme maps tokens`() {
        for (palette in ThemeFixtures.shippedRepository().all) {
            for (dark in listOf(false, true)) {
                val t = ThemeFixtures.theme(palette.id, dark)
                val s = ComposeTheme.colorScheme(t)
                val c = t.colors
                val where = "${palette.id} dark=$dark"
                assertEquals(where, Color(c[ColorRole.CARD]), s.surface)
                assertEquals(where, Color(c[ColorRole.ACCENT]), s.primary)
                assertEquals(where, Color(c[ColorRole.ON_ACCENT]), s.onPrimary)
                assertEquals(where, Color(c[ColorRole.APP_BACKGROUND]), s.background)
                // Selected containers (segmented buttons, chips) come from tokens, not M3 defaults.
                assertEquals(where, Color(c[ColorRole.KEY_PRESSED]), s.secondaryContainer)
                assertEquals(where, Color(c[ColorRole.KEY_PRESSED]), s.primaryContainer)
            }
        }
    }
}
