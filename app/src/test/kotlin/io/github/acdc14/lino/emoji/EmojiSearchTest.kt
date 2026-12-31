package io.github.acdc14.lino.emoji

import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import io.github.acdc14.lino.R
import io.github.acdc14.lino.a11y.Nodes
import io.github.acdc14.lino.clipboard.ClipboardRig
import io.github.acdc14.lino.ime.ALTERNATIVE_ID
import io.github.acdc14.lino.ime.ImeFrame
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.ime.LinoInputMethodService
import io.github.acdc14.lino.ime.LongPressDelay
import io.github.acdc14.lino.layout.DirLayoutSource
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.layout.LayoutSource
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.theme.DockSide
import io.github.acdc14.lino.theme.KeyboardPainter
import io.github.acdc14.lino.theme.ShiftState
import java.io.File
import java.util.concurrent.Executor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
class EmojiSearchTest {
    private val bundled by lazy { EmojiSearch(EmojiCatalog.load(DirLayoutSource(File("src/main/assets/emoji")), listOf("es")) { true }) }

    private fun searching(): ImeHarness = ImeHarness(languages = listOf("es")).apply {
        openEmoji()
        tapPanel(EmojiPanelView.Kind.SEARCH)
        assertEquals(ImeFrame.Mode.SEARCH, frame.mode)
    }

    @Test
    fun `search by keyword in both languages`() {
        assertTrue("🐱" in bundled.search("gato", "es"))
        assertTrue("🐱" in bundled.search("cat", "en"))
        // English keywords work under Spanish too; case is ignored.
        assertTrue("🐱" in bundled.search("CAT", "es"))
        // Best match first: the whole name.
        assertEquals("🐱", bundled.search("cara de gato", "es").first())
    }

    @Test
    fun `accent insensitive`() {
        val catalog =
            EmojiCatalog(
                listOf(Emoji("🎵", EmojiGroup.OBJECTS), Emoji("🎤", EmojiGroup.OBJECTS)),
                mapOf("es" to mapOf("🎤" to Annotation("micrófono", listOf("canción", "karaoke"))))
            )
        assertEquals(listOf("🎤"), EmojiSearch(catalog).search("cancion", "es"))
        assertEquals(listOf("🎤"), EmojiSearch(catalog).search("MICROFONO", "es"))
        assertTrue("🎵" in bundled.search("musica", "es"))
    }

    @Test
    fun `no results state`() {
        val ime = searching()
        ime.type("zzzz")
        assertEquals(ime.service.getString(R.string.EMOJI_NO_RESULTS), ime.frame.search.message)
        assertTrue(ime.frame.search.results.isEmpty())
    }

    @Test
    fun `query stays inside the keyboard`() {
        val ime = searching()
        ime.type("gato")
        assertEquals("", ime.text)
        assertEquals("gato", ime.frame.search.query.lowercase())
        val (emoji, cell) = ime.frame.search.resultCells().first()
        ime.tapIn(ime.frame.search, cell.centerX(), cell.centerY())
        assertEquals(emoji, ime.text)
        assertEquals("gato", ime.frame.search.query.lowercase())
        // ABC leaves search.
        ime.tapIn(ime.frame.search, 10f, 10f)
        assertEquals(ImeFrame.Mode.LETTERS, ime.frame.mode)
    }

    @Test
    fun `search inserts without replacing`() {
        val ime = ImeHarness(languages = listOf("es"))
        ime.type("hola")
        ime.tap(Key.Type.SPACE)
        ime.openEmoji()
        ime.tapPanel(EmojiPanelView.Kind.SEARCH)
        ime.type("pizza")
        val (_, cell) = ime.frame.search.resultCells().first { it.first == "🍕" }
        ime.tapIn(ime.frame.search, cell.centerX(), cell.centerY())
        assertEquals("hola 🍕", ime.text)
    }

