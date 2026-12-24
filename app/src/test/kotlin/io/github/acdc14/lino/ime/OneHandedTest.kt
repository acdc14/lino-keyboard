package io.github.acdc14.lino.ime

import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import io.github.acdc14.lino.ime.SideStripView.Button
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.suggest.SuggestFixtures
import io.github.acdc14.lino.theme.DockSide
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** typing/R19: the keyboard docked to a side, and the buttons beside it. */
@RunWith(RobolectricTestRunner::class)
class OneHandedTest {
    private fun ImeHarness.docked(): DockSide? {
        val insets = view.frame!!.insets
        return when {
            insets.left > insets.right -> DockSide.RIGHT
            insets.right > insets.left -> DockSide.LEFT
            else -> null
        }
    }

    private fun ImeHarness.keys() = view.frame!!.keys.map { RectF(it.hit) to RectF(it.plate) }

    @Test
    fun `buttons change side and size`() {
        val ime = SuggestFixtures.harness()
        val full = ime.keys()
        ime.oneHanded(DockSide.RIGHT)
        ime.type("hol")
        ime.idle()
        assertEquals(DockSide.RIGHT, ime.docked())
        ime.tapSide(Button.CHANGE_SIDE)
        assertEquals(DockSide.LEFT, ime.docked())
        assertEquals("hol", ime.service.word.word)
        ime.tapSide(Button.FULL_SIZE)
        assertNull(ime.docked())
        assertEquals(full, ime.keys())
        assertEquals("hol", ime.service.word.word)
        assertEquals("hol", ime.text)
        ime.type("a")
        assertEquals("hola", ime.text)

        // The page and the panel stay open.
        ime.oneHanded(DockSide.LEFT)
        ime.tapLabel("?123")
        ime.idle()
        ime.tapSide(Button.CHANGE_SIDE)
        assertEquals(Layer.SYMBOLS, ime.view.layer)
        ime.tapSide(Button.FULL_SIZE)
        assertEquals(Layer.SYMBOLS, ime.view.layer)
        ime.oneHanded(DockSide.LEFT)
        ime.openEmoji()
        ime.tapSide(Button.CHANGE_SIDE)
        assertEquals(ImeFrame.Mode.PANEL, ime.frame.mode)
        assertTrue(ime.frame.panel.insets.left > 0f)
        ime.tapSide(Button.FULL_SIZE)
        assertEquals(ImeFrame.Mode.PANEL, ime.frame.mode)
        assertEquals(0f, ime.frame.panel.insets.left)
    }

    @Test
    fun `a press that leaves its button does nothing`() {
        val ime = ImeHarness()
        ime.oneHanded(DockSide.RIGHT)
        val (x, y) = ime.sideButton(Button.FULL_SIZE)
        val (cx, cy) = ime.sideButton(Button.CHANGE_SIDE)
        ime.touchFrame(MotionEvent.ACTION_DOWN, 0, x, y)
        ime.touchFrame(MotionEvent.ACTION_MOVE, 0, cx, cy)
        ime.touchFrame(MotionEvent.ACTION_UP, 0, cx, cy)
        assertEquals(DockSide.RIGHT, ime.frame.dock)
    }

    @Test
    fun `changing with a finger down`() {
        for (button in Button.entries) {
            val ime = ImeHarness(cursorGesture = true)
            ime.oneHanded(DockSide.RIGHT)
            val (hx, hy) = ime.centerInFrame("h")
            val (bx, by) = ime.sideButton(button)
            ime.touchFrame(MotionEvent.ACTION_DOWN, 0, hx, hy)
            ime.touchFrame(MotionEvent.ACTION_DOWN, 1, bx, by)
            assertEquals("$button: committed before the change", "h", ime.text)
            assertEquals(DockSide.RIGHT, ime.frame.dock)
            ime.touchFrame(MotionEvent.ACTION_UP, 1, bx, by)
            ime.idle()
            assertEquals(if (button == Button.CHANGE_SIDE) DockSide.LEFT else null, ime.docked())
            ime.touchFrame(MotionEvent.ACTION_UP, 0, hx, hy)
            assertEquals("$button: nothing after it", "h", ime.text)

            // A cursor gesture under way ends: moving on does nothing.
            ime.oneHanded(DockSide.RIGHT)
            ime.appSets("hola")
            ime.deliver()
            val space = ime.view.frame!!.keys[ime.index(Key.Type.SPACE)].plate
            val sy = space.centerY() + ime.view.top
            val step = 40f * ime.view.resources.displayMetrics.density
            ime.touchFrame(MotionEvent.ACTION_DOWN, 0, space.centerX(), sy)
            ime.touchFrame(MotionEvent.ACTION_MOVE, 0, space.centerX() - step, sy)
            val cursor = ime.input.selStart
            assertTrue("$button $cursor", cursor < 4)
            val (x, y) = ime.sideButton(button)
            ime.touchFrame(MotionEvent.ACTION_DOWN, 1, x, y)
            ime.touchFrame(MotionEvent.ACTION_UP, 1, x, y)
            ime.idle()
            ime.touchFrame(MotionEvent.ACTION_MOVE, 0, space.centerX() - step * 2, sy)
            ime.touchFrame(MotionEvent.ACTION_UP, 0, space.centerX() - step * 2, sy)
            assertEquals("$button", cursor, ime.input.selStart)
            assertEquals("$button", "hola", ime.text)
        }
    }

