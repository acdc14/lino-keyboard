package io.github.acdc14.lino.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.acdc14.lino.R
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.Test
import org.junit.runner.RunWith

/** Verify captures for the word under the cursor (068: suggestions/R13 AC13); see [Captures]. */
@RunWith(AndroidJUnit4::class)
class TappedWordCaptureE2ETest {
    private val c = Captures()

    private fun shots(theme: String, language: String, typed: String, next: String, fixed: String) {
        c.open(theme, language, mapOf(SettingsRepository.KEY_AUTOCORRECT to "false", SettingsRepository.KEY_LEARNING to "off"))
        c.keyboard.type(typed)
        c.keyboard.tap(c.context.getString(R.string.KEY_SPACE))
        c.keyboard.type(next)
        c.keyboard.waitText("field_text", "$typed $next")
        c.keyboard.tapInFirstWord("field_text")
        val suggestion = c.context.getString(R.string.SUGGESTION_LABEL, fixed)
        c.keyboard.waitKey(suggestion, shown = true)
        c.shot("inside-$language-$theme")
        c.keyboard.tap(suggestion)
        c.keyboard.waitText("field_text", "$fixed $next")
        c.shot("picked-$language-$theme")
    }

    @Test
    fun captureTappedWord() = c.keyboard.withoutSpellChecker {
        for (theme in listOf("light", "dark")) {
            shots(theme, "es", "cancoin", "nueva", "canción")
            shots(theme, "en", "wrold", "cup", "world")
        }
    }
}
