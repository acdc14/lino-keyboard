package io.github.acdc14.lino.e2e

import android.content.Context
import android.content.Intent
import android.graphics.Rect
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import io.github.acdc14.lino.debug.TestHostActivity
import java.util.regex.Pattern
import org.junit.Assert.assertNotNull

/** Drives the real keyboard through its accessibility nodes (typing/R10): one node per key, by label. */
class KeyboardDriver(private val device: UiDevice, private val context: Context) {
    fun open(action: String? = null) {
        context.startActivity(
            Intent(context, TestHostActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .apply { action?.let { putExtra(TestHostActivity.EXTRA_ACTION, it) } }
        )
        assertNotNull("text field not shown", device.wait(Until.findObject(By.res(PACKAGE, "field_text")), TIMEOUT_MS))
        assertNotNull("keyboard not shown", device.wait(Until.findObject(By.res(PACKAGE, "keyboard")), TIMEOUT_MS))
        device.waitForIdle()
    }

    /** Screen bounds of the key read as [label] (letters in either case). */
    fun key(label: String): Rect {
        val pattern = Pattern.compile(Pattern.quote(label), Pattern.CASE_INSENSITIVE)
        val node = device.wait(Until.findObject(By.pkg(PACKAGE).desc(pattern)), TIMEOUT_MS)
        assertNotNull("no key \"$label\"", node)
        return node.visibleBounds
    }

    fun tap(label: String) {
        val bounds = key(label)
        device.click(bounds.centerX(), bounds.centerY())
    }

    fun type(text: String) = text.forEach { tap(it.toString()) }

    fun waitText(id: String, text: String) {
        val found = device.wait(Until.findObject(By.res(PACKAGE, id).text(text)), TIMEOUT_MS)
        assertNotNull("$id shows: ${device.findObject(By.res(PACKAGE, id))?.text}", found)
    }

    companion object {
        const val PACKAGE = "io.github.acdc14.lino"
        const val TIMEOUT_MS = 10_000L
    }
}
