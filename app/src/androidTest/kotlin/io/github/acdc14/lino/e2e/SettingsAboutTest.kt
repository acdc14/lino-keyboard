package io.github.acdc14.lino.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import io.github.acdc14.lino.R
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** About credits the author and opens the license and the privacy notice from the app's own assets (settings/R6). */
@RunWith(AndroidJUnit4::class)
class SettingsAboutTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val settings = SettingsDriver(device, instrumentation.targetContext)

    @Test
    fun aboutShowsAuthorLicenseAndPrivacy() {
        settings.open(settings.launcherIntent())

        settings.openPage(settings.string(R.string.ABOUT_LICENSE))
        val license = By.pkg(KeyboardDriver.PACKAGE).textContains("Copyright 2026 acdc14")
        assertTrue("no license text", device.wait(Until.hasObject(license), KeyboardDriver.TIMEOUT_MS))
        settings.closePage()
        settings.waitText(settings.string(R.string.ABOUT_AUTHOR))
        settings.waitText(settings.string(R.string.ABOUT_AUTHOR_VALUE))

        settings.openPage(settings.string(R.string.ABOUT_PRIVACY_TEXT))
        settings.waitText(settings.string(R.string.PRIVACY_NOTICE))
        settings.waitText(settings.string(R.string.PRIVACY_SUMMARY))
        settings.closePage()
        settings.waitText(settings.string(R.string.ABOUT_AUTHOR))
        device.pressHome()
    }
}
