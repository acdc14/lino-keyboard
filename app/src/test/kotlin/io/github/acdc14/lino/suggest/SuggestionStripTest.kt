package io.github.acdc14.lino.suggest

import android.text.InputType
import android.view.View
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.learning.FakeLearnedWords
import io.github.acdc14.lino.learning.LearningMode
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.suggest.SuggestFixtures.holdStripSlot
import io.github.acdc14.lino.suggest.SuggestFixtures.tapStripSlot
import io.github.acdc14.lino.theme.Icon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SuggestionStripTest {
    private fun ImeHarness.typeAndWait(text: String) {
        type(text)
        idle()
    }

    /** Taps slot [i] through the frame, so the touch must reach the strip under the keyboard's popup band. */
    private fun ImeHarness.tapSlot(i: Int) {
        val strip = frame.strip
        val slot = strip.slot(i)
        tapIn(frame, strip.left + slot.centerX(), strip.top + slot.centerY())
    }

    @Test
    fun `tap commits candidate`() {
        val ime = SuggestFixtures.harness()
        ime.typeAndWait("cancio")
        assertEquals("cancio", ime.input.composing)
        assertEquals(listOf("cancio", "canción", "canciones"), ime.frame.strip.slots)
        ime.tapSlot(1)
        assertEquals("canción ", ime.text)
        assertNull(ime.input.composing)
        ime.idle()
        assertEquals(listOf("", "", ""), ime.frame.strip.slots)
        // The typed word commits as typed.
        ime.typeAndWait("casx")
        ime.tapSlot(0)
        assertEquals("canción casx ", ime.text)
    }

    @Test
    fun `typed word not duplicated`() {
        val ime = SuggestFixtures.harness()
        ime.typeAndWait("hola")
        assertEquals(listOf("hola", "holanda", ""), ime.frame.strip.slots)
        ime.typeAndWait("n")
        assertEquals(listOf("holan", "holanda", ""), ime.frame.strip.slots)
    }

    @Test
    fun `hidden when policy disables suggestions`() {
        val text = SuggestFixtures.harness()
        val stripHeight = text.frame.strip.height
        assertEquals(View.VISIBLE, text.frame.strip.visibility)
        assertEquals(text.frame.keysTop - stripHeight, text.frame.contentTop)
        for (type in listOf(
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD,
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        )) {
            val ime = SuggestFixtures.harness(EditorInfo().apply { inputType = type })
            assertEquals(View.GONE, ime.frame.strip.visibility)
            assertEquals(ime.frame.keysTop, ime.frame.contentTop)
            ime.typeAndWait("cancio")
            assertEquals("cancio", ime.text)
            assertNull("no composing text in a private field", ime.input.composing)
            assertEquals(listOf("", "", ""), ime.frame.strip.slots)
        }
        // The visible keyboard is shorter by the strip's height.
        val plain = SuggestFixtures.harness(
            EditorInfo().apply {
                inputType =
                    InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            }
        )
        assertEquals(stripHeight, (text.frame.height - text.frame.contentTop) - (plain.frame.height - plain.frame.contentTop))
    }

    private fun manual(store: FakeLearnedWords, language: String = "es") = SuggestFixtures.harness(language = language) {
        learnedStore = { store }
        prefs.putString(SettingsRepository.KEY_LEARNING, LearningMode.MANUAL.name.lowercase())
    }

    private fun ImeHarness.clear(word: String) = repeat(word.length) { tap(Key.Type.DELETE) }

    @Test
    fun `add icon stores word`() {
        val store = FakeLearnedWords()
        val ime = manual(store)
        ime.typeAndWait("zorblat")
        assertEquals(listOf("zorblat", "", ""), ime.frame.strip.slots)
        assertEquals(Icon.ADD_WORD, ime.frame.strip.centerIcon)
        ime.tapStripSlot(1)
        ime.idle()
        // Stored at once with the uses it needs, and still the current word: the check shows.
        assertEquals(3, store.count("zorblat"))
        assertEquals("zorblat", ime.input.composing)
        assertEquals(Icon.WORD_ADDED, ime.frame.strip.centerIcon)
        ime.clear("zorblat")
        ime.typeAndWait("zorb")
        assertEquals(listOf("zorb", "zorblat", ""), ime.frame.strip.slots)
        assertNull(ime.frame.strip.centerIcon)
    }

    @Test
    fun `long press typed word adds it`() {
        val store = FakeLearnedWords(language = "en")
        val ime = manual(store, "en")
        ime.typeAndWait("linu")
        // A candidate fills the center: no icon, but the typed word can be added.
        assertEquals(listOf("linu", "linux", ""), ime.frame.strip.slots)
        assertNull(ime.frame.strip.centerIcon)
        assertEquals(AddState.ADDABLE, ime.frame.strip.addState)
        ime.holdStripSlot(0)
        ime.idle()
        // Not committed: the long-press replaced the tap. One edit from "linux": 5 uses.
        assertEquals("linu", ime.input.composing)
        assertEquals(5, store.count("linu"))
        assertEquals(Icon.WORD_ADDED, ime.frame.strip.centerIcon)
        ime.tap(Key.Type.DELETE)
        ime.idle()
        assertTrue("linu" in ime.frame.strip.slots)
    }

    @Test
    fun `undo manual add`() {
        // Stored twice before: undo restores that count.
        val store = FakeLearnedWords("zorblat" to 2)
        val ime = manual(store)
        ime.typeAndWait("zorblat")
        ime.tapStripSlot(1)
        ime.idle()
        assertEquals(3, store.count("zorblat"))
        ime.tapStripSlot(1)
        ime.idle()
        assertEquals(2, store.count("zorblat"))
        assertEquals(Icon.ADD_WORD, ime.frame.strip.centerIcon)
        // Long-press adds and undoes too; a new word goes away entirely.
        ime.clear("zorblat")
        ime.typeAndWait("blorf")
        ime.holdStripSlot(0)
        ime.idle()
        assertEquals(3, store.count("blorf"))
        ime.holdStripSlot(0)
        ime.idle()
        assertEquals(0, store.count("blorf"))
        // Added, then the word ends: no icon and no check.
        ime.holdStripSlot(0)
        ime.idle()
        ime.tap(Key.Type.SPACE)
        ime.idle()
        assertEquals(listOf("", "", ""), ime.frame.strip.slots)
        assertEquals(AddState.NONE, ime.frame.strip.addState)
        assertEquals(3, store.count("blorf"))
    }
}
