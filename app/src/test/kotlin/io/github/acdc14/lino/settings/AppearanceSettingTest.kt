package io.github.acdc14.lino.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import io.github.acdc14.lino.theme.ThemeChoice
import io.github.acdc14.lino.theme.ThemeFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h740dp-xxhdpi")
class AppearanceSettingTest {
    @get:Rule
    val rule = createAndroidComposeRule<SettingsActivity>()

    @Test
    fun `dynamic hidden below 31`() {
        val palettes = ThemeFixtures.shippedRepository()
        assertFalse(ThemeChoice.DYNAMIC_ID in AndroidSettings.paletteIds(palettes, sdkInt = 30))
        assertTrue(ThemeChoice.DYNAMIC_ID in AndroidSettings.paletteIds(palettes, sdkInt = 31))
        val below = AndroidSettings.paletteIds(palettes, sdkInt = 30)
        assertEquals(palettes.all.map { it.id }.toSet(), below.toSet())
        assertEquals("lino", below.first())
    }

    @Test
    fun `palette summary opens sub-screen`() {
        val screen = ScreenFixture()
        screen.show(rule)
        rule.onNodeWithTag(STYLE_ROW_TAG).performClick()
        rule.onNodeWithText("Lino").assertIsDisplayed()
        rule.onNodeWithTag(PALETTE_SUMMARY_TAG).performClick()
        rule.onNodeWithTag(PALETTES_TAG).assertIsDisplayed()
        screen.catalog.palettes.forEach { rule.onNodeWithText(it.name).assertIsDisplayed() }
        rule.onNodeWithText("Palette 3").performClick()
        rule.onNodeWithText("Palette 3").assertIsSelected()
        // The temporary style changes; nothing is stored until Save (settings/R12).
        assertEquals("p3", screen.style.draft.palette)
        assertEquals("lino", screen.settings.palette)
        rule.activity.onBackPressedDispatcher.onBackPressed()
        rule.onNodeWithTag(STYLE_TAG).assertIsDisplayed()
        rule.onNodeWithText("Palette 3").assertIsDisplayed()
    }

    @Test
    fun `many palettes keep style screen compact`() {
        val screen = ScreenFixture()
        screen.show(rule)
        rule.onNodeWithTag(STYLE_ROW_TAG).performClick()
        val lastTop = rule.onNodeWithText("Key press popup").fetchSemanticsNode().positionInRoot.y
        screen.replace(screen.settings, ScreenFixture.catalog(palettes = 15))
        rule.waitForIdle()
        assertEquals(lastTop, rule.onNodeWithText("Key press popup").fetchSemanticsNode().positionInRoot.y)
        rule.onNodeWithTag(PALETTE_SUMMARY_TAG).performClick()
        rule.onNodeWithTag(PALETTES_TAG).performScrollToNode(hasText("Palette 15"))
        rule.onNodeWithText("Palette 15").assertIsDisplayed()
    }
}
