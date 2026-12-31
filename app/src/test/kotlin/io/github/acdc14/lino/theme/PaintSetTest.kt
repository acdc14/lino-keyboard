package io.github.acdc14.lino.theme

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.Drawable
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
class PaintSetTest {
    @Test
    fun `paints rebuilt only on theme change`() {
        val ime = ImeHarness { prefs.putString(SettingsRepository.KEY_THEME, "light") }
        fun shown() = with(ime.frame) {
            mapOf(
                "keyboard" to ime.view.paints,
                "strip" to strip.paints,
                "emoji panel" to panel.paints,
                "clipboard panel" to clipboard.paints,
                "search" to search.paints
            )
        }
        val first = shown()
        first.forEach { (view, paints) -> assertNotNull(view, paints) }
        // Shown again, the theme is resolved again and is equal.
        ime.setting(SettingsRepository.KEY_THEME, "light")
        shown().forEach { (view, paints) -> assertSame(view, first[view], paints) }
        ime.setting(SettingsRepository.KEY_PALETTE, "graphite")
        shown().forEach { (view, paints) ->
            assertNotNull(view, paints)
            assertNotSame(view, first[view], paints)
            assertEquals(view, "graphite", paints?.theme?.paletteId)
        }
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

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `icon tints follow theme roles`() {
        val icons = KeyIcons(RuntimeEnvironment.getApplication())
        val light = ThemeFixtures.theme(Palette.LINO_ID, dark = false)
        icons.tint(light)
        assertEquals(light.colors[ColorRole.TEXT], opaqueColor(icons[Icon.SHIFT_ON]))
        assertEquals(light.colors[ColorRole.ON_ACCENT], opaqueColor(icons[Icon.RETURN]))

        val dark = ThemeFixtures.theme("graphite", dark = true)
        icons.tint(dark)
        for (icon in listOf(Icon.SHIFT_ON, Icon.DELETE, Icon.GLOBE, Icon.EMOJI, Icon.EMOJI_SEARCH)) {
            assertEquals("$icon", dark.colors[ColorRole.TEXT], opaqueColor(icons[icon]))
        }
        for (action in EnterIcon.entries) {
            assertEquals("$action", dark.colors[ColorRole.ON_ACCENT], opaqueColor(icons[Icons.enter(action)]))
        }
        assertEquals(2, icons.tints)
        val drawable = icons[Icon.SHIFT]
        icons.tint(ThemeFixtures.theme("graphite", dark = true))
        assertEquals("same theme tinted again", 2, icons.tints)
        assertSame("re-inflated", drawable, icons[Icon.SHIFT])
    }

    /** The color of the icon's fully opaque pixels, drawn at 4x its size. */
    private fun opaqueColor(drawable: Drawable): Int {
        val bitmap = Bitmap.createBitmap(ICON_PX, ICON_PX, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, ICON_PX, ICON_PX)
        drawable.draw(Canvas(bitmap))
        val pixels = IntArray(ICON_PX * ICON_PX).also { bitmap.getPixels(it, 0, ICON_PX, 0, 0, ICON_PX, ICON_PX) }
        val opaque = pixels.filter { Color.alpha(it) == OPAQUE }.toSet()
        assertEquals("one opaque color", 1, opaque.size)
        return opaque.single()
    }

    private companion object {
        const val ICON_PX = 192
        const val OPAQUE = 255
    }

    @Test
    fun `emoji glyph size`() {
        val theme = ThemeFixtures.theme(Palette.LINO_ID, dark = false)
        val density = 3f
        assertEquals(24f * density, PaintSet(theme, density, 1f).emojiGlyph.textSize, 0.01f)
        assertEquals(24f * 1.3f * density, PaintSet(theme, density, 2f).emojiGlyph.textSize, 0.01f)
        assertEquals(22f * density, PaintSet(theme, density, 1f).popupItemLabel.textSize, 0.01f)
    }
}
