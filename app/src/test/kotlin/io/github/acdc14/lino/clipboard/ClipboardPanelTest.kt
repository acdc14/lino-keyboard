package io.github.acdc14.lino.clipboard

import android.graphics.Bitmap
import android.graphics.Canvas
import android.inputmethodservice.InputMethodService
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import io.github.acdc14.lino.clipboard.ClipboardPanelView.Kind
import io.github.acdc14.lino.ime.ImeFrame
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.ime.LongPressDelay
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.learning.FakeLearnedWords
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.theme.MotionTokens
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.shadows.ShadowSystemClock
import org.robolectric.util.ReflectionHelpers

/** clipboard/R3: the panel in the keys' place. */
@RunWith(RobolectricTestRunner::class)
class ClipboardPanelTest {
    private val ClipboardRig.panel get() = ime.frame.clipboard
    private val ClipboardRig.listed get() = panel.items.map { it.text }

    @Test
    fun `tap inserts the whole text`() {
        val rig = ClipboardRig()
        rig.copy("uno\ndos", "tres")
        rig.ime.input.set("hola ")
        rig.openPanel()
        assertEquals(ImeFrame.Mode.CLIPBOARD, rig.ime.frame.mode)
        assertEquals(listOf("tres", "uno\ndos"), rig.listed)
        assertEquals("nothing typed by opening it", "hola ", rig.ime.text)
        rig.tap(Kind.ITEM, "uno dos")
        assertEquals("hola uno\ndos", rig.ime.text)
        assertEquals(rig.ime.text.length, rig.ime.input.selStart)
        assertEquals(ImeFrame.Mode.LETTERS, rig.ime.frame.mode)
        assertTrue("a closed panel holds no text", rig.panel.items.isEmpty())
        // Over a selection.
        rig.ime.input.set("hola mundo", 5, 10)
        rig.openPanel()
        rig.tap(Kind.ITEM, "tres")
        assertEquals("hola tres", rig.ime.text)
    }

    @Test
    fun `a long text goes in whole`() {
        val rig = ClipboardRig()
        val long = "palabra ".repeat(1_250)
        rig.copy(long)
        rig.openPanel()
        rig.tap(Kind.ITEM)
        assertEquals(long, rig.ime.text)
    }

    @Test
    fun `insert ends the word as typed`() {
        val learned = FakeLearnedWords()
        val rig =
            ClipboardRig(language = "en") {
                learnedStore = { learned }
                prefs.putString(SettingsRepository.KEY_AUTOCORRECT, "true")
                prefs.putString(SettingsRepository.KEY_LEARNING, "automatic")
            }
        val ime = rig.ime
        rig.copy("zorblat")
        repeat(3) {
            ime.clear()
            ime.type("teh")
            ime.idle()
            rig.openPanel()
            assertEquals("teh", ime.text)
            assertNull("nothing composing", ime.input.composing)
            rig.tap(Kind.ITEM)
            assertEquals("tehzorblat", ime.text)
            ime.idle()
        }
        assertEquals(emptyList<String>(), learned.rows.map { it.word })
        // Delete takes one character: no correction to undo.
        ime.tap(Key.Type.DELETE)
        assertEquals("tehzorbla", ime.text)
    }

