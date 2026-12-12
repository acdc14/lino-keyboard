package io.github.acdc14.lino.ime

import android.graphics.RectF
import android.text.InputType
import android.view.MotionEvent
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.theme.KeyboardPainter
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PopupTest {
    @Test
    fun `popup shows while pressed`() {
        val ime = ImeHarness()
        val q = ime.index("q")
        val (x, y) = ime.center("q")
        ime.touch(MotionEvent.ACTION_DOWN, 0, x, y)
        assertTrue(ime.view.isPopupShown(q))
        ime.touch(MotionEvent.ACTION_UP, 0, x, y)
        assertFalse(ime.view.isPopupShown(q))
    }

    @Test
    fun `no popup on space or function keys`() {
        val ime = ImeHarness()
        for (type in listOf(Key.Type.SPACE, Key.Type.SHIFT, Key.Type.DELETE, Key.Type.ENTER)) {
            val i = ime.index(type)
            val plate = ime.view.frame!!.keys[i].plate
            ime.touch(MotionEvent.ACTION_DOWN, 0, plate.centerX(), plate.centerY())
            assertFalse(type.name, ime.view.isPopupShown(i))
            ime.touch(MotionEvent.ACTION_CANCEL, 0, plate.centerX(), plate.centerY())
        }
    }

    @Test
    fun `top row popup fits above the keys and takes no touches`() {
        val ime = ImeHarness()
        val plate = ime.view.frame!!.keys[ime.index("q")].plate
        // The popup strip is inside the view, above the keys…
        assertTrue(plate.top - ime.view.keyboardTop >= 0f)
        assertTrue(ime.view.keyboardTop > 0)
        // …and a touch there is not a key.
        assertTrue(ime.view.frame!!.keyAt(plate.centerX(), ime.view.keyboardTop - 1f) < 0)
        // Every top-row popup, the edge keys included, is fully inside the view.
        val painter = KeyboardPainter(ime.view.resources.displayMetrics.density)
        val popup = RectF()
        val width = ime.view.width.toFloat()
        for (key in ime.view.frame!!.keys.filter { it.key.type == Key.Type.CHARACTER }) {
            painter.pressPopupBounds(key.plate, width, popup)
            assertTrue("${key.key.output}: $popup", popup.left > 0f && popup.right < width && popup.top >= 0f)
        }
    }

    @Test
    fun `no popup in password fields even with setting on`() {
        val variations =
            listOf(
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
                InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            )
        for (type in variations) {
            val info = EditorInfo().apply { inputType = type }
            val ime = ImeHarness(info)
            ime.setting(SettingsRepository.KEY_POPUP, "true", info)
            val key = if (type and InputType.TYPE_MASK_CLASS == InputType.TYPE_CLASS_NUMBER) "1" else "a"
            val i = ime.index(key)
            val (x, y) = ime.center(key)
            ime.touch(MotionEvent.ACTION_DOWN, 0, x, y)
            assertFalse("$type", ime.view.isPopupShown(i))
            ime.touch(MotionEvent.ACTION_UP, 0, x, y)
        }
    }

    @Test
    fun `popup returns after leaving password field`() {
        val password = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD }
        val ime = ImeHarness(password)
        ime.setting(SettingsRepository.KEY_POPUP, "true", password)
        ime.setting(SettingsRepository.KEY_POPUP, "true", ImeHarness.textField())
        val (x, y) = ime.center("a")
        ime.touch(MotionEvent.ACTION_DOWN, 0, x, y)
        assertTrue(ime.view.isPopupShown(ime.index("a")))
        ime.touch(MotionEvent.ACTION_UP, 0, x, y)
    }
}
