package io.github.acdc14.lino.e2e

import android.content.ClipData
import android.content.ClipboardManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.acdc14.lino.R
import io.github.acdc14.lino.clipboard.ClipboardPanelView
import io.github.acdc14.lino.ime.OneHandedMode
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

/** Verify captures for the clipboard panel (059: clipboard/R3 AC8); see [Captures]. Invented texts only. In the device's language. */
@RunWith(AndroidJUnit4::class)
class ClipboardCaptureE2ETest {
    private val c = Captures()

    @After
    fun reset() {
        AppPrefs.of(c.context).putString(OneHandedMode.KEY_ON, OneHandedMode.OFF)
        turnOff()
    }

    /** On the main thread, as the settings do: an open panel closes at once. */
    private fun turnOff() = InstrumentationRegistry.getInstrumentation().runOnMainSync {
        AppPrefs.of(c.context).putString(SettingsRepository.KEY_CLIPBOARD_HISTORY, "false")
    }

    @Test
    fun light() = capture("light")

    @Test
    fun dark() = capture("dark")

    private fun copy(text: String) = InstrumentationRegistry.getInstrumentation().runOnMainSync {
        c.context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("", text))
    }

    private fun openPanel() {
        c.keyboard.choose(",", text(R.string.SHORTCUT_CLIPBOARD))
        c.keyboard.waitKey(text(R.string.KEY_LETTERS), shown = true)
    }

    /** The keyboard's texts in the app's own locale. */
    private fun text(id: Int, vararg args: Any) = appLocalized(c.context).getString(id, *args)

    private fun capture(theme: String) {
        val language = appLocalized(c.context).resources.configuration.locales[0].language
        val name = "$theme-$language"
        val prefs = DEFAULTS + (SettingsRepository.KEY_CLIPBOARD_HISTORY to "true")
        c.open(theme, language, prefs)
        c.hold(",", "menu-$name")
        openPanel()
        c.shot("empty-$name")
        TEXTS.forEach {
            copy(it)
            c.keyboard.waitKey(ClipboardPanelView.oneLine(it), shown = true)
        }
        c.shot("list-$name")
        c.keyboard.tap(text(R.string.A11Y_DELETE_WORD, TEXTS.last()))
        c.keyboard.waitKey(text(R.string.EMOJI_UNDO), shown = true)
        c.shot("deleted-$name")
        if (theme == "light") {
            for (side in listOf(OneHandedMode.RIGHT, OneHandedMode.LEFT)) {
                c.open(theme, language, prefs + mapOf(OneHandedMode.KEY_ON to OneHandedMode.ON, OneHandedMode.KEY_SIDE to side))
                openPanel()
                c.shot("one-handed-$side-$name")
            }
        }
        turnOff()
    }

    private companion object {
        val TEXTS =
            listOf(
                "Nos vemos el martes",
                "Primera línea\nSegunda línea y un texto que sigue hasta cortar\nTercera línea que ya no cabe en la fila",
                "https://example.com/a/very/long/address/that/goes/on/and/on/until/it/no/longer/fits/in/two/lines/of/the/panel",
                "Calle Mayor 12, 3.º B"
            )
        val DEFAULTS =
            mapOf(
                OneHandedMode.KEY_ON to OneHandedMode.OFF,
                SettingsRepository.KEY_PALETTE to "lino",
                SettingsRepository.KEY_HEIGHT to "normal",
                SettingsRepository.KEY_SIDE_MARGIN to "none",
                SettingsRepository.KEY_NUMBER_ROW to "false"
            )
    }
}
