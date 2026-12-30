package io.github.acdc14.lino.e2e

import android.view.inputmethod.EditorInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import io.github.acdc14.lino.R
import io.github.acdc14.lino.ime.LinoInputMethodService
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.settings.SettingsRepository
import java.util.regex.Pattern
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

/** The keyboard follows the focused field's type (007). */
@RunWith(AndroidJUnit4::class)
class FieldLayoutsE2ETest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context = instrumentation.targetContext
    private val keyboard = KeyboardDriver(device, context)

    @Test
    fun numberFieldShowsNumberPad() {
        keyboard.open()
        keyboard.waitKey("q", shown = true)
        device.findObject(By.res(KeyboardDriver.PACKAGE, "field_number")).click()
        keyboard.waitKey("q", shown = false)
        keyboard.waitKey("4", shown = true)
        assertFalse("letters on the number pad", keyboard.has("a"))
        keyboard.waitKey(",", shown = true)
        // A plain number field's platform filter drops the comma (030).
        keyboard.type("4,2")
        keyboard.waitText("field_number", "42")
        keyboard.waitKey("4", shown = true)
    }

    /** A field without an input type, as in terminals (070): letters as typed, no strip. */
    @Test
    fun fieldWithoutATypeIsTypedPlain() {
        device.executeShellCommand("ime disable $LINO_ID")
        AppPrefs.of(context).apply {
            putString(LinoInputMethodService.KEY_ENABLED, "en")
            putString(SettingsRepository.KEY_AUTOCORRECT, "true")
        }
        try {
            // The same letters do bring suggestions where there is a strip.
            keyboard.open()
            keyboard.type("teh")
            keyboard.waitKey(context.getString(R.string.SUGGESTION_LABEL, "the"), shown = true, KeyboardDriver.FIRST_LOAD_MS)
            keyboard.open(action = "send", untyped = true)
            keyboard.type("teh")
            keyboard.waitText("field_text", "teh")
            device.waitForIdle()
            val any = Pattern.compile(Pattern.quote(context.getString(R.string.SUGGESTION_LABEL, "")) + ".*")
            assertFalse("strip without an input type", device.hasObject(By.pkg(KeyboardDriver.PACKAGE).desc(any)))
            keyboard.tap(context.getString(R.string.KEY_SPACE))
            keyboard.waitText("field_text", "teh ")
            keyboard.tap(context.getString(R.string.KEY_SEND))
            keyboard.waitText("last_action", EditorInfo.IME_ACTION_SEND.toString())
        } finally {
            AppPrefs.of(context).putString(SettingsRepository.KEY_AUTOCORRECT, "false")
        }
    }
}
