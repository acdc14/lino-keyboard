package io.github.acdc14.lino.e2e

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import io.github.acdc14.lino.R
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Verify for the strip on demand (028: suggestions/R9 AC14), captured while a screen recording
 * runs: open, type until the strip appears, keep typing, switch fields, close and reopen. Pauses
 * only let the recording show each step; see [Captures].
 */
@RunWith(AndroidJUnit4::class)
class StripOnDemandCaptureE2ETest {
    private val c = Captures()

    private fun pause() = SystemClock.sleep(STEP_MS)

    /** Types [text], tapping the space key for spaces. */
    private fun type(text: String) =
        text.forEach { c.keyboard.tap(if (it == ' ') c.context.getString(R.string.KEY_SPACE) else it.toString()) }

    private fun focus(id: String) {
        c.device.findObject(By.res(KeyboardDriver.PACKAGE, id)).click()
        c.device.wait(Until.findObject(By.res(KeyboardDriver.PACKAGE, id).focused(true)), KeyboardDriver.TIMEOUT_MS)
    }

    @Test
    fun recordStripOnDemand() {
        for (theme in listOf("light", "dark")) {
            c.open(theme, "es")
            pause()
            c.shot("open-$theme")
            type("zzq ")
            pause()
            type("cancio")
            c.keyboard.waitKey(c.context.getString(R.string.SUGGESTION_LABEL, "canción"), shown = true)
            pause()
            c.shot("appeared-$theme")
            type(" hola")
            pause()
            focus("field_email")
            pause()
            c.shot("other-field-$theme")
            c.device.pressBack()
            pause()
            focus("field_text")
            pause()
            c.shot("reopened-$theme")
        }
    }

    private companion object {
        const val STEP_MS = 1_500L
    }
}
