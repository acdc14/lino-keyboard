package io.github.acdc14.lino.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.acdc14.lino.R
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.Test
import org.junit.runner.RunWith

/** Verify captures for suggested corrections (044: suggestions/R12 AC17); see [Captures]. */
@RunWith(AndroidJUnit4::class)
class SuggestedCorrectionsCaptureE2ETest {
    private val c = Captures()

    private fun shot(name: String, theme: String, language: String, word: String, vararg prefs: Pair<String, String>) {
        val defaults = mapOf(SettingsRepository.KEY_AUTOCORRECT to "false", SettingsRepository.KEY_LEARNING to "off")
        c.open(theme, language, defaults + prefs)
        c.keyboard.type(word)
        // The typed word's slot shows the last key: its suggestions are drawn with it.
        c.keyboard.key(c.context.getString(R.string.SUGGESTION_LABEL, word))
        c.shot("$name-$language-$theme")
    }

    @Test
    fun captureCorrections() {
        for (theme in listOf("light", "dark")) {
            shot("two", theme, "es", "werro")
            shot("two", theme, "en", "hte")
            shot("start", theme, "es", "xertif")
            shot("start", theme, "en", "yomorr")
            shot("completion", theme, "es", "qeu")
            shot("completion", theme, "en", "jello")
            shot("add", theme, "es", "cancoin", SettingsRepository.KEY_LEARNING to "manual")
            shot("add", theme, "en", "werld", SettingsRepository.KEY_LEARNING to "manual")
            shot("pending", theme, "es", "qeu", SettingsRepository.KEY_AUTOCORRECT to "true")
            shot("pending", theme, "en", "hte", SettingsRepository.KEY_AUTOCORRECT to "true")
            shot("long", theme, "es", "xesponsabilidad")
            shot("long", theme, "en", "xnternational")
        }
    }
}
