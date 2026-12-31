package io.github.acdc14.lino.ime

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.MotionEvent
import android.view.ViewConfiguration
import io.github.acdc14.lino.layout.DirLayoutSource
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.layout.LayoutFixtures
import io.github.acdc14.lino.layout.LayoutSource
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.theme.ColorRole
import io.github.acdc14.lino.theme.DockSide
import io.github.acdc14.lino.theme.ThemeFixtures
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TouchTest {
    @Test
    fun `rollover commits first key`() {
        val ime = ImeHarness()
        val (hx, hy) = ime.center("h")
        val (ox, oy) = ime.center("o")
        ime.touch(MotionEvent.ACTION_DOWN, 0, hx, hy)
        assertEquals("", ime.text)
        ime.touch(MotionEvent.ACTION_DOWN, 1, ox, oy)
        assertEquals("h", ime.text)
        ime.touch(MotionEvent.ACTION_UP, 0, hx, hy)
        assertEquals("h", ime.text)
        ime.touch(MotionEvent.ACTION_UP, 1, ox, oy)
        assertEquals("ho", ime.text)
    }

    @Test
    fun `slide off cancels`() {
        val ime = ImeHarness()
        val (x, y) = ime.center("q")
        ime.touch(MotionEvent.ACTION_DOWN, 0, x, y)
        assertTrue(ime.view.isKeyPressed(ime.index("q")))
        ime.touch(MotionEvent.ACTION_MOVE, 0, x, -ime.view.height.toFloat())
        assertFalse(ime.view.isKeyPressed(ime.index("q")))
        ime.touch(MotionEvent.ACTION_UP, 0, x, -ime.view.height.toFloat())
        assertEquals("", ime.text)
    }

    @Test
    fun `sliding to another key cancels`() {
        val ime = ImeHarness()
        val (qx, qy) = ime.center("q")
        val (wx, wy) = ime.center("w")
        ime.touch(MotionEvent.ACTION_DOWN, 0, qx, qy)
        ime.touch(MotionEvent.ACTION_MOVE, 0, wx, wy)
        ime.touch(MotionEvent.ACTION_UP, 0, wx, wy)
        assertEquals("", ime.text)
    }

    /** A layout store that blocks every read after [block]; [blockedReads] counts reads that waited. */
    private class BlockingSource(private val inner: LayoutSource) : LayoutSource {
        private val gate = CountDownLatch(1)

        @Volatile
        private var blocked = false

        @Volatile
        var blockedReads = 0

        fun block() {
            blocked = true
        }

        override fun list() = inner.list()

        override fun read(name: String): String? {
            if (blocked) {
                blockedReads++
                gate.await(WAIT_S, TimeUnit.SECONDS)
            }
            return inner.read(name)
        }
    }

    @Test
    fun `touch path never waits on background work`() {
        // Every background job waits behind this one for as long as the test runs, those of the first show too.
        val worker = Executors.newSingleThreadExecutor()
        val release = CountDownLatch(1)
        val gaveUp = AtomicBoolean()
        worker.execute { gaveUp.set(!release.await(WAIT_S, TimeUnit.SECONDS)) }
        val source = BlockingSource(DirLayoutSource(LayoutFixtures.ASSETS))
        val direct = AppPrefs.writer
        try {
            val ime =
                ImeHarness {
                    layoutSource = { source }
                    emojiLoader = worker
                    suggestionLoader = worker
                    glideLoader = worker
                    AppPrefs.writer = worker
                }
            source.block()
            ime.service.prefs.putString(SettingsRepository.KEY_SOUND, "off")
            val theme = checkNotNull(ime.view.theme)
            // Pressed state drawn: a character key's press popup covers its plate (typing/R8).
            ime.pressed(ime.index("h")) { assertEquals(theme.colors[ColorRole.POPUP_SURFACE], it) }
            assertEquals("h", ime.text)
            ime.pressed(ime.index(Key.Type.SPACE)) { assertEquals(theme.colors[ColorRole.KEY_PRESSED], it) }
            assertEquals("h ", ime.text)
            ime.pressed(ime.index(Key.Type.DELETE)) { assertEquals(theme.colors[ColorRole.FUNCTION_KEY_PRESSED], it) }
            assertEquals("h", ime.text)
            assertEquals(0, source.blockedReads)
            // Whoever waited for the worker got past it only when it gave up.
            assertFalse("a touch waited for background work", gaveUp.get())
        } finally {
            release.countDown()
            worker.shutdownNow()
            AppPrefs.writer = direct
        }
    }

    /** Presses key [index], gives [check] a pixel of its plate as drawn, and lifts. */
    private fun ImeHarness.pressed(index: Int, check: (Int) -> Unit) {
        val plate = view.frame!!.keys[index].plate
        touch(MotionEvent.ACTION_DOWN, 0, plate.centerX(), plate.centerY())
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        check(bitmap.getPixel((plate.left + plate.width() * PROBE).toInt(), (plate.top + plate.height() * PROBE).toInt()))
        touch(MotionEvent.ACTION_UP, 0, plate.centerX(), plate.centerY())
    }

    private companion object {
        const val WAIT_S = 4L
        const val PROBE = 0.15f
    }

    @Test
    fun `rollover across a page change types both keys`() {
        for ((held, second, expected) in listOf(Triple(" ", "h", "? h"), Triple("'", "t", "?'t"))) {
            val ime = ImeHarness()
            val (x2, y2) = ime.center(second)
            ime.tapLabel("?123")
            ime.tap("?")
            val (x, y) = ime.center(held)
            ime.touch(MotionEvent.ACTION_DOWN, 0, x, y)
            ime.touch(MotionEvent.ACTION_DOWN, 1, x2, y2)
            assertEquals(Layer.LETTERS, ime.view.layer)
            assertTrue(ime.view.isKeyPressed(ime.index(second)))
            ime.touch(MotionEvent.ACTION_UP, 0, x, y)
            ime.touch(MotionEvent.ACTION_UP, 1, x2, y2)
            assertEquals(expected, ime.text)
        }
    }

    @Test
    fun `rollover into the emoji panel types nothing`() {
        val ime = ImeHarness()
        ime.tapLabel("?123")
        val emoji = ime.view.frame!!.keys[ime.index(Key.Type.EMOJI)].plate
        val (x, y) = ime.center("5")
        ime.touch(MotionEvent.ACTION_DOWN, 0, emoji.centerX(), emoji.centerY())
        ime.touch(MotionEvent.ACTION_DOWN, 1, x, y)
        ime.touch(MotionEvent.ACTION_UP, 1, x, y)
        assertEquals(ImeFrame.Mode.PANEL, ime.frame.mode)
        assertEquals("", ime.text)
    }

    @Test
    fun `finger in the margin changes nothing`() {
        val ime = ImeHarness()
        ime.setting(SettingsRepository.KEY_SIDE_MARGIN, "large")
        val width = ime.view.width.toFloat()
        val margin = ime.view.frame!!.insets.left
        assertTrue(margin > 0f)
        var presses = 0
        val press = ime.view.onPress
        ime.view.onPress = {
            presses++
            press(it)
        }
        val keys = ime.view.frame!!.keys
        fun beside(output: String) = keys.first { it.key.output == output }.let {
            if (it.hit.centerX() <
                width / 2
            ) {
                margin / 2
            } else {
                width - margin / 2
            }
        }
        val delete = keys[ime.index(Key.Type.DELETE)]
        // A tap in the margin beside q, a, p and delete: nothing.
        val taps = listOf("q", "a", "p").map { beside(it) to ime.center(it).second } + ((width - margin / 2) to delete.plate.centerY())
        for ((x, y) in taps) {
            ime.touch(MotionEvent.ACTION_DOWN, 0, x, y)
            assertTrue(keys.indices.none(ime.view::isKeyPressed))
            ime.touch(MotionEvent.ACTION_UP, 0, x, y)
        }
        assertEquals("", ime.text)
        assertEquals(0, presses)
        // A finger resting in the margin: typing goes on as usual.
        val restX = margin / 2
        val restY = ime.center("a").second
        ime.touch(MotionEvent.ACTION_DOWN, 5, restX, restY)
        ime.type("hola")
        assertEquals("hola", ime.text)
        assertEquals(4, presses)
        // Holding delete repeats.
        ime.touch(MotionEvent.ACTION_DOWN, 0, delete.plate.centerX(), delete.plate.centerY())
        ime.advance(ViewConfiguration.getKeyRepeatTimeout() + ViewConfiguration.getKeyRepeatDelay() * 2L)
        assertTrue(ime.text, ime.text.length < "hola".length)
        ime.touch(MotionEvent.ACTION_UP, 0, delete.plate.centerX(), delete.plate.centerY())
        ime.touch(MotionEvent.ACTION_UP, 5, restX, restY)
        // A key held when a finger lands in the margin: not committed until its own lift.
        ime.clear()
        val (hx, hy) = ime.center("h")
        ime.touch(MotionEvent.ACTION_DOWN, 0, hx, hy)
        ime.touch(MotionEvent.ACTION_DOWN, 1, restX, restY)
        assertEquals("", ime.text)
        assertTrue(ime.view.isKeyPressed(ime.index("h")))
        ime.touch(MotionEvent.ACTION_UP, 1, restX, restY)
        assertEquals("", ime.text)
        ime.touch(MotionEvent.ACTION_UP, 0, hx, hy)
        assertEquals("h", ime.text)
        // A popup open then stays open and commits on lift.
        ime.clear()
        val (ex, ey) = ime.center("e")
        ime.touch(MotionEvent.ACTION_DOWN, 0, ex, ey)
        ime.advance(LongPressDelay.NORMAL.ms)
        assertTrue(ime.view.longPress.isOpen)
        ime.touch(MotionEvent.ACTION_DOWN, 1, width - margin / 2, ey)
        assertTrue(ime.view.longPress.isOpen)
        ime.touch(MotionEvent.ACTION_UP, 1, width - margin / 2, ey)
        assertTrue(ime.view.longPress.isOpen)
        ime.touch(MotionEvent.ACTION_UP, 0, ex, ey)
        assertEquals("é", ime.text)
        // A finger that starts on a key and slides into the margin has left it.
        ime.clear()
        val (qx, qy) = ime.center("q")
        ime.touch(MotionEvent.ACTION_DOWN, 0, qx, qy)
        ime.touch(MotionEvent.ACTION_MOVE, 0, margin / 2, qy)
        assertFalse(ime.view.isKeyPressed(ime.index("q")))
        ime.touch(MotionEvent.ACTION_UP, 0, margin / 2, qy)
        assertEquals("", ime.text)
    }

    @Test
    fun `side strip takes no touch`() {
        for (side in DockSide.entries) {
            val ime = ImeHarness()
            ime.oneHanded(side)
            var presses = 0
            ime.view.onPress = { presses++ }
            val strip = ime.frame.sideStrip
            val change = strip.bounds(SideStripView.Button.CHANGE_SIDE)
            val size = strip.bounds(SideStripView.Button.FULL_SIZE)
            val x = strip.left + strip.width / 2f
            // Above, between and below the buttons.
            val spots = listOf(change.top / 2, (change.bottom + size.top) / 2, (size.bottom + strip.height) / 2).map { it + strip.top }
            for (y in spots) {
                ime.touchFrame(MotionEvent.ACTION_DOWN, 0, x, y)
                ime.touchFrame(MotionEvent.ACTION_UP, 0, x, y)
            }
            assertEquals("", ime.text)
            assertEquals(0, presses)
            assertEquals(side, ime.frame.dock)
            // A key held meanwhile commits on its own lift.
            val (hx, hy) = ime.centerInFrame("h")
            ime.touchFrame(MotionEvent.ACTION_DOWN, 0, hx, hy)
            ime.touchFrame(MotionEvent.ACTION_DOWN, 1, x, spots.first())
            ime.touchFrame(MotionEvent.ACTION_UP, 1, x, spots.first())
            assertEquals("", ime.text)
            assertTrue(ime.view.isKeyPressed(ime.index("h")))
            ime.touchFrame(MotionEvent.ACTION_UP, 0, hx, hy)
            assertEquals("h", ime.text)
            assertEquals(1, presses)
        }
    }

    /** Another text field starts, with or without a finger down. */
    private fun ImeHarness.anotherField(restarting: Boolean = false) = service.onStartInputView(ImeHarness.textField(), restarting)

    @Test
    fun `a key held across fields types nothing`() {
        for ((language, output) in listOf("en" to null, "es" to "?")) {
            val ime = ImeHarness(languages = listOf(language))
            ime.tapLabel("?123")
            val index = output?.let(ime::index) ?: ime.index(Key.Type.ENTER)
            val key = ime.view.frame!!.keys[index].plate
            ime.touch(MotionEvent.ACTION_DOWN, 0, key.centerX(), key.centerY())
            ime.anotherField()
            ime.touch(MotionEvent.ACTION_UP, 0, key.centerX(), key.centerY())
            assertEquals(language, "", ime.text)
            assertTrue(ime.input.actions.isEmpty() && ime.input.keyEvents.isEmpty())
            assertEquals(Layer.LETTERS, ime.view.layer)
            ime.tap("a")
            assertEquals(language, "a", ime.text)
        }
    }

    @Test
    fun `same layout keeps only the held character`() {
        val ime = ImeHarness()
        val (mx, my) = ime.center("m")
        ime.touch(MotionEvent.ACTION_DOWN, 0, mx, my)
        ime.anotherField()
        ime.touch(MotionEvent.ACTION_UP, 0, mx, my)
        assertEquals("m", ime.text)

        ime.clear()
        val (ex, ey) = ime.center("e")
        ime.touch(MotionEvent.ACTION_DOWN, 0, ex, ey)
        ime.advance(LongPressDelay.NORMAL.ms)
        assertTrue(ime.view.longPress.isOpen)
        ime.anotherField()
        assertFalse(ime.view.longPress.isOpen)
        ime.touch(MotionEvent.ACTION_UP, 0, ex, ey)
        assertEquals("", ime.text)

        ime.input.set("uno dos tres")
        val delete = ime.view.frame!!.keys[ime.index(Key.Type.DELETE)].plate
        ime.touch(MotionEvent.ACTION_DOWN, 0, delete.centerX(), delete.centerY())
        ime.advance(ViewConfiguration.getKeyRepeatTimeout() + ViewConfiguration.getKeyRepeatDelay() * 2L)
        assertTrue(ime.text.length < "uno dos tres".length)
        ime.input.set("otro campo")
        ime.anotherField()
        ime.advance(ViewConfiguration.getKeyRepeatDelay() * 5L)
        ime.touch(MotionEvent.ACTION_UP, 0, delete.centerX(), delete.centerY())
        assertEquals("otro campo", ime.text)
    }

    @Test
    fun `a restarted field keeps the finger`() {
        val ime = ImeHarness()
        val (mx, my) = ime.center("m")
        ime.touch(MotionEvent.ACTION_DOWN, 0, mx, my)
        ime.anotherField(restarting = true)
        ime.touch(MotionEvent.ACTION_UP, 0, mx, my)
        assertEquals("m", ime.text)

        ime.input.set("uno dos tres")
        val delete = ime.view.frame!!.keys[ime.index(Key.Type.DELETE)].plate
        ime.touch(MotionEvent.ACTION_DOWN, 0, delete.centerX(), delete.centerY())
        ime.advance(ViewConfiguration.getKeyRepeatTimeout().toLong())
        ime.anotherField(restarting = true)
        val left = ime.text.length
        ime.advance(ViewConfiguration.getKeyRepeatDelay() * 3L)
        assertTrue(ime.text.length < left)
        ime.touch(MotionEvent.ACTION_UP, 0, delete.centerX(), delete.centerY())
    }
}
