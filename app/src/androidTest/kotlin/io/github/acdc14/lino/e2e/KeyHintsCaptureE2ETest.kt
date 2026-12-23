package io.github.acdc14.lino.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import io.github.acdc14.lino.R
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.Test
import org.junit.runner.RunWith

/** Verify captures for the key hints and the digits on long-press (047: editing/R9 AC8); see [Captures]. */
@RunWith(AndroidJUnit4::class)
class KeyHintsCaptureE2ETest {
    private val c = Captures()

    // One test per theme, so they can run on separate emulators.
    @Test
    fun light() = capture("light")

    @Test
    fun dark() = capture("dark")

    private fun capture(theme: String) {
        fun open(vararg prefs: Pair<String, String>) = c.open(theme, "es", DEFAULTS + prefs)
        try {
            open(SettingsRepository.KEY_PALETTE to "graphite")
            c.shot("letters-graphite-$theme")
            punctuation(theme)
            open()
            c.shot("letters-$theme")
            for (key in listOf("q", "e", "u", "i", "o", "p")) c.hold(key, "popup-$key-$theme")
            pages(theme)
            fields(theme)
            for (height in listOf("low", "high")) {
                open(SettingsRepository.KEY_HEIGHT to height)
                c.shot("letters-$height-$theme")
            }
            open(SettingsRepository.KEY_NUMBER_ROW to "true")
            c.shot("letters-row-$theme")
            open(FIRST to "numbers")
            c.shot("letters-numbers-$theme")
            for (key in listOf("e", "o")) c.hold(key, "popup-numbers-$key-$theme")
            open()
            c.rotate(landscape = true)
            open()
            c.shot("letters-land-$theme")
            c.rotate(landscape = false)
            // 328 dp at the reference density: the width 048's widest margins leave.
            c.device.executeShellCommand("wm size 984x2400")
            open()
            c.shot("letters-328-$theme")
        } finally {
            c.device.executeShellCommand("wm size reset")
            c.rotate(landscape = false)
        }
    }

    /** The pages with "…", ";" and "+" in the other palette (053: editing/R9 AC10). */
    private fun punctuation(theme: String) {
        c.keyboard.tap(c.context.getString(R.string.KEY_SYMBOLS))
        c.keyboard.waitKey("?", shown = true)
        c.shot("symbols1-graphite-$theme")
        c.device.findObject(By.res(KeyboardDriver.PACKAGE, "field_phone")).click()
        c.keyboard.waitKey("#", shown = true)
        c.shot("phone-graphite-$theme")
    }

    private fun pages(theme: String) {
        c.keyboard.tap(c.context.getString(R.string.KEY_SHIFT))
        c.shot("letters-shift-$theme")
        c.keyboard.tap(c.context.getString(R.string.KEY_SYMBOLS))
        c.keyboard.waitKey("?", shown = true)
        c.shot("symbols1-$theme")
        c.keyboard.tap(c.context.getString(R.string.KEY_MORE_SYMBOLS))
        c.keyboard.waitKey("©", shown = true)
        c.shot("symbols2-$theme")
    }

    private fun fields(theme: String) {
        for ((field, key) in listOf("email" to "@", "password" to null, "phone" to "#")) {
            c.device.findObject(By.res(KeyboardDriver.PACKAGE, "field_$field")).click()
            // A password field's keys have no readable label.
            key?.let { c.keyboard.waitKey(it, shown = true) }
            c.shot("$field-$theme")
        }
    }

    private companion object {
        /** The setting's key, as text: the same captures run on the build before it existed. */
        const val FIRST = "long_press_first"

        val DEFAULTS =
            mapOf(
                SettingsRepository.KEY_PALETTE to "lino",
                SettingsRepository.KEY_HEIGHT to "normal",
                SettingsRepository.KEY_NUMBER_ROW to "false",
                FIRST to "accents"
            )
    }
}
