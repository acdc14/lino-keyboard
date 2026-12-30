package io.github.acdc14.lino.ime

import android.inputmethodservice.InputMethodService
import android.text.InputType
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.clipboard.ClipboardPanelView
import io.github.acdc14.lino.clipboard.ClipboardRig
import io.github.acdc14.lino.emoji.EmojiPanelView
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.settings.SettingsRepository
import java.lang.reflect.Proxy
import java.util.concurrent.CompletableFuture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.util.ReflectionHelpers

/** Back in the emoji panel, its search and the clipboard panel (emoji/R2, clipboard/R3). */
@RunWith(RobolectricTestRunner::class)
class PanelBackTest {
    /** The system's side: who takes Back now, and how many times it was asked for. */
    private class FakeBack : BackSource {
        var taken: (() -> Unit)? = null
        var times = 0

        override fun take(onBack: (() -> Unit)?) {
            assertTrue("registered twice", onBack == null || taken == null)
            if (onBack != null) times++
            taken = onBack
        }
    }

    private fun field() = EditorInfo().apply {
        inputType = InputType.TYPE_CLASS_TEXT
        initialSelStart = 0
        initialSelEnd = 0
    }

    private fun rig(back: BackSource?) = ClipboardRig(info = field()) { backSource = { back } }.apply {
        copy("gato")
        // Back only counts while the keyboard is on screen.
        ReflectionHelpers.setField(InputMethodService::class.java, ime.service, "mDecorViewVisible", true)
    }

    private val panels =
        mapOf<String, (ClipboardRig) -> Unit>(
            "emoji panel" to { it.ime.openEmoji() },
            "search" to {
                it.ime.openEmoji()
                it.ime.tapPanel(EmojiPanelView.Kind.SEARCH)
                it.ime.type("g")
            },
            "search, symbols" to {
                it.ime.openEmoji()
                it.ime.tapPanel(EmojiPanelView.Kind.SEARCH)
                it.ime.tapLabel("?123")
            },
            "clipboard panel" to { it.openPanel() }
        )

