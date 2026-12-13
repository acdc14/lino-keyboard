package io.github.acdc14.lino.language

import android.view.MotionEvent
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.ime.LongPressDelay
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class GlobeVisibilityTest {
    private fun globe(ime: ImeHarness) = ime.index(Key.Type.LANGUAGE)

    private fun hitWidth(ime: ImeHarness, type: Key.Type) = ime.view.frame!!.keys[ime.index(type)].hit.width()

    @Test
    fun `globe hidden when language swipe active`() {
        val hidden = ImeHarness()
        assertEquals(-1, globe(hidden))
        val shown = ImeHarness(cursorGesture = true)
        val widened = hitWidth(hidden, Key.Type.SPACE) - hitWidth(shown, Key.Type.SPACE)
        assertEquals(hitWidth(shown, Key.Type.LANGUAGE), widened, 0.01f)
    }

    @Test
    fun `globe follows cursor gesture setting`() {
        val ime = ImeHarness(cursorGesture = true)
        assertTrue(globe(ime) >= 0)
        ime.setting(SettingsRepository.KEY_CURSOR_GESTURE, "false")
        assertEquals(-1, globe(ime))
        assertTrue(ime.view.languageSwipe)
        ime.setting(SettingsRepository.KEY_CURSOR_GESTURE, "true")
        assertTrue(globe(ime) >= 0)
        assertTrue(ime.view.cursorSwipe)
    }

    @Test
    fun `globe visible with cursor gesture`() {
        assertTrue(globe(ImeHarness(cursorGesture = true)) >= 0)
    }

    @Test
    fun `globe visible with touch exploration`() {
        RuntimeEnvironment.setQualifiers("en")
        val ime = ImeHarness { touchExploration = { true } }
        val i = globe(ime)
        assertTrue(i >= 0)
        val label = ime.view.accessibilityNodeProvider.createAccessibilityNodeInfo(i)!!.contentDescription
        assertEquals("Next language: Español", label)
        // The swipe is off with touch exploration: a swipe on space changes nothing.
        ime.swipeSpace(ime.view.width / 4f)
        assertEquals("en", ime.view.keyboardLayout!!.language)
    }

    @Test
    fun `single language hides globe`() {
        RuntimeEnvironment.setQualifiers("en")
        val hidden = ImeHarness(languages = null)
        assertEquals(listOf("en"), hidden.service.languages.enabled)
        assertEquals(-1, globe(hidden))
        val shown = ImeHarness(languages = null) { offerSwitching = { true } }
        val widened = hitWidth(hidden, Key.Type.SPACE) - hitWidth(shown, Key.Type.SPACE)
        assertEquals(hitWidth(shown, Key.Type.LANGUAGE), widened, 0.01f)
        holdSpace(hidden)
        assertEquals(1, hidden.pickerShown)
        assertEquals("", hidden.text)
    }

    @Test
    fun `single language globe shows when system asks`() {
        RuntimeEnvironment.setQualifiers("en")
        val ime = ImeHarness(languages = null) { offerSwitching = { true } }
        assertTrue(globe(ime) >= 0)
        ime.tap(Key.Type.LANGUAGE)
        assertEquals(1, ime.pickerShown)
        assertEquals("en", ime.view.keyboardLayout!!.language)
        val label = ime.view.accessibilityNodeProvider.createAccessibilityNodeInfo(globe(ime))!!.contentDescription
        assertEquals("Choose keyboard", label)
    }

    @Test
    fun `single language hides globe with touch exploration`() {
        RuntimeEnvironment.setQualifiers("en")
        assertEquals(-1, globe(ImeHarness(languages = null) { touchExploration = { true } }))
        assertEquals(-1, globe(ImeHarness(languages = null, cursorGesture = true)))
    }

    private fun holdSpace(ime: ImeHarness) {
        val space = ime.view.frame!!.keys[ime.index(Key.Type.SPACE)].plate
        ime.touch(MotionEvent.ACTION_DOWN, 0, space.centerX(), space.centerY())
        ime.advance(LongPressDelay.NORMAL.ms + 1)
        ime.touch(MotionEvent.ACTION_UP, 0, space.centerX(), space.centerY())
    }

    @Test
    fun `long press space opens picker when globe hidden`() {
        val hidden = ImeHarness()
        holdSpace(hidden)
        assertEquals(1, hidden.pickerShown)
        assertEquals("", hidden.text)
        val shown = ImeHarness(cursorGesture = true)
        holdSpace(shown)
        assertEquals(0, shown.pickerShown)
        assertEquals(" ", shown.text)
    }
}
