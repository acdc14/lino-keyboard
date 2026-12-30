package io.github.acdc14.lino.panel

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import io.github.acdc14.lino.R
import io.github.acdc14.lino.clipboard.ClipboardPanelView
import io.github.acdc14.lino.clipboard.ClipboardRig
import io.github.acdc14.lino.emoji.EmojiGroup
import io.github.acdc14.lino.emoji.EmojiPanelView
import io.github.acdc14.lino.ime.ImeFrame
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.ime.LongPressDelay
import io.github.acdc14.lino.ime.OneHandedMode
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.theme.ColorRole
import io.github.acdc14.lino.theme.DockSide
import io.github.acdc14.lino.theme.PaintSet
import io.github.acdc14.lino.theme.SideMargin
import io.github.acdc14.lino.theme.ThemeFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** emoji/R9: the clear button both panels share. */
@RunWith(RobolectricTestRunner::class)
class ClearButtonTest {
    /** A panel with a list to clear, open. */
    private abstract class Open(val ime: ImeHarness, val view: PanelView) {
        abstract val listed: Int
        abstract fun open()

        val button get() = view.targets().first { it.clears }.bounds
        val hint get() = view.clearLines.joinToString(" ") == view.resources.getString(R.string.EMOJI_CLEAR_HINT)

        fun close() {
            val letters = view.lettersBounds()
            ime.tapIn(view, letters.centerX(), letters.centerY())
        }

        fun touch(action: Int, x: Float = button.centerX(), y: Float = button.centerY()) {
            ime.touch(action, 0, x, y, view)
            view.targets()
        }

        fun tap() {
            touch(MotionEvent.ACTION_DOWN)
            touch(MotionEvent.ACTION_UP)
        }
    }

    private fun emoji(vararg settings: Pair<String, String>): Open {
        val ime = ImeHarness()
        settings.forEach { (key, value) -> ime.setting(key, value) }
        ime.service.recents.clear()
        ime.service.recents.settle()
        listOf("🐱", "😀").forEach(ime.service.recents::add)
        return object : Open(ime, ime.frame.panel) {
            override val listed get() = ime.service.recents.items.size

            override fun open() {
                ime.openEmoji()
                ime.frame.panel.showTab(EmojiGroup.RECENTS)
            }
        }.also { it.open() }
    }

    private fun clipboard(vararg settings: Pair<String, String>): Open {
        val rig = ClipboardRig()
        settings.forEach { (key, value) -> rig.ime.setting(key, value) }
        rig.history.erase()
        rig.copy("uno", "dos")
        return object : Open(rig.ime, rig.ime.frame.clipboard) {
            override val listed get() = rig.texts.size

            override fun open() = rig.openPanel()
        }.also { it.open() }
    }

    private fun each(vararg settings: Pair<String, String>, test: (String, Open) -> Unit) {
        test("emoji", emoji(*settings))
        test("clipboard", clipboard(*settings))
    }

    @Test
    fun `clear follows the long-press delay`() {
        for (delay in LongPressDelay.entries) {
            each(SettingsRepository.KEY_LONG_PRESS to delay.name.lowercase()) { name, panel ->
                val where = "$name $delay"
                panel.touch(MotionEvent.ACTION_DOWN)
                panel.ime.advance(delay.ms - 1)
                assertEquals(where, 2, panel.listed)
                panel.touch(MotionEvent.ACTION_UP)
                panel.ime.advance(delay.ms)
                assertEquals(where, 2, panel.listed)

                panel.touch(MotionEvent.ACTION_DOWN)
                panel.ime.advance(delay.ms)
                assertEquals("$where, finger down", 0, panel.listed)
                assertTrue(where, panel.view.canUndo)
                panel.touch(MotionEvent.ACTION_UP)
                assertEquals("$where, lifted", 0, panel.listed)
                assertTrue(where, panel.view.canUndo)
                panel.tap()
                assertEquals("$where, undone", 2, panel.listed)
            }
        }
    }

