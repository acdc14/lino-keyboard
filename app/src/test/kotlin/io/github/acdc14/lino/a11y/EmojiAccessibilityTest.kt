package io.github.acdc14.lino.a11y

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.RectF
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityManager
import android.view.accessibility.AccessibilityNodeInfo
import io.github.acdc14.lino.clipboard.ClipboardHistory
import io.github.acdc14.lino.clipboard.ClipboardRig
import io.github.acdc14.lino.emoji.EmojiGroup
import io.github.acdc14.lino.emoji.EmojiPanelView
import io.github.acdc14.lino.emoji.EmojiSearchBar
import io.github.acdc14.lino.ime.ImeFrame
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.ime.LinoInputMethodService
import io.github.acdc14.lino.panel.PanelView
import io.github.acdc14.lino.suggest.SuggestFixtures
import io.github.acdc14.lino.theme.SideInsets
import java.util.concurrent.Executor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class EmojiAccessibilityTest {
    @Test
    @Config(qualifiers = "es")
    fun `emoji labeled in ui language`() {
        val ime = ImeHarness(languages = listOf("en"))
        ime.openEmoji()
        val panel = ime.frame.panel
        val cat = checkNotNull(panel.cellOf("🐱"))
        val targets = panel.targets()
        val nodes = Nodes(panel)
        fun label(i: Int) = nodes.label(nodes.ids[i])
        assertEquals("cara de gato", label(targets.indexOfFirst { it.kind == cat.kind && it.emoji == "🐱" }))
        assertEquals(
            "Animales y naturaleza",
            label(
                targets.indexOfFirst {
                    it.kind == EmojiPanelView.Kind.TAB &&
                        it.group == EmojiGroup.ANIMALS_NATURE
                }
            )
        )
        assertEquals("Buscar emoji", label(targets.indexOfFirst { it.kind == EmojiPanelView.Kind.SEARCH }))
    }

    @Test
    fun `clear recents without holding`() {
        val ime = ImeHarness(languages = listOf("en"))
        val manager = ime.service.getSystemService(AccessibilityManager::class.java)
        shadowOf(manager).setEnabled(true)
        shadowOf(manager).setTouchExplorationEnabled(true)
        ime.service.recents.clear()
        ime.service.recents.settle()
        listOf("🐱", "😀").forEach(ime.service.recents::add)
        ime.openEmoji()
        ime.frame.panel.showTab(EmojiGroup.RECENTS)
        clearsWithoutHolding(ime, ime.frame.panel, "Clear recent emoji") { ime.service.recents.items }
    }

    /** An English keyboard with [recents] whose emoji wait for [load]. */
    private class Held(vararg recents: String, configure: LinoInputMethodService.() -> Unit = {}) {
        private val held = ArrayDeque<Runnable>()
        val ime =
            ImeHarness(languages = listOf("en")) {
                emojiLoader = Executor { held += it }
                configure()
            }
        val panel get() = ime.frame.panel
        val nodes = Nodes(ime.frame.panel)

        init {
            ime.service.recents.clear()
            ime.service.recents.settle()
            recents.reversed().forEach(ime.service.recents::add)
            ime.openEmoji()
            assertNull(panel.catalog)
        }

        fun load() {
            while (held.isNotEmpty()) held.removeFirst().run()
            ime.idle()
            assertNotNull(panel.catalog)
        }

        fun explore() {
            val manager = shadowOf(ime.service.getSystemService(AccessibilityManager::class.java))
            manager.setEnabled(true)
            manager.setTouchExplorationEnabled(true)
        }

        fun hover(action: Int, at: Rect) {
            val event = MotionEvent.obtain(0L, 0L, action, at.exactCenterX(), at.exactCenterY(), 0)
            event.source = InputDevice.SOURCE_TOUCHSCREEN
            panel.dispatchGenericMotionEvent(event)
            event.recycle()
        }
    }

    @Test
    fun `nodes keep their button when the emoji load`() {
        val on = Held("🐱")
        val nodes = on.nodes
        val bar = listOf("Letters", "Search emoji", "Delete").associateWith(nodes::one)
        val before = bar.mapValues { nodes.bounds(it.value) }
        val seen = nodes.ids.associateWith(nodes::label)
        on.load()
        assertTrue(nodes.ids.size > seen.size)
        for ((label, id) in bar) {
            assertEquals(label, nodes.label(id))
            assertEquals(label, before[label], nodes.bounds(id))
        }
        // The tab and the recent that were there too; no new button took a number.
        assertEquals(seen.keys, nodes.ids.intersect(seen.keys))
        assertEquals(nodes.ids.size, nodes.ids.distinct().size)
        on.ime.input.set("ab")
        assertTrue(nodes.click(bar.getValue("Delete")))
        assertEquals("a", on.ime.text)
        assertTrue(nodes.click(bar.getValue("Search emoji")))
        assertEquals(ImeFrame.Mode.SEARCH, on.ime.frame.mode)
        assertTrue(nodes.click(bar.getValue("Letters")))
        assertEquals(ImeFrame.Mode.LETTERS, on.ime.frame.mode)
    }

    @Test
    fun `nodes keep their button when the grid scrolls`() {
        val on = Held("😀")
        on.load()
        val panel = on.panel
        val nodes = on.nodes

        // In the recents and in its category: two nodes, and each types it.
        val twice = nodes.all("grinning face")
        assertEquals(2, twice.size)
        assertTrue(nodes.bounds(twice[0]).bottom <= nodes.bounds(twice[1]).top)
        twice.forEach { assertTrue(nodes.click(it)) }
        assertEquals("😀😀", on.ime.text)
        on.ime.clear()

        fun cells() = panel.targets().zip(nodes.ids).filter { it.first.kind == EmojiPanelView.Kind.CELL }
            .associate { (cell, id) -> id to (cell.group to cell.emoji) }
        val first = cells()
        val known = HashMap(first)
        val steps =
            listOf<() -> Unit>(
                { panel.scroll += panel.barHeight },
                { panel.scroll += panel.barHeight * 3 },
                { panel.showTab(EmojiGroup.FOOD_DRINK) },
                { panel.scroll = 0f }
            )
        for ((i, step) in steps.withIndex()) {
            val before = cells()
            step()
            val now = cells()
            for ((id, cell) in now) assertEquals("step $i", cell, known.getOrPut(id) { cell })
            assertEquals("step $i: one node each", known.size, known.values.distinct().size)
            if (i < 2) assertTrue("step $i keeps some", before.keys.any { it in now })
            val gone = before.keys - now.keys
            assertTrue("step $i drops some", gone.isNotEmpty())
            for (id in gone) {
                assertNull("step $i", nodes.find(id))
                assertFalse("step $i", nodes.click(id))
            }
        }
        assertEquals("", on.ime.text)
        assertEquals(first, cells())
    }

    @Test
    fun `results and slots keep their node`() {
        val ime = SuggestFixtures.harness(language = "en")
        ime.openEmoji()
        ime.tapPanel(EmojiPanelView.Kind.SEARCH)
        val bar = ime.frame.search
        val typed = mutableListOf<String>()
        bar.onEmoji = { typed += it }
        val nodes = Nodes(bar)

        /** The ids of the results on screen, after ABC and the query. */
        fun results() = bar.resultCells().map { it.first }.zip(nodes.ids.drop(2)).toMap()
        ime.type("ca")
        val before = results()
        ime.type("t")
        val now = results()
        val stay = before.keys intersect now.keys
        val gone = before.keys - now.keys
        assertTrue("$before $now", stay.isNotEmpty() && gone.isNotEmpty())
        assertTrue("some move", stay.any { before.keys.indexOf(it) != now.keys.indexOf(it) })
        for (emoji in stay) {
            assertEquals(emoji, before[emoji], now[emoji])
            assertTrue(nodes.click(before.getValue(emoji)))
            assertEquals(emoji, typed.last())
        }
        typed.clear()
        for (emoji in gone) {
            assertNull(nodes.find(before.getValue(emoji)))
            assertFalse(nodes.click(before.getValue(emoji)))
        }
        assertEquals(emptyList<String>(), typed)

        val strip = ime.frame.strip
        val picked = mutableListOf<String>()
        strip.onEmoji = { picked += it }
        strip.onPick = { picked += it }
        strip.emojiSlot = true
        strip.show("", emptyList(), emoji = "🐱")
        val slots = Nodes(strip)
        val cat = slots.ids.single()
        strip.show("cat", listOf("cats"), emoji = "🐱")
        assertEquals(3, slots.ids.size)
        assertEquals(cat, slots.ids.last())
        val typedSlot = slots.ids.first()
        assertTrue(slots.click(cat))
        assertTrue(slots.click(typedSlot))
        assertEquals(listOf("🐱", "cat"), picked)
        strip.show("", emptyList(), emoji = "🐱")
        assertFalse(slots.click(typedSlot))
        assertEquals(listOf("🐱", "cat"), picked)
    }

    @Test
    fun `lifting activates only what was read`() {
        // The device can't draw the first recent: it leaves when the emoji load, and the next one takes its place.
        val changes = Held("😀", "🐱") { emojiRenderable = { it != "😀" } }
        changes.explore()
        val place = changes.nodes.bounds(changes.nodes.one("😀"))
        val next = changes.nodes.one("🐱")
        changes.hover(MotionEvent.ACTION_HOVER_ENTER, place)
        changes.load()
        assertEquals(place, changes.nodes.bounds(next))
        changes.hover(MotionEvent.ACTION_HOVER_EXIT, place)
        assertEquals("", changes.ime.text)
        // Read now, it types.
        changes.hover(MotionEvent.ACTION_HOVER_ENTER, place)
        changes.hover(MotionEvent.ACTION_HOVER_EXIT, place)
        assertEquals("🐱", changes.ime.text)

        val stays = Held("🐱")
        stays.explore()
        val search = stays.nodes.bounds(stays.nodes.one("Search emoji"))
        stays.hover(MotionEvent.ACTION_HOVER_ENTER, search)
        stays.load()
        stays.hover(MotionEvent.ACTION_HOVER_EXIT, search)
        assertEquals(ImeFrame.Mode.SEARCH, stays.ime.frame.mode)
    }

    @Test
    fun `tabs in the strip's row are read first`() {
        val on = Held("🐱")
        val ime = on.ime
        val panel = on.panel
        val nodes = on.nodes
        assertEquals(View.GONE, ime.frame.strip.visibility)
        assertEquals(listOf("Recent"), panel.targets().filter { it.kind == EmojiPanelView.Kind.TAB }.map(panel::describe))
        on.load()
        val kinds = panel.targets().map { it.kind }
        val reading = listOf(EmojiPanelView.Kind.TAB, EmojiPanelView.Kind.CELL)
        assertEquals(kinds.sortedBy { k -> reading.indexOf(k).let { if (it < 0) reading.size else it } }, kinds)
        assertEquals(9, kinds.count { it == EmojiPanelView.Kind.TAB })
        assertEquals(panel.targets().map(panel::describe), nodes.labels)

        on.explore()
        for ((i, group) in EmojiGroup.entries.withIndex()) {
            val tab = nodes.ids[i]
            val at = nodes.bounds(tab)
            assertEquals(0, at.top)
            assertEquals((40 * panel.resources.displayMetrics.density).toInt(), at.bottom)
            for (activate in listOf<() -> Unit>(
                { assertTrue(nodes.click(tab)) },
                {
                    // Through the frame, as a finger finds it.
                    for (action in listOf(MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_EXIT)) {
                        val event = MotionEvent.obtain(0L, 0L, action, at.exactCenterX(), panel.top + at.exactCenterY(), 0)
                        event.source = InputDevice.SOURCE_TOUCHSCREEN
                        ime.frame.dispatchGenericMotionEvent(event)
                        event.recycle()
                    }
                }
            )) {
                panel.showTab(if (group == EmojiGroup.RECENTS) EmojiGroup.OBJECTS else EmojiGroup.RECENTS)
                activate()
                assertEquals(group, panel.selectedTab)
            }
        }
    }

    @Test
    fun `bounds given out never change`() {
        val rig = ClipboardRig(language = "en")
        val ime = rig.ime
        repeat(ClipboardHistory.MAX_ITEMS) { rig.copy("text $it") }
        val canvas = Canvas(Bitmap.createBitmap(ime.frame.width, ime.frame.height, Bitmap.Config.ARGB_8888))

        /** Draws [view], takes [given], and after each change and draw what was given is as it was. */
        fun keep(view: View, given: () -> List<Pair<RectF, String>>, vararg changes: () -> Unit) {
            view.draw(canvas)
            val taken = given()
            val copies = taken.map { (bounds, label) -> RectF(bounds) to label }
            assertTrue("$view", taken.isNotEmpty())
            for ((i, change) in changes.withIndex()) {
                change()
                view.draw(canvas)
                assertNotEquals("$view: change $i moves nothing", copies, given().map { (bounds, label) -> RectF(bounds) to label })
                assertEquals("$view: change $i", copies, taken)
            }
        }

        fun buttons(view: PanelView) = { view.targets().map { it.bounds to view.describe(it) } }
        rig.openPanel()
        val clipboard = ime.frame.clipboard
        keep(clipboard, buttons(clipboard), { clipboard.scroll += clipboard.barHeight }, { rig.history.clear() })
        rig.history.undo()
        ime.openEmoji()
        val panel = ime.frame.panel
        keep(
            panel,
            buttons(panel),
            { panel.scroll += panel.barHeight },
            { panel.showTab(EmojiGroup.FOOD_DRINK) },
            { panel.canUndo = !panel.canUndo }
        )
        val strip = ime.frame.strip
        strip.emojiSlot = true
        strip.show("cat", listOf("cats", "catch"), emoji = "🐱")
        keep(
            strip,
            { strip.targets().map { it.bounds to it.label } },
            { strip.show("dog", listOf("dogs")) },
            { strip.insets = SideInsets(40f, 40f) }
        )
        val search = ime.frame.search
        search.show("cat", EmojiGroup.entries.map { EmojiPanelView.TAB_ICONS.getValue(it) }, EmojiSearchBar.Source.READY)
        keep(
            search,
            { search.targets().map { it.bounds to it.label } },
            { search.insets = SideInsets(40f, 40f) },
            { search.show("dog", listOf("🐶"), EmojiSearchBar.Source.READY) }
        )
    }

    @Test
    fun `focus stays on its button`() {
        val on = Held("🐱")
        val nodes = on.nodes
        fun focused() = nodes.ids.filter { nodes.find(it)!!.isAccessibilityFocused }
        val search = nodes.one("Search emoji")
        assertTrue(nodes.act(search, AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS))
        on.load()
        assertEquals(listOf(search), focused())
        assertEquals("Search emoji", nodes.label(search))

        // A button that scrolls away loses the focus when the system takes it, and comes back without it.
        val cell = nodes.all("cat face").first()
        assertTrue(nodes.act(cell, AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS))
        assertEquals(listOf(cell), focused())
        on.panel.showTab(EmojiGroup.FOOD_DRINK)
        assertEquals(emptyList<Int>(), focused())
        nodes.act(cell, AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS)
        on.panel.scroll = 0f
        assertEquals("cat face", nodes.label(cell))
        assertEquals(emptyList<Int>(), focused())
    }
}

