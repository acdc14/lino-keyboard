package io.github.acdc14.lino.suggest

import android.text.InputType
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnectionWrapper
import io.github.acdc14.lino.ime.ImeFrame
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.settings.SettingsRepository
import java.util.concurrent.Executor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** suggestions/R11: wherever the field allows suggestions the strip is there from the first frame, blank when empty. */
@RunWith(RobolectricTestRunner::class)
class StripVisibilityTest {
    private val ImeHarness.shown get() = frame.strip.visibility == View.VISIBLE

    private fun field(type: Int) = EditorInfo().apply { inputType = type }

    /** Moves the focus to [info] with the keyboard still shown. */
    private fun ImeHarness.focus(info: EditorInfo) {
        service.onStartInputView(info, false)
        idle()
    }

    private fun assertBlankStrip(ime: ImeHarness) {
        assertTrue(ime.shown)
        assertEquals(listOf("", "", ""), ime.frame.strip.slots)
        assertEquals(ime.frame.strip.top, ime.frame.contentTop)
        assertEquals(ime.frame.keysTop, ime.frame.strip.bottom)
        assertTrue(ime.frame.strip.height > 0)
    }

    @Test
    fun `strip shows when the keyboard opens`() = assertBlankStrip(SuggestFixtures.harness())

    @Test
    fun `strip shows at every opening`() {
        val ime = SuggestFixtures.harness()
        ime.service.onWindowHidden()
        ime.service.onWindowShown()
        ime.focus(ImeHarness.textField())
        assertBlankStrip(ime)
        // Rotating recreates the view, then shows it.
        RuntimeEnvironment.setQualifiers("+land")
        val rotated = ime.service.onCreateInputView() as ImeFrame
        ime.service.onStartInputView(ImeHarness.textField(), true)
        ImeHarness.layOut(rotated)
        assertEquals(View.VISIBLE, rotated.strip.visibility)
        assertEquals(rotated.keysTop - rotated.strip.height, rotated.contentTop)
    }

    @Test
    fun `policy fields never show the strip`() {
        val password = field(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
        val ime = SuggestFixtures.harness()
        ime.focus(password)
        assertTrue(!ime.shown)
        assertEquals(ime.frame.keysTop, ime.frame.contentTop)
        ime.focus(ImeHarness.textField())
        assertBlankStrip(ime)
        for (info in listOf(
            password,
            field(InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS),
            field(InputType.TYPE_CLASS_NUMBER)
        )) {
            val first = SuggestFixtures.harness(info)
            assertTrue(!first.shown)
            assertEquals(first.frame.keysTop, first.frame.contentTop)
        }
    }

    private fun assertHeights(expected: Map<Pair<String, String>, Float>) {
        for ((case, dp) in expected) {
            val (height, numberRow) = case
            val ime =
                SuggestFixtures.harness {
                    prefs.putString(SettingsRepository.KEY_HEIGHT, height)
                    prefs.putString(SettingsRepository.KEY_NUMBER_ROW, numberRow)
                }
            val density = ime.view.resources.displayMetrics.density

            fun assertPlaced() {
                assertEquals("$case", dp * density, (ime.frame.height - ime.frame.contentTop).toFloat(), 1f)
                assertEquals("$case", ime.frame.keysTop, ime.frame.strip.bottom)
            }
            assertBlankStrip(ime)
            assertPlaced()
            val plates = ime.view.frame!!.keys.map { it.plate.toShortString() }
            ime.type("cancio")
            ime.idle()
            assertEquals("canción", ime.frame.strip.slots[1])
            assertPlaced()
            assertEquals("$case", plates, ime.view.frame!!.keys.map { it.plate.toShortString() })
        }
    }

    @Test
    fun `heights and number row keep keys in place`() = assertHeights(
        mapOf(
            ("low" to "false") to 240f,
            ("low" to "true") to 284f,
            ("normal" to "false") to 264f,
            ("normal" to "true") to 308f,
            ("high" to "false") to 288f,
            ("high" to "true") to 332f
        )
    )

    @Test
    @Config(qualifiers = "land")
    fun `heights and number row keep keys in place in landscape`() = assertHeights(
        listOf("low", "normal", "high").flatMap { listOf((it to "false") to 240f, (it to "true") to 284f) }.toMap()
    )

    @Test
    fun `results never delay key feedback`() {
        val pending = ArrayList<Runnable>()
        val ime =
            SuggestFixtures.harness {
                // Loads at once; lookups wait until the test runs them.
                suggestionLoader = Executor { if (suggestions.language == null) it.run() else pending += it }
            }
        ime.type("canci")
        val (x, y) = ime.center("o")
        ime.touch(MotionEvent.ACTION_DOWN, 0, x, y)
        assertTrue(ime.view.isKeyPressed(ime.index("o")))
        ime.touch(MotionEvent.ACTION_UP, 0, x, y)
        // Committed at once; no results yet.
        assertEquals("cancio", ime.input.composing)
        ime.idle()
        assertBlankStrip(ime)
        pending.toList().forEach(Runnable::run)
        ime.idle()
        assertEquals("canción", ime.frame.strip.slots[1])
    }

    @Test
    fun `always suggestions follows the field`() {
        val text = InputType.TYPE_CLASS_TEXT
        val flagged = text or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        val password = text or InputType.TYPE_TEXT_VARIATION_PASSWORD
        val ime = SuggestFixtures.harness(field(flagged)) { prefs.putString(SettingsRepository.KEY_ALWAYS_SUGGESTIONS, "true") }
        assertBlankStrip(ime)
        for (type in listOf(password, InputType.TYPE_CLASS_NUMBER)) {
            ime.newField(field(type))
            assertTrue("$type", !ime.shown)
        }
        ime.newField(field(flagged))
        assertBlankStrip(ime)

        ime.input.set("secreto")
        var reads = 0
        ime.service.connection = {
            object : InputConnectionWrapper(ime.input, false) {
                override fun getTextBeforeCursor(n: Int, flags: Int): CharSequence? {
                    if (n >= Words.LOOKBEHIND) reads++
                    return super.getTextBeforeCursor(n, flags)
                }
            }
        }
        val info = field(password).apply {
            initialSelStart = "secreto".length
            initialSelEnd = "secreto".length
        }
        ime.service.onStartInput(info, true)
        ime.service.onStartInputView(info, true)
        ime.idle()
        assertTrue(!ime.shown)
        assertEquals("text read for a word", 0, reads)
    }
}
