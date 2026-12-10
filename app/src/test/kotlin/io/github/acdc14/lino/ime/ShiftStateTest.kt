package io.github.acdc14.lino.ime

import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.theme.ShiftState
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ShiftStateTest {
    @Test
    fun `one-shot shift`() {
        val ime = ImeHarness()
        ime.tap(Key.Type.SHIFT)
        assertEquals(ShiftState.ON, ime.view.shift)
        assertEquals("A", ime.view.displayLabel(ime.view.frame!!.keys[ime.index("a")].key))
        ime.type("ab")
        assertEquals("Ab", ime.text)
        assertEquals(ShiftState.OFF, ime.view.shift)
        assertEquals("a", ime.view.displayLabel(ime.view.frame!!.keys[ime.index("a")].key))
    }

    @Test
    fun `caps lock on and off`() {
        val ime = ImeHarness()
        ime.tap(Key.Type.SHIFT)
        ime.now += 100
        ime.tap(Key.Type.SHIFT)
        assertEquals(ShiftState.CAPS_LOCK, ime.view.shift)
        ime.type("ab")
        assertEquals("AB", ime.text)
        ime.tap(Key.Type.SHIFT)
        ime.type("c")
        assertEquals("ABc", ime.text)
    }

    @Test
    fun `slow second tap turns shift off`() {
        val ime = ImeHarness()
        ime.tap(Key.Type.SHIFT)
        ime.now += android.view.ViewConfiguration.getDoubleTapTimeout() + 1L
        ime.tap(Key.Type.SHIFT)
        assertEquals(ShiftState.OFF, ime.view.shift)
    }
}
