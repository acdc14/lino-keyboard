package io.github.acdc14.lino.field

import android.text.InputType
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnectionWrapper
import io.github.acdc14.lino.clipboard.ClipboardRig
import io.github.acdc14.lino.emoji.EmojiPanelView
import io.github.acdc14.lino.glide.GlideWait
import io.github.acdc14.lino.glide.glideHarness
import io.github.acdc14.lino.glide.slide
import io.github.acdc14.lino.ime.ImeFrame
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.suggest.SuggestFixtures
import io.github.acdc14.lino.suggest.Words
import java.util.concurrent.Executor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PasswordFieldTest {
    @Test
    fun `password field is private`() {
        val info = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD }
        val ime = ImeHarness(info)
        val policy = ime.service.field.policy
        assertEquals(LayoutKind.PASSWORD, policy.kind)
        assertFalse(policy.suggestions)
        assertFalse(policy.learning)
        assertFalse(policy.keyPopup)
        assertFalse(policy.emojiKey)
        val a = ime.index("a")
        val (x, y) = ime.center("a")
        ime.touch(MotionEvent.ACTION_DOWN, 0, x, y)
        assertFalse(ime.view.isPopupShown(a))
        ime.touch(MotionEvent.ACTION_UP, 0, x, y)
        assertEquals("a", ime.text)
    }

    @Test
    fun `a hidden keyboard never tracks a password`() {
        // Showing the keyboard uses the loader in any field (expiry, glide): a password adds nothing to it.
        assertEquals("lookups once shown", tasksOnShow(""), tasksOnShow("secreto"))
    }

    /** Hides the keyboard on a text field, focuses a password field with [content] and shows it there; the loader's tasks since the show. */
    private fun tasksOnShow(content: String): Int {
        var tasks = 0
        val ime = SuggestFixtures.harness {
            suggestionLoader = Executor {
                tasks++
                it.run()
            }
        }
        ime.type("hola")
        ime.deliver()
        ime.service.onFinishInputView(false)
        ime.deliver()
        ime.idle()
        tasks = 0
        // The focus goes to a password field; the keyboard is still hidden.
        val end = content.length
        val password = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            initialSelStart = end
            initialSelEnd = end
        }
        ime.service.onStartInput(password, false)
        ime.input.set(content, end / 2)
        ime.input.report()
        ime.input.setSelection(end, end)
        ime.deliver()
        ime.idle()
        assertNull(ime.input.composing)
        assertEquals("", ime.service.word.word)
        assertEquals("no lookup while hidden", 0, tasks)
        ime.service.onStartInputView(password, false)
        // The cursor moves away and back to the end, where a word would be taken.
        for (position in listOf(0, end)) {
            ime.tapField(position)
            ime.deliver()
        }
        ime.idle()
        assertNull(ime.input.composing)
        assertEquals("", ime.service.word.word)
        val shown = tasks
        ime.type("s")
        assertEquals(content + "s", ime.text)
        assertEquals("", ime.service.word.word)
        return shown
    }

    @Test
    fun `opening never tracks a password`() {
        val password = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        val noSuggestions = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        assertEquals("password", tracked(password, ""), tracked(password, "secreto"))
        assertEquals("no suggestions", tracked(noSuggestions, "", panel = true), tracked(noSuggestions, "secreto", panel = true))
        // The same steps do find a word where words are tracked.
        assertFalse(tracked(InputType.TYPE_CLASS_TEXT, "") == tracked(InputType.TYPE_CLASS_TEXT, "secreto"))
    }

    /** Opens a field of [type] with [content], the cursor at its end, and with [panel] goes to the emoji panel and back; the loader's tasks since. */
    private fun tracked(type: Int, content: String, panel: Boolean = false, always: Boolean = false): Int {
        var tasks = 0
        var reads = 0
        var regions = 0
        val ime = SuggestFixtures.harness {
            prefs.putString(SettingsRepository.KEY_ALWAYS_SUGGESTIONS, "$always")
            suggestionLoader = Executor {
                tasks++
                it.run()
            }
        }
        ime.service.onFinishInputView(false)
        ime.input.open(content, content.length)
        val watched = object : InputConnectionWrapper(ime.input, false) {
            override fun getTextBeforeCursor(n: Int, flags: Int): CharSequence? {
                if (n >= Words.LOOKBEHIND) reads++
                return super.getTextBeforeCursor(n, flags)
            }

            override fun setComposingRegion(start: Int, end: Int): Boolean {
                regions++
                return super.setComposingRegion(start, end)
            }
        }
        ime.service.connection = { watched }
        val info = EditorInfo().apply {
            inputType = type
            initialSelStart = content.length
            initialSelEnd = content.length
        }
        tasks = 0
        ime.service.onStartInput(info, false)
        ime.service.onStartInputView(info, false)
        ImeHarness.layOut(ime.frame)
        if (panel) {
            ime.openEmoji()
            ime.tapPanel(EmojiPanelView.Kind.LETTERS)
        }
        ime.idle()
        if (!ime.service.field.policy.suggestions) {
            assertEquals("text read for a word", 0, reads)
            assertEquals("regions", 0, regions)
            assertNull(ime.input.composing)
            assertEquals("", ime.service.word.word)
        }
        return tasks
    }

    @Test
    fun `a restart as password closes the panel`() {
        val password = { EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD } }
        val pin = EditorInfo().apply { inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD }
        for (search in listOf(false, true)) {
            for ((info, key) in listOf(password() to "a", pin to "1")) {
                val ime = ImeHarness()
                ime.openEmoji()
                if (search) ime.tapPanel(EmojiPanelView.Kind.SEARCH)
                ime.restart(info)
                assertEquals("search $search", ImeFrame.Mode.LETTERS, ime.frame.mode)
                ime.type(key)
                assertEquals(key, ime.text)
            }
        }
        val rig = ClipboardRig()
        rig.copy("uno")
        rig.openPanel()
        rig.ime.restart(password())
        assertEquals(ImeFrame.Mode.LETTERS, rig.ime.frame.mode)
        assertEquals(emptyList<String>(), rig.ime.frame.clipboard.items.map { it.text })

        val glide = glideHarness()
        glide.slide("hola")
        glide.tap("s")
        glide.restart(password())
        glide.idle()
        glide.advance(GlideWait.MAX_WAIT_MS)
        assertEquals("", glide.text)
    }

    @Test
    fun `a tap inside reads no private text`() {
        val text = InputType.TYPE_CLASS_TEXT
        val private =
            listOf(
                text or InputType.TYPE_TEXT_VARIATION_PASSWORD,
                InputType.TYPE_CLASS_NUMBER,
                text or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            )
        for (type in private) assertEquals("type $type", 0 to listOf("", "", ""), tappedInside(type, "cancoin"))
        for (variation in listOf(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, InputType.TYPE_TEXT_VARIATION_URI)) {
            val completions = tappedInside(text or variation, "canc").second
            assertEquals("completions", listOf("canc", "canciones"), listOf(completions[0], completions[2]))
            assertEquals("no corrections", listOf("cancoin", "", ""), tappedInside(text or variation, "cancoin").second)
        }
        assertEquals("canción", tappedInside(text, "cancoin").second[1])
    }

    /** Taps inside [content] in a field of [type]: how often text was read for a word, and what the strip shows. */
    private fun tappedInside(type: Int, content: String): Pair<Int, List<String>> {
        var reads = 0
        val info = EditorInfo().apply {
            inputType = type
            initialSelStart = 0
            initialSelEnd = 0
        }
        val ime = SuggestFixtures.harness(info)
        val watched = object : InputConnectionWrapper(ime.input, false) {
            override fun getTextBeforeCursor(n: Int, flags: Int): CharSequence? {
                if (n >= Words.LOOKBEHIND) reads++
                return super.getTextBeforeCursor(n, flags)
            }

            override fun getTextAfterCursor(n: Int, flags: Int): CharSequence? {
                if (n >= Words.LOOKBEHIND) reads++
                return super.getTextAfterCursor(n, flags)
            }
        }
        ime.service.connection = { watched }
        ime.appSets(content)
        ime.deliver()
        ime.tapField(2)
        ime.deliver()
        ime.idle()
        return reads to ime.frame.strip.slots
    }

    @Test
    fun `always suggestions never reaches private fields`() {
        val text = InputType.TYPE_CLASS_TEXT
        val number = InputType.TYPE_CLASS_NUMBER
        val private =
            listOf(
                text or InputType.TYPE_TEXT_VARIATION_PASSWORD,
                text or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
                text or InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD,
                number or InputType.TYPE_NUMBER_VARIATION_PASSWORD,
                number,
                InputType.TYPE_CLASS_PHONE,
                InputType.TYPE_CLASS_DATETIME
            ).map { it or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS } + InputType.TYPE_NULL
        for (type in private) {
            val info = EditorInfo().apply { inputType = type }
            val ime = SuggestFixtures.harness(info) { prefs.putString(SettingsRepository.KEY_ALWAYS_SUGGESTIONS, "true") }
            assertFalse("$type", ime.service.field.policy.suggestions)
            assertEquals("$type", View.GONE, ime.frame.strip.visibility)
            assertEquals("$type", tracked(type, "", always = true), tracked(type, "secreto", always = true))
        }
        // The same steps do find a word in a plain field with the flag.
        val flagged = text or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
        assertFalse(tracked(flagged, "", always = true) == tracked(flagged, "secreto", always = true))
    }
}
