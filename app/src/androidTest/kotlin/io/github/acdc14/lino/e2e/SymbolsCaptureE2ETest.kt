package io.github.acdc14.lino.e2e

import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import io.github.acdc14.lino.R
import io.github.acdc14.lino.ime.LinoInputMethodService
import io.github.acdc14.lino.ime.LongPressDelay
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.settings.SettingsRepository
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Verify captures for the symbol pages and the long-press popups (029: editing/R1 AC5, editing/R6 AC9).
 * Runs only with the instrumentation argument `captures` (`-e captures true`); the screenshots go to the
 * app's external files dir, `captures/`.
 */
@RunWith(AndroidJUnit4::class)
class SymbolsCaptureE2ETest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context = instrumentation.targetContext
    private val keyboard = KeyboardDriver(device, context)

    @Test
    fun captureSymbolPagesAndPopups() {
        assumeTrue("captures only on request", InstrumentationRegistry.getArguments().getString(ARG) != null)
        val out = File(context.getExternalFilesDir(null), DIR).apply { mkdirs() }
        for (theme in listOf("light", "dark")) {
            open(theme, "es")
            hold(",", File(out, "comma-popup-es-$theme.png"))
            keyboard.tap(context.getString(R.string.KEY_SYMBOLS))
            keyboard.waitKey("?", shown = true)
            shot(File(out, "symbols1-es-$theme.png"))
            hold("?", File(out, "question-popup-es-$theme.png"))
            keyboard.tap(context.getString(R.string.KEY_MORE_SYMBOLS))
            keyboard.waitKey("©", shown = true)
            shot(File(out, "symbols2-es-$theme.png"))
            open(theme, "en")
            hold(",", File(out, "comma-popup-en-$theme.png"))
        }
    }

    /** Rebinds the keyboard so it reads [theme] and [language]; the cursor gesture off lets the language swipe hide the globe. */
    private fun open(theme: String, language: String) {
        device.executeShellCommand("ime disable $LINO_ID")
        AppPrefs.of(context).apply {
            putString(SettingsRepository.KEY_THEME, theme)
            putString(LinoInputMethodService.KEY_ENABLED, "es,en")
            putString(LinoInputMethodService.KEY_LANGUAGE, language)
            putString(SettingsRepository.KEY_CURSOR_GESTURE, "false")
        }
        keyboard.open()
    }

    private fun shot(file: File) {
        device.waitForIdle()
        assertTrue("screenshot ${file.name}", device.takeScreenshot(file))
    }

    /** Holds [label] past the long-press delay, captures the popup, then lifts outside it so nothing runs. */
    private fun hold(label: String, file: File) {
        val key = keyboard.key(label)
        val down = SystemClock.uptimeMillis()
        inject(down, down, MotionEvent.ACTION_DOWN, key.centerX(), key.centerY())
        SystemClock.sleep(HOLD_MS)
        shot(file)
        val now = SystemClock.uptimeMillis()
        inject(down, now, MotionEvent.ACTION_MOVE, OUTSIDE, OUTSIDE)
        inject(down, now, MotionEvent.ACTION_UP, OUTSIDE, OUTSIDE)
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

    private companion object {
        const val ARG = "captures"
        const val DIR = "captures"

        // A hold, not a wait: well past the slowest long-press delay setting, so the popup is open.
        val HOLD_MS = LongPressDelay.LONG.ms * 3

        // Lift far from the keyboard and its popups.
        const val OUTSIDE = 5
    }
}
