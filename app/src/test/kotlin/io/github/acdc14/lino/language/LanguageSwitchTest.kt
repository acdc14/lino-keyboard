package io.github.acdc14.lino.language

import android.view.MotionEvent
import android.view.ViewConfiguration
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.ime.LongPressDelay
import io.github.acdc14.lino.layout.Key
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class LanguageSwitchTest {
    @Before
    fun spanish() = RuntimeEnvironment.setQualifiers("es")

    private fun shown(ime: ImeHarness) = ime.view.keyboardLayout!!.language

    private val slop get() = ViewConfiguration.get(RuntimeEnvironment.getApplication()).scaledTouchSlop.toFloat()

    @Test
    fun `globe cycles languages`() {
        val ime = ImeHarness { cursorGesture = true }
        assertEquals("es", shown(ime))
        ime.tap(Key.Type.LANGUAGE)
        assertEquals("en", shown(ime))
        assertEquals("English", ime.view.spaceLabel)
        ime.tap(Key.Type.LANGUAGE)
        assertEquals("es", shown(ime))
        assertEquals("Español", ime.view.spaceLabel)
        assertEquals("", ime.text)
    }

    @Test
    fun `long press opens ime picker`() {
        val ime = ImeHarness { cursorGesture = true }
        val globe = ime.view.frame!!.keys[ime.index(Key.Type.LANGUAGE)].plate
        ime.touch(MotionEvent.ACTION_DOWN, 0, globe.centerX(), globe.centerY())
        ime.advance(LongPressDelay.NORMAL.ms + 1)
        ime.touch(MotionEvent.ACTION_UP, 0, globe.centerX(), globe.centerY())
        assertEquals(1, ime.pickerShown)
        assertEquals("es", shown(ime))
    }

    @Test
    fun `space swipe switches language`() {
        val ime = ImeHarness()
        ime.swipeSpace(slop * 3)
        assertEquals("en", shown(ime))
        assertEquals("", ime.text)
    }

    @Test
    fun `space swipe left goes back`() {
        val ime = ImeHarness()
        ime.swipeSpace(slop * 3)
        assertEquals("en", shown(ime))
        ime.swipeSpace(-slop * 3)
        assertEquals("es", shown(ime))
        assertEquals("", ime.text)
    }

    @Test
    fun `one switch per swipe`() {
        val ime = ImeHarness()
        ime.swipeSpace(slop * 20, steps = 20)
        assertEquals("en", shown(ime))
    }

    @Test
    fun `space swipe yields to cursor gesture`() {
        val ime = ImeHarness { cursorGesture = true }
        ime.swipeSpace(slop * 3)
        assertEquals("es", shown(ime))
    }

    @Test
    fun `small move on space types space`() {
        val ime = ImeHarness()
        ime.swipeSpace(slop / 2)
        assertEquals(" ", ime.text)
        assertEquals("es", shown(ime))
    }
}
