package io.github.acdc14.lino.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import io.github.acdc14.lino.R
import io.github.acdc14.lino.emoji.EmojiRecents
import io.github.acdc14.lino.ime.LinoInputMethodService
import io.github.acdc14.lino.prefs.AppPrefs
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Search an emoji, insert it, reopen the panel: it comes first in recents (009, emoji/R3 AC6). */
@RunWith(AndroidJUnit4::class)
class EmojiE2ETest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)
    private val context = instrumentation.targetContext
    private val keyboard = KeyboardDriver(device, context)

    @Test
    fun emojiSearchInsertAndRecents() {
        // Unbind the keyboard so the next one reads English only and no recents from earlier runs.
        device.executeShellCommand("ime disable $LINO_ID")
        AppPrefs.of(context).putString(LinoInputMethodService.KEY_ENABLED, "en")
        AppPrefs.of(context).putString(EmojiRecents.KEY, "")
        keyboard.open()

        keyboard.tap(context.getString(R.string.KEY_EMOJI))
        val grinning = name(GRINNING)
        keyboard.tap(grinning)
        keyboard.waitText("field_text", GRINNING)

        keyboard.tap(context.getString(R.string.EMOJI_SEARCH))
        keyboard.waitKey("q", shown = true)
        keyboard.type("cat")
        val cat = name(CAT)
        keyboard.tap(cat)
        keyboard.waitText("field_text", GRINNING + CAT)

        keyboard.tap(context.getString(R.string.KEY_LETTERS))
        keyboard.tap(context.getString(R.string.KEY_EMOJI))
        keyboard.waitKey(cat, shown = true)
        // Recents are the top row; the grinning face also shows again in its own group below.
        val catCell = topmost(cat)
        val grinningCell = topmost(grinning)
        assertTrue(
            "cat not first in recents: $catCell vs $grinningCell",
            catCell.top == grinningCell.top && catCell.left < grinningCell.left
        )
    }

    /** Rotating recreates the keyboard's view, which must get the catalog the service already loaded (034, emoji/R6 AC6). */
    @Test
    fun panelKeepsItsCategoriesAfterRotation() {
        val food = context.getString(R.string.EMOJI_TAB_FOOD_DRINK)
        val emojiKey = context.getString(R.string.KEY_EMOJI)
        keyboard.open()
        keyboard.tap(emojiKey)
        keyboard.waitKey(food, shown = true)
        try {
            device.setOrientationLeft()
            // The rotated keyboard opens on the letters.
            keyboard.waitKey("q", shown = true)
            keyboard.tap(emojiKey)
            keyboard.waitKey(food, shown = true)
        } finally {
            device.setOrientationNatural()
            device.unfreezeRotation()
        }
    }

    private fun topmost(label: String) = device.findObjects(By.pkg(KeyboardDriver.PACKAGE).desc(label))
        .map { it.visibleBounds }
        .minBy { it.top }

    /** The emoji's CLDR name in the UI language, as the panel reads it (emoji/R5). */
    private fun name(emoji: String): String {
        val language = context.resources.configuration.locales[0].language.takeIf { it == "es" } ?: "en"
        val line = context.assets.open("emoji/names-$language.txt").bufferedReader().useLines { lines ->
            lines.firstOrNull { it.startsWith(emoji + "\t") }
        }
        assertNotNull("no name for $emoji", line)
        return line!!.split("\t")[1]
    }

    private companion object {
        const val GRINNING = "😀"
        const val CAT = "🐱"
    }
}
