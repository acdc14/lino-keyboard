package io.github.acdc14.lino.settings

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.lifecycle.Lifecycle
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.theme.ThemeMode
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A settings screen behind another one that changes the store (settings/R3, R12). */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h740dp-xxhdpi")
class StaleSettingsTest {
    @get:Rule
    val rule = createAndroidComposeRule<SettingsActivity>()

    @After
    fun tearDown() = StyleSession.publish(null)

    private val prefs get() = AppPrefs.of(rule.activity)
    private val editor get() = rule.activity.styleEditor

    /** Runs [change] on the store while the screen is in the background, and brings it back. */
    private fun behind(change: () -> Unit) {
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        change()
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        rule.waitForIdle()
    }

    /** The screen opens with clipboard history and automatic learning on. */
    private fun startWithBothOn() {
        prefs.putString(SettingsRepository.KEY_CLIPBOARD_HISTORY, "true")
        prefs.putString(SettingsRepository.KEY_LEARNING, "automatic")
        rule.activityRule.scenario.recreate()
        rule.waitForIdle()
        clipboardRow().assertIsOn()
        learningRow("Automatic")
    }

    private fun turnBothOff() {
        prefs.putString(SettingsRepository.KEY_CLIPBOARD_HISTORY, "false")
        prefs.putString(SettingsRepository.KEY_LEARNING, "off")
    }

    private fun assertOnlyAutoCapsChanged() {
        rule.onNodeWithText("Auto-capitalization").performScrollTo().performClick()
        rule.waitForIdle()
        assertEquals("false", prefs.string(SettingsRepository.KEY_AUTO_CAPS))
        assertEquals("false", prefs.string(SettingsRepository.KEY_CLIPBOARD_HISTORY))
        assertEquals("off", prefs.string(SettingsRepository.KEY_LEARNING))
    }

    private fun clipboardRow() = rule.onNode(hasText("Clipboard history") and isToggleable()).performScrollTo()

    private fun learningRow(value: String) = rule.onNode(hasText("Learn new words") and hasText(value)).performScrollTo()

    @Test
    fun `coming back shows the stored values`() {
        startWithBothOn()
        behind(::turnBothOff)
        clipboardRow().assertIsOff()
        learningRow("Off")
        assertOnlyAutoCapsChanged()
    }

    @Test
    fun `a change writes only its setting`() {
        startWithBothOn()
        turnBothOff()
        assertOnlyAutoCapsChanged()
    }

    private fun openStyle() = rule.onNodeWithText("Keyboard style").performScrollTo().performClick()

    @Test
    fun `unsaved style survives the refresh`() {
        openStyle()
        rule.runOnUiThread { editor.change(editor.draft.copy(palette = "graphite")) }
        behind { prefs.putString(SettingsRepository.KEY_THEME, "dark") }
        assertEquals("graphite", editor.draft.palette)
        assertTrue(editor.changed)
        rule.onNodeWithText("Save").assertIsEnabled()
        rule.onNodeWithText("Discard").assertIsEnabled().performClick()
        rule.waitForIdle()
        assertEquals(ThemeMode.DARK to "lino", editor.draft.theme to editor.draft.palette)
        assertFalse(editor.changed)
    }

    @Test
    fun `style screen starts from the stored style`() {
        // Changed while on the main page, then with the style screen open.
        behind { prefs.putString(SettingsRepository.KEY_THEME, "dark") }
        openStyle()
        assertEquals(ThemeMode.DARK, editor.draft.theme)
        behind { prefs.putString(SettingsRepository.KEY_THEME, "light") }
        assertEquals(ThemeMode.LIGHT, editor.draft.theme)
        rule.onNodeWithText("Save").assertIsNotEnabled()
        rule.onNodeWithText("Discard").assertIsNotEnabled()
    }
}
