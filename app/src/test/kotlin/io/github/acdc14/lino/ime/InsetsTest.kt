package io.github.acdc14.lino.ime

import android.graphics.Insets
import android.graphics.RectF
import android.view.WindowInsets
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.suggest.SuggestFixtures
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class InsetsTest {
    @Test
    fun `keys sit above the navigation bar`() {
        val ime = ImeHarness()
        val keyboard = ime.view.measuredHeight
        val nav = 48
        ime.view.dispatchApplyWindowInsets(
            WindowInsets.Builder().setInsets(WindowInsets.Type.navigationBars(), Insets.of(0, 0, 0, nav)).build()
        )
        ImeHarness.layOut(ime.view)
        assertEquals(keyboard + nav, ime.view.measuredHeight)
        // Every key stays inside the area above the inset.
        ime.view.frame!!.keys.forEach { assertEquals(true, it.plate.bottom <= keyboard) }
    }

    @Test
    fun `a transient zero inset never shrinks the keyboard`() {
        val ime = ImeHarness()
        val keyboard = ime.view.measuredHeight
        val nav = 48
        // The window metrics know the bar while the first dispatch still says 0 (018).
        ime.view.windowNavBottom = { nav }
        ime.view.dispatchApplyWindowInsets(
            WindowInsets.Builder().setInsets(WindowInsets.Type.navigationBars(), Insets.of(0, 0, 0, 0)).build()
        )
        ImeHarness.layOut(ime.view)
        assertEquals(keyboard + nav, ime.view.measuredHeight)
    }

    @Test
    fun `strip appears without moving the keys`() {
        val ime = SuggestFixtures.harness()
        // Distances from the window's bottom, where the keyboard is anchored.
        val keys = ime.frame.height - ime.frame.keysTop
        assertEquals(keys, ime.frame.height - ime.frame.contentTop)
        ime.type("cancio")
        ime.idle()
        // The touchable and visible area grows up by the strip once; the keys stay put (suggestions/R9).
        val strip = ime.frame.strip.height
        assertEquals(true, strip > 0)
        assertEquals(keys, ime.frame.height - ime.frame.keysTop)
        assertEquals(keys + strip, ime.frame.height - ime.frame.contentTop)
        ime.tap(" ")
        ime.type("hola")
        ime.idle()
        assertEquals(keys + strip, ime.frame.height - ime.frame.contentTop)
    }

    @Test
    fun `layer switch keeps height and insets`() {
        val ime = SuggestFixtures.harness()
        ime.setting(SettingsRepository.KEY_NUMBER_ROW, "true")
        ImeHarness.layOut(ime.frame)
        ime.type("cancio")
        ime.idle()
        val height = ime.view.measuredHeight
        val content = ime.frame.height - ime.frame.contentTop
        val keys = ime.frame.height - ime.frame.keysTop
        for (label in listOf("?123", "=\\<", "ABC")) {
            ime.tapLabel(label)
            ImeHarness.layOut(ime.frame)
            assertEquals(label, height, ime.view.measuredHeight)
            assertEquals(label, content, ime.frame.height - ime.frame.contentTop)
            assertEquals(label, keys, ime.frame.height - ime.frame.keysTop)
        }
        assertEquals(Layer.LETTERS, ime.view.layer)
    }

    private fun assertReturnKeepsPlace() {
        for (numberRow in listOf("true", "false")) {
            val ime = SuggestFixtures.harness()
            ime.setting(SettingsRepository.KEY_NUMBER_ROW, numberRow)
            ime.tapLabel("?123")
            ime.tap("?")
            ImeHarness.layOut(ime.frame)
            val space = RectF(ime.view.frame!!.keys[ime.index(Key.Type.SPACE)].plate)
            val sizes = listOf(ime.view.measuredHeight, ime.frame.height - ime.frame.contentTop, ime.frame.height - ime.frame.keysTop)
            ime.tap(Key.Type.SPACE)
            ImeHarness.layOut(ime.frame)
            assertEquals(Layer.LETTERS, ime.view.layer)
            assertEquals(space, ime.view.frame!!.keys[ime.index(Key.Type.SPACE)].plate)
            assertEquals(
                sizes,
                listOf(ime.view.measuredHeight, ime.frame.height - ime.frame.contentTop, ime.frame.height - ime.frame.keysTop)
            )
        }
    }

    @Test
    fun `automatic return keeps height and insets`() = assertReturnKeepsPlace()

    @Test
    @Config(qualifiers = "land")
    fun `automatic return keeps height and insets in landscape`() = assertReturnKeepsPlace()
}
