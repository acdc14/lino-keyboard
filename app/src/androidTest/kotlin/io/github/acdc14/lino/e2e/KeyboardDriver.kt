package io.github.acdc14.lino.e2e

import android.content.Context
import android.graphics.Rect
import android.os.Build
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.WindowInsets
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import io.github.acdc14.lino.ime.LongPressDelay
import java.util.regex.Pattern
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue

/** Drives the real keyboard through its accessibility nodes (typing/R10): one node per key, by label. */
class KeyboardDriver(private val device: UiDevice, private val context: Context) {
    fun open(action: String? = null, untyped: Boolean = false, noSuggestions: Boolean = false) {
        selectLino(device)
        openTestHost(InstrumentationRegistry.getInstrumentation(), action, untyped, noSuggestions)
        assertNotNull("text field not shown", device.wait(Until.findObject(By.res(PACKAGE, "field_text")), TIMEOUT_MS))
        assertNotNull("keyboard not shown", device.wait(Until.findObject(By.res(PACKAGE, "keyboard")), TIMEOUT_MS))
        device.waitForIdle()
    }

    private fun pattern(label: String) = Pattern.compile(Pattern.quote(label), Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE)

    /** Where the app's room ends, as the system tells the app; its views don't show it: they go on under the keyboard. */
    fun top(): Int {
        device.waitForIdle()
        var top = 0
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            val host = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).single().window.decorView
            val insets = host.rootWindowInsets
            val keyboard =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    insets.getInsets(WindowInsets.Type.ime()).bottom
                } else {
                    @Suppress("DEPRECATION") // the API 29 way
                    insets.systemWindowInsetBottom
                }
            top = host.height - keyboard
        }
        assertTrue("no keyboard: $top", top < device.displayHeight)
        return top
    }

    /** Screen bounds of the key read as [label] (letters in either case). */
    fun key(label: String): Rect {
        val node = device.wait(Until.findObject(By.pkg(PACKAGE).desc(pattern(label))), TIMEOUT_MS)
        assertNotNull("no key \"$label\"", node)
        return node.visibleBounds
    }

    fun tap(label: String) {
        val bounds = key(label)
        device.click(bounds.centerX(), bounds.centerY())
    }

    /** Holds the key read as [label] well past the slowest long-press delay and lifts in place: its first item is chosen. */
    fun hold(label: String) {
        val bounds = key(label)
        device.swipe(bounds.centerX(), bounds.centerY(), bounds.centerX(), bounds.centerY(), HOLD_STEPS)
    }

    /** Holds the key read as [label] until its popup shows the item read as [item], slides to it and lifts. */
    fun choose(label: String, item: String) {
        val from = key(label)
        val down = SystemClock.uptimeMillis()
        inject(down, MotionEvent.ACTION_DOWN, from)
        val to = key(item)
        inject(down, MotionEvent.ACTION_MOVE, to)
        inject(down, MotionEvent.ACTION_UP, to)
    }

    /** Holds the key at [from] while [check] runs, then lifts far from the popup, so nothing is chosen. */
    fun whileHeld(from: Rect, check: () -> Unit) {
        val down = SystemClock.uptimeMillis()
        inject(down, MotionEvent.ACTION_DOWN, from)
        try {
            check()
        } finally {
            inject(down, MotionEvent.ACTION_MOVE, OUTSIDE)
            inject(down, MotionEvent.ACTION_UP, OUTSIDE)
        }
    }

    /** Slides a finger across the letters of [word] as a person does, runs [check] before it lifts. */
    fun glide(word: String, check: () -> Unit = {}) {
        val keys = word.map { key(it.toString()) }
        val down = SystemClock.uptimeMillis()
        inject(down, MotionEvent.ACTION_DOWN, keys.first())
        try {
            for ((from, to) in keys.zipWithNext()) {
                for (i in 1..GLIDE_MOVES) {
                    val part = i.toFloat() / GLIDE_MOVES
                    val x = from.exactCenterX() + (to.exactCenterX() - from.exactCenterX()) * part
                    val y = from.exactCenterY() + (to.exactCenterY() - from.exactCenterY()) * part
                    inject(down, MotionEvent.ACTION_MOVE, x, y)
                }
            }
            check()
        } finally {
            inject(down, MotionEvent.ACTION_UP, keys.last())
        }
    }

    private fun inject(down: Long, action: Int, at: Rect) = inject(down, action, at.exactCenterX(), at.exactCenterY())

    private fun inject(down: Long, action: Int, x: Float, y: Float) {
        val event = MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, x, y, 0)
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        try {
            assertTrue("inject $action", InstrumentationRegistry.getInstrumentation().uiAutomation.injectInputEvent(event, true))
        } finally {
            event.recycle()
        }
    }

    fun type(text: String) = text.forEach { tap(it.toString()) }

    /** Whether a key read as [label] is shown now. */
    fun has(label: String): Boolean = device.hasObject(By.pkg(PACKAGE).desc(pattern(label)))

    /** Waits until the key read as [label] is shown ([shown]) or gone, up to [timeout] ms. */
    fun waitKey(label: String, shown: Boolean, timeout: Long = TIMEOUT_MS) {
        val selector = By.pkg(PACKAGE).desc(pattern(label))
        val done = device.wait(if (shown) Until.hasObject(selector) else Until.gone(selector), timeout)
        assertTrue("key \"$label\" ${if (shown) "not shown" else "still shown"}", done)
    }

    /** Waits until the whole keyboard is gone from the screen. */
    fun waitHidden() = assertTrue("keyboard still shown", device.wait(Until.gone(By.res(PACKAGE, "keyboard")), TIMEOUT_MS))

    /** Swipes along the space bar, read as [spaceLabel], from its center a quarter of its width to the right. */
    fun swipeSpace(spaceLabel: String) {
        val space = key(spaceLabel)
        device.swipe(space.centerX(), space.centerY(), space.centerX() + space.width() / 4, space.centerY(), SWIPE_STEPS)
    }

    /** Taps the field [id] inside its first word, which needs four letters or more. */
    fun tapInFirstWord(id: String) {
        val field = device.findObject(By.res(PACKAGE, id)).visibleBounds
        device.click(field.left + (FIRST_WORD_DP * context.resources.displayMetrics.density).toInt(), field.centerY())
        device.waitForIdle()
    }

    fun waitText(id: String, text: String) {
        val found = device.wait(Until.findObject(By.res(PACKAGE, id).text(text)), TIMEOUT_MS)
        assertNotNull("$id shows: ${device.findObject(By.res(PACKAGE, id))?.text}", found)
    }

    /**
     * Runs [check] with the device's spell checker off: a tap on a word it underlines opens its list over the app,
     * and the next touch, on the keyboard too, only closes that list.
     */
    fun withoutSpellChecker(check: () -> Unit) {
        val was = device.executeShellCommand("settings get secure $SPELL_CHECKER").trim()
        device.executeShellCommand("settings put secure $SPELL_CHECKER 0")
        try {
            check()
        } finally {
            device.executeShellCommand(
                if (was == "null") "settings delete secure $SPELL_CHECKER" else "settings put secure $SPELL_CHECKER $was"
            )
        }
    }

    companion object {
        private const val SPELL_CHECKER = "spell_checker_enabled"
        const val PACKAGE = "io.github.acdc14.lino"
        const val TIMEOUT_MS = 10_000L

        /** A new process reads the dictionary: about 10 s on the emulator. */
        const val FIRST_LOAD_MS = 40_000L
        const val SWIPE_STEPS = 10
        private const val GLIDE_MOVES = 12

        // Past the field's padding, about two letters into its text.
        private const val FIRST_WORD_DP = 24

        // Far from the keyboard and its popups.
        private val OUTSIDE = Rect(0, 0, 10, 10)

        // UiAutomator moves every 5 ms.
        private val HOLD_STEPS = (LongPressDelay.LONG.ms * 3 / 5).toInt()
    }
}
