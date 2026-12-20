package io.github.acdc14.lino.e2e

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import io.github.acdc14.lino.R
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Verify evidence for the strip always visible (041: suggestions/R11 AC10, AC11, AC13); see [Captures].
 * One test per theme and orientation, so they can run on separate emulators.
 */
@RunWith(AndroidJUnit4::class)
class StripVisibilityCaptureE2ETest {
    private val c = Captures()

    @Test
    fun portraitLight() = portrait("light")

    @Test
    fun portraitDark() = portrait("dark")

    @Test
    fun landscape() = try {
        for (theme in listOf("light", "dark")) {
            c.open(theme, "es", mapOf(SettingsRepository.KEY_NUMBER_ROW to "true", SettingsRepository.KEY_HEIGHT to "normal"))
            c.rotate(landscape = true)
            c.keyboard.key("q")
            c.shot("open-land-row-$theme")
        }
    } finally {
        c.rotate(landscape = false)
    }

    /** Each height, number row off and on: at opening, with three words and an emoji, and the symbols page. */
    private fun portrait(theme: String) {
        for (height in listOf("low", "normal", "high")) {
            for (row in listOf(false, true)) {
                val name = "$height-${if (row) "row" else "norow"}-$theme"
                c.open(theme, "es", mapOf(SettingsRepository.KEY_NUMBER_ROW to "$row", SettingsRepository.KEY_HEIGHT to height))
                c.shot("open-$name")
                c.keyboard.type("gato")
                // The emoji arrives with the words, last of all the first time.
                val emoji = c.context.getString(R.string.SUGGESTION_EMOJI, "").trim()
                c.device.wait(Until.hasObject(By.pkg(KeyboardDriver.PACKAGE).descStartsWith(emoji)), KeyboardDriver.TIMEOUT_MS)
                c.shot("words-$name")
                c.keyboard.tap(c.context.getString(R.string.KEY_SYMBOLS))
                c.keyboard.waitKey("?", shown = true)
                c.shot("symbols-$name")
            }
        }
    }

    /** Open, type, switch fields, close and reopen, for a screen recording made from outside; the pauses only show each step. */
    @Test
    fun typeAndSwitchFields() {
        for (theme in listOf("light", "dark")) {
            c.open(theme, "es")
            pause()
            type("zzq ")
            type("cancio")
            c.keyboard.waitKey(c.context.getString(R.string.SUGGESTION_LABEL, "canción"), shown = true)
            type(" hola")
            pause()
            focus("field_email")
            pause()
            c.device.pressBack()
            pause()
            focus("field_text")
            pause()
        }
    }

    private fun pause() = SystemClock.sleep(STEP_MS)

    /** Types [text], tapping the space key for spaces. */
    private fun type(text: String) =
        text.forEach { c.keyboard.tap(if (it == ' ') c.context.getString(R.string.KEY_SPACE) else it.toString()) }

    private fun focus(id: String) {
        c.device.findObject(By.res(KeyboardDriver.PACKAGE, id)).click()
        c.device.wait(Until.findObject(By.res(KeyboardDriver.PACKAGE, id).focused(true)), KeyboardDriver.TIMEOUT_MS)
    }

    private companion object {
        const val STEP_MS = 800L
    }
}
