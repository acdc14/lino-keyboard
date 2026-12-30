package io.github.acdc14.lino.field

import android.text.InputType
import android.view.View
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.learning.FakeLearnedWords
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.suggest.SuggestFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class FieldPolicyTest {
    private val text = InputType.TYPE_CLASS_TEXT
    private val number = InputType.TYPE_CLASS_NUMBER
    private val caps = InputType.TYPE_TEXT_FLAG_CAP_SENTENCES

    /**
     * A policy as its kind and the flags that are on: s suggestions, l learning, c auto caps,
     * p double-space period, e emoji key, u key press popup.
     */
    private fun summary(inputType: Int, imeOptions: Int = 0): String {
        val p = FieldPolicy.from(inputType, imeOptions)
        val flags =
            listOf(
                p.suggestions to "s",
                p.learning to "l",
                (p.capsMode != 0) to "c",
                p.doubleSpacePeriod to "p",
                p.emojiKey to "e",
                p.keyPopup to "u"
            )
        return "${p.kind} " + flags.filter { it.first }.joinToString("") { it.second }
    }

    @Test
    fun `policy per input type`() {
        val rows =
            listOf(
                Triple("text", summary(text or caps), "TEXT slcpeu"),
                Triple("number", summary(number), "NUMBER lu"),
                Triple("phone", summary(InputType.TYPE_CLASS_PHONE), "PHONE lu"),
                Triple("datetime", summary(InputType.TYPE_CLASS_DATETIME), "DATETIME lu"),
                Triple("email", summary(text or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS or caps), "EMAIL seu"),
                Triple("web email", summary(text or InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS), "EMAIL seu"),
                Triple("url", summary(text or InputType.TYPE_TEXT_VARIATION_URI), "URL seu"),
                Triple("password", summary(text or InputType.TYPE_TEXT_VARIATION_PASSWORD or caps), "PASSWORD "),
                Triple("visible password", summary(text or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD), "PASSWORD "),
                Triple("web password", summary(text or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD), "PASSWORD "),
                Triple("numeric password", summary(number or InputType.TYPE_NUMBER_VARIATION_PASSWORD), "NUMERIC_PASSWORD "),
                Triple("no suggestions", summary(text or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS), "TEXT lpeu"),
                Triple("no personalized learning", summary(text, EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING), "TEXT speu"),
                Triple("no type", summary(InputType.TYPE_NULL), "TEXT eu")
            )
        for ((name, actual, expected) in rows) assertEquals(name, expected, actual)
        val signed = FieldPolicy.from(number or InputType.TYPE_NUMBER_FLAG_SIGNED or InputType.TYPE_NUMBER_FLAG_DECIMAL, 0)
        assertTrue(signed.signed)
        assertFalse(FieldPolicy.from(number, 0).signed)
    }

    @Test
    fun `unknown input type is text`() {
        assertEquals(FieldPolicy.DEFAULT, FieldPolicy.from(InputType.TYPE_MASK_CLASS, 0))
        // No class, but other bits: malformed, not a field without a type.
        assertEquals(FieldPolicy.DEFAULT, FieldPolicy.from(InputType.TYPE_TEXT_FLAG_MULTI_LINE, 0))
        // Unknown variation bits on a text field: plain text, no caps.
        assertEquals(FieldPolicy.DEFAULT, FieldPolicy.from(text or InputType.TYPE_MASK_VARIATION, 0))
    }

    @Test
    fun `a field without a type is typed plain`() {
        val store = FakeLearnedWords(language = "en")
        val ime =
            SuggestFixtures.harness(EditorInfo().apply { inputType = InputType.TYPE_NULL }, "en") {
                learnedStore = { store }
                prefs.putString(SettingsRepository.KEY_AUTOCORRECT, "true")
                prefs.putString(SettingsRepository.KEY_LEARNING, "automatic")
                prefs.putString(SettingsRepository.KEY_DOUBLE_SPACE, "true")
                prefs.putString(SettingsRepository.KEY_GLIDE_TYPING, "true")
            }
        assertEquals(View.GONE, ime.frame.strip.visibility)
        assertFalse("a stroke writes no word", ime.view.glides)
        for (typed in listOf("t", "te", "teh")) {
            ime.type(typed.takeLast(1))
            ime.idle()
            assertEquals(typed, ime.text)
            assertNull(ime.input.composing)
        }
        ime.tap(Key.Type.SPACE)
        ime.tap(Key.Type.SPACE)
        assertEquals("teh  ", ime.text)
        repeat(3) {
            ime.type("zorblat")
            ime.idle()
            ime.tap(Key.Type.SPACE)
        }
        assertTrue(store.rows.isEmpty())

        val before = ime.service.recents.items
        ime.openEmoji()
        ime.tapEmoji("🐱")
        assertTrue(ime.text.endsWith("🐱"))
        assertEquals(before, ime.service.recents.items)
    }
}
