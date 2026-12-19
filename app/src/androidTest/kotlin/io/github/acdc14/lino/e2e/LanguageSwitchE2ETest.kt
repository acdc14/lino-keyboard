package io.github.acdc14.lino.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import io.github.acdc14.lino.R
import io.github.acdc14.lino.ime.LinoInputMethodService
import io.github.acdc14.lino.language.ActiveLanguage
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Type and switch language; the choice survives a keyboard restart (006, languages/R4). */
@RunWith(AndroidJUnit4::class)
class LanguageSwitchE2ETest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context = instrumentation.targetContext
    private val keyboard = KeyboardDriver(device, context)
    private val space = context.getString(R.string.KEY_SPACE)

    @Test
    fun typeAndSwitchLanguagePersists() {
        // One language is enabled by default (languages/R1): enable es and en with no keyboard bound,
        // so the next one reads them.
        device.executeShellCommand("ime disable $LINO_ID")
        // The keyboard runs in this process and shares its prefs store (settings/R4).
        AppPrefs.of(context).putString(LinoInputMethodService.KEY_ENABLED, listOf("es", "en").joinToString(ActiveLanguage.SEPARATOR))
        // The space swipe switches language only while the cursor gesture is off (gestures/R3).
        AppPrefs.of(context).putString(SettingsRepository.KEY_CURSOR_GESTURE, "false")
        keyboard.open()
        // Only es has ñ: start in es whatever an earlier run left active.
        if (!keyboard.has(ENYE)) keyboard.swipeSpace(space)
        keyboard.waitKey(ENYE, shown = true)
        keyboard.type("hola")
        keyboard.swipeSpace(space)
        keyboard.waitKey(ENYE, shown = false)
        keyboard.type("hi")
        keyboard.waitText("field_text", "holahi")

        // The keyboard runs in the instrumented process, which the test can't kill: unbinding the
        // input method destroys the service, and selecting it again starts a new one.
        device.executeShellCommand("ime disable $LINO_ID")
        assertTrue("keyboard still shown", device.wait(Until.gone(By.res(KeyboardDriver.PACKAGE, "keyboard")), KeyboardDriver.TIMEOUT_MS))
        selectLino(device)
        device.findObject(By.res(KeyboardDriver.PACKAGE, "field_text")).click()
        keyboard.waitKey("q", shown = true)
        assertTrue("es layout shown after restart", !keyboard.has(ENYE))
        keyboard.waitText("field_text", "holahi")
    }

    /** The way to switch with the default settings (037, languages/R2 AC5). */
    @Test
    fun switchLanguageFromCommaMenu() {
        device.executeShellCommand("ime disable $LINO_ID")
        AppPrefs.of(context).apply {
            putString(LinoInputMethodService.KEY_ENABLED, listOf("es", "en").joinToString(ActiveLanguage.SEPARATOR))
            putString(LinoInputMethodService.KEY_LANGUAGE, "es")
            putString(SettingsRepository.KEY_CURSOR_GESTURE, "true")
        }
        keyboard.open()
        keyboard.waitKey(ENYE, shown = true)
        keyboard.type("hola")
        keyboard.hold(",")
        keyboard.waitKey(ENYE, shown = false)
        keyboard.type("hi")
        keyboard.waitText("field_text", "holahi")
    }

    private companion object {
        const val ENYE = "ñ"
    }
}
