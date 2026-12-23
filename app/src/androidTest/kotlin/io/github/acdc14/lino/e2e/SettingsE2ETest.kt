package io.github.acdc14.lino.e2e

import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.os.SystemClock
import android.view.inputmethod.InputMethodManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import io.github.acdc14.lino.R
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.prefs.PrefsStore
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.theme.AssetPaletteSource
import io.github.acdc14.lino.theme.ColorRole
import io.github.acdc14.lino.theme.PaletteRepository
import java.io.File
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** The settings app opens from both entries, and the keyboard draws what it saved (008). */
@RunWith(AndroidJUnit4::class)
class SettingsE2ETest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context = instrumentation.targetContext
    private val settings = SettingsDriver(device, context)
    private val keyboard = KeyboardDriver(device, context)

    @Test
    fun settingsOpensFromLauncherAndIme() {
        settings.open(settings.launcherIntent())
        device.pressHome()

        val lino = context.getSystemService(InputMethodManager::class.java).inputMethodList.single { it.packageName == context.packageName }
        assertNotNull("no settings entry for the input method", lino.settingsActivity)
        settings.open(Intent().setComponent(ComponentName(context.packageName, lino.settingsActivity)))
        device.pressHome()
    }

    @Test
    fun settingsAndThemePersistAfterRestart() {
        selectLino(device)
        settings.open(settings.launcherIntent())
        settings.openStyle()
        settings.tap(settings.string(R.string.SETTINGS_THEME))
        settings.tap(settings.string(R.string.THEME_DARK))
        settings.openPalettes()
        settings.tap(settings.string(R.string.PALETTE_GRAPHITE))
        settings.closePalettes()
        settings.waitText(settings.string(R.string.PALETTE_GRAPHITE))
        settings.saveStyle()
        settings.closePage()
        device.pressHome()

        // What a new process would read: the file on disk.
        val file = File(context.filesDir, AppPrefs.FILE)
        val stored = waitFor { PrefsStore.read(file)?.takeIf { it[SettingsRepository.KEY_PALETTE] == GRAPHITE } }
        assertEquals("dark", stored[SettingsRepository.KEY_THEME])

        // The keyboard runs in this process, which the test can't kill: a new service reads the settings afresh.
        device.executeShellCommand("ime disable $LINO_ID")
        keyboard.open()
        val q = keyboard.key("q")
        val expected = PaletteRepository(AssetPaletteSource(context.assets)).find(GRAPHITE)!!.dark[ColorRole.KEYBOARD_BACKGROUND]
        val shot = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        // The first key's touch area starts at the keyboard's edge; its plate is inset, so this is background.
        val actual = shot.getPixel(q.left + EDGE_PX, q.centerY())
        assertTrue("background ${hex(actual)}, graphite dark ${hex(expected)}", close(actual, expected))
    }

    private fun <T : Any> waitFor(read: () -> T?): T {
        val end = SystemClock.uptimeMillis() + KeyboardDriver.TIMEOUT_MS
        while (SystemClock.uptimeMillis() < end) {
            read()?.let { return it }
            device.wait(Until.hasObject(By.pkg("none")), POLL_MS)
        }
        return checkNotNull(read()) { "condition not met" }
    }

    /** The weave tints the background slightly. */
    private fun close(a: Int, b: Int) =
        abs(Color.red(a) - Color.red(b)) <= TOLERANCE && abs(Color.green(a) - Color.green(b)) <= TOLERANCE &&
            abs(Color.blue(a) - Color.blue(b)) <= TOLERANCE

    private fun hex(color: Int) = "#%06X".format(color and RGB)

    private companion object {
        const val GRAPHITE = "graphite"
        const val EDGE_PX = 3
        const val TOLERANCE = 12
        const val POLL_MS = 100L
        const val RGB = 0xFFFFFF
    }
}