    @Test
    fun `an inserted word is never learned or corrected later`() {
        val learned = FakeLearnedWords()
        val rig =
            ClipboardRig(language = "en") {
                learnedStore = { learned }
                prefs.putString(SettingsRepository.KEY_AUTOCORRECT, "true")
                prefs.putString(SettingsRepository.KEY_LEARNING, "automatic")
            }
        val ime = rig.ime

        /** The app reports the cursor, so the word before it becomes the current one, and a space ends it. */
        fun space() {
            ime.deliver()
            ime.idle()
            ime.tap(Key.Type.SPACE)
            ime.idle()
        }
        rig.copy("zorblat blorf", "blorf teh")
        ime.type("x")
        rig.openPanel()
        rig.tap(Kind.ITEM, "blorf teh")
        space()
        assertEquals("not corrected", "xblorf teh ", ime.text)
        // Back into the insert: a part of it, then the whole word once the user has typed another.
        ime.tap(Key.Type.DELETE)
        ime.deliver()
        ime.tap(Key.Type.DELETE)
        space()
        ime.type("linux")
        space()
        rig.openPanel()
        rig.tap(Kind.ITEM, "zorblat blorf")
        ime.deliver()
        ime.type("s")
        space()
        ime.type("linux")
        space()
        ime.tapField(ime.text.indexOf("zorblat") + "zorblat".length)
        space()
        ime.type("linux")
        space()
        assertEquals("only what was typed", emptySet<String>(), learned.rows.map { it.word }.toSet() - "linux")
        // What the user types is still corrected.
        ime.appSets("")
        ime.deliver()
        ime.newField(ImeHarness.textField())
        ime.type("teh")
        ime.idle()
        ime.tap(Key.Type.SPACE)
        assertEquals("the ", ime.text)
    }

    @Test
    fun `delete and clear can be undone`() {
        val rig = ClipboardRig()
        rig.copy("a", "b", "c")
        rig.openPanel()
        rig.tap(Kind.REMOVE, "b")
        assertEquals(listOf("c", "a"), rig.listed)
        assertTrue(rig.panel.canUndo)
        rig.tap(Kind.CLEAR)
        assertEquals(listOf("c", "b", "a"), rig.listed)
        assertFalse(rig.panel.canUndo)
        rig.holdClear()
        assertEquals(emptyList<String>(), rig.listed)
        rig.tap(Kind.CLEAR)
        assertEquals(listOf("c", "b", "a"), rig.listed)

        // Closing the panel ends the undo.
        rig.holdClear()
        rig.tap(Kind.LETTERS)
        assertFalse(rig.history.canUndo)
        rig.openPanel()
        assertEquals(emptyList<String>(), rig.listed)
        assertFalse(rig.has(Kind.CLEAR))

        // Expired meanwhile: gone for good, with the panel open.
        rig.copy("d")
        assertEquals(listOf("d"), rig.listed)
        rig.ime.advance(ClipboardHistory.LIFETIME_MS / 2)
        rig.copy("e")
        rig.holdClear()
        rig.ime.advance(ClipboardHistory.LIFETIME_MS / 2)
        rig.tap(Kind.CLEAR)
        assertEquals(listOf("e"), rig.listed)
        rig.ime.advance(ClipboardHistory.LIFETIME_MS / 2)
        assertEquals(emptyList<String>(), rig.listed)
        assertFalse(rig.has(Kind.CLEAR))
    }

    @Test
    fun `one tap clears nothing`() {
        val rig = ClipboardRig()
        rig.copy("a", "b")
        rig.openPanel()
        rig.tap(Kind.CLEAR)
        assertEquals(listOf("b", "a"), rig.listed)
        assertEquals(listOf("b", "a"), rig.texts)
        assertTrue(rig.panel.clearHint)
        // The second of two quick taps on Undo falls on Clear.
        rig.tap(Kind.REMOVE, "b")
        assertFalse(rig.panel.clearHint)
        rig.tap(Kind.CLEAR)
        rig.tap(Kind.CLEAR)
        assertEquals(listOf("b", "a"), rig.listed)
        assertEquals(listOf("b", "a"), rig.texts)
    }

