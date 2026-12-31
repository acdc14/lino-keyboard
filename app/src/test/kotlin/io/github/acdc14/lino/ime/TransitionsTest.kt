package io.github.acdc14.lino.ime

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RectF
import android.inputmethodservice.InputMethodService
import android.text.InputType
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.clipboard.ClipboardPanelView
import io.github.acdc14.lino.clipboard.ClipboardRig
import io.github.acdc14.lino.emoji.EmojiGroup
import io.github.acdc14.lino.emoji.EmojiPanelView
import io.github.acdc14.lino.emoji.EmojiRecents
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.theme.DockSide
import io.github.acdc14.lino.theme.KeyboardPainter
import io.github.acdc14.lino.theme.MotionTokens
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import org.robolectric.util.ReflectionHelpers

/** theme/R7: popups and panels fade as they leave, and nothing waits for it. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TransitionsTest {
    private val half = MotionTokens.SHORT_MS / 2

    private fun rig(scale: Float = 1f): ClipboardRig {
        ImeHarness.animations(scale)
        // What an earlier keyboard of the test used isn't recent for this one.
        val rig = ClipboardRig { prefs.putString(EmojiRecents.KEY, "") }
        rig.copy("uno", "dos")
        // Back only counts while the keyboard is on screen.
        ReflectionHelpers.setField(InputMethodService::class.java, rig.ime.service, "mDecorViewVisible", true)
        return rig
    }

    /** The next frame, as the user sees it. */
    private fun ImeHarness.shot(): Bitmap {
        ImeHarness.layOut(frame)
        return Bitmap.createBitmap(frame.width, frame.height, Bitmap.Config.ARGB_8888).also { frame.draw(Canvas(it)) }
    }

    private fun assertSame(message: String, expected: Bitmap, actual: Bitmap) = assertTrue(message, expected.sameAs(actual))

    private fun assertOther(message: String, expected: Bitmap, actual: Bitmap) = assertFalse(message, expected.sameAs(actual))

    private val ImeHarness.fading get() = view.popupLeaving || frame.swapping

    private fun ImeHarness.finger(action: Int, output: String, pointer: Int) = center(output).let { (x, y) -> touch(action, pointer, x, y) }

    private fun ImeHarness.down(output: String, pointer: Int = 0) = finger(MotionEvent.ACTION_DOWN, output, pointer)

    private fun ImeHarness.up(output: String, pointer: Int = 0) = finger(MotionEvent.ACTION_UP, output, pointer)

    private fun distance(a: Int, b: Int) = maxOf(
        abs(Color.red(a) - Color.red(b)),
        abs(Color.green(a) - Color.green(b)),
        abs(Color.blue(a) - Color.blue(b))
    )

    /** Every pixel of [mid] lies between the ones of [from] and [to], and some are neither. */
    private fun assertBlend(message: String, from: Bitmap, to: Bitmap, mid: Bitmap) {
        var mixed = 0
        for (y in 0 until mid.height step 3) {
            for (x in 0 until mid.width step 3) {
                val a = from.getPixel(x, y)
                val b = to.getPixel(x, y)
                val m = mid.getPixel(x, y)
                val between = distance(a, m) <= distance(a, b) + ROUNDING && distance(b, m) <= distance(a, b) + ROUNDING
                assertTrue("$message at $x,$y: ${listOf(a, m, b).map(Integer::toHexString)}", between)
                if (distance(a, m) > ROUNDING && distance(b, m) > ROUNDING) mixed++
            }
        }
        assertTrue("$message: nothing fades", mixed > 0)
    }

    /** The part of the frame [area], in the keyboard view, covers. */
    private fun ImeHarness.crop(shot: Bitmap, area: RectF): Bitmap =
        Bitmap.createBitmap(shot, area.left.toInt(), view.top + area.top.toInt(), area.width().toInt(), area.height().toInt())

    private fun ImeHarness.popupOf(output: String): RectF {
        val key = view.frame!!.keys[index(output)]
        val out = RectF()
        KeyboardPainter(view.resources.displayMetrics.density).pressPopupBounds(key.plate, key.hit, view.width.toFloat(), out)
        // Above its key, which looks pressed only until the lift.
        out.bottom = key.plate.top
        return out
    }

    /** The key's own popup, or the long-press one with its second item chosen, held and then lifted. */
    private fun assertPopupFades(output: String, held: Boolean) {
        fun lifted(ime: ImeHarness): Bitmap {
            val (x, y) = ime.center(output)
            ime.touch(MotionEvent.ACTION_DOWN, 0, x, y)
            var toX = x
            var toY = y
            if (held) {
                ime.advance(ime.view.longPressDelay)
                val cell = ime.view.longPress.cell(1)
                toX = cell.centerX()
                toY = cell.centerY()
                ime.touch(MotionEvent.ACTION_MOVE, 0, toX, toY)
            }
            return ime.shot().also { ime.touch(MotionEvent.ACTION_UP, 0, toX, toY) }
        }
        ImeHarness.animations(0f)
        val still = ImeHarness()
        lifted(still)
        val end = still.shot()
        ImeHarness.animations(1f)
        val ime = ImeHarness()
        val area = if (held) RectF() else ime.popupOf(output)
        if (held) {
            // The popup's own place, which the still keyboard no longer has.
            val probe = ImeHarness()
            assertTrue(probe.view.openAlternatives(probe.index(output)))
            area.set(probe.view.longPress.bounds)
        }
        val pressed = lifted(ime)
        assertEquals("typed on lift", still.text, ime.text)
        assertTrue(ime.view.popupLeaving)
        val first = ime.shot()
        assertSame("whole on lift", ime.crop(pressed, area), ime.crop(first, area))
        ime.advance(half)
        val mid = ime.shot()
        assertBlend("fainter halfway", ime.crop(first, area), ime.crop(end, area), ime.crop(mid, area))
        ime.advance(half)
        assertSame("gone", end, ime.shot())
        assertFalse(ime.view.popupLeaving)
    }

    @Test
    fun `popups fade on lift`() {
        assertPopupFades("q", held = false)
        assertPopupFades("e", held = true)
    }

    /** Every way in and out of a panel; the state each needs is the one before it leaves. */
    private val swaps: List<Pair<String, (ClipboardRig) -> Unit>> =
        listOf(
            "emoji" to { it.ime.tap(Key.Type.EMOJI) },
            "emoji, ABC" to { it.ime.tapPanel(EmojiPanelView.Kind.LETTERS) },
            "emoji from the symbols" to {
                it.ime.tapLabel("?123")
                it.ime.shot()
                it.ime.tap(Key.Type.EMOJI)
            },
            "emoji, back" to ::back,
            "clipboard" to { it.openPanel() },
            "clipboard, ABC" to { it.tap(ClipboardPanelView.Kind.LETTERS) },
            "clipboard again" to { it.openPanel() },
            "clipboard, back" to ::back,
            "clipboard to pick" to { it.openPanel() },
            "clipboard, a copy" to { it.tap(ClipboardPanelView.Kind.ITEM, "uno") }
        )

    private fun back(rig: ClipboardRig) {
        rig.ime.service.onKeyDown(KeyEvent.KEYCODE_BACK, KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK))
    }

    @Test
    fun `panels fade when they swap`() {
        val still = rig(scale = 0f)
        val moving = rig()
        for ((name, swap) in swaps) {
            val before = still.ime.shot().let { if (name.endsWith("symbols")) null else it }
            for (rig in listOf(still, moving)) {
                swap(rig)
                // The emoji list has arrived.
                rig.ime.idle()
            }
            assertFalse(name, still.ime.fading)
            assertTrue(name, moving.ime.frame.swapping)
            assertEquals(name, still.ime.frame.mode, moving.ime.frame.mode)
            val end = still.ime.shot()
            val first = moving.ime.shot()
            assertOther("$name: the old one is over", end, first)
            before?.let { assertSame("$name: whole", it, first) }
            moving.ime.advance(half)
            assertBlend(name, first, end, moving.ime.shot())
            moving.ime.advance(half)
            assertSame("$name: only the new one", end, moving.ime.shot())
            assertFalse(name, moving.ime.fading)
        }
    }

    @Test
    fun `a touch ends the fade and acts`() {
        /** After [open], [press] (down) and then its lift: the same as without animations, from the first frame. */
        fun check(name: String, open: (ClipboardRig) -> Unit, at: (ClipboardRig) -> Pair<Float, Float>) {
            val (still, moving) = listOf(0f, 1f).map { scale ->
                val rig = rig(scale)
                open(rig)
                rig.ime.shot()
                assertEquals(name, scale > 0f, rig.ime.frame.swapping)
                val (x, y) = at(rig)
                rig.ime.touchFrame(MotionEvent.ACTION_DOWN, 0, x, y)
                assertFalse(name, rig.ime.fading)
                val down = rig.ime.shot()
                rig.ime.touchFrame(MotionEvent.ACTION_UP, 0, x, y)
                rig to down
            }
            assertSame("$name: the press", still.second, moving.second)
            assertEquals(name, still.first.ime.text, moving.first.ime.text)
            assertEquals(name, still.first.ime.frame.mode, moving.first.ime.frame.mode)
            assertEquals(name, still.first.ime.frame.panel.selectedTab, moving.first.ime.frame.panel.selectedTab)
        }

        fun ImeHarness.inFrame(view: View, bounds: RectF) = bounds.centerX() + view.left to bounds.centerY() + view.top
        val emoji: (ClipboardRig) -> Unit = { it.ime.openEmoji() }
        val clipboard: (ClipboardRig) -> Unit = { it.openPanel() }
        val letters: (ClipboardRig) -> Unit = {
            it.ime.openEmoji()
            it.ime.tapPanel(EmojiPanelView.Kind.LETTERS)
        }
        check("key", letters) { it.ime.centerInFrame("h") }

        fun panel(rig: ClipboardRig, which: (EmojiPanelView.Target) -> Boolean) =
            rig.ime.inFrame(rig.ime.frame.panel, rig.ime.frame.panel.targets().first(which).bounds)
        check("emoji", emoji) { rig -> panel(rig) { it.kind == EmojiPanelView.Kind.CELL } }
        check("tab", emoji) { rig -> panel(rig) { it.group == EmojiGroup.FOOD_DRINK } }
        check("emoji's ABC", emoji) { rig -> panel(rig) { it.kind == EmojiPanelView.Kind.LETTERS } }

        fun row(rig: ClipboardRig, kind: ClipboardPanelView.Kind, text: String? = null) =
            rig.ime.inFrame(rig.ime.frame.clipboard, rig.target(kind, text).bounds)
        check("row", clipboard) { rig -> row(rig, ClipboardPanelView.Kind.ITEM, "uno") }
        check("clipboard's ABC", clipboard) { rig -> row(rig, ClipboardPanelView.Kind.LETTERS) }
    }

    @Test
    fun `the strip's words leave with the letters`() {
        val opens = listOf<Pair<String, (ClipboardRig) -> Unit>>("emoji" to { it.ime.openEmoji() }, "clipboard" to { it.openPanel() })
        for ((name, open) in opens) {
            val rig = rig()
            val place = rig.ime.frame.strip.run { top to height }
            fun strip() = rig.ime.shot().let { Bitmap.createBitmap(it, 0, place.first, it.width, place.second) }
            val empty = strip()
            rig.ime.type("hol")
            rig.ime.idle()
            rig.ime.advance(MotionTokens.SHORT_MS)
            rig.ime.shot()
            val words = strip()
            assertOther("$name: words", empty, words)
            open(rig)
            assertTrue(name, rig.ime.frame.swapping)
            assertSame(name, words, strip())
        }
    }

    @Test
    fun `fast typing piles up nothing`() {
        ImeHarness.animations(1f)
        val word = "hola"
        val rolling = ImeHarness()
        word.forEachIndexed { i, c ->
            rolling.down(c.toString(), pointer = i % 2)
            assertFalse("down $c", rolling.view.popupLeaving)
            if (i > 0) {
                rolling.up(word[i - 1].toString(), pointer = (i - 1) % 2)
                assertFalse("$c still down", rolling.view.popupLeaving)
            }
        }
        rolling.up("a", pointer = 1)
        assertTrue("the last one", rolling.view.popupLeaving)
        assertEquals(word, rolling.text)

        val resting = ImeHarness()
        resting.down("h", pointer = 0)
        resting.down("o", pointer = 1)
        resting.up("o", pointer = 1)
        assertFalse("the first finger still down", resting.view.popupLeaving)
        resting.up("h", pointer = 0)
        assertEquals("ho", resting.text)

        val quick = ImeHarness()
        for (c in word) {
            quick.down(c.toString())
            assertFalse("down $c", quick.view.popupLeaving)
            quick.shot()
            quick.up(c.toString())
            assertTrue("lift $c", quick.view.popupLeaving)
            quick.advance(BETWEEN_KEYS)
            quick.shot()
        }
        assertEquals(word, quick.text)
    }

    @Test
    fun `fades follow the system's scale`() {
        val off = rig(scale = 0f)
        off.ime.tap("q")
        assertFalse(off.ime.fading)
        for ((name, swap) in swaps) {
            swap(off)
            assertFalse(name, off.ime.fading)
        }

        val slow = rig(scale = 2f)
        val leaves = listOf<Pair<String, (ImeHarness) -> Unit>>("popup" to { it.tap("q") }, "panel" to { it.tap(Key.Type.EMOJI) })
        for ((name, leave) in leaves) {
            leave(slow.ime)
            slow.ime.shot()
            slow.ime.advance(MotionTokens.SHORT_MS * 2 - 1)
            slow.ime.shot()
            assertTrue(name, slow.ime.fading)
            slow.ime.advance(1)
            slow.ime.shot()
            assertFalse(name, slow.ime.fading)
        }
    }

    @Test
    fun `nothing is left behind`() {
        val password = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD }
        val starts = listOf<Pair<String, (ClipboardRig) -> Unit>>("popup" to { it.ime.tap("q") }, "panel" to { it.ime.tap(Key.Type.EMOJI) })
        val ends =
            listOf<Pair<String, (ClipboardRig) -> Unit>>(
                "hidden and shown" to {
                    it.ime.service.onFinishInputView(false)
                    assertFalse(it.ime.fading)
                    it.ime.service.onStartInputView(ImeHarness.textField(), false)
                },
                "password" to { it.ime.newField(password) },
                "rotated" to { rig ->
                    val width = rig.ime.frame.width * 2
                    rig.ime.frame.measure(
                        View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                    )
                    rig.ime.frame.layout(0, 0, rig.ime.frame.measuredWidth, rig.ime.frame.measuredHeight)
                    assertFalse(rig.ime.fading)
                },
                "theme" to {
                    it.ime.service.prefs.putString(SettingsRepository.KEY_THEME, "dark")
                    it.ime.restart()
                },
                "one-handed" to { it.ime.frame.dock = DockSide.RIGHT }
            )
        for ((what, start) in starts) {
            for ((how, end) in ends) {
                val (still, moving) = listOf(0f, 1f).map { scale ->
                    val rig = rig(scale)
                    rig.ime.service.prefs.putString(SettingsRepository.KEY_THEME, "light")
                    rig.ime.restart()
                    start(rig)
                    rig.ime.shot()
                    rig.ime.advance(half)
                    assertEquals("$what, $how", scale > 0f, rig.ime.fading)
                    end(rig)
                    assertFalse("$what, $how", rig.ime.fading)
                    rig.ime.shot()
                }
                assertSame("$what, $how", still, moving)
            }
        }

        ImeHarness.animations(1f)
        val ime = ImeHarness(password)
        val (x, y) = ime.center("e")
        ime.touch(MotionEvent.ACTION_DOWN, 0, x, y)
        ime.advance(ime.view.longPressDelay)
        assertTrue(ime.view.longPress.isOpen)
        ime.touch(MotionEvent.ACTION_UP, 0, x, y)
        assertFalse("password", ime.fading)
        assertNotEquals("", ime.text)
    }

    @Test
    fun `one motion at a time`() {
        val symbols = rig()
        symbols.ime.tapLabel("?123")
        assertEquals(listOf("¿"), symbols.ime.chooseHeld("?"))
        assertEquals(Layer.LETTERS, symbols.ime.view.layer)
        assertFalse(symbols.ime.fading)

        // Switch language, settings, one-handed mode and the clipboard, as the comma offers them.
        for (item in 0..3) {
            ImeHarness.animations(1f)
            val ime = ImeHarness { prefs.putString(SettingsRepository.KEY_CLIPBOARD_HISTORY, "true") }
            val items = ime.chooseHeld(",", item)
            assertEquals("$items", 4, items.size)
            assertFalse(items[item], ime.view.popupLeaving)
            assertEquals(items[item], ime.frame.mode == ImeFrame.Mode.CLIPBOARD, ime.frame.swapping)
        }

        // Dismissed without choosing, it opens nothing: it fades.
        ImeHarness.animations(1f)
        val ime = ImeHarness()
        val comma = ime.view.frame!!.keys.last { it.key.output == "," }.plate
        ime.touch(MotionEvent.ACTION_DOWN, 0, comma.centerX(), comma.centerY())
        ime.advance(ime.view.longPressDelay)
        ime.touch(MotionEvent.ACTION_MOVE, 0, comma.centerX(), 0f)
        ime.touch(MotionEvent.ACTION_UP, 0, comma.centerX(), 0f)
        assertTrue(ime.view.popupLeaving)
        ime.shot()
    }

    private companion object {
        const val BETWEEN_KEYS = 20L

        /** What blending may add or drop of a color channel. */
        const val ROUNDING = 2
    }
}
