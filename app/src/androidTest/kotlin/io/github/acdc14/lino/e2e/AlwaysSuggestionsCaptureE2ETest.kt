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

/** Verify captures for suggestions in fields that ask for none (078: suggestions/R14 AC13); see [Captures]. */
@RunWith(AndroidJUnit4::class)
class AlwaysSuggestionsCaptureE2ETest {
    private val c = Captures()

    @Test
    fun captureField() {
        val words = mapOf("en" to ("beautif" to "beautiful"), "es" to ("cancio" to "canción"))
        for ((language, word) in words) {
            for (theme in listOf("light", "dark")) {
                for (on in listOf(false, true)) {
                    c.open(theme, language, mapOf(SettingsRepository.KEY_ALWAYS_SUGGESTIONS to "$on"), noSuggestions = true)
                    c.keyboard.type(word.first)
                    if (on) {
                        val suggestion = c.context.getString(R.string.SUGGESTION_LABEL, word.second)
                        c.keyboard.waitKey(suggestion, shown = true, KeyboardDriver.FIRST_LOAD_MS)
                    }
                    c.shot("field-$language-${if (on) "on" else "off"}-$theme")
                }
            }
        }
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
            AppPrefs.of(c.context).putString(SettingsRepository.KEY_ALWAYS_SUGGESTIONS, "false")
            settings.open(settings.launcherIntent())
            // The first tap scrolls the row into view and turns it on, the second one off again.
            for (state in listOf("on", "off")) {
                settings.tap(settings.string(R.string.SETTINGS_ALWAYS_SUGGESTIONS))
                Captures.save(
                    c.context,
                    "settings-${locale.language}-$state-$theme",
                    settings.settledScreen(InstrumentationRegistry.getInstrumentation().uiAutomation)
                )
            }
        }
    }
}
