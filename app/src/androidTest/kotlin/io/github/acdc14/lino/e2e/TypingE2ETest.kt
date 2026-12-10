package io.github.acdc14.lino.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import io.github.acdc14.lino.R
import org.junit.Test
import org.junit.runner.RunWith

/** Types on the real keyboard. */
@RunWith(AndroidJUnit4::class)
class TypingE2ETest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val keyboard = KeyboardDriver(UiDevice.getInstance(instrumentation), context)

    @Test
    fun typesTextIntoAField() {
        keyboard.open()
        keyboard.type("hola")
        keyboard.tap(context.getString(R.string.KEY_SPACE))
        keyboard.type("mundo")
        keyboard.waitText("field_text", "hola mundo")
    }
}
