package io.github.acdc14.lino.clipboard

import android.inputmethodservice.InputMethodService
import android.view.KeyEvent
import io.github.acdc14.lino.clipboard.ClipboardPanelView.Kind
import io.github.acdc14.lino.ime.ImeFrame
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.learning.FakeLearnedWords
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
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
        rig.tap(Kind.CLEAR)
        assertEquals(emptyList<String>(), rig.listed)
        rig.tap(Kind.CLEAR)
        assertEquals(listOf("c", "b", "a"), rig.listed)

        // Closing the panel ends the undo.
        rig.tap(Kind.CLEAR)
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
        rig.tap(Kind.CLEAR)
        rig.ime.advance(ClipboardHistory.LIFETIME_MS / 2)
        rig.tap(Kind.CLEAR)
        assertEquals(listOf("e"), rig.listed)
        rig.ime.advance(ClipboardHistory.LIFETIME_MS / 2)
        assertEquals(emptyList<String>(), rig.listed)
        assertFalse(rig.has(Kind.CLEAR))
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
