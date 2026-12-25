package io.github.acdc14.lino.glide

import android.text.InputType
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.learning.FakeLearnedWords
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.suggest.SuggestFixtures.tapStripSlot
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** glide/R4. */
@RunWith(RobolectricTestRunner::class)
class GlideWritingTest {
    @Test
    fun `spaces between glided words`() {
        val ime = glideHarness()
        ime.glide("hola")
        ime.deliver()
        ime.glide("mundo")
        ime.deliver()
        ime.tap(".")
        assertEquals("hola mundo.", ime.text)

        ime.clear()
        ime.glide("casa")
        assertEquals("casa", ime.input.composing)
        ime.tap("s")
        assertEquals("a tapped letter goes on with the word", "casas", ime.text)
        ime.tap(Key.Type.SPACE)
        ime.glide("de")
        assertEquals("no second space", "casas de", ime.text)

        // Nor does a word typed before it end up joined.
        ime.clear()
        ime.type("a")
        ime.glide("casa")
        assertEquals("a casa", ime.text)
    }

    @Test
    fun `case follows shift`() {
        val ime = glideHarness()
        ime.tap(Key.Type.SHIFT)
        ime.glide("hola")
        assertEquals("Hola", ime.text)
        ime.glide("mundo")
        assertEquals("shift turned off", "Hola mundo", ime.text)

        ime.clear()
        ime.tap(Key.Type.SHIFT)
        ime.tap(Key.Type.SHIFT)
        ime.glide("hola")
        ime.glide("mundo")
        assertEquals("HOLA MUNDO", ime.text)

        fun caps(flag: Int) = glideHarness(EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT or flag })
        val sentence = caps(InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
        sentence.glide("hola")
        sentence.glide("mundo")
        assertEquals("Hola mundo", sentence.text)
        val words = caps(InputType.TYPE_TEXT_FLAG_CAP_WORDS)
        words.glide("hola")
        words.glide("mundo")
        assertEquals("Hola Mundo", words.text)
    }

    @Test
    fun `alternatives replace the word`() {
        val ime = glideHarness { prefs.putString(SettingsRepository.KEY_AUTOCORRECT, "true") }
        ime.glide("lama")
        assertEquals("llama", ime.text)
        assertEquals(listOf("llama", "lama", ""), ime.frame.strip.slots)
        assertEquals("nothing pending", -1, ime.frame.strip.highlighted)
        ime.tapStripSlot(1)
        assertEquals("lama ", ime.text)
        ime.deliver()
        ime.glide("casa")
        assertEquals("lama casa", ime.text)

        // Shift reaches the alternatives; another letter brings the usual suggestions back.
        ime.clear()
        ime.tap(Key.Type.SHIFT)
        ime.glide("lama")
        assertEquals(listOf("Llama", "Lama", ""), ime.frame.strip.slots)
        ime.tap(Key.Type.DELETE)
        ime.type("cas")
        ime.idle()
        assertEquals("casa", ime.frame.strip.slots[1])
    }

    @Test
    fun `delete removes the glided word`() {
        val ime = glideHarness()
        ime.type("hola ")
        ime.glide("mundo")
        ime.tap(Key.Type.DELETE)
        assertEquals("hola ", ime.text)
        ime.deliver()
        ime.tap(Key.Type.DELETE)
        assertEquals("hola", ime.text)

        ime.clear()
        ime.glide("hola")
        ime.glide("mundo")
        ime.tap(Key.Type.DELETE)
        assertEquals("the space it added goes too", "hola", ime.text)
        ime.deliver()
        ime.tap(Key.Type.DELETE)
        assertEquals("then as always", "hol", ime.text)

        ime.clear()
        ime.glide("casa")
        ime.tap("s")
        ime.tap(Key.Type.DELETE)
        ime.tap(Key.Type.DELETE)
        assertEquals("only right after the glide", "cas", ime.text)
    }

    @Test
    fun `no result writes nothing`() {
        val ime = glideHarness()
        ime.glide("qpqp")
        assertEquals("", ime.text)
        assertEquals(listOf("", "", ""), ime.frame.strip.slots)
        ime.type("casa ")
        ime.glide("qpqp")
        assertEquals("casa ", ime.text)
        assertEquals(listOf("", "", ""), ime.frame.strip.slots)
    }

    /** Autocorrect on: the word typed before is ended as with any space, and the glided one is left alone. */
    @Test
    fun `the word before ends as usual`() {
        val ime = glideHarness { prefs.putString(SettingsRepository.KEY_AUTOCORRECT, "true") }
        ime.type("hoka")
        ime.idle()
        ime.glide("mundo")
        assertEquals("hola mundo", ime.text)
        ime.tap(Key.Type.SPACE)
        assertEquals("hola mundo ", ime.text)

        ime.clear()
        ime.type("hoka")
        ime.idle()
        ime.glide("mundo")
        ime.tap(Key.Type.DELETE)
        assertEquals("the glided word goes, the correction stays", "hola", ime.text)
    }

    @Test
    fun `glided words count as typed`() {
        val store = FakeLearnedWords()
        val ime = glideHarness {
            learnedStore = { store }
            prefs.putString(SettingsRepository.KEY_LEARNING, "automatic")
        }
        ime.type("zorblat")
        ime.glide("casa")
        ime.tap(Key.Type.SPACE)
        ime.tap("a")
        ime.idle()
        assertEquals("zorblat casa a", ime.text)
        // The one the dictionary lacks is learned, ended by the glide's own space.
        assertEquals(mapOf("zorblat" to 1), store.counts("es"))
    }

    @Test
    fun `the language decides the words`() {
        val ime = glideHarness(languages = listOf("es", "en"))
        // Whichever comes first, then the other.
        repeat(2) {
            val (own, other) = if (ime.service.languages.current == "es") "mundo" to "world" else "world" to "mundo"
            ime.clear()
            ime.glide(own)
            assertEquals(own, ime.text)
            ime.clear()
            ime.glide(other)
            assertEquals("", ime.text)
            ime.view.onNextLanguage()
            ime.idle()
        }
    }
}
