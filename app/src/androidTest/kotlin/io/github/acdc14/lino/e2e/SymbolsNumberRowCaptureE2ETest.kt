package io.github.acdc14.lino.e2e

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import io.github.acdc14.lino.R
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.Test
import org.junit.runner.RunWith

/** Verify captures for the symbols pages with the number row (050: typing/R15 AC12, AC13); see [Captures]. */
@RunWith(AndroidJUnit4::class)
class SymbolsNumberRowCaptureE2ETest {
    private val c = Captures()

    // One test per theme, so they can run on separate emulators.
    @Test
    fun light() = capture("light")

    @Test
    fun dark() = capture("dark")

    /** Letters → symbols → symbols2 → letters, recorded to [RECORDING] on the device. */
    @Test
    fun walk() {
        open("light", "normal")
        val record = InstrumentationRegistry.getInstrumentation().uiAutomation
            .executeShellCommand("screenrecord --time-limit $RECORD_S $RECORDING")
        try {
            pause()
            repeat(2) {
                c.keyboard.tap(c.context.getString(R.string.KEY_SYMBOLS))
                c.keyboard.waitKey("?", shown = true)
                pause()
                c.keyboard.tap(c.context.getString(R.string.KEY_MORE_SYMBOLS))
                c.keyboard.waitKey("©", shown = true)
                pause()
                c.keyboard.tap(c.context.getString(R.string.KEY_LETTERS))
                c.keyboard.waitKey("q", shown = true)
                pause()
            }
        } finally {
            // The recording ends at its time limit; the descriptor closes when it does.
            record.close()
        }
    }

    private fun open(theme: String, height: String, vararg prefs: Pair<String, String>) = c.open(
        theme,
        "es",
        mapOf(
            SettingsRepository.KEY_PALETTE to "lino",
            SettingsRepository.KEY_HEIGHT to height,
            SettingsRepository.KEY_NUMBER_ROW to "true",
            SettingsRepository.KEY_SIDE_MARGIN to "none"
        ) + prefs
    )

    private fun capture(theme: String) {
        try {
            for (height in listOf("low", "normal", "high")) {
                open(theme, height)
                pages("$height-$theme")
            }
            open(theme, "normal")
            c.rotate(landscape = true)
            open(theme, "normal")
            pages("land-$theme")
            c.rotate(landscape = false)
            open(theme, "normal")
            c.device.findObject(By.res(KeyboardDriver.PACKAGE, "field_password")).click()
            c.keyboard.waitKey(c.context.getString(R.string.KEY_SYMBOLS), shown = true)
            pages("password-$theme")
            open(theme, "normal", SettingsRepository.KEY_SIDE_MARGIN to "large")
            pages("margin-large-$theme")
            if (theme == "light") {
                open(theme, "normal")
                c.keyboard.tap(c.context.getString(R.string.KEY_EMOJI))
                c.keyboard.waitKey(c.context.getString(R.string.EMOJI_TAB_SMILEYS_PEOPLE), shown = true)
                c.keyboard.tap(c.context.getString(R.string.EMOJI_SEARCH))
                c.keyboard.waitKey("q", shown = true)
                c.shot("search-letters-$theme")
                c.keyboard.tap(c.context.getString(R.string.KEY_SYMBOLS))
                c.keyboard.waitKey("?", shown = true)
                c.shot("search-symbols1-$theme")
                c.keyboard.tap(c.context.getString(R.string.KEY_MORE_SYMBOLS))
                c.keyboard.waitKey("©", shown = true)
                c.shot("search-symbols2-$theme")
            }
        } finally {
            c.rotate(landscape = false)
        }
    }

    // Waits on the page keys: a password field hides the characters from accessibility (typing/R10).
    private fun pages(name: String) {
        c.shot("$name-letters")
        c.keyboard.tap(c.context.getString(R.string.KEY_SYMBOLS))
        c.keyboard.waitKey(c.context.getString(R.string.KEY_MORE_SYMBOLS), shown = true)
        c.shot("$name-symbols1")
        c.keyboard.tap(c.context.getString(R.string.KEY_MORE_SYMBOLS))
        c.keyboard.waitKey(c.context.getString(R.string.KEY_MORE_SYMBOLS), shown = false)
        c.shot("$name-symbols2")
    }

    /** Leaves each page on screen long enough to see it in the recording. */
    private fun pause() = SystemClock.sleep(PAUSE_MS)

    private companion object {
        const val RECORD_S = 12
        const val PAUSE_MS = 1000L
        const val RECORDING = "/data/local/tmp/walk-050.mp4"
    }
}
