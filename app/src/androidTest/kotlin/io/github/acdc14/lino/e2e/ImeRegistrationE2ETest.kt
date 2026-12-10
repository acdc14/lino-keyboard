package io.github.acdc14.lino.e2e

import android.provider.Settings
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** tools/e2e.sh enables and selects Lino before the tests run; this checks the system agrees. */
@RunWith(AndroidJUnit4::class)
class ImeRegistrationE2ETest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)

    @Test
    fun linoCanBeEnabledAndSelected() {
        val enabled = device.executeShellCommand("ime list -s")
        assertTrue(enabled, LINO_ID in enabled)
        val current = Settings.Secure.getString(instrumentation.targetContext.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        assertEquals(LINO_ID, current)
    }

    private companion object {
        const val LINO_ID = "io.github.acdc14.lino/.ime.LinoInputMethodService"
    }
}
