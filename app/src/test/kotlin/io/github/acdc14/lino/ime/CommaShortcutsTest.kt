package io.github.acdc14.lino.ime

import android.content.Intent
import android.text.InputType
import android.view.MotionEvent
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.clipboard.ClipboardRig
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.layout.Shortcut
import io.github.acdc14.lino.settings.SettingsActivity
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.suggest.SuggestFixtures
import io.github.acdc14.lino.theme.DockSide
import io.github.acdc14.lino.theme.Icon
import io.github.acdc14.lino.theme.Icons
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** editing/R6: the long-press of the bottom row's comma, or of the key in its place, offers shortcuts, never characters. */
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
    fun `switch language comes first`() {
        for (cursor in listOf(true, false)) {
            val ime = ImeHarness(cursorGesture = cursor)
            ime.input.set("hola")
            val before = ime.view.keyboardLayout!!.language
            val (x, y) = holdComma(ime)
            assertEquals(listOf("Switch language", "Lino Keyboard settings", "One-handed mode"), ime.view.longPress.items)
            lift(ime, x, y)
            assertTrue("cursor=$cursor", ime.view.keyboardLayout!!.language != before)
            assertEquals("hola", ime.text)
            assertNull(started(ime))
        }
    }

    @Test
    fun `settings shortcut opens settings`() {
        val ime = ImeHarness(cursorGesture = true)
        ime.input.set("hola")
        val before = ime.view.keyboardLayout!!.language
        ime.chooseHeld(",", 1)
        val intent = started(ime)
        assertEquals(SettingsActivity::class.java.name, intent?.component?.className)
        assertEquals(ime.service.packageName, intent?.component?.packageName)
        assertTrue(intent!!.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        assertNull("nothing from the field in the intent", intent.extras)
        assertEquals("hola", ime.text)
        assertEquals(before, ime.view.keyboardLayout!!.language)
    }

    @Test
    fun `single language has no switch item`() {
        val single = ImeHarness(languages = listOf("en"))
        assertEquals(listOf("Lino Keyboard settings", "One-handed mode"), single.chooseHeld(","))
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
        assertEquals(listOf("Switch language", "Lino Keyboard settings", "One-handed mode"), ime.view.longPress.items)

        val locked = ImeHarness { keyguardLocked = { true } }
        holdComma(locked)
        assertEquals(listOf("Switch language", "One-handed mode"), locked.view.longPress.items)

        val single = ImeHarness(languages = listOf("en")) { keyguardLocked = { true } }
        holdComma(single)
        assertEquals(listOf("One-handed mode"), single.view.longPress.items)
        assertNull(started(single))
    }

    @Test
    @Config(qualifiers = "land")
    fun `a menu left without items types the comma`() {
        val single = ImeHarness(languages = listOf("en")) { keyguardLocked = { true } }
        val (x, y) = holdComma(single)
        assertFalse("no item left: no popup", single.view.longPress.isOpen)
        lift(single, x, y)
        assertNull(started(single))
        assertEquals("the hold types a comma like a tap", ",", single.text)
    }

    @Test
    fun `same menu on every page and field`() {
        val items = listOf("Switch language", "Lino Keyboard settings", "One-handed mode")
        for (layer in listOf(Layer.SYMBOLS, Layer.SYMBOLS_2)) {
            val ime = ImeHarness()
            ime.view.layer = layer
            ImeHarness.layOut(ime.frame)
            val before = ime.view.keyboardLayout!!.language
            assertEquals("$layer", items, ime.chooseHeld(","))
            assertTrue("$layer", ime.view.keyboardLayout!!.language != before)
            assertEquals("the page stays", layer, ime.view.layer)
            assertEquals("", ime.text)
            ime.tap(",")
            assertEquals(",", ime.text)
        }
        for ((variation, key) in listOf(
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS to "@",
            InputType.TYPE_TEXT_VARIATION_URI to "/"
        )) {
            val ime = ImeHarness(info = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT or variation })
            val before = ime.view.keyboardLayout!!.language
            assertEquals(key, items, ime.chooseHeld(key))
            assertTrue(key, ime.view.keyboardLayout!!.language != before)
            assertEquals("", ime.text)
            ime.tap(key)
            assertEquals(key, ime.text)
        }
    }

    @Test
    fun `switching from the menu ends the pending undo`() {
        val ime =
            SuggestFixtures.harness(language = "en") {
                prefs.putString(LinoInputMethodService.KEY_ENABLED, "en,es")
                prefs.putString(SettingsRepository.KEY_AUTOCORRECT, "true")
            }
        ime.type("teh")
        ime.idle()
        ime.tap(Key.Type.SPACE)
        assertEquals("the ", ime.text)
        val items = ime.chooseHeld(",", 0)
        assertTrue("$items", "Switch language" in items)
        assertEquals("es", ime.view.keyboardLayout!!.language)
        ime.tap(Key.Type.DELETE)
        assertEquals("one character, the correction stays", "the", ime.text)
    }

    @Test
    fun `one-handed item`() {
        val ime = ImeHarness()
        ime.input.set("hola")
        val items = ime.chooseHeld(",", 2)
        assertEquals("One-handed mode", items.last())
        assertEquals(DockSide.RIGHT, ime.frame.dock)
        assertEquals(Icon.ONE_HANDED, Icons.shortcut(Shortcut.ONE_HANDED))
        ime.chooseHeld(",", 2)
        assertNull(ime.frame.dock)
        assertEquals("hola", ime.text)
        assertNull(started(ime))
    }

    @Test
    fun `clipboard item`() {
        val all = listOf("Switch language", "Lino Keyboard settings", "One-handed mode", "Clipboard")
        fun rig(on: Boolean = true, info: EditorInfo = ImeHarness.textField(), locked: Boolean = false) = ClipboardRig(info, on) {
            keyguardLocked = { locked }
            prefs.putString(LinoInputMethodService.KEY_ENABLED, "es,en")
        }

        fun items(rig: ClipboardRig): List<String> {
            holdComma(rig.ime)
            return rig.ime.view.longPress.items.toList()
        }
        for (layer in Layer.entries) {
            val rig = rig()
            rig.copy("uno")
            rig.ime.input.set("hola")
            rig.ime.view.layer = layer
            ImeHarness.layOut(rig.ime.frame)
            assertEquals("$layer", all, items(rig))
            val popup = rig.ime.view.longPress
            // One row of four cells, 48 dp each.
            assertEquals(1, all.indices.map { popup.cell(it).top }.distinct().size)
            assertTrue(all.indices.all { popup.cell(it).width() >= 48 * rig.ime.view.resources.displayMetrics.density - 0.5f })
            val last = popup.cell(3)
            rig.ime.touch(MotionEvent.ACTION_MOVE, 0, last.centerX(), last.centerY())
            lift(rig.ime, last.centerX(), last.centerY())
            assertEquals(ImeFrame.Mode.CLIPBOARD, rig.ime.frame.mode)
            assertEquals("hola", rig.ime.text)
        }
        assertEquals(Icon.CLIPBOARD, Icons.shortcut(Shortcut.CLIPBOARD))
        assertFalse("off", "Clipboard" in items(rig(on = false)))
        assertFalse("locked", "Clipboard" in items(rig(locked = true)))
        for (variation in listOf(
            InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
        )) {
            val password = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT or variation }
            assertFalse("password $variation", "Clipboard" in items(rig(info = password)))
        }
        // Private typing keeps nothing, but can use what is there.
        val private = ImeHarness.textField().apply { imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING }
        assertTrue("Clipboard" in items(rig(info = private)))
    }

    @Test
    @Config(qualifiers = "land")
    fun `no one-handed item in landscape`() {
        assertEquals(listOf("Switch language", "Lino Keyboard settings"), ImeHarness().chooseHeld(","))
    }
}
