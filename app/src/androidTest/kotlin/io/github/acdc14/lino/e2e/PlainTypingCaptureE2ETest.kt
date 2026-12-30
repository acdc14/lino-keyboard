package io.github.acdc14.lino.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.acdc14.lino.R
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.Test
import org.junit.runner.RunWith

/** Verify captures for a field without an input type and for fragments (070: field-layouts/R1 AC4, autocorrect/R2); see [Captures]. */
@RunWith(AndroidJUnit4::class)
class PlainTypingCaptureE2ETest {
    private val c = Captures()
    private val prefs = mapOf(SettingsRepository.KEY_AUTOCORRECT to "true")

    @Test
    fun light() = capture("light")

    @Test
    fun dark() = capture("dark")

    private fun capture(theme: String) {
        val space = c.context.getString(R.string.KEY_SPACE)
        val symbols = c.context.getString(R.string.KEY_SYMBOLS)
        val letters = c.context.getString(R.string.KEY_LETTERS)
        val suggestion = c.context.getString(R.string.SUGGESTION_LABEL, "the")
        c.open(theme, "en", prefs, untyped = true)
        c.shot("terminal-open-$theme")
        c.keyboard.type("teh")
        c.keyboard.tap(space)
        c.keyboard.waitText("field_text", "teh ")
        c.shot("terminal-typed-$theme")

        c.open(theme, "en", prefs)
        c.keyboard.type("teh")
        c.keyboard.waitKey(suggestion, shown = true, KeyboardDriver.FIRST_LOAD_MS)
        c.shot("word-$theme")
        c.keyboard.tap(space)
        c.keyboard.waitText("field_text", "the ")
        for ((name, first) in listOf("digit" to "5", "tag" to "#")) {
            c.open(theme, "en", prefs)
            c.keyboard.tap(symbols)
            c.keyboard.tap(first)
            if (!c.keyboard.has("q")) c.keyboard.tap(letters)
            c.keyboard.type("teh")
            c.keyboard.waitKey(suggestion, shown = true, KeyboardDriver.FIRST_LOAD_MS)
            c.shot("$name-$theme")
            c.keyboard.tap(space)
            c.keyboard.waitText("field_text", "${first}teh ")
        }
    }
}
