package io.github.acdc14.lino.e2e

import android.graphics.Rect
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import io.github.acdc14.lino.R
import io.github.acdc14.lino.ime.LinoInputMethodService
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.settings.SettingsRepository
import java.util.regex.Pattern
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith

/** Pick a suggestion from the strip; a password field shows no strip (011, suggestions/R5 AC5). */
@RunWith(AndroidJUnit4::class)
class SuggestionsE2ETest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context = instrumentation.targetContext
    private val keyboard = KeyboardDriver(device, context)

    @Test
    fun suggestionsAndPasswordField() {
        // Unbind the keyboard so the next one reads Spanish only, with its bundled dictionary.
        device.executeShellCommand("ime disable $LINO_ID")
        AppPrefs.of(context).putString(LinoInputMethodService.KEY_ENABLED, "es")
        keyboard.open()

        val c = keyboard.key("c")
        keyboard.type("cancio")
        keyboard.tap(context.getString(R.string.SUGGESTION_LABEL, "canción"))
        keyboard.waitText("field_text", "canción ")

        assertNoStripInThePasswordField(c)
    }

    /** Moves to the password field and types with the key at [key]: the keys keep their place, their names don't (typing/R10). */
    private fun assertNoStripInThePasswordField(key: Rect) {
        device.findObject(By.res(KeyboardDriver.PACKAGE, "field_password")).click()
        val focused = device.wait(
            Until.findObject(By.res(KeyboardDriver.PACKAGE, "field_password").focused(true)),
            KeyboardDriver.TIMEOUT_MS
        )
        assertNotNull("password field not focused", focused)
        device.click(key.centerX(), key.centerY())
        device.waitForIdle()
        assertFalse("strip shown in a password field", hasSuggestions())
    }

    private fun hasSuggestions(): Boolean {
        val any = Pattern.compile(Pattern.quote(context.getString(R.string.SUGGESTION_LABEL, "")) + ".*")
        return device.hasObject(By.pkg(KeyboardDriver.PACKAGE).desc(any))
    }

    @Test
    fun alwaysSuggestionsInAFlaggedField() {
        val suggestion = context.getString(R.string.SUGGESTION_LABEL, "canción")
        device.executeShellCommand("ime disable $LINO_ID")
        AppPrefs.of(context).putString(LinoInputMethodService.KEY_ENABLED, "es")
        AppPrefs.of(context).putString(SettingsRepository.KEY_ALWAYS_SUGGESTIONS, "false")
        keyboard.open(noSuggestions = true)
        keyboard.type("cancio")
        keyboard.waitText("field_text", "cancio")
        device.waitForIdle()
        assertFalse("suggestions with the setting off", hasSuggestions())

        device.executeShellCommand("ime disable $LINO_ID")
        AppPrefs.of(context).putString(SettingsRepository.KEY_ALWAYS_SUGGESTIONS, "true")
        try {
            keyboard.open(noSuggestions = true)
            val c = keyboard.key("c")
            keyboard.type("cancio")
            keyboard.tap(suggestion)
            keyboard.waitText("field_text", "canción ")
            assertNoStripInThePasswordField(c)
        } finally {
            AppPrefs.of(context).putString(SettingsRepository.KEY_ALWAYS_SUGGESTIONS, "false")
        }
    }

    @Test
    fun tapsASuggestedCorrection() {
        device.executeShellCommand("ime disable $LINO_ID")
        AppPrefs.of(context).apply {
            putString(LinoInputMethodService.KEY_ENABLED, "es")
            putString(SettingsRepository.KEY_AUTOCORRECT, "false")
        }
        keyboard.open()
        keyboard.type("cancoin")
        keyboard.tap(context.getString(R.string.SUGGESTION_LABEL, "canción"))
        keyboard.waitText("field_text", "canción ")
    }

    @Test
    fun stripKeepsTheKeyboardHeight() {
        device.executeShellCommand("ime disable $LINO_ID")
        AppPrefs.of(context).putString(LinoInputMethodService.KEY_ENABLED, "es")
        keyboard.open()
        val before = place()
        keyboard.type("cancio")
        val suggestion = context.getString(R.string.SUGGESTION_LABEL, "canción")
        keyboard.waitKey(suggestion, shown = true)
        assertEquals("with suggestions", before, place())
        keyboard.tap(suggestion)
        keyboard.waitText("field_text", "canción ")
        assertEquals("after the tap", before, place())
    }

    @Test
    fun stripEmojiReplacesTheWord() {
        device.executeShellCommand("ime disable $LINO_ID")
        AppPrefs.of(context).putString(LinoInputMethodService.KEY_ENABLED, "es")
        keyboard.open()
        keyboard.type("pizza")
        tapEmojiSlot()
        keyboard.waitText("field_text", "🍕 ")
        keyboard.type("pizza")
        keyboard.tap(context.getString(R.string.KEY_SPACE))
        keyboard.waitText("field_text", "🍕 pizza ")
        tapEmojiSlot()
        keyboard.waitText("field_text", "🍕 🍕 ")
    }

    /** Taps the strip's emoji, whatever its name in the device's language. */
    private fun tapEmojiSlot() {
        val label = Pattern.compile(Pattern.quote(context.getString(R.string.SUGGESTION_EMOJI, "").trim()) + ".+")
        val slot = device.wait(Until.findObject(By.pkg(KeyboardDriver.PACKAGE).desc(label)), KeyboardDriver.TIMEOUT_MS)
        assertNotNull("no emoji in the strip", slot)
        slot.click()
    }

    /** The keyboard's top edge, as the system gives it to the app, and where its keys are on screen. */
    private fun place() = keyboard.top() to device.findObject(By.res(KeyboardDriver.PACKAGE, "keyboard")).visibleBounds

    @Test
    fun tappedWordIsReplaced() {
        device.executeShellCommand("ime disable $LINO_ID")
        AppPrefs.of(context).apply {
            putString(LinoInputMethodService.KEY_ENABLED, "en")
            putString(SettingsRepository.KEY_AUTOCORRECT, "false")
        }
        keyboard.withoutSpellChecker {
            keyboard.open()
            keyboard.type("wrold")
            keyboard.tap(context.getString(R.string.KEY_SPACE))
            keyboard.type("cat")
            keyboard.waitText("field_text", "wrold cat")
            keyboard.tapInFirstWord("field_text")
            keyboard.tap(context.getString(R.string.SUGGESTION_LABEL, "world"))
            keyboard.waitText("field_text", "world cat")
        }
    }
}
