package io.github.acdc14.lino.e2e

import android.app.LocaleManager
import android.content.res.Configuration
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.acdc14.lino.R
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.settings.SettingsRepository
import java.util.Locale
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Verify evidence for the automatic return to the letters (040: editing/R7 AC10, settings/R3 AC9); see [Captures]. */
@RunWith(AndroidJUnit4::class)
class BackToLettersCaptureE2ETest {
    private val c = Captures()

    /** Types a sentence with the pages returning by themselves, for a screen recording made from outside. */
    @Test
    fun typeSentence() {
        c.open("light", "es")
        val k = c.keyboard
        val space = c.context.getString(R.string.KEY_SPACE)
        val symbols = c.context.getString(R.string.KEY_SYMBOLS)
        k.type("hola,")
        k.tap(space)
        k.tap(symbols)
        k.hold("?")
        k.waitKey("q", shown = true)
        k.type("qu")
        k.hold("e")
        k.tap(space)
        k.type("tal")
        k.tap(symbols)
        k.tap("?")
        k.tap(space)
        k.waitKey("q", shown = true)
        k.tap(symbols)
        k.tap("5")
        k.tap(space)
        k.tap(c.context.getString(R.string.KEY_MORE_SYMBOLS))
        k.tap(c.context.getString(R.string.CURRENCY_EURO))
        k.tap(space)
        k.waitKey("q", shown = true)
        k.tap("y")
        k.tap(space)
        k.tap(symbols)
        k.type("10")
        k.waitText("field_text", "hola, ¿qué tal? 5 € y 10")
    }

    @Test
    fun captureSettings() {
        assumeTrue("app languages", Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
        // The app's own language, if one is set: the instrumentation's resources don't always follow it.
        val locale = c.context.getSystemService(LocaleManager::class.java).applicationLocales.get(0) ?: Locale.getDefault()
        val localized = c.context.createConfigurationContext(Configuration(c.context.resources.configuration).apply { setLocale(locale) })
        val settings = SettingsDriver(c.device, localized)
        for (theme in listOf("light", "dark")) {
            AppPrefs.of(c.context).putString(SettingsRepository.KEY_THEME, theme)
            settings.open(settings.launcherIntent())
            // Past the row and back up to it, so its hint shows too; each tap toggles, so two leave it as it was.
            for (row in listOf(R.string.SETTINGS_CURSOR_GESTURE, R.string.SETTINGS_BACK_TO_LETTERS)) {
                repeat(2) { settings.tap(settings.string(row)) }
            }
            Captures.save(
                c.context,
                "settings-${locale.language}-$theme",
                settings.settledScreen(InstrumentationRegistry.getInstrumentation().uiAutomation)
            )
        }
    }
}
