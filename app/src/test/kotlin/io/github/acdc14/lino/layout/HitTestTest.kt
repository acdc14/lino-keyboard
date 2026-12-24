package io.github.acdc14.lino.layout

import io.github.acdc14.lino.theme.RowPitch
import io.github.acdc14.lino.theme.SideInsets
import io.github.acdc14.lino.theme.SideMargin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HitTestTest {
    private val density = 3f
    private val frame = KeyboardGeometry.place(LayoutFixtures.EN, 360f * density, density, RowPitch.NORMAL)

    private fun index(output: String) = frame.keys.indexOfFirst { it.key.output == output }

    private fun at(x: Float, y: Float) = frame.keys[frame.keyAt(x, y)].key.output

    @Test
    fun `gap touch goes to nearest key`() {
        val q = frame.keys[index("q")].plate
        val w = frame.keys[index("w")].plate
        val y = q.centerY()
        assertEquals("q", at(q.right + 1f, y))
        assertEquals("w", at(w.left - 1f, y))
        // Between rows: q above a.
        val a = frame.keys[index("a")].plate
        assertEquals("q", at(q.centerX(), q.bottom + 1f))
        assertEquals("a", at(q.centerX(), a.top - 1f))
        // en's second row is inset by half a key: its margin goes to the edge keys.
        assertEquals("a", at(1f, a.centerY()))
        assertEquals("l", at(frame.width - 1f, a.centerY()))
    }

    @Test
    fun `hit areas tile the keyboard`() {
        val step = density
        var y = 0f
        while (y < frame.height) {
            var x = 0f
            while (x < frame.width) {
                val i = frame.keyAt(x, y)
                assertTrue("($x, $y)", i >= 0 && frame.keys[i].hit.contains(x, y))
                x += step
            }
            y += step
        }
    }

    @Test
    fun `every point of a keyboard with a number row belongs to the key under it`() {
        for (pitch in RowPitch.entries) {
            val tall = KeyboardGeometry.place(FieldLayouts.withNumberRow(LayoutFixtures.ES, on = true), 360f * density, density, pitch)
            for (key in tall.keys) {
                for (y in listOf(key.hit.top + 1f, key.hit.centerY(), key.hit.bottom - 1f)) {
                    assertEquals("$pitch ${key.key.label}", key, tall.keys[tall.keyAt(key.hit.centerX(), y)])
                }
            }
        }
    }

    @Test
    fun `outside the keyboard is no key`() {
        assertEquals(-1, frame.keyAt(10f, -1f))
        assertEquals(-1, frame.keyAt(-1f, 10f))
        assertEquals(-1, frame.keyAt(10f, frame.height))
        assertEquals(-1, frame.keyAt(frame.width, 10f))
    }

    @Test
    fun `missing row takes no touch`() {
        val symbols = KeyboardGeometry.place(
            FieldLayouts.withNumberRow(LayoutFixtures.ONE_SYMBOLS_PAGE, on = true),
            360f * density,
            density,
            RowPitch.NORMAL,
            layer = Layer.SYMBOLS
        )
        val first = symbols.keys[0].hit
        val freedY = (symbols.top + first.top) / 2
        for (x in listOf(1f, symbols.width / 2, symbols.width - 1f)) {
            assertEquals("x=$x", -1, symbols.keyAt(x, freedY))
            assertEquals("x=$x", -1, symbols.keyAt(x, first.top - 1f))
        }
        assertEquals("1", symbols.keys[symbols.keyAt(first.centerX(), first.top + 1f)].key.output)
    }

    @Test
    fun `margins take no touch`() {
        val dp = density
        for ((name, layout) in MarginFixtures.layouts()) {
            for (layer in MarginFixtures.layers(layout)) {
                for (margin in SideMargin.entries) {
                    val width = 360f * dp
                    val m = margin.px(width, dp)
                    val f = KeyboardGeometry.place(layout, width, dp, RowPitch.NORMAL, layer = layer, insets = SideInsets.even(m))
                    var next = 0
                    for (row in layout.rows(layer)) {
                        val count = row.count { it.type != Key.Type.SPACER }
                        if (count == 0) continue
                        val first = f.keys[next]
                        val last = f.keys[next + count - 1]
                        next += count
                        val y = first.hit.centerY()
                        val where = "$name $layer $margin y=$y"
                        assertEquals(where, -1, f.keyAt(m - dp, y))
                        assertEquals(where, -1, f.keyAt(width - m + dp, y))
                        assertEquals(where, if (row.first().type == Key.Type.SPACER) -1 else f.keys.indexOf(first), f.keyAt(m + dp, y))
                        assertEquals(
                            where,
                            if (row.last().type ==
                                Key.Type.SPACER
                            ) {
                                -1
                            } else {
                                f.keys.indexOf(last)
                            },
                            f.keyAt(width - m - dp, y)
                        )
                    }
                }
            }
        }
    }
}
