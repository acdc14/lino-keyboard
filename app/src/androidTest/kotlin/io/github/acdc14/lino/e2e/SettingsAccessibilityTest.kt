package io.github.acdc14.lino.e2e

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckPreset
import com.google.android.apps.common.testing.accessibility.framework.AccessibilityCheckResult.AccessibilityCheckResultType
import com.google.android.apps.common.testing.accessibility.framework.Parameters
import com.google.android.apps.common.testing.accessibility.framework.checks.TextContrastCheck
import com.google.android.apps.common.testing.accessibility.framework.uielement.AccessibilityHierarchyAndroid
import com.google.android.apps.common.testing.accessibility.framework.uielement.ViewHierarchyElement
import com.google.android.apps.common.testing.accessibility.framework.utils.contrast.BitmapImage
import io.github.acdc14.lino.R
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
        check("privacy notice")
        settings.closePage()
        check("main, bottom")
        settings.tap(settings.string(R.string.SETTINGS_SOUND))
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
        settings.openPage(settings.string(R.string.SETTINGS_PALETTE))
        check("palettes")
        settings.closePage()
        device.pressHome()
        assertTrue(errors.joinToString("\n"), errors.isEmpty())
    }

    private fun check(where: String) {
        device.waitForIdle()
        val root = checkNotNull(instrumentation.uiAutomation.rootInActiveWindow) { "no window: $where" }
        val hierarchy = AccessibilityHierarchyAndroid.newBuilder(root, context).build()
        // Text contrast is measured on the screen, and its warnings count too (settings/R7 AC1).
        val screen = checkNotNull(instrumentation.uiAutomation.takeScreenshot()) { "no screenshot: $where" }
        val parameters = Parameters().apply { putScreenCapture(BitmapImage(screen.copy(Bitmap.Config.ARGB_8888, false))) }
        val checks = AccessibilityCheckPreset.getAccessibilityHierarchyChecksForPreset(AccessibilityCheckPreset.LATEST)
        checks.flatMap { it.runCheckOnHierarchy(hierarchy, null, parameters) }
            .filter {
                it.type == AccessibilityCheckResultType.ERROR ||
                    (it.type == AccessibilityCheckResultType.WARNING && it.sourceCheckClass == TextContrastCheck::class.java)
            }
            .filterNot { it.sourceCheckClass == TextContrastCheck::class.java && inactive(it.element) }
            .forEach {
                errors +=
                    "$where: ${it.sourceCheckClass.simpleName}: ${it.getMessage(
                        Locale.ENGLISH
                    )} (${it.element?.resourceName ?: it.element?.className})"
            }
    }

    /** Text in a disabled row is dimmed on purpose; WCAG 1.4.3 exempts inactive components. */
    private fun inactive(element: ViewHierarchyElement?): Boolean =
        generateSequence(element) { it.parentView }.any { it.isEnabled == false }
}
