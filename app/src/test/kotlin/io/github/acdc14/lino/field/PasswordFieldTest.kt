package io.github.acdc14.lino.field

import android.text.InputType
import android.view.MotionEvent
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.ime.ImeHarness
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
}
