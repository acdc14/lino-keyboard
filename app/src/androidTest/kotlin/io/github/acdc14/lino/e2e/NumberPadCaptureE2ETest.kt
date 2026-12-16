package io.github.acdc14.lino.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import org.junit.Test
import org.junit.runner.RunWith

/** Verify captures for the number pad with the comma (030: field-layouts/R2 AC6); see [Captures]. */
@RunWith(AndroidJUnit4::class)
class NumberPadCaptureE2ETest {
    @Test
    fun captureNumberPads() {
        val c = Captures()
        for (theme in listOf("light", "dark")) {
            for (field in listOf("field_number", "field_decimal")) {
                c.open(theme, "es")
                c.device.findObject(By.res(KeyboardDriver.PACKAGE, field)).click()
                c.keyboard.waitKey(",", shown = true)
                // Shows which separators the platform's filter keeps for this field.
                c.keyboard.type("1,2.5")
                c.shot("$field-$theme")
            }
        }
    }
}
