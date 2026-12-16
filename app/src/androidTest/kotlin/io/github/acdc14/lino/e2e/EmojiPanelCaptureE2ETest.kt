package io.github.acdc14.lino.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.acdc14.lino.R
import io.github.acdc14.lino.emoji.EmojiRecents
import org.junit.Test
import org.junit.runner.RunWith

/** Verify captures for the emoji panel: recents separator and glyph size (032: emoji/R7, emoji/R8 AC3); see [Captures]. */
@RunWith(AndroidJUnit4::class)
class EmojiPanelCaptureE2ETest {
    @Test
    fun captureEmojiPanel() {
        val c = Captures()
        for (theme in listOf("light", "dark")) {
            for (language in listOf("es", "en")) {
                val name = "$language-$theme"
                c.open(theme, language, mapOf(EmojiRecents.KEY to "😀 🐱 🍔 ❤️ 👍"))
                c.keyboard.tap(c.context.getString(R.string.KEY_EMOJI))
                // The catalog has loaded once the category tabs show.
                c.keyboard.waitKey(c.context.getString(R.string.EMOJI_TAB_SMILEYS_PEOPLE), shown = true)
                c.shot("panel-recents-$name")
                c.keyboard.tap(c.context.getString(R.string.EMOJI_SEARCH))
                c.keyboard.waitKey("q", shown = true)
                c.keyboard.type(if (language == "es") "gato" else "cat")
                c.shot("search-$name")
                c.keyboard.tap(c.context.getString(R.string.KEY_LETTERS))
                c.keyboard.type("pizza")
                c.keyboard.waitText("field_text", "pizza")
                c.shot("strip-$name")
                c.open(theme, language, mapOf(EmojiRecents.KEY to ""))
                c.keyboard.tap(c.context.getString(R.string.KEY_EMOJI))
                c.keyboard.waitKey(c.context.getString(R.string.EMOJI_TAB_SMILEYS_PEOPLE), shown = true)
                c.shot("panel-empty-$name")
            }
        }
    }
}
