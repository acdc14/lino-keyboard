package io.github.acdc14.lino.e2e

import android.app.LocaleManager
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import io.github.acdc14.lino.R
import io.github.acdc14.lino.emoji.EmojiRecents
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.Test
import org.junit.runner.RunWith

/** Verify captures for the side margins (048: typing/R17 AC15, settings/R3 AC14); see [Captures]. */
@RunWith(AndroidJUnit4::class)
class SideMarginsCaptureE2ETest {
    private val c = Captures()

    // One test per theme, so they can run on separate emulators.
    @Test
    fun light() = capture("light")

    @Test
    fun dark() = capture("dark")

    @Test
    fun settingsLight() = settings("light")

    @Test
    fun settingsDark() = settings("dark")

    private fun open(theme: String, margin: String, vararg prefs: Pair<String, String>) =
        c.open(theme, "es", DEFAULTS + (MARGIN to margin) + prefs)

    private fun capture(theme: String) {
        try {
            for (margin in listOf("none", "large")) {
                val name = "$margin-$theme"
                open(theme, margin, SettingsRepository.KEY_NUMBER_ROW to "true")
                c.keyboard.type("hol")
                c.keyboard.waitText("field_text", "hol")
                c.shot("letters-row-strip-$name")
                open(theme, margin)
                c.shot("letters-$name")
                for (key in listOf("q", "p")) c.hold(key, "popup-$key-$name")
                c.keyboard.tap(c.context.getString(R.string.KEY_SYMBOLS))
                c.keyboard.waitKey("?", shown = true)
                c.shot("symbols-$name")
                c.device.findObject(By.res(KeyboardDriver.PACKAGE, "field_number")).click()
                c.keyboard.waitKey("5", shown = true)
                c.shot("numberpad-$name")
                open(theme, margin)
                c.keyboard.tap(c.context.getString(R.string.KEY_EMOJI))
                c.keyboard.waitKey(c.context.getString(R.string.EMOJI_TAB_SMILEYS_PEOPLE), shown = true)
                c.shot("panel-$name")
                c.keyboard.tap(c.context.getString(R.string.EMOJI_SEARCH))
                c.keyboard.waitKey("q", shown = true)
                c.keyboard.type("cara")
                c.shot("search-$name")
            }
            for (margin in listOf("small", "medium")) {
                open(theme, margin)
                c.shot("letters-$margin-$theme")
            }
            open(theme, "large")
            c.rotate(landscape = true)
            open(theme, "large")
            c.shot("letters-land-large-$theme")
        } finally {
            c.rotate(landscape = false)
        }
    }

    private fun settings(theme: String) {
        val driver = SettingsDriver(c.device, c.context)
        // The app's own language, set per app for the es captures.
        val locales =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                c.context.getSystemService(LocaleManager::class.java).applicationLocales
            } else {
                LocaleList.getEmptyLocaleList()
            }
        val strings =
            if (locales.isEmpty) c.context else c.context.createConfigurationContext(Configuration().apply { setLocales(locales) })
        AppPrefs.of(c.context).putString(SettingsRepository.KEY_THEME, theme)
        driver.open(driver.launcherIntent())
        driver.openPage(strings.getString(R.string.SETTINGS_STYLE))
        driver.waitText(strings.getString(R.string.STYLE_TITLE))
        driver.tap(strings.getString(R.string.SETTINGS_SIDE_MARGINS))
        driver.waitText(strings.getString(R.string.SIDE_MARGIN_LARGE))
        Captures.save(c.context, "settings-dialog-$theme", driver.settledScreen(InstrumentationRegistry.getInstrumentation().uiAutomation))
        driver.tap(strings.getString(R.string.SIDE_MARGIN_LARGE))
        driver.waitText(strings.getString(R.string.SETTINGS_SIDE_MARGINS))
        Captures.save(c.context, "settings-row-$theme", driver.settledScreen(InstrumentationRegistry.getInstrumentation().uiAutomation))
        AppPrefs.of(c.context).putString(MARGIN, "none")
    }

    private companion object {
        const val MARGIN = SettingsRepository.KEY_SIDE_MARGIN

        val DEFAULTS =
            mapOf(
                SettingsRepository.KEY_PALETTE to "lino",
                SettingsRepository.KEY_HEIGHT to "normal",
                SettingsRepository.KEY_NUMBER_ROW to "false",
                EmojiRecents.KEY to "😀 🐱 🍔 ❤️ 👍"
            )
    }
}
