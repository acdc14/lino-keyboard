package io.github.acdc14.lino.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.acdc14.lino.R
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** Verify captures for settings contrast and system bars (036: theme/R3 AC4, settings/R7 AC3, settings/R10 AC3); see [Captures]. */
@RunWith(AndroidJUnit4::class)
class SettingsCaptureE2ETest {
    private val c = Captures()
    private val settings = SettingsDriver(c.device, c.context)

    private fun open(theme: String, palette: String) {
        AppPrefs.of(c.context).apply {
            putString(SettingsRepository.KEY_THEME, theme)
            putString(SettingsRepository.KEY_PALETTE, palette)
        }
        settings.open(settings.launcherIntent())
    }

    private fun shot(name: String) =
        Captures.save(c.context, name, settings.settledScreen(InstrumentationRegistry.getInstrumentation().uiAutomation))

    private fun shell(command: String) = c.device.executeShellCommand(command)

    private fun mainAndDialog(name: String) {
        shot("$name-main")
        settings.openStyle()
        settings.tap(settings.string(R.string.SETTINGS_THEME))
        settings.waitText(settings.string(R.string.THEME_SYSTEM))
        shot("$name-dialog")
        c.device.pressBack()
        settings.closePage()
    }

    @After
    fun restore() {
        shell("cmd uimode night no")
        shell("cmd overlay enable-exclusive --category $NAV_BUTTONS")
    }

    @Test
    fun captureBars() {
        for ((nav, overlay) in listOf("buttons" to NAV_BUTTONS, "gestures" to NAV_GESTURES)) {
            shell("cmd overlay enable-exclusive --category $overlay")
            for (system in listOf("light", "dark")) {
                shell("cmd uimode night ${if (system == "dark") "yes" else "no"}")
                for (theme in listOf("light", "dark")) {
                    open(theme, "lino")
                    mainAndDialog("bars-$nav-system_$system-theme_$theme")
                }
            }
        }
    }

    @Test
    fun captureContrast() {
        for ((theme, palette) in listOf("dark" to "lino", "light" to "slate")) {
            val name = "contrast-$palette-$theme"
            open(theme, palette)
            mainAndDialog(name)
            settings.openStyle()
            settings.openPalettes()
            shot("$name-palettes")
            settings.closePalettes()
            settings.closePage()
            settings.openPage(settings.string(R.string.SETTINGS_LEARNED_WORDS))
            settings.waitText(settings.string(R.string.LEARNED_EMPTY))
            shot("$name-learned")
            settings.closePage()
            c.open(theme, "es", mapOf(SettingsRepository.KEY_PALETTE to palette))
            c.shot("$name-keyboard")
        }
    }

    private companion object {
        const val NAV_BUTTONS = "com.android.internal.systemui.navbar.threebutton"
        const val NAV_GESTURES = "com.android.internal.systemui.navbar.gestural"
    }
}
