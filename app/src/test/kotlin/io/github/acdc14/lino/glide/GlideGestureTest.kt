package io.github.acdc14.lino.glide

import android.text.InputType
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.gestures.drag
import io.github.acdc14.lino.gestures.step
import io.github.acdc14.lino.gestures.words
import io.github.acdc14.lino.ime.ImeFrame
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.ime.LongPressDelay
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.settings.SettingsRepository
import java.util.concurrent.Executor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** glide/R3. */
@RunWith(RobolectricTestRunner::class)
class GlideGestureTest {
    private fun field(type: Int) = EditorInfo().apply { inputType = type }

    /** Slides [output]'s key [widths] key widths past its right edge and lifts. */
    private fun ImeHarness.slideOff(output: String, widths: Float) {
        val key = view.frame!!.keys[index(output)]
        val y = key.hit.centerY()
        touch(MotionEvent.ACTION_DOWN, 0, key.hit.centerX(), y)
        val end = key.hit.right + key.hit.width() * widths
        slideThrough(listOf(key.hit.centerX() to y, end to y))
        touch(MotionEvent.ACTION_UP, 0, end, y)
        idle()
    }

    @Test
    fun `stroke writes a word`() {
        val ime = glideHarness()
        ime.glide("hola")
        assertEquals("hola", ime.text)
        ime.clear()
        ime.slideOff("h", 0.4f)
        assertEquals("half a key off: nothing, as before", "", ime.text)
        // Every point of a move counts, not only its last.
        assertFalse(ime.view.isKeyPressed(ime.index("h")))
    }

    @Test
    fun `off changes nothing`() {
        val ime = glideHarness { prefs.putString(SettingsRepository.KEY_GLIDE_TYPING, "false") }
        assertFalse(ime.view.glides)
        ime.glide("hola")
        assertEquals("", ime.text)
        assertEquals(0f, ime.view.trailStrength)
        ime.type("hola")
        assertEquals("hola", ime.text)
    }

    @Test
    fun `where glide is off`() {
        val text = InputType.TYPE_CLASS_TEXT
        val fields =
            listOf(
                text or InputType.TYPE_TEXT_VARIATION_PASSWORD,
                text or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
                text or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
                text or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
                text or InputType.TYPE_TEXT_VARIATION_URI,
                text or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            )
        for (type in fields) {
            val ime = glideHarness(field(type))
            ime.glide("hola")
            assertEquals("$type", "", ime.text)
        }
        assertFalse(glideHarness(field(InputType.TYPE_CLASS_NUMBER)).view.glides)
        assertFalse(glideHarness { touchExploration = { true } }.view.glides)

        val ime = glideHarness()
        ime.tapLabel("?123")
        ime.slide("1590")
        ime.idle()
        assertEquals("symbols page", "", ime.text)
        ime.tapLabel("ABC")
        ime.glide("hola")
        assertEquals("hola", ime.text)

        ime.clear()
        ime.openEmoji()
        ime.frame.panel.onSearch()
        ime.idle()
        assertEquals(ImeFrame.Mode.SEARCH, ime.frame.mode)
        ime.glide("hola")
        assertEquals("", ime.text)
    }

    @Test
    fun `long press and glide`() {
        val ime = glideHarness()
        val (x, y) = ime.center("e")
        ime.touch(MotionEvent.ACTION_DOWN, 0, x, y)
        ime.advance(LongPressDelay.NORMAL.ms)
        assertTrue(ime.view.longPress.isOpen)
        val item = ime.view.longPress.items[1]
        val cell = ime.view.longPress.cell(1)
        val at = cell.centerX() to cell.centerY()
        ime.slideThrough(listOf(x to y, at))
        ime.touch(MotionEvent.ACTION_UP, 0, at.first, at.second)
        ime.idle()
        assertEquals("the item slid to, no word", item, ime.text)

        ime.clear()
        ime.slide("el", lift = false)
        ime.advance(LongPressDelay.LONG.ms * 2)
        assertFalse("no popup while gliding", ime.view.longPress.isOpen)
        val (endX, endY) = ime.center("l")
        ime.touch(MotionEvent.ACTION_UP, 0, endX, endY)
        ime.idle()
        assertEquals("el", ime.text)
    }

    @Test
    fun `other gestures unchanged`() {
        val ime = glideHarness {
            prefs.putString(SettingsRepository.KEY_CURSOR_GESTURE, "true")
            prefs.putString(SettingsRepository.KEY_DELETE_GESTURE, "true")
        }
        ime.setting(SettingsRepository.KEY_CURSOR_GESTURE, "true")
        ime.type("casa")
        ime.drag(Key.Type.SPACE, -ime.step * 4)
        assertTrue("the cursor moved", ime.input.selStart < 4)
        ime.selectionChanged(4)
        ime.drag(Key.Type.DELETE, -ime.words(1))
        assertEquals("", ime.text)

        ime.deliver()
        // From "m", by delete and down to the space bar: one word, and neither of their gestures.
        val points = listOf("m", "u", "n", "d", "o").map { ime.center(it) }
        val space = ime.view.frame!!.keys[ime.index(Key.Type.SPACE)].plate
        ime.touch(MotionEvent.ACTION_DOWN, 0, points[0].first, points[0].second)
        ime.slideThrough(points.take(3) + (points[2].first to space.top + 1f) + points.drop(2))
        ime.touch(MotionEvent.ACTION_UP, 0, points.last().first, points.last().second)
        ime.idle()
        assertEquals("mundo", ime.text)
    }

