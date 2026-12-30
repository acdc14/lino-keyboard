package io.github.acdc14.lino.suggest

import android.text.InputType
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.dictionary.Dictionary
import io.github.acdc14.lino.dictionary.DictionaryBuilder
import io.github.acdc14.lino.dictionary.DictionaryBuilder.Entry
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.ime.LinoInputMethodService
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.learning.FakeLearnedWords
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.suggest.SuggestFixtures.holdStripSlot
import io.github.acdc14.lino.suggest.SuggestFixtures.tapStripSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The cursor inside a word already written (suggestions/R13). */
@RunWith(RobolectricTestRunner::class)
class TappedWordTest {
    private val dictionary =
        DictionaryBuilder.build(
            "en",
            listOf(Entry("the", 222, false), Entry("world", 200, false), Entry("hola", 170, false), Entry("gato", 150, false)),
            Dictionary.BUDGET_BYTES
        )

    private fun harness(configure: LinoInputMethodService.() -> Unit = {}): ImeHarness {
        val info = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT
            initialSelStart = 0
            initialSelEnd = 0
        }
        return SuggestFixtures.harness(info, "en") {
            dictionarySource = { dictionary }
            configure()
        }
    }

    /** The field has [marked] without its "|", and the user taps where the "|" is. */
    private fun ImeHarness.tapAt(marked: String) {
        appSets(marked.replace("|", ""))
        deliver()
        tapField(marked.indexOf('|'))
        deliver()
        idle()
    }

    /** The field with "|" at the cursor. */
    private val ImeHarness.marked get() = StringBuilder(text).insert(input.selStart, "|").toString()

    private val ImeHarness.slots get() = frame.strip.slots
    private val empty = listOf("", "", "")

    @Test
    fun `the whole word gets suggestions`() {
        val ime = harness()
        for (at in 5..8) {
            ime.tapAt(StringBuilder("uno wrold dos").insert(at, "|").toString())
            assertEquals("at $at", "wrold", ime.slots[0])
            assertTrue("at $at: ${ime.slots}", "world" in ime.slots)
            assertNull(ime.input.composing)
            assertEquals("", ime.service.word.word)
        }
    }

    @Test
    fun `a pick replaces the whole word`() {
        val cases =
            listOf(
                "uno wr|old dos" to "uno world |dos",
                "wrol|d" to "world |",
                "(w|rold)" to "(world|)",
                "wr|old\ndos" to "world|\ndos",
                "'wr|old'" to "'world|'"
            )
        val ime = harness()
        for ((before, after) in cases) {
            ime.tapAt(before)
            ime.tapStripSlot(ime.slots.indexOf("world"))
            assertEquals(before, after, ime.marked)
            assertNull(ime.input.composing)
        }
        // The left slot keeps the word.
        ime.tapAt("uno wr|old dos")
        ime.tapStripSlot(0)
        assertEquals("uno wrold |dos", ime.marked)
    }

    @Test
    fun `editing inside follows the word`() {
        val ime = harness()
        ime.tapAt("ho|a")
        assertEquals("hoa", ime.slots[0])
        // The strip follows without waiting for the app's report, and again with it.
        fun check(marked: String, word: String) {
            repeat(2) {
                ime.idle()
                assertEquals(marked, ime.marked)
                assertEquals(marked, word, ime.slots[0])
                assertNull(ime.input.composing)
                assertEquals("", ime.service.word.word)
                ime.deliver()
            }
        }
        ime.type("l")
        check("hol|a", "hola")
        ime.tap(Key.Type.DELETE)
        check("ho|a", "hoa")
        ime.tap(Key.Type.DELETE)
        check("h|a", "ha")
        ime.tap(Key.Type.DELETE)
        check("|a", "")
        assertEquals(empty, ime.slots)
        // A delete that joins two words leaves the cursor inside one, before any report.
        ime.tapAt("ho |la")
        ime.tap(Key.Type.DELETE)
        ime.type("x")
        check("hox|la", "hoxla")
    }

    @Test
    fun `nothing is corrected or learned inside a word`() {
        val learned = FakeLearnedWords(language = "en")
        val ime = harness {
            learnedStore = { learned }
            prefs.putString(SettingsRepository.KEY_AUTOCORRECT, "true")
            prefs.putString(SettingsRepository.KEY_LEARNING, "automatic")
        }
        val separators = listOf<() -> Unit>({ ime.tap(Key.Type.SPACE) }, { ime.type(".") }, { ime.tap(Key.Type.ENTER) })
        for (typed in listOf("teh", "zorblat")) {
            for (separator in separators) {
                ime.tapAt("ho|la")
                for (c in typed) {
                    ime.type(c.toString())
                    ime.idle()
                    assertEquals("no pending mark", -1, ime.frame.strip.highlighted)
                }
                separator()
                ime.idle()
                assertTrue(ime.text, ime.text.startsWith("ho$typed") && ime.text.endsWith("la"))
                // The next action would learn it.
                ime.type("x")
            }
        }
        // The same over a selected part of the word.
        for (typed in listOf("teh", "zorblat")) {
            ime.tapAt("ho|xxla")
            ime.input.setSelection(2, 4)
            ime.deliver()
            ime.idle()
            ime.type(typed.take(1))
            assertEquals("", ime.service.word.word)
            ime.type(typed.drop(1))
            ime.idle()
            assertEquals("ho${typed}la", ime.slots[0])
            ime.tap(Key.Type.SPACE)
            ime.idle()
            assertEquals("ho$typed |la", ime.marked)
            ime.type("x")
        }
        assertEquals(emptyList<String>(), learned.rows.map { it.word })
    }

    @Test
    fun `start and selection offer nothing`() {
        val ime = harness()
        ime.tapAt("uno |wrold")
        assertEquals(empty, ime.slots)
        ime.type("x")
        assertEquals("uno x|wrold", ime.marked)
        assertEquals("x", ime.service.word.word)
        assertEquals("x", ime.input.composing)
        ime.tapAt("uno wr|old")
        assertEquals("wrold", ime.slots[0])
        ime.input.setSelection(5, 7)
        ime.deliver()
        ime.idle()
        assertEquals(empty, ime.slots)
    }

    @Test
    fun `a stale pick changes nothing`() {
        val changes =
            mapOf<String, ImeHarness.() -> Unit>(
                "the app changes the word" to { input.set("uno wrolds dos", 6) },
                "the cursor leaves it" to { input.setSelection(2, 2) },
                "part of it is selected" to { input.setSelection(6, 8) }
            )
        for ((name, change) in changes) {
            val ime = harness()
            ime.tapAt("uno wr|old dos")
            val slot = ime.slots.indexOf("world")
            ime.change()
            val before = ime.marked
            // The report hasn't arrived: the strip still offers it.
            ime.tapStripSlot(slot)
            assertEquals(name, before, ime.marked)
        }
        // The report arrived, at the end of another word, and its suggestions haven't yet.
        val ime = harness()
        ime.tapAt("uno wr|old dos")
        val slot = ime.slots.indexOf("world")
        ime.input.setSelection(13, 13)
        ime.deliver()
        assertEquals("dos", ime.service.word.word)
        ime.tapStripSlot(slot)
        assertEquals("uno wrold dos|", ime.marked)
    }

    @Test
    fun `no emoji or add inside a word`() {
        val learned = FakeLearnedWords(language = "en")
        val ime = harness {
            learnedStore = { learned }
            prefs.putString(SettingsRepository.KEY_LEARNING, "manual")
        }
        for (marked in listOf("ga|to", "zorb|lat")) {
            ime.tapAt(marked)
            assertEquals(marked.replace("|", ""), ime.slots[0])
            assertNull(ime.frame.strip.emoji)
            assertEquals(AddState.NONE, ime.frame.strip.addState)
            ime.holdStripSlot(0)
            ime.idle()
            assertEquals(emptyList<String>(), learned.rows.map { it.word })
            assertEquals(marked, ime.marked)
        }
    }
}
