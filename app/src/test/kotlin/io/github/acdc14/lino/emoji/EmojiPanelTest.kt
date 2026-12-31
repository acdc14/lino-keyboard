package io.github.acdc14.lino.emoji

import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.RectF
import android.inputmethodservice.InputMethodService
import android.os.SystemClock
import android.text.InputType
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.R
import io.github.acdc14.lino.a11y.Nodes
import io.github.acdc14.lino.ime.ImeFrame
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.suggest.SuggestFixtures
import io.github.acdc14.lino.suggest.SuggestionStripView
import io.github.acdc14.lino.theme.DockSide
import io.github.acdc14.lino.theme.PaintSet
import io.github.acdc14.lino.theme.SideMargin
import io.github.acdc14.lino.theme.Spacing
import io.github.acdc14.lino.theme.ThemeFixtures
import java.util.Locale
import java.util.concurrent.Executor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLog
import org.robolectric.util.ReflectionHelpers

@RunWith(RobolectricTestRunner::class)
class EmojiPanelTest {
    @Test
    fun `tap inserts emoji`() {
        val ime = ImeHarness()
        ime.openEmoji()
        assertEquals(ImeFrame.Mode.PANEL, ime.frame.mode)
        // The keys' place and the strip's (emoji/R10).
        assertEquals(ime.view.height - ime.view.keyboardTop + ime.frame.keysTop - ime.frame.contentTop, ime.frame.panel.height)
        ime.tapEmoji("😀")
        assertEquals("😀", ime.text)
        assertEquals(ImeFrame.Mode.PANEL, ime.frame.mode)
        // Delete removes one grapheme; ABC goes back to the letters.
        ime.tapEmoji("👍")
        ime.tapPanel(EmojiPanelView.Kind.DELETE)
        assertEquals("😀", ime.text)
        ime.tapPanel(EmojiPanelView.Kind.LETTERS)
        assertEquals(ImeFrame.Mode.LETTERS, ime.frame.mode)
    }

    @Test
    fun `tab jumps to category`() {
        val ime = ImeHarness()
        ime.openEmoji()
        for (group in listOf(EmojiGroup.FOOD_DRINK, EmojiGroup.FLAGS, EmojiGroup.ANIMALS_NATURE)) {
            ime.tapPanel(EmojiPanelView.Kind.TAB, group)
            assertEquals(group, ime.frame.panel.selectedTab)
            val first = ime.frame.panel.targets().first { it.kind == EmojiPanelView.Kind.CELL }
            assertEquals(group, first.group)
        }
    }

