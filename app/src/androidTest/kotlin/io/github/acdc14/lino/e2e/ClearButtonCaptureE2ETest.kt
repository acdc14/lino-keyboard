package io.github.acdc14.lino.e2e

import android.content.ClipData
import android.content.ClipboardManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.acdc14.lino.R
import io.github.acdc14.lino.emoji.EmojiRecents
import io.github.acdc14.lino.ime.LongPressDelay
import io.github.acdc14.lino.ime.OneHandedMode
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** Verify captures for the clear button of both panels (063: emoji/R9 AC7); see [Captures]. Invented texts only. In the device's language. */
@RunWith(AndroidJUnit4::class)
class ClearButtonCaptureE2ETest {
    private val c = Captures()
    private val scale = (c.context.resources.configuration.fontScale * 100).toInt()

    @After
    fun reset() {
        AppPrefs.of(c.context).putString(OneHandedMode.KEY_ON, OneHandedMode.OFF)
        AppPrefs.of(c.context).putString(SettingsRepository.KEY_SIDE_MARGIN, "none")
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            AppPrefs.of(c.context).putString(SettingsRepository.KEY_CLIPBOARD_HISTORY, "false")
        }
    }

    @Test
    fun light() = capture("light")

    @Test
    fun dark() = capture("dark")

    private fun text(id: Int) = c.context.getString(id)

    private fun openEmoji() {
        c.keyboard.tap(text(R.string.KEY_EMOJI))
        // The catalog has loaded once the category tabs show.
        c.keyboard.waitKey(text(R.string.EMOJI_TAB_SMILEYS_PEOPLE), shown = true)
    }

    private fun openClipboard() {
        c.keyboard.choose(",", text(R.string.SHORTCUT_CLIPBOARD))
        c.keyboard.waitKey(text(R.string.KEY_LETTERS), shown = true)
        for (line in TEXTS) {
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                c.context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("", line))
            }
            c.keyboard.waitKey(line, shown = true)
        }
    }

    private fun capture(theme: String) {
        val language = c.context.resources.configuration.locales[0].language
        val panels =
            listOf(
                Triple("emoji", R.string.EMOJI_CLEAR_RECENTS, ::openEmoji),
                Triple("clipboard", R.string.CLIPBOARD_CLEAR, ::openClipboard)
            )
        for ((panel, label, openPanel) in panels) {
            val name = "$panel-$language-$theme-$scale"
            val clear = text(label)
            c.open(theme, language, DEFAULTS)
            openPanel()
            c.shot("$name-1-clear")
            c.keyboard.tap(clear)
            c.shot("$name-2-hint")
            c.keyboard.hold(clear)
            c.keyboard.waitKey(text(R.string.EMOJI_UNDO), shown = true)
            c.shot("$name-3-undo")
            c.keyboard.tap(text(R.string.EMOJI_UNDO))
            // On a slow device the hold may end during the capture: nothing after it needs the list.
            c.press(clear, "$name-4-pressed")
            for ((place, prefs) in PLACES) {
                c.open(theme, language, DEFAULTS + prefs)
                openPanel()
                c.keyboard.tap(clear)
                c.shot("$name-5-hint-$place")
            }
        }
    }

    private companion object {
        val TEXTS = listOf("Nos vemos el martes", "Compra pan, leche y dos manzanas", "Calle Mayor 12, 3.º B")
        val DEFAULTS =
            mapOf(
                EmojiRecents.KEY to (0x1F600..0x1F61D).joinToString(" ") { String(Character.toChars(it)) },
                SettingsRepository.KEY_CLIPBOARD_HISTORY to "true",
                SettingsRepository.KEY_LONG_PRESS to LongPressDelay.LONG.name.lowercase(),
                SettingsRepository.KEY_SIDE_MARGIN to "none",
                SettingsRepository.KEY_PALETTE to "lino",
                SettingsRepository.KEY_HEIGHT to "normal",
                SettingsRepository.KEY_NUMBER_ROW to "false",
                OneHandedMode.KEY_ON to OneHandedMode.OFF
            )
        val PLACES =
            mapOf(
                "one-handed" to mapOf(OneHandedMode.KEY_ON to OneHandedMode.ON, OneHandedMode.KEY_SIDE to OneHandedMode.RIGHT),
                "large-margin" to mapOf(SettingsRepository.KEY_SIDE_MARGIN to "large")
            )
    }
}
