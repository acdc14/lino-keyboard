package io.github.acdc14.lino.ime

import android.graphics.Insets
import android.view.WindowInsets
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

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
}
