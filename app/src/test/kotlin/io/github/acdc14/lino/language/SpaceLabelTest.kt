package io.github.acdc14.lino.language

import android.graphics.RectF
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.KeyboardGeometry
import io.github.acdc14.lino.layout.LayoutParser
import io.github.acdc14.lino.layout.LayoutResult
import io.github.acdc14.lino.theme.PaintSet
import io.github.acdc14.lino.theme.Palette
import io.github.acdc14.lino.theme.RowPitch
import io.github.acdc14.lino.theme.Spacing
import io.github.acdc14.lino.theme.ThemeFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

// Real text measuring: labels must fit.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
class SpaceLabelTest {
    /** One width unit per character. */
    private val chars: (String) -> Float = { it.length.toFloat() }

    @Test
    fun `name, then short name, then ellipsis`() {
        assertEquals("English", SpaceLabel.fit("English", null, 7f, chars))
        assertEquals("Port (BR)", SpaceLabel.fit("Português (Brasil)", "Port (BR)", 10f, chars))
        assertEquals("Port…", SpaceLabel.fit("Português (Brasil)", "Port (BR)", 5f, chars))
        assertEquals("Portu…", SpaceLabel.fit("Português (Brasil)", null, 6f, chars))
        assertEquals("", SpaceLabel.fit("Português", null, 0.5f, chars))
    }

    @Test
    fun `long language name fits space bar`() {
        // A bottom row with an emoji key (a stand-in until 009) and the globe, at 360 dp.
        val json =
            """
            {"language": "xx", "name": "N", "shortName": "S", "rows": [[
              {"type": "layer", "to": "letters", "label": "ABC", "width": 1.5},
              {"type": "character", "output": ","},
              {"type": "character", "output": "☺"},
              {"type": "language"},
              {"type": "space", "width": 3},
              {"type": "character", "output": "."},
              {"type": "enter", "width": 1.5}
            ]]}
            """.trimIndent()
        val layout = (LayoutParser.parse("xx", json) as LayoutResult.Valid).layout
        val density = RuntimeEnvironment.getApplication().resources.displayMetrics.density
        val frame = KeyboardGeometry.place(layout, 360 * density, density, RowPitch.NORMAL)
        val space = frame.keys.first { it.key.type == Key.Type.SPACE }
        val globe = frame.keys.first { it.key.type == Key.Type.LANGUAGE }
        val paint = PaintSet(ThemeFixtures.theme(Palette.LINO_ID, dark = false), density, 1f).keyHint
        val max = space.plate.width() - Spacing.XS * density * 2
        val long = "Português (Brasil), variante de exemplo muito longa"
        for (short in listOf("Português (BR)", null)) {
            val label = SpaceLabel.fit(long, short, max, paint::measureText)
            assertTrue(label, label.isNotEmpty() && paint.measureText(label) <= max)
            // The short form, whole or cut: never the long name.
            assertTrue(label, label == short || (label.endsWith("…") && (short ?: long).startsWith(label.dropLast(1))))
            val half = paint.measureText(label) / 2
            assertTrue(space.plate.centerX() - half >= space.plate.left && space.plate.centerX() - half >= globe.plate.right)
        }
    }

    @Test
    fun `space shows the language name inside its plate`() {
        for (language in listOf("es", "en")) {
            RuntimeEnvironment.setQualifiers(language)
            val ime = ImeHarness()
            val i = ime.index(Key.Type.SPACE)
            assertEquals(if (language == "es") "Español" else "English", ime.view.spaceLabel)
            val bounds = RectF()
            assertTrue(ime.view.labelBounds(i, bounds))
            assertTrue(ime.view.frame!!.keys[i].plate.contains(bounds))
        }
    }
}
