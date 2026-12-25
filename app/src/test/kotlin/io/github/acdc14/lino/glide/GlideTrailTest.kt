package io.github.acdc14.lino.glide

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.MotionEvent
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.theme.ColorRole
import io.github.acdc14.lino.theme.MotionTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** glide/R5. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class GlideTrailTest {
    private fun ImeHarness.pixel(x: Float, y: Float): Int {
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        return bitmap.getPixel(x.toInt(), y.toInt())
    }

    private fun ImeHarness.liftOn(output: String) = center(output).let { (x, y) -> touch(MotionEvent.ACTION_UP, 0, x, y) }

    @Test
    fun `trail follows motion settings`() {
        val ime = glideHarness()
        ime.view.trailFade = { MotionTokens.SHORT_MS }
        assertEquals(0f, ime.view.trailStrength)
        // Between "h" and "o", on the plate of "u" or "i": away from every label.
        val (hx, hy) = ime.center("h")
        val (ox, oy) = ime.center("o")
        val x = hx + (ox - hx) * 0.3f
        val y = hy + (oy - hy) * 0.3f
        val plain = ime.pixel(x, y)
        ime.slide("ho", lift = false)
        assertEquals(1f, ime.view.trailStrength)
        assertEquals("the accent", ime.view.theme!!.colors[ColorRole.ACCENT], ime.pixel(x, y))
        ime.liftOn("o")
        ime.advance(MotionTokens.SHORT_MS / 2)
        assertTrue(ime.view.trailStrength in 0.3f..0.7f)
        assertNotEquals(plain, ime.pixel(x, y))
        ime.advance(MotionTokens.SHORT_MS)
        assertEquals(0f, ime.view.trailStrength)
        assertEquals(plain, ime.pixel(x, y))

        // Animations off: gone on lift.
        ime.view.trailFade = { 0L }
        ime.slide("ho", lift = false)
        assertEquals(1f, ime.view.trailStrength)
        ime.liftOn("o")
        assertEquals(0f, ime.view.trailStrength)

        // A tap, or a slide too short to be a glide, leaves none.
        ime.tap("h")
        assertEquals(0f, ime.view.trailStrength)
    }
}
