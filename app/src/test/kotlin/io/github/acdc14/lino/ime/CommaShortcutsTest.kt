package io.github.acdc14.lino.ime

import android.content.Intent
import android.text.InputType
import android.view.MotionEvent
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.settings.SettingsActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** editing/R6: the letters comma's long-press offers shortcuts, never characters. */
@RunWith(RobolectricTestRunner::class)
class CommaShortcutsTest {
    private val delay = LongPressDelay.NORMAL.ms

    private fun holdComma(ime: ImeHarness): Pair<Float, Float> {
        val (x, y) = ime.center(",")
        ime.touch(MotionEvent.ACTION_DOWN, 0, x, y)
        ime.advance(delay)
        return x to y
    }

    private fun lift(ime: ImeHarness, x: Float, y: Float) = ime.touch(MotionEvent.ACTION_UP, 0, x, y)

    private fun started(ime: ImeHarness): Intent? = shadowOf(ime.service).nextStartedActivity

    @Test
    fun `settings shortcut opens settings`() {
        // Cursor gesture on: the globe shows, so only settings is offered.
        val ime = ImeHarness(cursorGesture = true)
        ime.input.set("hola")
        val (x, y) = holdComma(ime)
        assertEquals(listOf("Lino Keyboard settings"), ime.view.longPress.items)
        lift(ime, x, y)
        val intent = started(ime)
        assertEquals(SettingsActivity::class.java.name, intent?.component?.className)
        assertEquals(ime.service.packageName, intent?.component?.packageName)
        assertTrue(intent!!.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        assertNull("nothing from the field in the intent", intent.extras)
        assertEquals("hola", ime.text)
    }

    @Test
    fun `language shortcut only when globe hidden`() {
        // Language swipe on (both languages, cursor gesture off): the globe is hidden.
        val ime = ImeHarness()
        assertFalse(ime.view.globeVisible)
        val before = ime.view.keyboardLayout!!.language
        holdComma(ime)
        assertEquals(listOf("Lino Keyboard settings", "Switch language"), ime.view.longPress.items)
        val cell = ime.view.longPress.cell(1)
        ime.touch(MotionEvent.ACTION_MOVE, 0, cell.centerX(), cell.centerY())
        lift(ime, cell.centerX(), cell.centerY())
        assertTrue(ime.view.keyboardLayout!!.language != before)
        assertNull(started(ime))
        assertEquals("", ime.text)

        // One language: no language item.
        val single = ImeHarness(languages = listOf("en"))
        holdComma(single)
        assertEquals(listOf("Lino Keyboard settings"), single.view.longPress.items)
    }

    @Test
    fun `comma tap and cancel unchanged`() {
        val ime = ImeHarness()
        holdComma(ime)
        assertTrue(ime.view.longPress.isOpen)
        // Lift outside the popup: nothing runs.
        lift(ime, ime.view.width - 1f, ime.view.height - 1f)
        assertFalse(ime.view.longPress.isOpen)
        assertNull(started(ime))
        assertEquals("", ime.text)
        ime.tap(",")
        assertEquals(",", ime.text)
    }

    @Test
    fun `settings shortcut hidden while locked`() {
        val password = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD }
        val ime = ImeHarness(info = password, cursorGesture = true)
        holdComma(ime)
        assertEquals(listOf("Lino Keyboard settings"), ime.view.longPress.items)

        var locked = true
        val lockedIme = ImeHarness(cursorGesture = true) { keyguardLocked = { locked } }
        val (x, y) = holdComma(lockedIme)
        assertFalse("no item left: no popup", lockedIme.view.longPress.isOpen)
        lift(lockedIme, x, y)
        assertNull(started(lockedIme))
        assertEquals("the hold types a comma like a tap", ",", lockedIme.text)

        // Language swipe on while locked: the language item stays.
        val swipe = ImeHarness { keyguardLocked = { locked } }
        holdComma(swipe)
        assertEquals(listOf("Switch language"), swipe.view.longPress.items)
        locked = false
    }

    @Test
    fun `shortcuts only on the letters comma`() {
        val ime = ImeHarness()
        ime.view.layer = Layer.SYMBOLS
        ImeHarness.layOut(ime.frame)
        holdComma(ime)
        assertFalse(ime.view.longPress.isOpen)

        for (variation in listOf(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, InputType.TYPE_TEXT_VARIATION_URI)) {
            val field = ImeHarness(info = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT or variation })
            // The letters page has no other "@" or "/" key.
            val replaced = field.view.frame!!.keys.first { it.key.output == "@" || it.key.output == "/" }
            assertTrue(replaced.key.shortcuts.isEmpty())
            assertTrue(replaced.key.longPress.isEmpty())
        }
    }
}