    @Test
    fun `a delete gesture ends without deleting`() {
        val ime = ImeHarness()
        ime.service.prefs.putString(SettingsRepository.KEY_DELETE_GESTURE, "true")
        ime.oneHanded(DockSide.RIGHT)
        ime.appSets("hola mundo")
        ime.deliver()
        val delete = ime.view.frame!!.keys[ime.index(Key.Type.DELETE)].plate
        val y = delete.centerY() + ime.view.top
        val x = delete.centerX() - 40f * ime.view.resources.displayMetrics.density
        ime.touchFrame(MotionEvent.ACTION_DOWN, 0, delete.centerX(), y)
        ime.touchFrame(MotionEvent.ACTION_MOVE, 0, x, y)
        assertTrue("words selected", ime.input.selStart < ime.input.selEnd)
        val (bx, by) = ime.sideButton(Button.CHANGE_SIDE)
        ime.touchFrame(MotionEvent.ACTION_DOWN, 1, bx, by)
        ime.touchFrame(MotionEvent.ACTION_UP, 1, bx, by)
        ime.touchFrame(MotionEvent.ACTION_UP, 0, x, y)
        assertEquals("hola mundo", ime.text)
        assertEquals(ime.input.selEnd, ime.input.selStart)
    }

    @Test
    fun `state survives restart`() {
        val first = ImeHarness()
        first.chooseHeld(",", 2)
        assertEquals("the first time, on the right", DockSide.RIGHT, first.docked())
        first.tapSide(Button.CHANGE_SIDE)
        val second = ImeHarness { SettingsRepository.KEY_HEIGHT.let { prefs.putString(it, "high") } }
        assertEquals(DockSide.LEFT, second.docked())
        // Off and on again: the last side used.
        second.tapSide(Button.FULL_SIZE)
        assertNull(ImeHarness().docked())
        second.chooseHeld(",", 2)
        assertEquals(DockSide.LEFT, second.docked())

        second.service.prefs.putString(OneHandedMode.KEY_SIDE, "garbage")
        second.setting(OneHandedMode.KEY_ON, "garbage")
        assertNull(second.docked())
        assertEquals("high", second.service.prefs.string(SettingsRepository.KEY_HEIGHT))
        second.chooseHeld(",", 2)
        assertEquals(DockSide.RIGHT, second.docked())
    }

    @Test
    fun `full width in landscape and narrow windows`() {
        RuntimeEnvironment.setQualifiers("land")
        val off = ImeHarness().keys()
        val land = ImeHarness()
        land.oneHanded(DockSide.LEFT)
        assertEquals(off, land.keys())
        assertEquals(View.GONE, land.frame.sideStrip.visibility)
        RuntimeEnvironment.setQualifiers("port")
        val ime = ImeHarness()
        assertEquals("kept for portrait", DockSide.LEFT, ime.docked())

        val width = (NARROW_DP * ime.view.resources.displayMetrics.density).toInt()
        ime.frame.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        ime.frame.layout(0, 0, ime.frame.measuredWidth, ime.frame.measuredHeight)
        assertNull(ime.docked())
        assertEquals(0, ime.frame.sideStrip.width)
        assertFalse(ime.frame.fitsOneHanded)
        assertEquals(DockSide.LEFT, ime.frame.dock)
    }

    private companion object {
        const val NARROW_DP = 340
    }
}
