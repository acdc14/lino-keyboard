package io.github.acdc14.lino.suggest

import android.text.InputType
import android.view.View
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.glide.glide
import io.github.acdc14.lino.glide.glideHarness
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.ime.LinoInputMethodService
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.suggest.SuggestFixtures.tapStripSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** suggestions/R14: suggestions in the fields that ask for none, when the user wants them. */
@RunWith(RobolectricTestRunner::class)
class AlwaysSuggestionsTest {
    private fun field(variation: Int = 0, flagged: Boolean = true) = EditorInfo().apply {
        inputType = InputType.TYPE_CLASS_TEXT or variation or if (flagged) InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS else 0
    }

    /** Autocorrect and glide on, so only the field and the setting decide. */
    private fun LinoInputMethodService.helpOn(always: Boolean) {
        prefs.putString(SettingsRepository.KEY_ALWAYS_SUGGESTIONS, "$always")
        prefs.putString(SettingsRepository.KEY_AUTOCORRECT, "true")
        prefs.putString(SettingsRepository.KEY_GLIDE_TYPING, "true")
    }

    @Test
    fun `off changes nothing`() {
        val ime = SuggestFixtures.harness(field(), "en") { helpOn(always = false) }
        assertEquals(View.GONE, ime.frame.strip.visibility)
        ime.type("teh")
        ime.idle()
        assertNull(ime.input.composing)
        ime.tap(Key.Type.SPACE)
        assertEquals("teh ", ime.text)
        val glide = glideHarness(field()) { helpOn(always = false) }
        glide.glide("hola")
        assertEquals("", glide.text)
    }

    @Test
    fun `a flagged field gets suggestions`() {
        val ime =
            SuggestFixtures.harness(field()) { prefs.putString(SettingsRepository.KEY_ALWAYS_SUGGESTIONS, "true") }
        assertEquals(View.VISIBLE, ime.frame.strip.visibility)
        assertEquals(listOf("", "", ""), ime.frame.strip.slots)
        ime.type("cancio")
        ime.idle()
        ime.tapStripSlot(ime.frame.strip.slots.indexOf("canción"))
        assertEquals("canción ", ime.text)
        ime.clear()
        ime.type("hoka")
        ime.idle()
        assertTrue("hola" in ime.frame.strip.slots)
        ime.clear()
        ime.type("gato")
        ime.idle()
        assertEquals("🐈", ime.frame.strip.emoji)
    }

    @Test
    fun `flagged addresses get completions only`() {
        for (variation in listOf(InputType.TYPE_TEXT_VARIATION_URI, InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)) {
            fun shown(flagged: Boolean, typed: String): List<String> {
                val ime = SuggestFixtures.harness(field(variation, flagged), "en") { helpOn(always = true) }
                ime.type(typed)
                ime.idle()
                return ime.frame.strip.slots.also {
                    ime.tap(Key.Type.SPACE)
                    assertEquals("$typed ", ime.text)
                }
            }
            for (typed in listOf("te", "teh", "beau")) assertEquals(typed, shown(false, typed), shown(true, typed))
            assertTrue("beautiful" in shown(true, "beau"))
            assertFalse("the" in shown(true, "teh"))
            val glide = glideHarness(field(variation)) { helpOn(always = true) }
            glide.glide("hola")
            assertEquals("", glide.text)
        }
    }
}
