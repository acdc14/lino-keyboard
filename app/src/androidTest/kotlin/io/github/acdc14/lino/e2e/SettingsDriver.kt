package io.github.acdc14.lino.e2e

import android.content.Context
import android.content.Intent
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import io.github.acdc14.lino.R
import org.junit.Assert.assertNotNull

/** Drives the settings screen by its visible texts (settings/R1). */
class SettingsDriver(private val device: UiDevice, private val context: Context) {
    fun string(id: Int): String = context.getString(id)

    /** Starts [intent] in a fresh task and waits for the main screen. */
    fun open(intent: Intent) {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        waitText(string(R.string.SETTINGS_LANGUAGES_ENABLED))
    }

    fun launcherIntent(): Intent = checkNotNull(context.packageManager.getLaunchIntentForPackage(context.packageName)) {
        "no launcher entry"
    }

    fun waitText(text: String): UiObject2 {
        val found = device.wait(Until.findObject(By.pkg(KeyboardDriver.PACKAGE).text(text)), KeyboardDriver.TIMEOUT_MS)
        assertNotNull("\"$text\" not shown", found)
        return found
    }

    /** Scrolls the main screen down, then back up, until [text] shows, then taps it. */
    fun tap(text: String) {
        val selector = By.pkg(KeyboardDriver.PACKAGE).text(text)
        val third = device.displayHeight / 4
        for (down in listOf(true, false)) {
            repeat(MAX_SCROLLS) {
                device.findObject(selector)?.let {
                    it.click()
                    return
                }
                val (from, to) = if (down) third * 3 to third else third to third * 3
                device.swipe(device.displayWidth / 2, from, device.displayWidth / 2, to, SWIPE_STEPS)
                device.waitForIdle()
            }
        }
        waitText(text).click()
    }

    private companion object {
        const val MAX_SCROLLS = 8
        const val SWIPE_STEPS = 20
    }
}
