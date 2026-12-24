package io.github.acdc14.lino.settings

import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings as SystemSettings
import android.util.SparseArray
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import androidx.activity.ComponentDialog
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onChildren
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.test.platform.app.InstrumentationRegistry
import io.github.acdc14.lino.ime.ImeFrame
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.layout.LongPressFirst
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.theme.RowPitch
import io.github.acdc14.lino.theme.SideMargin
import io.github.acdc14.lino.theme.ThemeMode
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowDialog

/** The style screen (settings/R11), its temporary style (settings/R12) and the keyboard drawing (settings/R13). */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h740dp-xxhdpi")
class StyleScreenTest {
    @get:Rule
    val rule = createAndroidComposeRule<SettingsActivity>()

    @After
    fun tearDown() = StyleSession.publish(null)

    private val prefs get() = AppPrefs.of(rule.activity)
    private val editor get() = rule.activity.styleEditor

    private fun openStyle() {
        rule.onNodeWithText("Keyboard style").performScrollTo().performClick()
        rule.onNodeWithTag(STYLE_TAG).assertIsDisplayed()
    }

    private fun choose(row: String, option: String) {
        rule.onNodeWithText(row).performScrollTo().performClick()
        rule.onNode(hasText(option) and hasAnyAncestor(isDialog())).performClick()
    }

    private fun back() {
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
    }

    private fun onMain() = rule.onNodeWithText("Keyboard style").assertIsDisplayed()

    private fun dialog() = rule.onNode(isDialog())

    @Test
    fun `style rows live on their screen`() {
        rule.onNode(hasText("Keyboard style") and hasText("Lino · System default")).performScrollTo().assertIsDisplayed()
        for (row in ROWS) rule.onAllNodesWithText(row).assertCountEquals(0)
        openStyle()
        // Compared in pairs at one scroll position: scrolling moves them.
        ROWS.zipWithNext().forEach { (a, b) ->
            rule.onNodeWithText(b).performScrollTo()
            assertTrue(
                "$a before $b",
                rule.onNodeWithText(a).getUnclippedBoundsInRoot().top < rule.onNodeWithText(b).getUnclippedBoundsInRoot().top
            )
        }
    }

    @Test
    fun `buttons follow the changes`() {
        openStyle()
        rule.onNodeWithText("Save").assertIsNotEnabled()
        rule.onNodeWithText("Discard").assertIsNotEnabled()
        choose("Keyboard height", "High")
        rule.onNodeWithText("Save").assertIsEnabled()
        rule.onNodeWithText("Discard").assertIsEnabled()
        // Put back by hand: no change.
        choose("Keyboard height", "Normal")
        rule.onNodeWithText("Save").assertIsNotEnabled()
        rule.onNodeWithText("Discard").assertIsNotEnabled()
    }

    @Test
    fun `save stores the changes`() {
        openStyle()
        choose("Theme", "Dark")
        rule.onNodeWithTag(PALETTE_SUMMARY_TAG).performClick()
        rule.onNodeWithText("Graphite").performClick()
        back()
        choose("Keyboard height", "High")
        choose("Side margins", "Large")
        choose("First on long-press", "Numbers")
        rule.onNodeWithText("Key hints").performScrollTo().performClick()
        rule.onNodeWithText("Key press popup").performScrollTo().performClick()
        rule.onNodeWithText("Number row").performScrollTo().performClick()
        rule.onNodeWithText("Linen texture").performScrollTo().performClick()
        for (key in STYLE_KEYS) assertNull(key, prefs.string(key))
        rule.onNodeWithText("Save").performClick()
        val expected =
            mapOf(
                SettingsRepository.KEY_THEME to "dark",
                SettingsRepository.KEY_PALETTE to "graphite",
                SettingsRepository.KEY_HEIGHT to "high",
                SettingsRepository.KEY_SIDE_MARGIN to "large",
                SettingsRepository.KEY_LONG_PRESS_FIRST to "numbers",
                SettingsRepository.KEY_HINTS to "false",
                SettingsRepository.KEY_POPUP to "false",
                SettingsRepository.KEY_NUMBER_ROW to "true",
                SettingsRepository.KEY_LINEN_TEXTURE to "false"
            )
        assertEquals(expected, STYLE_KEYS.associateWith { prefs.string(it) })
        // Nothing else written.
        assertNull(prefs.string(SettingsRepository.KEY_SOUND))
        assertNull(prefs.string(SettingsRepository.KEY_AUTOCORRECT))
        rule.onNodeWithTag(STYLE_TAG).assertIsDisplayed()
        rule.onNodeWithText("Style saved").assertIsDisplayed()
        rule.onNodeWithText("Save").assertIsNotEnabled()
    }