/** emoji/R9 with TalkBack: the click action and lifting while exploring clear and undo, and the hint is never read. */
internal fun clearsWithoutHolding(ime: ImeHarness, view: PanelView, clear: String, list: () -> List<String>) {
    val before = list()
    check(before.isNotEmpty())
    val nodes = Nodes(view)
    fun node() = view.targets().indexOfFirst { it.clears }
    fun label() = nodes.label(nodes.ids[node()])
    fun click() = assertTrue(nodes.click(nodes.ids[node()]))
    fun explore() {
        val button = view.targets()[node()].bounds
        for (action in listOf(MotionEvent.ACTION_HOVER_ENTER, MotionEvent.ACTION_HOVER_EXIT)) {
            val event = MotionEvent.obtain(0L, 0L, action, button.centerX(), button.centerY(), 0)
            event.source = InputDevice.SOURCE_TOUCHSCREEN
            view.dispatchGenericMotionEvent(event)
            event.recycle()
        }
    }
    for (activate in listOf(::click, ::explore)) {
        assertEquals(clear, label())
        activate()
        assertEquals(emptyList<String>(), list())
        assertEquals("Undo", label())
        activate()
        assertEquals(before, list())
    }
    val button = view.targets()[node()].bounds
    ime.tapIn(view, button.centerX(), button.centerY())
    assertTrue(view.clearHint)
    assertEquals(clear, label())
    click()
    assertEquals(emptyList<String>(), list())
}
