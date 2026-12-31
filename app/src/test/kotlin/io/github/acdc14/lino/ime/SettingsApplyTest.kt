package io.github.acdc14.lino.ime

import android.graphics.RectF
import android.text.InputType
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.gestures.drag
import io.github.acdc14.lino.gestures.field
import io.github.acdc14.lino.gestures.steps
import io.github.acdc14.lino.gestures.words
import io.github.acdc14.lino.glide.glide
import io.github.acdc14.lino.glide.glideHarness
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.settings.Intensity
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.suggest.SuggestFixtures
import io.github.acdc14.lino.theme.RowPitch
import io.github.acdc14.lino.theme.ShiftState
import io.github.acdc14.lino.theme.SideMargin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class SettingsApplyTest {
    @Test
    fun `keyboard applies settings on show`() {
        val ime = ImeHarness()
        assertEquals("lino", ime.view.theme?.paletteId)
        assertEquals(RowPitch.NORMAL, ime.view.pitch)
        assertFalse(ime.index("1") >= 0)

        val prefs = ime.service.prefs
        prefs.putString(SettingsRepository.KEY_THEME, "dark")
        prefs.putString(SettingsRepository.KEY_PALETTE, "graphite")
        prefs.putString(SettingsRepository.KEY_LANGUAGES, "en")
        prefs.putString(SettingsRepository.KEY_VIBRATION, "on")
        prefs.putString(SettingsRepository.KEY_INTENSITY, "soft")
        prefs.putString(SettingsRepository.KEY_SOUND, "off")
        prefs.putString(SettingsRepository.KEY_POPUP, "false")
        prefs.putString(SettingsRepository.KEY_AUTO_CAPS, "false")
        prefs.putString(SettingsRepository.KEY_DOUBLE_SPACE, "false")
        prefs.putString(SettingsRepository.KEY_BACK_TO_LETTERS, "false")
        prefs.putString(SettingsRepository.KEY_NUMBER_ROW, "true")
        prefs.putString(SettingsRepository.KEY_LONG_PRESS_FIRST, "numbers")
        prefs.putString(SettingsRepository.KEY_HEIGHT, "high")
        prefs.putString(SettingsRepository.KEY_LONG_PRESS, "long")
        // Not live: nothing changes until the next show.
        assertEquals("lino", ime.view.theme?.paletteId)
        ime.setting(SettingsRepository.KEY_LONG_PRESS, "long")

        val view = ime.view
        assertEquals("graphite", view.theme?.paletteId)
        assertTrue(view.theme!!.isDark)
        assertEquals(listOf("en"), ime.service.languages.enabled)
        assertEquals("en", view.keyboardLayout?.language)
        assertTrue(ime.service.feedback.haptics)
        assertEquals(Intensity.SOFT, ime.service.feedback.intensity)
        assertFalse(ime.service.feedback.sounds)
        assertFalse(view.pressPopups)
        assertEquals(RowPitch.HIGH, view.pitch)
        assertEquals(LongPressDelay.LONG.ms, view.longPressDelay)
        // Number row: the digits above the letters.
        val one = view.frame!!.keys[ime.index("1")]
        val q = view.frame!!.keys[ime.index("q")]
        assertTrue(one.plate.bottom <= q.plate.top)
        // Auto caps off: an empty sentence field starts lowercase.
        assertEquals(ShiftState.OFF, view.shift)
        // Double space off.
        ime.type("a")
        ime.tap(Key.Type.SPACE)
        ime.tap(Key.Type.SPACE)
        assertEquals("a  ", ime.text)
        // Back to letters off.
        ime.tapLabel("?123")
        ime.tap("'")
        assertEquals(Layer.SYMBOLS, view.layer)
    }

    @Test
    fun `looks apply on show`() {
        val ime = ImeHarness { prefs.putString(SettingsRepository.KEY_THEME, "light") }
        val e = ime.index("e")
        val edge = ime.view.frame!!.keys[ime.index("q")].plate.left
        assertEquals("é", ime.view.shownHint(e))
        assertNotNull(ime.view.weave)
        ime.setting(SettingsRepository.KEY_LONG_PRESS_FIRST, "numbers")
        assertEquals("3", ime.view.shownHint(e))
        ime.chooseHeld("e")
        assertEquals("3", ime.text)
        ime.setting(SettingsRepository.KEY_HINTS, "false")
        assertNull(ime.view.shownHint(e))
        ime.setting(SettingsRepository.KEY_LINEN_TEXTURE, "false")
        assertNull(ime.view.weave)
        ime.setting(SettingsRepository.KEY_SIDE_MARGIN, "large")
        val margin = SideMargin.LARGE.dp * ime.view.resources.displayMetrics.density
        assertEquals(edge + margin, ime.view.frame!!.keys[ime.index("q")].plate.left, 1f)
    }

    @Test
    fun `gestures apply on show`() {
        // Each off and then on, by what the same slide does.
        val glide = glideHarness { prefs.putString(SettingsRepository.KEY_GLIDE_TYPING, "false") }
        glide.glide("hola")
        assertEquals("", glide.text)
        glide.setting(SettingsRepository.KEY_GLIDE_TYPING, "true")
        glide.glide("hola")
        assertEquals("hola", glide.text.trim())

        val ime = ImeHarness(languages = listOf("es"))
        ime.field("uno dos")
        ime.drag(Key.Type.SPACE, -ime.steps(1), -ime.steps(2))
        assertEquals("cursor gesture off", ime.text.length, ime.input.selStart)
        ime.setting(SettingsRepository.KEY_CURSOR_GESTURE, "true")
        ime.field("uno dos")
        ime.drag(Key.Type.SPACE, -ime.steps(1), -ime.steps(2))
        assertEquals("uno dos", ime.text)
        assertEquals("cursor gesture on", "uno dos".length - 2, ime.input.selStart)

        ime.field("uno dos")
        ime.drag(Key.Type.DELETE, -ime.words(1))
        assertTrue("delete gesture off: ${ime.text}", ime.text.startsWith("uno d"))
        ime.setting(SettingsRepository.KEY_DELETE_GESTURE, "true")
        ime.field("uno dos")
        ime.drag(Key.Type.DELETE, -ime.words(1))
        assertEquals("delete gesture on", "uno ", ime.text)
    }

    @Test
    fun `offensive words apply on show`() {
        val ime = SuggestFixtures.harness()
        fun offered(): List<String> {
            ime.type("zur")
            ime.idle()
            return ime.frame.strip.slots.also { repeat("zur".length) { ime.tap(Key.Type.DELETE) } }
        }
        assertFalse("zurubio" in offered())
        ime.service.prefs.putString(SettingsRepository.KEY_OFFENSIVE_WORDS, "true")
        assertFalse("zurubio" in offered())
        ime.setting(SettingsRepository.KEY_OFFENSIVE_WORDS, "true")
        assertTrue("zurubio" in offered())
    }

    @Test
    @Config(qualifiers = "land")
    fun `landscape stays at 48 dp whatever the height`() {
        val ime = ImeHarness()
        for (height in listOf("low", "normal", "high")) {
            ime.setting(SettingsRepository.KEY_HEIGHT, height)
            assertEquals(height, 48f, ime.view.pitch.pitchDp)
        }
    }

    @Test
    fun `single language drops the switch item on show`() {
        val ime = ImeHarness(languages = listOf("es", "en"))
        assertTrue(ime.view.languageSwipe)
        assertEquals(listOf("Switch language", "Lino Keyboard settings", "One-handed mode"), ime.chooseHeld(","))
        ime.setting(SettingsRepository.KEY_LANGUAGES, "es")
        assertEquals(listOf("es"), ime.service.languages.enabled)
        assertFalse(ime.view.languageSwipe)
        assertEquals(listOf("Lino Keyboard settings", "One-handed mode"), ime.chooseHeld(","))
    }

    @Test
    fun `currency follows region on show`() {
        var region = "ES"
        val ime = ImeHarness { this.region = { region } }
        ime.view.layer = Layer.SYMBOLS
        assertTrue(ime.view.keyboardLayout!!.rows(Layer.SYMBOLS).flatten().any { it.output == "€" })
        region = "MX"
        ime.service.onStartInputView(ImeHarness.textField(), false)
        val page = ime.view.keyboardLayout!!.rows(Layer.SYMBOLS).flatten().map { it.output }
        assertTrue("$" in page)
        assertFalse("€" in page)
    }

    private fun items(ime: ImeHarness, output: String) = ime.view.frame!!.keys[ime.index(output)].key.longPress.joinToString(" ")

    @Test
    fun `digits on hold follow the number row`() {
        val ime = ImeHarness { prefs.putString(SettingsRepository.KEY_NUMBER_ROW, "true") }
        assertEquals("", items(ime, "q"))
        assertEquals("é è ë ê", items(ime, "e"))
        val (x, y) = ime.center("q")
        ime.touch(MotionEvent.ACTION_DOWN, 0, x, y)
        ime.advance(LongPressDelay.NORMAL.ms)
        assertFalse(ime.view.longPress.isOpen)
        ime.touch(MotionEvent.ACTION_UP, 0, x, y)
        assertEquals("q", ime.text)
        ime.service.prefs.putString(SettingsRepository.KEY_NUMBER_ROW, "false")
        assertEquals("", items(ime, "q"))
        ime.setting(SettingsRepository.KEY_NUMBER_ROW, "false")
        assertEquals("1", items(ime, "q"))
        assertEquals("é 3 è ë ê", items(ime, "e"))
    }

    @Test
    fun `numbers first only without the number row`() {
        val ime = ImeHarness {
            prefs.putString(SettingsRepository.KEY_NUMBER_ROW, "true")
            prefs.putString(SettingsRepository.KEY_LONG_PRESS_FIRST, "numbers")
        }
        assertEquals("é è ë ê", items(ime, "e"))
        assertEquals("é", ime.view.shownHint(ime.index("e")))
        ime.setting(SettingsRepository.KEY_NUMBER_ROW, "false")
        assertEquals("3 é è ë ê", items(ime, "e"))
        assertEquals("3", ime.view.shownHint(ime.index("e")))
    }

    @Test
    @Config(qualifiers = "land")
    fun `no side margins in landscape`() {
        val ime = ImeHarness()
        ime.setting(SettingsRepository.KEY_SIDE_MARGIN, "none")
        val none = ime.view.frame!!.keys.map { RectF(it.hit) to RectF(it.plate) }
        ime.setting(SettingsRepository.KEY_SIDE_MARGIN, "large")
        assertEquals(SideMargin.NONE, ime.frame.sideMargin)
        assertEquals(0f, ime.view.frame!!.insets.left)
        assertEquals(none, ime.view.frame!!.keys.map { RectF(it.hit) to RectF(it.plate) })
    }

    @Test
    fun `always suggestions applies on show and restart`() {
        fun info(at: Int) = EditorInfo().apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            initialSelStart = at
            initialSelEnd = at
        }
        for (restart in listOf(false, true)) {
            val ime = SuggestFixtures.harness(info(0)) { prefs.putString(SettingsRepository.KEY_ALWAYS_SUGGESTIONS, "false") }
            val strip = ime.frame.strip
            fun turn(on: Boolean) {
                ime.service.prefs.putString(SettingsRepository.KEY_ALWAYS_SUGGESTIONS, "$on")
                ime.idle()
                assertEquals("not live", if (on) View.GONE else View.VISIBLE, strip.visibility)
                val now = info(ime.text.length)
                ime.service.onStartInput(now, restart)
                ime.service.onStartInputView(now, restart)
                ImeHarness.layOut(ime.frame)
                ime.idle()
            }
            ime.type("ho")
            turn(on = true)
            assertEquals(View.VISIBLE, strip.visibility)
            assertEquals("ho", strip.slots[0])
            assertTrue("hola" in strip.slots)
            ime.type("la")
            assertEquals("hola", ime.text)
            turn(on = false)
            assertEquals(View.GONE, strip.visibility)
            assertNull(ime.input.composing)
            assertEquals("hola", ime.text)
            ime.type("s")
            assertEquals("holas", ime.text)
        }
    }
}
