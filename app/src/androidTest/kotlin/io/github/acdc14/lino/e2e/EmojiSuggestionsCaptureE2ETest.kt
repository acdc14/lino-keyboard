package io.github.acdc14.lino.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import io.github.acdc14.lino.settings.SettingsRepository
import java.util.regex.Pattern
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Verify captures for the strip's emoji slot (027: suggestions/R8 AC14); see [Captures]. */
@RunWith(AndroidJUnit4::class)
class EmojiSuggestionsCaptureE2ETest {
    private val c = Captures()

    /** Types [word] and waits for the strip to offer an emoji. */
    private fun offer(word: String) {
        c.keyboard.type(word)
        val offered = c.device.wait(Until.hasObject(By.pkg(KeyboardDriver.PACKAGE).desc(EMOJI)), KeyboardDriver.TIMEOUT_MS)
        assertTrue("no emoji offered for $word", offered)
    }

    /** Opens the keyboard with learning [learning], so the add icon shows only where a case asks for it. */
    private fun open(theme: String, language: String, learning: String = "off") =
        c.open(theme, language, mapOf(SettingsRepository.KEY_LEARNING to learning))

    @Test
    fun captureEmojiSlot() {
        for (theme in listOf("light", "dark")) {
            for ((language, word) in listOf("es" to "pizza", "en" to "pizza")) {
                open(theme, language)
                offer(word)
                c.shot("short-$language-$theme")
            }
            open(theme, "en")
            offer("congratulations")
            c.shot("long-en-$theme")
            // "plunder" matches the pirate flag (a ZWJ sequence) only.
            open(theme, "en")
            offer("plunder")
            c.shot("flag-en-$theme")
            // An unknown word with manual learning: the add icon (026) and the emoji side by side.
            open(theme, "es", learning = "manual")
            offer("kitty")
            c.shot("add-icon-es-$theme")
            // A field without the emoji key: no strip.
            open(theme, "es")
            c.device.findObject(By.res(KeyboardDriver.PACKAGE, "field_password")).click()
            c.device.wait(Until.findObject(By.res(KeyboardDriver.PACKAGE, "field_password").focused(true)), KeyboardDriver.TIMEOUT_MS)
            c.shot("password-es-$theme")
        }
    }

    /** The word and what tapping its emoji leaves (042: suggestions/R8 AC23). */
    @Test
    fun captureReplace() {
        open("light", "es")
        offer("pizza")
        c.shot("composing")
        c.device.findObject(By.pkg(KeyboardDriver.PACKAGE).desc(EMOJI)).click()
        assertTrue(
            "the strip still shows the emoji",
            c.device.wait(Until.gone(By.pkg(KeyboardDriver.PACKAGE).desc(EMOJI)), KeyboardDriver.TIMEOUT_MS)
        )
        c.shot("tapped")
    }

    private companion object {
        val EMOJI: Pattern = Pattern.compile("Emoji: .+")
    }
}