    @Test
    fun `a change during the hold cancels the clear`() {
        fun holding(rig: ClipboardRig, change: () -> Unit) {
            val button = rig.target(Kind.CLEAR).bounds
            rig.ime.touch(MotionEvent.ACTION_DOWN, 0, button.centerX(), button.centerY(), rig.panel)
            rig.ime.advance(LongPressDelay.NORMAL.ms / 2)
            change()
            rig.ime.advance(LongPressDelay.NORMAL.ms)
            rig.ime.touch(MotionEvent.ACTION_UP, 0, button.centerX(), button.centerY(), rig.panel)
            assertFalse(rig.panel.clearHint)
        }
        val copied = ClipboardRig()
        copied.copy("a")
        copied.openPanel()
        holding(copied) { copied.clips.copy("b") }
        assertEquals(listOf("b", "a"), copied.listed)
        assertEquals(listOf("b", "a"), copied.texts)

        val expired = ClipboardRig()
        expired.copy("a")
        expired.ime.advance(ClipboardHistory.LIFETIME_MS / 2)
        expired.copy("b")
        expired.openPanel()
        val left = expired.history.items.last().at + ClipboardHistory.LIFETIME_MS - SystemClock.elapsedRealtime()
        expired.ime.advance(left - 1)
        assertEquals(listOf("b", "a"), expired.listed)
        holding(expired) {}
        assertEquals(listOf("b"), expired.listed)
        assertEquals(listOf("b"), expired.texts)
    }

    @Test
    fun `a recreated view ends the undo`() {
        val rig = ClipboardRig()
        rig.copy("a", "b")
        rig.openPanel()
        rig.tap(Kind.REMOVE, "a")
        assertTrue(rig.history.canUndo)
        rig.ime.service.onCreateInputView()
        rig.ime.service.onStartInputView(ImeHarness.textField(), true)
        assertFalse(rig.history.canUndo)
        assertEquals(listOf("b"), rig.texts)
    }

    @Test
    fun `a destroyed keyboard ends the undo`() {
        val rig = ClipboardRig()
        rig.copy("a", "b")
        rig.openPanel()
        rig.holdClear()
        assertTrue(rig.history.canUndo)
        rig.ime.service.onDestroy()
        assertFalse(rig.history.canUndo)
        assertEquals(emptyList<String>(), rig.texts)
    }

    @Test
    fun `nothing is inserted once locked`() {
        var locked = false
        val rig = ClipboardRig { keyguardLocked = { locked } }
        rig.copy("a")
        rig.openPanel()
        locked = true
        rig.tap(Kind.ITEM, "a")
        assertEquals("", rig.ime.text)
        assertEquals(ImeFrame.Mode.LETTERS, rig.ime.frame.mode)
    }

    @Test
    fun `an expired text is not drawn after the device sleeps`() {
        val rig = ClipboardRig()
        rig.copy("uno")
        rig.openPanel()
        val canvas = Canvas(Bitmap.createBitmap(rig.panel.width, rig.panel.height, Bitmap.Config.ARGB_8888))
        rig.panel.draw(canvas)
        assertEquals(listOf("uno"), rig.listed)
        // The clock moves on and no delayed task runs.
        ShadowSystemClock.advanceBy(Duration.ofMillis(ClipboardHistory.LIFETIME_MS))
        rig.panel.draw(canvas)
        assertEquals(emptyList<String>(), rig.listed)
        assertFalse(rig.has(Kind.ITEM))
    }

    @Test
    fun `empty state`() {
        val rig = ClipboardRig()
        rig.openPanel()
        assertEquals(listOf(Kind.LETTERS, Kind.DELETE), rig.panel.targets().map { it.kind })
        rig.ime.input.set("hola")
        rig.tap(Kind.DELETE)
        assertEquals("hol", rig.ime.text)
        assertEquals("delete keeps the panel", ImeFrame.Mode.CLIPBOARD, rig.ime.frame.mode)
        rig.tap(Kind.LETTERS)
        assertEquals(ImeFrame.Mode.LETTERS, rig.ime.frame.mode)
    }