    @Test
    fun `discard can be undone`() {
        openStyle()
        val saved = editor.saved
        choose("Keyboard height", "High")
        rule.onNodeWithText("Key hints").performScrollTo().performClick()
        rule.onNodeWithText("Number row").performScrollTo().performClick()
        val changed = editor.draft
        rule.onNodeWithText("Discard").performClick()
        assertEquals(saved, editor.draft)
        for (key in STYLE_KEYS) assertNull(key, prefs.string(key))
        rule.onNodeWithText("Changes discarded").assertIsDisplayed()
        rule.onNodeWithText("Undo").performClick()
        assertEquals(changed, editor.draft)
        assertEquals(changed.copy(height = RowPitch.HIGH, keyHints = false, numberRow = true), changed)
        rule.onNodeWithText("Save").assertIsEnabled()
    }

    @Test
    fun `leaving asks only with changes`() {
        // Without changes: back and the top bar arrow leave at once.
        openStyle()
        back()
        onMain()
        dialog().assertDoesNotExist()
        openStyle()
        rule.onNodeWithContentDescription("Back").performClick()
        onMain()
        dialog().assertDoesNotExist()
        // With changes: Keep editing, the dialog's back, and back again.
        openStyle()
        choose("Keyboard height", "High")
        back()
        dialog().assertIsDisplayed()
        rule.onNodeWithText("Keep editing").performClick()
        dialog().assertDoesNotExist()
        rule.onNodeWithTag(STYLE_TAG).assertIsDisplayed()
        assertTrue(editor.changed)
        back()
        dialog().assertIsDisplayed()
        rule.runOnUiThread { (ShadowDialog.getLatestDialog() as ComponentDialog).onBackPressedDispatcher.onBackPressed() }
        rule.waitForIdle()
        dialog().assertDoesNotExist()
        rule.onNodeWithTag(STYLE_TAG).assertIsDisplayed()
        assertEquals(RowPitch.HIGH, editor.draft.height)
        // A tap outside the dialog is Keep editing too.
        back()
        dialog().assertIsDisplayed()
        rule.runOnUiThread {
            // What the window hands the dialog when a touch lands outside it.
            val dialog = ShadowDialog.getLatestDialog()
            val now = SystemClock.uptimeMillis()
            for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
                val event = MotionEvent.obtain(now, now, action, OUTSIDE, OUTSIDE, 0)
                dialog.onTouchEvent(event)
                event.recycle()
            }
        }
        rule.waitForIdle()
        dialog().assertDoesNotExist()
        assertTrue(editor.changed)
        // Save: stored, main page.
        back()
        rule.onNode(hasText("Save") and hasAnyAncestor(isDialog())).performClick()
        onMain()
        assertEquals("high", prefs.string(SettingsRepository.KEY_HEIGHT))
        // Discard: not stored, main page; the arrow asks too.
        openStyle()
        rule.onNodeWithText("Key hints").performScrollTo().performClick()
        rule.onNodeWithContentDescription("Back").performClick()
        rule.onNode(hasText("Discard") and hasAnyAncestor(isDialog())).performClick()
        onMain()
        assertNull(prefs.string(SettingsRepository.KEY_HINTS))
        assertFalse(editor.changed)
    }

    @Test
    fun `palette page keeps the changes`() {
        openStyle()
        rule.onNodeWithTag(PALETTE_SUMMARY_TAG).performClick()
        rule.onNodeWithText("Graphite").performClick()
        back()
        dialog().assertDoesNotExist()
        rule.onNodeWithTag(STYLE_TAG).assertIsDisplayed()
        rule.onNode(hasText("Palette") and hasText("Graphite")).assertIsDisplayed()
        assertNull(prefs.string(SettingsRepository.KEY_PALETTE))
    }

    @Test
    fun `screen follows the temporary theme`() {
        assertEquals(true, lightBars())
        openStyle()
        choose("Theme", "Dark")
        assertEquals(false, lightBars())
        assertNull(prefs.string(SettingsRepository.KEY_THEME))
        back()
        rule.onNode(hasText("Discard") and hasAnyAncestor(isDialog())).performClick()
        onMain()
        assertEquals(true, lightBars())
    }

    private fun lightBars(): Boolean {
        rule.waitForIdle()
        val window = rule.activity.window
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        assertEquals(bars.isAppearanceLightStatusBars, bars.isAppearanceLightNavigationBars)
        return bars.isAppearanceLightStatusBars
    }

    @Test
    fun `changes survive rotation`() {
        openStyle()
        choose("Keyboard height", "High")
        rule.activityRule.scenario.recreate()
        rule.onNodeWithTag(STYLE_TAG).assertIsDisplayed()
        rule.onNode(hasText("Keyboard height") and hasText("High")).assertIsDisplayed()
        back()
        dialog().assertIsDisplayed()
        rule.activityRule.scenario.recreate()
        dialog().assertIsDisplayed()
        assertEquals(RowPitch.HIGH, editor.draft.height)
    }

    @Test
    fun `process death drops the changes`() {
        val first = Robolectric.buildActivity(SettingsActivity::class.java).setup()
        val saved = first.get().styleEditor.saved
        first.get().styleEditor.change(saved.copy(height = RowPitch.HIGH, theme = ThemeMode.DARK))
        first.get().styleEditor.leaving = true
        val state = Bundle()
        first.saveInstanceState(state)
        // A new process: a new activity from the saved state alone, with a new ViewModel store.
        val restored = Robolectric.buildActivity(SettingsActivity::class.java).setup(state).get()
        assertEquals(saved, restored.styleEditor.draft)
        assertFalse(restored.styleEditor.changed)
        assertFalse(restored.styleEditor.leaving)
        assertNull(AppPrefs.of(restored).string(SettingsRepository.KEY_HEIGHT))
    }

    @Test
    fun `save leaves other settings alone`() {
        openStyle()
        choose("Keyboard height", "High")
        // Another setting written meanwhile, as another screen or process would.
        prefs.putString(SettingsRepository.KEY_SOUND, "on")
        rule.onNodeWithText("Save").performClick()
        assertEquals("on", prefs.string(SettingsRepository.KEY_SOUND))
        assertEquals("high", prefs.string(SettingsRepository.KEY_HEIGHT))
    }

    @Test
    fun `test field text is not saved`() {
        linoActive()
        openStyle()
        val field = editText()
        rule.runOnUiThread { field.setText("zorblat secreto") }
        rule.waitForIdle()
        assertEquals("zorblat secreto", editor.text)
        assertFalse(field.isSaveEnabled)
        val state = Bundle()
        rule.activityRule.scenario.onActivity { InstrumentationRegistry.getInstrumentation().callActivityOnSaveInstanceState(it, state) }
        assertFalse(state.deepText().contains("secreto"))
        // The marker the keyboard checks, and no learning from here (settings/R12).
        assertEquals(StyleSession.FIELD_MARKER, field.privateImeOptions)
        assertTrue(field.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0)
    }

    @Test
    fun `drawing only when Lino is not active`() {
        val screen = ScreenFixture(setup = SetupState.NOT_ENABLED)
        screen.show(rule)
        rule.onNodeWithText("Keyboard style").performScrollTo().performClick()
        rule.onNodeWithTag(DRAWING_TAG).assertExists()
        rule.onNodeWithTag(TEST_FIELD_TAG).assertDoesNotExist()
        rule.onNodeWithText("Choose Lino as your keyboard to try it by typing.").assertExists()
        choose("Keyboard height", "High")
        screen.setup = SetupState.NOT_CURRENT
        rule.waitForIdle()
        rule.onNodeWithTag(DRAWING_TAG).assertExists()
        screen.setup = SetupState.READY
        rule.waitForIdle()
        rule.onNodeWithTag(TEST_FIELD_TAG).assertExists()
        rule.onNodeWithTag(DRAWING_TAG).assertDoesNotExist()
        screen.setup = SetupState.NOT_CURRENT
        rule.waitForIdle()
        rule.onNodeWithTag(DRAWING_TAG).assertExists()
        assertEquals(RowPitch.HIGH, screen.style.draft.height)
        assertEquals(RowPitch.HIGH, screen.drawn?.height)
    }

    @Test
    fun `drawing follows the changes`() {
        openStyle()
        val frame = drawing()
        val start = frame.keyboard.run { listOf(theme, pitch, keyboardLayout?.rows?.size) }
        choose("Theme", "Dark")
        assertEquals(true, drawing().theme?.isDark)
        rule.onNodeWithTag(PALETTE_SUMMARY_TAG).performClick()
        rule.onNodeWithText("Graphite").performClick()
        assertEquals("graphite", drawing().theme?.paletteId)
        back()
        choose("Keyboard height", "High")
        assertEquals(RowPitch.HIGH, drawing().keyboard.pitch)
        choose("Side margins", "Large")
        assertEquals(SideMargin.LARGE, drawing().sideMargin)
        val e = { drawing().keyboard.let { k -> k.frame!!.keys.indexOfFirst { it.key.output == "e" } } }
        ImeHarness.layOut(drawing())
        assertEquals("é", drawing().keyboard.shownHint(e()))
        choose("First on long-press", "Numbers")
        ImeHarness.layOut(drawing())
        assertEquals("3", drawing().keyboard.shownHint(e()))
        rule.onNodeWithText("Key hints").performScrollTo().performClick()
        ImeHarness.layOut(drawing())
        assertNull(drawing().keyboard.shownHint(e()))
        rule.onNodeWithText("Number row").performScrollTo().performClick()
        assertEquals((start[2] as Int) + 1, drawing().keyboard.keyboardLayout?.rows?.size)
        // The key press popup changes nothing in it.
        val before = drawing().keyboard.run { listOf(theme, pitch, keyboardLayout, showHints) }
        rule.onNodeWithText("Key press popup").performScrollTo().performClick()
        assertEquals(before, drawing().keyboard.run { listOf(theme, pitch, keyboardLayout, showHints) })
        assertNotNull(start[0])
    }

    @Test
    fun `drawing takes no input`() {
        openStyle()
        val node = rule.onNodeWithContentDescription("Keyboard drawing")
        node.assertExists()
        node.onChildren().assertCountEquals(0)
        rule.onAllNodes(hasContentDescription("Keyboard drawing")).assertCountEquals(1)
        val frame = drawing()
        ImeHarness.layOut(frame)
        node.performTouchInput { click(center) }
        node.performTouchInput { longClick(center) }
        rule.waitForIdle()
        val keys = frame.keyboard.frame!!.keys.indices
        assertTrue(keys.none { frame.keyboard.isKeyPressed(it) })
        assertFalse(frame.keyboard.longPress.isOpen)
        assertEquals(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS, frame.importantForAccessibility)
    }

    @Test
    @Config(qualifiers = "w800dp-h360dp-land")
    fun `drawing scrolls with the list in landscape`() {
        openStyle()
        val node = rule.onNodeWithContentDescription("Keyboard drawing")
        val before = node.getUnclippedBoundsInRoot().top
        node.performTouchInput { swipeUp(startY = bottom - 1f, endY = top + 1f) }
        rule.waitForIdle()
        assertTrue("the list didn't scroll", node.getUnclippedBoundsInRoot().top < before)
        val frame = drawing()
        assertTrue(frame.keyboard.frame!!.keys.indices.none { frame.keyboard.isKeyPressed(it) })
    }

    @Test
    fun `linen texture switch`() {
        openStyle()
        val title = "Linen texture"
        rule.onNode(hasText(title) and hasText("A subtle weave behind the keys. The colors stay the same without it."))
            .performScrollTo()
            .assertIsDisplayed()
        // Right after Palette.
        val above = rule.onNodeWithText("Palette").getUnclippedBoundsInRoot()
        val below = rule.onNodeWithText("Keyboard height").getUnclippedBoundsInRoot()
        val own = rule.onNodeWithText(title).getUnclippedBoundsInRoot()
        assertTrue(own.top >= above.bottom && own.bottom <= below.top)
        assertNotNull(drawing().keyboard.weave)
        rule.onNodeWithText(title).performClick()
        assertEquals(false, drawing().keyboard.theme?.weave)
        assertNull(drawing().keyboard.weave)
        assertNull(prefs.string(SettingsRepository.KEY_LINEN_TEXTURE))
        rule.onNodeWithText("Save").performClick()
        rule.waitForIdle()
        assertEquals("false", prefs.string(SettingsRepository.KEY_LINEN_TEXTURE))
        assertNull(ImeHarness().view.weave)
    }

    @Test
    fun `side margins choice`() {
        openStyle()
        val title = "Side margins"
        fun row(value: String) = rule.onNode(hasText(title) and hasText(value))
        row("None").performScrollTo().assertIsDisplayed()
        val above = rule.onNodeWithText("Keyboard height").getUnclippedBoundsInRoot()
        val below = rule.onNodeWithText("Number row").getUnclippedBoundsInRoot()
        val own = row("None").getUnclippedBoundsInRoot()
        assertTrue(own.top >= above.bottom && own.bottom <= below.top)
        row("None").performClick()
        for (option in listOf("None", "Small", "Medium", "Large")) {
            rule.onNode(hasText(option) and hasAnyAncestor(isDialog())).assertIsDisplayed()
        }
        rule.onNode(hasText("Large") and hasAnyAncestor(isDialog())).performClick()
        row("Large").assertIsDisplayed()
        rule.onNodeWithText("Save").performClick()
        // Stored: the keyboard reads it at its next show.
        val ime = ImeHarness()
        assertEquals(12f * ime.view.resources.displayMetrics.density, ime.view.frame!!.insets.left, 0.5f)
    }

    @Test
    fun `first on long-press choice`() {
        openStyle()
        val title = "First on long-press"
        fun row(value: String) = rule.onNode(hasText(title) and hasText(value))
        row("Accents").performScrollTo().assertIsDisplayed()
        val above = rule.onNodeWithText("Number row").getUnclippedBoundsInRoot()
        val below = rule.onNodeWithText("Key hints").getUnclippedBoundsInRoot()
        val own = row("Accents").getUnclippedBoundsInRoot()
        assertTrue(own.top >= above.bottom && own.bottom <= below.top)
        row("Accents").performClick()
        rule.onNodeWithText("Holding e types é; the 3 is beside it").assertIsDisplayed()
        rule.onNodeWithText("Holding e types 3; the é is beside it").assertIsDisplayed()
        rule.onNode(hasText("Numbers") and hasAnyAncestor(isDialog())).performClick()
        row("Numbers").assertIsDisplayed()
        // Number row on, not saved yet: the row is disabled with its text; off again, the earlier choice.
        rule.onNodeWithText("Number row").performScrollTo().performClick()
        row("Available with the number row off").performScrollTo().assertIsNotEnabled()
        rule.onNodeWithText("Number row").performScrollTo().performClick()
        row("Numbers").performScrollTo().assertIsEnabled()
        rule.onNodeWithText("Save").performClick()
        val ime = ImeHarness()
        assertEquals("3", ime.view.shownHint(ime.index("e")))
        assertEquals(LongPressFirst.NUMBERS, editor.saved.longPressFirst)
    }

    /** The drawing's frame in the activity's views. */
    private fun drawing(): ImeFrame {
        rule.waitForIdle()
        return checkNotNull(find(rule.activity.window.decorView, ImeFrame::class.java)) { "no drawing" }
    }

    private fun editText(): EditText {
        rule.waitForIdle()
        return checkNotNull(find(rule.activity.window.decorView, EditText::class.java)) { "no test field" }
    }

    private fun <T : View> find(view: View, type: Class<T>): T? {
        if (type.isInstance(view)) return type.cast(view)
        if (view is ViewGroup) for (i in 0 until view.childCount) find(view.getChildAt(i), type)?.let { return it }
        return null
    }

    /** Lino enabled and selected, then the activity checks again on resume (settings/R2). */
    private fun linoActive() {
        val id = "${rule.activity.packageName}/.ime.LinoInputMethodService"
        val info = InputMethodInfo(rule.activity.packageName, "${rule.activity.packageName}.ime.LinoInputMethodService", "Lino", null)
        shadowOf(rule.activity.getSystemService(InputMethodManager::class.java)).setEnabledInputMethodInfoList(listOf(info))
        SystemSettings.Secure.putString(rule.activity.contentResolver, SystemSettings.Secure.DEFAULT_INPUT_METHOD, id)
        rule.activityRule.scenario.moveToState(Lifecycle.State.STARTED)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        rule.waitForIdle()
    }

    /** Every string in the bundle, nested bundles and arrays included. */
    private fun Bundle.deepText(): String = keySet().joinToString("\n") { key ->
        @Suppress("DEPRECATION")
        when (val value = get(key)) {
            is Bundle -> value.deepText()

            is SparseArray<*> -> (0 until value.size()).joinToString {
                (value.valueAt(it) as? Bundle)?.deepText()
                    ?: value.valueAt(it).toString()
            }

            else -> "$key=$value"
        }
    }

    private companion object {
        const val OUTSIDE = -100f
        val ROWS =
            listOf(
                "Theme",
                "Palette",
                "Linen texture",
                "Keyboard height",
                "Side margins",
                "Number row",
                "First on long-press",
                "Key hints",
                "Key press popup"
            )
        val STYLE_KEYS =
            listOf(
                SettingsRepository.KEY_THEME,
                SettingsRepository.KEY_PALETTE,
                SettingsRepository.KEY_HEIGHT,
                SettingsRepository.KEY_SIDE_MARGIN,
                SettingsRepository.KEY_LONG_PRESS_FIRST,
                SettingsRepository.KEY_HINTS,
                SettingsRepository.KEY_POPUP,
                SettingsRepository.KEY_NUMBER_ROW,
                SettingsRepository.KEY_LINEN_TEXTURE
            )
    }
}
