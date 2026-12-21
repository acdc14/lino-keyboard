package io.github.acdc14.lino.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import io.github.acdc14.lino.R
import io.github.acdc14.lino.emoji.EmojiRecents
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.Test
import org.junit.runner.RunWith

/** Verify captures for emoji search in the number row's place (049: emoji/R3 AC14, AC15); see [Captures]. */
@RunWith(AndroidJUnit4::class)
class EmojiSearchCaptureE2ETest {
    private val c = Captures()

    // One test per theme, so they can run on separate emulators.
    @Test
    fun light() = capture("light")

    @Test
    fun dark() = capture("dark")

    private fun open(theme: String, language: String, row: Boolean) = c.open(
        theme,
        language,
        mapOf(
            SettingsRepository.KEY_PALETTE to "lino",
            SettingsRepository.KEY_HEIGHT to "normal",
            SettingsRepository.KEY_NUMBER_ROW to row.toString(),
            EmojiRecents.KEY to "😀 🐱 🍔 ❤️ 👍"
        )
    )

    private fun search() {
        c.keyboard.tap(c.context.getString(R.string.KEY_EMOJI))
        c.keyboard.waitKey(c.context.getString(R.string.EMOJI_TAB_SMILEYS_PEOPLE), shown = true)
        c.keyboard.tap(c.context.getString(R.string.EMOJI_SEARCH))
        c.keyboard.waitKey("q", shown = true)
    }

    private fun capture(theme: String) {
        try {
            for (language in listOf("es", "en")) {
                for (row in listOf(true, false)) {
                    val name = "$language-${if (row) "row" else "norow"}-$theme"
                    open(theme, language, row)
                    c.shot("letters-$name")
                    search()
                    c.shot("search-empty-$name")
                    c.keyboard.type(if (language == "es") "gato" else "cat")
                    c.shot("search-results-$name")
                    c.hold("e", "search-popup-e-$name")
                    c.keyboard.tap(c.context.getString(R.string.KEY_SYMBOLS))
                    c.keyboard.waitKey("?", shown = true)
                    c.shot("search-symbols-$name")
                    open(theme, language, row)
                    search()
                    c.keyboard.type("zxq")
                    c.keyboard.waitKey(c.context.getString(R.string.EMOJI_NO_RESULTS), shown = true)
                    c.shot("search-none-$name")
                }
            }
            // The sequence of the recording, as frames: nothing may jump between them.
            open(theme, "es", row = true)
            c.shot("steps-1-letters-$theme")
            c.keyboard.tap(c.context.getString(R.string.KEY_EMOJI))
            c.keyboard.waitKey(c.context.getString(R.string.EMOJI_TAB_SMILEYS_PEOPLE), shown = true)
            c.shot("steps-2-panel-$theme")
            c.keyboard.tap(c.context.getString(R.string.EMOJI_SEARCH))
            c.keyboard.waitKey("q", shown = true)
            c.shot("steps-3-search-$theme")
            c.keyboard.tap(c.context.getString(R.string.KEY_SYMBOLS))
            c.keyboard.waitKey("?", shown = true)
            c.shot("steps-4-symbols-$theme")
            // The bottom row's ABC, not the search bar's: the search stays open.
            val abc = c.device.findObjects(By.pkg(KeyboardDriver.PACKAGE).desc(c.context.getString(R.string.KEY_LETTERS)))
                .map { it.visibleBounds }
                .maxBy { it.top }
            c.device.click(abc.centerX(), abc.centerY())
            c.keyboard.waitKey("q", shown = true)
            c.shot("steps-5-back-$theme")
            open(theme, "es", row = true)
            c.rotate(landscape = true)
            open(theme, "es", row = true)
            search()
            c.keyboard.type("gato")
            c.shot("search-land-row-$theme")
        } finally {
            c.rotate(landscape = false)
        }
    }
}
