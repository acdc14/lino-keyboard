package io.github.acdc14.lino.e2e

import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.os.Build
import android.os.LocaleList
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import io.github.acdc14.lino.R
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Verify captures of the style screen (054: settings/R11, R12, R13); see [Captures]. Runs in the app's locale. */
@RunWith(AndroidJUnit4::class)
class StyleCaptureE2ETest {
    private val c = Captures()
    private val strings = localized(c.context)
    private val settings = SettingsDriver(c.device, strings)

    private fun s(id: Int) = strings.getString(id)

    private fun shot(name: String) =
        Captures.save(c.context, name, settings.settledScreen(InstrumentationRegistry.getInstrumentation().uiAutomation))

    private fun saved(theme: String, palette: String) {
        AppPrefs.of(c.context).apply {
            putString(SettingsRepository.KEY_THEME, theme)
            putString(SettingsRepository.KEY_PALETTE, palette)
            putString(SettingsRepository.KEY_NUMBER_ROW, "false")
            putString(SettingsRepository.KEY_HEIGHT, "normal")
        }
    }

    private fun keyboardShown() {
        assertTrue(
            "keyboard not shown",
            c.device.wait(Until.hasObject(By.res(KeyboardDriver.PACKAGE, "keyboard")), KeyboardDriver.TIMEOUT_MS)
        )
    }

    @After
    fun restore() {
        c.device.setOrientationNatural()
        selectLino(c.device)
        saved("system", "lino")
        c.device.pressHome()
    }

    @Test
    fun captureStyleScreen() {
        selectLino(c.device)
        for (theme in listOf("light", "dark")) {
            saved(theme, "lino")
            settings.open(settings.launcherIntent())
            settings.show(s(R.string.SETTINGS_STYLE))
            shot("main-$theme")
            settings.openStyle()
            shot("style-$theme")
            settings.tap(s(R.string.SETTINGS_KEY_POPUP))
            shot("style-end-$theme")
            settings.tap(s(R.string.STYLE_DISCARD))
            settings.waitText(s(R.string.STYLE_DISCARDED))
            shot("discarded-$theme")

            // Unsaved: the other theme and Graphite, tried in the test field.
            settings.tap(s(R.string.SETTINGS_THEME))
            settings.tap(s(if (theme == "light") R.string.THEME_DARK else R.string.THEME_LIGHT))
            settings.openPalettes()
            settings.tap(s(R.string.PALETTE_GRAPHITE))
            shot("palettes-$theme")
            settings.closePalettes()
            settings.tap(s(R.string.SETTINGS_KEY_HINTS))
            settings.tap(s(R.string.STYLE_FIELD))
            keyboardShown()
            c.keyboard.type("hola")
            // The caret blinks from here on: the screen never holds still.
            c.shot("field-$theme")
            c.device.pressBack()
            c.device.wait(Until.gone(By.res(KeyboardDriver.PACKAGE, "keyboard")), KeyboardDriver.TIMEOUT_MS)
            c.device.pressBack()
            settings.waitText(s(R.string.STYLE_KEEP_EDITING))
            c.shot("leave-$theme")
            settings.tap(s(R.string.STYLE_KEEP_EDITING))
            settings.saveStyle()
            c.shot("saved-$theme")
            c.device.pressBack()
            settings.waitText(s(R.string.SETTINGS_STYLE))
            shot("main-after-save-$theme")
        }
    }

    @Test
    fun captureDrawing() {
        val other =
            c.device.executeShellCommand("ime list -s").lines().map { it.trim() }.firstOrNull { it.isNotEmpty() && it != LINO_ID }
        assertTrue("no other keyboard to choose", other != null)
        c.device.executeShellCommand("ime set $other")
        for (theme in listOf("light", "dark")) {
            saved(theme, "lino")
            settings.open(settings.launcherIntent())
            settings.openStyle()
            shot("drawing-$theme")
            settings.openPalettes()
            settings.tap(s(R.string.PALETTE_CLAY))
            settings.closePalettes()
            settings.tap(s(R.string.SETTINGS_NUMBER_ROW))
            shot("drawing-changed-$theme")
            c.rotate(landscape = true)
            settings.waitText(s(R.string.STYLE_TITLE))
            // The list keeps its scroll from portrait; the drawing is at its top.
            repeat(TOP_SWIPES) {
                c.device.swipe(
                    c.device.displayWidth / 2,
                    c.device.displayHeight / 4,
                    c.device.displayWidth / 2,
                    c.device.displayHeight - 1,
                    SWIPE_STEPS
                )
            }
            shot("drawing-landscape-$theme")
            c.rotate(landscape = false)
            settings.tap(s(R.string.STYLE_DISCARD))
            c.device.pressBack()
        }
    }

    private companion object {
        const val TOP_SWIPES = 3
        const val SWIPE_STEPS = 10

        fun localized(context: Context): Context {
            val locales =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.getSystemService(LocaleManager::class.java).applicationLocales
                } else {
                    LocaleList.getEmptyLocaleList()
                }
            return if (locales.isEmpty) context else context.createConfigurationContext(Configuration().apply { setLocales(locales) })
        }
    }
}
