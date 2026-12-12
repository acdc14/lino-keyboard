package io.github.acdc14.lino.settings

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h740dp-xxhdpi")
// Real text measurement for the summary's fit.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LanguagesSettingTest {
    @get:Rule
    val rule = createAndroidComposeRule<SettingsActivity>()

    private fun text(tag: String) =
        rule.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.Text).orEmpty().joinToString(" ")

    @Test
    fun `last language cannot be disabled`() {
        assertNull(Settings(languages = listOf("es")).toggleLanguage("es"))
        assertEquals(listOf("es", "en"), Settings(languages = listOf("es")).toggleLanguage("en")?.languages)

        val screen = ScreenFixture(Settings(languages = listOf("es")))
        screen.show(rule)
        rule.onNodeWithTag(LANGUAGES_SUMMARY_TAG).performClick()
        rule.onNodeWithText("Español").performClick()
        rule.onNodeWithText("At least one language must stay enabled.").assertIsDisplayed()
        assertEquals(listOf("es"), screen.settings.languages)
    }

    @Test
    fun `summary row opens languages sub-screen`() {
        val screen = ScreenFixture(Settings(languages = listOf("en", "es")))
        screen.show(rule)
        assertEquals("Enabled languages English, Español", text(LANGUAGES_SUMMARY_TAG))
        rule.onNodeWithTag(LANGUAGES_SUMMARY_TAG).performClick()
        rule.onNodeWithTag(LANGUAGES_TAG).assertIsDisplayed()
        rule.onNodeWithText("English").assertIsDisplayed()
        rule.onNodeWithText("Español").performClick()
        assertEquals(listOf("en"), screen.settings.languages)
        rule.onNodeWithText("Español").performClick()
        // Enabled again: last in the cycle.
        assertEquals(listOf("en", "es"), screen.settings.languages)
        rule.activity.onBackPressedDispatcher.onBackPressed()
        rule.onNodeWithTag(LANGUAGES_SUMMARY_TAG).assertIsDisplayed()
    }

    @Test
    fun `many languages keep main screen compact`() {
        val screen = ScreenFixture(Settings(languages = listOf("es", "en")))
        screen.show(rule)
        val height = rule.onNodeWithTag(LANGUAGES_SUMMARY_TAG).fetchSemanticsNode().size.height
        // The last row's position measures everything above it.
        val lastTop = rule.onNodeWithText("Open-source notices").fetchSemanticsNode().positionInRoot.y

        val all = ScreenFixture.languages(12).map { it.code }
        screen.replace(Settings(languages = all), ScreenFixture.catalog(languages = 12))
        rule.waitForIdle()
        assertEquals(lastTop, rule.onNodeWithText("Open-source notices").fetchSemanticsNode().positionInRoot.y)
        assertEquals(height, rule.onNodeWithTag(LANGUAGES_SUMMARY_TAG).fetchSemanticsNode().size.height)
        val summary = text(LANGUAGES_SUMMARY_TAG)
        assertTrue(summary, Regex("\\+\\d+$").containsMatchIn(summary))

        rule.onNodeWithTag(LANGUAGES_SUMMARY_TAG).performClick()
        rule.onNodeWithTag(LANGUAGES_TAG).performScrollToNode(hasText("Language 12"))
        rule.onNodeWithText("Language 12").assertIsDisplayed()
    }

    @Test
    fun `names fit with a count of the rest`() {
        val names = listOf("Aa", "Bb", "Cc")
        val measure: (String) -> Int = { it.length }
        assertEquals("Aa, Bb, Cc", fitNames(names, 10, { "+$it" }, measure))
        assertEquals("Aa, Bb +1", fitNames(names, 9, { "+$it" }, measure))
        assertEquals("Aa +2", fitNames(names, 1, { "+$it" }, measure))
    }
}
