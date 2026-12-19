package io.github.acdc14.lino.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.acdc14.lino.R
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Verify captures for the keyboard heights, with each keys' area height in dp (035: settings/R4 AC6); see [Captures]. */
@RunWith(AndroidJUnit4::class)
class KeyboardHeightCaptureE2ETest {
    private val c = Captures()

    // One test per orientation and theme, so they can run on separate emulators.
    @Test
    fun portraitLight() = capture(landscape = false, theme = "light")

    @Test
    fun portraitDark() = capture(landscape = false, theme = "dark")

    @Test
    fun landscapeLight() = capture(landscape = true, theme = "light")

    @Test
    fun landscapeDark() = capture(landscape = true, theme = "dark")

    private fun capture(landscape: Boolean, theme: String) {
        val orientation = if (landscape) "land" else "port"
        val heights = StringBuilder()
        try {
            c.open(theme, "es")
            c.rotate(landscape)
            for (height in listOf("low", "normal", "high")) {
                for (row in listOf(false, true)) {
                    val name = "$orientation-$height-${if (row) "row" else "norow"}-$theme"
                    c.open(theme, "es", mapOf(SettingsRepository.KEY_NUMBER_ROW to "$row", SettingsRepository.KEY_HEIGHT to height))
                    assertEquals("landscape", landscape, c.device.displayWidth > c.device.displayHeight)
                    heights.appendLine("$name ${keysHeightDp(row)} dp")
                    c.shot(name)
                    if (height == "high" && !landscape) popupAndStrip(name)
                }
            }
            c.note("heights-$orientation-$theme", heights.toString())
        } finally {
            c.rotate(landscape = false)
        }
    }

    /** From the first row's top to the space bar's bottom: key nodes cover their hit areas. */
    private fun keysHeightDp(row: Boolean): Float {
        val top = c.keyboard.key(if (row) "1" else "q").top
        val bottom = c.keyboard.key(c.context.getString(R.string.KEY_SPACE)).bottom
        return (bottom - top) / c.context.resources.displayMetrics.density
    }

    private fun popupAndStrip(name: String) {
        c.hold(".", "$name-dot-popup")
        c.keyboard.type("cancio")
        c.keyboard.waitKey(c.context.getString(R.string.SUGGESTION_LABEL, "canción"), shown = true)
        c.shot("$name-strip")
    }
}
