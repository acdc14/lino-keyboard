package io.github.acdc14.lino.ime

import android.text.InputType
import android.view.ViewConfiguration
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.theme.ShiftState
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DoubleSpaceTest {
    private val timeout = ViewConfiguration.getDoubleTapTimeout().toLong()

    private fun field(type: Int) = EditorInfo().apply { inputType = type }

    private fun ImeHarness.spaces(gap: Long) {
        tap(Key.Type.SPACE)
        now += gap
        tap(Key.Type.SPACE)
    }

    @Test
    fun `double space inserts period`() {
        val ime = ImeHarness(field(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES))
        ime.type("hola")
        ime.spaces(timeout)
        assertEquals("Hola. ", ime.text)
        assertEquals(ShiftState.ON, ime.view.shift)
        // A third space is just a space.
        ime.now += 10
        ime.tap(Key.Type.SPACE)
        assertEquals("Hola.  ", ime.text)
    }

    @Test
    fun `slow double space does nothing`() {
        val ime = ImeHarness()
        ime.type("hola")
        ime.spaces(timeout + 1)
        assertEquals("hola  ", ime.text)
    }

    @Test
    fun `no period after punctuation`() {
        val ime = ImeHarness()
        ime.type("hola.")
        ime.spaces(10)
        assertEquals("hola.  ", ime.text)
    }

    @Test
    fun `after a digit`() {
        val ime = ImeHarness()
        ime.tapLabel("?123")
        ime.type("2")
        ime.spaces(10)
        assertEquals("2. ", ime.text)
    }

    @Test
    fun `off in email fields`() {
        val ime = ImeHarness(field(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS))
        ime.type("a")
        ime.spaces(10)
        assertEquals("a  ", ime.text)
    }

    @Test
    fun `off in password url and number fields`() {
        for (type in listOf(
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        )) {
            val ime = ImeHarness(field(type))
            ime.type("a")
            ime.spaces(10)
            assertEquals("type $type", "a  ", ime.text)
        }
        // Number and phone pads have no space bar (field-layouts/R2, R3); the policy is off too.
        for (type in listOf(InputType.TYPE_CLASS_NUMBER, InputType.TYPE_CLASS_PHONE)) {
            val ime = ImeHarness(field(type))
            assertEquals("type $type", -1, ime.index(Key.Type.SPACE))
            assertEquals("type $type", false, ime.service.field.doubleSpacePeriod)
        }
    }

    @Test
    fun `turned off by the setting`() {
        val ime = ImeHarness()
        ime.setting(SettingsRepository.KEY_DOUBLE_SPACE, "false")
        ime.type("a")
        ime.spaces(10)
        assertEquals("a  ", ime.text)
    }
}
