package io.github.acdc14.lino.ime

import android.text.InputType
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.field.FieldPolicy
import io.github.acdc14.lino.field.LayoutKind
import io.github.acdc14.lino.layout.FieldLayouts
import io.github.acdc14.lino.layout.LongPressFirst
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class EditorInfoTest {
    @Test
    fun `unknown editor info falls back to text`() {
        val unknown =
            EditorInfo().apply {
                inputType = InputType.TYPE_MASK_CLASS or InputType.TYPE_MASK_VARIATION or InputType.TYPE_MASK_FLAGS
                imeOptions = EditorInfo.IME_MASK_ACTION or EditorInfo.IME_FLAG_NO_EXTRACT_UI
                privateImeOptions = "\u0000garbage"
            }
        for (info in listOf(unknown, null, EditorInfo())) {
            val ime = ImeHarness(info)
            // Without a type (0) the letters are the same, but nothing is suggested or learned (field-layouts/R1).
            val policy = if (info?.inputType == InputType.TYPE_NULL) FieldPolicy.from(InputType.TYPE_NULL, 0) else FieldPolicy.DEFAULT
            assertEquals(FieldInfo(EnterAction.NONE, policy), ime.service.field)
            // The shown layout has its currency resolved (editing/R5); the letters are the device language's.
            val expected = with(ime.service.layouts) { find(Locale.getDefault().language) ?: fallback }
            assertEquals(expected.language, ime.view.keyboardLayout!!.language)
            // Its rows, with the digits on long-press (editing/R8).
            assertEquals(FieldLayouts.withHeldDigits(expected, LongPressFirst.ACCENTS).rows, ime.view.keyboardLayout!!.rows)
            ime.type("ok")
            assertEquals("ok", ime.text)
        }
    }

    @Test
    fun `known values are read`() {
        val info =
            EditorInfo().apply {
                inputType = InputType.TYPE_CLASS_NUMBER
                imeOptions = EditorInfo.IME_ACTION_SEARCH
            }
        val field = FieldInfo.from(info)
        assertEquals(EnterAction.SEARCH, field.action)
        assertEquals(LayoutKind.NUMBER, field.policy.kind)
        assertEquals(false, field.doubleSpacePeriod)
    }
}
