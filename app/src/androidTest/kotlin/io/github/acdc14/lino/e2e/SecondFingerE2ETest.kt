package io.github.acdc14.lino.e2e

import android.accessibilityservice.AccessibilityServiceInfo
import android.graphics.Rect
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import io.github.acdc14.lino.R
import io.github.acdc14.lino.ime.LinoInputMethodService
import io.github.acdc14.lino.ime.LongPressDelay
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.settings.SettingsRepository
import java.util.Collections
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The strip with another finger down, and explored by touch (072: suggestions/R5, editing/R2, typing/R10). */
@RunWith(AndroidJUnit4::class)
class SecondFingerE2ETest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context = instrumentation.targetContext
    private val keyboard = KeyboardDriver(device, context)
    private val prefs = AppPrefs.of(context)
    private val word = context.getString(R.string.SUGGESTION_LABEL, "canción")

    private fun open(margin: String = "none") {
        device.executeShellCommand("ime disable $LINO_ID")
        prefs.putString(LinoInputMethodService.KEY_ENABLED, "es")
        prefs.putString(SettingsRepository.KEY_SIDE_MARGIN, margin)
        keyboard.open()
    }

    @After
    fun reset() = prefs.putString(SettingsRepository.KEY_SIDE_MARGIN, "none")

    @Test
    fun suggestionWithAKeyHeld() {
        open()
        val o = keyboard.key("o")
        keyboard.type("canci")
        keyboard.waitKey(word, shown = true, KeyboardDriver.FIRST_LOAD_MS)
        tapWhileHeld(o, keyboard.key(word))
        keyboard.waitText("field_text", "canción ")
    }

    @Test
    fun suggestionWithAFingerInTheMargin() {
        open("large")
        val q = keyboard.key("q")
        keyboard.type("canci")
        keyboard.waitKey(word, shown = true, KeyboardDriver.FIRST_LOAD_MS)
        tapWhileHeld(Rect(0, q.top, 2, q.bottom), keyboard.key(word))
        keyboard.waitText("field_text", "canción ")
    }

    @Test
    fun heldPeriodTypesItsHint() {
        open()
        val period = keyboard.key(".")
        val corner = Rect(period.right - CORNER, period.bottom - CORNER, period.right - CORNER, period.bottom - CORNER)
        val down = SystemClock.uptimeMillis()
        send(down, MotionEvent.ACTION_DOWN, corner)
        // A hold, not a wait: well past the slowest long-press delay.
        SystemClock.sleep(LongPressDelay.LONG.ms * 2)
        send(down, MotionEvent.ACTION_UP, corner)
        keyboard.waitText("field_text", ";")
    }

    /** As a screen reader does: one finger explores, and lifting takes what is under it. */
    @Test
    fun stripIsExploredByTouch() {
        open()
        keyboard.type("canci")
        keyboard.waitKey(word, shown = true, KeyboardDriver.FIRST_LOAD_MS)
        val q = keyboard.key("q")
        val slot = keyboard.key(word)
        val automation = instrumentation.uiAutomation
        val info = automation.serviceInfo
        val flags = info.flags
        val read = Collections.synchronizedList(ArrayList<String>())
        automation.setOnAccessibilityEventListener {
            if (it.eventType == AccessibilityEvent.TYPE_VIEW_HOVER_ENTER) read += it.contentDescription?.toString().orEmpty()
        }
        info.flags = flags or AccessibilityServiceInfo.FLAG_REQUEST_TOUCH_EXPLORATION_MODE
        automation.serviceInfo = info
        try {
            val manager = context.getSystemService(AccessibilityManager::class.java)
            assertTrue("touch exploration", until { manager.isTouchExplorationEnabled })
            hover(MotionEvent.ACTION_HOVER_ENTER, q.exactCenterX(), q.exactCenterY())
            for (i in 0..STEPS) {
                hover(
                    MotionEvent.ACTION_HOVER_MOVE,
                    q.exactCenterX() + (slot.exactCenterX() - q.exactCenterX()) * i / STEPS,
                    q.exactCenterY() + (slot.exactCenterY() - q.exactCenterY()) * i / STEPS
                )
            }
            val found = until { word in read }
            // Lifted whatever happened: a finger left down would spoil the next test.
            hover(MotionEvent.ACTION_HOVER_EXIT, slot.exactCenterX(), slot.exactCenterY())
            assertTrue("read: $read", found)
        } finally {
            info.flags = flags
            automation.serviceInfo = info
            automation.setOnAccessibilityEventListener(null)
        }
        keyboard.waitText("field_text", "canción ")
    }

    private fun until(done: () -> Boolean): Boolean {
        val end = SystemClock.uptimeMillis() + KeyboardDriver.TIMEOUT_MS
        while (!done()) {
            if (SystemClock.uptimeMillis() > end) return false
            SystemClock.sleep(STEP_MS)
        }
        return true
    }

    /** One finger goes down on [held] and stays while another taps [tapped]. */
    private fun tapWhileHeld(held: Rect, tapped: Rect) {
        val down = SystemClock.uptimeMillis()
        val second = 1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT
        send(down, MotionEvent.ACTION_DOWN, held)
        send(down, MotionEvent.ACTION_POINTER_DOWN or second, held, tapped)
        send(down, MotionEvent.ACTION_POINTER_UP or second, held, tapped)
        send(down, MotionEvent.ACTION_UP, held)
    }

    /** What Android sends the keyboard while a finger explores: injected touches skip its touch exploration. */
    private fun hover(action: Int, x: Float, y: Float) {
        val now = SystemClock.uptimeMillis()
        inject(MotionEvent.obtain(now, now, action, x, y, 0))
    }

    private fun send(down: Long, action: Int, vararg fingers: Rect) {
        val ids = Array(fingers.size) { i -> MotionEvent.PointerProperties().apply { id = i } }
        val at =
            Array(fingers.size) { i ->
                MotionEvent.PointerCoords().apply {
                    x = fingers[i].exactCenterX()
                    y = fingers[i].exactCenterY()
                    pressure = 1f
                    size = 1f
                }
            }
        inject(MotionEvent.obtain(down, SystemClock.uptimeMillis(), action, fingers.size, ids, at, 0, 0, 1f, 1f, 0, 0, 0, 0))
    }

    private fun inject(event: MotionEvent) {
        event.source = InputDevice.SOURCE_TOUCHSCREEN
        try {
            assertTrue("inject $event", instrumentation.uiAutomation.injectInputEvent(event, true))
        } finally {
            event.recycle()
        }
    }

    private companion object {
        const val CORNER = 12
        const val STEPS = 8
        const val STEP_MS = 40L
    }
}
