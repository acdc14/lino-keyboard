package io.github.acdc14.lino.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import io.github.acdc14.lino.R
import io.github.acdc14.lino.ime.LinoInputMethodService
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.Test
import org.junit.runner.RunWith

/** Two words written by sliding, with the bundled dictionary (glide/R4 AC6). */
@RunWith(AndroidJUnit4::class)
class GlideE2ETest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context = instrumentation.targetContext
    private val keyboard = KeyboardDriver(device, context)

    @Test
    fun glidesTwoWords() {
        device.executeShellCommand("ime disable $LINO_ID")
        AppPrefs.of(context).apply {
            putString(LinoInputMethodService.KEY_ENABLED, "es")
            putString(SettingsRepository.KEY_GLIDE_TYPING, "true")
        }
        keyboard.open()
        // The dictionary is there once it suggests something.
        keyboard.type("mun")
        keyboard.waitKey(context.getString(R.string.SUGGESTION_LABEL, "mundo"), shown = true, timeout = KeyboardDriver.FIRST_LOAD_MS)
        repeat(3) { keyboard.tap(context.getString(R.string.KEY_DELETE)) }
        keyboard.glide("hola")
        keyboard.waitText("field_text", "hola")
        keyboard.glide("mundo")
        keyboard.waitText("field_text", "hola mundo")
    }
}
