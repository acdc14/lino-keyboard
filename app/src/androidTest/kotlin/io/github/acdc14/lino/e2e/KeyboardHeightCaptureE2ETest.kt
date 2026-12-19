package io.github.acdc14.lino.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.acdc14.lino.R
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.Test
import org.junit.runner.RunWith

/** Verify captures for the keyboard heights, with each keys' area height in dp (035: settings/R4 AC6); see [Captures]. */
@RunWith(AndroidJUnit4::class)
class KeyboardHeightCaptureE2ETest {
    @Test
    fun captureHeights() {
        val c = Captures()
        val heights = StringBuilder()
        try {
            for (landscape in listOf(false, true)) {
                if (landscape) c.device.setOrientationLeft() else c.device.setOrientationNatural()
                for (theme in listOf("light", "dark")) {
                    for (height in listOf("low", "normal", "high")) {
                        for (row in listOf(false, true)) {
                            val orientation = if (landscape) "land" else "port"
                            val name = "$orientation-$height-${if (row) "row" else "norow"}-$theme"
                            c.open(theme, "es", mapOf(SettingsRepository.KEY_NUMBER_ROW to "$row", SettingsRepository.KEY_HEIGHT to height))
                            heights.appendLine("$name ${keysHeightDp(c, row)} dp")
                            c.shot(name)
                            if (height == "high" && !landscape) popupAndStrip(c, name)
                        }
                    }
                }
            }
            c.note("heights", heights.toString())
        } finally {
            c.device.setOrientationNatural()
        }
    }

    /** From the first row's top to the space bar's bottom: key nodes cover their hit areas. */
    private fun keysHeightDp(c: Captures, row: Boolean): Float {
        val top = c.keyboard.key(if (row) "1" else "q").top
        val bottom = c.keyboard.key(c.context.getString(R.string.KEY_SPACE)).bottom
        return (bottom - top) / c.context.resources.displayMetrics.density
    }

    private fun popupAndStrip(c: Captures, name: String) {
        c.hold(".", "$name-dot-popup")
        c.keyboard.type("cancio")
        c.keyboard.waitKey(c.context.getString(R.string.SUGGESTION_LABEL, "canción"), shown = true)
        c.shot("$name-strip")
    }
}
