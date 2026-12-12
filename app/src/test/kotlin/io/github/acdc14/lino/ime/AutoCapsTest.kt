package io.github.acdc14.lino.ime

import android.text.InputType
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.theme.ShiftState
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AutoCapsTest {
    private fun field(flags: Int) = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT or flags }

    @Test
    fun `sentence caps`() {
        val ime = ImeHarness(field(InputType.TYPE_TEXT_FLAG_CAP_SENTENCES))
        assertEquals(ShiftState.ON, ime.view.shift)
        ime.type("hola")
        assertEquals("Hola", ime.text)
        assertEquals(ShiftState.OFF, ime.view.shift)
        ime.type(".")
        assertEquals(ShiftState.OFF, ime.view.shift)
        ime.tap(Key.Type.SPACE)
        assertEquals(ShiftState.ON, ime.view.shift)
        ime.type("y")
        assertEquals("Hola. Y", ime.text)
    }

    @Test
    fun `word caps`() {
        val ime = ImeHarness(field(InputType.TYPE_TEXT_FLAG_CAP_WORDS))
        ime.type("ana")
        ime.tap(Key.Type.SPACE)
        ime.type("rosa")
        assertEquals("Ana Rosa", ime.text)
    }

    @Test
    fun `character caps`() {
        val ime = ImeHarness(field(InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS))
        ime.type("abc")
        assertEquals("ABC", ime.text)
    }

    @Test
    fun `no caps flag no auto caps`() {
        val ime = ImeHarness(field(0))
        assertEquals(ShiftState.OFF, ime.view.shift)
        ime.type("hola.")
        ime.tap(Key.Type.SPACE)
        assertEquals(ShiftState.OFF, ime.view.shift)
    }

    @Test
    fun `manual shift overrides`() {
        val ime = ImeHarness(field(InputType.TYPE_TEXT_FLAG_CAP_SENTENCES))
        assertEquals(ShiftState.ON, ime.view.shift)
        ime.tap(Key.Type.SHIFT)
        assertEquals(ShiftState.OFF, ime.view.shift)
        ime.type("ab")
        assertEquals("ab", ime.text)
    }

    @Test
    fun `double tap on automatic shift locks caps`() {
        val ime = ImeHarness(field(InputType.TYPE_TEXT_FLAG_CAP_SENTENCES))
        ime.tap(Key.Type.SHIFT)
        ime.now += 100
        ime.tap(Key.Type.SHIFT)
        assertEquals(ShiftState.CAPS_LOCK, ime.view.shift)
        ime.type("ab")
        assertEquals("AB", ime.text)
    }

    @Test
    fun `turned off by the setting`() {
        val ime = ImeHarness(field(0))
        ime.setting(SettingsRepository.KEY_AUTO_CAPS, "false", field(InputType.TYPE_TEXT_FLAG_CAP_SENTENCES))
        assertEquals(ShiftState.OFF, ime.view.shift)
    }
}
