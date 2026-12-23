package io.github.acdc14.lino.e2e

import android.content.Intent
import android.graphics.Color
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import io.github.acdc14.lino.R
import io.github.acdc14.lino.debug.TestHostActivity
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.theme.AssetPaletteSource
import io.github.acdc14.lino.theme.ColorRole
import io.github.acdc14.lino.theme.PaletteRepository
import kotlin.math.abs
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** The style screen's test field with the real keyboard (settings/R11, R12). */
@RunWith(AndroidJUnit4::class)
class StyleScreenE2ETest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context = instrumentation.targetContext
    private val settings = SettingsDriver(device, context)
    private val keyboard = KeyboardDriver(device, context)
    private val palettes = PaletteRepository(AssetPaletteSource(context.assets))

    @Before
    fun saved() {
        val prefs = AppPrefs.of(context)
        // The saved style the test expects: Lino, light, normal height.
        prefs.putString(SettingsRepository.KEY_THEME, "light")
        prefs.putString(SettingsRepository.KEY_PALETTE, "lino")
        prefs.putString(SettingsRepository.KEY_HEIGHT, "normal")
        selectLino(device)
    }

    @After
    fun home() {
        device.pressHome()
    }

    private fun field(): UiObject2 {
        val found = device.wait(
            Until.findObject(By.pkg(KeyboardDriver.PACKAGE).clazz("android.widget.EditText")),
            KeyboardDriver.TIMEOUT_MS
        )
        assertNotNull("no test field", found)
        return found
    }

    private fun keyboardShown() {
        assertTrue(
            "keyboard not shown",
            device.wait(Until.hasObject(By.res(KeyboardDriver.PACKAGE, "keyboard")), KeyboardDriver.TIMEOUT_MS)
        )
        device.waitForIdle()
    }

    /** The keyboard's background beside the first key: its touch area starts at the edge, the plate is inset. */
    private fun background(): Int {
        val q = keyboard.key("q")
        val shot = checkNotNull(instrumentation.uiAutomation.takeScreenshot())
        return shot.getPixel(q.left + EDGE_PX, q.centerY())
    }

    private fun expected(palette: String, dark: Boolean): Int {
        val colors = checkNotNull(palettes.find(palette))
        return (if (dark) colors.dark else colors.light)[ColorRole.KEYBOARD_BACKGROUND]
    }

    /** Waits until the keyboard's background is [color]: a change reaches the open keyboard after a frame. */
    private fun waitBackground(color: Int, what: String) {
        val end = SystemClock.uptimeMillis() + KeyboardDriver.TIMEOUT_MS
        var last = background()
        while (!close(last, color) && SystemClock.uptimeMillis() < end) {
            device.waitForIdle()
            last = background()
        }
        assertTrue("$what: background ${hex(last)}, expected ${hex(color)}", close(last, color))
    }

    @Test
    fun keyboardReturnsAfterEachChoice() {
        settings.open(settings.launcherIntent())
        settings.openStyle()
        field().click()
        keyboardShown()
        keyboard.type("hola")
        val before = keyboard.key("q").height()
        settings.tap(settings.string(R.string.SETTINGS_HEIGHT))
        settings.tap(settings.string(R.string.HEIGHT_HIGH))
        keyboardShown()
        assertTrue("height not applied", keyboard.key("q").height() > before)
        assertEquals("hola", field().text)
        settings.openPalettes()
        settings.tap(settings.string(R.string.PALETTE_GRAPHITE))
        keyboardShown()
        waitBackground(expected("graphite", dark = false), "palette page")
        assertEquals("hola", field().text)
    }

    @Test
    fun temporaryStyleStaysInTheTestField() {
        settings.open(settings.launcherIntent())
        settings.openStyle()
        settings.tap(settings.string(R.string.SETTINGS_THEME))
        settings.tap(settings.string(R.string.THEME_DARK))
        settings.openPalettes()
        settings.tap(settings.string(R.string.PALETTE_GRAPHITE))
        settings.closePalettes()
        field().click()
        keyboardShown()
        keyboard.type("hola")
        waitBackground(expected("graphite", dark = true), "test field")

        // Another field, in front of the style screen: the saved style.
        instrumentation.startActivitySync(Intent(context, TestHostActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        assertNotNull(
            "test app not shown",
            device.wait(Until.findObject(By.res(KeyboardDriver.PACKAGE, "field_text")), KeyboardDriver.TIMEOUT_MS)
        )
        keyboardShown()
        waitBackground(expected("lino", dark = false), "test app's field")

        // Back to the style screen: the changes wait there; Discard shows the saved style in the test field.
        device.pressBack()
        device.wait(Until.gone(By.res(KeyboardDriver.PACKAGE, "field_text")), KeyboardDriver.TIMEOUT_MS)
        device.pressBack()
        settings.waitText(settings.string(R.string.STYLE_TITLE))
        field().click()
        keyboardShown()
        waitBackground(expected("graphite", dark = true), "back in the test field")
        val discard = device.wait(
            Until.findObject(By.pkg(KeyboardDriver.PACKAGE).text(settings.string(R.string.STYLE_DISCARD))),
            KeyboardDriver.TIMEOUT_MS
        )
        assertNotNull("no Discard", discard)
        discard.click()
        keyboardShown()
        waitBackground(expected("lino", dark = false), "after Discard")
    }

    /** The weave tints the background slightly. */
    private fun close(a: Int, b: Int) =
        abs(Color.red(a) - Color.red(b)) <= TOLERANCE && abs(Color.green(a) - Color.green(b)) <= TOLERANCE &&
            abs(Color.blue(a) - Color.blue(b)) <= TOLERANCE

    private fun hex(color: Int) = "#%06X".format(color and RGB)

    private companion object {
        const val EDGE_PX = 3
        const val TOLERANCE = 12
        const val RGB = 0xFFFFFF
    }
}