    @Test
    fun `emoji key on symbols returns to the panel`() {
        val ime = searching()
        ime.type("gato")
        ime.tapLabel("?123")
        ime.tap(Key.Type.EMOJI)
        assertEquals(ImeFrame.Mode.PANEL, ime.frame.mode)
        assertEquals("", ime.text)
        assertEquals("gato", ime.frame.search.query.lowercase())
        ImeHarness.layOut(ime.frame)
        ime.tapPanel(EmojiPanelView.Kind.LETTERS)
        assertEquals(Layer.LETTERS, ime.view.layer)
    }

    @Test
    fun `many results scroll in one row`() {
        val ime = ImeHarness(languages = listOf("es"))
        val keys = ime.view.height - ime.view.keyboardTop
        ime.openEmoji()
        ime.tapPanel(EmojiPanelView.Kind.SEARCH)
        ime.type("cara")
        val bar = ime.frame.search
        val density = bar.resources.displayMetrics.density
        assertTrue(bar.results.size > bar.resultCells().size)
        // A 40 dp query bar, a 48 dp results row.
        assertEquals((88 * density).toInt(), bar.height)
        assertTrue(bar.resultCells().all { it.second.top == 40 * density && it.second.height() == 48 * density })
        // The letters lose only their top padding; the bar sits right above their first row.
        assertEquals(keys - (4 * density).toInt(), ime.view.height - ime.view.keyboardTop)
        assertEquals(ime.frame.keysTop, bar.bottom)
        assertEquals(ime.frame.keysTop.toFloat(), ime.view.top + ime.view.frame!!.keys[0].hit.top, 0.5f)
        // Typing doesn't change the height.
        val height = ime.frame.height
        ime.type("s")
        ImeHarness.layOut(ime.frame)
        assertEquals(height, ime.frame.height)
    }

    @Test
    fun `query text starts at the box edge whatever the paint alignment`() {
        val bar = searching().frame.search
        for (align in Paint.Align.entries) {
            val paint = Paint().apply {
                textSize = 40f
                textAlign = align
            }
            val width = paint.measureText("catzzzz")
            val anchor = bar.anchorFor("catzzzz", 100f, paint)
            val left = when (align) {
                Paint.Align.CENTER -> anchor - width / 2
                Paint.Align.RIGHT -> anchor - width
                else -> anchor
            }
            assertEquals("$align", 100f, left, 0.01f)
        }
    }

    @Test
    fun `search keeps inside the side margins`() {
        val ime = ImeHarness(languages = listOf("es"))
        ime.setting(SettingsRepository.KEY_SIDE_MARGIN, "large")
        ime.openEmoji()
        ime.tapPanel(EmojiPanelView.Kind.SEARCH)
        ime.type("cara")
        val bar = ime.frame.search
        val density = bar.resources.displayMetrics.density
        val m = 12f * density
        val width = bar.width.toFloat()
        assertEquals(m, bar.insets.left, 0.5f)
        assertTrue(bar.results.size > bar.resultCells().size)
        fun inside() = bar.resultCells().forEach { (emoji, cell) -> assertTrue("$emoji $cell", cell.right > m && cell.left < width - m) }
        inside()
        assertEquals(m, bar.resultCells().first().second.left, 0.5f)
        // Scrolled to the end, the last result is whole, ending at the margin.
        val y = bar.resultCells().first().second.centerY()
        val now = SystemClock.uptimeMillis()
        repeat(bar.results.size) {
            for ((action, x) in listOf(
                MotionEvent.ACTION_DOWN to width - m - 1f,
                MotionEvent.ACTION_MOVE to m + 1f,
                MotionEvent.ACTION_UP to m + 1f
            )) {
                val event = MotionEvent.obtain(now, now, action, x, y, 0)
                bar.dispatchTouchEvent(event)
                event.recycle()
            }
        }
        inside()
        val last = bar.resultCells().last()
        assertEquals(bar.results.last(), last.first)
        assertEquals(width - m, last.second.right, 0.5f)
        // A tap in the margin does nothing.
        val text = ime.text
        val query = bar.query
        for (x in listOf(m / 2, width - m / 2)) {
            ime.tapIn(bar, x, y)
            ime.tapIn(bar, x, bar.resultCells().first().second.top / 2)
        }
        assertEquals(text, ime.text)
        assertEquals(query, bar.query)
        assertEquals(ImeFrame.Mode.SEARCH, ime.frame.mode)
    }

