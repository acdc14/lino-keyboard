package io.github.acdc14.lino.ime

import android.view.MotionEvent
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.Layout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LongPressTest {
    private val delay = LongPressDelay.NORMAL.ms

    /** Holds [output] past the long-press delay; returns the key's center. */
    private fun hold(ime: ImeHarness, output: String): Pair<Float, Float> {
        val (x, y) = ime.center(output)
        ime.touch(MotionEvent.ACTION_DOWN, 0, x, y)
        ime.advance(delay)
        return x to y
    }

    private fun slideTo(ime: ImeHarness, item: Int) {
        val cell = ime.view.longPress.cell(item)
        ime.touch(MotionEvent.ACTION_MOVE, 0, cell.centerX(), cell.centerY())
    }

    @Test
    fun `lift commits preselected alternative`() {
        val ime = ImeHarness()
        val (x, y) = ime.center("e")
        ime.touch(MotionEvent.ACTION_DOWN, 0, x, y)
        ime.advance(delay - 1)
        assertFalse(ime.view.longPress.isOpen)
        ime.advance(1)
        assertTrue(ime.view.longPress.isOpen)
        assertEquals(listOf("é", "è", "ë", "ê"), ime.view.longPress.items)
        // The press popup gives way to the alternatives.
        assertFalse(ime.view.isPopupShown(ime.index("e")))
        ime.touch(MotionEvent.ACTION_UP, 0, x, y)
        assertEquals("é", ime.text)
        assertFalse(ime.view.longPress.isOpen)
    }

    @Test
    fun `short tap types the key`() {
        val ime = ImeHarness()
        ime.tap("e")
        ime.advance(delay * 2)
        assertEquals("e", ime.text)
        assertFalse(ime.view.longPress.isOpen)
    }

    @Test
    fun `slide selects alternative`() {
        val ime = ImeHarness()
        hold(ime, "u")
        val u = ime.view.longPress.items.indexOf("ü")
        slideTo(ime, u)
        assertEquals(u, ime.view.longPress.selected)
        val cell = ime.view.longPress.cell(u)
        ime.touch(MotionEvent.ACTION_UP, 0, cell.centerX(), cell.centerY())
        assertEquals("ü", ime.text)
    }

    @Test
    fun `lift outside cancels`() {
        val ime = ImeHarness()
        hold(ime, "e")
        val bounds = ime.view.longPress.bounds
        val outX = bounds.right + bounds.width()
        ime.touch(MotionEvent.ACTION_MOVE, 0, outX, bounds.top - 1f)
        assertEquals(-1, ime.view.longPress.selected)
        ime.touch(MotionEvent.ACTION_UP, 0, outX, bounds.top - 1f)
        assertEquals("", ime.text)
        assertFalse(ime.view.longPress.isOpen)
    }

    @Test
    fun `shifted alternatives are uppercase`() {
        val ime = ImeHarness()
        ime.tap(Key.Type.SHIFT)
        val (x, y) = hold(ime, "n")
        assertEquals(listOf("Ñ"), ime.view.longPress.items)
        ime.touch(MotionEvent.ACTION_UP, 0, x, y)
        ime.type("o")
        assertEquals("Ño", ime.text)
    }

    @Test
    fun `second finger closes alternatives without committing`() {
        val ime = ImeHarness()
        hold(ime, "e")
        val (ox, oy) = ime.center("o")
        ime.touch(MotionEvent.ACTION_DOWN, 1, ox, oy)
        assertFalse(ime.view.longPress.isOpen)
        ime.touch(MotionEvent.ACTION_UP, 1, ox, oy)
        assertEquals("o", ime.text)
    }

    @Test
    fun `rollover before the delay types both keys`() {
        val ime = ImeHarness()
        val (ex, ey) = ime.center("e")
        val (tx, ty) = ime.center("t")
        ime.touch(MotionEvent.ACTION_DOWN, 0, ex, ey)
        ime.advance(delay / 2)
        ime.touch(MotionEvent.ACTION_DOWN, 1, tx, ty)
        ime.advance(delay)
        assertFalse(ime.view.longPress.isOpen)
        ime.touch(MotionEvent.ACTION_UP, 1, tx, ty)
        ime.touch(MotionEvent.ACTION_UP, 0, ex, ey)
        assertEquals("et", ime.text)
    }

    @Test
    fun `popup fully visible at the edges`() {
        val ime = ImeHarness()
        val width = ime.view.width.toFloat()
        val density = ime.view.resources.displayMetrics.density
        for (output in listOf("a", "o", "u", ".", "c")) {
            val (x, y) = hold(ime, output)
            val popup = ime.view.longPress
            assertTrue(output, popup.isOpen)
            assertTrue("$output: ${popup.bounds}", popup.bounds.left >= 0f && popup.bounds.right <= width && popup.bounds.top >= 0f)
            for (i in popup.items.indices) {
                assertTrue(popup.cell(i).width() / density >= MIN_WIDTH_DP)
                assertTrue(popup.cell(i).height() / density >= MIN_HEIGHT_DP)
            }
            ime.touch(MotionEvent.ACTION_CANCEL, 0, x, y)
        }
    }

    @Test
    fun `long popup wraps into rows`() {
        val ime = ImeHarness()
        val many = (1..LONG_LIST).map { "x$it" }
        val layout = ime.view.keyboardLayout!!
        ime.view.keyboardLayout = withAlternatives(layout, ".", many)
        hold(ime, ".")
        val popup = ime.view.longPress
        val width = ime.view.width.toFloat()
        val density = ime.view.resources.displayMetrics.density
        assertTrue(popup.rows > 1)
        assertTrue(popup.bounds.left >= 0f && popup.bounds.right <= width && popup.bounds.top >= 0f)
        for (i in many.indices) {
            assertTrue(popup.cell(i).width() / density >= MIN_WIDTH_DP)
            assertTrue(popup.cell(i).height() / density >= MIN_HEIGHT_DP)
            assertTrue(popup.cell(i).left >= popup.bounds.left && popup.cell(i).right <= popup.bounds.right)
        }
        // An item in the second row, reached by sliding up.
        val second = popup.columns + 1
        slideTo(ime, second)
        assertEquals(second, popup.selected)
        val cell = popup.cell(second)
        ime.touch(MotionEvent.ACTION_UP, 0, cell.centerX(), cell.centerY())
        assertEquals(many[second], ime.text)
    }

    @Test
    fun `popup rows hold at most five items`() {
        val ime = ImeHarness()
        hold(ime, ".")
        val popup = ime.view.longPress
        val width = ime.view.width.toFloat()
        assertEquals(PERIOD_ALTERNATIVES, popup.items.size)
        assertEquals(MAX_PER_ROW, popup.columns)
        assertEquals(2, popup.rows)
        // The row of five sits next to the key, below the row of three.
        assertTrue(popup.cell(0).top > popup.cell(MAX_PER_ROW).top)
        assertTrue(popup.bounds.left >= 0f && popup.bounds.right <= width && popup.bounds.top >= 0f)
    }

    private fun withAlternatives(layout: Layout, output: String, items: List<String>) =
        layout.copy(rows = layout.rows.map { row -> row.map { if (it.output == output) it.copy(longPress = items) else it } })

    private companion object {
        const val LONG_LIST = 14
        const val PERIOD_ALTERNATIVES = 8
        const val MAX_PER_ROW = 5
        const val MIN_WIDTH_DP = 32f
        const val MIN_HEIGHT_DP = 48f
    }
}
