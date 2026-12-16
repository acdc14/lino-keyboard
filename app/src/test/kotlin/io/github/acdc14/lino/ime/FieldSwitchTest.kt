package io.github.acdc14.lino.ime

import android.graphics.Bitmap
import android.graphics.Canvas
import android.text.InputType
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.Layer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FieldSwitchTest {
    private fun outputs(ime: ImeHarness) = ime.view.frame!!.keys.filter { it.key.type == Key.Type.CHARACTER }.map { it.key.output }

    @Test
    fun `layout swaps on field change`() {
        val ime = ImeHarness()
        ime.tap(Key.Type.LAYER)
        assertEquals(Layer.SYMBOLS, ime.view.layer)
        val number = EditorInfo().apply { inputType = InputType.TYPE_CLASS_NUMBER }
        ime.service.onFinishInputView(false)
        ime.service.onStartInputView(number, false)
        // The next frame is drawn from this state: the number pad, on its first page.
        ime.view.draw(Canvas(Bitmap.createBitmap(ime.view.width, ime.view.height, Bitmap.Config.ARGB_8888)))
        assertEquals(Layer.LETTERS, ime.view.layer)
        assertEquals(((0..9).map(Int::toString) + listOf(",", ".")).sorted(), outputs(ime).sorted())
        // Back to text: the letters again.
        ime.service.onStartInputView(ImeHarness.textField(), false)
        assertTrue("q" in outputs(ime))
    }
}
