package io.github.acdc14.lino.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import io.github.acdc14.lino.R
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.Test
import org.junit.runner.RunWith

/** Verify captures for the bottom row on every page and the comma's menu (037: typing/R16 AC3, editing/R6 AC9); see [Captures]. */
@RunWith(AndroidJUnit4::class)
class BottomRowCaptureE2ETest {
    private val c = Captures()

    // The default: the cursor gesture on.
    private val prefs = mapOf(SettingsRepository.KEY_CURSOR_GESTURE to "true", SettingsRepository.KEY_NUMBER_ROW to "false")

    // One test per theme, so they can run on separate emulators.
    @Test
    fun light() = capture("light")

    @Test
    fun dark() = capture("dark")

    private fun capture(theme: String) {
        try {
            c.open(theme, "en", prefs)
            c.hold(",", "popup-en-$theme")
            c.open(theme, "es", prefs)
            // Before the hold: its popup may still be on screen right after the lift.
            c.shot("text-$theme-letters")
            c.hold(",", "popup-es-$theme")
            symbols("text-$theme")
            if (theme == "light") c.hold(",", "popup-symbols2-$theme")
            field("field_email")
            c.shot("email-$theme-letters")
            if (theme == "light") c.hold("@", "popup-email-$theme")
            symbols("email-$theme", second = false)
            field("field_password")
            c.shot("password-$theme-letters")
            symbols("password-$theme", second = false)
            c.open(theme, "es", prefs)
            c.rotate(landscape = true)
            c.keyboard.waitKey("q", shown = true)
            c.shot("land-$theme-letters")
            symbols("land-$theme", second = false)
        } finally {
            c.rotate(landscape = false)
        }
    }

    private fun field(id: String) {
        c.device.findObject(By.res(KeyboardDriver.PACKAGE, id)).click()
        c.keyboard.waitKey(c.context.getString(R.string.KEY_SYMBOLS), shown = true)
        c.device.waitForIdle()
    }

    private fun symbols(name: String, second: Boolean = true) {
        c.keyboard.tap(c.context.getString(R.string.KEY_SYMBOLS))
        // Labels are obscured in password fields: wait for a key that isn't a character.
        c.keyboard.waitKey(c.context.getString(R.string.KEY_MORE_SYMBOLS), shown = true)
        c.shot("$name-symbols")
        if (!second) return
        c.keyboard.tap(c.context.getString(R.string.KEY_MORE_SYMBOLS))
        c.keyboard.waitKey("©", shown = true)
        c.shot("$name-symbols2")
    }
}
