package io.github.acdc14.lino.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.learning.FakeLearnedWords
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
        val below = rule.onNodeWithText("Key press popup").getUnclippedBoundsInRoot()
        val own = rule.onNode(row).getUnclippedBoundsInRoot()
        assertTrue(own.top >= above.bottom && own.bottom <= below.top)
        rule.onNode(row).performClick().assertIsOff()
        // Stored: the keyboard reads it at its next show.
        val ime = ImeHarness()
        ime.tapLabel("?123")
        ime.tap("'")
        assertEquals(Layer.SYMBOLS, ime.view.layer)
    }

    @Test
    fun `first on long-press choice`() {
        val title = "First on long-press"
        fun row(value: String) = rule.onNode(hasText(title) and hasText(value))
        rule.onNodeWithText(title).performScrollTo()
        row("Accents").assertIsDisplayed()
        val above = rule.onNodeWithText("Number row").getUnclippedBoundsInRoot()
        val below = rule.onNodeWithText("Move cursor with space").getUnclippedBoundsInRoot()
        val own = row("Accents").getUnclippedBoundsInRoot()
        assertTrue(own.top >= above.bottom && own.bottom <= below.top)
        row("Accents").performClick()
        rule.onNodeWithText("Holding e types é; the 3 is beside it").assertIsDisplayed()
        rule.onNodeWithText("Holding e types 3; the é is beside it").assertIsDisplayed()
        rule.onNode(hasText("Numbers") and hasAnyAncestor(isDialog())).performClick()
        row("Numbers").assertIsDisplayed()
        // Stored: the keyboard reads it at its next show.
        val ime = ImeHarness()
        assertEquals("3", ime.view.shownHint(ime.index("e")))
        rule.onNodeWithText("Number row").performScrollTo().performClick()
        row("Available with the number row off").performScrollTo().assertIsNotEnabled()
        rule.onNodeWithText("Number row").performScrollTo().performClick()
        row("Numbers").performScrollTo().assertIsEnabled()
    }

    @Test
    fun `side margins choice`() {
        val title = "Side margins"
        fun row(value: String) = rule.onNode(hasText(title) and hasText(value))
        rule.onNodeWithText(title).performScrollTo()
        row("None").assertIsDisplayed()
        val above = rule.onNodeWithText("Keyboard height").getUnclippedBoundsInRoot()
        val below = rule.onNodeWithText("Long-press delay").getUnclippedBoundsInRoot()
        val own = row("None").getUnclippedBoundsInRoot()
        assertTrue(own.top >= above.bottom && own.bottom <= below.top)
        row("None").performClick()
        for (option in listOf("None", "Small", "Medium", "Large")) {
            rule.onNode(hasText(option) and hasAnyAncestor(isDialog())).assertIsDisplayed()
        }
        rule.onNode(hasText("Large") and hasAnyAncestor(isDialog())).performClick()
        row("Large").assertIsDisplayed()
        // Stored: the keyboard reads it at its next show.
        val ime = ImeHarness()
        assertEquals(16f * ime.view.resources.displayMetrics.density, ime.view.frame!!.margin, 0.5f)
    }
}
