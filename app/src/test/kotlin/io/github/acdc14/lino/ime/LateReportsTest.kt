package io.github.acdc14.lino.ime

import android.text.InputType
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.suggest.SuggestFixtures
import io.github.acdc14.lino.theme.ShiftState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** typing/R18: the app reports the cursor several edits after the keyboard made them. */
@RunWith(RobolectricTestRunner::class)
class LateReportsTest {
    private fun info(flags: Int = 0, start: Int = 0) = EditorInfo().apply {
        inputType = InputType.TYPE_CLASS_TEXT or flags
        initialSelStart = start
        initialSelEnd = start
    }

    /** Taps [keys] ('<' is delete); the app always lags [late] reports behind, and may send only the last of each group. */
    private fun ImeHarness.typeLate(keys: String, late: Int, merged: Boolean = false) {
        for (key in keys) {
            press(key)
            val due = input.reports.size - late
            if (if (merged) due >= late else due > 0) deliver(due, merged)
        }
        deliver(merged = merged)
    }

    private fun ImeHarness.press(key: Char) = when (key) {
        '<' -> tap(Key.Type.DELETE)
        ' ' -> tap(Key.Type.SPACE)
        else -> type(key.toString())
    }

    private fun ImeHarness.press(keys: String) = keys.forEach { press(it) }

    /** [keys] typed in a new field at every delay. */
    private fun ImeHarness.assertAnyDelay(expected: String, keys: String, flags: Int = 0) {
        for (merged in listOf(false, true)) {
            for (late in 0..12) {
                newField(info(flags))
                typeLate(keys, late, merged)
                assertEquals("$late late, merged $merged", expected, text)
            }
        }
    }

    @Test
    fun `fast typing keeps the order`() {
        val ime = SuggestFixtures.harness(info())
        for (variation in listOf(0, InputType.TYPE_TEXT_VARIATION_URI)) ime.assertAnyDelay("uno dos tres", "uno dos tres", variation)
    }

    @Test
    fun `deleting and retyping keeps the order`() {
        val ime = SuggestFixtures.harness(info())
        val cases = listOf("ab<c" to "ac", "uno <s" to "unos", "ab<<ab<<ab c" to "ab c", "uno <<o dos" to "uno dos")
        for ((keys, expected) in cases) ime.assertAnyDelay(expected, keys)
    }

    @Test
    fun `corrections and double space with late reports`() {
        val ime = SuggestFixtures.harness(info(), language = "en") { prefs.putString(SettingsRepository.KEY_AUTOCORRECT, "true") }
        for (late in 0..6) {
            ime.newField(info())
            ime.typeLate("teh", late)
            ime.idle()
            ime.typeLate(" ", late)
            assertEquals("the ", ime.text)
            ime.typeLate("<", late)
            assertEquals("teh ", ime.text)
        }
        ime.setting(SettingsRepository.KEY_AUTOCORRECT, "false")
        ime.assertAnyDelay("Hola. S", "hola  s", InputType.TYPE_TEXT_FLAG_CAP_SENTENCES)
    }

    @Test
    fun `a real move is followed`() {
        val ime = SuggestFixtures.harness(info())
        // In the middle and at the end of "uno"; then with 0 to 3 of the typing reports never sent.
        for ((position, expected) in listOf(1 to "uano dos", 3 to "unoa dos")) {
            for (missing in 0..3) {
                ime.newField(info())
                ime.press("uno dos")
                ime.deliver(ime.input.reports.size - missing)
                ime.tapField(position)
                ime.deliver(merged = true)
                ime.press("a")
                assertEquals("$missing missing", expected, ime.text)
            }
        }
    }

