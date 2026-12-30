package io.github.acdc14.lino.suggest

import android.inputmethodservice.InputMethodService
import android.text.InputType
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnectionWrapper
import io.github.acdc14.lino.clipboard.ClipboardPanelView
import io.github.acdc14.lino.clipboard.ClipboardRig
import io.github.acdc14.lino.emoji.EmojiPanelView
import io.github.acdc14.lino.ime.ImeFrame
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.learning.FakeLearnedWords
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
class CurrentWordTest {
    @Test
    fun `follows cursor`() {
        val ime = SuggestFixtures.harness()
        ime.input.set("cancio y casa")
        ime.selectionChanged(6)
        ime.idle()
        assertEquals("cancio", ime.service.word.word)
        assertEquals("cancio", ime.input.composing)
        assertEquals(listOf("cancio", "canción", "canciones"), ime.frame.strip.slots)
        ime.selectionChanged(13)
        ime.idle()
        assertEquals("casa", ime.input.composing)
        assertEquals("casa", ime.frame.strip.slots[0])
        // Inside a word there is no current word: the strip shows the whole one (suggestions/R13).
        ime.selectionChanged(2)
        ime.idle()
        assertEquals("", ime.service.word.word)
        assertNull(ime.input.composing)
        assertEquals(listOf("cancio", "canción", "canciones"), ime.frame.strip.slots)
        // After a space, or with a selection: no word.
        for ((start, end) in listOf(7 to 7, 0 to 6)) {
            ime.selectionChanged(start, end)
            ime.idle()
            assertEquals("", ime.service.word.word)
            assertNull(ime.input.composing)
            assertEquals(listOf("", "", ""), ime.frame.strip.slots)
        }
        // Typing at the end of a word the cursor moved to extends it.
        ime.selectionChanged(13)
        ime.type("s")
        assertEquals("cancio y casas", ime.text)
        assertEquals("casas", ime.input.composing)
    }

    @Test
    fun `external change resets`() {
        val ime = SuggestFixtures.harness()
        ime.type("cancio")
        ime.idle()
        assertEquals("cancio", ime.input.composing)
        // The app clears the field.
        ime.input.set("")
        ime.selectionChanged(0)
        ime.idle()
        assertEquals("", ime.service.word.word)
        assertNull(ime.input.composing)
        assertEquals(listOf("", "", ""), ime.frame.strip.slots)
        // The app writes other text: the word is the new one, with its own region.
        ime.type("cancio")
        ime.input.set("hola")
        ime.selectionChanged(4)
        ime.idle()
        assertEquals("hola", ime.input.composing)
        assertEquals(0, ime.input.composingStart)
        assertEquals("hola", ime.frame.strip.slots[0])
    }

    @Test
    fun `our own edits keep the word`() {
        val ime = SuggestFixtures.harness()
        ime.type("can")
        ime.selectionChanged()
        assertEquals("can", ime.service.word.word)
        assertEquals("can", ime.input.composing)
        ime.tap(Key.Type.DELETE)
        assertEquals("ca", ime.input.composing)
        ime.tap(Key.Type.DELETE)
        ime.tap(Key.Type.DELETE)
        assertEquals("", ime.text)
        assertNull(ime.input.composing)
        ime.type("hola")
        ime.tap(Key.Type.SPACE)
        assertEquals("hola ", ime.text)
        assertNull(ime.input.composing)
        ime.selectionChanged()
        assertEquals("", ime.service.word.word)
        // Back over the space: the word before the cursor is current again.
        ime.tap(Key.Type.DELETE)
        ime.selectionChanged()
        assertEquals("hola", ime.input.composing)
    }

    @Test
    fun `no word while the emoji panel is open`() {
        val ime = SuggestFixtures.harness()
        ime.type("hola")
        ime.openEmoji()
        // The editor reports the cursor after the finished word: it stays plain text.
        ime.selectionChanged()
        ime.idle()
        assertEquals("", ime.service.word.word)
        assertNull(ime.input.composing)
        assertEquals(listOf("", "", ""), ime.frame.strip.slots)
    }

    @Test
    fun `word characters`() {
        assertEquals("don't", Words.endingAt("I don't", null))
        assertEquals("hola", Words.endingAt("'hola", ""))
        assertEquals("", Words.endingAt("hola ", ""))
        assertEquals("", Words.endingAt("ho", "la"))
        assertEquals("ho", Words.endingAt("ho", "."))
        assertEquals(false, Words.extends("", "'"))
        assertEquals(true, Words.extends("don", "'"))
        assertEquals(false, Words.extends("abc", "1"))
    }

