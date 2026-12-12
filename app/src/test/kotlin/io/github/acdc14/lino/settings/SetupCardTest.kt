package io.github.acdc14.lino.settings

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h740dp-xxhdpi")
class SetupCardTest {
    @get:Rule
    val rule = createAndroidComposeRule<SettingsActivity>()

    @Test
    fun `setup card follows ime state`() {
        assertEquals(SetupState.NOT_ENABLED, SetupState.of(enabled = false, current = false))
        assertEquals(SetupState.NOT_CURRENT, SetupState.of(enabled = true, current = false))
        assertEquals(SetupState.READY, SetupState.of(enabled = true, current = true))

        val screen = ScreenFixture(setup = SetupState.NOT_ENABLED)
        screen.show(rule)
        rule.onNodeWithText("Enable Lino Keyboard").performClick()
        assertEquals(1, screen.enables)

        screen.setup = SetupState.NOT_CURRENT
        rule.onNodeWithText("Choose Lino Keyboard").performClick()
        assertEquals(1, screen.chooses)
        rule.onNodeWithText("Enable Lino Keyboard").assertDoesNotExist()

        screen.setup = SetupState.READY
        rule.onNodeWithTag(SETUP_TAG).assertDoesNotExist()
        rule.onNodeWithText("Enabled languages").assertIsDisplayed()
    }
}