    @Test
    fun `leaving the button cancels the clear`() {
        val leave =
            mapOf<String, (Open) -> Unit>(
                "slid off" to {
                    it.touch(MotionEvent.ACTION_MOVE, x = it.button.right + 1)
                    it.ime.advance(HELD)
                    it.touch(MotionEvent.ACTION_UP, x = it.button.right + 1)
                },
                "came back" to {
                    it.touch(MotionEvent.ACTION_MOVE, y = it.button.top - 1)
                    it.touch(MotionEvent.ACTION_MOVE)
                    it.ime.advance(HELD)
                    it.touch(MotionEvent.ACTION_UP)
                },
                "cancelled" to { it.touch(MotionEvent.ACTION_CANCEL) },
                "another finger stays" to {
                    it.ime.touch(MotionEvent.ACTION_DOWN, 1, it.button.centerX(), it.button.top - 10, it.view)
                    it.ime.touch(MotionEvent.ACTION_UP, 0, it.button.centerX(), it.button.centerY(), it.view)
                    it.ime.advance(HELD)
                    it.ime.touch(MotionEvent.ACTION_UP, 1, it.button.centerX(), it.button.top - 10, it.view)
                },
                "keyboard hidden" to { it.ime.service.onFinishInputView(false) },
                "view replaced" to {
                    it.ime.service.onCreateInputView()
                    it.ime.service.onFinishInputView(false)
                    it.view.visibility = View.GONE
                }
            )
        for ((how, act) in leave) {
            each { name, panel ->
                panel.touch(MotionEvent.ACTION_DOWN)
                panel.ime.advance(LongPressDelay.NORMAL.ms / 2)
                act(panel)
                panel.ime.advance(HELD)
                assertEquals("$name $how", 2, panel.listed)
                assertFalse("$name $how", panel.view.canUndo)
                assertFalse("$name $how", panel.view.clearHint)
            }
        }
    }

    @Test
    fun `hold hint goes away`() = each { name, panel ->
        assertFalse(name, panel.hint)
        panel.tap()
        assertTrue(name, panel.hint)
        panel.ime.advance(PanelView.HINT_MS - 1)
        assertTrue(name, panel.hint)
        // Another tap starts the time again.
        panel.tap()
        panel.ime.advance(PanelView.HINT_MS - 1)
        panel.view.targets()
        assertTrue(name, panel.hint)
        panel.ime.advance(1)
        panel.view.targets()
        assertFalse(name, panel.hint)

        panel.tap()
        panel.close()
        panel.open()
        panel.view.targets()
        assertFalse("$name reopened", panel.hint)

        (panel.view as? EmojiPanelView)?.let {
            panel.tap()
            it.showTab(EmojiGroup.FOOD_DRINK)
            it.showTab(EmojiGroup.RECENTS)
            it.targets()
            assertFalse("$name tab changed", panel.hint)
        }

        panel.tap()
        assertTrue(name, panel.hint)
        panel.touch(MotionEvent.ACTION_DOWN)
        panel.ime.advance(HELD)
        panel.touch(MotionEvent.ACTION_UP)
        assertEquals("$name held on the hint", 0, panel.listed)
        assertTrue(name, panel.view.canUndo)
    }

    @Test
    @Config(qualifiers = "w360dp-xxhdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `button fits its text away from delete`() {
        val margins = SideMargin.entries.map { SettingsRepository.KEY_SIDE_MARGIN to it.name.lowercase() }
        val sides = DockSide.entries.map { OneHandedMode.KEY_SIDE to it.name.lowercase() }
        val places =
            margins.map { arrayOf(it, OneHandedMode.KEY_ON to OneHandedMode.OFF) } +
                sides.map { arrayOf(it, OneHandedMode.KEY_ON to OneHandedMode.ON) }
        for (language in listOf("en", "es")) {
            for (fontScale in listOf(1f, 2f)) {
                for (place in places) {
                    RuntimeEnvironment.setQualifiers(language)
                    RuntimeEnvironment.setFontScale(fontScale)
                    each(*place) { name, panel ->
                        val where = "$name $language $fontScale ${place.toList()}"
                        checkButton("$where clear", panel, R.string.EMOJI_CLEAR)
                        panel.tap()
                        checkButton("$where hint", panel, R.string.EMOJI_CLEAR_HINT)
                        panel.touch(MotionEvent.ACTION_DOWN)
                        panel.ime.advance(HELD)
                        panel.touch(MotionEvent.ACTION_UP)
                        checkButton("$where undo", panel, R.string.EMOJI_UNDO)
                    }
                }
            }
        }
    }