    private fun searchingWith(numberRow: Boolean, language: String = "es"): ImeHarness = ImeHarness(languages = ImeHarness.BOTH_LANGUAGES) {
        prefs.putString(LinoInputMethodService.KEY_LANGUAGE, language)
    }.apply {
        setting(SettingsRepository.KEY_NUMBER_ROW, numberRow.toString())
        openEmoji()
        tapPanel(EmojiPanelView.Kind.SEARCH)
        assertEquals(ImeFrame.Mode.SEARCH, frame.mode)
    }

    private fun ImeHarness.pageKeys() = view.frame!!.keys.map { it.key.label to RectF(it.plate) }

    @Test
    fun `number row gives its place to the search`() {
        val on = searchingWith(numberRow = true)
        val off = searchingWith(numberRow = false)
        for ((page, label) in listOf(Layer.LETTERS to null, Layer.SYMBOLS to "?123", Layer.SYMBOLS_2 to "=\\<")) {
            label?.let {
                on.tapLabel(it)
                off.tapLabel(it)
            }
            assertEquals(page, on.view.layer)
            assertEquals("$page", off.pageKeys(), on.pageKeys())
            assertEquals("$page", 0, on.view.numberRowKeys())
            assertEquals("$page", off.view.frame!!.height, on.view.frame!!.height)
            // No empty area above the first row, and a node per key only.
            assertEquals("$page", on.view.keyboardTop.toFloat(), on.view.frame!!.keys[0].hit.top)
            assertEquals("$page", on.view.frame!!.keys.size, on.view.accessibilityNodeProvider.createAccessibilityNodeInfo(-1)!!.childCount)
        }
        on.tapLabel("?123")
        on.tap("1")
        assertEquals("1", on.frame.search.query)
        assertEquals("", on.text)
        on.frame.search.onLetters()
        assertTrue(on.view.numberRowKeys() > 0)
        assertEquals("1", on.view.frame!!.keys[0].key.output)
    }

    private fun ImeHarness.holdAndLift(output: String, item: String? = null) {
        val (x, y) = center(output)
        touch(MotionEvent.ACTION_DOWN, 0, x, y)
        advance(LongPressDelay.NORMAL.ms)
        assertTrue(output, view.longPress.isOpen)
        val i = item?.let { view.longPress.items.indexOf(it) } ?: 0
        assertTrue("$output $item", i >= 0)
        val cell = view.longPress.cell(i)
        if (i != 0) touch(MotionEvent.ACTION_MOVE, 0, cell.centerX(), cell.centerY())
        touch(MotionEvent.ACTION_UP, 0, if (i != 0) cell.centerX() else x, if (i != 0) cell.centerY() else y)
    }

    @Test
    fun `accents go to the query`() {
        val ime = searchingWith(numberRow = true)
        ime.input.set("uno dos", 3, 5)
        ime.holdAndLift("a")
        ime.holdAndLift("u", "ü")
        val provider = ime.view.accessibilityNodeProvider
        assertTrue(provider.performAction(ime.index("e"), AccessibilityNodeInfo.ACTION_LONG_CLICK, null))
        val acute = (0 until ime.view.longPress.items.size).first {
            provider.createAccessibilityNodeInfo(ALTERNATIVE_ID + it)!!.contentDescription ==
                "é"
        }
        assertTrue(provider.performAction(ALTERNATIVE_ID + acute, AccessibilityNodeInfo.ACTION_CLICK, null))
        ime.tapLabel("?123")
        ime.holdAndLift("?", "¿")
        assertEquals("áüé¿", ime.frame.search.query)
        assertEquals(Layer.SYMBOLS, ime.view.layer)
        assertEquals("uno dos", ime.text)
        assertEquals(3, ime.input.selStart)
        assertEquals(5, ime.input.selEnd)
    }

