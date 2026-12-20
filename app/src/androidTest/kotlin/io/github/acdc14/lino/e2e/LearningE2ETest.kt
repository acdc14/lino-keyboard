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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Automatic: a new word typed three times is suggested; in a password field nothing shows or is
 * learned (learning/R3 AC2). Manual: a word added from the strip is suggested and listed (learning/R6 AC6).
 * A word deleted in settings is not learned again (learning/R8 AC9).
 */
@RunWith(AndroidJUnit4::class)
class LearningE2ETest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context = instrumentation.targetContext
    private val keyboard = KeyboardDriver(device, context)
    private val settings = SettingsDriver(device, context)
    private val words = LearnedWordsDatabase.get(context).words()

    @After
    fun cleanUp() {
        words.deleteAll()
        AppPrefs.of(context).putString(SettingsRepository.KEY_LEARNING, "off")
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
        AppPrefs.of(context).putString(SettingsRepository.KEY_LEARNING, "automatic")
        keyboard.open()

        val space = keyboard.key(context.getString(R.string.KEY_SPACE))
        val letters = WORD.associateWith { keyboard.key(it.toString()) }
        // In a text field the word is learned and then suggested.
        repeat(3) {
            keyboard.type(WORD)
            keyboard.tap(context.getString(R.string.KEY_SPACE))
        }
        keyboard.type("zor")
        assertTrue("not learned in a text field", waitFor { words.find("es", WORD)?.count == 3 })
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

    @Test
    fun manualAddFromStrip() {
        words.deleteAll()
        device.executeShellCommand("ime disable $LINO_ID")
        AppPrefs.of(context).putString(LinoInputMethodService.KEY_ENABLED, "es")
        AppPrefs.of(context).putString(SettingsRepository.KEY_LEARNING, "manual")
        keyboard.open()

        keyboard.type(WORD)
        keyboard.tap(context.getString(R.string.A11Y_ADD_WORD, WORD))
        assertTrue("not added", waitFor { words.find("es", WORD)?.count == 3 })
        keyboard.waitKey(context.getString(R.string.A11Y_REMOVE_WORD, WORD), shown = true)
        repeat(WORD.length) { keyboard.tap(context.getString(R.string.KEY_DELETE)) }
        keyboard.type("zorb")
        assertNotNull(
            "added word not suggested",
            device.wait(Until.findObject(By.desc(context.getString(R.string.SUGGESTION_LABEL, WORD))), KeyboardDriver.TIMEOUT_MS)
        )
        device.pressBack()

        settings.open(settings.launcherIntent())
        settings.openPage(settings.string(R.string.SETTINGS_LEARNED_WORDS))
        settings.waitText(WORD)
    }

    @Test
    fun deletedWordIsNotRelearned() {
        words.deleteAll()
        device.executeShellCommand("ime disable $LINO_ID")
        AppPrefs.of(context).putString(LinoInputMethodService.KEY_ENABLED, "es")
        AppPrefs.of(context).putString(SettingsRepository.KEY_LEARNING, "automatic")
        keyboard.open()
        typeWord()
        // A word is learned at the next action, when it can no longer be undone.
        keyboard.type("x")
        assertTrue("not learned", waitFor { words.find("es", WORD)?.count == 3 })
        device.pressBack()

        settings.open(settings.launcherIntent())
        settings.openPage(settings.string(R.string.SETTINGS_LEARNED_WORDS))
        settings.waitText(WORD)
        device.findObject(By.pkg(KeyboardDriver.PACKAGE).desc(context.getString(R.string.A11Y_DELETE_WORD, WORD))).click()
        assertTrue("not deleted", waitFor { words.count() == 0 && words.deletedCount() == 1 })

        keyboard.open()
        typeWord()
        // Another new word shows that typing still teaches: the ones before it were handled.
        repeat(2) {
            keyboard.type(OTHER)
            keyboard.tap(context.getString(R.string.KEY_SPACE))
        }
        assertTrue("typing stopped teaching", waitFor { words.find("es", OTHER) != null })
        keyboard.type("zorb")
        keyboard.key(context.getString(R.string.SUGGESTION_LABEL, "zorb"))
        device.waitForIdle()
        assertFalse("deleted word suggested", device.hasObject(By.desc(context.getString(R.string.SUGGESTION_LABEL, WORD))))
        assertNull("deleted word learned again", words.find("es", WORD))
        device.pressBack()
        settings.open(settings.launcherIntent())
        settings.openPage(settings.string(R.string.SETTINGS_LEARNED_WORDS))
        settings.waitText(OTHER)
        assertFalse("deleted word listed", device.hasObject(By.pkg(KeyboardDriver.PACKAGE).text(WORD)))
    }

    private fun typeWord() = repeat(3) {
        keyboard.type(WORD)
        keyboard.tap(context.getString(R.string.KEY_SPACE))
    }

    private companion object {
        const val OTHER = "blorf"

        const val WORD = "zorblat"
    }
}
