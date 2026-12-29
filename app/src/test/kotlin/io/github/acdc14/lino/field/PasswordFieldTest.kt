package io.github.acdc14.lino.field

import android.text.InputType
import android.view.MotionEvent
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.suggest.SuggestFixtures
import java.util.concurrent.Executor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PasswordFieldTest {
    @Test
    fun `password field is private`() {
        val info = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD }
        val ime = ImeHarness(info)
        val policy = ime.service.field.policy
        assertEquals(LayoutKind.PASSWORD, policy.kind)
        assertFalse(policy.suggestions)
        assertFalse(policy.learning)
        assertFalse(policy.keyPopup)
        assertFalse(policy.emojiKey)
        val a = ime.index("a")
        val (x, y) = ime.center("a")
        ime.touch(MotionEvent.ACTION_DOWN, 0, x, y)
        assertFalse(ime.view.isPopupShown(a))
        ime.touch(MotionEvent.ACTION_UP, 0, x, y)
        assertEquals("a", ime.text)
    }

    @Test
    fun `a hidden keyboard never tracks a password`() {
        // Showing the keyboard uses the loader in any field (expiry, glide): a password adds nothing to it.
        assertEquals("lookups once shown", tasksOnShow(""), tasksOnShow("secreto"))
    }

    /** Hides the keyboard on a text field, focuses a password field with [content] and shows it there; the loader's tasks since the show. */
    private fun tasksOnShow(content: String): Int {
        var tasks = 0
        val ime = SuggestFixtures.harness {
            suggestionLoader = Executor {
                tasks++
                it.run()
            }
        }
        ime.type("hola")
        ime.deliver()
        ime.service.onFinishInputView(false)
        ime.deliver()
        ime.idle()
        tasks = 0
        // The focus goes to a password field; the keyboard is still hidden.
        val end = content.length
        val password = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            initialSelStart = end
            initialSelEnd = end
        }
        ime.service.onStartInput(password, false)
        ime.input.set(content, end / 2)
        ime.input.report()
        ime.input.setSelection(end, end)
        ime.deliver()
        ime.idle()
        assertNull(ime.input.composing)
        assertEquals("", ime.service.word.word)
        assertEquals("no lookup while hidden", 0, tasks)
        ime.service.onStartInputView(password, false)
        // The cursor moves away and back to the end, where a word would be taken.
        for (position in listOf(0, end)) {
            ime.tapField(position)
            ime.deliver()
        }
        ime.idle()
        assertNull(ime.input.composing)
        assertEquals("", ime.service.word.word)
        val shown = tasks
        ime.type("s")
        assertEquals(content + "s", ime.text)
        assertEquals("", ime.service.word.word)
        return shown
    }
}
