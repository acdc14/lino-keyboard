package io.github.acdc14.lino.ime

import android.os.Looper
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.ViewConfiguration
import io.github.acdc14.lino.layout.Key
import java.time.Duration
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class DeleteTest {
    @Test
    fun `deletes whole grapheme`() {
        val ime = ImeHarness()
        ime.input.set("a👍🏽")
        ime.tap(Key.Type.DELETE)
        assertEquals("a", ime.text)
        // A ZWJ family is one grapheme too.
        ime.input.set("x👨‍👩‍👧")
        ime.tap(Key.Type.DELETE)
        assertEquals("x", ime.text)
    }

    @Test
    fun `deletes selection`() {
        val ime = ImeHarness()
        ime.input.set("abcd", 1, 3)
        ime.tap(Key.Type.DELETE)
        assertEquals("ad", ime.text)
    }

    @Test
    fun `empty field gets a delete key event`() {
        val ime = ImeHarness()
        ime.tap(Key.Type.DELETE)
        assertEquals(listOf(KeyEvent.KEYCODE_DEL), ime.input.keyEvents)
    }

    @Test
    fun `hold repeats`() {
        val ime = ImeHarness()
        ime.input.set("abcdef")
        val key = ime.view.frame!!.keys[ime.index(Key.Type.DELETE)].plate
        val looper = shadowOf(Looper.getMainLooper())
        val timeout = ViewConfiguration.getKeyRepeatTimeout().toLong()
        val interval = ViewConfiguration.getKeyRepeatDelay().toLong()

        ime.touch(MotionEvent.ACTION_DOWN, 0, key.centerX(), key.centerY())
        looper.idleFor(Duration.ofMillis(timeout - 1))
        assertEquals("abcdef", ime.text)
        looper.idleFor(Duration.ofMillis(1))
        assertEquals("abcde", ime.text)
        looper.idleFor(Duration.ofMillis(interval * 2))
        assertEquals("abc", ime.text)
        // The lift after repeats deletes nothing more, and repeating stops.
        ime.touch(MotionEvent.ACTION_UP, 0, key.centerX(), key.centerY())
        looper.idleFor(Duration.ofMillis(timeout + interval * 4))
        assertEquals("abc", ime.text)
    }
}
