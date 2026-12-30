package io.github.acdc14.lino.e2e

import android.app.Instrumentation
import android.content.Intent
import androidx.test.uiautomator.UiDevice
import io.github.acdc14.lino.debug.TestHostActivity
import org.junit.Assert.assertTrue

/** Lino's input method id, as `tools/docker/e2e-device.sh` enables it. */
const val LINO_ID = "io.github.acdc14.lino/.ime.LinoInputMethodService"

/**
 * `am instrument` force-stops the target package, which is also the keyboard's, and the system then
 * falls back to its default keyboard; a reboot also resets showing the keyboard while the emulator
 * reports a hardware one. Reset and select Lino again, so the system binds it afresh, before a test
 * shows the keyboard.
 */
fun selectLino(device: UiDevice) {
    device.executeShellCommand("settings put secure show_ime_with_hard_keyboard 1")
    device.executeShellCommand("ime reset")
    device.executeShellCommand("ime enable $LINO_ID")
    val out = device.executeShellCommand("ime set $LINO_ID")
    assertTrue("ime set: $out", "selected" in out)
}

/**
 * Opens the test host through the instrumentation, which may start activities right after a boot;
 * [action] sets the field's IME action (`TestHostActivity.EXTRA_ACTION`); [untyped], a field without an input type;
 * [noSuggestions], one that asks for no suggestions.
 */
fun openTestHost(instrumentation: Instrumentation, action: String? = null, untyped: Boolean = false, noSuggestions: Boolean = false) {
    val context = instrumentation.targetContext
    instrumentation.startActivitySync(
        Intent(context, TestHostActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            .putExtra(TestHostActivity.EXTRA_UNTYPED, untyped)
            .putExtra(TestHostActivity.EXTRA_NO_SUGGESTIONS, noSuggestions)
            .apply { action?.let { putExtra(TestHostActivity.EXTRA_ACTION, it) } }
    )
}
