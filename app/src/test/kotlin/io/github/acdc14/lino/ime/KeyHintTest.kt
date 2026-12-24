package io.github.acdc14.lino.ime

import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.text.InputType
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.theme.KeyHint
import io.github.acdc14.lino.theme.PaintSet
import io.github.acdc14.lino.theme.RowPitch
import io.github.acdc14.lino.theme.ShiftState
import io.github.acdc14.lino.theme.ThemeFixtures
import kotlin.math.roundToInt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** editing/R9: the corner of every key with something on long-press says what holding it does. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class KeyHintTest {
    private fun info(type: Int) = EditorInfo().apply { inputType = type }

    private fun text(variation: Int) = info(InputType.TYPE_CLASS_TEXT or variation)

    private val textFields =
        listOf(
            0 to ",",
            InputType.TYPE_TEXT_VARIATION_PASSWORD to ",",
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS to "@",
            InputType.TYPE_TEXT_VARIATION_URI to "/"
        )

    private val digits = "qwertyuiop".zip("1234567890") { key, digit -> "$key" to "$digit" }.toMap()
    private val accents = mapOf("e" to "é", "u" to "ú", "i" to "í", "o" to "ó")
    private val others = mapOf("a" to "á", "c" to "ç", "n" to "ñ")

    /** The hints shown now, by the key's output. */
    private fun hints(ime: ImeHarness): Map<String, String> {
        val keys = ime.view.frame!!.keys
        return keys.indices.mapNotNull { i -> ime.view.shownHint(i)?.let { keys[i].key.output to it } }.toMap()
    }

    private fun pages(ime: ImeHarness, block: (Layer) -> Unit) = Layer.entries.forEach {
        ime.view.layer = it
        block(it)
    }

    @Test
    fun `every key with a popup shows its hint`() {
        for (language in listOf("es", "en")) {
            for (row in listOf(false, true)) {
                for (first in listOf("accents", "numbers")) {
                    val ime =
                        ImeHarness {
                            region = { "MX" }
                            prefs.putString(LinoInputMethodService.KEY_LANGUAGE, language)
                            prefs.putString(SettingsRepository.KEY_NUMBER_ROW, "$row")
                            prefs.putString(SettingsRepository.KEY_LONG_PRESS_FIRST, first)
                        }
                    val top = if (row) {
                        accents
                    } else if (first == "numbers") {
                        digits
                    } else {
                        digits + accents
                    }
                    for ((variation, bottom) in textFields) {
                        ime.service.onStartInputView(text(variation), false)
                        ImeHarness.layOut(ime.frame)
                        val common = mapOf(bottom to "…", "." to ";")
                        pages(ime) {
                            val expected =
                                when (it) {
                                    Layer.LETTERS -> top + others + common
                                    Layer.SYMBOLS -> mapOf("$" to "€", "!" to "¡", "?" to "¿", "," to "…", "." to ";")
                                    Layer.SYMBOLS_2 -> mapOf("," to "…", "." to ";")
                                }
                            assertEquals("$language row=$row $first $variation $it", expected, hints(ime))
                        }
                    }
                    for ((type, expected) in listOf(
                        InputType.TYPE_CLASS_PHONE to mapOf("0" to "+"),
                        InputType.TYPE_CLASS_NUMBER to emptyMap(),
                        InputType.TYPE_CLASS_DATETIME to emptyMap()
                    )) {
                        ime.service.onStartInputView(info(type), false)
                        ImeHarness.layOut(ime.frame)
                        assertEquals("$type", expected, hints(ime))
                    }
                }
            }
        }
    }

    @Test
    fun `the hint is what holding types`() {
        val ime = ImeHarness()
        for (first in listOf("accents", "numbers")) {
            ime.setting(SettingsRepository.KEY_LONG_PRESS_FIRST, first)
            for (layer in Layer.entries) {
                for (shifted in listOf(false, true)) {
                    ime.view.layer = Layer.LETTERS
                    ime.view.shift = ShiftState.OFF
                    ime.view.layer = layer
                    for (i in ime.view.frame!!.keys.indices) {
                        ime.view.layer = layer
                        ime.view.shift = if (shifted) ShiftState.CAPS_LOCK else ShiftState.OFF
                        val hint = ime.view.shownHint(i) ?: continue
                        if (hint == KeyboardView.MENU_HINT) continue
                        ime.clear()
                        val plate = ime.view.frame!!.keys[i].plate
                        ime.touch(MotionEvent.ACTION_DOWN, 0, plate.centerX(), plate.centerY())
                        ime.advance(LongPressDelay.NORMAL.ms)
                        ime.touch(MotionEvent.ACTION_UP, 0, plate.centerX(), plate.centerY())
                        assertEquals("$first $layer shift=$shifted", hint, ime.text)
                    }
                }
            }
        }
    }

    @Test
    fun `currency hint follows the region`() {
        var region = "MX"
        val ime = ImeHarness { this.region = { region } }
        for ((code, main, hint) in listOf(Triple("MX", "$", "€"), Triple("ES", "€", "$"), Triple("GB", "£", "$"))) {
            region = code
            ime.service.onStartInputView(ImeHarness.textField(), false)
            ime.view.layer = Layer.SYMBOLS
            assertEquals(code, hint, hints(ime)[main])
        }
    }

    // In portrait one-handed mode is always on the menu (editing/R6).
    @Test
    @Config(qualifiers = "land")
    fun `menu hint follows the menu`() {
        var locked = false
        val ime = ImeHarness(languages = listOf("es")) { keyguardLocked = { locked } }

        fun show() = ime.service.onStartInputView(ImeHarness.textField(), false)
        assertEquals("…", hints(ime)[","])
        locked = true
        show()
        assertNull(hints(ime)[","])
        locked = false
        show()
        assertEquals("…", hints(ime)[","])
    }

    @Test
    fun `punctuation hints are larger`() {
        val ime = ImeHarness { region = { "MX" } }
        val density = ime.view.resources.displayMetrics.density
        val ink = RectF()
        val paints = PaintSet(ThemeFixtures.theme("lino", dark = false), density, 1f)
        assertTrue(paints.keyHintPunctuation.typeface.isBold)
        assertFalse(paints.keyHint.typeface.isBold)

        /** The page's hints, and that each one's pixels are where one baseline and its own paint put them. */
        fun sizes(): Map<String, Float> {
            val keys = ime.view.frame!!.keys
            val baselines = mutableSetOf<Int>()
            val sizes = keys.indices.mapNotNull { i ->
                val hint = ime.view.shownHint(i) ?: return@mapNotNull null
                val size = ime.view.hintInk(i, ink, RectF())
                val paint = Paint(if (hint in PUNCTUATION) paints.keyHintPunctuation else paints.keyHint).apply { textSize = size }
                val bounds = Rect().also { paint.getTextBounds(hint, 0, hint.length, it) }
                assertEquals(hint, bounds.width().toFloat(), ink.width(), 0.01f)
                baselines += (ink.bottom - bounds.bottom - keys[i].plate.top).roundToInt()
                hint to size / density
            }.toMap()
            assertEquals(1, baselines.size)
            return sizes
        }

        ime.view.layer = Layer.LETTERS
        for ((hint, size) in sizes()) assertEquals(hint, if (hint in PUNCTUATION) 14f else 10f, size, 0.01f)
        ime.view.layer = Layer.SYMBOLS
        val symbols = sizes()
        assertEquals(setOf("€", "¡", "¿", "…", ";"), symbols.keys)
        for ((hint, size) in symbols) assertEquals(hint, if (hint in PUNCTUATION) 14f else 10f, size, 0.01f)
        ime.service.onStartInputView(info(InputType.TYPE_CLASS_PHONE), false)
        ImeHarness.layOut(ime.frame)
        assertEquals(mapOf("+" to 14f), sizes())
    }

    @Test
    fun `hint fits beside the label`() = checkFit()

    @Test
    @Config(fontScale = 1.3f)
    fun `hint fits beside the label at the largest scale`() = checkFit()

    private fun checkFit() {
        val ime = ImeHarness()
        val density = ime.view.resources.displayMetrics.density
        val hint = RectF()
        val label = RectF()
        for (width in listOf(360, 328)) {
            for (pitch in RowPitch.entries) {
                for (language in listOf("es", "en")) {
                    ime.service.prefs.putString(SettingsRepository.KEY_HEIGHT, pitch.name.lowercase())
                    ime.service.prefs.putString(LinoInputMethodService.KEY_LANGUAGE, language)
                    for ((variation, _) in textFields) {
                        ime.service.onStartInputView(text(variation), false)
                        val w = View.MeasureSpec.makeMeasureSpec((width * density).toInt(), View.MeasureSpec.EXACTLY)
                        ime.frame.measure(w, View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED))
                        ime.frame.layout(0, 0, ime.frame.measuredWidth, ime.frame.measuredHeight)
                        for (shift in listOf(ShiftState.OFF, ShiftState.ON)) {
                            pages(ime) { layer ->
                                ime.view.shift = shift
                                val keys = ime.view.frame!!.keys
                                for (i in keys.indices) {
                                    if (ime.view.shownHint(i) == null) continue
                                    val size = ime.view.hintInk(i, hint, label)
                                    val where = "$width dp $pitch $language $variation $layer $shift '${keys[i].key.output}' $hint $label"
                                    assertTrue(where, size / density >= KeyHint.MIN_SIZE)
                                    assertTrue(where, keys[i].plate.contains(hint))
                                    assertTrue(where, !RectF.intersects(hint, label))
                                    assertTrue(where, ime.view.labelSize(i) / density >= MIN_LABEL_DP)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    @Test
    fun `hint hides while pressed`() {
        val ime = ImeHarness()
        val (x, y) = ime.center("e")
        val e = ime.index("e")
        ime.touch(MotionEvent.ACTION_DOWN, 0, x, y)
        assertNull(ime.view.shownHint(e))
        assertEquals("ú", ime.view.shownHint(ime.index("u")))
        ime.advance(LongPressDelay.NORMAL.ms)
        assertNull(ime.view.shownHint(e))
        ime.touch(MotionEvent.ACTION_UP, 0, x, y)
        assertEquals("é", ime.view.shownHint(e))
    }

    @Test
    fun `keys without a popup show none`() {
        val ime = ImeHarness()
        for (type in listOf(
            Key.Type.SPACE,
            Key.Type.DELETE,
            Key.Type.SHIFT,
            Key.Type.ENTER
        )) {
            assertNull(ime.view.shownHint(ime.index(type)))
        }
    }

    @Test
    fun `hints can be hidden`() {
        for (type in listOf(InputType.TYPE_CLASS_TEXT, InputType.TYPE_CLASS_PHONE, InputType.TYPE_CLASS_NUMBER)) {
            for (row in listOf(false, true)) {
                val on = ImeHarness(info(type)) { prefs.putString(SettingsRepository.KEY_NUMBER_ROW, "$row") }
                val off =
                    ImeHarness(info(type)) {
                        prefs.putString(SettingsRepository.KEY_NUMBER_ROW, "$row")
                        prefs.putString(SettingsRepository.KEY_HINTS, "false")
                    }
                pages(off) { layer ->
                    on.view.layer = layer
                    assertEquals("$type $row $layer", emptyMap<String, String>(), hints(off))
                    // The labels get back the room the hints took, never less.
                    off.view.frame!!.keys.indices.forEach { i ->
                        assertTrue("$type $row $layer $i", off.view.labelSize(i) >= on.view.labelSize(i) - 0.01f)
                    }
                }
            }
        }
        // Holding works the same: hold and lift types the first alternative.
        val ime = ImeHarness { prefs.putString(SettingsRepository.KEY_HINTS, "false") }
        assertNull(ime.view.shownHint(ime.index("e")))
        ime.chooseHeld("e")
        assertEquals("é", ime.text)
    }

    private companion object {
        /** A label shrinks at most this far to make room. */
        const val MIN_LABEL_DP = 18f

        val PUNCTUATION = setOf("…", ";", "+", "¡", "¿")
    }
}
