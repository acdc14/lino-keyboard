package io.github.acdc14.lino.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ThemeResolverTest {
    private val repo = ThemeFixtures.shippedRepository()
    private val lino = repo.lino

    @Test
    fun `system mode follows night flag`() {
        val r = ThemeResolver(repo, { null }, sdkInt = 36)
        val night = r.resolve(ThemeChoice(), isNight = true)
        val day = r.resolve(ThemeChoice(), isNight = false)
        assertTrue(night.isDark)
        assertEquals(lino.dark, night.colors)
        assertFalse(day.isDark)
        assertEquals(lino.light, day.colors)
        assertEquals(lino.light, r.resolve(ThemeChoice(ThemeMode.LIGHT), isNight = true).colors)
        assertEquals(lino.dark, r.resolve(ThemeChoice(ThemeMode.DARK), isNight = false).colors)
    }

    @Test
    fun `dynamic falls back to lino below 31`() {
        var reads = 0
        val source =
            DynamicColorSource {
                reads++
                ThemeFixtures.systemPalettes(hue = 40.0, accentChroma = 48.0)
            }
        val r = ThemeResolver(repo, source, sdkInt = 30)
        assertFalse(r.dynamicAvailable)
        val theme = r.resolve(ThemeChoice(ThemeMode.LIGHT, ThemeChoice.DYNAMIC_ID), isNight = false)
        assertEquals(Palette.LINO_ID, theme.paletteId)
        assertEquals(lino.light, theme.colors)
        assertEquals(0, reads)
    }

    @Test
    fun `dynamic is re-read on show`() {
        var system = ThemeFixtures.systemPalettes(hue = 40.0, accentChroma = 48.0)
        val r = ThemeResolver(repo, { system }, sdkInt = 31)
        val choice = ThemeChoice(ThemeMode.LIGHT, ThemeChoice.DYNAMIC_ID)
        val first = r.resolve(choice, isNight = false)
        assertEquals(ThemeChoice.DYNAMIC_ID, first.paletteId)
        assertEquals(system.accent1[600], first.colors[ColorRole.ACCENT])

        system = ThemeFixtures.systemPalettes(hue = 140.0, accentChroma = 40.0)
        val second = r.resolve(choice, isNight = false)
        assertEquals(system.accent1[600], second.colors[ColorRole.ACCENT])
        assertNotEquals(first, second)
    }

    @Test
    fun `unknown palette and unreadable dynamic resolve to lino`() {
        val r = ThemeResolver(repo, { null }, sdkInt = 36)
        assertEquals(Palette.LINO_ID, r.resolve(ThemeChoice(ThemeMode.LIGHT, "gone"), isNight = false).paletteId)
        assertEquals(Palette.LINO_ID, r.resolve(ThemeChoice(ThemeMode.LIGHT, ThemeChoice.DYNAMIC_ID), isNight = false).paletteId)
    }
}
