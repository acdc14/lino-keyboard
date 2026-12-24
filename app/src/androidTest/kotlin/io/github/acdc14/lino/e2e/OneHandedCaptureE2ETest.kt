package io.github.acdc14.lino.e2e

import android.view.KeyEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import io.github.acdc14.lino.R
import io.github.acdc14.lino.emoji.EmojiRecents
import io.github.acdc14.lino.ime.OneHandedMode
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Verify captures for one-handed mode (058: typing/R19 AC15); see [Captures]. Named after the window's width in dp. */
@RunWith(AndroidJUnit4::class)
class OneHandedCaptureE2ETest {
    private val c = Captures()

    @After
    fun reset() = AppPrefs.of(c.context).putString(OneHandedMode.KEY_ON, OneHandedMode.OFF)

    @Test
    fun light() = capture("light")

    @Test
    fun dark() = capture("dark")

    private fun open(theme: String, side: String, vararg prefs: Pair<String, String>) =
        c.open(theme, "es", DEFAULTS + (OneHandedMode.KEY_SIDE to side) + prefs)

    private fun capture(theme: String) {
        val width = c.context.resources.configuration.screenWidthDp
        for (side in listOf(OneHandedMode.RIGHT, OneHandedMode.LEFT)) {
            val name = "$side-$theme-$width"
            open(theme, side, SettingsRepository.KEY_NUMBER_ROW to "true")
            c.keyboard.type("gato")
            // The emoji arrives with the words, last of all the first time.
            val emoji = c.context.getString(R.string.SUGGESTION_EMOJI, "").trim()
            val full = c.device.wait(Until.hasObject(By.pkg(KeyboardDriver.PACKAGE).descStartsWith(emoji)), FIRST_LOAD_MS)
            c.shot("letters-$name")
            assertTrue("strip not full", full)
            c.keyboard.tap(c.context.getString(R.string.KEY_SYMBOLS))
            c.keyboard.waitKey("?", shown = true)
            c.shot("symbols-$name")
            for ((field, key) in listOf("field_number" to "5", "field_password" to null)) {
                c.device.findObject(By.res(KeyboardDriver.PACKAGE, field)).click()
                c.keyboard.waitKey(key ?: c.context.getString(R.string.KEY_OBSCURED), shown = true)
                c.shot("${field.removePrefix("field_")}-$name")
            }
            open(theme, side)
            c.hold(",", "menu-$name")
            c.keyboard.tap(c.context.getString(R.string.KEY_EMOJI))
            c.keyboard.waitKey(c.context.getString(R.string.EMOJI_TAB_SMILEYS_PEOPLE), shown = true)
            c.shot("panel-$name")
            c.keyboard.tap(c.context.getString(R.string.EMOJI_SEARCH))
            c.keyboard.waitKey("q", shown = true)
            c.keyboard.type("cara")
            c.shot("search-$name")
            c.device.pressKeyCode(KeyEvent.KEYCODE_BACK)
        }
    }

    private companion object {
        // A new process reads the emoji catalog: seconds on a busy emulator.
        const val FIRST_LOAD_MS = 30_000L

        val DEFAULTS =
            mapOf(
                OneHandedMode.KEY_ON to OneHandedMode.ON,
                SettingsRepository.KEY_PALETTE to "lino",
                SettingsRepository.KEY_HEIGHT to "normal",
                SettingsRepository.KEY_SIDE_MARGIN to "none",
                SettingsRepository.KEY_NUMBER_ROW to "false",
                EmojiRecents.KEY to "😀 🐱 🍔 ❤️ 👍"
            )
    }
}