    @Test
    @Config(qualifiers = "w360dp-xxhdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `the button takes the accent to confirm`() = each { name, panel ->
        val colors = panel.view.theme!!.colors
        val rest = panel.fill()
        assertNotEquals(name, colors[ColorRole.ACCENT], rest)
        panel.touch(MotionEvent.ACTION_DOWN)
        assertEquals("$name held", colors[ColorRole.ACCENT_PRESSED], panel.fill())
        panel.touch(MotionEvent.ACTION_UP)
        assertEquals("$name hint", colors[ColorRole.ACCENT], panel.fill())
        panel.touch(MotionEvent.ACTION_DOWN)
        assertEquals("$name hint held", colors[ColorRole.ACCENT_PRESSED], panel.fill())
        panel.ime.advance(HELD)
        panel.view.targets()
        assertEquals("$name undo, finger down", rest, panel.fill())
        panel.touch(MotionEvent.ACTION_UP)
        panel.touch(MotionEvent.ACTION_DOWN)
        assertEquals("$name undo pressed", colors[ColorRole.KEY_PRESSED], panel.fill())
        panel.touch(MotionEvent.ACTION_UP)
        assertEquals("$name undone", rest, panel.fill())
    }

    /** The color between the button's edge and its text. */
    private fun Open.fill(): Int {
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        return bitmap.getPixel((button.left + 3 * view.density).toInt(), button.centerY().toInt())
    }

    private fun checkButton(where: String, panel: Open, text: Int) {
        val view = panel.view
        val density = view.density
        val button = RectF(panel.button)
        val lines = view.clearLines
        assertEquals(where, view.resources.getString(text), lines.joinToString(" "))
        assertTrue("$where $lines", lines.size == 1 || (text == R.string.EMOJI_CLEAR_HINT && lines.size == 2))
        val paints = PaintSet(ThemeFixtures.theme("lino", dark = false), density, view.resources.configuration.fontScale)
        val paint = if (text == R.string.EMOJI_CLEAR_HINT) paints.keyLabelSmall else paints.stripText
        val scale = view.clearTextScale
        if (view.resources.configuration.fontScale == 1f) assertEquals(where, 1f, scale)
        assertTrue("$where: text at $scale", scale >= SMALLEST)
        val width = lines.maxOf(paint::measureText) * scale
        // Off the fill's edges: 4 dp at each side; above and below, 2 dp and the 4 dp to the button's own edge.
        assertTrue("$where: $width in ${button.width()}", width <= button.width() - 8 * density + ROUNDING)
        assertTrue("$where: too tall", paint.fontSpacing * scale * lines.size <= button.height() - 12 * density + ROUNDING)
        assertTrue(where, button.width() >= 48 * density - ROUNDING && button.height() >= 48 * density - ROUNDING)
        assertTrue("$where: too wide", button.width() <= maxOf(width + 16 * density, 48 * density) + ROUNDING)
        val delete = view.deleteBounds()
        assertTrue("$where: ${button.right} by ${delete.left}", button.right <= delete.left - 8 * density + ROUNDING)
        val before = panel.listed
        val hint = view.clearHint
        panel.ime.holdIn(view, (button.right + delete.left) / 2, button.centerY(), HELD)
        assertEquals("$where: the gap", before, panel.listed)
        assertEquals("$where: the gap", hint, view.clearHint)
    }

    @Test
    fun `a restart keeps undo and the hold`() {
        each { name, panel ->
            panel.touch(MotionEvent.ACTION_DOWN)
            panel.ime.advance(LongPressDelay.NORMAL.ms - 1)
            panel.ime.restart()
            assertEquals(name, 2, panel.listed)
            panel.ime.advance(1)
            assertEquals("$name, the hold goes on", 0, panel.listed)
            panel.touch(MotionEvent.ACTION_UP)
            panel.ime.restart()
            assertTrue("$name, undo offered", panel.view.canUndo)
            panel.tap()
            assertEquals("$name, undone", 2, panel.listed)
        }
        val rig = ClipboardRig()
        rig.history.erase()
        rig.copy("uno", "dos")
        rig.openPanel()
        rig.tap(ClipboardPanelView.Kind.REMOVE, "uno")
        assertEquals(listOf("dos"), rig.texts)
        rig.ime.restart()
        assertEquals(ImeFrame.Mode.CLIPBOARD, rig.ime.frame.mode)
        assertEquals(listOf("dos"), rig.ime.frame.clipboard.items.map { it.text })
        rig.ime.frame.clipboard.onUndo()
        assertEquals(listOf("dos", "uno"), rig.texts)
    }

    private companion object {
        const val HELD = 501L
        const val ROUNDING = 0.5f

        /** The large font grows text up to 1.3 times: never under its normal size. */
        const val SMALLEST = 1 / 1.3f
    }
}
