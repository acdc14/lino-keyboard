package io.github.acdc14.lino.suggest

import android.text.InputType
import android.view.View
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.ime.ImeFrame
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.learning.FakeLearnedWords
import io.github.acdc14.lino.learning.LearningMode
import io.github.acdc14.lino.settings.SettingsRepository
import java.util.concurrent.Executor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** suggestions/R9: the strip starts hidden at each show, appears when first needed and stays until the keyboard hides. */
@RunWith(RobolectricTestRunner::class)
class StripOnDemandTest {
    private val ImeHarness.shown get() = frame.strip.visibility == View.VISIBLE

    private fun ImeHarness.typeAndWait(text: String) {
        type(text)
        idle()
    }

    /** Hides the keyboard window and shows it again in [info]. */
    private fun ImeHarness.reopen(info: EditorInfo = ImeHarness.textField()) {
        service.onWindowHidden()
        service.onWindowShown()
        service.onStartInputView(info, false)
        idle()
    }

    @Test
    fun `strip hidden when the keyboard opens`() {
        val ime = SuggestFixtures.harness()
        assertEquals(View.GONE, ime.frame.strip.visibility)
        assertEquals(ime.frame.keysTop, ime.frame.contentTop)
    }

    @Test
    fun `strip appears with the first candidates`() {
        val ime = SuggestFixtures.harness()
        ime.typeAndWait("zzq")
        assertTrue(!ime.shown)
        ime.tap(Key.Type.SPACE)
        ime.type("cancio")
        // Shown by the very result that fills it.
        ime.idle()
        assertTrue(ime.shown)
        assertEquals(listOf("cancio", "canción", "canciones"), ime.frame.strip.slots)
    }

    @Test
    fun `strip appears when the cursor enters a word`() {
        val ime = SuggestFixtures.harness()
        ime.input.set("hola canc", start = 9)
        ime.selectionChanged(9)
        ime.idle()
        assertTrue(ime.shown)
        assertEquals("canc", ime.frame.strip.slots[0])
    }

    @Test
    fun `add icon shows the strip`() {
        val ime =
            SuggestFixtures.harness {
                learnedStore = { FakeLearnedWords() }
                prefs.putString(SettingsRepository.KEY_LEARNING, LearningMode.MANUAL.name.lowercase())
            }
        ime.typeAndWait("zorblat")
        assertTrue(ime.shown)
        assertEquals(listOf("zorblat", "", ""), ime.frame.strip.slots)
        assertEquals(AddState.ADDABLE, ime.frame.strip.addState)
    }

    @Test
    fun `strip stays until the keyboard hides`() {
        val ime = SuggestFixtures.harness()
        ime.typeAndWait("cancio")
        val contentTop = ime.frame.contentTop
        repeat(6) { ime.tap(Key.Type.DELETE) }
        ime.idle()
        assertTrue(ime.shown)
        assertEquals(listOf("", "", ""), ime.frame.strip.slots)
        // Another text field, the keyboard still shown.
        ime.service.onStartInputView(ImeHarness.textField(), false)
        ime.idle()
        assertTrue(ime.shown)
        // Another language, the symbols page, the emoji panel.
        ime.service.languages.cycle(1)
        ime.idle()
        assertTrue(ime.shown)
        ime.view.layer = Layer.SYMBOLS
        ime.idle()
        assertTrue(ime.shown)
        ime.view.layer = Layer.LETTERS
        ime.openEmoji()
        ime.frame.mode = ImeFrame.Mode.LETTERS
        ime.idle()
        assertTrue(ime.shown)
        assertEquals(contentTop, ime.frame.contentTop)
        // Rotating recreates the view; the state lives in the service.
        RuntimeEnvironment.setQualifiers("+land")
        val rotated = ime.service.onCreateInputView() as ImeFrame
        assertTrue(rotated.stripShown)
    }

    @Test
    fun `strip resets when the keyboard hides`() {
        val ime = SuggestFixtures.harness()
        ime.typeAndWait("cancio")
        assertTrue(ime.shown)
        ime.reopen()
        assertTrue(!ime.shown)
        assertEquals(ime.frame.keysTop, ime.frame.contentTop)
    }

    @Test
    fun `policy fields never show the strip`() {
        val ime = SuggestFixtures.harness()
        ime.typeAndWait("cancio")
        ime.service.onStartInputView(
            EditorInfo().apply {
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            },
            false
        )
        ime.idle()
        assertTrue(!ime.shown)
        assertEquals(ime.frame.keysTop, ime.frame.contentTop)
        ime.service.onStartInputView(ImeHarness.textField(), false)
        ime.idle()
        assertTrue(ime.shown)
    }

    @Test
    fun `heights and number row keep keys in place`() {
        for (height in listOf("low", "normal", "high")) {
            for (numberRow in listOf("false", "true")) {
                val ime =
                    SuggestFixtures.harness {
                        prefs.putString(SettingsRepository.KEY_HEIGHT, height)
                        prefs.putString(SettingsRepository.KEY_NUMBER_ROW, numberRow)
                    }
                val case = "$height, number row $numberRow"
                assertTrue(case, !ime.shown)
                // The window is anchored at the screen's bottom: keys keep their distance from it.
                val keysFromBottom = ime.frame.height - ime.frame.keysTop
                val plates = ime.view.frame!!.keys.map { it.plate.toShortString() }
                ime.typeAndWait("cancio")
                assertTrue(case, ime.shown)
                assertEquals(case, keysFromBottom, ime.frame.height - ime.frame.keysTop)
                val keysTop = ime.frame.keysTop
                assertEquals(case, plates, ime.view.frame!!.keys.map { it.plate.toShortString() })
                // Right above the top row.
                assertEquals(case, keysTop, ime.frame.strip.bottom)
                assertEquals(case, keysTop - ime.frame.strip.height, ime.frame.contentTop)
            }
        }
    }

    @Test
    fun `appearing never delays key feedback`() {
        val pending = ArrayList<Runnable>()
        val ime =
            SuggestFixtures.harness {
                // Loads at once; lookups wait until the test runs them.
                suggestionLoader = Executor { if (suggestions.language == null) it.run() else pending += it }
            }
        ime.type("cancio")
        // Committed and shown at once; no results yet.
        assertEquals("cancio", ime.input.composing)
        ime.idle()
        assertTrue(!ime.shown)
        pending.toList().forEach(Runnable::run)
        ime.idle()
        assertTrue(ime.shown)
        assertEquals("canción", ime.frame.strip.slots[1])
    }
}