    @Test
    fun `the fade keeps no text`() {
        ImeHarness.animations(1f)
        var locked = false

        /** The panel, open with a text, and what takes it away. */
        fun leaving(close: (ClipboardRig) -> Unit): ClipboardRig {
            locked = false
            val rig = ClipboardRig { keyguardLocked = { locked } }
            rig.copy("uno")
            rig.openPanel()
            rig.ime.frame.draw(Canvas())
            rig.ime.advance(MotionTokens.SHORT_MS)
            rig.ime.frame.draw(Canvas())
            assertFalse("opened", rig.ime.frame.swapping)
            close(rig)
            assertEquals(ImeFrame.Mode.LETTERS, rig.ime.frame.mode)
            assertTrue("the view", rig.panel.items.isEmpty())
            return rig
        }
        val rig = leaving { it.tap(Kind.ITEM) }
        rig.ime.frame.draw(Canvas())
        assertTrue(rig.ime.frame.swapping)
        rig.ime.advance(MotionTokens.SHORT_MS)
        rig.ime.frame.draw(Canvas())
        assertFalse("the fade ended", rig.ime.frame.swapping)

        val atOnce =
            listOf<Pair<String, (ClipboardRig) -> Unit>>(
                "hidden" to { it.ime.service.onFinishInputView(false) },
                "hidden in the middle" to {
                    it.tap(Kind.LETTERS)
                    assertTrue(it.ime.frame.swapping)
                    it.ime.service.onFinishInputView(false)
                },
                "locked" to {
                    locked = true
                    it.tap(Kind.ITEM)
                },
                "locked, by ABC" to {
                    locked = true
                    it.tap(Kind.LETTERS)
                },
                "turned off" to { it.ime.service.prefs.putString(SettingsRepository.KEY_CLIPBOARD_HISTORY, "false") },
                "turned off in the middle" to {
                    it.tap(Kind.LETTERS)
                    assertTrue(it.ime.frame.swapping)
                    it.ime.service.prefs.putString(SettingsRepository.KEY_CLIPBOARD_HISTORY, "false")
                }
            )
        for ((name, close) in atOnce) assertFalse(name, leaving(close).ime.frame.swapping)

        // Asked for again while it is open: no swap follows, so the strip isn't kept.
        val open = ClipboardRig()
        open.openPanel()
        open.ime.frame.endFades()
        open.ime.frame.keepStrip()
        assertNull(ReflectionHelpers.getField(open.ime.frame, "leavingStrip"))
    }

    @Test
    fun `closes with back, a new field or the keyboard`() {
        val rig = ClipboardRig()
        rig.copy("uno")
        // Back only counts while the keyboard is on screen.
        ReflectionHelpers.setField(InputMethodService::class.java, rig.ime.service, "mDecorViewVisible", true)
        val leave =
            listOf<() -> Unit>(
                { rig.ime.newField(ImeHarness.textField()) },
                { rig.ime.service.onFinishInputView(false) },
                { rig.ime.service.onKeyDown(KeyEvent.KEYCODE_BACK, KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK)) }
            )
        for (close in leave) {
            rig.openPanel()
            close()
            assertEquals(ImeFrame.Mode.LETTERS, rig.ime.frame.mode)
            assertTrue(rig.panel.items.isEmpty())
        }
    }

    @Test
    fun `rows are 48 dp and scroll`() {
        val rig = ClipboardRig()
        rig.copy(*Array(20) { i -> if (i % 2 == 0) "corto $i" else "largo $i ".repeat(40) })
        rig.openPanel()
        val panel = rig.panel
        val dp = panel.density
        assertTrue(panel.maxScroll > 0)
        val rows = panel.targets().filter { it.kind == Kind.ITEM }
        assertTrue(rows.dropLast(1).all { it.bounds.height() >= 48 * dp - 0.5f })
        val remove = panel.targets().first { it.kind == Kind.REMOVE }.bounds
        assertEquals(48 * dp, remove.width(), 0.5f)
        assertEquals(48 * dp, remove.height(), 0.5f)
        // Every row can be reached.
        panel.scroll = panel.maxScroll
        assertEquals("corto 0", panel.targets().last { it.kind == Kind.ITEM }.text)
        rig.tap(Kind.ITEM, "corto 0")
        assertEquals("corto 0", rig.ime.text)
    }
}
