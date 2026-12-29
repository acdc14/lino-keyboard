package io.github.acdc14.lino.suggest

import android.text.InputType
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.layout.Key
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class CurrentWordTest {
    @Test
    fun `follows cursor`() {
        val ime = SuggestFixtures.harness()
        ime.input.set("cancio y casa")
        ime.selectionChanged(6)
        ime.idle()
        assertEquals("cancio", ime.service.word.word)
        assertEquals("cancio", ime.input.composing)
        assertEquals(listOf("cancio", "canción", "canciones"), ime.frame.strip.slots)
        ime.selectionChanged(13)
        ime.idle()
        assertEquals("casa", ime.input.composing)
        assertEquals("casa", ime.frame.strip.slots[0])
        // Inside a word, after a space, or with a selection: no word.
        for ((start, end) in listOf(2 to 2, 7 to 7, 0 to 6)) {
            ime.selectionChanged(start, end)
            ime.idle()
            assertEquals("", ime.service.word.word)
            assertNull(ime.input.composing)
            assertEquals(listOf("", "", ""), ime.frame.strip.slots)
        }
        // Typing at the end of a word the cursor moved to extends it.
        ime.selectionChanged(13)
        ime.type("s")
        assertEquals("cancio y casas", ime.text)
        assertEquals("casas", ime.input.composing)
    }

    @Test
    fun `external change resets`() {
        val ime = SuggestFixtures.harness()
        ime.type("cancio")
        ime.idle()
        assertEquals("cancio", ime.input.composing)
        // The app clears the field.
        ime.input.set("")
        ime.selectionChanged(0)
        ime.idle()
        assertEquals("", ime.service.word.word)
        assertNull(ime.input.composing)
        assertEquals(listOf("", "", ""), ime.frame.strip.slots)
        // The app writes other text: the word is the new one, with its own region.
        ime.type("cancio")
        ime.input.set("hola")
        ime.selectionChanged(4)
        ime.idle()
        assertEquals("hola", ime.input.composing)
        assertEquals(0, ime.input.composingStart)
        assertEquals("hola", ime.frame.strip.slots[0])
    }

    @Test
    fun `our own edits keep the word`() {
        val ime = SuggestFixtures.harness()
        ime.type("can")
        ime.selectionChanged()
        assertEquals("can", ime.service.word.word)
        assertEquals("can", ime.input.composing)
        ime.tap(Key.Type.DELETE)
        assertEquals("ca", ime.input.composing)
        ime.tap(Key.Type.DELETE)
        ime.tap(Key.Type.DELETE)
        assertEquals("", ime.text)
        assertNull(ime.input.composing)
        ime.type("hola")
        ime.tap(Key.Type.SPACE)
        assertEquals("hola ", ime.text)
        assertNull(ime.input.composing)
        ime.selectionChanged()
        assertEquals("", ime.service.word.word)
        // Back over the space: the word before the cursor is current again.
        ime.tap(Key.Type.DELETE)
        ime.selectionChanged()
        assertEquals("hola", ime.input.composing)
    }

    @Test
    fun `no word while the emoji panel is open`() {
        val ime = SuggestFixtures.harness()
        ime.type("hola")
        ime.openEmoji()
        // The editor reports the cursor after the finished word: it stays plain text.
        ime.selectionChanged()
        ime.idle()
        assertEquals("", ime.service.word.word)
        assertNull(ime.input.composing)
        assertEquals(listOf("", "", ""), ime.frame.strip.slots)
    }

    @Test
    fun `word characters`() {
        assertEquals("don't", Words.endingAt("I don't", null))
        assertEquals("hola", Words.endingAt("'hola", ""))
        assertEquals("", Words.endingAt("hola ", ""))
        assertEquals("", Words.endingAt("ho", "la"))
        assertEquals("ho", Words.endingAt("ho", "."))
        assertEquals(false, Words.extends("", "'"))
        assertEquals(true, Words.extends("don", "'"))
        assertEquals(false, Words.extends("abc", "1"))
    }

    @Test
    fun `late report keeps the word`() {
        val info = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT
            initialSelStart = 0
            initialSelEnd = 0
        }
        val ime = SuggestFixtures.harness(info)
        ime.type("uno")
        ime.tap(Key.Type.SPACE)
        ime.type("d")
        ime.idle()
        val strip = ime.frame.strip.slots.toList()
        // All but the report of the "d": the last one says the cursor is after "uno ".
        ime.deliver(ime.input.reports.size - 1)
        ime.idle()
        assertEquals("d", ime.service.word.word)
        assertEquals(4 to 5, ime.input.composingStart to ime.input.composingEnd)
        assertEquals(strip, ime.frame.strip.slots)
    }

    private fun field(start: Int = 0) = EditorInfo().apply {
        inputType = InputType.TYPE_CLASS_TEXT
        initialSelStart = start
        initialSelEnd = start
    }

    /** Taps [keys], the app reporting after each one. */
    private fun ImeHarness.typeReported(keys: String) = keys.forEach {
        if (it == ' ') tap(Key.Type.SPACE) else type(it.toString())
        deliver()
    }

    @Test
    fun `hiding the keyboard keeps the word`() {
        for (reports in listOf("before", "after", "never")) {
            for ((key, expected) in listOf(" " to "hola casa ", "s" to "hola casas", "<" to "hola cas")) {
                val info = field()
                val ime = SuggestFixtures.harness(info)
                ime.typeReported("hola casa")
                ime.service.onFinishInputView(false)
                assertNull(ime.input.composing)
                if (reports == "before") {
                    ime.deliver()
                    assertNull("nothing composes while hidden", ime.input.composing)
                }
                ime.service.onStartInputView(info, false)
                if (reports == "after") ime.deliver()
                if (key == "<") ime.tap(Key.Type.DELETE) else ime.typeKey(key)
                assertEquals("reports $reports, key '$key'", expected, ime.text)
                if (key == "s") assertEquals("casas", ime.service.word.word)
            }
        }
    }

    private fun ImeHarness.typeKey(key: String) = if (key == " ") tap(Key.Type.SPACE) else type(key)

    @Test
    fun `a restarted view keeps the word`() {
        for (restarting in listOf(false, true)) {
            val info = field(start = 5)
            val ime = SuggestFixtures.harness(info)
            ime.input.open("hola ", 5)
            ime.typeReported("casa")
            // A rotation starts the view again with the same info; the app's restart brings a new one.
            ime.service.onStartInputView(if (restarting) field(start = 9) else info, restarting)
            ime.deliver()
            assertEquals("casa", ime.input.composing)
            ime.type("s")
            assertEquals("restarting $restarting", "hola casas", ime.text)
            assertEquals("casas", ime.service.word.word)
        }
    }
}
