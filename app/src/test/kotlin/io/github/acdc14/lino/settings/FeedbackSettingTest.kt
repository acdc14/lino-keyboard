package io.github.acdc14.lino.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h740dp-xxhdpi")
class FeedbackSettingTest {
    @get:Rule
    val rule = createAndroidComposeRule<SettingsActivity>()

    @Test
    fun `intensity only when vibration on`() {
        val screen = ScreenFixture()
        screen.show(rule)
        rule.onNodeWithText("Vibration intensity").performScrollTo().assertIsNotEnabled()
        rule.onNodeWithText("Available when vibration is on").assertIsDisplayed()

        rule.onNodeWithText("Vibration").performClick()
        rule.onNodeWithText("On").performClick()
        assertEquals(Override.ON, screen.settings.vibration)
        rule.onNodeWithText("Vibration intensity").assertIsEnabled().performClick()
        rule.onNodeWithText("Strong").performClick()
        assertEquals(Intensity.STRONG, screen.settings.intensity)

        rule.onNodeWithText("Vibration").performClick()
        rule.onNode(hasText("Off") and hasAnyAncestor(isDialog())).performClick()
        rule.onNodeWithText("Vibration intensity").assertIsNotEnabled()
    }
}
