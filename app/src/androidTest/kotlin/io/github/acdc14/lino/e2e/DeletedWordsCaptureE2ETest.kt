package io.github.acdc14.lino.e2e

import android.app.LocaleManager
import android.content.res.Configuration
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import io.github.acdc14.lino.R
import io.github.acdc14.lino.learning.LearnedWord
import io.github.acdc14.lino.learning.LearnedWordsDatabase
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.settings.SettingsRepository
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Verify captures of the Learned words screen with deleted words (043: learning/R5 AC9); see [Captures]. */
@RunWith(AndroidJUnit4::class)
class DeletedWordsCaptureE2ETest {
    private val c = Captures()
    private val words = LearnedWordsDatabase.get(c.context).words()

    @After
    fun cleanUp() = words.deleteAll()

    @Test
    fun captureDeletedWords() {
        assumeTrue("app languages", Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU)
        val locale = c.context.getSystemService(LocaleManager::class.java).applicationLocales.get(0) ?: Locale.getDefault()
        val localized = c.context.createConfigurationContext(Configuration(c.context.resources.configuration).apply { setLocale(locale) })
        val settings = SettingsDriver(c.device, localized)
        fun shot(name: String, theme: String) = Captures.save(
            c.context,
            "$name-${locale.language}-$theme",
            settings.settledScreen(InstrumentationRegistry.getInstrumentation().uiAutomation)
        )

        fun open() {
            settings.open(settings.launcherIntent())
            settings.openPage(settings.string(R.string.SETTINGS_LEARNED_WORDS))
        }

        fun dialog(name: String, theme: String) {
            settings.waitText(settings.string(R.string.LEARNED_DELETE_ALL)).click()
            settings.waitText(settings.string(R.string.ACTION_CANCEL))
            shot(name, theme)
            settings.waitText(settings.string(R.string.ACTION_CANCEL)).click()
            assertTrue(c.device.wait(Until.gone(By.text(settings.string(R.string.ACTION_CANCEL))), KeyboardDriver.TIMEOUT_MS))
        }

        for (theme in listOf("light", "dark")) {
            AppPrefs.of(c.context).putString(SettingsRepository.KEY_THEME, theme)
            words.deleteAll()
            listOf("Lino", "zorba", "zorblat").forEach { words.put(LearnedWord(it, "es", 3, 0)) }
            open()
            settings.waitText("zorblat")
            dialog("dialog-learned", theme)
            c.device.findObject(By.desc(localized.getString(R.string.A11Y_DELETE_WORD, "zorblat"))).click()
            settings.waitText(localized.getString(R.string.LEARNED_DELETED, "zorblat"))
            shot("message", theme)
            open()
            settings.waitText("zorba")
            shot("list", theme)
            dialog("dialog-both", theme)
            words.firstPage(10).forEach { words.delete(it) }
            open()
            settings.waitText(settings.string(R.string.LEARNED_EMPTY))
            shot("empty", theme)
            dialog("dialog-deleted", theme)
        }
    }
}
