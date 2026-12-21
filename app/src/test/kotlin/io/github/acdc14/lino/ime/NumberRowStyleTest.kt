package io.github.acdc14.lino.ime

import android.graphics.Bitmap
import android.graphics.Canvas
import android.text.InputType
import android.view.MotionEvent
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.emoji.EmojiPanelView
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.theme.ColorRole
import io.github.acdc14.lino.theme.RowPitch
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** The number row drawn as a flat strip (theme/R9). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class NumberRowStyleTest {
    private fun numberRow(height: String = "normal", info: EditorInfo = ImeHarness.textField()) = ImeHarness(info).apply {
        service.prefs.putString(SettingsRepository.KEY_POPUP, "false")
        service.prefs.putString(SettingsRepository.KEY_HEIGHT, height)
        setting(SettingsRepository.KEY_NUMBER_ROW, "true", info)
    }

    private fun render(ime: ImeHarness): Bitmap {
        val view = ime.view
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        return bitmap
    }

    private fun color(ime: ImeHarness, role: ColorRole) = ime.view.theme!!.colors[role] or OPAQUE

    /** A point inside the plate area of key [index], left of its centered label. */
    private fun plateSample(ime: ImeHarness, index: Int): Pair<Int, Int> {
        val plate = ime.view.frame!!.keys[index].plate
        return (plate.left + INSET).toInt() to plate.centerY().toInt()
    }

    private fun Bitmap.at(p: Pair<Int, Int>) = getPixel(p.first, p.second)

    @Test
    fun `number row draws a band without plates`() {
        for (height in listOf("low", "normal", "high")) {
            val ime = numberRow(height)
            val view = ime.view
            val keys = view.frame!!.keys
            assertEquals(10, view.numberRowKeys())
            val bitmap = render(ime)
            val band = color(ime, ColorRole.NUMBER_ROW)
            val bandBottom = keys[0].hit.bottom.toInt()
            // The band spans the full width, from the keyboard's top to the first row's bottom.
            for (x in listOf(0, view.width / 2, view.width - 1)) {
                assertEquals("$height x=$x top", band, bitmap.getPixel(x, view.keyboardTop))
                assertEquals("$height x=$x bottom", band, bitmap.getPixel(x, bandBottom - 1))
            }
            assertEquals("$height digit has no plate", band, bitmap.at(plateSample(ime, ime.index("1"))))
            assertEquals("$height letters keep plates", color(ime, ColorRole.KEY), bitmap.at(plateSample(ime, ime.index("q"))))
        }
    }

    @Test
    fun `pressed digit shows pressed fill`() {
        val ime = numberRow()
        val i = ime.index("1")
        val plate = ime.view.frame!!.keys[i].plate
        ime.touch(MotionEvent.ACTION_DOWN, 0, plate.centerX(), plate.centerY())
        assertEquals(color(ime, ColorRole.NUMBER_ROW_PRESSED), render(ime).at(plateSample(ime, i)))
        ime.touch(MotionEvent.ACTION_UP, 0, plate.centerX(), plate.centerY())
        assertEquals(color(ime, ColorRole.NUMBER_ROW), render(ime).at(plateSample(ime, i)))
    }

    @Test
    fun `band only with the number row`() {
        val off = ImeHarness()
        assertEquals(0, off.view.numberRowKeys())
        assertEquals(color(off, ColorRole.KEY), render(off).at(plateSample(off, off.index("q"))))
        off.tapLabel("?123")
        assertEquals(0, off.view.numberRowKeys())
        assertEquals(color(off, ColorRole.KEY), render(off).at(plateSample(off, off.index("1"))))

        val search = numberRow()
        search.openEmoji()
        search.tapPanel(EmojiPanelView.Kind.SEARCH)
        assertEquals(0, search.view.numberRowKeys())
        assertEquals(color(search, ColorRole.KEY), render(search).at(plateSample(search, search.index("q"))))
        search.tapLabel("?123")
        assertEquals(0, search.view.numberRowKeys())
        assertEquals(color(search, ColorRole.KEY), render(search).at(plateSample(search, search.index("1"))))

        for (cls in listOf(InputType.TYPE_CLASS_NUMBER, InputType.TYPE_CLASS_PHONE, InputType.TYPE_CLASS_DATETIME)) {
            val pad = numberRow(info = EditorInfo().apply { inputType = cls })
            assertEquals("$cls", 0, pad.view.numberRowKeys())
            assertEquals("$cls", color(pad, ColorRole.KEY), render(pad).at(plateSample(pad, pad.index("1"))))
        }
    }

    @Test
    fun `band on the symbols pages`() {
        val ime = numberRow()
        ime.tapLabel("?123")
        for (page in listOf(Layer.SYMBOLS, Layer.SYMBOLS_2)) {
            if (page == Layer.SYMBOLS_2) ime.tapLabel("=\\<")
            assertEquals(page, ime.view.layer)
            assertEquals("$page", 10, ime.view.numberRowKeys())
            val bitmap = render(ime)
            val band = color(ime, ColorRole.NUMBER_ROW)
            assertEquals("$page band at the top", band, bitmap.getPixel(ime.view.width / 2, ime.view.keyboardTop))
            assertEquals("$page digit has no plate", band, bitmap.at(plateSample(ime, ime.index("1"))))
            assertEquals("$page row below keeps plates", color(ime, ColorRole.KEY), bitmap.at(plateSample(ime, ime.index("~"))))
            val i = ime.index("1")
            val plate = ime.view.frame!!.keys[i].plate
            ime.touch(MotionEvent.ACTION_DOWN, 0, plate.centerX(), plate.centerY())
            assertEquals("$page pressed", color(ime, ColorRole.NUMBER_ROW_PRESSED), render(ime).at(plateSample(ime, i)))
            ime.touch(MotionEvent.ACTION_UP, 0, plate.centerX(), plate.centerY())
        }
    }

    @Test
    fun `number row behavior unchanged`() {
        val ime = numberRow()
        val view = ime.view
        val digit = view.frame!!.keys[ime.index("1")]
        // The same key as the symbols page's first row, with its long-press alternatives.
        val symbolsDigit = view.keyboardLayout!!.layers.getValue(Layer.SYMBOLS).first().first { it.output == "1" }
        assertEquals(symbolsDigit, digit.key)
        ime.tap("1")
        assertEquals("1", ime.text)
        val node = view.accessibilityNodeProvider.createAccessibilityNodeInfo(ime.index("1"))!!
        assertEquals("1", node.contentDescription)
        assertEquals(RowPitch.NORMAL, view.pitch)
    }

    private companion object {
        const val INSET = 4f
        const val OPAQUE = 0xFF shl 24
    }
}
