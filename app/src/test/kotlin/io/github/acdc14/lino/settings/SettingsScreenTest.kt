package io.github.acdc14.lino.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
}
