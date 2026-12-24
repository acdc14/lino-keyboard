package io.github.acdc14.lino.ime

import android.os.Process
import android.text.InputType
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.layout.LongPressFirst
import io.github.acdc14.lino.settings.SettingsActivity
import io.github.acdc14.lino.settings.Style
import io.github.acdc14.lino.settings.StyleSession
import io.github.acdc14.lino.theme.RowPitch
import io.github.acdc14.lino.theme.SideMargin
import io.github.acdc14.lino.theme.ThemeMode
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The style screen's temporary style reaches only its own test field (settings/R12). */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w360dp-h740dp-xxhdpi")
class TemporaryStyleTest {
    private val other = Process.myUid() + 1
    private var caller = Process.myUid()

    @After
    fun tearDown() = StyleSession.publish(null)

    private fun harness() = ImeHarness(testField()) { callerUid = { caller } }

    /** What the keyboard shows now, from the parts each style setting changes. */
    private data class Look(
        val palette: String?,
        val dark: Boolean?,
        val pitch: RowPitch,
        val margin: SideMargin,
        val rows: Int,
        val eHint: String?,
        val popups: Boolean
    )

    private fun look(ime: ImeHarness): Look {
        ImeHarness.layOut(ime.frame)
        val e = ime.index("e")
        return Look(
            ime.view.theme?.paletteId,
            ime.view.theme?.isDark,
            ime.view.pitch,
            ime.frame.sideMargin,
            ime.view.keyboardLayout!!.rows.size,
            if (e >= 0) ime.view.shownHint(e) else null,
            ime.view.pressPopups
        )
    }

    private val savedLook = Look("lino", false, RowPitch.NORMAL, SideMargin.NONE, 4, "é", true)

    @Test
    fun `only the test field sees the temporary style`() {
        val ime = harness()
        assertEquals(savedLook, look(ime))
        StyleSession.publish(TRIED)
        ime.newField(testField())
        assertEquals(Look("graphite", true, RowPitch.HIGH, SideMargin.LARGE, 5, null, false), look(ime))
        StyleSession.publish(TRIED.copy(numberRow = false, longPressFirst = LongPressFirst.NUMBERS, keyHints = true))
        assertEquals("3", look(ime).eHint)
        // Another app's field right after: the saved style from its first frame.
        caller = other
        ime.newField(ImeHarness.textField())
        assertEquals(savedLook, look(ime))
    }

    @Test
    fun `a copied field gets the saved style`() {
        val ime = harness()
        StyleSession.publish(TRIED)
        caller = other
        // Every value of the test field's EditorInfo, marker included: only the uid differs.
        val copy = testField().apply { packageName = "io.github.acdc14.lino" }
        ime.newField(
            EditorInfo().apply {
                inputType = copy.inputType
                imeOptions = copy.imeOptions
                privateImeOptions = copy.privateImeOptions
                packageName = copy.packageName
            }
        )
        assertEquals(savedLook, look(ime))
    }

    @Test
    fun `keyboard listens only while it shows the test field`() {
        // Other tests' keyboards may still show a test field: count from here.
        val before = StyleSession.listening
        val ime = harness()
        assertEquals(before + 1, StyleSession.listening)
        ime.newField(EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT })
        assertEquals(before, StyleSession.listening)
        ime.newField(testField())
        assertEquals(before + 1, StyleSession.listening)
        ime.service.onFinishInputView(true)
        assertEquals(before, StyleSession.listening)
        // A keyboard shown in other fields only, never destroyed, isn't kept by the session.
        ImeHarness(EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT })
        assertEquals(before, StyleSession.listening)
    }

    @Test
    fun `applies only while the screen is in front`() {
        val ime = harness()
        StyleSession.publish(TRIED)
        ime.newField(testField())
        assertEquals("graphite", look(ime).palette)
        // Paused, left, or another page: the screen withdraws the style, and the open field shows the saved one.
        StyleSession.publish(null)
        assertEquals(savedLook, look(ime))
        ime.newField(testField())
        assertEquals(savedLook, look(ime))
    }

    @Test
    fun `changes show while typing`() {
        val ime = harness()
        StyleSession.publish(SAVED)
        ime.newField(testField())
        ime.type("hol")
        assertEquals("hol", ime.input.composing)
        StyleSession.publish(SAVED.copy(palette = "graphite", numberRow = true, keyHints = false))
        val now = look(ime)
        assertEquals("graphite", now.palette)
        assertEquals(5, now.rows)
        assertNull(now.eHint)
        // The input view wasn't finished: the word is still being typed.
        assertEquals("hol", ime.input.composing)
        ime.type("a")
        assertEquals("hola", ime.input.composing)
    }

    @Test
    fun `texture off shows at once`() {
        val ime = harness()
        StyleSession.publish(SAVED)
        ime.newField(testField())
        assertEquals(true, ime.view.theme?.weave)
        assertNotNull(ime.view.weave)
        StyleSession.publish(SAVED.copy(linenTexture = false))
        assertEquals(false, ime.view.theme?.weave)
        assertNull(ime.view.weave)
        assertNull(ime.frame.strip.weave)
        // Another app's field: the saved setting, with it.
        caller = other
        ime.newField(ImeHarness.textField())
        assertNotNull(ime.view.weave)
        assertNotNull(ime.frame.strip.weave)
    }

    @Test
    fun `settings shortcut stays on the style screen`() {
        val ime = harness()
        StyleSession.publish(TRIED.copy(numberRow = false))
        ime.newField(testField())
        ime.chooseHeld(",", 1)
        assertNull(shadowOf(ime.service).nextStartedActivity)
        assertTrue(ime.text.isEmpty())
        caller = other
        ime.newField(ImeHarness.textField())
        ime.chooseHeld(",", 1)
        assertEquals(SettingsActivity::class.java.name, shadowOf(ime.service).nextStartedActivity?.component?.className)
    }

    companion object {
        val SAVED = Style(ThemeMode.SYSTEM, "lino", RowPitch.NORMAL, SideMargin.NONE, false, LongPressFirst.ACCENTS, true, true, true)
        val TRIED = Style(ThemeMode.DARK, "graphite", RowPitch.HIGH, SideMargin.LARGE, true, LongPressFirst.ACCENTS, false, false, true)

        /** As the style screen builds it. */
        fun testField() = ImeHarness.textField().apply {
            imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
            privateImeOptions = StyleSession.FIELD_MARKER
        }
    }
}
