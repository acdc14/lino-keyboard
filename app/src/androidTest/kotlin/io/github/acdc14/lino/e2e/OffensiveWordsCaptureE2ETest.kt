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

/** Verify captures for offensive words (039: suggestions/R10 AC6, AC7); see [Captures]. */
@RunWith(AndroidJUnit4::class)
class OffensiveWordsCaptureE2ETest {
    private val c = Captures()

    @Test
    fun captureStrip() {
        for (theme in listOf("light", "dark")) {
            c.open(theme, "es")
            c.keyboard.type("perr")
            // The typed word's slot shows the last key: its candidates are drawn with it.
            c.keyboard.key(c.context.getString(R.string.SUGGESTION_LABEL, "perr"))
            c.shot("strip-es-$theme")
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
            settings.open(settings.launcherIntent())
            // Scrolls the Typing section into view; each tap toggles, so two leave it as it was.
            repeat(2) { settings.tap(settings.string(R.string.SETTINGS_OFFENSIVE_WORDS)) }
            Captures.save(
                c.context,
                "settings-${locale.language}-$theme",
                settings.settledScreen(InstrumentationRegistry.getInstrumentation().uiAutomation)
            )
        }
    }
}
