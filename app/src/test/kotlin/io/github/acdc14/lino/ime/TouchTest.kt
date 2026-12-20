package io.github.acdc14.lino.ime

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.MotionEvent
import io.github.acdc14.lino.layout.DirLayoutSource
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.layout.LayoutFixtures
import io.github.acdc14.lino.layout.LayoutRepository
import io.github.acdc14.lino.layout.LayoutSource
import io.github.acdc14.lino.theme.ColorRole
import io.github.acdc14.lino.theme.ThemeFixtures
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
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
        val source = BlockingSource(DirLayoutSource(LayoutFixtures.ASSETS))
        val repo = LayoutRepository(source)
        val committed = StringBuilder()
        val theme = ThemeFixtures.theme("lino", dark = false)
        val view =
            KeyboardView(RuntimeEnvironment.getApplication()).apply {
                onKey = { committed.append(it.output) }
                this.theme = theme
                keyboardLayout = repo.forLocale(Locale.US)
            }
        ImeHarness.layOut(view)
        source.block()
        // Background work holding a worker thread for as long as the test runs.
        val worker = Executors.newSingleThreadExecutor()
        val release = CountDownLatch(1)
        worker.execute { release.await(WAIT_S, TimeUnit.SECONDS) }
        try {
            val i = view.frame!!.keys.indexOfFirst { it.key.output == "h" }
            val plate = view.frame!!.keys[i].plate
            val start = System.nanoTime()
            dispatch(view, MotionEvent.ACTION_DOWN, plate.centerX(), plate.centerY())
            // Pressed state drawn: a character key's press popup covers its plate (typing/R8).
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            val px = bitmap.getPixel((plate.left + plate.width() * PROBE).toInt(), (plate.top + plate.height() * PROBE).toInt())
            assertEquals(theme.colors[ColorRole.POPUP_SURFACE], px)
            dispatch(view, MotionEvent.ACTION_UP, plate.centerX(), plate.centerY())
            val elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start)
            assertEquals("h", committed.toString())
            assertEquals(0, source.blockedReads)
            assertTrue("touch path took $elapsedMs ms", elapsedMs < WAIT_S * MS_PER_S / 2)
        } finally {
            release.countDown()
            worker.shutdownNow()
        }
    }

    private fun dispatch(view: KeyboardView, action: Int, x: Float, y: Float) {
        val event = MotionEvent.obtain(0, 0, action, x, y, 0)
        view.dispatchTouchEvent(event)
        event.recycle()
    }

    private companion object {
        const val WAIT_S = 4L
        const val MS_PER_S = 1000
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
}
