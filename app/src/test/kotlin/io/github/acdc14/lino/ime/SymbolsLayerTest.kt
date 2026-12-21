package io.github.acdc14.lino.ime

import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SymbolsLayerTest {
    @Test
    fun `symbols layer round trip`() {
        val ime = ImeHarness()
        ime.tapLabel("?123")
        assertEquals(Layer.SYMBOLS, ime.view.layer)
        ime.tap("1")
        ime.tapLabel("ABC")
        assertEquals(Layer.LETTERS, ime.view.layer)
        ime.tap("a")
        assertEquals("1a", ime.text)
    }

    @Test
    fun `second page and back`() {
        val ime = ImeHarness()
        ime.tapLabel("?123")
        ime.tapLabel("=\\<")
        assertEquals(Layer.SYMBOLS_2, ime.view.layer)
        ime.tap("€")
        ime.tapLabel("?123")
        assertEquals(Layer.SYMBOLS, ime.view.layer)
        ime.tap("$")
        assertEquals("€$", ime.text)
    }

    @Test
    fun `symbols with the number row`() {
        val ime = ImeHarness()
        ime.setting(SettingsRepository.KEY_NUMBER_ROW, "true")
        ime.tapLabel("?123")
        ime.type("~×7")
        assertEquals("~×7", ime.text)
        assertEquals(Layer.SYMBOLS, ime.view.layer)
        ime.input.set("")
        ime.tapLabel("=\\<")
        ime.type("1=")
        assertEquals("1=", ime.text)
        assertEquals(Layer.SYMBOLS_2, ime.view.layer)
    }

    @Test
    fun `new field starts on letters`() {
        val ime = ImeHarness()
        ime.tapLabel("?123")
        ime.service.onStartInputView(ImeHarness.textField(), false)
        assertEquals(Layer.LETTERS, ime.view.layer)
    }
}
