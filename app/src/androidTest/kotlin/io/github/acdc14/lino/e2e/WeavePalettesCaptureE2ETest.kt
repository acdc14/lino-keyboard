package io.github.acdc14.lino.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.acdc14.lino.R
import io.github.acdc14.lino.emoji.EmojiRecents
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Verify captures of the linen texture setting and the four new palettes (055: theme/R2 AC6, theme/R8 AC5,
 * settings/R3 AC22); see [Captures]. [settings] runs in the app's locale.
 */
@RunWith(AndroidJUnit4::class)
class WeavePalettesCaptureE2ETest {
    private val c = Captures()

    private fun open(theme: String, palette: String, weave: Boolean, numberRow: Boolean) = c.open(
        theme,
        "es",
        mapOf(
            SettingsRepository.KEY_PALETTE to palette,
            SettingsRepository.KEY_LINEN_TEXTURE to weave.toString(),
            SettingsRepository.KEY_NUMBER_ROW to numberRow.toString(),
            SettingsRepository.KEY_HEIGHT to "normal",
            SettingsRepository.KEY_POPUP to "true",
            EmojiRecents.KEY to "😀 🐱 🍔 ❤️ 👍"
        )
    )

    /** Types "hol" and waits until the field shows it: the last key has been handled. */
    private fun typeWord() {
        c.keyboard.type("hol")
        c.keyboard.waitText("field_text", "hol")
    }

    private fun emoji() {
        c.keyboard.tap(c.context.getString(R.string.KEY_EMOJI))
        c.keyboard.waitKey(c.context.getString(R.string.EMOJI_TAB_SMILEYS_PEOPLE), shown = true)
    }

    private fun search() {
        c.keyboard.tap(c.context.getString(R.string.EMOJI_SEARCH))
        c.keyboard.waitKey("q", shown = true)
    }

    @After
    fun restore() {
        c.device.executeShellCommand("wm size reset")
        AppPrefs.of(c.context).apply {
            putString(SettingsRepository.KEY_PALETTE, "lino")
            putString(SettingsRepository.KEY_THEME, "system")
            putString(SettingsRepository.KEY_LINEN_TEXTURE, "true")
            putString(SettingsRepository.KEY_NUMBER_ROW, "false")
        }
        c.device.pressHome()
    }

    /** theme/R2 AC6: each new palette, letters with the number row and a full strip, both popups, the emoji panel. */
    @Test
    fun palettes() {
        for (palette in NEW) {
            for (theme in THEMES) {
                val name = "$palette-$theme"
                open(theme, palette, weave = true, numberRow = true)
                typeWord()
                c.shot("palettes-letters-$name")
                c.hold("s", "palettes-key-popup-$name")
                c.hold("e", "palettes-long-press-$name")
                emoji()
                c.shot("palettes-emoji-$name")
            }
        }
    }

    /** theme/R8 AC5: on and off, letters with the strip, the emoji panel and emoji search. */
    @Test
    fun weave() {
        for (palette in listOf("lino", "graphite", "ink")) {
            for (theme in THEMES) {
                for (weave in listOf(true, false)) {
                    val name = "$palette-$theme-${if (weave) "on" else "off"}"
                    open(theme, palette, weave, numberRow = false)
                    typeWord()
                    c.shot("weave-letters-$name")
                    emoji()
                    c.shot("weave-emoji-$name")
                    search()
                    c.keyboard.type("gato")
                    c.shot("weave-search-$name")
                }
            }
        }
    }

    /** theme/R2 AC6 and settings/R3 AC22: the style screen in each new palette, the palette page, the row at 360 dp. */
    @Test
    fun settings() {
        val strings = appLocalized(c.context)
        val settings = SettingsDriver(c.device, strings)
        val locale = strings.resources.configuration.locales[0].language
        selectLino(c.device)
        for (theme in THEMES) {
            for (palette in listOf("lino") + NEW) {
                AppPrefs.of(c.context).apply {
                    putString(SettingsRepository.KEY_THEME, theme)
                    putString(SettingsRepository.KEY_PALETTE, palette)
                    putString(SettingsRepository.KEY_LINEN_TEXTURE, "true")
                }
                settings.open(settings.launcherIntent())
                settings.openStyle()
                shot(settings, "settings-style-$palette-$theme-$locale")
                if (palette == "lino") {
                    settings.openPalettes()
                    shot(settings, "palettes-page-$theme-$locale")
                    settings.show(strings.getString(R.string.PALETTE_INK))
                    shot(settings, "palettes-page-end-$theme-$locale")
                    settings.closePalettes()
                    c.device.executeShellCommand("wm size $SMALL_SIZE")
                    c.device.waitForIdle()
                    settings.show(strings.getString(R.string.SETTINGS_LINEN_TEXTURE))
                    shot(settings, "settings-row-360x640-$theme-$locale")
                    settings.tap(strings.getString(R.string.SETTINGS_LINEN_TEXTURE))
                    shot(settings, "settings-row-360x640-off-$theme-$locale")
                    c.device.executeShellCommand("wm size reset")
                    c.device.waitForIdle()
                    settings.tap(strings.getString(R.string.STYLE_DISCARD))
                }
                c.device.pressBack()
            }
        }
    }

    private fun shot(settings: SettingsDriver, name: String) =
        Captures.save(c.context, name, settings.settledScreen(InstrumentationRegistry.getInstrumentation().uiAutomation))

    private companion object {
        val NEW = listOf("plum", "moss", "cobalt", "ink")
        val THEMES = listOf("light", "dark")

        // 360 x 640 dp at the reference device's 480 dpi.
        const val SMALL_SIZE = "1080x1920"
    }
}
