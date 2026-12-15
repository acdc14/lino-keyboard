package io.github.acdc14.lino.emoji

import android.text.InputType
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.prefs.PrefsStore
import io.github.acdc14.lino.suggest.SuggestFixtures
import io.github.acdc14.lino.suggest.SuggestFixtures.tapStripSlot
import io.github.acdc14.lino.suggest.SuggestionStripView
import java.io.File
import java.util.concurrent.Executor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RecentsTest {
    private var stored: String? = null

    private fun recents() = EmojiRecents({ stored }, { stored = it })

    private val thirtyOne = (0x1F600..0x1F61E).map { String(Character.toChars(it)) }

    @Test
    fun `keeps last thirty`() {
        val recents = recents()
        thirtyOne.forEach(recents::add)
        assertEquals(thirtyOne.reversed().take(30), recents.items)
        assertEquals(recents.items, recents().items)
    }

    @Test
    fun `reuse moves to front`() {
        val recents = recents()
        listOf("😀", "🐱", "🍔").forEach(recents::add)
        recents.add("😀")
        assertEquals(listOf("😀", "🍔", "🐱"), recents.items)
    }

    @Test
    fun `recents persist`() {
        val first = ImeHarness()
        first.openEmoji()
        first.tapEmoji("🐱")
        first.tapEmoji("😀")
        val again = ImeHarness()
        again.openEmoji()
        assertEquals(listOf("😀", "🐱"), again.frame.panel.recents.take(2))
        // On disk too: a fresh store over the same file reads them back.
        val file = File(first.service.filesDir, AppPrefs.FILE)
        val disk = PrefsStore(file, Executor(Runnable::run))
        assertEquals(listOf("😀", "🐱"), EmojiRecents({ disk.string(EmojiRecents.KEY) }, {}).items)
        // Invalid stored entries are dropped.
        assertEquals(listOf("🐱"), EmojiRecents({ "🐱 abc  12 \u0000x" }, {}).items)
    }

    @Test
    fun `incognito does not record`() {
        val incognito =
            EditorInfo().apply {
                inputType = InputType.TYPE_CLASS_TEXT
                imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
            }
        val ime = ImeHarness(incognito)
        val before = ime.service.recents.items
        ime.openEmoji()
        ime.tapEmoji("🐱")
        assertEquals("🐱", ime.text)
        assertEquals(before, ime.service.recents.items)
    }

    @Test
    fun `clear with undo`() {
        val recents = recents()
        listOf("😀", "🐱").forEach(recents::add)
        recents.clear()
        assertTrue(recents.items.isEmpty())
        assertTrue(recents.canUndo)
        recents.undo()
        assertEquals(listOf("🐱", "😀"), recents.items)
        recents.clear()
        recents.settle()
        assertFalse(recents.canUndo)
        recents.undo()
        assertTrue(recents.items.isEmpty())
        assertEquals("", stored)

        // In the panel: clear and undo from the bar; closing makes the clear final.
        val ime = ImeHarness()
        ime.openEmoji()
        ime.tapEmoji("🐱")
        ime.frame.panel.showTab(EmojiGroup.RECENTS)
        ime.tapPanel(EmojiPanelView.Kind.CLEAR)
        assertTrue(ime.frame.panel.recents.isEmpty())
        ime.tapPanel(EmojiPanelView.Kind.CLEAR)
        assertEquals("🐱", ime.frame.panel.recents.first())
        ime.tapPanel(EmojiPanelView.Kind.CLEAR)
        ime.tapPanel(EmojiPanelView.Kind.LETTERS)
        assertTrue(ime.service.recents.items.isEmpty())
        assertFalse(ime.service.recents.canUndo)
    }

    @Test
    fun `strip insert follows learning policy`() {
        val text = SuggestFixtures.harness()
        text.type("pizza")
        text.idle()
        text.tapStripSlot(SuggestionStripView.EMOJI)
        assertEquals("🍕", text.service.recents.items.first())
        val noLearning =
            listOf(
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            ).map { type -> EditorInfo().apply { inputType = type } } +
                EditorInfo().apply {
                    inputType = InputType.TYPE_CLASS_TEXT
                    imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
                }
        for (info in noLearning) {
            val ime = SuggestFixtures.harness(info)
            ime.service.recents.add("🐱")
            val before = ime.service.recents.items
            ime.type("pizza")
            ime.idle()
            ime.tapStripSlot(SuggestionStripView.EMOJI)
            assertTrue(ime.text, ime.text.endsWith("🍕 "))
            assertEquals(before, ime.service.recents.items)
        }
    }
}
