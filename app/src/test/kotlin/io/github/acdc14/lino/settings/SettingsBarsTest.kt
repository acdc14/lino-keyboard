package io.github.acdc14.lino.settings

import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.core.view.WindowCompat
import io.github.acdc14.lino.prefs.AppPrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The settings window's bars (settings/R10). */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h740dp-xxhdpi")
class SettingsBarsTest {
    @get:Rule
    val rule = createAndroidComposeRule<SettingsActivity>()

    /** Whether the status and navigation bar icons are dark. */
    private fun darkIcons(): Pair<Boolean, Boolean> {
        rule.waitForIdle()
        val window = rule.activity.window
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        return bars.isAppearanceLightStatusBars to bars.isAppearanceLightNavigationBars
    }

    @Test
    fun `system bars follow the resolved theme`() {
        for (night in listOf(false, true)) {
            for ((theme, light) in listOf("system" to !night, "light" to true, "dark" to false)) {
                RuntimeEnvironment.setQualifiers(if (night) "+night" else "+notnight")
                AppPrefs.of(rule.activity).putString(SettingsRepository.KEY_THEME, theme)
                rule.activityRule.scenario.recreate()
                assertEquals("$theme, system night=$night", light to light, darkIcons())
            }
        }
    }

    @Test
    fun `system bars switch with the theme setting`() {
        val activity = rule.activity
        assertEquals(true to true, darkIcons())
        // The style screen follows its temporary theme, bars included (settings/R11).
        rule.onNodeWithText("Keyboard style").performScrollTo().performClick()
        for ((label, light) in listOf("Dark" to false, "Light" to true)) {
            rule.onNodeWithText("Theme").performScrollTo().performClick()
            rule.onNode(hasText(label) and hasAnyAncestor(isDialog())).performClick()
            assertEquals(label, light to light, darkIcons())
            assertSame(activity, rule.activity)
        }
    }
}
