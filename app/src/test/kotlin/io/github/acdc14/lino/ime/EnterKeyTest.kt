package io.github.acdc14.lino.ime

import android.text.InputType
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.R
import io.github.acdc14.lino.emoji.EmojiPanelView
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.theme.EnterIcon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class EnterKeyTest {
    private fun field(action: Int, flags: Int = 0) = EditorInfo().apply {
        inputType = InputType.TYPE_CLASS_TEXT or flags
        imeOptions = action
    }

    private fun enterLabel(ime: ImeHarness) = ime.view.describe(ime.view.frame!!.keys[ime.index(Key.Type.ENTER)].key)

    @Test
    fun `enter follows ime action`() {
        val expected =
            mapOf(
                EditorInfo.IME_ACTION_GO to Triple(EnterIcon.GO, R.string.KEY_GO, "Go"),
                EditorInfo.IME_ACTION_SEARCH to Triple(EnterIcon.SEARCH, R.string.KEY_SEARCH, "Search"),
                EditorInfo.IME_ACTION_SEND to Triple(EnterIcon.SEND, R.string.KEY_SEND, "Send"),
                EditorInfo.IME_ACTION_NEXT to Triple(EnterIcon.NEXT, R.string.KEY_NEXT, "Next"),
                EditorInfo.IME_ACTION_PREVIOUS to Triple(EnterIcon.PREVIOUS, R.string.KEY_PREVIOUS, "Previous"),
                EditorInfo.IME_ACTION_DONE to Triple(EnterIcon.DONE, R.string.KEY_DONE, "Done")
            )
        for ((action, want) in expected) {
            val ime = ImeHarness(field(action))
            assertEquals(want.first, ime.view.enterAction.icon)
            assertEquals(want.second, ime.view.enterAction.label)
            assertEquals(want.third, enterLabel(ime))
            ime.tap(Key.Type.ENTER)
            assertEquals(listOf(action), ime.input.actions)
            assertEquals("", ime.text)
        }
        assertEquals(EnterIcon.entries.size - 1, expected.values.map { it.first }.toSet().size)
    }

    @Test
    fun `multi-line inserts newline`() {
        for (info in listOf(
            field(EditorInfo.IME_ACTION_SEND, InputType.TYPE_TEXT_FLAG_MULTI_LINE),
            field(EditorInfo.IME_ACTION_SEND or EditorInfo.IME_FLAG_NO_ENTER_ACTION)
        )) {
            val ime = ImeHarness(info)
            assertEquals(EnterIcon.RETURN, ime.view.enterAction.icon)
            ime.tap(Key.Type.ENTER)
            assertEquals("\n", ime.text)
            assertTrue(ime.input.actions.isEmpty())
        }
    }

    @Test
    fun `unknown action inserts newline`() {
        for (action in listOf(EditorInfo.IME_ACTION_UNSPECIFIED, EditorInfo.IME_ACTION_NONE, 0x7f, EditorInfo.IME_MASK_ACTION)) {
            val ime = ImeHarness(field(action))
            assertEquals(EnterAction.NONE, ime.view.enterAction)
            assertEquals("Enter", enterLabel(ime))
            ime.tap(Key.Type.ENTER)
            assertEquals("\n", ime.text)
            assertTrue(ime.input.actions.isEmpty())
        }
    }

    @Test
    fun `a restart updates enter behind the panel`() {
        val ime = ImeHarness(field(EditorInfo.IME_ACTION_NEXT))
        ime.openEmoji()
        ime.restart(field(EditorInfo.IME_ACTION_SEND))
        assertEquals(ImeFrame.Mode.PANEL, ime.frame.mode)
        ime.tapPanel(EmojiPanelView.Kind.LETTERS)
        assertEquals("Send", enterLabel(ime))
        ime.tap(Key.Type.ENTER)
        assertEquals(listOf(EditorInfo.IME_ACTION_SEND), ime.input.actions)
    }
}
