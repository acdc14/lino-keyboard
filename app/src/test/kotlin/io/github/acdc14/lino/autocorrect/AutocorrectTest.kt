package io.github.acdc14.lino.autocorrect

import android.text.InputType
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.dictionary.Dictionary
import io.github.acdc14.lino.dictionary.DictionaryBuilder
import io.github.acdc14.lino.dictionary.DictionaryBuilder.Entry
import io.github.acdc14.lino.emoji.EmojiPanelView
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.ime.LinoInputMethodService
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.learning.FakeLearnedWords
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.suggest.SuggestFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class AutocorrectTest {
    private fun harness(
        language: String,
        on: Boolean = true,
        info: EditorInfo = ImeHarness.textField(),
        configure: LinoInputMethodService.() -> Unit = {}
    ) = SuggestFixtures.harness(info, language) {
        if (on) prefs.putString(SettingsRepository.KEY_AUTOCORRECT, "true")
        configure()
    }

    /** Types [word], lets its lookup arrive, then a space. */
    private fun ImeHarness.word(word: String) {
        type(word)
        idle()
        tap(Key.Type.SPACE)
    }

    @Test
    fun `restores missing accent`() {
        val ime = harness("es")
        ime.word("cancion")
        assertEquals("canción ", ime.text)
        // Capitalized typing keeps its case; punctuation is a separator too.
        ime.tap(Key.Type.SHIFT)
        ime.type("cancion")
        ime.idle()
        ime.type(".")
        assertEquals("canción Canción.", ime.text)
    }

    @Test
    fun `fixes transposition`() {
        val ime = harness("en")
        ime.type("teh")
        ime.idle()
        // The pending correction is marked in the center slot.
        assertEquals(listOf("teh", "the", "ten"), ime.frame.strip.slots)
        assertEquals(1, ime.frame.strip.highlighted)
        ime.tap(Key.Type.SPACE)
        assertEquals("the ", ime.text)
        assertEquals(-1, ime.frame.strip.highlighted)
    }

    @Test
    fun `known word untouched`() {
        val ime = harness("es")
        ime.word("casa")
        assertEquals("casa ", ime.text)
        val en = SuggestFixtures.dictionary("en")
        assertNull(Autocorrect.correction(en, "ten"))
        // A typed accent the dictionary lacks still counts as the word.
        assertNull(Autocorrect.correction(SuggestFixtures.dictionary("es"), "cása"))
    }

    @Test
    fun `no confident candidate no change`() {
        val ime = harness("en")
        ime.word("xqzt")
        assertEquals("xqzt ", ime.text)
        val en = SuggestFixtures.dictionary("en")
        assertNull("not only letters", Autocorrect.correction(en, "abc123"))
        assertNull("too far for a short word", Autocorrect.correction(en, "thxy"))
        // Before the lookup arrives there is nothing to apply.
        val early = harness("en")
        early.type("teh")
        early.tap(Key.Type.SPACE)
        assertEquals("teh ", early.text)
    }

    /** The characters that make the letters after them a fragment, and some that don't (autocorrect/R2). */
    private val joiners = listOf("5", "@", "#", "_", "/", "\\", "-")
    private val openers = listOf(" ", "(", "\"", "'", "🐱")

    @Test
    fun `a fragment is never corrected`() {
        for (before in joiners + openers) {
            val ime = harness("en")
            ime.input.set(before)
            ime.selectionChanged()
            ime.type("teh")
            ime.idle()
            val fragment = before in joiners
            assertEquals(before, if (fragment) -1 else 1, ime.frame.strip.highlighted)
            assertEquals("the strip still offers words after $before", "teh", ime.frame.strip.slots.first())
            ime.tap(Key.Type.SPACE)
            assertEquals(if (fragment) "${before}teh " else "${before}the ", ime.text)
            // The next word is one again.
            ime.word("teh")
            assertTrue(ime.text, ime.text.endsWith(" the "))
        }
    }

    @Test
    fun `a fragment picked up is never corrected`() {
        for (before in joiners + openers) {
            val fragment = before in joiners
            val expected = if (fragment) "${before}teh " else "${before}the "
            val opened = harness("en")
            opened.input.open("${before}teh", Int.MAX_VALUE)
            val info =
                ImeHarness.textField().apply {
                    initialSelStart = opened.text.length
                    initialSelEnd = initialSelStart
                }
            opened.service.onStartInput(info, false)
            opened.service.onStartInputView(info, false)
            opened.idle()
            assertEquals("$before opened", if (fragment) -1 else 1, opened.frame.strip.highlighted)
            opened.tap(Key.Type.SPACE)
            assertEquals(expected, opened.text)

            val panel = harness("en")
            panel.input.set(before)
            panel.selectionChanged()
            panel.type("te")
            panel.openEmoji()
            panel.tapPanel(EmojiPanelView.Kind.LETTERS)
            panel.type("h")
            panel.idle()
            panel.tap(Key.Type.SPACE)
            assertEquals("a panel in the middle", expected, panel.text)

            // The cursor jumps from one to the other: the same letters, not the same word.
            val jump = harness("en")
            jump.input.set("teh ${before}teh")
            jump.selectionChanged()
            jump.idle()
            jump.tapField(3)
            jump.deliver()
            jump.idle()
            assertEquals("$before then a word", 1, jump.frame.strip.highlighted)
            jump.tapField(jump.text.length)
            jump.deliver()
            jump.idle()
            assertEquals("a word then $before", if (fragment) -1 else 1, jump.frame.strip.highlighted)
        }
    }

    @Test
    fun `letters over a selected end are a fragment`() {
        for (before in listOf("5ab", "#ab", "ab", "5''")) {
            val ime = harness("en")
            ime.input.set("${before}cd", before.length, before.length + 2)
            ime.selectionChanged(before.length, before.length + 2)
            ime.word("teh")
            assertEquals("${before}teh ", ime.text)
        }
    }

    @Test
    fun `off does nothing`() {
        val ime = harness("en", on = false)
        ime.type("teh")
        ime.idle()
        assertEquals(-1, ime.frame.strip.highlighted)
        ime.tap(Key.Type.SPACE)
        assertEquals("teh ", ime.text)
    }

    @Test
    fun `delete undoes and sticks`() {
        val ime = harness("en")
        ime.word("teh")
        assertEquals("the ", ime.text)
        ime.tap(Key.Type.DELETE)
        assertEquals("teh ", ime.text)
        ime.tap(Key.Type.SPACE)
        assertEquals("teh  ", ime.text)
        // Back into the word: it stays as typed in this field.
        ime.input.set("teh")
        ime.selectionChanged()
        ime.idle()
        assertEquals(-1, ime.frame.strip.highlighted)
        ime.tap(Key.Type.SPACE)
        assertEquals("teh ", ime.text)
        // A new field forgets it.
        ime.service.onStartInputView(ImeHarness.textField(), false)
        ime.input.set("")
        ime.word("teh")
        assertEquals("the ", ime.text)
    }

    @Test
    fun `off in email url and no-suggestion fields`() {
        for (variation in listOf(
            InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_URI,
            InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        )) {
            val ime = harness("en", info = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT or variation })
            ime.word("teh")
            assertEquals("teh ", ime.text)
        }
    }

    @Test
    fun `thresholds table`() {
        val dictionary =
            Dictionary.read(
                DictionaryBuilder.build(
                    "en",
                    listOf(
                        Entry("beautiful", 129, false),
                        Entry("because", 200, false),
                        Entry("rare", 40, false),
                        Entry("a", 250, false),
                        Entry("cat", 150, false),
                        Entry("cut", 145, false),
                        Entry("damn", 200, true),
                        Entry("mas", 142, false),
                        Entry("más", 186, false),
                        Entry("solo", 155, false),
                        Entry("sólo", 162, false)
                    ),
                    Dictionary.BUDGET_BYTES
                ),
                "en"
            ).let { (it as Dictionary.Result.Loaded).dictionary }
        val cases =
            mapOf(
                "beatiful" to "beautiful",
                "BEAUTIFULL" to "BEAUTIFUL",
                "becuase" to "because",
                "rate" to null, // rare is not frequent enough
                "cbt" to null, // cat and cut too close to choose
                "dsmn" to null, // offensive words are never the correction
                "mas" to "más", // the plain form is clearly rarer
                "solo" to null, // both forms are common
                "ca" to null, // too short for edits
                "x" to null
            )
        for ((typed, expected) in cases) assertEquals(typed, expected, Autocorrect.correction(dictionary, typed))
    }

    @Test
    fun `never corrects to an offensive word`() {
        val flagged =
            DictionaryBuilder.build(
                "es",
                listOf(Entry("zurubio", 200, true), Entry("balcón", 200, true), Entry("casa", 180, false)),
                Dictionary.BUDGET_BYTES
            )
        for (shown in listOf("false", "true")) {
            val ime =
                harness("es") {
                    dictionarySource = { flagged }
                    prefs.putString(SettingsRepository.KEY_OFFENSIVE_WORDS, shown)
                }
            ime.word("zurubo")
            ime.word("balcon")
            assertEquals("zurubo balcon ", ime.text)
        }
    }

    @Test
    fun `suggested corrections change nothing by themselves`() {
        for ((on, expected) in listOf(false to "thf ", true to "the ")) {
            val ime = harness("en", on)
            ime.type("thf")
            ime.idle()
            assertTrue("the" in ime.frame.strip.slots)
            ime.tap(Key.Type.SPACE)
            assertEquals(expected, ime.text)
        }
    }

    @Test
    fun `learned words are not corrected`() {
        val store = FakeLearnedWords("teh" to 5, "Lino" to 3, "tem" to 4, language = "en")
        val ime =
            harness("en") {
                learnedStore = { store }
                prefs.putString(SettingsRepository.KEY_LEARNING, "automatic")
            }
        ime.word("teh")
        ime.tap(Key.Type.SHIFT)
        ime.word("lino")
        assertEquals("teh Lino ", ime.text)
        // Stored but under its threshold (5: one edit from "ten" and "the") is not learned yet: corrected as before.
        ime.word("tem")
        assertEquals("teh Lino ten ", ime.text)
    }

    @Test
    fun `a word split by a panel is corrected whole`() {
        fun field() = ImeHarness.textField().apply {
            initialSelStart = 0
            initialSelEnd = 0
        }

        fun ImeHarness.split(start: String, end: String) {
            type(start)
            openEmoji()
            tapPanel(EmojiPanelView.Kind.LETTERS)
            word(end)
        }
        val ime = harness("en", info = field())
        ime.split("te", "h")
        assertEquals("the ", ime.text)

        val learned = FakeLearnedWords(language = "en")
        val learning =
            harness("en", on = false, info = field()) {
                learnedStore = { learned }
                prefs.putString(SettingsRepository.KEY_LEARNING, "automatic")
            }
        learning.split("zorb", "lat")
        // The next action learns it.
        learning.type("x")
        assertEquals("zorblat x", learning.text)
        assertEquals(listOf("zorblat"), learned.rows.map { it.word })
    }

    @Test
    fun `flagged fields follow the setting`() {
        val info = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS }
        val ime = harness("en", info = info) { prefs.putString(SettingsRepository.KEY_ALWAYS_SUGGESTIONS, "true") }
        ime.word("teh")
        assertEquals("the ", ime.text)
        ime.tap(Key.Type.DELETE)
        assertEquals("teh ", ime.text)
        ime.input.set("5")
        ime.selectionChanged()
        ime.word("teh")
        assertEquals("5teh ", ime.text)
        ime.input.set("")
        ime.setting(SettingsRepository.KEY_AUTOCORRECT, "false", info)
        ime.word("teh")
        assertEquals("teh ", ime.text)
    }
}
