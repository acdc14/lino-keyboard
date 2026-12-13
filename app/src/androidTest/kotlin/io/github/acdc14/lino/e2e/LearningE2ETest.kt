package io.github.acdc14.lino.e2e

import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import io.github.acdc14.lino.R
import io.github.acdc14.lino.ime.LinoInputMethodService
import io.github.acdc14.lino.learning.LearnedWordsDatabase
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.settings.SettingsRepository
import java.util.regex.Pattern
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Learning on: a new word typed twice is suggested; in a password field nothing shows or is learned (013, learning/R3 AC2). */
@RunWith(AndroidJUnit4::class)
class LearningE2ETest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context = instrumentation.targetContext
    private val keyboard = KeyboardDriver(device, context)
    private val words = LearnedWordsDatabase.get(context).words()

    @After
    fun cleanUp() {
        words.deleteAll()
        AppPrefs.of(context).putString(SettingsRepository.KEY_LEARN_WORDS, "false")
    }

    /** Waits for [condition], up to the driver's timeout: learning writes off the main thread. */
    private fun waitFor(condition: () -> Boolean): Boolean {
        val end = SystemClock.uptimeMillis() + KeyboardDriver.TIMEOUT_MS
        while (SystemClock.uptimeMillis() < end) {
            if (condition()) return true
            device.waitForIdle()
        }
        return condition()
    }

    @Test
    fun passwordFieldNoSuggestionsNoLearning() {
        words.deleteAll()
        // Unbind the keyboard so the next one reads Spanish only and learning on.
        device.executeShellCommand("ime disable $LINO_ID")
        AppPrefs.of(context).putString(LinoInputMethodService.KEY_ENABLED, "es")
        AppPrefs.of(context).putString(SettingsRepository.KEY_LEARN_WORDS, "true")
        keyboard.open()

        val space = keyboard.key(context.getString(R.string.KEY_SPACE))
        val letters = WORD.associateWith { keyboard.key(it.toString()) }
        // In a text field the word is learned and then suggested.
        repeat(2) {
            keyboard.type(WORD)
            keyboard.tap(context.getString(R.string.KEY_SPACE))
        }
        keyboard.type("zor")
        assertTrue("not learned in a text field", waitFor { words.find("es", WORD)?.count == 2 })
        assertNotNull(
            "learned word not suggested",
            device.wait(Until.findObject(By.desc(context.getString(R.string.SUGGESTION_LABEL, WORD))), KeyboardDriver.TIMEOUT_MS)
        )
        words.deleteAll()

        device.findObject(By.res(KeyboardDriver.PACKAGE, "field_password")).click()
        assertNotNull(
            "password field not focused",
            device.wait(Until.findObject(By.res(KeyboardDriver.PACKAGE, "field_password").focused(true)), KeyboardDriver.TIMEOUT_MS)
        )
        // Password keys are read as a neutral word (typing/R10): tap where the keys were.
        repeat(2) {
            WORD.forEach { c -> letters.getValue(c).let { device.click(it.centerX(), it.centerY()) } }
            device.click(space.centerX(), space.centerY())
        }
        device.click(letters.getValue('z').centerX(), letters.getValue('z').centerY())
        device.waitForIdle()
        val anySuggestion = Pattern.compile(Pattern.quote(context.getString(R.string.SUGGESTION_LABEL, "")) + ".*")
        assertFalse("strip shown in a password field", device.hasObject(By.pkg(KeyboardDriver.PACKAGE).desc(anySuggestion)))
        // Leaving the field ends any pending word; still nothing stored.
        device.pressBack()
        device.waitForIdle()
        assertEquals(0, words.count())
    }

    private companion object {
        const val WORD = "zorblat"
    }
}