    @Test
    fun `accents follow shift and update the results`() {
        val ime = searchingWith(numberRow = false)
        ime.tap(Key.Type.SHIFT)
        assertEquals(ShiftState.ON, ime.view.shift)
        ime.holdAndLift("e", "é".uppercase())
        assertEquals("É", ime.frame.search.query)
        assertEquals(ShiftState.OFF, ime.view.shift)
        val en = searchingWith(numberRow = false, language = "en")
        val bundledEn = EmojiSearch(EmojiCatalog.load(DirLayoutSource(File("src/main/assets/emoji")), listOf("en")) { true })
        // The results follow every step, the held ñ included.
        val steps = listOf<() -> Unit>({ en.tap("n") }, { en.tap("i") }, { en.holdAndLift("n", "ñ") }, { en.tap("o") })
        for (step in steps) {
            step()
            val query = en.frame.search.query
            assertEquals(query, bundledEn.search(query, "en"), en.frame.search.results)
        }
        assertEquals("niño", en.frame.search.query)
        assertTrue(bundledEn.search("ni", "en").isNotEmpty())
    }

    @Test
    fun `top row popups draw over the results`() {
        val ime = searchingWith(numberRow = true)
        ime.type("gato")
        val frame = ime.frame
        assertTrue(frame.indexOfChild(frame.keyboard) > frame.indexOfChild(frame.search))
        val search = frame.search
        val results = search.resultCells().first().second.let { RectF(it).apply { offset(0f, search.top.toFloat()) } }
        val (x, y) = ime.center("e")
        ime.touch(MotionEvent.ACTION_DOWN, 0, x, y)
        assertTrue(ime.view.isPopupShown(ime.index("e")))
        val popup = RectF().also {
            KeyboardPainter(
                ime.view.resources.displayMetrics.density
            ).pressPopupBounds(
                ime.view.frame!!.keys[ime.index("e")].plate,
                ime.view.frame!!.keys[ime.index("e")].hit,
                ime.view.width.toFloat(),
                it
            )
        }
        popup.offset(0f, ime.view.top.toFloat())
        assertTrue("$popup $results", popup.top < results.bottom)
        ime.advance(LongPressDelay.NORMAL.ms)
        val held = RectF(ime.view.longPress.bounds).apply { offset(0f, ime.view.top.toFloat()) }
        assertTrue("$held $results", held.top < results.bottom)
        ime.touch(MotionEvent.ACTION_CANCEL, 0, x, y)
        // A tap on a result and on ABC, through the frame, still reaches the search.
        val emoji = search.resultCells().first()
        tapFrame(ime, emoji.second.centerX(), search.top + emoji.second.centerY())
        assertEquals(emoji.first, ime.text)
        tapFrame(ime, search.left + 20f, search.top + 10f)
        assertEquals(ImeFrame.Mode.LETTERS, ime.frame.mode)
    }

