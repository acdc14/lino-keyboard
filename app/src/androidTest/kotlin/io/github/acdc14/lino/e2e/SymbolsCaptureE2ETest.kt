package io.github.acdc14.lino.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.acdc14.lino.R
import org.junit.Test
import org.junit.runner.RunWith

/** Verify captures for the symbol pages and the long-press popups (029: editing/R1 AC5, editing/R6 AC9); see [Captures]. */
@RunWith(AndroidJUnit4::class)
class SymbolsCaptureE2ETest {
    @Test
    fun captureSymbolPagesAndPopups() {
        val c = Captures()
        for (theme in listOf("light", "dark")) {
            c.open(theme, "es")
            c.hold(",", "comma-popup-es-$theme")
            c.keyboard.tap(c.context.getString(R.string.KEY_SYMBOLS))
            c.keyboard.waitKey("?", shown = true)
            c.shot("symbols1-es-$theme")
            c.hold("?", "question-popup-es-$theme")
            c.keyboard.tap(c.context.getString(R.string.KEY_MORE_SYMBOLS))
            c.keyboard.waitKey("©", shown = true)
            c.shot("symbols2-es-$theme")
            c.open(theme, "en")
            c.hold(",", "comma-popup-en-$theme")
        }
    }
}
