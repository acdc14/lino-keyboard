package io.github.acdc14.lino.emoji

import android.graphics.Paint
import android.os.SystemClock
import android.view.MotionEvent
import io.github.acdc14.lino.ime.ImeFrame
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.layout.DirLayoutSource
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.settings.SettingsRepository
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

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
        assertTrue(ime.frame.search.showsNoResults)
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
        assertEquals((96 * density).toInt(), bar.height)
        assertTrue(bar.resultCells().all { it.second.top == 48 * density })
        // The letters keep their height; the bar sits right above them.
        assertEquals(keys, ime.view.height - ime.view.keyboardTop)
        assertEquals(ime.frame.keysTop, bar.bottom)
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
        assertEquals(m, bar.sideMargin, 0.5f)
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
}