    @Test
    fun `second finger ends the stroke`() {
        val ime = glideHarness()
        ime.slide("hola", lift = false)
        val (x, y) = ime.center("s")
        ime.touch(MotionEvent.ACTION_DOWN, 1, x, y)
        ime.touch(MotionEvent.ACTION_UP, 1, x, y)
        assertEquals("the key waits for the word", "", ime.text)
        ime.idle()
        assertEquals("holas", ime.text)
        val (endX, endY) = ime.center("a")
        ime.touch(MotionEvent.ACTION_UP, 0, endX, endY)
        ime.idle()
        assertEquals("holas", ime.text)

        ime.clear()
        ime.slide("hola", lift = false)
        ime.touch(MotionEvent.ACTION_CANCEL, 0, endX, endY)
        ime.idle()
        assertEquals("", ime.text)
        assertEquals(0f, ime.view.trailStrength)
    }

    @Test
    fun `keys after a glide keep their order`() {
        val ime = glideHarness()
        ime.slide("hola")
        ime.tap(Key.Type.SPACE)
        ime.slide("mundo")
        ime.tap(".")
        assertEquals("", ime.text)
        ime.idle()
        assertEquals("hola mundo.", ime.text)
    }

    /** The recognizer never answers: the keys go on without the word. */
    @Test
    fun `a word that takes too long is given up`() {
        val tasks = ArrayList<Runnable>()
        var busy = false
        val ime = glideHarness { glideLoader = Executor { if (busy) tasks += it else it.run() } }
        ime.idle()
        busy = true
        ime.slide("hola")
        ime.tap("s")
        assertEquals("", ime.text)
        ime.advance(GlideWait.MAX_WAIT_MS)
        assertEquals("s", ime.text)
        busy = false
        tasks.forEach(Runnable::run)
        ime.idle()
        assertEquals("the late word is dropped", "s", ime.text)
    }

    /** Building the word index takes as long as reading the dictionary. */
    @Test
    fun `suggestions never wait for the glide index`() {
        val tasks = ArrayList<Runnable>()
        val ime = glideHarness { glideLoader = Executor { tasks += it } }
        ime.idle()
        assertTrue("the index is asked for", tasks.isNotEmpty())
        ime.type("cas")
        ime.idle()
        assertEquals("casa", ime.frame.strip.slots[1])
    }

    @Test
    fun `a word never lands in another field`() {
        val ime = glideHarness()
        ime.slide("hola")
        ime.tap("s")
        ime.newField(ImeHarness.textField())
        ime.idle()
        ime.advance(GlideWait.MAX_WAIT_MS)
        assertEquals("", ime.text)

        ime.type("de ")
        ime.deliver()
        ime.slide("hola")
        ime.tapField(0)
        ime.deliver()
        ime.idle()
        assertEquals("nor where the cursor was moved to", "de ", ime.text)

        // The keys that waited go on at the new place.
        ime.clear()
        ime.type("de casa")
        ime.deliver()
        ime.slide("hola")
        ime.tap("s")
        ime.tapField(2)
        ime.deliver()
        ime.idle()
        assertEquals("des casa", ime.text)
    }

    @Test
    fun `a stroke never goes on in another field`() {
        val ime = glideHarness()
        ime.slide("hol", lift = false)
        assertEquals(1f, ime.view.trailStrength)
        ime.newField(ImeHarness.textField())
        assertEquals("erased with its field", 0f, ime.view.trailStrength)
        ime.slideThrough(listOf(ime.center("l"), ime.center("a")))
        ime.center("a").let { (x, y) -> ime.touch(MotionEvent.ACTION_UP, 0, x, y) }
        ime.idle()
        assertEquals("", ime.text)

        // The same field started again keeps it.
        ime.slide("hol", lift = false)
        val info = ImeHarness.textField()
        ime.service.onStartInput(info, true)
        ime.service.onStartInputView(info, true)
        ime.slideThrough(listOf(ime.center("l"), ime.center("a")))
        ime.center("a").let { (x, y) -> ime.touch(MotionEvent.ACTION_UP, 0, x, y) }
        ime.idle()
        assertEquals("hola", ime.text)
    }