    @Test
    fun `panel opened from symbols returns to letters`() {
        val leave: List<(ImeHarness) -> Unit> =
            listOf(
                { it.tapPanel(EmojiPanelView.Kind.LETTERS) },
                { it.service.onKeyDown(KeyEvent.KEYCODE_BACK, KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK)) }
            )
        for (back in leave) {
            val ime = ImeHarness()
            // Back only counts while the keyboard is on screen.
            ReflectionHelpers.setField(InputMethodService::class.java, ime.service, "mDecorViewVisible", true)
            ime.tapLabel("?123")
            ime.openEmoji()
            assertEquals(ImeFrame.Mode.PANEL, ime.frame.mode)
            back(ime)
            assertEquals(ImeFrame.Mode.LETTERS, ime.frame.mode)
            assertEquals(Layer.LETTERS, ime.view.layer)
        }
    }

    @Test
    fun `no emoji key in password fields`() {
        val password = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD }
        val ime = ImeHarness(password)
        for (layer in Layer.entries) {
            ime.view.layer = layer
            assertEquals("$layer", -1, ime.index(Key.Type.EMOJI))
        }
        ime.setting("number_row", "false", ImeHarness.textField())
        assertTrue(ime.index(Key.Type.EMOJI) >= 0)
    }

    @Test
    fun `panel opens before catalog loads`() {
        val pending = mutableListOf<Runnable>()
        val ime = ImeHarness(configure = { emojiLoader = Executor { pending += it } })
        ime.service.recents.add("🐱")
        ime.openEmoji()
        // The load waits on its own thread; the panel already shows the recents.
        assertEquals(1, pending.size)
        assertEquals(ImeFrame.Mode.PANEL, ime.frame.mode)
        assertNull(ime.frame.panel.catalog)
        assertEquals(EmojiGroup.RECENTS, ime.frame.panel.selectedTab)
        assertEquals(listOf("🐱"), ime.frame.panel.targets().filter { it.kind == EmojiPanelView.Kind.CELL }.map { it.emoji })
        pending.single().run()
        ime.idle()
        assertTrue(ime.frame.panel.catalog!!.emoji.size > 1000)
    }

    @Test
    fun `new input view keeps the loaded catalog`() {
        val ime = ImeHarness()
        ime.openEmoji()
        val catalog = checkNotNull(ime.frame.panel.catalog)
        // Rotating or switching the system theme recreates the view; the catalog lives in the service.
        val recreated = ime.service.onCreateInputView() as ImeFrame
        assertSame(catalog, recreated.panel.catalog)
    }

    @Test
    fun `grid draws only visible rows`() {
        val ime = ImeHarness()
        ime.openEmoji()
        val panel = ime.frame.panel
        ime.tapPanel(EmojiPanelView.Kind.TAB, EmojiGroup.TRAVEL_PLACES)
        val canvas = Canvas(Bitmap.createBitmap(panel.width, panel.height, Bitmap.Config.ARGB_8888))
        panel.draw(canvas)
        val visible = (panel.gridBottom - panel.gridTop) / (48 * panel.resources.displayMetrics.density)
        assertTrue("${panel.drawnRows} rows drawn for $visible visible", panel.drawnRows <= visible.toInt() + 2)
        assertTrue(panel.drawnRows >= 1)
        assertFalse(panel.catalog!!.emoji.size / 8 <= panel.drawnRows)
    }

    // 372 dp: room for eight 45 dp columns, but not for eight of 48 dp.
    @Test
    fun `emoji cells keep the minimum touch size`() {
        val ime = ImeHarness()
        ime.openEmoji()
        val panel = ime.frame.panel
        val density = panel.resources.displayMetrics.density
        val width = (372 * density).toInt()
        panel.measure(
            View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(panel.height, View.MeasureSpec.EXACTLY)
        )
        panel.layout(0, 0, width, panel.height)
        val cells = panel.targets().filter { it.kind == EmojiPanelView.Kind.CELL }
        assertTrue(cells.isNotEmpty())
        // Rows cut by the grid's edges are partly hidden; widths are never cut.
        assertTrue(cells.all { it.bounds.width() >= 48 * density - 0.5f })
    }

    @Test
    fun `catalog loads once for strip and panel`() {
        var loads = 0
        val ime = SuggestFixtures.harness {
            emojiLoader = Executor {
                loads++
                it.run()
            }
        }
        ime.type("gato")
        ime.idle()
        assertEquals(1, loads)
        ime.openEmoji()
        ime.idle()
        assertEquals(1, loads)
        assertNotNull(ime.frame.panel.catalog)
    }

    /** What the emoji loader logged when it failed. */
    private fun failures() = ShadowLog.getLogs().filter { "emoji unavailable" in it.msg }

    @Test
    fun `failed load is tried again`() {
        ShadowLog.clear()
        val ime = SuggestFixtures.harness { emojiRenderable = { throw IllegalStateException("secreto") } }
        ime.service.recents.add("🐱")
        ime.type("gato")
        ime.idle()
        assertEquals("gato", ime.text)
        assertEquals(listOf("emoji unavailable: IllegalStateException"), failures().map { it.msg })
        assertNull(failures().single().throwable)

        // The panel tries again; failing, it stays as while loading.
        ime.openEmoji()
        ime.idle()
        assertEquals(2, failures().size)
        assertNull(ime.frame.panel.catalog)
        assertEquals(listOf("🐱"), cells(ime.frame.panel).map { it.emoji })

        ime.service.emojiRenderable = { true }
        ime.tapPanel(EmojiPanelView.Kind.LETTERS)
        ime.openEmoji()
        ime.idle()
        ime.tapPanel(EmojiPanelView.Kind.TAB, EmojiGroup.FOOD_DRINK)
        assertEquals(EmojiGroup.FOOD_DRINK, cells(ime.frame.panel).first().group)
        assertEquals(2, failures().size)
    }

    @Test
    fun `failed load is not repeated at every word`() {
        var loads = 0
        val ime = SuggestFixtures.harness {
            emojiRenderable = { throw IllegalStateException() }
            emojiLoader = Executor {
                loads++
                it.run()
            }
        }
        repeat(10) {
            ime.type("gato ")
            ime.idle()
        }
        assertEquals(1, loads)
        ime.service.onFinishInputView(true)
        ime.service.onStartInputView(ImeHarness.textField(), false)
        repeat(2) {
            ime.type("gato ")
            ime.idle()
        }
        assertEquals(2, loads)
    }

    @Test
    fun `tabs and search take the strip's place`() {
        val ime = SuggestFixtures.harness()
        val stripTop = ime.frame.strip.top
        // Opened before anything is typed: the tabs go where the strip was.
        ime.openEmoji()
        assertEquals(View.GONE, ime.frame.strip.visibility)
        assertEquals(stripTop, ime.frame.panel.top)
        assertEquals(ime.frame.panel.top, ime.frame.contentTop)
        // Search puts its bar in the strip's place.
        ime.tapPanel(EmojiPanelView.Kind.SEARCH)
        ime.idle()
        assertEquals(View.GONE, ime.frame.strip.visibility)
        assertEquals(View.VISIBLE, ime.frame.search.visibility)
        assertEquals(ime.frame.search.top, ime.frame.contentTop)
        ime.frame.search.onLetters()
        ime.idle()
        assertEquals(View.VISIBLE, ime.frame.strip.visibility)
        assertEquals(listOf("", "", ""), ime.frame.strip.slots)
        assertEquals(ime.frame.strip.top, ime.frame.contentTop)
    }

    private fun cells(panel: EmojiPanelView) = panel.targets().filter { it.kind == EmojiPanelView.Kind.CELL }

    @Test
    fun `separator after recents`() {
        val ime = ImeHarness()
        listOf("🐱", "😀").forEach(ime.service.recents::add)
        ime.openEmoji()
        val panel = ime.frame.panel
        panel.showTab(EmojiGroup.RECENTS)
        val density = panel.resources.displayMetrics.density
        val recents = cells(panel).filter { it.group == EmojiGroup.RECENTS }
        val smileys = cells(panel).first { it.group == EmojiGroup.SMILEYS_PEOPLE }
        assertEquals(listOf("😀", "🐱"), recents.map { it.emoji })
        assertEquals(recents.first().bounds.bottom + Spacing.S * density, smileys.bounds.top, 0.5f)
        // The line: 1 dp, centered in the band, inset 16 dp each side.
        val line = RectF()
        assertTrue(panel.separatorBounds(line))
        assertEquals(density, line.height(), 0.01f)
        assertEquals((recents.first().bounds.bottom + smileys.bounds.top) / 2, line.centerY(), 0.5f)
        assertEquals(Spacing.L * density, line.left, 0.01f)
        assertEquals(panel.width - Spacing.L * density, line.right, 0.01f)
    }

    @Test
    fun `separator with empty recents and while loading`() {
        val ime = ImeHarness()
        ime.openEmoji()
        val panel = ime.frame.panel
        panel.showTab(EmojiGroup.RECENTS)
        val density = panel.resources.displayMetrics.density
        // The hint row, then the band, then the first group.
        assertEquals(panel.gridTop + (48 + Spacing.S) * density, cells(panel).first().bounds.top, 0.5f)

        val pending = mutableListOf<Runnable>()
        val loading = ImeHarness(configure = { emojiLoader = Executor { pending += it } })
        loading.service.recents.add("🐱")
        loading.openEmoji()
        val only = cells(loading.frame.panel)
        assertEquals(listOf("🐱"), only.map { it.emoji })
        assertFalse(loading.frame.panel.separatorBounds(RectF()))
        pending.single().run()
        loading.idle()
        ImeHarness.layOut(loading.frame)
        val first = cells(loading.frame.panel).first { it.group == EmojiGroup.SMILEYS_PEOPLE }
        assertEquals(only.single().bounds.bottom + Spacing.S * density, first.bounds.top, 0.5f)
    }

    @Test
    fun `separator takes no touch and keeps tab jumps`() {
        val ime = ImeHarness()
        ime.service.recents.add("🐱")
        ime.openEmoji()
        val panel = ime.frame.panel
        panel.showTab(EmojiGroup.RECENTS)
        val cat = cells(panel).first { it.group == EmojiGroup.RECENTS }.bounds
        val bandY = cat.bottom + Spacing.S * panel.resources.displayMetrics.density / 2
        assertNull(panel.targets().firstOrNull { it.bounds.contains(cat.centerX(), bandY) })
        ime.tapIn(panel, cat.centerX(), bandY)
        assertEquals("", ime.text)
        ime.tapPanel(EmojiPanelView.Kind.TAB, EmojiGroup.SMILEYS_PEOPLE)
        assertEquals(EmojiGroup.SMILEYS_PEOPLE, panel.selectedTab)
        assertEquals(panel.gridTop, cells(panel).first().bounds.top, 0.5f)
        ime.tapPanel(EmojiPanelView.Kind.TAB, EmojiGroup.TRAVEL_PLACES)
        assertEquals(EmojiGroup.TRAVEL_PLACES, panel.selectedTab)
        assertEquals(panel.gridTop, cells(panel).first { it.group == EmojiGroup.TRAVEL_PLACES }.bounds.top, 0.5f)
    }

    @Test
    @Config(qualifiers = "w360dp-xxhdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `emoji glyphs fit and keep seven columns`() {
        for (fontScale in listOf(1f, 2f)) {
            RuntimeEnvironment.setFontScale(fontScale)
            val ime = SuggestFixtures.harness()
            ime.openEmoji()
            val panel = ime.frame.panel
            val density = panel.resources.displayMetrics.density
            val min = 48 * density - 0.5f
            val row = cells(panel).filter { it.group == EmojiGroup.SMILEYS_PEOPLE }.groupBy { it.bounds.top }.values.first()
            assertEquals(7, row.size)
            for (cell in row) assertTrue(cell.bounds.width() >= min && cell.bounds.height() >= min)

            ime.tapPanel(EmojiPanelView.Kind.SEARCH)
            ime.type("gato")
            ime.idle()
            val result = ime.frame.search.resultCells().first().second
            // The strip has no height while searching.
            ime.frame.mode = ImeFrame.Mode.LETTERS
            ime.idle()
            ime.frame.strip.show("gato", emptyList(), emoji = GRIN)
            val slot = ime.frame.strip.slot(SuggestionStripView.EMOJI)

            val paint = PaintSet(ThemeFixtures.theme("lino", dark = false), density, fontScale).emojiGlyph
            val glyph = Rect().also { paint.getTextBounds(GRIN, 0, GRIN.length, it) }
            assertFalse("no glyph measured", glyph.isEmpty)
            for ((where, cell) in listOf("grid" to row.first().bounds, "search" to result, "strip" to slot)) {
                // Where KeyboardPainter.label draws it: centered, on the paint's own baseline.
                val drawn = RectF(glyph)
                drawn.offset(
                    cell.centerX() - paint.measureText(GRIN) / 2,
                    cell.centerY() - (paint.ascent() + paint.descent()) / 2
                )
                assertTrue("$where at $fontScale: $drawn outside $cell", cell.contains(drawn))
            }
        }
    }

    @Test
    fun `a restart keeps the panel and the search`() {
        val ime = SuggestFixtures.harness()
        ime.openEmoji()
        ime.tapPanel(EmojiPanelView.Kind.TAB, EmojiGroup.FOOD_DRINK)
        val shown = ime.frame.panel.targets().filter { it.kind == EmojiPanelView.Kind.CELL }.map { it.emoji }
        ime.restart()
        assertEquals(ImeFrame.Mode.PANEL, ime.frame.mode)
        assertEquals(EmojiGroup.FOOD_DRINK, ime.frame.panel.selectedTab)
        assertEquals(shown, ime.frame.panel.targets().filter { it.kind == EmojiPanelView.Kind.CELL }.map { it.emoji })

        ime.tapPanel(EmojiPanelView.Kind.SEARCH)
        ime.type("ga")
        val results = ime.frame.search.results
        assertTrue(results.isNotEmpty())
        ime.restart()
        assertEquals(ImeFrame.Mode.SEARCH, ime.frame.mode)
        assertEquals("ga", ime.frame.search.query)
        assertEquals(results, ime.frame.search.results)
        ime.type("t")
        assertEquals("gat", ime.frame.search.query)
        assertEquals("", ime.text)

        // Back on the letters all is as if the field had never restarted, the strip's emoji slot too.
        ime.frame.search.onLetters()
        ime.type("gato")
        ime.idle()
        assertEquals("gato", ime.text)
        assertTrue(ime.frame.strip.emojiSlot)
        assertNotNull(ime.frame.strip.emoji)
    }

    @Test
    fun `only a restart keeps the panel`() {
        val leaves =
            mapOf<String, (ImeHarness) -> Unit>(
                "another field" to { it.newField(ImeHarness.textField()) },
                "hidden and shown" to {
                    val info = ImeHarness.textField()
                    it.service.onFinishInputView(false)
                    it.service.onStartInputView(info, false)
                },
                "hidden, then restarted" to {
                    it.service.onFinishInputView(false)
                    it.restart()
                },
                "the view starts again" to { it.service.onStartInputView(ImeHarness.textField(), false) }
            )
        for ((name, leave) in leaves) {
            for (search in listOf(false, true)) {
                val ime = ImeHarness()
                ime.openEmoji()
                if (search) ime.tapPanel(EmojiPanelView.Kind.SEARCH)
                leave(ime)
                assertEquals("$name, search $search", ImeFrame.Mode.LETTERS, ime.frame.mode)
            }
        }
    }

    private companion object {
        const val GRIN = "😀"
    }

    @Test
    @Config(qualifiers = "w360dp-xxhdpi")
    fun `panel keeps inside the side margins`() {
        val columns = mapOf(SideMargin.NONE to 7, SideMargin.SMALL to 7, SideMargin.MEDIUM to 7, SideMargin.LARGE to 6)
        for ((margin, expected) in columns) {
            val ime = ImeHarness()
            ime.setting(SettingsRepository.KEY_SIDE_MARGIN, margin.name.lowercase())
            ime.openEmoji()
            val panel = ime.frame.panel
            val density = panel.resources.displayMetrics.density
            val m = margin.dp * density
            val width = panel.width.toFloat()
            val where = "$margin"
            assertEquals(where, m, panel.insets.left, 0.5f)
            for (t in panel.targets()) {
                assertTrue("$where ${t.kind} ${t.bounds}", t.bounds.left >= m - 0.5f && t.bounds.right <= width - m + 0.5f)
            }
            assertEquals(where, 9, panel.targets().count { it.kind == EmojiPanelView.Kind.TAB })
            val row = cells(panel).filter { it.group == EmojiGroup.SMILEYS_PEOPLE }.groupBy { it.bounds.top }.values.first()
            assertEquals(where, expected, row.size)
            for (cell in cells(panel)) assertTrue(where, cell.bounds.width() >= 48 * density - 0.5f)
            for (cell in row) assertTrue(where, cell.bounds.height() >= 48 * density - 0.5f)
            // Clear and Undo fit whole, in en and es.
            panel.hasRecents = true
            panel.showTab(EmojiGroup.RECENTS)
            val clear = panel.targets().first { it.kind == EmojiPanelView.Kind.CLEAR }.bounds
            val paint = PaintSet(ThemeFixtures.theme("lino", dark = false), density, panel.resources.configuration.fontScale).stripText
            for (language in listOf("en", "es")) {
                val config = Configuration(panel.resources.configuration).apply { setLocale(Locale.forLanguageTag(language)) }
                val strings = panel.context.createConfigurationContext(config).resources
                for (id in listOf(R.string.EMOJI_CLEAR, R.string.EMOJI_UNDO)) {
                    val text = strings.getString(id)
                    assertTrue("$where $language $text", paint.measureText(text) <= clear.width())
                }
            }
            // A tap or a drag that starts in the margin does nothing.
            panel.showTab(EmojiGroup.SMILEYS_PEOPLE)
            val before = cells(panel).map { it.emoji to RectF(it.bounds) }
            val y = row.first().bounds.centerY()
            if (m > 0f) {
                for (x in listOf(m / 2, width - m / 2)) {
                    ime.tapIn(panel, x, y)
                    ime.tapIn(panel, x, panel.targets().first { it.kind == EmojiPanelView.Kind.TAB }.bounds.centerY())
                    ime.tapIn(panel, x, panel.targets().first { it.kind == EmojiPanelView.Kind.DELETE }.bounds.centerY())
                    val now = SystemClock.uptimeMillis()
                    for ((action, dy) in listOf(
                        MotionEvent.ACTION_DOWN to 0f,
                        MotionEvent.ACTION_MOVE to -200f,
                        MotionEvent.ACTION_UP to -200f
                    )) {
                        val event = MotionEvent.obtain(now, now, action, x, y + dy, 0)
                        panel.dispatchTouchEvent(event)
                        event.recycle()
                    }
                }
            }
            assertEquals(where, "", ime.text)
            assertEquals(where, EmojiGroup.SMILEYS_PEOPLE, panel.selectedTab)
            assertEquals(where, before, cells(panel).map { it.emoji to RectF(it.bounds) })
        }
    }

    @Test
    @Config(qualifiers = "w360dp-xxhdpi")
    fun `panel fits in one-handed mode`() {
        for (side in DockSide.entries) {
            val ime = ImeHarness()
            ime.oneHanded(side)
            ime.openEmoji()
            val panel = ime.frame.panel
            val density = panel.resources.displayMetrics.density
            val left = panel.insets.left
            val right = panel.width - panel.insets.right
            assertEquals(304 * density, right - left, 0.5f)
            panel.hasRecents = true
            panel.showTab(EmojiGroup.RECENTS)
            val clear = panel.targets().first { it.kind == EmojiPanelView.Kind.CLEAR }.bounds
            val paint = PaintSet(ThemeFixtures.theme("lino", dark = false), density, panel.resources.configuration.fontScale).stripText
            for (language in listOf("en", "es")) {
                val config = Configuration(panel.resources.configuration).apply { setLocale(Locale.forLanguageTag(language)) }
                val strings = panel.context.createConfigurationContext(config).resources
                for (id in listOf(R.string.EMOJI_CLEAR, R.string.EMOJI_UNDO)) {
                    assertTrue("$side $language", paint.measureText(strings.getString(id)) <= clear.width())
                }
            }
            for (group in listOf(EmojiGroup.RECENTS, EmojiGroup.SMILEYS_PEOPLE)) {
                panel.showTab(group)
                for (t in panel.targets()) {
                    assertTrue("$side ${t.kind} ${t.bounds}", t.bounds.left >= left - 0.5f && t.bounds.right <= right + 0.5f)
                }
            }
            val tabs = panel.targets().filter { it.kind == EmojiPanelView.Kind.TAB }
            assertEquals(9, tabs.size)
            for (tab in tabs) assertEquals(33.8f * density, tab.bounds.width(), 0.5f)
            val row = cells(panel).filter { it.group == EmojiGroup.SMILEYS_PEOPLE }.groupBy { it.bounds.top }.values.first()
            assertEquals(6, row.size)
            for (cell in row) assertTrue(cell.bounds.width() >= 48 * density - 0.5f && cell.bounds.height() >= 48 * density - 0.5f)
        }
    }

    private val noSuggestions = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS }

    private fun tabs(panel: EmojiPanelView) = panel.targets().filter { it.kind == EmojiPanelView.Kind.TAB }

    /** The tabs are 40 dp tall [inStrip], or 48, from the panel's top, which is where touches start, and the grid goes from them to the bar. */
    private fun assertTabs(where: String, ime: ImeHarness, inStrip: Boolean) {
        val frame = ime.frame
        val panel = frame.panel
        val density = panel.resources.displayMetrics.density
        val height = (if (inStrip) 40 else 48) * density
        assertEquals(where, 9, tabs(panel).size)
        for (tab in tabs(panel)) {
            assertEquals(where, 0f, tab.bounds.top, 0f)
            assertEquals(where, height, tab.bounds.bottom, 0f)
        }
        assertEquals(where, View.GONE, frame.strip.visibility)
        assertEquals(where, panel.top, frame.contentTop)
        assertEquals(where, if (inStrip) 40 * density else 0f, (frame.keysTop - panel.top).toFloat(), 1f)
        assertEquals(where, frame.height, panel.bottom)
        assertEquals(where, height, panel.gridTop, 0f)
        assertEquals(where, panel.height - 48 * density, panel.gridBottom, 0f)
        val bar = panel.targets().first { it.kind == EmojiPanelView.Kind.LETTERS }.bounds
        assertEquals(where, panel.gridBottom, bar.top, 0f)
    }

    @Test
    @Config(qualifiers = "w360dp-xxhdpi")
    fun `tabs follow the strip`() {
        val untyped = EditorInfo().apply { inputType = InputType.TYPE_NULL }
        for ((name, info) in mapOf("no suggestions" to noSuggestions, "untyped" to untyped)) {
            val ime = SuggestFixtures.harness(info)
            val letters = ime.frame.height - ime.frame.contentTop
            ime.openEmoji()
            assertTabs(name, ime, inStrip = false)
            // As before 079: the panel is as tall as the keys.
            assertEquals(name, ime.view.height - ime.view.keyboardTop, ime.frame.panel.height)
            assertEquals(name, letters, ime.frame.height - ime.frame.contentTop)
        }
        val ime = SuggestFixtures.harness(noSuggestions)
        ime.setting(SettingsRepository.KEY_ALWAYS_SUGGESTIONS, "true", noSuggestions)
        ime.openEmoji()
        assertTabs("always suggestions", ime, inStrip = true)
    }

    @Test
    fun `suggestions wait behind the panel`() {
        val ways =
            mapOf<String, (ImeHarness) -> Unit>(
                "ABC" to { it.tapPanel(EmojiPanelView.Kind.LETTERS) },
                "Back" to {
                    // Back only counts while the keyboard is on screen.
                    ReflectionHelpers.setField(InputMethodService::class.java, it.service, "mDecorViewVisible", true)
                    it.service.onKeyDown(KeyEvent.KEYCODE_BACK, KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_BACK))
                    it.service.onKeyUp(KeyEvent.KEYCODE_BACK, KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_BACK))
                }
            )
        for ((name, leave) in ways) {
            // Where the cursor starts, as a real field says: the word is found again from it.
            val info = ImeHarness.textField().apply {
                initialSelStart = 0
                initialSelEnd = 0
            }
            val ime = SuggestFixtures.harness(info)
            ime.type("canci")
            ime.idle()
            assertEquals(name, "canción", ime.frame.strip.slots[1])
            val slot = ime.frame.strip.slot(1).let { it.centerX() to ime.frame.strip.top + it.centerY() }
            ime.openEmoji()
            assertEquals(name, View.GONE, ime.frame.strip.visibility)
            assertEquals(name, emptyList<String>(), Nodes(ime.frame.strip).labels)
            ime.tapIn(ime.frame, slot.first, slot.second)
            assertEquals(name, "canci", ime.text)
            val under = tabs(ime.frame.panel).first { it.bounds.contains(slot.first, 1f) }
            assertEquals(name, under.group, ime.frame.panel.selectedTab)
            assertTrue(name, under.group != EmojiGroup.SMILEYS_PEOPLE)
            leave(ime)
            ime.idle()
            assertEquals(name, ImeFrame.Mode.LETTERS, ime.frame.mode)
            assertEquals(name, View.VISIBLE, ime.frame.strip.visibility)
            assertEquals(name, "canción", ime.frame.strip.slots[1])
            ime.type("o")
            assertEquals(name, "cancio", ime.text)
            assertEquals(name, "cancio", ime.service.word.word)
        }
    }

    @Test
    @Config(qualifiers = "w360dp-xxhdpi")
    fun `tabs take taps in the strip's row`() {
        val places =
            mapOf<String, ImeHarness.() -> Unit>(
                "plain" to {},
                "large margin" to { setting(SettingsRepository.KEY_SIDE_MARGIN, "large") },
                "left" to { oneHanded(DockSide.LEFT) },
                "right" to { oneHanded(DockSide.RIGHT) }
            )
        for ((where, place) in places) {
            val ime = SuggestFixtures.harness()
            place(ime)
            ime.openEmoji()
            val frame = ime.frame
            val panel = frame.panel
            val density = panel.resources.displayMetrics.density
            val top = panel.top.toFloat()
            for (tab in tabs(panel).drop(1)) {
                for (y in listOf(20f, 1f, 39f)) {
                    panel.showTab(EmojiGroup.RECENTS)
                    ime.tapIn(frame, tab.bounds.centerX(), top + y * density)
                    assertEquals("$where $y", tab.group, panel.selectedTab)
                }
            }
            // Above the row, the app takes the touch.
            assertTrue(where, top - density < frame.contentTop)
            assertEquals(where, panel.top, frame.contentTop)

            panel.showTab(EmojiGroup.SMILEYS_PEOPLE)
            val before = cells(panel).map { it.emoji to it.bounds.top }

            fun gesture(x: Float, from: Float, to: Float) {
                val now = SystemClock.uptimeMillis()
                val steps =
                    listOf(MotionEvent.ACTION_DOWN to from, MotionEvent.ACTION_MOVE to (from + to) / 2, MotionEvent.ACTION_MOVE to to) +
                        (MotionEvent.ACTION_UP to to)
                for ((action, y) in steps) {
                    val event = MotionEvent.obtain(now, now, action, x, y, 0)
                    assertTrue("$where: the touch is the keyboard's", frame.dispatchTouchEvent(event))
                    event.recycle()
                }
            }
            val y = top + 20 * density
            val insets = panel.insets
            val sides = listOf(insets.left / 2, panel.width - insets.right / 2).zip(listOf(insets.left, insets.right))
            for ((x, room) in sides) if (room > 0f) gesture(x, y, y)
            // A drag down from a tab scrolls nothing.
            val food = tabs(panel).first { it.group == EmojiGroup.FOOD_DRINK }.bounds.centerX()
            gesture(food, y, y + 100 * density)
            assertEquals(where, before, cells(panel).map { it.emoji to it.bounds.top })
            assertEquals(where, "", ime.text)
            assertEquals(where, ImeFrame.Mode.PANEL, frame.mode)
        }
    }

    @Test
    @Config(qualifiers = "w360dp-xxhdpi")
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `tab icons fit the strip's height`() {
        for (fontScale in listOf(1f, 1.3f, 2f)) {
            RuntimeEnvironment.setFontScale(fontScale)
            val ime = SuggestFixtures.harness()
            ime.openEmoji()
            val panel = ime.frame.panel
            val density = panel.resources.displayMetrics.density
            assertEquals(9, tabs(panel).size)
            for (tab in tabs(panel)) {
                for (selected in listOf(false, true)) {
                    val icon = EmojiPanelView.TAB_ICONS.getValue(tab.group!!)
                    val paint = checkNotNull(panel.tabPaint(selected))
                    val ink = Rect().also { paint.getTextBounds(icon, 0, icon.length, it) }
                    assertFalse("no ink for $icon", ink.isEmpty)
                    // Where KeyboardPainter.label draws it, and the underline, 2 dp tall and 2 dp over the tab's end.
                    val baseline = tab.bounds.centerY() - (paint.ascent() + paint.descent()) / 2
                    val where = "$icon at $fontScale, selected $selected: ${baseline + ink.top}..${baseline + ink.bottom}"
                    assertTrue(where, baseline + ink.top >= tab.bounds.top)
                    assertTrue(where, baseline + ink.bottom < tab.bounds.bottom - 4 * density)
                }
            }
            // Only what doesn't fit shrinks, and inside the panel nothing does.
            val normal = PaintSet(ThemeFixtures.theme("lino", dark = false), density, fontScale).keyLabel.textSize
            if (fontScale == 1f) assertEquals(normal, panel.tabPaint(true)!!.textSize, 0.01f)
            val inside = SuggestFixtures.harness(noSuggestions)
            inside.openEmoji()
            assertEquals(normal, inside.frame.panel.tabPaint(true)!!.textSize, 0.01f)
        }
    }

    @Test
    @Config(qualifiers = "w360dp-xxhdpi")
    fun `a restart moves the tabs`() {
        val ime = SuggestFixtures.harness()
        ime.openEmoji()
        ime.tapPanel(EmojiPanelView.Kind.TAB, EmojiGroup.ANIMALS_NATURE)
        val first = cells(ime.frame.panel).first().emoji
        for ((name, info, inStrip) in listOf(
            Triple("without", noSuggestions, false),
            Triple("with again", ImeHarness.textField(), true)
        )) {
            ime.restart(info)
            assertEquals(name, ImeFrame.Mode.PANEL, ime.frame.mode)
            assertTabs(name, ime, inStrip)
            assertEquals(name, EmojiGroup.ANIMALS_NATURE, ime.frame.panel.selectedTab)
            assertEquals(name, first, cells(ime.frame.panel).first().emoji)
        }
    }
}
