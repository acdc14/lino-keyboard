package io.github.acdc14.lino.e2e

import android.os.Build
import android.view.WindowInsets
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import io.github.acdc14.lino.R
import io.github.acdc14.lino.emoji.EmojiRecents
import io.github.acdc14.lino.ime.LinoInputMethodService
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.settings.SettingsRepository
import org.junit.Assert.assertEquals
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

    /** With the number row on, a held accent goes to the query, never to the app; a result types only itself (049: emoji/R3 AC13). */
    @Test
    fun searchKeepsAccentsInTheQuery() {
        device.executeShellCommand("ime disable $LINO_ID")
        AppPrefs.of(context).apply {
            putString(LinoInputMethodService.KEY_ENABLED, "es")
            putString(SettingsRepository.KEY_NUMBER_ROW, "true")
        }
        try {
            keyboard.open()
            keyboard.tap(context.getString(R.string.KEY_EMOJI))
            keyboard.tap(context.getString(R.string.EMOJI_SEARCH))
            keyboard.waitKey("q", shown = true)
            keyboard.hold("a")
            keyboard.type("rbol")
            // The query box reads the query.
            keyboard.waitKey("árbol", shown = true)
            val tree = name(TREE)
            keyboard.tap(tree)
            // Only the emoji: neither the held á nor the letters reached the field.
            keyboard.waitText("field_text", TREE)
        } finally {
            AppPrefs.of(context).putString(SettingsRepository.KEY_NUMBER_ROW, "false")
        }
    }

    /** The system's own Back, not a call to the key handler (077: emoji/R2 AC7). */
    @Test
    fun backLeavesThePanelAndTheSearch() {
        device.executeShellCommand("ime disable $LINO_ID")
        AppPrefs.of(context).putString(LinoInputMethodService.KEY_ENABLED, "es")
        keyboard.open()
        keyboard.type("ho")
        keyboard.tap(context.getString(R.string.KEY_EMOJI))
        keyboard.waitKey(context.getString(R.string.EMOJI_SEARCH), shown = true)
        device.pressBack()
        keyboard.waitKey("q", shown = true)
        keyboard.waitText("field_text", "ho")
        keyboard.type("la")
        keyboard.waitText("field_text", "hola")

        keyboard.tap(context.getString(R.string.KEY_EMOJI))
        keyboard.tap(context.getString(R.string.EMOJI_SEARCH))
        keyboard.waitKey("q", shown = true)
        keyboard.type("ga")
        keyboard.waitKey("ga", shown = true)
        device.pressBack()
        // The emoji key is on the letters, not in the search nor the panel.
        keyboard.waitKey("ga", shown = false)
        keyboard.waitKey(context.getString(R.string.KEY_EMOJI), shown = true)
        keyboard.waitKey("q", shown = true)
        keyboard.waitText("field_text", "hola")
        device.pressBack()
        keyboard.waitHidden()
    }

    /** The tabs where the strip was, tapped for real, with the app's room untouched (079: emoji/R10 AC12). */
    @Test
    fun tabsInTheStripsPlace() {
        device.executeShellCommand("ime disable $LINO_ID")
        AppPrefs.of(context).putString(LinoInputMethodService.KEY_ENABLED, "es")
        keyboard.open()
        keyboard.type("ho")
        val top = keyboardTop()
        val food = context.getString(R.string.EMOJI_TAB_FOOD_DRINK)
        val apple = name(APPLE)
        keyboard.tap(context.getString(R.string.KEY_EMOJI))
        keyboard.waitKey(food, shown = true, KeyboardDriver.FIRST_LOAD_MS)
        assertEquals("panel open", top, keyboardTop())
        assertEquals("tabs right under the app", top, keyboard.key(food).top)
        keyboard.tap(food)
        keyboard.waitKey(apple, shown = true)
        assertEquals("on a tab", top, keyboardTop())
        device.pressBack()
        keyboard.waitKey("q", shown = true)
        keyboard.type("la")
        keyboard.waitText("field_text", "hola")
        assertEquals("letters again", top, keyboardTop())

        keyboard.tap(context.getString(R.string.KEY_EMOJI))
        keyboard.tap(food)
        keyboard.tap(apple)
        keyboard.waitText("field_text", "hola$APPLE")
        assertEquals("emoji typed", top, keyboardTop())
    }

    /** Where the app's room ends, as the system tells the app; its views don't show it: they go on under the keyboard. */
    private fun keyboardTop(): Int {
        device.waitForIdle()
        var top = 0
        instrumentation.runOnMainSync {
            val host = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).single().window.decorView
            val insets = host.rootWindowInsets
            val keyboard =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    insets.getInsets(WindowInsets.Type.ime()).bottom
                } else {
                    @Suppress("DEPRECATION") // the API 29 way
                    insets.systemWindowInsetBottom
                }
            top = host.height - keyboard
        }
        assertTrue("no keyboard: $top", top < device.displayHeight)
        return top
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
        const val TREE = "🌳"
        const val APPLE = "🍎"
    }
}
