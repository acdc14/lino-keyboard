package io.github.acdc14.lino.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PaintSetTest {
    @Test
    fun `paints rebuilt only on theme change`() {
        var builds = 0
        val cache =
            PaintSetCache { t, d, f ->
                builds++
                PaintSet(t, d, f)
            }
        val lino = ThemeFixtures.theme(Palette.LINO_ID, dark = false)
        val first = cache.get(lino, 2f, 1f)
        val second = cache.get(ThemeFixtures.theme(Palette.LINO_ID, dark = false), 2f, 1f)
        assertSame(first, second)
        assertEquals(1, builds)

        val dark = cache.get(ThemeFixtures.theme(Palette.LINO_ID, dark = true), 2f, 1f)
        assertEquals(2, builds)
        assertNotEquals(first.key.color, dark.key.color)
    }

    @Test
    fun `popups have an outline only in dark`() {
        assertNull(PaintSet(ThemeFixtures.theme(Palette.LINO_ID, dark = false), 1f, 1f).popupOutline)
        assertNotNull(PaintSet(ThemeFixtures.theme(Palette.LINO_ID, dark = true), 1f, 1f).popupOutline)
    }

    @Test
    fun `key labels cap the font scale`() {
        val t = ThemeFixtures.theme(Palette.LINO_ID, dark = false)
        val huge = PaintSet(t, 1f, 2f).keyLabel.textSize
        assertEquals(KeyType.KEY_LABEL * KeyType.MAX_FONT_SCALE, huge, 0.01f)
    }

    @Test
    fun `number row label is smaller than key label`() {
        val t = ThemeFixtures.theme(Palette.LINO_ID, dark = false)
        val p = PaintSet(t, 1f, 1f)
        assertEquals(KeyType.NUMBER_ROW_LABEL, p.numberRowLabel.textSize, 0.01f)
        assertTrue(p.numberRowLabel.textSize < p.keyLabel.textSize)
        assertTrue(p.numberRowLabel.textSize > p.stripText.textSize)
        assertEquals(KeyType.NUMBER_ROW_LABEL * KeyType.MAX_FONT_SCALE, PaintSet(t, 1f, 2f).numberRowLabel.textSize, 0.01f)
    }
}
