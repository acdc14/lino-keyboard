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
        var lookups = 0
        val ime = SuggestFixtures.harness {
            suggestionLoader = Executor {
                lookups++
                it.run()
            }
        }
        ime.type("hola")
        ime.deliver()
        ime.service.onFinishInputView(false)
        ime.deliver()
        ime.idle()
        lookups = 0
        // The focus goes to a password field; the keyboard is still hidden.
        val password = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            initialSelStart = 7
            initialSelEnd = 7
        }
        ime.service.onStartInput(password, false)
        ime.input.set("secreto", 3)
        ime.input.report()
        ime.input.setSelection(7, 7)
        ime.deliver()
        ime.idle()
        assertNull(ime.input.composing)
        assertEquals("", ime.service.word.word)
        assertEquals("no lookup", 0, lookups)
        ime.service.onStartInputView(password, false)
        ime.deliver()
        ime.idle()
        assertNull(ime.input.composing)
        assertEquals("", ime.service.word.word)
        ime.type("s")
        assertEquals("secretos", ime.text)
    }
}
