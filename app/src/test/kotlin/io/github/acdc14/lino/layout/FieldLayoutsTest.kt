package io.github.acdc14.lino.layout

import android.text.InputType
import android.view.MotionEvent
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.field.FieldPolicy
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.ime.LongPressDelay
import io.github.acdc14.lino.theme.KeyGeometry
import io.github.acdc14.lino.theme.RowPitch
import io.github.acdc14.lino.theme.ShiftState
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FieldLayoutsTest {
    private fun field(type: Int) = EditorInfo().apply { inputType = type }

    private fun outputs(ime: ImeHarness) = ime.view.frame!!.keys.filter { it.key.type == Key.Type.CHARACTER }.map { it.key.output }

    private fun bottomRow(ime: ImeHarness): List<String> {
        val keys = ime.view.frame!!.keys
        val bottom = keys.maxOf { it.hit.bottom }
        return keys.filter { it.hit.bottom == bottom }.map { it.key.output }
    }

    private val digits = (0..9).map(Int::toString)

    @Test
    fun `number pad keys follow flags`() {
        val number = InputType.TYPE_CLASS_NUMBER
        val full = ImeHarness(field(number or InputType.TYPE_NUMBER_FLAG_SIGNED or InputType.TYPE_NUMBER_FLAG_DECIMAL))
        assertEquals((digits + listOf("-", ",", ".")).sorted(), outputs(full).sorted())
        val plain = ImeHarness(field(number))
        val decimal = ImeHarness(field(number or InputType.TYPE_NUMBER_FLAG_DECIMAL))
        val signed = ImeHarness(field(number or InputType.TYPE_NUMBER_FLAG_SIGNED))
        for (ime in listOf(plain, decimal)) assertEquals((digits + listOf(",", ".")).sorted(), outputs(ime).sorted())
        assertEquals((digits + listOf("-", ",", ".")).sorted(), outputs(signed).sorted())
        for (ime in listOf(full, plain, decimal, signed)) {
            assertTrue(ime.index(Key.Type.DELETE) >= 0 && ime.index(Key.Type.ENTER) >= 0)
            assertEquals(-1, ime.index(Key.Type.SPACE))
            val keys = ime.view.frame!!.keys
            val bottom = keys.filter { it.hit.bottom == keys.maxOf { k -> k.hit.bottom } && it.key.type == Key.Type.CHARACTER }
            assertEquals(listOf(",", "0", "."), bottom.sortedBy { it.hit.left }.map { it.key.output })
            // The empty slots take no touch and keep the digits in place.
            for (d in digits) assertEquals(full.center(d), ime.center(d))
        }
        val minus = full.view.frame!!.keys[full.index("-")].plate
        assertEquals(-1, plain.view.frame!!.keyAt(minus.centerX(), minus.centerY()))
        plain.tap("4")
        plain.tap("2")
        assertEquals("42", plain.text)
    }

    @Test
    fun `number pad types comma and point`() {
        val ime = ImeHarness(field(InputType.TYPE_CLASS_NUMBER))
        listOf("4", ",", "5", ".", "0").forEach(ime::tap)
        assertEquals("4,5.0", ime.text)
    }

    @Test
    fun `phone pad`() {
        val ime = ImeHarness(field(InputType.TYPE_CLASS_PHONE))
        assertEquals((digits + listOf("*", "#")).sorted(), outputs(ime).sorted())
        val (x, y) = ime.center("0")
        ime.touch(MotionEvent.ACTION_DOWN, 0, x, y)
        ime.advance(LongPressDelay.NORMAL.ms)
        ime.touch(MotionEvent.ACTION_UP, 0, x, y)
        assertEquals("+", ime.text)
        ime.tap(Key.Type.LAYER)
        assertTrue(outputs(ime).containsAll(listOf("(", ")", "-", ",", ";", "/")))
        assertEquals("Numbers", ime.view.describe(ime.view.frame!!.keys[ime.index(Key.Type.LAYER)].key))
        ime.tap(Key.Type.LAYER)
        assertTrue(outputs(ime).containsAll(digits))
    }

    @Test
    fun `email layout`() {
        val email = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        val ime = ImeHarness(field(email))
        assertTrue(bottomRow(ime).containsAll(listOf("@", ".")))
        assertTrue("q" in outputs(ime))
        assertEquals(ShiftState.OFF, ime.view.shift)
        ime.tap("@")
        assertEquals("@", ime.text)
    }

    @Test
    fun `url layout`() {
        val ime = ImeHarness(field(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI))
        assertTrue(bottomRow(ime).containsAll(listOf("/", ".")))
        assertFalse("," in bottomRow(ime))
        assertEquals(ShiftState.OFF, ime.view.shift)
    }

    @Test
    fun `email and url key has no comma popup`() {
        for (variation in listOf(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, InputType.TYPE_TEXT_VARIATION_URI)) {
            val ime = ImeHarness(field(InputType.TYPE_CLASS_TEXT or variation))
            val output = if (variation == InputType.TYPE_TEXT_VARIATION_URI) "/" else "@"
            val bottom = ime.view.frame!!.keys.maxOf { it.hit.bottom }
            val key = ime.view.frame!!.keys.single { it.hit.bottom == bottom && it.key.output == output }.key
            assertEquals(emptyList<String>(), key.longPress)
            assertEquals(emptyList<Shortcut>(), key.shortcuts)
            assertFalse(ime.view.hasPopup(ime.view.frame!!.keys.indexOfFirst { it.key === key }))
        }
    }

    @Test
    fun `numeric password uses number pad`() {
        val ime = ImeHarness(field(InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD))
        assertEquals(digits.sorted(), outputs(ime).sorted())
        // The separator slots take no touch.
        val pad = ImeHarness(field(InputType.TYPE_CLASS_NUMBER))
        for (separator in listOf(",", ".")) {
            val slot = pad.view.frame!!.keys[pad.index(separator)].plate
            assertEquals(-1, ime.view.frame!!.keyAt(slot.centerX(), slot.centerY()))
        }
    }

    @Test
    fun `pads meet minimum size`() {
        val pads = FieldLayouts(DirLayoutSource(File("src/main/assets/pads"))) { throw AssertionError(it) }
        val letters = LayoutFixtures.EN
        val kinds =
            listOf(
                InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED or InputType.TYPE_NUMBER_FLAG_DECIMAL,
                InputType.TYPE_CLASS_NUMBER,
                InputType.TYPE_CLASS_PHONE,
                InputType.TYPE_CLASS_DATETIME
            )
        for (type in kinds) {
            val pad = pads.select(FieldPolicy.from(type, 0), letters)
            assertTrue(pad !== letters)
            assertEquals(letters.rows.size, pad.rows.size)
            for (layer in listOf(Layer.LETTERS) + pad.layers.keys) {
                for (pitch in RowPitch.entries) {
                    val frame = KeyboardGeometry.place(pad, 360f, 1f, pitch, layer = layer)
                    assertTrue("$type $layer", frame.keys.minOf { it.hit.width() } >= MIN_WIDTH_DP)
                    assertTrue("$type $layer", frame.keys.minOf { it.hit.height() } >= KeyGeometry.MIN_HEIGHT)
                }
            }
        }
    }

    private companion object {
        const val MIN_WIDTH_DP = 32f
    }
}
