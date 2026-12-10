package io.github.acdc14.lino.e2e

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import io.github.acdc14.lino.debug.TestHostActivity
import io.github.acdc14.lino.layout.AssetLayoutSource
import io.github.acdc14.lino.layout.KeyboardGeometry
import io.github.acdc14.lino.layout.LayoutRepository
import io.github.acdc14.lino.theme.RowPitch
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Types on the real keyboard: keys are found with the same geometry the view uses. */
@RunWith(AndroidJUnit4::class)
class TypingE2ETest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context = instrumentation.targetContext

    @Test
    fun typesTextIntoAField() {
        context.startActivity(
            Intent(context, TestHostActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
        val field = device.wait(Until.findObject(By.res(PACKAGE, "field_text")), TIMEOUT_MS)
        assertNotNull("text field not shown", field)
        val keyboard = device.wait(Until.findObject(By.res(PACKAGE, "keyboard")), TIMEOUT_MS)
        assertNotNull("keyboard not shown", keyboard)
        // Wait for the window animation to settle before reading the bounds.
        device.waitForIdle()
        val bounds = device.findObject(By.res(PACKAGE, "keyboard")).visibleBounds

        val layout = LayoutRepository(AssetLayoutSource(context.assets)).forLocale(context.resources.configuration.locales[0])
        val frame = KeyboardGeometry.place(layout, bounds.width().toFloat(), context.resources.displayMetrics.density, RowPitch.NORMAL)
        for (c in TEXT) {
            val key = frame.keys.first { it.key.output == c.toString() }.hit
            assertTrue(device.click(bounds.left + key.centerX().toInt(), bounds.top + key.centerY().toInt()))
        }
        val typed = device.wait(Until.findObject(By.res(PACKAGE, "field_text").text(TEXT)), TIMEOUT_MS)
        assertNotNull("field shows: ${device.findObject(By.res(PACKAGE, "field_text"))?.text}", typed)
    }

    private companion object {
        const val PACKAGE = "io.github.acdc14.lino"
        const val TEXT = "hola mundo"
        const val TIMEOUT_MS = 10_000L
    }
}
