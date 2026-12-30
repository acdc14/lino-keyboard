package io.github.acdc14.lino.e2e

import android.content.Context
import android.graphics.Bitmap
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import io.github.acdc14.lino.ime.LinoInputMethodService
import io.github.acdc14.lino.ime.LongPressDelay
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.settings.SettingsRepository
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue

/**
 * Verify captures on the real keyboard, on request only: the instrumentation argument `captures`
 * (`-e captures true`). Screenshots go to the app's external files dir, `captures/`.
 */
class Captures {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    val device: UiDevice = UiDevice.getInstance(instrumentation)
    val context = instrumentation.targetContext!!
    val keyboard = KeyboardDriver(device, context)
    private val out = File(context.getExternalFilesDir(null), DIR)

    init {
        assumeTrue("captures only on request", InstrumentationRegistry.getArguments().getString(ARG) != null)
        out.mkdirs()
    }

    /**
     * Rebinds the keyboard so it reads [theme], [language] and [prefs]; both languages stay enabled and
     * the cursor gesture is off unless [prefs] says otherwise; [untyped] opens a field without an input type,
     * [noSuggestions] one that asks for no suggestions.
     */
    fun open(
        theme: String,
        language: String,
        prefs: Map<String, String> = emptyMap(),
        untyped: Boolean = false,
        noSuggestions: Boolean = false
    ) {
        device.executeShellCommand("ime disable $LINO_ID")
        AppPrefs.of(context).apply {
            putString(SettingsRepository.KEY_THEME, theme)
            putString(LinoInputMethodService.KEY_ENABLED, "es,en")
            putString(LinoInputMethodService.KEY_LANGUAGE, language)
            putString(SettingsRepository.KEY_CURSOR_GESTURE, "false")
            prefs.forEach { (key, value) -> putString(key, value) }
        }
        keyboard.open(untyped = untyped, noSuggestions = noSuggestions)
    }

    /** Turns the screen and waits until it has turned. Call it with the test host open: the home screen stays in portrait. */
    fun rotate(landscape: Boolean) {
        val end = SystemClock.uptimeMillis() + KeyboardDriver.TIMEOUT_MS
        do {
            if (landscape) device.setOrientationLeft() else device.setOrientationNatural()
            if (device.wait({ it.displayWidth > it.displayHeight == landscape }, ROTATE_MS)) return
        } while (SystemClock.uptimeMillis() < end)
        throw AssertionError("the screen didn't turn, landscape=$landscape")
    }

    fun shot(name: String) {
        device.waitForIdle()
        assertTrue("screenshot $name", device.takeScreenshot(File(out, "$name.png")))
    }

    /** Writes [text] next to the captures, as [name].txt. */
    fun note(name: String, text: String) = File(out, "$name.txt").writeText(text)

    /** Holds [label] past the long-press delay, captures [name], then lifts outside the popup so nothing runs. */
    fun hold(label: String, name: String) {
        val key = keyboard.key(label)
        val down = SystemClock.uptimeMillis()
        inject(down, down, MotionEvent.ACTION_DOWN, key.centerX(), key.centerY())
        SystemClock.sleep(HOLD_MS)
        shot(name)
        val now = SystemClock.uptimeMillis()
        inject(down, now, MotionEvent.ACTION_MOVE, OUTSIDE, OUTSIDE)
        inject(down, now, MotionEvent.ACTION_UP, OUTSIDE, OUTSIDE)
        device.waitForIdle()
    }

    /** Captures [name] with the finger just down on [label], before a long press runs, then slides off so nothing does. */
    fun press(label: String, name: String) {
        val key = keyboard.key(label)
        val down = SystemClock.uptimeMillis()
        inject(down, down, MotionEvent.ACTION_DOWN, key.centerX(), key.centerY())
        SystemClock.sleep(PRESS_MS)
        val screen = instrumentation.uiAutomation.takeScreenshot()
        val now = SystemClock.uptimeMillis()
        inject(down, now, MotionEvent.ACTION_MOVE, OUTSIDE, OUTSIDE)
        inject(down, now, MotionEvent.ACTION_UP, OUTSIDE, OUTSIDE)
        save(context, name, checkNotNull(screen) { "screenshot $name" })
        device.waitForIdle()
    }

    private fun inject(down: Long, time: Long, action: Int, x: Int, y: Int) {
        val event = MotionEvent.obtain(down, time, action, x.toFloat(), y.toFloat(), 0).apply { source = InputDevice.SOURCE_TOUCHSCREEN }
        try {
            assertTrue("inject $action", instrumentation.uiAutomation.injectInputEvent(event, true))
        } finally {
            event.recycle()
        }
    }

    companion object {
        /** Keeps [screen] with the other captures when they were asked for. */
        fun save(context: Context, name: String, screen: Bitmap) {
            if (InstrumentationRegistry.getArguments().getString(ARG) == null) return
            val out = File(context.getExternalFilesDir(null), DIR).apply { mkdirs() }
            File(out, "$name.png").outputStream().use { screen.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }

        private const val ARG = "captures"
        private const val DIR = "captures"

        // A hold, not a wait: well past the slowest long-press delay setting, so the popup is open.
        private val HOLD_MS = LongPressDelay.LONG.ms * 3

        // The pressed state on screen, well before the slowest long press.
        private const val PRESS_MS = 100L

        // Lift far from the keyboard and its popups.
        private const val OUTSIDE = 5

        // One try's wait for the screen to turn.
        private const val ROTATE_MS = 2_000L
    }
}
