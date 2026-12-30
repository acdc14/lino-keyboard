package io.github.acdc14.lino.ime

import android.graphics.RectF
import android.view.MotionEvent
import android.view.ViewConfiguration
import io.github.acdc14.lino.emoji.EmojiPanelView
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.layout.Layout
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.suggest.SuggestFixtures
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
        assertEquals(listOf("é", "3", "è", "ë", "ê"), ime.view.longPress.items)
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
        for ((first, second) in listOf("e" to "s", "q" to "w")) {
            ime.clear()
            val (ax, ay) = ime.center(first)
            val (bx, by) = ime.center(second)
            ime.touch(MotionEvent.ACTION_DOWN, 0, ax, ay)
            ime.advance(delay / 2)
            ime.touch(MotionEvent.ACTION_DOWN, 1, bx, by)
            ime.advance(delay - 1)
            assertFalse(ime.view.longPress.isOpen)
            ime.touch(MotionEvent.ACTION_UP, 1, bx, by)
            ime.touch(MotionEvent.ACTION_UP, 0, ax, ay)
            assertEquals(first + second, ime.text)
        }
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

    private val topRow = "qwertyuiop".map(Char::toString)

    /** What holding [output] types: lifted in place, or [keys] keys to the right. */
    private fun held(ime: ImeHarness, output: String, keys: Int = 0): String {
        ime.clear()
        val (x, y) = hold(ime, output)
        val to = x + keys * ime.view.frame!!.keys[ime.index(output)].hit.width()
        if (keys != 0) ime.touch(MotionEvent.ACTION_MOVE, 0, to, y)
        ime.touch(MotionEvent.ACTION_UP, 0, to, y)
        return ime.text
    }

    private fun each(language: String, configure: LinoInputMethodService.() -> Unit = {}) = ImeHarness {
        prefs.putString(LinoInputMethodService.KEY_LANGUAGE, language)
        configure()
    }

    @Test
    fun `hold types digits and keeps accents`() {
        for (language in listOf("es", "en")) {
            val ime = each(language)
            assertEquals(language, "1 2 é 4 5 6 ú í ó 0", topRow.joinToString(" ") { held(ime, it) })
        }
    }

    @Test
    fun `digit is beside the accent`() {
        val ime = ImeHarness()
        assertEquals("3 7 8 9", listOf("e", "u", "i", "o").joinToString(" ") { held(ime, it, keys = 1) })
    }

    @Test
    fun `numbers first swaps digit and accent`() {
        for (language in listOf("es", "en")) {
            val ime = each(language) { prefs.putString(SettingsRepository.KEY_LONG_PRESS_FIRST, "numbers") }

            fun items(output: String) = ime.view.frame!!.keys[ime.index(output)].key.longPress.joinToString(" ")
            assertEquals(listOf("3 é è ë ê", "7 ú ü ù û", "8 í ï ì î", "9 ó ò ö ô"), listOf("e", "u", "i", "o").map(::items))
            assertEquals("1 2 3 4 5 6 7 8 9 0", topRow.joinToString(" ") { held(ime, it) })
            assertEquals("é ú í ó", listOf("e", "u", "i", "o").joinToString(" ") { held(ime, it, keys = 1) })
            val accents = each(language)
            for (output in listOf("a", "c", "n", ".")) {
                assertEquals(accents.view.frame!!.keys[accents.index(output)].key.longPress.joinToString(" "), items(output))
            }
        }
    }

    @Test
    fun `digit on hold is typed like the number row's`() {
        val row = SuggestFixtures.harness { prefs.putString(SettingsRepository.KEY_NUMBER_ROW, "true") }
        val ime = SuggestFixtures.harness { prefs.putString(SettingsRepository.KEY_NUMBER_ROW, "false") }
        for (harness in listOf(row, ime)) {
            harness.type("hola")
            harness.idle()
        }
        row.tap("1")
        val (x, y) = hold(ime, "q")
        ime.touch(MotionEvent.ACTION_UP, 0, x, y)
        for (harness in listOf(row, ime)) {
            harness.idle()
            assertEquals("hola1", harness.text)
            assertEquals(listOf("", "", ""), harness.frame.strip.slots)
            harness.tap(Key.Type.SHIFT)
        }
        row.tap("1")
        held(ime, "q")
        assertEquals("1", ime.text)
        assertEquals(row.view.shift, ime.view.shift)
    }

    @Test
    fun `alternatives go to the emoji search`() {
        val ime = ImeHarness()
        ime.openEmoji()
        ime.tapPanel(EmojiPanelView.Kind.SEARCH)
        assertEquals("", held(ime, "q"))
        assertEquals("", held(ime, "e"))
        assertEquals("1é", ime.frame.search.query)
    }

    @Test
    fun `first alternative stays over the key`() {
        val ime = ImeHarness()
        val width = ime.view.width.toFloat()
        for (language in listOf("es", "en")) {
            for (row in listOf("true", "false")) {
                ime.service.prefs.putString(LinoInputMethodService.KEY_LANGUAGE, language)
                ime.setting(SettingsRepository.KEY_NUMBER_ROW, row)
                for (layer in Layer.entries) {
                    ime.view.layer = layer
                    for (i in ime.view.frame!!.keys.indices) {
                        val placed = ime.view.frame!!.keys[i]
                        if (!ime.view.openAlternatives(i)) continue
                        val popup = ime.view.longPress
                        val where = "$language $row $layer '${placed.key.output}'"
                        assertTrue(where, popup.bounds.left >= 0f && popup.bounds.right <= width && popup.bounds.top >= 0f)
                        if (popup.rows == 1) {
                            val first = popup.cell(0)
                            assertTrue(where, placed.plate.centerX() >= first.left && placed.plate.centerX() < first.right)
                            // Every item is selected where it is drawn.
                            for (k in popup.items.indices) {
                                assertEquals(where, k, popup.itemAt(popup.cell(k).centerX(), popup.cell(k).centerY()))
                            }
                        }
                        ime.view.closeLongPress()
                    }
                }
            }
        }
        ime.view.layer = Layer.LETTERS
        val slop = ViewConfiguration.get(ime.view.context).scaledTouchSlop + 1f
        val (x, y) = hold(ime, "o")
        val side = ime.view.frame!!.keys[ime.index("o")].plate.width() / 3
        for ((dx, dy) in listOf(0f to slop, side to slop, -side to slop)) {
            ime.touch(MotionEvent.ACTION_MOVE, 0, x + dx, y + dy)
            assertEquals("$dx $dy", 0, ime.view.longPress.selected)
        }
        ime.touch(MotionEvent.ACTION_UP, 0, x - side, y + slop)
        assertEquals("ó", ime.text)
    }

    @Test
    fun `accents and digit fit one row`() {
        val ime = ImeHarness()
        val density = ime.view.resources.displayMetrics.density
        for (output in listOf("e", "u", "i", "o")) {
            ime.view.openAlternatives(ime.index(output))
            val popup = ime.view.longPress
            assertEquals(5, popup.items.size)
            assertEquals(1, popup.rows)
            for (i in 0 until 5) {
                assertTrue(popup.cell(i).width() / density >= MIN_WIDTH_DP && popup.cell(i).height() / density >= MIN_HEIGHT_DP)
            }
            ime.view.closeLongPress()
        }
    }

    private fun withAlternatives(layout: Layout, output: String, items: List<String>) =
        layout.copy(rows = layout.rows.map { row -> row.map { if (it.output == output) it.copy(longPress = items) else it } })

    @Test
    fun `popup stays inside the side margins`() {
        val ime = ImeHarness()
        ime.setting(SettingsRepository.KEY_SIDE_MARGIN, "large")
        val width = ime.view.width.toFloat()
        val density = ime.view.resources.displayMetrics.density
        val margin = 12f * density
        assertEquals(margin, ime.view.frame!!.insets.left, 0.01f)
        for (output in listOf("a", "p", ".", ",")) {
            ime.clear()
            val (x, y) = hold(ime, output)
            val popup = ime.view.longPress
            val placed = ime.view.frame!!.keys.last { it.key.output == output }
            assertTrue(output, popup.isOpen)
            assertTrue(
                "$output: ${popup.bounds}",
                popup.bounds.left >= margin && popup.bounds.right <= width - margin && popup.bounds.top >= 0f
            )
            if (popup.rows == 1) {
                val first = popup.cell(0)
                assertTrue(output, placed.plate.centerX() >= first.left && placed.plate.centerX() < first.right)
            }
            for (i in popup.items.indices) {
                val cell = popup.cell(i)
                if (popup.shortcuts.isEmpty()) {
                    assertTrue(output, cell.width() / density >= MIN_WIDTH_DP && cell.height() / density >= MIN_HEIGHT_DP)
                } else {
                    assertEquals(output, MIN_HEIGHT_DP, cell.width() / density, 0.01f)
                    assertTrue(output, cell.height() / density >= MIN_HEIGHT_DP)
                }
                ime.touch(MotionEvent.ACTION_MOVE, 0, cell.centerX(), cell.centerY())
                assertEquals("$output $i", i, popup.selected)
            }
            ime.touch(MotionEvent.ACTION_CANCEL, 0, x, y)
        }
        assertTrue(ime.view.frame!!.keys.last { it.key.output == "," }.key.shortcuts.isNotEmpty())
    }

    /** The corners of [plate] and its center. */
    private fun starts(plate: RectF) = listOf(plate.left + 1f, plate.right - 1f)
        .flatMap { x -> listOf(plate.top + 1f, plate.bottom - 1f).map { x to it } } + (plate.centerX() to plate.centerY())

    @Test
    fun `lifting in place takes the preselected one`() {
        val slop = ViewConfiguration.get(ImeHarness().view.context).scaledTouchSlop.toFloat()
        for (language in listOf("es", "en")) {
            for (layer in Layer.entries) {
                val ime = ImeHarness(languages = listOf(language))
                ime.view.layer = layer
                val keys = ime.view.frame!!.keys.filter { it.key.longPress.isNotEmpty() }
                assertTrue("$language $layer", keys.isNotEmpty())
                for (placed in keys) {
                    for ((x, y) in starts(placed.plate)) {
                        for (jitter in listOf(0f, slop)) {
                            ime.clear()
                            ime.view.layer = layer
                            ime.touch(MotionEvent.ACTION_DOWN, 0, x, y)
                            ime.advance(delay)
                            // Towards the inside of the key: it stays on it.
                            val to = x + if (x < placed.plate.centerX()) jitter else -jitter
                            if (jitter > 0f) ime.touch(MotionEvent.ACTION_MOVE, 0, to, y)
                            ime.touch(MotionEvent.ACTION_UP, 0, to, y)
                            assertEquals("$language $layer ${placed.key.output} at $x, $y", placed.key.longPress.first(), ime.text)
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `sliding selects from any start`() {
        val ime = ImeHarness()
        val plate = ime.view.frame!!.keys.last { it.key.output == "." }.plate
        for ((x, y) in starts(plate)) {
            for (i in ime.view.frame!!.keys.last { it.key.output == "." }.key.longPress.indices) {
                ime.clear()
                ime.touch(MotionEvent.ACTION_DOWN, 0, x, y)
                ime.advance(delay)
                val item = ime.view.longPress.items[i]
                val cell = ime.view.longPress.cell(i).let { it.centerX() to it.centerY() }
                ime.touch(MotionEvent.ACTION_MOVE, 0, cell.first, cell.second)
                ime.touch(MotionEvent.ACTION_UP, 0, cell.first, cell.second)
                assertEquals("from $x, $y", item, ime.text)
            }
        }
    }

    private companion object {
        const val LONG_LIST = 14
        const val PERIOD_ALTERNATIVES = 8
        const val MAX_PER_ROW = 5
        const val MIN_WIDTH_DP = 32f
        const val MIN_HEIGHT_DP = 48f
    }
}
