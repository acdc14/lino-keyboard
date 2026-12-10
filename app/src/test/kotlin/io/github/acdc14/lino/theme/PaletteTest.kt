package io.github.acdc14.lino.theme

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PaletteTest {
    @Test
    fun `every palette defines every token`() {
        val skipped = mutableListOf<String>()
        val palettes = ThemeFixtures.shippedRepository { skipped += it }.all
        assertTrue(skipped.joinToString(), skipped.isEmpty())
        assertEquals(ThemeFixtures.ASSETS.list()!!.count { it.endsWith(".json") }, palettes.size)
        for (palette in palettes) {
            for (role in ColorRole.entries) {
                // ThemeColors refuses to exist without every role; reading each one proves it.
                palette.light[role]
                palette.dark[role]
            }
        }
    }

    @Test
    fun `lino is the default`() {
        assertEquals(Palette.LINO_ID, ThemeChoice().paletteId)
        assertEquals(ThemeMode.SYSTEM, ThemeChoice().mode)
    }

    @Test
    fun `every palette name has a string`() {
        val context: Context = ApplicationProvider.getApplicationContext()
        for (palette in ThemeFixtures.shippedRepository().all) {
            assertNotEquals(palette.nameKey, palette.id, AndroidTheme.paletteName(context, palette))
        }
    }

    @Test
    fun `the app loads the shipped palettes from assets`() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val fromAssets = PaletteRepository(AssetPaletteSource(context.assets)).all.map { it.id }
        assertEquals(ThemeFixtures.shippedRepository().all.map { it.id }, fromAssets)
    }
}
