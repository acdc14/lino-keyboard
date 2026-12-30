package io.github.acdc14.lino.emoji

import android.graphics.RectF
import android.text.InputType
import android.view.View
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
import io.github.acdc14.lino.theme.DockSide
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
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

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
        ime.holdClear()
        assertTrue(ime.frame.panel.recents.isEmpty())
        ime.tapPanel(EmojiPanelView.Kind.CLEAR)
        assertEquals("🐱", ime.frame.panel.recents.first())
        assertFalse("Clear is back", ime.frame.panel.canUndo)
        ime.holdClear()
        ime.tapPanel(EmojiPanelView.Kind.LETTERS)
        assertTrue(ime.service.recents.items.isEmpty())
        assertFalse(ime.service.recents.canUndo)
        ime.openEmoji()
        assertFalse("no Undo at the next open", ime.frame.panel.canUndo)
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
        ime.holdClear()
        assertTrue(ime.frame.panel.recents.isEmpty())
        ime.tapPanel(EmojiPanelView.Kind.CLEAR)
        assertEquals(listOf("🍔", "😀", "🐱"), ime.frame.panel.recents)
    }

    /** The recents on screen and how many rows they take. */
    private fun shownRecents(ime: ImeHarness): Pair<List<String>, Int> {
        val cells = recentsCells(ime)
        return cells.map { it.emoji } to cells.map { it.bounds.top }.distinct().size
    }

    @Test
    @Config(qualifiers = "w360dp-xxhdpi")
    fun `panel shows three rows of recents`() {
        val thirty = thirtyOne.take(30)
        val ime = seeded(*thirty.toTypedArray())
        fun check(where: String, shown: Int, rows: Int) {
            ime.frame.panel.showTab(EmojiGroup.RECENTS)
            assertEquals(where, thirty.take(shown) to rows, shownRecents(ime))
            assertEquals(where, thirty, ime.service.recents.items)
        }
        check("360 dp", 21, 3)
        ime.setting(SettingsRepository.KEY_SIDE_MARGIN, "large")
        reopen(ime)
        check("large margin", 18, 3)
        ime.setting(SettingsRepository.KEY_SIDE_MARGIN, "none")
        ime.oneHanded(DockSide.RIGHT)
        reopen(ime)
        check("one-handed", 18, 3)
        ime.oneHanded(null)
        reopen(ime)
        val panel = ime.frame.panel
        panel.layout(0, 0, (640 * panel.resources.displayMetrics.density).toInt(), panel.height)
        check("640 dp", 30, 3)
    }

    @Test
    fun `one tap clears nothing`() {
        val ime = seeded("😀", "🐱")
        ime.tapPanel(EmojiPanelView.Kind.CLEAR)
        assertEquals(listOf("😀", "🐱"), ime.frame.panel.recents)
        assertEquals(listOf("😀", "🐱"), ime.service.recents.items)
        assertTrue(ime.frame.panel.clearHint)
    }

    @Test
    fun `undo keeps the emoji used since the clear`() {
        val ime = seeded("😀", "🐱", "🍔")
        ime.holdClear()
        ime.tapEmoji("🐶")
        ime.tapEmoji("🐱")
        ime.frame.panel.showTab(EmojiGroup.RECENTS)
        assertTrue(ime.frame.panel.canUndo)
        assertTrue(ime.frame.panel.recents.isEmpty())
        ime.tapPanel(EmojiPanelView.Kind.CLEAR)
        assertEquals(listOf("🐱", "🐶", "😀", "🍔"), ime.frame.panel.recents)
        assertEquals(listOf("🐱", "🐶", "😀", "🍔"), ime.service.recents.items)

        val thirty = thirtyOne.take(30)
        val full = seeded(*thirty.toTypedArray())
        full.holdClear()
        full.tapEmoji("🐶")
        full.frame.panel.showTab(EmojiGroup.RECENTS)
        full.tapPanel(EmojiPanelView.Kind.CLEAR)
        assertEquals(listOf("🐶") + thirty.take(29), full.service.recents.items)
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

    @Test
    fun `clear leaves nothing in the backup`() {
        val ime = seeded("😀", "🐱")
        val file = File(ime.service.filesDir, AppPrefs.FILE)
        val files = listOf(file, File(file.path + ".bak"))
        fun onDisk(from: File) = EmojiRecents({ PrefsStore.read(from)!![EmojiRecents.KEY] }, {}).items
        for (kept in files) assertEquals(kept.name, listOf("😀", "🐱"), onDisk(kept))
        ime.holdClear()
        for (kept in files) assertFalse(kept.name, listOf("😀", "🐱").any { it in kept.readText() })
        ime.service.recents.undo()
        for (kept in files) assertEquals(kept.name, listOf("😀", "🐱"), onDisk(kept))
        ime.service.recents.clear()
        // The process ends with the panel open: whichever file is read, they stay cleared.
        for (kept in files) assertEquals(kept.name, emptyList<String>(), onDisk(kept))
        assertTrue(ImeHarness().service.recents.items.isEmpty())
    }

    @Test
    fun `every bundled emoji can be a recent`() {
        val all = EmojiCatalog.load(DirLayoutSource(File("src/main/assets/emoji")), listOf("en")) { true }.emoji.map { it.text }
        assertTrue("ℹ️" in all)
        for (emoji in all) {
            stored = null
            recents().add(emoji)
            assertEquals(emoji, listOf(emoji), recents().items)
        }
        for (other in listOf("abc", "12", "x")) assertEquals(other, emptyList<String>(), EmojiRecents({ other }, {}).items)
    }

    @Test
    @Config(qualifiers = "w360dp-xxhdpi")
    fun `recents are seen whole`() {
        val thirty = thirtyOne.take(30)
        val places =
            mapOf<String, ImeHarness.() -> Unit>(
                "no margin" to {},
                "large margin" to { setting(SettingsRepository.KEY_SIDE_MARGIN, "large") },
                "one-handed" to { oneHanded(DockSide.RIGHT) }
            )

        fun check(where: String, ime: ImeHarness, shown: Int) {
            val cells = recentsCells(ime)
            val density = ime.frame.resources.displayMetrics.density
            assertEquals(where, thirty.take(shown), cells.map { it.emoji })
            assertEquals(where, 0f, ime.frame.panel.scroll, 0f)
            // A row under the tabs or the bar would be cut: only the part in view takes taps.
            for (cell in cells) assertEquals(where, 48 * density, cell.bounds.height(), 0.5f)
        }
        for (height in listOf("normal", "low")) {
            for ((name, place) in places) {
                val ime = seeded(*thirty.toTypedArray()) { prefs.putString(SettingsRepository.KEY_HEIGHT, height) }
                // The prefs file is shared: the place before stays otherwise.
                ime.setting(SettingsRepository.KEY_SIDE_MARGIN, "none")
                ime.oneHanded(null)
                place(ime)
                ime.openEmoji()
                check("$height, $name", ime, if (name == "no margin") 21 else 18)
            }
        }
        RuntimeEnvironment.setQualifiers("w640dp-h360dp-land-xxhdpi")
        val ime = seeded(*thirty.toTypedArray())
        ime.oneHanded(null)
        ime.openEmoji()
        ime.frame.measure(
            View.MeasureSpec.makeMeasureSpec((640 * ime.frame.resources.displayMetrics.density).toInt(), View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        ime.frame.layout(0, 0, ime.frame.measuredWidth, ime.frame.measuredHeight)
        ime.frame.panel.showTab(EmojiGroup.RECENTS)
        check("landscape", ime, 30)
    }
}