    /** What the keyboard asks the system: the times it asked to be hidden. */
    private fun ImeHarness.hides(): () -> Int {
        var hides = 0
        val type = Class.forName("com.android.internal.inputmethod.IInputMethodPrivilegedOperations")
        val system =
            Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, args ->
                if (method.name == "hideMySoftInput") hides++
                // The keyboard waits for some answers.
                args?.filterIsInstance<CompletableFuture<*>>()?.forEach { it.complete(null) }
                null
            }
        val operations = ReflectionHelpers.getField<Any>(service, "mPrivOps")
        ReflectionHelpers.callInstanceMethod<Unit>(operations, "set", ReflectionHelpers.ClassParameter(type, system))
        return { hides }
    }

    private fun ImeHarness.key(action: Int, event: KeyEvent = KeyEvent(action, KeyEvent.KEYCODE_BACK)): Boolean =
        if (action == KeyEvent.ACTION_DOWN) {
            service.onKeyDown(KeyEvent.KEYCODE_BACK, event)
        } else {
            service.onKeyUp(KeyEvent.KEYCODE_BACK, event)
        }

    private fun assertLetters(name: String, ime: ImeHarness) {
        ime.idle()
        assertEquals(name, ImeFrame.Mode.LETTERS, ime.frame.mode)
        assertEquals(name, "ho", ime.text)
        assertEquals(name, "ho", ime.service.word.word)
    }

    @Test
    fun `back is taken only while a panel is open`() {
        for ((name, open) in panels) {
            val back = FakeBack()
            val rig = rig(back)
            rig.ime.type("ho")
            assertEquals(name, 0, back.times)
            open(rig)
            assertEquals("$name, taken once from panel to search", 1, back.times)
            checkNotNull(back.taken) { name }()
            assertLetters(name, rig.ime)
            assertEquals(name, null, back.taken)
        }
    }

    @Test
    fun `every way out gives back to the system`() {
        val ways =
            mapOf<String, (ClipboardRig) -> Unit>(
                "ABC" to {
                    when (it.ime.frame.mode) {
                        ImeFrame.Mode.PANEL -> it.ime.tapPanel(EmojiPanelView.Kind.LETTERS)
                        ImeFrame.Mode.SEARCH -> it.ime.frame.search.onLetters()
                        else -> it.tap(ClipboardPanelView.Kind.LETTERS)
                    }
                },
                "copy inserted" to { if (it.ime.frame.mode == ImeFrame.Mode.CLIPBOARD) it.tap(ClipboardPanelView.Kind.ITEM) },
                "history off" to {
                    if (it.ime.frame.mode == ImeFrame.Mode.CLIPBOARD) {
                        it.ime.service.prefs.putString(SettingsRepository.KEY_CLIPBOARD_HISTORY, "false")
                        it.ime.idle()
                    }
                },
                "another field" to { it.ime.newField(field()) },
                "hidden" to { it.ime.service.onFinishInputView(false) },
                "new view" to { it.ime.service.onCreateInputView() },
                "destroyed" to { it.ime.service.onDestroy() }
            )
        for ((name, open) in panels) {
            for ((way, leave) in ways) {
                val clipboardOnly = way == "copy inserted" || way == "history off"
                if (clipboardOnly && name != "clipboard panel") continue
                val back = FakeBack()
                val rig = rig(back)
                rig.ime.view.layer = Layer.SYMBOLS
                rig.ime.view.layer = Layer.LETTERS
                assertEquals(0, back.times)
                open(rig)
                leave(rig)
                assertEquals("$name, $way", null, back.taken)
                if (way in listOf("ABC", "another field", "copy inserted")) {
                    open(rig)
                    assertEquals("$name, $way, again", 2, back.times)
                    assertTrue(back.taken != null)
                }
            }
        }
    }

    @Test
    fun `one back is one step`() {
        for ((name, open) in panels) {
            val back = FakeBack()
            val rig = rig(back)
            val hides = rig.ime.hides()
            rig.ime.type("ho")
            open(rig)
            // The key, then a callback that was on its way.
            val late = checkNotNull(back.taken)
            assertTrue(name, rig.ime.key(KeyEvent.ACTION_DOWN))
            late()
            rig.ime.key(KeyEvent.ACTION_UP)
            assertLetters(name, rig.ime)
            // The callback, then the key's release.
            open(rig)
            checkNotNull(back.taken)()
            assertFalse("$name: the release is not taken", rig.ime.key(KeyEvent.ACTION_UP))
            assertLetters(name, rig.ime)
            assertEquals("$name: the keyboard stays", 0, hides())
            // Control: a hide would have been seen.
            rig.ime.service.requestHideSelf(0)
            assertEquals(1, hides())
        }
    }

    @Test
    fun `older versions use the key`() {
        for ((name, open) in panels) {
            val rig = rig(null)
            rig.ime.type("ho")
            open(rig)
            val first = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK)
            assertTrue(name, rig.ime.key(KeyEvent.ACTION_DOWN, first))
            assertFalse("$name: the first is the keyboard's", first.tracked)
            assertLetters(name, rig.ime)
            val second = KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK)
            rig.ime.key(KeyEvent.ACTION_DOWN, second)
            assertTrue("$name: the next is the system's", second.tracked)
        }
    }

    /** The system's own handling of Back waits for the key's release. */
    private val KeyEvent.tracked get() = flags and FLAG_START_TRACKING != 0

    @Test
    fun `a restart keeps back`() {
        for ((name, open) in panels) {
            val back = FakeBack()
            val rig = rig(back)
            rig.ime.type("ho")
            open(rig)
            rig.ime.restart(field())
            assertEquals("$name, taken once", 1, back.times)
            checkNotNull(back.taken) { name }()
            assertLetters(name, rig.ime)
            assertEquals(name, null, back.taken)
        }
    }

    private companion object {
        /** `KeyEvent.FLAG_START_TRACKING`, hidden in the SDK. */
        const val FLAG_START_TRACKING = 0x40000000
    }
}
