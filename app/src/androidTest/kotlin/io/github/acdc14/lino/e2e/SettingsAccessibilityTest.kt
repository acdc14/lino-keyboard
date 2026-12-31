package io.github.acdc14.lino.e2e

import android.graphics.Bitmap
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckPreset
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckResult.AccessibilityCheckResultType
import com.google.android.apps.common.testing.accessibility.framework.Parameters
import com.google.android.apps.common.testing.accessibility.framework.checks.TextContrastCheck
import com.google.android.apps.common.testing.accessibility.framework.uielement.AccessibilityHierarchyAndroid
import com.google.android.apps.common.testing.accessibility.framework.uielement.ViewHierarchyElement
import com.google.android.apps.common.testing.accessibility.framework.utils.contrast.BitmapImage
import io.github.acdc14.lino.R
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.settings.SettingsRepository
import java.util.Locale
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Accessibility Test Framework checks over every settings screen and a dialog (settings/R7). */
@RunWith(AndroidJUnit4::class)
class SettingsAccessibilityTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context = instrumentation.targetContext
    private val settings = SettingsDriver(device, context)
    private val errors = mutableListOf<String>()

    @Test
    fun settingsPassAccessibilityChecks() {
        settings.open(settings.launcherIntent())
        check("main, top")
        settings.openPage(settings.string(R.string.ABOUT_NOTICES))
        check("open-source notices")
        settings.closePage()
        settings.openPage(settings.string(R.string.ABOUT_LICENSE))
        check("license")
        settings.closePage()
        settings.openPage(settings.string(R.string.ABOUT_PRIVACY_TEXT))
        settings.waitText(settings.string(R.string.PRIVACY_SUMMARY))
        // Longer than the screen: what is behind the navigation bar at the top is in view at the end.
        check("privacy notice, top")
        device.swipe(device.displayWidth / 2, device.displayHeight * 3 / 4, device.displayWidth / 2, device.displayHeight / 4, SCROLL_STEPS)
        device.swipe(device.displayWidth / 2, device.displayHeight * 3 / 4, device.displayWidth / 2, device.displayHeight / 4, SCROLL_STEPS)
        check("privacy notice, end")
        settings.closePage()
        check("main, bottom")
        settings.tap(settings.string(R.string.SETTINGS_SOUND))
        settings.waitText(settings.string(R.string.OVERRIDE_ON))
        check("sound dialog")
        device.pressBack()
        settings.openPage(settings.string(R.string.SETTINGS_LEARNED_WORDS))
        settings.waitText(settings.string(R.string.LEARNED_EMPTY))
        check("learned words")
        settings.closePage()
        settings.open(settings.launcherIntent())
        settings.openPage(settings.string(R.string.SETTINGS_LANGUAGES_ENABLED))
        check("languages")
        settings.closePage()
        settings.openStyle()
        settings.openPalettes()
        check("palettes")
        settings.closePalettes()
        settings.closePage()
        device.pressHome()
        assertTrue(errors.joinToString("\n"), errors.isEmpty())
    }

    @Test
    fun styleScreenPassesAccessibilityChecks() {
        selectLino(device)
        settings.open(settings.launcherIntent())
        settings.openStyle()
        check("style screen")
        settings.openPalettes()
        check("style palettes")
        settings.tap(settings.string(R.string.PALETTE_GRAPHITE))
        settings.closePalettes()
        settings.tap(settings.string(R.string.STYLE_FIELD))
        assertTrue(
            "keyboard not shown",
            device.wait(Until.hasObject(By.res(KeyboardDriver.PACKAGE, "keyboard")), KeyboardDriver.TIMEOUT_MS)
        )
        check("style screen, keyboard open", still = false)
        // The keyboard closes first, then back asks: the changes aren't saved.
        device.pressBack()
        device.wait(Until.gone(By.res(KeyboardDriver.PACKAGE, "keyboard")), KeyboardDriver.TIMEOUT_MS)
        device.pressBack()
        settings.waitText(settings.string(R.string.STYLE_KEEP_EDITING))
        check("leave dialog", still = false)
        settings.tap(settings.string(R.string.STYLE_DISCARD))
        device.pressHome()
        assertTrue(errors.joinToString("\n"), errors.isEmpty())
    }

    // The two looks whose contrast was too low in v0.1.0 (theme/R3).
    @Test
    fun linoDarkAndSlateLightPassAccessibilityChecks() {
        val prefs = AppPrefs.of(context)
        val before = listOf(SettingsRepository.KEY_THEME, SettingsRepository.KEY_PALETTE).associateWith { prefs.string(it) }
        try {
            for ((theme, palette) in listOf("dark" to "lino", "light" to "slate")) {
                prefs.putString(SettingsRepository.KEY_THEME, theme)
                prefs.putString(SettingsRepository.KEY_PALETTE, palette)
                settings.open(settings.launcherIntent())
                check("$palette $theme, main")
                settings.openStyle()
                settings.tap(settings.string(R.string.SETTINGS_THEME))
                settings.waitText(settings.string(R.string.THEME_SYSTEM))
                check("$palette $theme, dialog")
                device.pressBack()
                settings.openPalettes()
                check("$palette $theme, palettes")
                settings.closePalettes()
                settings.closePage()
                settings.openPage(settings.string(R.string.SETTINGS_LEARNED_WORDS))
                settings.waitText(settings.string(R.string.LEARNED_EMPTY))
                check("$palette $theme, learned words")
                settings.closePage()
            }
        } finally {
            prefs.putString(SettingsRepository.KEY_THEME, before[SettingsRepository.KEY_THEME] ?: "system")
            prefs.putString(SettingsRepository.KEY_PALETTE, before[SettingsRepository.KEY_PALETTE] ?: "lino")
            device.pressHome()
        }
        assertTrue(errors.joinToString("\n"), errors.isEmpty())
    }

    /** [still]: the screen holds still; false once a text field has the focus, whose caret blinks. */
    private fun check(where: String, still: Boolean = true) {
        val (screen, hierarchy) = if (still) settledPicture(where) else picture(where)
        Captures.save(context, "a11y-$where", screen)
        // Text contrast is measured on the screen, and its warnings count too (settings/R7 AC1).
        val parameters = Parameters().apply { putScreenCapture(BitmapImage(screen)) }
        val checks = AccessibilityCheckPreset.getAccessibilityHierarchyChecksForPreset(AccessibilityCheckPreset.LATEST)
        checks.flatMap { it.runCheckOnHierarchy(hierarchy, null, parameters) }
            .filter {
                it.type == AccessibilityCheckResultType.ERROR ||
                    (it.type == AccessibilityCheckResultType.WARNING && it.sourceCheckClass == TextContrastCheck::class.java)
            }
            .filterNot { it.sourceCheckClass == TextContrastCheck::class.java && (inactive(it.element) || behindNavigationBar(it.element)) }
            .forEach {
                errors +=
                    "$where: ${it.sourceCheckClass.simpleName}: ${it.getMessage(
                        Locale.ENGLISH
                    )} (${it.element?.resourceName ?: it.element?.className})"
            }
    }

    /** The screen and its nodes, of the same moment: the picture is the same before and after the nodes are read. */
    private fun settledPicture(where: String): Pair<Bitmap, AccessibilityHierarchyAndroid> {
        repeat(PICTURES) {
            val before = settings.settledScreen(instrumentation.uiAutomation)
            val nodes = nodes(where)
            if (settings.settledScreen(instrumentation.uiAutomation).sameAs(before)) return before to nodes
        }
        throw AssertionError("the screen kept changing: $where")
    }

    private fun picture(where: String): Pair<Bitmap, AccessibilityHierarchyAndroid> {
        device.waitForIdle()
        return checkNotNull(instrumentation.uiAutomation.takeScreenshot()) { "no screenshot: $where" } to nodes(where)
    }

    private fun nodes(where: String): AccessibilityHierarchyAndroid {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) instrumentation.uiAutomation.clearCache()
        val root = checkNotNull(instrumentation.uiAutomation.rootInActiveWindow) { "no window: $where" }
        return AccessibilityHierarchyAndroid.newBuilder(root, context).build()
    }

    /** Text in a disabled row is dimmed on purpose; WCAG 1.4.3 exempts inactive components. */
    private fun inactive(element: ViewHierarchyElement?): Boolean =
        generateSequence(element) { it.parentView }.any { it.isEnabled == false }

    /** Lists scroll behind the system's navigation bar, which veils them: that contrast is the bar's, not the text's. */
    private fun behindNavigationBar(element: ViewHierarchyElement?): Boolean {
        val bounds = element?.boundsInScreen ?: return false
        val height = context.resources.getIdentifier("navigation_bar_height", "dimen", "android")
        return (bounds.top + bounds.bottom) / 2 >= device.displayHeight - context.resources.getDimensionPixelSize(height)
    }

    private companion object {
        const val SCROLL_STEPS = 20

        /** Tries at a picture that stays while the nodes are read. */
        const val PICTURES = 3
    }
}
