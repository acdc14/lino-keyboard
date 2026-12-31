package io.github.acdc14.lino.e2e

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Debug
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import io.github.acdc14.lino.R
import io.github.acdc14.lino.clipboard.ClipboardHistory
import io.github.acdc14.lino.emoji.EmojiRecents
import io.github.acdc14.lino.emoji.EmojiSearchBar
import io.github.acdc14.lino.ime.ImeFrame
import io.github.acdc14.lino.ime.LinoInputMethodService
import io.github.acdc14.lino.ime.OneHandedMode
import io.github.acdc14.lino.panel.PanelView
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.theme.Motion
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** typing/R12 AC6, AC7: the views of the shown keyboard are drawn on the main thread and its new objects counted. */
@RunWith(AndroidJUnit4::class)
class DrawAllocationE2ETest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context = instrumentation.targetContext
    private val keyboard = KeyboardDriver(device, context)
    private val prefs = AppPrefs.of(context)
    private val history get() = ClipboardHistory.of(context)

    /** What allocates, by state: all of them are told at once. */
    private val found = LinkedHashMap<String, Int>()

    @After
    fun reset() {
        for ((key, _) in PREFS) prefs.putString(key, BACK.getValue(key))
        onMain { history.erase() }
    }

    private fun <T> onMain(block: () -> T): T {
        var result: Result<T>? = null
        instrumentation.runOnMainSync { result = runCatching(block) }
        return checkNotNull(result).getOrThrow()
    }

    /** The keyboard on screen: the test runs in its process. */
    private fun frame(): ImeFrame = WindowInspector.getGlobalWindowViews().firstNotNullOf { find(it) }

    private fun find(view: View): ImeFrame? = when (view) {
        is ImeFrame -> view.takeIf { it.isShown }
        is ViewGroup -> (0 until view.childCount).firstNotNullOfOrNull { find(view.getChildAt(it)) }
        else -> null
    }

    /**
     * Objects made by [DRAWS] draws of [view] after a first one, in the state measured; [step] changes something
     * before each and isn't counted.
     */
    @Suppress("DEPRECATION") // The only counter of one thread's objects.
    private fun allocations(view: View, step: (Int) -> Unit = {}): Int {
        val canvas = Canvas(Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888))
        Debug.startAllocCounting()
        try {
            step(0)
            view.draw(canvas)
            var count = 0
            for (i in 0 until DRAWS) {
                step(i)
                val before = Debug.getThreadAllocCount()
                view.draw(canvas)
                count += Debug.getThreadAllocCount() - before
            }
            return count
        } finally {
            Debug.stopAllocCounting()
        }
    }

    private fun measure(state: String, view: View, step: (Int) -> Unit = {}) {
        assertTrue("$state: ${view.width}x${view.height}", view.width > 0 && view.height > 0)
        val count = allocations(view, step)
        if (count > 0) found[state] = count
    }

    private fun touch(view: View, action: Int, x: Float, y: Float) {
        val now = SystemClock.uptimeMillis()
        val event = MotionEvent.obtain(now, now, action, x, y, 0)
        view.dispatchTouchEvent(event)
        event.recycle()
    }

    /** Back and forth by a few pixels, inside [view]'s content. */
    private fun scrolled(view: PanelView): (Int) -> Unit {
        val from = view.maxScroll / 2
        return { view.scroll = (from + it % 7).coerceAtMost(view.maxScroll) }
    }

    private fun open(vararg changes: Pair<String, String>) {
        device.executeShellCommand("ime disable $LINO_ID")
        (PREFS + changes).forEach { (key, value) -> prefs.putString(key, value) }
        keyboard.open()
    }

    @Test
    fun drawingAllocatesNothing() {
        open()
        onMain(::letters)
        fades()
        onMain(::strip)
        onMain(::search)
        keyboard.tap(text(R.string.KEY_EMOJI))
        keyboard.waitKey(text(R.string.EMOJI_TAB_SMILEYS_PEOPLE), shown = true)
        onMain(::emoji)
        keyboard.tap(text(R.string.KEY_LETTERS))
        keyboard.choose(",", text(R.string.SHORTCUT_CLIPBOARD))
        keyboard.waitKey(text(R.string.KEY_LETTERS), shown = true)
        onMain(::clipboard)
        open(OneHandedMode.KEY_ON to OneHandedMode.ON)
        onMain {
            val frame = frame()
            measure("side strip", frame.sideStrip)
            measure("docked letters", frame.keyboard)
        }
        assertEquals("objects in $DRAWS draws", emptyMap<String, Int>(), found)
    }

    private fun letters() {
        val view = frame().keyboard
        val keys = checkNotNull(view.frame).keys
        fun place(output: String) = keys.first { it.key.output == output }.plate
        assertTrue("number row", checkNotNull(view.keyboardLayout).numberRow)
        assertTrue("hints", keys.indices.any { view.shownHint(it) != null })
        measure("letters", view)
        val e = place("e")
        touch(view, MotionEvent.ACTION_DOWN, e.centerX(), e.centerY())
        assertTrue("key popup", view.isPopupShown(keys.indexOfFirst { it.key.output == "e" }))
        measure("key held", view)
        touch(view, MotionEvent.ACTION_CANCEL, e.centerX(), e.centerY())
        assertTrue(view.openAlternatives(keys.indexOfFirst { it.key.output == "e" }))
        measure("alternatives", view)
        touch(view, MotionEvent.ACTION_CANCEL, e.centerX(), e.centerY())
        assertTrue(view.openAlternatives(keys.indexOfFirst { it.key.output == "," }))
        measure("shortcuts", view)
        touch(view, MotionEvent.ACTION_CANCEL, e.centerX(), e.centerY())
        val p = place("p")
        touch(view, MotionEvent.ACTION_DOWN, e.centerX(), e.centerY())
        for (i in 1..MOVES) touch(view, MotionEvent.ACTION_MOVE, e.centerX() + (p.centerX() - e.centerX()) * i / MOVES, e.centerY())
        measure("glide", view)
        touch(view, MotionEvent.ACTION_CANCEL, p.centerX(), p.centerY())
    }

    /**
     * What leaves, in the middle of its fade: slow enough to last all the draws (theme/R7). A fade asks for its next
     * frame on each draw, and here a hundred of them wait in the system's list for one frame, never more than one in
     * use: a first round, not counted, makes that list long enough, and the main thread empties it before the second.
     */
    private fun fades() {
        val motion = onMain { frame().motion.also { frame().motion = Motion(SLOW) } }
        try {
            twice("key popup leaving", { it.keyboard }) { frame ->
                val e = frame.key("e").plate
                touch(frame.keyboard, MotionEvent.ACTION_DOWN, e.centerX(), e.centerY())
                touch(frame.keyboard, MotionEvent.ACTION_UP, e.centerX(), e.centerY())
            }
            twice("alternatives leaving", { it.keyboard }) { frame ->
                val e = frame.key("e")
                touch(frame.keyboard, MotionEvent.ACTION_DOWN, e.plate.centerX(), e.plate.centerY())
                assertTrue(frame.keyboard.openAlternatives(checkNotNull(frame.keyboard.frame).keys.indexOf(e)))
                touch(frame.keyboard, MotionEvent.ACTION_UP, e.plate.centerX(), e.plate.centerY())
            }
            twice("panel swap", { it }) { frame ->
                frame.mode = ImeFrame.Mode.LETTERS
                frame.mode = ImeFrame.Mode.PANEL
            }
        } finally {
            onMain {
                frame().mode = ImeFrame.Mode.LETTERS
                frame().endFades()
                frame().motion = motion
            }
        }
    }

    private fun ImeFrame.key(output: String) = checkNotNull(keyboard.frame).keys.first { it.key.output == output }

    private fun twice(state: String, view: (ImeFrame) -> View, leave: (ImeFrame) -> Unit) {
        onMain {
            leave(frame())
            allocations(view(frame()))
            frame().endFades()
        }
        instrumentation.waitForIdleSync()
        onMain {
            leave(frame())
            measure(state, view(frame()))
            assertTrue(state, frame().run { keyboard.popupLeaving || swapping })
        }
    }

    private fun strip() {
        val view = frame().strip
        view.emojiSlot = true
        view.show("cancio", listOf("canción", "electroencefalografista"), correction = "canción", emoji = CAT)
        measure("strip", view)
        // Another word too long each time: only cutting it may create something, and once.
        view.show("cancio", listOf("electroencefalografista", "canciones"), emoji = CAT)
        measure("strip, long word", view)
        view.show("", emptyList())
    }

    private fun search() {
        val view = frame().search
        val many = List(RESULTS) { String(Character.toChars(FIRST_EMOJI + it)) }
        view.show("ca", many, EmojiSearchBar.Source.READY)
        measure("results", view)
        val y = view.resultCells().first().second.centerY()
        touch(view, MotionEvent.ACTION_DOWN, view.width / 2f, y)
        measure("results scrolled", view) { touch(view, MotionEvent.ACTION_MOVE, view.width / 3f - it % 7, y) }
        touch(view, MotionEvent.ACTION_CANCEL, view.width / 3f, y)
        view.show("zzzz", emptyList(), EmojiSearchBar.Source.READY)
        measure("no results", view)
        view.show("", emptyList(), EmojiSearchBar.Source.READY)
        measure("no query", view)
    }

    private fun emoji() {
        val view = frame().panel
        view.scroll = 0f
        measure("recents", view)
        val clear = view.targets().first { it.clears }.bounds
        touch(view, MotionEvent.ACTION_DOWN, clear.centerX(), clear.centerY())
        measure("clear pressed", view)
        touch(view, MotionEvent.ACTION_UP, clear.centerX(), clear.centerY())
        assertTrue(view.clearHint)
        measure("hold to clear", view)
        measure("emoji scrolled", view, scrolled(view))
    }

    private fun clipboard() {
        val view = frame().clipboard
        measure("empty clipboard", view)
        for (i in 1..ClipboardHistory.MAX_ITEMS) {
            history.add("Nota $i. " + "Compra pan, leche y dos manzanas. ".repeat(3), SystemClock.elapsedRealtime())
        }
        assertEquals(ClipboardHistory.MAX_ITEMS, view.items.size)
        measure("clipboard", view)
        measure("clipboard scrolled", view, scrolled(view))
    }

    @Test
    fun theCounterCounts() = onMain {
        val view = OneObject(context).apply { layout(0, 0, 10, 10) }
        assertEquals(DRAWS, allocations(view))
    }

    private class OneObject(context: Context) : View(context) {
        var last: Any? = null

        override fun onDraw(canvas: Canvas) {
            last = Any()
        }
    }

    private fun text(id: Int) = context.getString(id)

    private companion object {
        const val DRAWS = 100
        const val MOVES = 20
        const val SLOW = 100f
        const val RESULTS = 20
        const val FIRST_EMOJI = 0x1F600
        const val CAT = "\uD83D\uDC31"
        val PREFS =
            mapOf(
                LinoInputMethodService.KEY_ENABLED to "en,es",
                LinoInputMethodService.KEY_LANGUAGE to "en",
                SettingsRepository.KEY_NUMBER_ROW to "true",
                SettingsRepository.KEY_HINTS to "true",
                SettingsRepository.KEY_CLIPBOARD_HISTORY to "true",
                EmojiRecents.KEY to (0x1F600..0x1F61D).joinToString(" ") { String(Character.toChars(it)) },
                OneHandedMode.KEY_ON to OneHandedMode.OFF
            )

        /** What the other tests expect. */
        val BACK =
            PREFS +
                mapOf(
                    SettingsRepository.KEY_NUMBER_ROW to "false",
                    SettingsRepository.KEY_CLIPBOARD_HISTORY to "false",
                    EmojiRecents.KEY to ""
                )
    }
}
