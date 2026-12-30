package io.github.acdc14.lino.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.acdc14.lino.R
import java.util.Locale
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Verify captures of the emoji search's texts (076: emoji/R3 AC18), in the device's language and font
 * scale; see [Captures]. [failed] needs a build without the emoji list.
 */
@RunWith(AndroidJUnit4::class)
class EmojiLoadCaptureE2ETest {
    private val c = Captures()

    @Test
    fun failed() = capture("failed", R.string.EMOJI_LOAD_FAILED)

    @Test
    fun none() = capture("none", R.string.EMOJI_NO_RESULTS)

    private fun capture(name: String, text: Int) {
        val language = Locale.getDefault().language
        val scale = c.context.resources.configuration.fontScale
        for (theme in listOf("light", "dark")) {
            c.open(theme, language)
            c.keyboard.tap(c.context.getString(R.string.KEY_EMOJI))
            c.keyboard.tap(c.context.getString(R.string.EMOJI_SEARCH))
            c.keyboard.waitKey("q", shown = true)
            c.keyboard.type("zxq")
            c.keyboard.waitKey(c.context.getString(text), shown = true, KeyboardDriver.FIRST_LOAD_MS)
            c.shot("search-$name-$language-$scale-$theme")
        }
    }
}