    @Test
    fun `a stroke that waited in vain is erased`() {
        val stroke = Stroke().apply { add(1f, 2f, 3L) }
        val wait = GlideWait({ _, _ -> }, {}) {}
        var written = false
        wait.start()
        wait.then(drop = stroke::clear) { written = true }
        assertEquals(1, stroke.size)
        wait.clear()
        assertEquals(0, stroke.size)
        assertEquals(0f, stroke.x(0))
        wait.arrived()
        assertFalse(written)
    }

    @Test
    fun `a late page change drops the finger`() {
        val ime = glideHarness()
        ime.slide("hola")
        ime.tapLabel("?123")
        val (x, y) = ime.center("m")
        ime.touch(MotionEvent.ACTION_DOWN, 0, x, y)
        assertEquals(Layer.LETTERS, ime.view.layer)
        ime.idle()
        assertEquals("hola", ime.text)
        assertEquals(Layer.SYMBOLS, ime.view.layer)
        ime.touch(MotionEvent.ACTION_UP, 0, x, y)
        ime.idle()
        assertEquals("hola", ime.text)
    }

    @Test
    fun `a restart keeps the word being looked for`() {
        val ime = glideHarness()
        ime.slide("hola")
        ime.tap("s")
        ime.restart()
        assertEquals("", ime.text)
        ime.idle()
        assertEquals("holas", ime.text)

        // After a word, and with the wait's limit still running.
        ime.clear()
        ime.type("de")
        ime.deliver()
        ime.slide("hola")
        ime.restart()
        ime.idle()
        assertEquals("de hola", ime.text)
    }

    @Test
    fun `a restarted flagged field follows the setting`() {
        for (on in listOf(true, false)) {
            val flagged = { field(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS) }
            val ime = glideHarness { prefs.putString(SettingsRepository.KEY_ALWAYS_SUGGESTIONS, "$on") }
            ime.slide("hola")
            ime.restart(flagged())
            ime.idle()
            assertEquals(if (on) "hola" else "", ime.text)
        }
    }

    @Test
    fun `flagged fields follow the setting`() {
        for (on in listOf(true, false)) {
            val ime =
                glideHarness(field(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)) {
                    prefs.putString(SettingsRepository.KEY_ALWAYS_SUGGESTIONS, "true")
                    prefs.putString(SettingsRepository.KEY_GLIDE_TYPING, "$on")
                }
            ime.glide("hola")
            assertEquals(if (on) "hola" else "", ime.text)
        }
    }

    @Test
    fun `the strip ends a stroke`() {
        val ime = glideHarness()
        ime.type("cas")
        ime.idle()
        val slot = ime.frame.strip.slot(1).let { ime.frame.strip.left + it.centerX() to ime.frame.strip.top + it.centerY() }
        assertEquals("casa", ime.frame.strip.slots[1])
        fun tapStrip() {
            ime.touchFrame(MotionEvent.ACTION_DOWN, 1, slot.first, slot.second)
            ime.idle()
            ime.touchFrame(MotionEvent.ACTION_UP, 1, slot.first, slot.second)
            ime.idle()
        }
        ime.slideInFrame("hola")
        tapStrip()
        assertEquals("cas hola", ime.text)
        val end = ime.centerInFrame("a")
        ime.touchFrame(MotionEvent.ACTION_UP, 0, end.first, end.second)
        ime.idle()
        assertEquals("cas hola", ime.text)

        // Delete repeating: it stops, and nothing is taken for what it left.
        ime.clear()
        ime.type("casas")
        ime.idle()
        val delete = ime.view.frame!!.keys[ime.index(Key.Type.DELETE)].plate.let { it.centerX() to it.centerY() + ime.view.top }
        ime.touchFrame(MotionEvent.ACTION_DOWN, 0, delete.first, delete.second)
        ime.advance(ViewConfiguration.getKeyRepeatTimeout() + ViewConfiguration.getKeyRepeatDelay().toLong())
        val left = ime.text
        assertTrue(left, left.isNotEmpty() && left.length < "casas".length)
        tapStrip()
        ime.advance(ViewConfiguration.getKeyRepeatTimeout() * 2L)
        ime.touchFrame(MotionEvent.ACTION_UP, 0, delete.first, delete.second)
        ime.idle()
        assertEquals(left, ime.text)
    }

    /** [slide] through the whole frame; the finger stays down. */
    private fun ImeHarness.slideInFrame(keys: String) {
        val centers = keys.map { centerInFrame(it.toString()) }
        touchFrame(MotionEvent.ACTION_DOWN, 0, centers.first().first, centers.first().second)
        for ((from, to) in centers.zipWithNext()) {
            for (i in 1..STEPS) {
                val part = i.toFloat() / STEPS
                touchFrame(
                    MotionEvent.ACTION_MOVE,
                    0,
                    from.first + (to.first - from.first) * part,
                    from.second + (to.second - from.second) * part
                )
            }
        }
    }

    private companion object {
        const val STEPS = 6
    }
}
