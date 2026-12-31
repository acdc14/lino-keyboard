package io.github.acdc14.lino.theme

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import android.view.View
import io.github.acdc14.lino.emoji.EmojiPanelView
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.suggest.SuggestFixtures
import java.security.MessageDigest
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WeaveTest {
    @Test
    fun `weave generated once per theme`() {
        val ime = ImeHarness { prefs.putString(SettingsRepository.KEY_THEME, "light") }
        fun shown() = with(ime.frame) {
            mapOf(
                "keyboard" to ime.view.weave,
                "strip" to strip.weave,
                "emoji panel" to panel.weave,
                "clipboard panel" to clipboard.weave,
                "search" to search.weave
            )
        }
        val first = shown()
        first.forEach { (view, weave) -> assertNotNull(view, weave) }
        ime.setting(SettingsRepository.KEY_THEME, "light")
        shown().forEach { (view, weave) -> assertSame(view, first[view], weave) }
        ime.setting(SettingsRepository.KEY_PALETTE, "graphite")
        shown().forEach { (view, weave) ->
            assertNotNull(view, weave)
            assertNotSame(view, first[view], weave)
        }
    }

    /** The keyboard, the strip, the emoji panel and the emoji search bar, drawn with [palette] and the setting [weave]. */
    private fun views(palette: String, dark: Boolean, weave: Boolean): Map<String, Bitmap> {
        val ime =
            SuggestFixtures.harness {
                prefs.putString(SettingsRepository.KEY_THEME, if (dark) "dark" else "light")
                prefs.putString(SettingsRepository.KEY_PALETTE, palette)
                prefs.putString(SettingsRepository.KEY_LINEN_TEXTURE, weave.toString())
            }
        ime.type("hol")
        ime.idle()
        val shown = mutableMapOf("keyboard" to render(ime.view), "strip" to render(ime.frame.strip))
        ime.openEmoji()
        shown["panel"] = render(ime.frame.panel)
        ime.tapPanel(EmojiPanelView.Kind.SEARCH)
        ime.idle()
        shown["search"] = render(ime.frame.search)
        // Without it, no texture is generated.
        val textures = listOf(ime.view.weave, ime.frame.strip.weave, ime.frame.panel.weave, ime.frame.search.weave)
        val drawn = weave && ThemeFixtures.theme(palette, dark).hasWeave
        assertTrue("$palette textures $textures", textures.all { (it != null) == drawn })
        return shown
    }

    private fun render(view: View): Bitmap {
        assertTrue("${view.javaClass.simpleName} not laid out", view.width > 0 && view.height > 0)
        return Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
    }

    private fun background(palette: String, dark: Boolean) = ThemeFixtures.theme(palette, dark).colors[ColorRole.KEYBOARD_BACKGROUND]

    private fun pixels(b: Bitmap) = IntArray(b.width * b.height).also { b.getPixels(it, 0, b.width, 0, 0, b.width, b.height) }

    @Test
    fun `weave off leaves the plain color`() {
        for (palette in ThemeFixtures.shippedRepository().all.map { it.id }) {
            for (dark in listOf(false, true)) {
                val plain = background(palette, dark)
                val on = views(palette, dark, weave = true)
                val off = views(palette, dark, weave = false)
                for ((view, offBitmap) in off) {
                    val a = pixels(on.getValue(view))
                    val b = pixels(offBitmap)
                    val where = "$palette ${if (dark) "dark" else "light"} $view"
                    // What changed is now the plain color, or moved within the weave's tint: the anti-aliased edges
                    // of plates and texts, drawn over the weave before. Plates, texts and the band stay.
                    val changed = a.indices.filter { a[it] != b[it] }
                    val wrong = changed.filter { b[it] != plain && !near(a[it], b[it]) }
                    assertTrue(
                        "$where: ${wrong.size} changed pixels neither plain nor an edge, e.g. " +
                            wrong.take(SAMPLES).joinToString {
                                "(${it % offBitmap.width},${it / offBitmap.width}) ${"%08X".format(b[it])}"
                            },
                        wrong.isEmpty()
                    )
                    val plainOn = a.count { it == plain }
                    val plainOff = b.count { it == plain }
                    assertTrue("$where: no plain background", plainOff > b.size / 10)
                    // With the weave, only the gaps between threads are the plain color.
                    if (ThemeFixtures.theme(palette, dark).hasWeave) assertTrue("$where: the weave didn't go", plainOff > plainOn * 2)
                }
            }
        }
    }

    @Test
    fun `no seam under the emoji tabs`() {
        for (dark in listOf(false, true)) {
            for (weave in listOf(true, false)) {
                val where = "dark $dark, weave $weave"
                val ime =
                    SuggestFixtures.harness {
                        prefs.putString(SettingsRepository.KEY_THEME, if (dark) "dark" else "light")
                        prefs.putString(SettingsRepository.KEY_PALETTE, Palette.LINO_ID)
                        prefs.putString(SettingsRepository.KEY_LINEN_TEXTURE, weave.toString())
                        // The margins show the background and nothing else, from the tabs to the bar.
                        prefs.putString(SettingsRepository.KEY_SIDE_MARGIN, "large")
                    }
                ime.openEmoji()
                val panel = ime.frame.panel
                val shown = render(ime.frame)
                val whole = Bitmap.createBitmap(panel.width, panel.height, Bitmap.Config.ARGB_8888)
                val area = RectF(0f, 0f, panel.width.toFloat(), panel.height.toFloat())
                if (weave) checkNotNull(panel.weave).draw(Canvas(whole), area) else whole.eraseColor(background(Palette.LINO_ID, dark))
                val margin = panel.insets.left.toInt()
                assertTrue(where, margin > 0)
                val sides = (0 until margin) + (panel.width - margin until panel.width)
                for (y in 0 until panel.height) {
                    for (x in sides) assertEquals("$where ($x,$y)", whole.getPixel(x, y), shown.getPixel(x, panel.top + y))
                }
                // Where the tabs meet the grid, across the whole width.
                val seam = panel.gridTop.toInt()
                for (y in seam - 1..seam) {
                    for (x in 0 until panel.width) assertEquals("$where ($x,$y)", whole.getPixel(x, y), shown.getPixel(x, panel.top + y))
                }
            }
        }
    }

    @Test
    fun `weave on is unchanged`() {
        val tiles =
            ThemeFixtures.shippedRepository().all.map { it.id }.filter { it in EXISTING }.flatMap { palette ->
                listOf(false, true).map { dark ->
                    val bitmap = Bitmap.createBitmap(TILE_PX, TILE_PX, Bitmap.Config.ARGB_8888)
                    Weave(
                        ThemeFixtures.theme(palette, dark),
                        DENSITY
                    ).draw(Canvas(bitmap), RectF(0f, 0f, TILE_PX.toFloat(), TILE_PX.toFloat()))
                    "$palette-${if (dark) "dark" else "light"}" to sha(pixels(bitmap))
                }
            }.toMap()
        assertEquals(PARENT_TILES, tiles)
    }

    @Test
    fun `pure black has no weave`() {
        val light = ThemeFixtures.theme(INK, dark = false)
        val dark = ThemeFixtures.theme(INK, dark = true)
        assertTrue(light.hasWeave)
        assertFalse(dark.hasWeave)
        assertEquals(PURE_BLACK, dark.colors[ColorRole.KEYBOARD_BACKGROUND])
        // With the setting on: threads in light, exactly black in dark.
        val lightViews = views(INK, dark = false, weave = true)
        assertTrue(pixels(lightViews.getValue("keyboard")).any { it != light.colors[ColorRole.KEYBOARD_BACKGROUND] && isGrey(it) })
        val darkViews = views(INK, dark = true, weave = true)
        val plainDark = views(INK, dark = true, weave = false)
        for ((view, bitmap) in darkViews) {
            assertTrue("$view: ink dark draws no weave", pixels(bitmap).contentEquals(pixels(plainDark.getValue(view))))
            assertTrue("$view: no black background", pixels(bitmap).count { it == PURE_BLACK } > bitmap.width * bitmap.height / 10)
        }
    }

    /** Within the weave's tint: where threads cross they are at most this far from the background, per channel. */
    private fun near(a: Int, b: Int) =
        (0..2).all { shift -> abs((a shr (shift * 8) and 0xFF) - (b shr (shift * 8) and 0xFF)) <= WEAVE_TINT }

    private fun isGrey(c: Int) = (c shr 16 and 0xFF) == (c shr 8 and 0xFF) && (c shr 8 and 0xFF) == (c and 0xFF)

    private fun sha(values: IntArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        values.forEach { v -> digest.update(byteArrayOf((v shr 24).toByte(), (v shr 16).toByte(), (v shr 8).toByte(), v.toByte())) }
        return digest.digest().joinToString("") { "%02x".format(it) }.take(HASH_CHARS)
    }

    private companion object {
        const val INK = "ink"
        const val PURE_BLACK = 0xFF000000.toInt()
        const val TILE_PX = 96
        const val DENSITY = 3f
        const val HASH_CHARS = 16
        const val SAMPLES = 6

        // A thread's alpha is at most 10/255 (Weave) and two cross, so a channel moves by at most 20.
        const val WEAVE_TINT = 20
        val EXISTING = setOf("lino", "slate", "clay", "lavender", "graphite")

        /** The weave of the palettes before 055, light and dark, at 3x: the same pixels as on its parent commit. */
        val PARENT_TILES =
            mapOf(
                "lino-light" to "1e3f579ba097e305",
                "lino-dark" to "e146e963158252a8",
                "slate-light" to "4e21f6da1442ec44",
                "slate-dark" to "462c6c1016b01c5e",
                "clay-light" to "56ccd67e21ddf320",
                "clay-dark" to "90cc872171570140",
                "lavender-light" to "199e839505a12cff",
                "lavender-dark" to "7dd082a162b744a9",
                "graphite-light" to "5c905f621c10737b",
                "graphite-dark" to "083b790bceb0feeb"
            )
    }
}
