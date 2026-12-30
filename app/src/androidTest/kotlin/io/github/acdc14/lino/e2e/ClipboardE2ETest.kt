package io.github.acdc14.lino.e2e

import android.content.ClipData
import android.content.ClipboardManager
import android.os.PersistableBundle
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import io.github.acdc14.lino.R
import io.github.acdc14.lino.clipboard.ClipboardCapture
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

/** Clipboard history with the system's clipboard: copy, list, insert, and nothing in a password field (clipboard/R1, R3). */
@RunWith(AndroidJUnit4::class)
class ClipboardE2ETest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context = instrumentation.targetContext
    private val keyboard = KeyboardDriver(device, context)

    // Turning it off also erases what the test copied; on the main thread, as the settings do.
    @After
    fun turnOff() = instrumentation.runOnMainSync {
        AppPrefs.of(context).putString(SettingsRepository.KEY_CLIPBOARD_HISTORY, "false")
    }

    private fun copy(text: String, sensitive: Boolean = false) = instrumentation.runOnMainSync {
        val clip = ClipData.newPlainText("", text)
        if (sensitive) clip.description.extras = PersistableBundle().apply { putBoolean(ClipboardCapture.SENSITIVE, true) }
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
    }

    @Test
    fun insertsAnEarlierCopy() {
        val item = context.getString(R.string.SHORTCUT_CLIPBOARD)
        AppPrefs.of(context).putString(SettingsRepository.KEY_CLIPBOARD_HISTORY, "true")
        keyboard.open()
        keyboard.choose(",", item)
        // One at a time, as a person copies: the system's notice only tells there is a new clip, not which.
        copy("primer texto")
        keyboard.waitKey("primer texto", shown = true)
        copy("clave marcada", sensitive = true)
        device.waitForIdle()
        copy("segundo texto")
        keyboard.waitKey("segundo texto", shown = true)
        assertFalse("a sensitive copy is listed", keyboard.has("clave marcada"))
        keyboard.tap("primer texto")
        keyboard.waitText("field_text", "primer texto")
        keyboard.waitKey("q", shown = true)

        // The password field hides the comma's name, not its place.
        val comma = keyboard.key(",")
        device.findObject(By.res(KeyboardDriver.PACKAGE, "field_password")).click()
        keyboard.waitKey(context.getString(R.string.KEY_OBSCURED), shown = true)
        // The menu opens, without the clipboard.
        keyboard.whileHeld(comma) {
            keyboard.waitKey(context.getString(R.string.SHORTCUT_ONE_HANDED), shown = true)
            assertFalse(keyboard.has(item))
        }
    }

    /** The system's own Back (077: clipboard/R3 AC11). */
    @Test
    fun backLeavesThePanel() {
        val item = context.getString(R.string.SHORTCUT_CLIPBOARD)
        AppPrefs.of(context).putString(SettingsRepository.KEY_CLIPBOARD_HISTORY, "true")
        keyboard.open()
        keyboard.type("ho")
        keyboard.choose(",", item)
        copy("primer texto")
        keyboard.waitKey("primer texto", shown = true)
        device.pressBack()
        keyboard.waitKey("q", shown = true)
        keyboard.waitText("field_text", "ho")
        device.pressBack()
        keyboard.waitHidden()
    }
}
