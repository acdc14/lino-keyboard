package io.github.acdc14.lino.gestures

import android.view.MotionEvent
import io.github.acdc14.lino.emoji.EmojiPanelView
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.ime.LongPressDelay
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SpaceSwipeTest {
    @Test
    fun `space swipe moves cursor`() {
        val ime = ImeHarness(cursorGesture = true)
        ime.field("hola")
        ime.drag(Key.Type.SPACE, -ime.steps(1), -ime.steps(2))
        assertEquals("hola", ime.text)
        assertEquals(2, ime.input.selStart)
        assertEquals(2, ime.input.selEnd)
        // And back to the right.
        ime.drag(Key.Type.SPACE, ime.steps(1))
        assertEquals(3, ime.input.selStart)
        assertEquals("hola", ime.text)
    }

    @Test
    fun `cursor step unchanged`() {
        val ime = ImeHarness(cursorGesture = true)
        for ((dp, cursor) in listOf(11f to 4, 12f to 3, 23f to 3, 24f to 2)) {
            ime.field("hola")
            ime.drag(Key.Type.SPACE, -ime.past(dp))
            assertEquals("$dp dp", cursor, ime.input.selStart)
        }
    }

    @Test
    fun `stops at text bounds`() {
        val ime = ImeHarness(cursorGesture = true)
        ime.field("hola", 0)
        ime.drag(Key.Type.SPACE, -ime.steps(1), -ime.steps(3))
        assertEquals(0, ime.input.selStart)
        ime.field("hola")
        ime.drag(Key.Type.SPACE, ime.steps(1), ime.steps(3))
        assertEquals(4, ime.input.selStart)
        // A grapheme of several chars is one step.
        ime.field("a👍🏽")
        ime.drag(Key.Type.SPACE, -ime.steps(1))
        assertEquals(1, ime.input.selStart)
        assertEquals("a👍🏽", ime.text)
    }

    @Test
    fun `small move is a tap`() {
        val ime = ImeHarness(cursorGesture = true)
        ime.field("hola")
        ime.drag(Key.Type.SPACE, -ime.slop / 2)
        assertEquals("hola ", ime.text)
    }

    @Test
    fun `setting off gives swipe to language switch`() {
        val ime = ImeHarness(cursorGesture = false)
        ime.field("hola")
        val before = ime.view.keyboardLayout!!.language
        ime.drag(Key.Type.SPACE, ime.steps(1), ime.steps(2))
        assertEquals(4, ime.input.selStart)
        assertEquals("hola", ime.text)
        assertEquals(ime.service.languages.peek(0), ime.view.keyboardLayout!!.language)
        assertTrue(before != ime.view.keyboardLayout!!.language)
    }

    @Test
    fun `setting changes the swipe, not the row`() {
        val ime = ImeHarness(cursorGesture = true)
        val row = ime.view.frame!!.keys.map { it.key.type to it.hit }
        assertTrue(ime.view.cursorSwipe)
        ime.setting(SettingsRepository.KEY_CURSOR_GESTURE, "false")
        assertTrue(ime.view.languageSwipe)
        assertFalse(ime.view.cursorSwipe)
        assertEquals(row, ime.view.frame!!.keys.map { it.key.type to it.hit })
        ime.setting(SettingsRepository.KEY_CURSOR_GESTURE, "true")
        assertTrue(ime.view.cursorSwipe)
        assertFalse(ime.view.languageSwipe)
    }

    @Test
    fun `swipe longer than the hold opens no picker`() {
        val ime = ImeHarness(cursorGesture = true)
        ime.field("hola")
        ime.drag(Key.Type.SPACE, -ime.steps(1), lift = false)
        ime.advance(LongPressDelay.LONG.ms * 2)
        val space = ime.view.frame!!.keys[ime.index(Key.Type.SPACE)].plate
        ime.touch(MotionEvent.ACTION_MOVE, 0, space.centerX() - ime.steps(2), space.centerY())
        ime.touch(MotionEvent.ACTION_UP, 0, space.centerX() - ime.steps(2), space.centerY())
        assertEquals(0, ime.pickerShown)
        assertEquals(2, ime.input.selStart)
        assertEquals("hola", ime.text)
    }

    @Test
    fun `off with touch exploration`() {
        val ime =
            ImeHarness(cursorGesture = true) {
                touchExploration = { true }
                prefs.putString(SettingsRepository.KEY_DELETE_GESTURE, "true")
            }
        assertFalse(ime.view.cursorSwipe)
        assertFalse(ime.view.deleteSwipe)
        assertFalse(ime.view.languageSwipe)
        ime.field("uno dos")
        ime.drag(Key.Type.SPACE, -ime.steps(2))
        assertEquals("the swipe is a plain press of space", "uno dos ", ime.text)
        ime.drag(Key.Type.DELETE, -ime.steps(2))
        assertTrue("no word selection or deletion", ime.text.startsWith("uno dos"))
        assertEquals(ime.input.selStart, ime.input.selEnd)
    }

    private val ImeHarness.slop: Float get() = android.view.ViewConfiguration.get(view.context).scaledTouchSlop.toFloat()

    @Test
    fun `starts from the typed position`() {
        val ime = ImeHarness(cursorGesture = true)
        ime.field("")
        ime.type("hola")
        ime.deliver(2)
        ime.drag(Key.Type.SPACE, -ime.steps(1), lift = false)
        assertEquals(3, ime.input.selStart)
        // The typing reports arrive between two steps.
        ime.deliver(2)
        val key = ime.view.frame!!.keys[ime.index(Key.Type.SPACE)].plate
        ime.touch(MotionEvent.ACTION_MOVE, 0, key.centerX() - ime.steps(2), key.centerY())
        ime.touch(MotionEvent.ACTION_UP, 0, key.centerX() - ime.steps(2), key.centerY())
        assertEquals(2, ime.input.selStart)
        assertEquals("hola", ime.text)
    }

    @Test
    fun `gestures leave the field alone while searching`() {
        val ime = ImeHarness(cursorGesture = true) { prefs.putString(SettingsRepository.KEY_DELETE_GESTURE, "true") }
        ime.field("uno dos")
        val start = ime.input.selStart
        ime.openEmoji()
        ime.tapPanel(EmojiPanelView.Kind.SEARCH)
        ime.type("gato")
        assertFalse(ime.view.cursorSwipe)
        assertFalse(ime.view.deleteSwipe)
        ime.drag(Key.Type.SPACE, -ime.steps(3))
        ime.drag(Key.Type.DELETE, -ime.steps(2))
        assertEquals("uno dos", ime.text)
        assertEquals(start, ime.input.selStart)
        assertEquals(start, ime.input.selEnd)
        val query = ime.frame.search.query
        assertTrue(query, query.removeSuffix(" ") in listOf("gato", "gat"))
        // Search closed: both gestures work again.
        ime.frame.search.onLetters()
        assertTrue(ime.view.cursorSwipe)
        assertTrue(ime.view.deleteSwipe)
        ime.drag(Key.Type.SPACE, -ime.steps(2))
        assertEquals(start - 2, ime.input.selStart)
    }
}
