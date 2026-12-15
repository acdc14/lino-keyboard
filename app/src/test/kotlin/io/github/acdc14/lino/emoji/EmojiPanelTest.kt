package io.github.acdc14.lino.emoji

import android.graphics.Bitmap
import android.graphics.Canvas
import android.text.InputType
import android.view.View
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.ime.ImeFrame
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.suggest.SuggestFixtures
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
class EmojiPanelTest {
    @Test
    fun `tap inserts emoji`() {
        val ime = ImeHarness()
        ime.openEmoji()
        assertEquals(ImeFrame.Mode.PANEL, ime.frame.mode)
        // Same height as the keys it replaces.
        assertEquals(ime.view.height - ime.view.keyboardTop, ime.frame.panel.height)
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
    fun `no emoji key in password fields`() {
        val password = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD }
        val ime = ImeHarness(password)
        assertEquals(-1, ime.index(Key.Type.EMOJI))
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

    @Test
    fun `panel follows strip visibility`() {
        val ime = SuggestFixtures.harness()
        ime.openEmoji()
        assertEquals(View.GONE, ime.frame.strip.visibility)
        ime.frame.mode = ImeFrame.Mode.LETTERS
        ime.type("cancio")
        ime.idle()
        ime.openEmoji()
        ime.idle()
        assertEquals(View.VISIBLE, ime.frame.strip.visibility)
        assertEquals(listOf("", "", ""), ime.frame.strip.slots)
    }
}
