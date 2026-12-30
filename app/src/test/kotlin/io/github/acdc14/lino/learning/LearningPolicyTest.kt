package io.github.acdc14.lino.learning

import android.text.InputType
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.dictionary.Dictionary
import io.github.acdc14.lino.dictionary.DictionaryBuilder
import io.github.acdc14.lino.glide.GlideFixtures
import io.github.acdc14.lino.glide.GlideKeys
import io.github.acdc14.lino.glide.PathRecognizer
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.suggest.AddState
import io.github.acdc14.lino.suggest.SuggestFixtures
import io.github.acdc14.lino.suggest.SuggestFixtures.holdStripSlot
import io.github.acdc14.lino.suggest.SuggestFixtures.tapStripSlot
import io.github.acdc14.lino.suggest.SuggestionStripView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LearningPolicyTest {
    private fun harness(
        store: FakeLearnedWords,
        mode: LearningMode? = LearningMode.AUTOMATIC,
        info: EditorInfo = ImeHarness.textField(),
        language: String = "es"
    ) = SuggestFixtures.harness(info, language) {
        learnedStore = { store }
        mode?.let { prefs.putString(SettingsRepository.KEY_LEARNING, it.name.lowercase()) }
    }

    /** Types [word] and waits for its lookup, so the strip shows it. */
    private fun ImeHarness.typed(word: String): List<String> {
        type(word)
        idle()
        return frame.strip.slots
    }

    /** Deletes the current word key by key. */
    private fun ImeHarness.clear(word: String) = repeat(word.length) { tap(Key.Type.DELETE) }

    /** Types [word] and a space, then a letter it deletes: that next action shows the word wasn't undone. */
    private fun ImeHarness.commit(word: String, capitalized: Boolean = false) {
        if (capitalized) tap(Key.Type.SHIFT)
        type(word)
        idle()
        tap(Key.Type.SPACE)
        type("x")
        tap(Key.Type.DELETE)
    }

    @Test
    fun `off by default learns nothing`() {
        val store = FakeLearnedWords()
        val ime = harness(store, mode = null)
        repeat(3) { ime.commit("zorblat") }
        assertTrue(store.rows.isEmpty())
        // Turned off with words stored: they are kept but not suggested (learning/R1).
        val kept = FakeLearnedWords("zorblat" to 5)
        val off = harness(kept, mode = LearningMode.OFF)
        assertEquals(listOf("zor", "", ""), off.typed("zor"))
        assertEquals(5, kept.count("zorblat"))
    }

    @Test
    fun `a fragment is never learned`() {
        for (before in listOf("5", "@", "#", "_", "/", "\\", "-")) {
            val store = FakeLearnedWords()
            val ime = harness(store)
            repeat(3) {
                ime.input.set(before)
                ime.selectionChanged()
                ime.commit("zorblat")
            }
            assertEquals(before, emptyList<String>(), store.rows.map { it.word })
            // Neither half of a hyphenated word, whichever ends first.
            repeat(3) {
                ime.input.set("zorblat-krimt")
                ime.selectionChanged()
                ime.tap(Key.Type.SPACE)
                ime.type("x")
                ime.tap(Key.Type.DELETE)
                ime.input.set("zorblat-krimt", "zorblat".length)
                ime.selectionChanged()
                ime.idle()
                ime.tapStripSlot(0)
                ime.type("x")
                ime.tap(Key.Type.DELETE)
                // Cut by a space right before the hyphen.
                ime.input.set("zorblat-krimt", "zorblat".length)
                ime.selectionChanged()
                ime.tap(Key.Type.SPACE)
                ime.type("x")
                ime.tap(Key.Type.DELETE)
            }
            assertEquals("hyphenated", emptyList<String>(), store.rows.map { it.word })
            repeat(3) {
                ime.input.set("${before}abcd", 3, 5)
                ime.selectionChanged(3, 5)
                ime.commit("zorblat")
            }
            assertEquals("over the selected end", emptyList<String>(), store.rows.map { it.word })
            ime.input.set("")
            ime.selectionChanged()
            ime.commit("zorblat")
            assertEquals(1, store.count("zorblat"))
        }
    }

    @Test
    fun `offensive words are never learned`() {
        for (shown in listOf(false, true)) {
            val store = FakeLearnedWords()
            val ime = harness(store)
            ime.setting(SettingsRepository.KEY_OFFENSIVE_WORDS, "$shown")
            repeat(5) { ime.commit("zurubio") }
            assertTrue(store.rows.isEmpty())
            ime.typed("zurubio")
            assertEquals(AddState.NONE, ime.frame.strip.addState)
        }
    }

    @Test
    fun `manual mode learns only by hand`() {
        val store = FakeLearnedWords()
        val ime = harness(store, mode = LearningMode.MANUAL)
        repeat(3) { ime.commit("zorblat") }
        assertTrue(store.rows.isEmpty())
        // Stored words at their threshold are suggested; typing them doesn't count (learning/R1).
        val kept = FakeLearnedWords("Lino" to 3)
        val manual = harness(kept, mode = LearningMode.MANUAL)
        assertEquals("Lino", manual.typed("li")[1])
        manual.clear("li")
        manual.commit("lino")
        assertEquals(3, kept.count("Lino"))
    }

    @Test
    fun `learned word joins suggestions`() {
        val store = FakeLearnedWords()
        val ime = harness(store)
        ime.commit("lino", capitalized = true)
        ime.commit("lino", capitalized = true)
        assertEquals(2, store.count("Lino"))
        // Twice is not enough to suggest it.
        ime.tap(Key.Type.SHIFT)
        assertEquals(listOf("Li", "", ""), ime.typed("li"))
        ime.clear("li")
        ime.commit("lino", capitalized = true)
        assertEquals(3, store.count("Lino"))
        ime.tap(Key.Type.SHIFT)
        assertEquals("Lino", ime.typed("li")[1])
        // Lowercase typing counts towards the stored form; dictionary words are never stored.
        ime.clear("li")
        ime.commit("lino")
        ime.commit("casa")
        assertEquals(4, store.count("Lino"))
        assertEquals(listOf("Lino"), store.rows.map { it.word })
    }

    @Test
    fun `deleted word is not relearned`() {
        val store = FakeLearnedWords()
        val ime = harness(store)
        repeat(3) { ime.commit("zorblat") }
        assertEquals("zorblat", ime.typed("zorb")[1])
        ime.clear("zorb")
        // Deleted in settings; the keyboard reads the words again when it next shows.
        store.delete(store.rows.single())
        ime.service.suggestions.setLearning(LearningMode.AUTOMATIC)
        repeat(5) { ime.commit("zorblat") }
        assertTrue(store.rows.isEmpty())
        assertFalse("zorblat" in ime.typed("zorb"))
    }

    @Test
    fun `deletion covers case forms in its language`() {
        val store = FakeLearnedWords("Lino" to 3)
        val ime = harness(store)
        store.delete(store.rows.single())
        ime.service.suggestions.setLearning(LearningMode.AUTOMATIC)
        ime.commit("lino")
        ime.commit("lino", capitalized = true)
        for (c in "LINO") {
            ime.tap(Key.Type.SHIFT)
            ime.type(c.lowercase())
        }
        ime.idle()
        ime.tap(Key.Type.SPACE)
        ime.commit("linoo")
        assertTrue("LINO" in ime.text)
        assertEquals(listOf("linoo"), store.rows.map { it.word })
        val english = harness(store, language = "en")
        english.commit("lino")
        assertEquals(listOf("linoo" to "es", "lino" to "en"), store.rows.map { it.word to it.language })
    }

    @Test
    fun `block is checked in the store`() {
        val store = FakeLearnedWords("zorblat" to 4)
        val ime = harness(store)
        assertEquals("zorblat", ime.typed("zorb")[1])
        ime.clear("zorb")
        // No reload: the keyboard still has the word in memory.
        store.delete(store.rows.single())
        ime.commit("zorblat")
        assertTrue(store.rows.isEmpty())
        assertEquals(1, store.deletedCount())
    }

    @Test
    fun `near typos need more uses`() {
        // "beautifol" is one edit from "beautiful" (frequency 129): it needs 5 uses (learning/R2).
        // No dictionary word starts with "beautifo", so only the threshold keeps it out: the strip corrects to "beautiful" (suggestions/R12).
        val store = FakeLearnedWords(language = "en")
        val ime = harness(store, language = "en")
        repeat(3) { ime.commit("beautifol") }
        assertEquals(listOf("beautifo", "", "beautiful"), ime.typed("beautifo"))
        ime.clear("beautifo")
        ime.commit("beautifol")
        assertEquals(4, store.count("beautifol"))
        assertEquals(listOf("beautifo", "", "beautiful"), ime.typed("beautifo"))
        ime.clear("beautifo")
        ime.commit("beautifol")
        assertEquals("beautifol", ime.typed("beautifo")[1])
        // A word near no common one needs 3.
        val far = FakeLearnedWords()
        val es = harness(far)
        repeat(3) { es.commit("zorblat") }
        assertEquals("zorblat", es.typed("zor")[1])
    }

    @Test
    fun `a learned word the dictionary gains`() {
        val gained = DictionaryBuilder.build(
            "es",
            listOf(DictionaryBuilder.Entry("jaja", DictionaryBuilder.RAISED_FREQUENCY, offensive = false)),
            Dictionary.BUDGET_BYTES
        )
        // The dictionary's own word counts as near, so at 3 uses only the dictionary offers it; at 5 both have it.
        for (uses in listOf(LearningPolicy.MIN_COUNT, LearningPolicy.NEAR_TYPO_COUNT)) {
            val store = FakeLearnedWords("jaja" to uses)
            val ime = SuggestFixtures.harness {
                dictionarySource = { gained }
                learnedStore = { store }
                prefs.putString(SettingsRepository.KEY_LEARNING, LearningMode.AUTOMATIC.name.lowercase())
            }
            assertEquals(listOf("jaj", "jaja", ""), ime.typed("jaj"))
            val words = checkNotNull(ime.service.suggestions.glideWords())
            assertEquals(uses == LearningPolicy.NEAR_TYPO_COUNT, words.learned.isLearned("jaja"))
            val frame = GlideFixtures.frame(GlideFixtures.layout("es"))
            val found = PathRecognizer(words.dictionary, GlideKeys.of(frame))
                .recognize(GlideFixtures.stroke(frame, "jaja"), words.learned, words.offensive)
            assertEquals(listOf("jaja"), found)
            ime.clear("jaj")
            ime.commit("jaja")
            assertEquals(uses, store.count("jaja"))
        }
    }

    @Test
    fun `undone or replaced words are not learned`() {
        val store = FakeLearnedWords()
        val ime = harness(store)
        // A delete right after the space undoes the word.
        ime.type("zorblat")
        ime.idle()
        ime.tap(Key.Type.SPACE)
        ime.tap(Key.Type.DELETE)
        // The editor reports the cursor back at the word's end: it is the current word again.
        ime.selectionChanged()
        ime.tap(Key.Type.SPACE)
        assertEquals("zorblat ", ime.text)
        // The space typed again commits it, learned at the next action.
        ime.service.onFinishInputView(true)
        assertEquals(1, store.count("zorblat"))
        // Only words ended by a separator: one left by closing the keyboard is not learned.
        ime.type("blorf")
        ime.service.onFinishInputView(true)
        assertEquals(0, store.count("blorf"))
        ime.tap(Key.Type.SPACE)
        // A word replaced by a suggestion is not learned; picking the typed word's own slot is.
        ime.type("cancio")
        ime.idle()
        ime.tapSlot(1)
        ime.type("glimp")
        ime.idle()
        ime.tapSlot(0)
        ime.service.onFinishInputView(true)
        assertEquals("zorblat blorf canción glimp ", ime.text)
        assertEquals(listOf("zorblat", "glimp"), store.rows.map { it.word })
    }

    @Test
    fun `a word replaced by its emoji is not learned`() {
        val store = FakeLearnedWords()
        val ime = harness(store)
        // "pizza" isn't in the fixture dictionary: typed and kept, it would be learned.
        for (space in listOf(false, true)) {
            ime.type("pizza")
            if (space) ime.tap(Key.Type.SPACE)
            ime.idle()
            ime.tapSlot(SuggestionStripView.EMOJI)
            ime.type("x")
            ime.tap(Key.Type.DELETE)
            assertTrue("space=$space", store.rows.isEmpty())
        }
        ime.service.onFinishInputView(true)
        assertTrue(store.rows.isEmpty())
        // Kept in the text, it is.
        ime.commit("pizza")
        assertEquals(1, store.count("pizza"))
    }

    private fun ImeHarness.tapSlot(i: Int) {
        val slot = frame.strip.slot(i)
        tapIn(frame, frame.strip.left + slot.centerX(), frame.strip.top + slot.centerY())
    }

    @Test
    fun `rejects non-words`() {
        assertFalse(LearningPolicy.accepts("abc123"))
        assertFalse(LearningPolicy.accepts("a"))
        assertFalse(LearningPolicy.accepts("a".repeat(LearningPolicy.MAX_LETTERS + 1)))
        assertFalse(LearningPolicy.accepts("-ab"))
        assertFalse(LearningPolicy.accepts("ab--cd"))
        assertTrue(LearningPolicy.accepts("a".repeat(LearningPolicy.MAX_LETTERS)))
        assertTrue(LearningPolicy.accepts("ab"))
        assertTrue(LearningPolicy.accepts("don't"))
        assertTrue(LearningPolicy.accepts("e-mail"))
        assertTrue(LearningPolicy.accepts("ñandú"))

        val store = FakeLearnedWords()
        val ime = harness(store)
        ime.commit("x")
        ime.commit("q".repeat(LearningPolicy.MAX_LETTERS + 1))
        assertTrue(store.rows.isEmpty())
    }

    @Test
    fun `never learns in private fields`() {
        val fields =
            mapOf(
                "password" to (InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD),
                "visible password" to (InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD),
                "email" to (InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS),
                "url" to (InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
            ).mapValues { (_, type) -> EditorInfo().apply { inputType = type } } +
                (
                    "no personalized learning" to
                        ImeHarness.textField().apply { imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING }
                    )
        for ((name, info) in fields) {
            val store = FakeLearnedWords()
            val ime = harness(store, info = info)
            ime.commit("zorblat")
            ime.commit("zorblat")
            assertTrue(name, store.rows.isEmpty())
        }
    }

    @Test
    fun `manual add follows field policy and word rules`() {
        // Off: no icon, and a long-press stores nothing.
        val store = FakeLearnedWords()
        val off = harness(store, mode = LearningMode.OFF)
        off.typed("zorblat")
        assertEquals(AddState.NONE, off.frame.strip.addState)
        off.holdStripSlot(0)
        assertTrue(store.rows.isEmpty())
        // Fields where learning is off (password fields show no strip at all).
        val fields =
            listOf(
                EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS },
                EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI },
                ImeHarness.textField().apply { imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING }
            )
        for (info in fields) {
            val ime = harness(store, mode = LearningMode.MANUAL, info = info)
            ime.typed("zorblat")
            assertEquals(AddState.NONE, ime.frame.strip.addState)
            ime.holdStripSlot(0)
            assertTrue(store.rows.isEmpty())
        }
        // A dictionary word (any case or accents), a word already suggested, and non-words.
        val kept = FakeLearnedWords("zorblat" to 3)
        val manual = harness(kept, mode = LearningMode.MANUAL)
        for (word in listOf("casa", "cancion", "zorblat")) {
            manual.typed(word)
            assertEquals(word, AddState.NONE, manual.frame.strip.addState)
            manual.holdStripSlot(0)
            manual.clear(word)
        }
        assertEquals(listOf("zorblat" to 3), kept.rows.map { it.word to it.count })
        assertFalse(manual.service.suggestions.addable("abc123"))
        assertFalse(manual.service.suggestions.addable("q".repeat(LearningPolicy.MAX_LETTERS + 1)))
        assertTrue(manual.service.suggestions.addable("blorf"))
    }

    @Test
    fun `flagged fields never teach words`() {
        val flagged = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS }
        fun open(store: FakeLearnedWords, mode: LearningMode): ImeHarness {
            val ime = harness(store, mode, flagged)
            ime.setting(SettingsRepository.KEY_ALWAYS_SUGGESTIONS, "true", flagged)
            return ime
        }
        val once = LearnedWord("blorf", "es", 1, System.currentTimeMillis())
        for (mode in listOf(LearningMode.AUTOMATIC, LearningMode.MANUAL)) {
            val store = FakeLearnedWords("krimt" to 3)
            store.rows += once
            val before = store.rows.toList()
            val ime = open(store, mode)
            repeat(5) { ime.commit("zorblat") }
            ime.commit("blorf")
            ime.typed("zorblat")
            assertEquals("$mode", AddState.NONE, ime.frame.strip.addState)
            ime.holdStripSlot(0)
            ime.idle()
            ime.tapStripSlot(0)
            ime.type("x")
            ime.tap(Key.Type.DELETE)
            assertEquals("$mode", before, store.rows)
            assertTrue("$mode", "krimt" in ime.typed("kri"))
        }
        assertFalse("krimt" in open(FakeLearnedWords("krimt" to 3), LearningMode.OFF).typed("kri"))
    }
}
