package io.github.acdc14.lino.emoji

import android.graphics.RectF
import android.text.InputType
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.ime.LinoInputMethodService
import io.github.acdc14.lino.layout.DirLayoutSource
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.LayoutSource
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.prefs.PrefsStore
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.suggest.SuggestFixtures
import io.github.acdc14.lino.suggest.SuggestFixtures.tapStripSlot
import io.github.acdc14.lino.suggest.SuggestionStripView
import java.io.File
import java.util.concurrent.Executor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
    fun `failed load keeps the recents`() {
        val shipped = DirLayoutSource(File("src/main/assets/emoji"))
        for (list in listOf(null, "", "# no emoji\n")) {
            var broken = true
            val ime = seeded("😀", "🐱") {
                emojiSource = {
                    object : LayoutSource by shipped {
                        override fun read(name: String) = if (broken && name == EmojiAsset.LIST) list else shipped.read(name)
                    }
                }
            }
            ime.idle()
            assertNull(ime.frame.panel.catalog)
            assertEquals(listOf("😀", "🐱"), ime.service.recents.items)
            assertEquals(listOf("😀", "🐱"), ImeHarness().service.recents.items)
            broken = false
            reopen(ime)
            assertNotNull(ime.frame.panel.catalog)
            assertEquals(listOf("😀", "🐱"), ime.frame.panel.recents)
        }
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

    private fun seeded(vararg newestFirst: String, configure: LinoInputMethodService.() -> Unit = {}): ImeHarness {
        val ime = ImeHarness(configure = configure)
        // Harnesses share the prefs file: start from no recents.
        ime.service.recents.clear()
        ime.service.recents.settle()
        newestFirst.reversed().forEach(ime.service.recents::add)
        ime.openEmoji()
        ime.frame.panel.showTab(EmojiGroup.RECENTS)
        return ime
    }

    private fun recentsCells(ime: ImeHarness) =
        ime.frame.panel.targets().filter { it.kind == EmojiPanelView.Kind.CELL && it.group == EmojiGroup.RECENTS }

    private fun reopen(ime: ImeHarness) {
        ime.tapPanel(EmojiPanelView.Kind.LETTERS)
        ime.openEmoji()
    }

    @Test
    fun `order stays while the panel is open`() {
        val ime = seeded("😀", "🐱", "🍔")
        val before = recentsCells(ime).map { it.emoji to RectF(it.bounds) }
        repeat(3) { i ->
            val burger = recentsCells(ime).first { it.emoji == "🍔" }.bounds
            ime.tapIn(ime.frame.panel, burger.centerX(), burger.centerY())
            assertEquals(listOf("😀", "🐱", "🍔"), ime.frame.panel.recents)
            assertEquals(before, recentsCells(ime).map { it.emoji to RectF(it.bounds) })
            if (i == 0) assertEquals(listOf("🍔", "😀", "🐱"), ime.service.recents.items)
        }
        assertEquals("🍔🍔🍔", ime.text)
    }

    @Test
    fun `new order applies at the next open`() {
        val ime = seeded("😀", "🐱", "🍔")
        ime.tapEmoji("🍔")
        reopen(ime)
        assertEquals(listOf("🍔", "😀", "🐱"), ime.frame.panel.recents)
        val hidden = seeded("😀", "🐱", "🍔")
        hidden.tapEmoji("🍔")
        hidden.service.onFinishInputView(true)
        hidden.service.onStartInputView(ImeHarness.textField(), false)
        hidden.openEmoji()
        assertEquals(listOf("🍔", "😀", "🐱"), hidden.frame.panel.recents)
    }

    @Test
    fun `first use shows at the next open`() {
        val ime = seeded("😀", "🐱")
        val smileysTop = ime.frame.panel.targets().first {
            it.kind == EmojiPanelView.Kind.CELL && it.group != EmojiGroup.RECENTS
        }.bounds.top
        val dog = checkNotNull(ime.frame.panel.cellOf("🐶", EmojiGroup.ANIMALS_NATURE)).bounds
        ime.tapIn(ime.frame.panel, dog.centerX(), dog.centerY())
        assertEquals(listOf("😀", "🐱"), ime.frame.panel.recents)
        ime.frame.panel.showTab(EmojiGroup.RECENTS)
        assertEquals(
            smileysTop,
            ime.frame.panel.targets().first {
                it.kind == EmojiPanelView.Kind.CELL && it.group != EmojiGroup.RECENTS
            }.bounds.top
        )
        reopen(ime)
        assertEquals("🐶", ime.frame.panel.recents.first())

        val empty = seeded()
        empty.tapEmoji("😀")
        assertTrue(empty.frame.panel.recents.isEmpty())
        reopen(empty)
        assertEquals(listOf("😀"), empty.frame.panel.recents)
    }

    @Test
    fun `use persisted before the panel closes`() {
        val ime = seeded("😀")
        ime.tapEmoji("🐶")
        val next = ImeHarness()
        assertEquals("🐶", next.service.recents.items.first())
    }

    @Test
    fun `clear and undo refresh at once`() {
        val ime = seeded("😀", "🐱")
        ime.tapEmoji("🍔")
        ime.frame.panel.showTab(EmojiGroup.RECENTS)
        ime.tapPanel(EmojiPanelView.Kind.CLEAR)
        assertTrue(ime.frame.panel.recents.isEmpty())
        ime.tapPanel(EmojiPanelView.Kind.CLEAR)
        assertEquals(listOf("🍔", "😀", "🐱"), ime.frame.panel.recents)
    }

    @Test
    fun `search keeps the panel's order`() {
        val ime = seeded("😀")
        ime.tapPanel(EmojiPanelView.Kind.SEARCH)
        ime.type("cat")
        val (found, cell) = ime.frame.search.resultCells().first()
        ime.tapIn(ime.frame.search, cell.centerX(), cell.centerY())
        assertEquals(found, ime.service.recents.items.first())
        ime.tap(Key.Type.EMOJI)
        ime.idle()
        ImeHarness.layOut(ime.frame)
        assertEquals(listOf("😀"), ime.frame.panel.recents)
        reopen(ime)
        assertEquals(listOf(found, "😀"), ime.frame.panel.recents)
    }

    @Test
    fun `flagged fields keep the recents rule`() {
        fun info(options: Int) = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            imeOptions = options
        }
        for (options in listOf(0, EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING)) {
            for (always in listOf(false, true)) {
                val ime = SuggestFixtures.harness(info(options)) {
                    prefs.putString(SettingsRepository.KEY_ALWAYS_SUGGESTIONS, "$always")
                }
                ime.service.recents.clear()
                ime.service.recents.settle()
                ime.openEmoji()
                ime.tapEmoji("🐱")
                ime.tapPanel(EmojiPanelView.Kind.LETTERS)
                var expected = if (options == 0) listOf("🐱") else emptyList()
                assertEquals("panel, $options, $always", expected, ime.service.recents.items)
                if (!always) continue
                ime.clear()
                ime.type("pizza")
                ime.idle()
                ime.tapStripSlot(SuggestionStripView.EMOJI)
                if (options == 0) expected = listOf("🍕") + expected
                assertEquals("strip, $options", expected, ime.service.recents.items)
            }
        }
    }
}