    @Test
    fun `late report keeps the word`() {
        val info = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT
            initialSelStart = 0
            initialSelEnd = 0
        }
        val ime = SuggestFixtures.harness(info)
        ime.type("uno")
        ime.tap(Key.Type.SPACE)
        ime.type("d")
        ime.idle()
        val strip = ime.frame.strip.slots.toList()
        // All but the report of the "d": the last one says the cursor is after "uno ".
        ime.deliver(ime.input.reports.size - 1)
        ime.idle()
        assertEquals("d", ime.service.word.word)
        assertEquals(4 to 5, ime.input.composingStart to ime.input.composingEnd)
        assertEquals(strip, ime.frame.strip.slots)
    }

    private fun field(start: Int = 0) = EditorInfo().apply {
        inputType = InputType.TYPE_CLASS_TEXT
        initialSelStart = start
        initialSelEnd = start
    }

    /** Taps [keys], the app reporting after each one. */
    private fun ImeHarness.typeReported(keys: String) = keys.forEach {
        if (it == ' ') tap(Key.Type.SPACE) else type(it.toString())
        deliver()
    }

    @Test
    fun `hiding the keyboard keeps the word`() {
        for (reports in listOf("before", "after", "never")) {
            for ((key, expected) in listOf(" " to "hola casa ", "s" to "hola casas", "<" to "hola cas")) {
                val info = field()
                val ime = SuggestFixtures.harness(info)
                ime.typeReported("hola casa")
                ime.service.onFinishInputView(false)
                assertNull(ime.input.composing)
                if (reports == "before") {
                    ime.deliver()
                    assertNull("nothing composes while hidden", ime.input.composing)
                }
                ime.service.onStartInputView(info, false)
                if (reports == "after") ime.deliver()
                if (key == "<") ime.tap(Key.Type.DELETE) else ime.typeKey(key)
                assertEquals("reports $reports, key '$key'", expected, ime.text)
                if (key == "s") assertEquals("casas", ime.service.word.word)
            }
        }
    }

    private fun ImeHarness.typeKey(key: String) = if (key == " ") tap(Key.Type.SPACE) else type(key)

    @Test
    fun `a restarted view keeps the word`() {
        for (restarting in listOf(false, true)) {
            val info = field(start = 5)
            val ime = SuggestFixtures.harness(info)
            ime.input.open("hola ", 5)
            ime.typeReported("casa")
            // A rotation starts the view again with the same info; the app's restart brings a new one.
            ime.service.onStartInputView(if (restarting) field(start = 9) else info, restarting)
            ime.deliver()
            assertEquals("casa", ime.input.composing)
            ime.type("s")
            assertEquals("restarting $restarting", "hola casas", ime.text)
            assertEquals("casas", ime.service.word.word)
        }
    }

    private fun ImeHarness.back() {
        // Back only counts while the keyboard is on screen.
        ReflectionHelpers.setField(InputMethodService::class.java, service, "mDecorViewVisible", true)
        service.onKeyDown(KeyEvent.KEYCODE_BACK, KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK))
    }

    @Test
    fun `a panel keeps the word`() {
        val trips =
            mapOf<String, (ClipboardRig) -> Unit>(
                "emoji panel, ABC" to {
                    it.ime.openEmoji()
                    it.ime.tapPanel(EmojiPanelView.Kind.LETTERS)
                },
                "emoji panel, back" to {
                    it.ime.openEmoji()
                    it.ime.back()
                },
                "emoji search" to {
                    it.ime.openEmoji()
                    it.ime.tapPanel(EmojiPanelView.Kind.SEARCH)
                    it.ime.type("g")
                    it.ime.frame.search.onLetters()
                },
                "clipboard panel, ABC" to {
                    it.openPanel()
                    it.tap(ClipboardPanelView.Kind.LETTERS)
                }
            )
        for ((name, trip) in trips) {
            val rig = ClipboardRig(info = field())
            val ime = rig.ime
            rig.copy("gato")
            ime.type("ho")
            ime.idle()
            val strip = ime.frame.strip.slots.toList()
            trip(rig)
            ime.idle()
            assertEquals(name, ImeFrame.Mode.LETTERS, ime.frame.mode)
            assertEquals(name, "ho", ime.service.word.word)
            assertEquals(name, "ho", ime.input.composing)
            assertEquals(name, strip, ime.frame.strip.slots)
            ime.type("la")
            assertEquals(name, "hola", ime.text)
            assertEquals(name, "hola", ime.service.word.word)
        }
    }

    @Test
    fun `a field opened at a word takes it`() {
        for (position in listOf(7, -1)) {
            val ime = SuggestFixtures.harness(field())
            ime.type("casa")
            ime.service.onFinishInputView(false)
            ime.input.open("uno hol", 7)
            val info = field(start = position)
            ime.service.onStartInput(info, false)
            ime.service.onStartInputView(info, false)
            assertEquals("position $position", if (position < 0) "" else "hol", ime.service.word.word)
            // Without a position the word waits for the first report.
            if (position < 0) ime.selectionChanged(7)
            assertEquals("hol", ime.input.composing)
            ime.type("a")
            assertEquals("uno hola", ime.text)
            assertEquals("hola", ime.service.word.word)
        }
    }

    @Test
    fun `inserted content isn't taken as typed`() {
        val learned = FakeLearnedWords(language = "en")
        val rig =
            ClipboardRig(info = field(), language = "en") {
                learnedStore = { learned }
                prefs.putString(SettingsRepository.KEY_AUTOCORRECT, "true")
                prefs.putString(SettingsRepository.KEY_LEARNING, "automatic")
            }
        val ime = rig.ime
        ime.type("ho")
        ime.openEmoji()
        ime.tapEmoji(ime.frame.panel.targets().first { it.kind == EmojiPanelView.Kind.CELL }.emoji)
        ime.tapPanel(EmojiPanelView.Kind.LETTERS)
        assertEquals("", ime.service.word.word)
        assertNull(ime.input.composing)
        // The insert after a typed word, then on its own.
        rig.copy("teh")
        for (before in listOf("hola", "")) {
            ime.clear()
            ime.type(before)
            rig.openPanel()
            rig.tap(ClipboardPanelView.Kind.ITEM)
            ime.idle()
            ime.tap(Key.Type.SPACE)
            // The next action learns what was kept.
            ime.type("x")
            assertEquals(before + "teh x", ime.text)
        }
        assertEquals(emptyList<String>(), learned.rows.map { it.word })
    }

    /** Lets the field be asked for the word it took, a moment after the last letter. */
    private fun ImeHarness.pause(reports: Boolean) {
        if (reports) deliver() else input.reports.clear()
        advance(ASKED_MS)
        idle()
    }

    @Test
    fun `a full field keeps only what fits`() {
        for (reports in listOf(true, false)) {
            // With the pause the strip has shown it already; without, the delete finds out.
            for (pause in listOf(true, false)) {
                val name = "reports $reports, pause $pause"
                val ime = SuggestFixtures.harness(field())
                ime.input.maxLength = 4
                ime.type("holamu")
                if (pause) {
                    ime.pause(reports)
                    assertEquals(name, "hola", ime.service.word.word)
                    assertEquals(name, "hola", ime.frame.strip.slots[0])
                }
                ime.tap(Key.Type.DELETE)
                assertEquals(name, "hol", ime.text)
                assertEquals(name, "hol", ime.service.word.word)
                ime.tap(Key.Type.DELETE)
                assertEquals(name, "ho", ime.text)

                val next = SuggestFixtures.harness(field())
                next.input.maxLength = 5
                next.type("hola")
                next.tap(Key.Type.SPACE)
                next.type("xy")
                if (pause) {
                    next.pause(reports)
                    assertEquals(name, "", next.service.word.word)
                    assertEquals(name, listOf("", "", ""), next.frame.strip.slots)
                }
                next.tap(Key.Type.DELETE)
                assertEquals(name, "hola", next.text)
            }
        }
    }

    @Test
    fun `a cut word is not corrected or learned`() {
        fun harness(store: FakeLearnedWords, connect: ImeHarness.() -> Unit = {}): ImeHarness {
            val ime = SuggestFixtures.harness(field(), "en") {
                learnedStore = { store }
                prefs.putString(SettingsRepository.KEY_AUTOCORRECT, "true")
                prefs.putString(SettingsRepository.KEY_LEARNING, "automatic")
            }
            return ime.apply(connect)
        }
        // "teh" would be corrected, "zorb" learned.
        for ((typed, kept) in listOf("tehran" to "teh", "zorblat" to "zorb")) {
            for (room in listOf(false, true)) {
                val store = FakeLearnedWords(language = "en")
                val ime = harness(store)
                ime.input.set("ab ")
                ime.selectionChanged()
                ime.input.maxLength = 3 + kept.length
                ime.type(typed)
                if (room) {
                    ime.pause(reports = true)
                    // Deletes the "b" and comes back to the end of the word.
                    ime.tapField(2)
                    ime.deliver()
                    ime.tap(Key.Type.DELETE)
                    ime.deliver()
                    ime.tapField(ime.text.length)
                    ime.deliver()
                    ime.idle()
                    assertEquals(kept, ime.service.word.word)
                }
                ime.tap(Key.Type.SPACE)
                ime.type("x")
                ime.tap(Key.Type.DELETE)
                assertEquals("$typed, room $room", if (room) "a $kept" else "ab ${kept.dropLast(1)}", ime.text)
                assertEquals("$typed, room $room", emptyList<String>(), store.rows.map { it.word })
            }
        }
        // Its last letter deleted to make room: what is left is still a piece.
        val store = FakeLearnedWords(language = "en")
        val shorter = harness(store)
        shorter.input.maxLength = 5
        shorter.type("zorblat")
        shorter.tap(Key.Type.DELETE)
        shorter.tap(Key.Type.SPACE)
        shorter.tap(Key.Type.DELETE)
        assertEquals("zorb", shorter.text)
        assertEquals(emptyList<String>(), store.rows.map { it.word })
        // A field that gives no text, or an empty one: the word is what was typed, as ever.
        for (text in listOf(null, "")) {
            val ime = harness(FakeLearnedWords(language = "en")) {
                service.connection = {
                    object : InputConnectionWrapper(input, false) {
                        override fun getTextBeforeCursor(n: Int, flags: Int): CharSequence? = text
                    }
                }
            }
            ime.type("linu")
            ime.pause(reports = false)
            assertEquals("linu", ime.service.word.word)
            ime.tap(Key.Type.DELETE)
            assertEquals("lin", ime.text)
        }
    }

    private companion object {
        /** Longer than the wait before the field is asked. */
        const val ASKED_MS = 150L
    }
}
