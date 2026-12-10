package io.github.acdc14.lino.ime

import android.graphics.RectF
import android.view.MotionEvent
import io.github.acdc14.lino.layout.Key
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
}
