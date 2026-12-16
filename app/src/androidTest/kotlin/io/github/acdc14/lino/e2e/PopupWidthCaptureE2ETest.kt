package io.github.acdc14.lino.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.Test
import org.junit.runner.RunWith

/** Verify captures for the press popup width (033: typing/R8 AC8); see [Captures]. */
@RunWith(AndroidJUnit4::class)
class PopupWidthCaptureE2ETest {
    @Test
    fun capturePressPopups() {
        val c = Captures()
        val popup = mapOf(SettingsRepository.KEY_POPUP to "true")
        for (theme in listOf("light", "dark")) {
            c.open(theme, "es", popup)
            for (key in listOf("q", "g", "p")) c.hold(key, "letters-$key-$theme")
            c.device.findObject(By.res(KeyboardDriver.PACKAGE, "field_decimal")).click()
            c.keyboard.waitKey(",", shown = true)
            for ((key, name) in listOf("1" to "1", "5" to "5", "." to "dot")) c.hold(key, "numpad-$name-$theme")
        }
    }
}
