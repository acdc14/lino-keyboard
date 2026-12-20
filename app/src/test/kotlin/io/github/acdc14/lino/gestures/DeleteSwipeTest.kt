package io.github.acdc14.lino.gestures

import android.text.InputType
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DeleteSwipeTest {
    private fun harness(on: Boolean = true, variation: Int = PLAIN) = ImeHarness(
        EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT or variation }
    ) {
        if (on) prefs.putString(SettingsRepository.KEY_DELETE_GESTURE, "true")
    }

    @Test
    fun `deletes selected words`() {
        val ime = harness()
        ime.field("uno dos tres")
        ime.drag(Key.Type.DELETE, -ime.words(1), -ime.words(2), lift = false)
        // The selection shows in the field while sliding.
        assertEquals(4, ime.input.selStart)
        assertEquals(12, ime.input.selEnd)
        assertEquals("uno dos tres", ime.text)
        // Back right selects fewer; lift deletes what is selected.
        ime.onDelete(MotionEvent.ACTION_MOVE, -ime.words(1))
        assertEquals(8, ime.input.selStart)
        ime.onDelete(MotionEvent.ACTION_UP, -ime.words(1))
        assertEquals("uno dos ", ime.text)
        ime.field("uno dos tres")
        ime.drag(Key.Type.DELETE, -ime.words(1), -ime.words(2))
        assertEquals("uno ", ime.text)
    }

    @Test
    fun `returning cancels`() {
        val ime = harness()
        ime.field("uno dos tres")
        ime.drag(Key.Type.DELETE, -ime.words(1), -ime.words(2), 0f)
        assertEquals("uno dos tres", ime.text)
        assertEquals(12, ime.input.selStart)
        assertEquals(12, ime.input.selEnd)
    }

    @Test
    fun `starting selection is deleted first`() {
        val cases =
            listOf(
                Triple(0 to 12, 1, ""),
                Triple(0 to 12, 2, ""),
                Triple(4 to 7, 1, "uno  tres"),
                Triple(4 to 7, 2, " tres"),
                Triple(8 to 12, 1, "uno dos "),
                Triple(8 to 12, 2, "uno "),
                // Ends reversed, as some editors report them.
                Triple(7 to 4, 2, " tres")
            )
        val ime = harness()
        for ((selection, steps, expected) in cases) {
            ime.field("uno dos tres", minOf(selection.first, selection.second), maxOf(selection.first, selection.second))
            if (selection.first > selection.second) {
                ime.service.onUpdateSelection(0, 0, selection.first, selection.second, -1, -1)
            }
            ime.drag(Key.Type.DELETE, *FloatArray(steps) { -ime.words(it + 1) })
            assertEquals("$selection, $steps steps", expected, ime.text)
        }
    }

    @Test
    fun `selection grows from the starting one`() {
        val ime = harness()
        ime.field("uno dos tres", 8, 12)
        ime.drag(Key.Type.DELETE, -ime.words(1), lift = false)
        assertEquals(8 to 12, ime.input.selStart to ime.input.selEnd)
        ime.onDelete(MotionEvent.ACTION_MOVE, -ime.words(2))
        assertEquals(4 to 12, ime.input.selStart to ime.input.selEnd)
        ime.onDelete(MotionEvent.ACTION_MOVE, -ime.words(1))
        assertEquals(8 to 12, ime.input.selStart to ime.input.selEnd)
        assertEquals("uno dos tres", ime.text)
    }

    @Test
    fun `returning restores the starting selection`() {
        for (end in listOf(MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL)) {
            val ime = harness()
            ime.field("uno dos tres", 4, 7)
            ime.drag(Key.Type.DELETE, -ime.words(1), -ime.words(2), lift = false)
            // Lifted back at the start, or cancelled where it was.
            if (end == MotionEvent.ACTION_UP) ime.onDelete(MotionEvent.ACTION_MOVE, 0f)
            ime.onDelete(end, if (end == MotionEvent.ACTION_UP) 0f else -ime.words(2))
            assertEquals("uno dos tres", ime.text)
            assertEquals(4 to 7, ime.input.selStart to ime.input.selEnd)
        }
    }

    @Test
    fun `off by default`() {
        val ime = harness(on = false)
        ime.field("uno dos tres")
        ime.drag(Key.Type.DELETE, -ime.words(1), -ime.words(2))
        assertTrue(ime.text, ime.text == "uno dos tres" || ime.text == "uno dos tre")
        assertEquals(ime.input.selStart, ime.input.selEnd)
    }

    @Test
    fun `word lengths`() {
        assertEquals(4, Gestures.wordsLength("uno dos tres", 1))
        assertEquals(8, Gestures.wordsLength("uno dos tres", 2))
        assertEquals(5, Gestures.wordsLength("uno dos  ", 1))
        assertEquals(12, Gestures.wordsLength("uno dos tres", 5))
        assertEquals(0, Gestures.wordsLength("uno", 0))
    }

    @Test
    fun `word step is 18 dp`() {
        val ime = harness()
        ime.field("uno dos tres")
        ime.drag(Key.Type.DELETE, -ime.past(17f), lift = false)
        assertEquals(12 to 12, ime.selection)
        for ((dp, start) in listOf(18f to 8, 35f to 8, 36f to 4)) {
            ime.onDelete(MotionEvent.ACTION_MOVE, -ime.past(dp))
            assertEquals("$dp dp", start to 12, ime.selection)
        }
    }

    @Test
    fun `small drift back keeps the word`() {
        val ime = harness()
        ime.field("uno dos tres")
        ime.drag(Key.Type.DELETE, -ime.past(36f), lift = false)
        for ((dp, start) in listOf(29f to 4, 28f to 8, 11f to 8, 10f to 12, 36f to 4)) {
            ime.onDelete(MotionEvent.ACTION_MOVE, -ime.past(dp))
            assertEquals("$dp dp", start to 12, ime.selection)
        }
    }

    @Test
    fun `short slide is a tap`() {
        val ime = harness()
        val plate = ime.view.frame!!.keys[ime.index(Key.Type.DELETE)].plate
        // From the key's right edge the lift is still on it; from its left edge the finger leaves it.
        for ((x, left) in listOf(plate.right - 1 to "uno dos tre", plate.left + 1 to "uno dos tres")) {
            ime.field("uno dos tres")
            ime.touch(MotionEvent.ACTION_DOWN, 0, x, plate.centerY())
            ime.touch(MotionEvent.ACTION_MOVE, 0, x - ime.past(12f), plate.centerY())
            ime.touch(MotionEvent.ACTION_UP, 0, x - ime.past(12f), plate.centerY())
            assertEquals(left, ime.text)
        }
        assertEquals(12 to 12, ime.selection)

        // A hold that repeats, then slides: nothing more is deleted.
        ime.onDelete(MotionEvent.ACTION_DOWN, 0f)
        ime.advance(ViewConfiguration.getKeyRepeatTimeout() + 1L)
        val repeated = ime.text
        assertTrue(repeated, repeated.length < 12)
        ime.onDelete(MotionEvent.ACTION_MOVE, -ime.past(12f))
        ime.advance(ViewConfiguration.getKeyRepeatDelay() * 4L)
        ime.onDelete(MotionEvent.ACTION_UP, -ime.past(12f))
        assertEquals(repeated, ime.text)
    }

    @Test
    fun `sixteen words fit in one slide`() {
        val ime = harness()
        val text = List(40) { "ab" }.joinToString(" ")
        ime.field(text)
        val x = ime.view.frame!!.keys[ime.index(Key.Type.DELETE)].plate.centerX()
        ime.drag(Key.Type.DELETE, -x, lift = false)
        val selected = text.substring(ime.input.selStart).split(" ").size
        assertTrue("$selected words", selected >= 16)
    }

    @Test
    fun `addresses go part by part`() {
        val cases =
            mapOf(
                "ejemplo.com/blog/post" to listOf("ejemplo.com/blog/", "ejemplo.com/", "ejemplo.", ""),
                "ana.lopez@gmail.com" to listOf("ana.lopez@gmail.", "ana.lopez@", "ana.", ""),
                "https://ejemplo.com/a/b/c?id=3" to
                    listOf("https://ejemplo.com/a/b/c?id=", "https://ejemplo.com/a/b/c?", "https://ejemplo.com/a/b/", "")
            )
        for (variation in listOf(URL, EMAIL, PLAIN)) {
            val ime = harness(variation = variation)
            for ((address, left) in cases) {
                left.forEachIndexed { i, expected ->
                    ime.field(address)
                    ime.drag(Key.Type.DELETE, -ime.words(i + 1))
                    assertEquals("$address, ${i + 1} steps, variation $variation", expected, ime.text)
                }
            }
        }
    }

    @Test
    fun `words and addresses in one slide`() {
        val ime = harness()
        val text = "mira https://ejemplo.com/a/b/c?id=3 ya"
        val covered = listOf("ya", "3 ya", "id=3 ya", "c?id=3 ya", "https://ejemplo.com/a/b/c?id=3 ya", text)
        ime.field(text)
        ime.drag(Key.Type.DELETE, -ime.words(1), lift = false)
        for (steps in listOf(1, 2, 3, 4, 5, 6, 2)) {
            ime.onDelete(MotionEvent.ACTION_MOVE, -ime.words(steps))
            assertEquals("$steps steps", covered[steps - 1], text.substring(ime.input.selStart, ime.input.selEnd))
            assertEquals(text, ime.text)
        }
        ime.onDelete(MotionEvent.ACTION_UP, -ime.words(2))
        assertEquals(text.removeSuffix("3 ya"), ime.text)
    }

    @Test
    fun `address fields split every word`() {
        val ime = harness(variation = URL)
        for ((text, left) in listOf("bien-estar" to "bien-", "24/7" to "24/", "a=b" to "a=", "mejores cines" to "mejores ")) {
            ime.field(text)
            ime.drag(Key.Type.DELETE, -ime.words(1))
            assertEquals(left, ime.text)
        }
        ime.field("mejores cines")
        ime.drag(Key.Type.DELETE, -ime.words(2))
        assertEquals("", ime.text)
        // The same words in a text field go whole.
        val plain = harness()
        for (text in listOf("bien-estar", "24/7", "a=b")) {
            plain.field(text)
            plain.drag(Key.Type.DELETE, -plain.words(1))
            assertEquals(text, "", plain.text)
        }
    }

    @Test
    fun `passwords are never split`() {
        val variations =
            listOf(
                InputType.TYPE_TEXT_VARIATION_PASSWORD,
                InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
                InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            )
        for (variation in variations) {
            val ime = harness(variation = variation)
            ime.field("ana@casa.com")
            ime.drag(Key.Type.DELETE, -ime.words(1))
            assertEquals("variation $variation", "", ime.text)
        }
    }

    @Test
    fun `selection first, then parts`() {
        val ime = harness()
        ime.field("ejemplo.com/blog/post", 17, 21)
        ime.drag(Key.Type.DELETE, -ime.words(1), lift = false)
        assertEquals(17 to 21, ime.selection)
        ime.onDelete(MotionEvent.ACTION_MOVE, -ime.words(2))
        assertEquals(12 to 21, ime.selection)
        ime.onDelete(MotionEvent.ACTION_MOVE, 0f)
        ime.onDelete(MotionEvent.ACTION_UP, 0f)
        assertEquals(17 to 21, ime.selection)
        assertEquals("ejemplo.com/blog/post", ime.text)
    }

    @Test
    fun `long addresses`() {
        val ime = harness()
        val start = "https://ejemplo.com/"
        ime.field("ver " + start + "a/".repeat((1500 - start.length) / 2))
        ime.drag(Key.Type.DELETE, -ime.words(4))
        assertEquals("ver ", ime.text)
        ime.field(start + "a/".repeat((3000 - start.length) / 2))
        ime.drag(Key.Type.DELETE, -ime.words(4))
        assertEquals(3000 - Gestures.WORDS_LOOKBEHIND, ime.text.length)
    }

    private fun ImeHarness.onDelete(action: Int, dx: Float) {
        val key = view.frame!!.keys[index(Key.Type.DELETE)].plate
        touch(action, 0, key.centerX() + dx, key.centerY())
    }

    private val ImeHarness.selection get() = input.selStart to input.selEnd

    private companion object {
        const val PLAIN = InputType.TYPE_TEXT_VARIATION_NORMAL
        const val URL = InputType.TYPE_TEXT_VARIATION_URI
        const val EMAIL = InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
    }

    @Test
    fun `deletes from the typed position`() {
        val ime = harness()
        ime.field("")
        ime.type("uno")
        ime.tap(Key.Type.SPACE)
        ime.type("dos")
        ime.deliver()
        ime.tap(Key.Type.SPACE)
        ime.type("tres")
        ime.drag(Key.Type.DELETE, -ime.words(1))
        assertEquals("uno dos ", ime.text)
        // Typed before the gesture's own reports arrive.
        ime.type("y")
        ime.deliver()
        ime.type("a")
        assertEquals("uno dos ya", ime.text)
    }
}
