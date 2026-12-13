package io.github.acdc14.lino.learning

import android.text.InputType
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.suggest.SuggestFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LearningPolicyTest {
    private fun harness(store: FakeLearnedWords, on: Boolean = true, info: EditorInfo = ImeHarness.textField()) =
        SuggestFixtures.harness(info, "es") {
            learnedStore = { store }
            if (on) prefs.putString(SettingsRepository.KEY_LEARN_WORDS, "true")
        }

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
        val ime = harness(store, on = false)
        ime.commit("zorblat")
        ime.commit("zorblat")
        assertTrue(store.rows.isEmpty())
        // Turned off with words stored: they are kept but not suggested (learning/R1).
        val kept = FakeLearnedWords("zorblat" to 5)
        val off = harness(kept, on = false)
        off.type("zor")
        off.idle()
        assertEquals(listOf("zor", "", ""), off.frame.strip.slots)
        assertEquals(5, kept.count("zorblat"))
    }

    @Test
    fun `learned word joins suggestions`() {
        val store = FakeLearnedWords()
        val ime = harness(store)
        ime.commit("lino", capitalized = true)
        assertEquals(1, store.count("Lino"))
        // Once is not enough to suggest it.
        ime.tap(Key.Type.SHIFT)
        ime.type("li")
        ime.idle()
        assertEquals(listOf("Li", "", ""), ime.frame.strip.slots)
        ime.tap(Key.Type.DELETE)
        ime.tap(Key.Type.DELETE)
        ime.commit("lino", capitalized = true)
        assertEquals(2, store.count("Lino"))
        ime.tap(Key.Type.SHIFT)
        ime.type("li")
        ime.idle()
        assertEquals("Lino", ime.frame.strip.slots[1])
        // Lowercase typing counts towards the stored form; dictionary words are never stored.
        ime.tap(Key.Type.DELETE)
        ime.tap(Key.Type.DELETE)
        ime.commit("lino")
        ime.commit("casa")
        assertEquals(3, store.count("Lino"))
        assertEquals(listOf("Lino"), store.rows.map { it.word })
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
}
