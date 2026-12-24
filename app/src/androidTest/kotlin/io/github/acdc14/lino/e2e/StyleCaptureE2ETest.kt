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
        c.device.executeShellCommand("wm size reset")
        c.device.setOrientationNatural()
        selectLino(c.device)
        saved("system", "lino")
        c.device.pressHome()
    }

    /** Taps the test field, empty or not, and waits for the keyboard. */
    private fun focusField() {
        val field = c.device.wait(Until.findObject(By.pkg(KeyboardDriver.PACKAGE).clazz(EDIT_TEXT)), KeyboardDriver.TIMEOUT_MS)
        assertTrue("no test field", field != null)
        field.click()
        keyboardShown()
    }

    private fun hideKeyboard() {
        c.device.pressBack()
        c.device.wait(Until.gone(By.res(KeyboardDriver.PACKAGE, "keyboard")), KeyboardDriver.TIMEOUT_MS)
    }

    /** 360 x 640 dp on the reference device (480 dpi), then back to its own size. */
    private fun small(block: () -> Unit) {
        c.device.executeShellCommand("wm size $SMALL_SIZE")
        try {
            c.device.waitForIdle()
            block()
        } finally {
            c.device.executeShellCommand("wm size reset")
            c.device.waitForIdle()
        }
    }

    /** The list keeps its scroll from portrait; its top is where the landscape drawing is. */
    private fun scrollToTop() = repeat(TOP_SWIPES) {
        c.device.swipe(
            c.device.displayWidth / 2,
            c.device.displayHeight / 4,
            c.device.displayWidth / 2,
            c.device.displayHeight - 1,
            SWIPE_STEPS
        )
    }

    // Names: the saved theme, then what is tried without saving. Once the field has the focus its caret
    // blinks and the screen never holds still: those captures don't wait for it.
    @Test
    fun captureStyleScreen() {
        selectLino(c.device)
        for (theme in listOf("light", "dark")) {
            val tried = if (theme == "light") "dark" else "light"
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

            settings.tap(s(R.string.SETTINGS_THEME))
            settings.tap(s(if (theme == "light") R.string.THEME_DARK else R.string.THEME_LIGHT))
            settings.openPalettes()
            settings.tap(s(R.string.PALETTE_GRAPHITE))
            focusField()
            c.keyboard.type("hola")
            c.shot("palettes-keyboard-$theme-tried_graphite_$tried")
            hideKeyboard()
            settings.closePalettes()
            settings.tap(s(R.string.SETTINGS_KEY_HINTS))
            focusField()
            c.shot("field-$theme-tried_graphite_$tried")

            // The tallest keyboard: High with the number row.
            settings.tap(s(R.string.SETTINGS_HEIGHT))
            settings.tap(s(R.string.HEIGHT_HIGH))
            keyboardShown()
            settings.tap(s(R.string.SETTINGS_NUMBER_ROW))
            keyboardShown()
            c.shot("field-tallest-$theme-tried_graphite_$tried")
            small {
                focusField()
                c.shot("field-tallest-360x640-$theme-tried_graphite_$tried")
            }
            c.rotate(landscape = true)
            focusField()
            c.shot("field-landscape-$theme-tried_graphite_$tried")
            hideKeyboard()
            c.rotate(landscape = false)

            c.device.pressBack()
            settings.waitText(s(R.string.STYLE_KEEP_EDITING))
            c.shot("leave-$theme-tried_graphite_$tried")
            settings.tap(s(R.string.STYLE_KEEP_EDITING))
            settings.saveStyle()
            c.shot("saved-$theme-now_graphite_$tried")
            c.device.pressBack()
            settings.waitText(s(R.string.SETTINGS_STYLE))
            shot("main-after-save-$theme-now_graphite_$tried")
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
            shot("drawing-palettes-$theme-tried_clay")
            settings.closePalettes()
            settings.tap(s(R.string.SETTINGS_NUMBER_ROW))
            shot("drawing-$theme-tried_clay_number_row")
            settings.tap(s(R.string.SETTINGS_HEIGHT))
            settings.tap(s(R.string.HEIGHT_HIGH))
            shot("drawing-tallest-$theme-tried_clay")
            small { shot("drawing-tallest-360x640-$theme-tried_clay") }
            c.rotate(landscape = true)
            settings.waitText(s(R.string.STYLE_TITLE))
            scrollToTop()
            shot("drawing-landscape-$theme-tried_clay")
            c.rotate(landscape = false)
            settings.tap(s(R.string.STYLE_DISCARD))
            c.device.pressBack()
        }
    }

    private companion object {
        const val TOP_SWIPES = 3
        const val SWIPE_STEPS = 10
        const val EDIT_TEXT = "android.widget.EditText"

        // 360 x 640 dp at the reference device's 480 dpi.
        const val SMALL_SIZE = "1080x1920"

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