    @Test
    fun `cleared field stays cleared`() {
        val ime = SuggestFixtures.harness(info())
        for (onTime in 0..4) {
            for (merged in listOf(false, true)) {
                ime.newField(info())
                ime.press("hola")
                ime.deliver(onTime)
                ime.appSets("")
                ime.deliver(merged = merged)
                ime.press("ya")
                assertEquals("$onTime on time, merged $merged", "ya", ime.text)
            }
        }
        // A letter typed before the app says it cleared the field, with the typing reports still arriving.
        ime.newField(info())
        ime.press("hola")
        ime.appSets("")
        ime.deliver(1)
        ime.press("y")
        ime.deliver()
        ime.press("a")
        assertEquals("ya", ime.text)
    }

    @Test
    fun `the app changing the text is followed`() {
        val ime = SuggestFixtures.harness(info())
        ime.press("hola")
        ime.deliver()
        ime.appSets("casa")
        ime.deliver()
        assertEquals("casa", ime.service.word.word)
        assertEquals("casa", ime.input.composing)
        // A full field drops the letters: the keyboard expects the cursor where the user then taps.
        for (region in listOf(true, false)) {
            ime.newField(info())
            ime.input.reportsRegion = region
            ime.input.maxLength = "hola mundo".length
            ime.appSets("hola mundo")
            ime.deliver()
            ime.tapField(4)
            ime.deliver()
            ime.press("xy")
            ime.deliver()
            ime.tapField(5)
            ime.deliver()
            ime.input.maxLength = Int.MAX_VALUE
            ime.press("a")
            assertEquals("region $region", "hola amundo", ime.text)
        }
    }

    @Test
    fun `unknown initial position`() {
        val ime = SuggestFixtures.harness(info())
        for (late in 0..3) {
            ime.newField(info(start = -1))
            ime.input.open("hola ", 5)
            ime.typeLate("dos", late)
            assertEquals("hola dos", ime.text)
            assertEquals("dos", ime.service.word.word)
        }
    }

    @Test
    fun `late reports leave shift alone`() {
        val ime = SuggestFixtures.harness(info(InputType.TYPE_TEXT_FLAG_CAP_SENTENCES))
        ime.press("hola")
        ime.tap(Key.Type.SHIFT)
        assertEquals(ShiftState.ON, ime.view.shift)
        ime.deliver(ime.input.reports.size - 1)
        assertEquals(ShiftState.ON, ime.view.shift)
        ime.newField(info(InputType.TYPE_TEXT_FLAG_CAP_SENTENCES))
        ime.press("hola  ")
        assertEquals("Hola. ", ime.text)
        assertEquals(ShiftState.ON, ime.view.shift)
        ime.deliver()
        assertEquals(ShiftState.ON, ime.view.shift)
    }

    @Test
    fun `delete in an empty field keeps the position known`() {
        val ime = SuggestFixtures.harness(info())
        ime.press("<")
        ime.typeLate("uno dos tres", 1)
        assertEquals("uno dos tres", ime.text)
        assertNull(ime.input.reports.firstOrNull())
    }

    @Test
    fun `a move while hidden is followed`() {
        val info = info()
        val ime = SuggestFixtures.harness(info)
        ime.typeLate("uno dos", 0)
        ime.service.onFinishInputView(false)
        ime.deliver()
        ime.tapField(3)
        ime.deliver()
        assertNull(ime.input.composing)
        ime.service.onStartInputView(info, false)
        ime.deliver()
        ime.press("a")
        assertEquals("unoa dos", ime.text)
        assertEquals("unoa", ime.service.word.word)
    }

    @Test
    fun `late reports keep the tapped word`() {
        val ime = SuggestFixtures.harness(info())
        ime.appSets("uno hoa")
        ime.deliver()
        ime.tapField(6)
        ime.deliver()
        ime.idle()
        assertEquals("hoa", ime.frame.strip.slots[0])
        ime.press("lx<")
        ime.idle()
        val strip = ime.frame.strip.slots.toList()
        assertEquals("hola", strip[0])
        while (ime.input.reports.isNotEmpty()) {
            ime.deliver(1)
            ime.idle()
            assertEquals(strip, ime.frame.strip.slots)
        }
        ime.press("s")
        assertEquals("uno holsa", ime.text)
        assertNull(ime.input.composing)
    }
}
