package io.github.acdc14.lino.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import io.github.acdc14.lino.R
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Verify captures of the dictionaries' attribution (073: settings/R6 AC6), in the device's language and font scale; see [Captures]. */
@RunWith(AndroidJUnit4::class)
class NoticesCaptureE2ETest {
    private val c = Captures()
    private val localized = appLocalized(c.context)
    private val settings = SettingsDriver(c.device, localized)

    @Test
    fun captureDictionaryAttribution() {
        val config = localized.resources.configuration
        for (theme in listOf("light", "dark")) {
            AppPrefs.of(c.context).putString(SettingsRepository.KEY_THEME, theme)
            settings.open(settings.launcherIntent())
            val row = settings.string(R.string.ABOUT_NOTICES)
            swipeTo(row)
            settings.openPage(row)
            // The dictionaries are the last components: down to the first license, right after them.
            swipeTo(LAST)
            swipe()
            val screen = settings.settledScreen(InstrumentationRegistry.getInstrumentation().uiAutomation)
            Captures.save(c.context, "notices-${config.locales[0].language}-$theme-font${config.fontScale}", screen)
            settings.closePage()
        }
    }

    private fun swipeTo(text: String) {
        var swipes = 0
        while (!c.device.hasObject(By.pkg(KeyboardDriver.PACKAGE).text(text))) {
            assertTrue("\"$text\" not shown", swipes++ < MAX_SWIPES)
            swipe()
        }
    }

    /** A third of the screen, slowly, so that the list doesn't go on by itself. */
    private fun swipe() {
        val x = c.device.displayWidth / 2
        val third = c.device.displayHeight / 3
        c.device.swipe(x, third * 2, x, third, SWIPE_STEPS)
        c.device.waitForIdle()
    }

    private companion object {
        const val LAST = "AOSP LatinIME word list (es)"
        const val MAX_SWIPES = 80
        const val SWIPE_STEPS = 50
    }
}
