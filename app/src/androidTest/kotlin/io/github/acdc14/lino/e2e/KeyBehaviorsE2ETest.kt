package io.github.acdc14.lino.e2e

import android.view.inputmethod.EditorInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import io.github.acdc14.lino.R
import io.github.acdc14.lino.ime.KeyboardView
import io.github.acdc14.lino.theme.RowPitch
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Shift, delete, Enter actions and the popup strip on the real keyboard (004). */
@RunWith(AndroidJUnit4::class)
class KeyBehaviorsE2ETest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context = instrumentation.targetContext
    private val keyboard = KeyboardDriver(device, context)

    @Test
    fun shiftAndDelete() {
        keyboard.open()
        keyboard.tap(context.getString(R.string.KEY_SHIFT))
        keyboard.type("hi")
        keyboard.waitText("field_text", "Hi")
        keyboard.tap(context.getString(R.string.KEY_DELETE))
        keyboard.waitText("field_text", "H")
    }

    @Test
    fun enterCallsTheEditorAction() {
        keyboard.open("send")
        keyboard.tap(context.getString(R.string.KEY_SEND))
        keyboard.waitText("last_action", EditorInfo.IME_ACTION_SEND.toString())
    }

    @Test
    fun popupStripLetsTapsThrough() {
        keyboard.open()
        val q = keyboard.key("q")
        // The text field shows the suggestion strip right above the keys (011); a typed letter fills a slot to find it by.
        keyboard.type("q")
        val strip = keyboard.key(context.getString(R.string.SUGGESTION_LABEL, "q"))
        val density = context.resources.displayMetrics.density
        // Halfway up what the top row's popups reach above the strip: the app's view gets the tap.
        val band = KeyboardView.popupStrip(density, RowPitch.NORMAL) - (q.top - strip.top)
        device.click(q.centerX(), strip.top - maxOf(1, band / 2))
        keyboard.waitText("tap_target", "1")
        assertEquals("q", device.findObject(By.res(KeyboardDriver.PACKAGE, "field_text")).text.orEmpty())
    }
}