    private fun tapFrame(ime: ImeHarness, x: Float, y: Float) {
        val now = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(now, now, action, x, y, 0)
            ime.frame.dispatchTouchEvent(event)
            event.recycle()
        }
        ImeHarness.layOut(ime.frame)
    }

    @Test
    @Config(qualifiers = "w360dp-xxhdpi", fontScale = 2f)
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `query fits the bar`() {
        val ime = searchingWith(numberRow = false)
        val bar = ime.frame.search
        val density = bar.resources.displayMetrics.density
        assertEquals(40f * density + 48f * density, bar.height.toFloat(), 1f)
        val query = Rect()
        val box = RectF()
        val letters = Rect()
        val plate = RectF()
        for (typed in listOf("", "ágjpyÑ")) {
            typed.forEach { bar.show(bar.query + it, emptyList(), EmojiSearchBar.Source.READY) }
            bar.ink(query, box, letters, plate)
            assertTrue("'$typed' $query in $box", query.top >= box.top && query.bottom <= box.bottom && query.left >= box.left)
            assertTrue("ABC $letters in $plate", plate.contains(RectF(letters)))
            assertTrue(box.bottom <= 40f * density)
        }
    }

    @Test
    fun `search fits in one-handed mode`() {
        for (side in DockSide.entries) {
            val ime = ImeHarness(languages = listOf("es"))
            ime.oneHanded(side)
            ime.openEmoji()
            ime.tapPanel(EmojiPanelView.Kind.SEARCH)
            ime.type("cara")
            ime.idle()
            val bar = ime.frame.search
            val left = bar.insets.left
            val right = bar.width - bar.insets.right
            assertEquals(304f * bar.resources.displayMetrics.density, right - left, 0.5f)
            assertEquals("$side", left, bar.resultCells().first().second.left, 0.5f)
            bar.resultCells().forEach { (_, cell) -> assertTrue("$side $cell", cell.right > left && cell.left < right) }
            val nodes = Nodes(bar)
            val origin = IntArray(2).also(bar::getLocationOnScreen)
            val bounds = Rect()
            // ABC, the query and every result, as they show.
            for (i in nodes.ids) {
                nodes.find(i)!!.getBoundsInScreen(bounds)
                bounds.offset(-origin[0], -origin[1])
                assertTrue("$side $i $bounds", bounds.left >= left - 1f && bounds.right <= right + 1f)
            }
        }
    }

    /** What TalkBack finds in the results row: the nodes after ABC and the query. */
    private fun spoken(ime: ImeHarness): List<String> = Nodes(ime.frame.search).labels.drop(2)

    @Test
    fun `loading is not an empty result`() {
        val held = ArrayDeque<Runnable>()
        val ime = ImeHarness(languages = listOf("es")) { emojiLoader = Executor { held += it } }
        ime.openEmoji()
        ime.tapPanel(EmojiPanelView.Kind.SEARCH)
        ime.type("gato")
        ime.idle()
        assertNull(ime.frame.search.message)
        assertEquals(emptyList<String>(), spoken(ime))
        while (held.isNotEmpty()) held.removeFirst().run()
        ime.idle()
        assertTrue("🐱" in ime.frame.search.results)
        assertNull(ime.frame.search.message)
    }

    @Test
    @Config(qualifiers = "es")
    fun `a failed load says so`() {
        val failure = "No se pudieron cargar los emoji"
        for (early in listOf(true, false)) {
            val shipped = DirLayoutSource(File("src/main/assets/emoji"))
            var broken = true
            val held = ArrayDeque<Runnable>()
            fun load(ime: ImeHarness) {
                while (held.isNotEmpty()) held.removeFirst().run()
                ime.idle()
            }
            val ime = ImeHarness(languages = listOf("es")) {
                emojiLoader = Executor { held += it }
                emojiSource = {
                    object : LayoutSource by shipped {
                        override fun read(name: String) = if (broken) null else shipped.read(name)
                    }
                }
            }
            ime.openEmoji()
            if (early) load(ime)
            ime.tapPanel(EmojiPanelView.Kind.SEARCH)
            if (!early) {
                assertNull(ime.frame.search.message)
                load(ime)
            }
            assertEquals("without a query, $early", failure, ime.frame.search.message)
            ime.type("gato")
            assertEquals(failure, ime.frame.search.message)
            assertEquals(listOf(failure), spoken(ime))

            broken = false
            ime.tapIn(ime.frame.search, 10f, 10f)
            ime.openEmoji()
            load(ime)
            ime.tapPanel(EmojiPanelView.Kind.SEARCH)
            assertNull(ime.frame.search.message)
            ime.type("gato")
            assertTrue("🐱" in ime.frame.search.results)
            repeat("gato".length) { ime.tap(Key.Type.DELETE) }
            ime.type("zzzz")
            assertEquals("No se encontraron emoji", ime.frame.search.message)
        }
    }

    @Test
    fun `results take a second finger`() {
        val ime = ImeHarness(languages = listOf("en")).apply {
            openEmoji()
            tapPanel(EmojiPanelView.Kind.SEARCH)
        }
        ime.type("ca")
        val search = ime.frame.search
        val (emoji, cell) = search.resultCells()[2]
        val result = search.left + cell.centerX() to search.top + cell.centerY()
        val t = ime.centerInFrame("t")
        ime.touchFrame(MotionEvent.ACTION_DOWN, 0, t.first, t.second)
        ime.touchFrame(MotionEvent.ACTION_DOWN, 1, result.first, result.second)
        assertEquals("cat", search.query.lowercase())
        ime.touchFrame(MotionEvent.ACTION_UP, 1, result.first, result.second)
        ime.touchFrame(MotionEvent.ACTION_UP, 0, t.first, t.second)
        assertEquals(emoji, ime.text)
        assertEquals("cat", search.query.lowercase())

        // The bar's ABC too, and with a finger resting in the margin.
        ime.setting(SettingsRepository.KEY_SIDE_MARGIN, "large")
        for (y in listOf(ime.frame.keysTop + 1f, 1f)) {
            ime.clear()
            ime.openEmoji()
            ime.tapPanel(EmojiPanelView.Kind.SEARCH)
            ime.type("cat")
            val (first, at) = search.resultCells().first()
            val spot = search.left + at.centerX() to search.top + at.centerY()
            val rest = search.top + y
            ime.touchFrame(MotionEvent.ACTION_DOWN, 0, 1f, rest)
            ime.touchFrame(MotionEvent.ACTION_DOWN, 1, spot.first, spot.second)
            ime.touchFrame(MotionEvent.ACTION_UP, 1, spot.first, spot.second)
            assertEquals(first, ime.text)
            val abc = search.insets.left + spot.second - search.top - at.top
            ime.touchFrame(MotionEvent.ACTION_DOWN, 1, abc, search.top + 1f)
            ime.touchFrame(MotionEvent.ACTION_UP, 1, abc, search.top + 1f)
            ime.touchFrame(MotionEvent.ACTION_UP, 0, 1f, rest)
            ime.idle()
            assertEquals(ImeFrame.Mode.LETTERS, ime.frame.mode)
            assertEquals(first, ime.text)
        }
    }

    @Test
    fun `tabs return after the search`() {
        val ime = ImeHarness(languages = listOf("en"))
        listOf("🐱", "😀").forEach(ime.service.recents::add)
        ime.openEmoji()
        val panel = ime.frame.panel
        val recents = panel.recents
        val top = panel.top
        ime.tapPanel(EmojiPanelView.Kind.TAB, EmojiGroup.FOOD_DRINK)
        ime.tapPanel(EmojiPanelView.Kind.SEARCH)
        ime.tapLabel("?123")
        ime.tap(Key.Type.EMOJI)
        ime.idle()
        assertEquals(ImeFrame.Mode.PANEL, ime.frame.mode)
        assertEquals(View.GONE, ime.frame.strip.visibility)
        assertEquals(top, panel.top)
        assertEquals(top, ime.frame.contentTop)
        val tabs = panel.targets().filter { it.kind == EmojiPanelView.Kind.TAB }
        assertEquals(9, tabs.size)
        assertEquals(40 * panel.resources.displayMetrics.density, tabs.first().bounds.height(), 0f)
        assertEquals(EmojiGroup.FOOD_DRINK, panel.selectedTab)
        assertEquals(recents, panel.recents)

        // The clipboard panel has no tabs: the strip stays above it.
        val rig = ClipboardRig()
        val stripTop = rig.ime.frame.strip.top
        rig.copy("uno")
        rig.openPanel()
        assertEquals(View.VISIBLE, rig.ime.frame.strip.visibility)
        assertEquals(stripTop, rig.ime.frame.strip.top)
        assertEquals(rig.ime.frame.keysTop, rig.ime.frame.clipboard.top)
        assertEquals(View.GONE, rig.ime.frame.panel.visibility)
    }
}
