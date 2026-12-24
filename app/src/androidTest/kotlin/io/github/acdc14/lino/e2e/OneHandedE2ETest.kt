package io.github.acdc14.lino.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import io.github.acdc14.lino.R
import io.github.acdc14.lino.ime.OneHandedMode
import io.github.acdc14.lino.prefs.AppPrefs
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** One-handed mode from the comma's menu, on both sides and back to full size (typing/R19). */
@RunWith(AndroidJUnit4::class)
class OneHandedE2ETest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context = instrumentation.targetContext
    private val keyboard = KeyboardDriver(device, context)

    @Before
    fun startFull() = reset()

    // The mode is kept across fields: the next tests start at full size.
    @After
    fun reset() {
        AppPrefs.of(context).apply {
            putString(OneHandedMode.KEY_ON, OneHandedMode.OFF)
            putString(OneHandedMode.KEY_SIDE, OneHandedMode.RIGHT)
        }
    }

    @Test
    fun typesOnBothSides() {
        val toLeft = context.getString(R.string.ONE_HANDED_MOVE_LEFT)
        val toRight = context.getString(R.string.ONE_HANDED_MOVE_RIGHT)
        val fullSize = context.getString(R.string.ONE_HANDED_FULL_SIZE)
        keyboard.open()
        val full = keyboard.key("q")
        keyboard.choose(",", context.getString(R.string.SHORTCUT_ONE_HANDED))
        keyboard.waitKey(toLeft, shown = true)
        assertTrue("docked right", keyboard.key("q").left > full.left)
        keyboard.type("hola")
        keyboard.waitText("field_text", "hola")
        keyboard.tap(toLeft)
        keyboard.waitKey(toRight, shown = true)
        assertTrue("docked left", keyboard.key("p").right < device.displayWidth - full.width())
        keyboard.type("hola")
        keyboard.waitText("field_text", "holahola")
        keyboard.tap(fullSize)
        keyboard.waitKey(fullSize, shown = false)
        keyboard.waitText("field_text", "holahola")
    }
}
