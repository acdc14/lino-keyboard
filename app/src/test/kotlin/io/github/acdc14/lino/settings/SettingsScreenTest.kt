package io.github.acdc14.lino.settings

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.learning.FakeLearnedWords
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.suggest.SuggestFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h740dp-xxhdpi")
class SettingsScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<SettingsActivity>()

    @Test
    fun `state survives recreation`() {
        // The real activity: its saved state is what rotation and process death restore.
        rule.onNodeWithText("Key sound").performScrollTo().performClick()
        rule.onNode(isDialog()).assertIsDisplayed()
        rule.activityRule.scenario.recreate()
        rule.onNode(isDialog()).assertIsDisplayed()
        rule.onNodeWithText("Close").performClick()
        // Still scrolled down to the feedback section.
        rule.onNodeWithText("Key sound").assertIsDisplayed()
    }

    @Test
    fun `offensive words switch`() {
        val row = hasText("Suggest offensive words") and hasText("They appear in the suggestion bar. Autocorrect never uses them.")
        rule.onNode(row).performScrollTo().assertIsOff()
        val above = rule.onNodeWithText("Autocorrect").getUnclippedBoundsInRoot()
        val below = rule.onNodeWithText("Double space types a period").getUnclippedBoundsInRoot()
        val own = rule.onNode(row).getUnclippedBoundsInRoot()
        assertTrue(own.top >= above.bottom && own.bottom <= below.top)
        rule.onNode(row).performClick().assertIsOn()
        // Stored: the keyboard reads it at its next show.
        assertTrue(SuggestFixtures.harness().service.suggestions.offensiveWords)
    }

    @Test
    fun `always suggestions switch`() {
        val hint =
            "Also in fields where the app turns them off, with autocorrect if it’s on. Nothing you type there is learned. Never in passwords."
        val row = hasText("Always show suggestions") and hasText(hint)
        rule.onNode(row).performScrollTo().assertIsOff()
        val above = rule.onNodeWithText("Suggest offensive words").getUnclippedBoundsInRoot()
        val below = rule.onNodeWithText("Double space types a period").getUnclippedBoundsInRoot()
        val own = rule.onNode(row).getUnclippedBoundsInRoot()
        assertTrue(own.top >= above.bottom && own.bottom <= below.top)
        rule.onNode(row).performClick().assertIsOn()
        assertEquals("true", AppPrefs.of(rule.activity).string(SettingsRepository.KEY_ALWAYS_SUGGESTIONS))
    }

    @Test
    fun `notices show the dictionary attribution`() = assertAttribution("Open-source notices")

    @Test
    @Config(qualifiers = "es")
    fun `notices show the dictionary attribution in Spanish`() = assertAttribution("Avisos de código abierto")

    private fun assertAttribution(page: String) {
        rule.onNodeWithText(page).performScrollTo().performClick()
        val list = rule.onNode(hasScrollToIndexAction())
        // The page's entries are one semantics node each: name, attribution, license.
        for (language in listOf("en", "es")) {
            val name = "AOSP LatinIME word list ($language)"
            list.performScrollToNode(hasText(name))
            rule.onNodeWithText(name).assert(
                hasText("Copyright (c) 2008, The Android Open Source Project") and
                    hasText("Includes Dictionaries © Lexiteria LLC. Used by permission.") and hasText("Apache License 2.0")
            )
        }
        val plain = "FlorisBoard"
        list.performScrollToNode(hasText(plain, substring = true))
        val texts = rule.onNodeWithText(plain, substring = true).fetchSemanticsNode().config[SemanticsProperties.Text]
        assertEquals("$texts", 2, texts.size)
    }

    @Test
    fun `clipboard history switch`() =
        assertClipboardSwitch("Clipboard history", "Hold the comma to insert texts you copied", "Learned words")

    @Test
    @Config(qualifiers = "es")
    fun `clipboard history switch in Spanish`() =
        assertClipboardSwitch("Historial del portapapeles", "Mantén pulsada la coma para insertar textos copiados", "Palabras aprendidas")

    private fun assertClipboardSwitch(title: String, hint: String, aboveTitle: String) {
        val row = hasText(title) and hasText(hint, substring = true)
        rule.onNode(row).performScrollTo().assertIsOff()
        val above = rule.onNodeWithText(aboveTitle).getUnclippedBoundsInRoot()
        assertTrue(rule.onNode(row).getUnclippedBoundsInRoot().top >= above.bottom)
        rule.onNode(row).performClick().assertIsOn()
        assertEquals("true", AppPrefs.of(rule.activity).string(SettingsRepository.KEY_CLIPBOARD_HISTORY))
        rule.onNode(row).performClick().assertIsOff()
        assertEquals("false", AppPrefs.of(rule.activity).string(SettingsRepository.KEY_CLIPBOARD_HISTORY))
    }

    @Test
    fun `glide typing switch`() = assertGlideSwitch(
        "Glide typing",
        "Slide across the letters to write a word. Not in passwords, email or web addresses.",
        "Move cursor with space"
    )

    @Test
    @Config(qualifiers = "es")
    fun `glide typing switch in Spanish`() = assertGlideSwitch(
        "Escritura deslizando",
        "Desliza el dedo por las letras para escribir una palabra. No funciona en contraseñas, correos ni direcciones web.",
        "Mover el cursor con el espacio"
    )

    private fun assertGlideSwitch(title: String, hint: String, belowTitle: String) {
        val row = hasText(title) and hasText(hint)
        rule.onNode(row).performScrollTo().assertIsOn()
        val below = rule.onNodeWithText(belowTitle).getUnclippedBoundsInRoot()
        assertTrue(rule.onNode(row).getUnclippedBoundsInRoot().bottom <= below.top)
        rule.onNode(row).performClick().assertIsOff()
        assertEquals("false", AppPrefs.of(rule.activity).string(SettingsRepository.KEY_GLIDE_TYPING))
        rule.onNode(row).performClick().assertIsOn()
        assertEquals("true", AppPrefs.of(rule.activity).string(SettingsRepository.KEY_GLIDE_TYPING))
    }

    @Test
    fun `learning mode choice`() {
        val row = "Learn new words"
        rule.onNodeWithText(row).performScrollTo()
        rule.onNode(hasText(row) and hasText("Off")).assertIsDisplayed()
        for ((label, manualAdd) in listOf("Manual" to true, "Automatic" to true, "Off" to false)) {
            rule.onNodeWithText(row).performScrollTo().performClick()
            // Each option says what it does.
            rule.onNodeWithText("Only words you add from the suggestion bar.").assertIsDisplayed()
            rule.onNode(hasText(label) and hasAnyAncestor(isDialog())).performClick()
            rule.onNode(hasText(row) and hasText(label)).assertIsDisplayed()
            // The keyboard applies it at its next show: adding by hand works unless Off (learning/R1, R6).
            val ime = SuggestFixtures.harness { learnedStore = { FakeLearnedWords() } }
            assertEquals(label, manualAdd, ime.service.suggestions.addable("zorblat"))
        }
    }

    @Test
    fun `back to letters switch`() {
        val hint = "¿, ¡ and ' return at once; other symbols, when you type a space."
        val row = hasText("Return to letters after a symbol") and hasText(hint)
        rule.onNode(row).performScrollTo().assertIsOn()
        val above = rule.onNodeWithText("Double space types a period").getUnclippedBoundsInRoot()
        val below = rule.onNodeWithText("Move cursor with space").getUnclippedBoundsInRoot()
        val own = rule.onNode(row).getUnclippedBoundsInRoot()
        assertTrue(own.top >= above.bottom && own.bottom <= below.top)
        rule.onNode(row).performClick().assertIsOff()
        // Stored: the keyboard reads it at its next show.
        val ime = ImeHarness()
        ime.tapLabel("?123")
        ime.tap("'")
        assertEquals(Layer.SYMBOLS, ime.view.layer)
    }
}
