package io.github.acdc14.lino.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.acdc14.lino.R
import io.github.acdc14.lino.emoji.EmojiRecents
import io.github.acdc14.lino.ime.OneHandedMode
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** Verify captures for the emoji tabs in the strip's place (079: emoji/R10 AC13), in the device's language and font scale; see [Captures]. */
@RunWith(AndroidJUnit4::class)
class EmojiTabsCaptureE2ETest {
    private val c = Captures()
    private val language = c.context.resources.configuration.locales[0].language
    private val scale = (c.context.resources.configuration.fontScale * 100).toInt()

    @After
    fun reset() {
        AppPrefs.of(c.context).putString(OneHandedMode.KEY_ON, OneHandedMode.OFF)
        AppPrefs.of(c.context).putString(SettingsRepository.KEY_SIDE_MARGIN, "none")
        AppPrefs.of(c.context).putString(SettingsRepository.KEY_HEIGHT, "normal")
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            AppPrefs.of(c.context).putString(SettingsRepository.KEY_CLIPBOARD_HISTORY, "false")
        }
    }

    @Test
    fun light() = capture("light")

    @Test
    fun dark() = capture("dark")

    private fun text(id: Int) = c.context.getString(id)

    private fun openPanel(theme: String, prefs: Map<String, String> = emptyMap(), noSuggestions: Boolean = false) {
        c.open(theme, language, DEFAULTS + prefs, noSuggestions = noSuggestions)
        openPanel()
    }

    private fun openPanel() {
        c.keyboard.tap(text(R.string.KEY_EMOJI))
        // The catalog has loaded once the category tabs show.
        c.keyboard.waitKey(text(R.string.EMOJI_TAB_SMILEYS_PEOPLE), shown = true, KeyboardDriver.FIRST_LOAD_MS)
    }

    private fun capture(theme: String) {
        fun name(what: String) = "$what-$language-$theme-$scale"
        openPanel(theme)
        c.shot(name("recents"))
        c.keyboard.tap(text(R.string.EMOJI_TAB_ANIMALS_NATURE))
        c.shot(name("animals"))
        openPanel(theme, mapOf(EmojiRecents.KEY to ""))
        c.keyboard.tap(text(R.string.EMOJI_TAB_RECENTS))
        c.shot(name("empty"))
        openPanel(theme, noSuggestions = true)
        c.shot(name("no-strip"))
        for ((place, prefs) in PLACES) {
            openPanel(theme, prefs)
            c.shot(name(place))
        }
        c.open(theme, language, DEFAULTS)
        c.keyboard.choose(",", text(R.string.SHORTCUT_CLIPBOARD))
        c.keyboard.waitKey(text(R.string.KEY_LETTERS), shown = true)
        c.shot(name("clipboard"))
        c.open(theme, language, DEFAULTS)
        try {
            c.rotate(landscape = true)
            c.keyboard.waitKey("q", shown = true)
            openPanel()
            c.shot(name("landscape"))
        } finally {
            c.rotate(landscape = false)
        }
    }

    private companion object {
        val DEFAULTS =
            mapOf(
                EmojiRecents.KEY to (0x1F600..0x1F61D).joinToString(" ") { String(Character.toChars(it)) },
                SettingsRepository.KEY_CLIPBOARD_HISTORY to "true",
                SettingsRepository.KEY_ALWAYS_SUGGESTIONS to "false",
                SettingsRepository.KEY_SIDE_MARGIN to "none",
                SettingsRepository.KEY_PALETTE to "lino",
                SettingsRepository.KEY_HEIGHT to "normal",
                SettingsRepository.KEY_NUMBER_ROW to "false",
                OneHandedMode.KEY_ON to OneHandedMode.OFF
            )
        val PLACES =
            mapOf(
                "low" to mapOf(SettingsRepository.KEY_HEIGHT to "low"),
                "high" to mapOf(SettingsRepository.KEY_HEIGHT to "high"),
                "large-margin" to mapOf(SettingsRepository.KEY_SIDE_MARGIN to "large"),
                "one-handed-right" to mapOf(OneHandedMode.KEY_ON to OneHandedMode.ON, OneHandedMode.KEY_SIDE to OneHandedMode.RIGHT),
                "one-handed-left" to mapOf(OneHandedMode.KEY_ON to OneHandedMode.ON, OneHandedMode.KEY_SIDE to OneHandedMode.LEFT)
            )
    }
}
