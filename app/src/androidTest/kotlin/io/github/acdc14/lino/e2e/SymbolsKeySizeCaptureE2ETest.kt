package io.github.acdc14.lino.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.acdc14.lino.R
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.Test
import org.junit.runner.RunWith

/** Verify captures for the key size across pages under the number row (031: typing/R15 AC8); see [Captures]. */
@RunWith(AndroidJUnit4::class)
class SymbolsKeySizeCaptureE2ETest {
    @Test
    fun captureKeySizeAcrossPages() {
        val c = Captures()
        try {
            for (theme in listOf("light", "dark")) {
                for (size in listOf("low", "normal", "high", "landscape")) {
                    // Landscape ignores the setting: high shows it (typing/R11).
                    val height = if (size == "landscape") "high" else size
                    if (size == "landscape") c.device.setOrientationLeft() else c.device.setOrientationNatural()
                    c.open(theme, "es", mapOf(SettingsRepository.KEY_NUMBER_ROW to "true", SettingsRepository.KEY_HEIGHT to height))
                    pages(c, "row-$size-$theme")
                }
                c.device.setOrientationNatural()
                c.open(theme, "es", mapOf(SettingsRepository.KEY_NUMBER_ROW to "false", SettingsRepository.KEY_HEIGHT to "normal"))
                c.keyboard.tap(c.context.getString(R.string.KEY_SYMBOLS))
                c.keyboard.waitKey("?", shown = true)
                c.shot("norow-normal-$theme-symbols1")
            }
        } finally {
            c.device.setOrientationNatural()
        }
    }

    private fun pages(c: Captures, name: String) {
        c.shot("$name-letters")
        c.keyboard.tap(c.context.getString(R.string.KEY_SYMBOLS))
        c.keyboard.waitKey("?", shown = true)
        c.shot("$name-symbols1")
        c.keyboard.tap(c.context.getString(R.string.KEY_MORE_SYMBOLS))
        c.keyboard.waitKey("©", shown = true)
        c.shot("$name-symbols2")
    }
}
