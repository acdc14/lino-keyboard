package io.github.acdc14.lino.e2e

import android.app.UiAutomation
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.SystemClock
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until
import io.github.acdc14.lino.R
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue

/** Drives the settings screen by its visible texts (settings/R1). */
class SettingsDriver(private val device: UiDevice, private val context: Context) {
    fun string(id: Int): String = context.getString(id)

    /** Starts [intent] in a fresh task and waits for the main screen. */
    fun open(intent: Intent) {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        waitText(string(R.string.SETTINGS_LANGUAGES_ENABLED))
    }

    fun launcherIntent(): Intent = checkNotNull(context.packageManager.getLaunchIntentForPackage(context.packageName)) {
        "no launcher entry"
    }

    fun waitText(text: String): UiObject2 {
        val found = device.wait(Until.findObject(By.pkg(KeyboardDriver.PACKAGE).text(text)), KeyboardDriver.TIMEOUT_MS)
        assertNotNull("\"$text\" not shown", found)
        return found
    }

    /**
     * Scrolls the page down, then back up, until [text] shows, then taps it. The swipes stay in the
     * upper part: the style screen's bottom holds the test field or the drawing (settings/R11).
     */
    fun tap(text: String) = show(text).click()

    /** Scrolls the page down, then back up, until [text] shows, and returns it once it has stopped moving. */
    fun show(text: String): UiObject2 {
        val selector = By.pkg(KeyboardDriver.PACKAGE).text(text)
        val top = device.displayHeight / SWIPE_TOP
        val middle = device.displayHeight * SWIPE_FROM / SWIPE_TOP
        for (down in listOf(true, false)) {
            repeat(MAX_SCROLLS) {
                settled(selector)?.let { return it }
                val (from, to) = if (down) middle to top else top to middle
                device.swipe(device.displayWidth / 2, from, device.displayWidth / 2, to, SWIPE_STEPS)
                device.waitForIdle()
            }
        }
        return checkNotNull(settled(selector)) { "\"$text\" not shown" }
    }

    /** Taps the row [title] and waits for its page, the only place with a back arrow. */
    fun openPage(title: String) {
        tap(title)
        assertTrue("\"$title\" didn't open its page", device.wait(Until.hasObject(backArrow()), KeyboardDriver.TIMEOUT_MS))
    }

    /** The style screen, from the main page's "Keyboard style" row (settings/R11). */
    fun openStyle() {
        openPage(string(R.string.SETTINGS_STYLE))
        waitText(string(R.string.STYLE_TITLE))
    }

    /** The style screen's palette page, from its row; Clay is its second row, shown even with the keyboard open. */
    fun openPalettes() {
        tap(string(R.string.SETTINGS_PALETTE))
        waitText(string(R.string.PALETTE_CLAY))
    }

    /** Back from the palette page to the style screen; it asks nothing. */
    fun closePalettes() {
        device.pressBack()
        waitText(string(R.string.STYLE_TITLE))
    }

    /** Saves the style screen's changes and waits for its message. */
    fun saveStyle() {
        assertNotNull("no Save", settled(By.pkg(KeyboardDriver.PACKAGE).text(string(R.string.STYLE_SAVE)))?.also { it.click() })
        waitText(string(R.string.STYLE_SAVED))
    }

    /** System back from a page to the main screen. */
    fun closePage() {
        device.pressBack()
        assertTrue("the page didn't close", device.wait(Until.gone(backArrow()), KeyboardDriver.TIMEOUT_MS))
    }

    private fun backArrow() = By.pkg(KeyboardDriver.PACKAGE).desc(string(R.string.ACTION_BACK))

    /**
     * The object once it has stopped moving, or null if not on screen: a tap on a list still scrolling
     * lands on another row. Compose reports positions to accessibility with a delay, so the bounds must
     * hold for [STABLE_MS], not just between two reads.
     */
    private fun settled(selector: BySelector): UiObject2? {
        val end = SystemClock.uptimeMillis() + KeyboardDriver.TIMEOUT_MS
        var last: Rect? = null
        var since = 0L
        while (SystemClock.uptimeMillis() < end) {
            val found = device.findObject(selector) ?: return null
            val bounds = runCatching { found.visibleBounds }.getOrNull()
            val now = SystemClock.uptimeMillis()
            if (bounds == null || bounds != last) {
                last = bounds
                since = now
            } else if (now - since >= STABLE_MS) {
                return found
            }
            SystemClock.sleep(POLL_MS)
        }
        return null
    }

    /**
     * The screen once it has stopped changing: the accessibility tree can show a new page before its
     * first frame is drawn, so the picture must hold for [STABLE_MS].
     */
    fun settledScreen(automation: UiAutomation): Bitmap {
        device.waitForIdle()
        val end = SystemClock.uptimeMillis() + KeyboardDriver.TIMEOUT_MS
        var last: Bitmap? = null
        var since = 0L
        while (SystemClock.uptimeMillis() < end) {
            val screen = automation.takeScreenshot()?.copy(Bitmap.Config.ARGB_8888, false)
            val now = SystemClock.uptimeMillis()
            if (screen == null || last?.sameAs(screen) != true) {
                last = screen
                since = now
            } else if (now - since >= STABLE_MS) {
                return screen
            }
            SystemClock.sleep(POLL_MS)
        }
        throw AssertionError("the screen didn't settle")
    }

    private companion object {
        const val POLL_MS = 50L
        const val STABLE_MS = 500L
        const val MAX_SCROLLS = 20

        /** Swipes run between 1 and [SWIPE_FROM] fifths of the screen's height from the top. */
        const val SWIPE_TOP = 5
        const val SWIPE_FROM = 2
        const val SWIPE_STEPS = 20
    }
}
