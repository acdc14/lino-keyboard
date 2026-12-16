package io.github.acdc14.lino.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

/** The keyboard follows the focused field's type (007). */
@RunWith(AndroidJUnit4::class)
class FieldLayoutsE2ETest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val keyboard = KeyboardDriver(device, instrumentation.targetContext)

    @Test
    fun numberFieldShowsNumberPad() {
        keyboard.open()
        keyboard.waitKey("q", shown = true)
        device.findObject(By.res(KeyboardDriver.PACKAGE, "field_number")).click()
        keyboard.waitKey("q", shown = false)
        keyboard.waitKey("4", shown = true)
        assertFalse("letters on the number pad", keyboard.has("a"))
        keyboard.waitKey(",", shown = true)
        // A plain number field's platform filter drops the comma (030).
        keyboard.type("4,2")
        keyboard.waitText("field_number", "42")
        keyboard.waitKey("4", shown = true)
    }
}
