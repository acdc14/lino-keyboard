package io.github.acdc14.lino.language

import android.os.LocaleList
import android.view.MotionEvent
import android.view.ViewConfiguration
import io.github.acdc14.lino.R
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.suggest.SuggestFixtures
import java.util.concurrent.Executor
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class LanguageSwitchTest {
    @Before
    fun spanish() = RuntimeEnvironment.setQualifiers("es")

    private fun shown(ime: ImeHarness) = ime.view.keyboardLayout!!.language

    private val slop get() = ViewConfiguration.get(RuntimeEnvironment.getApplication()).scaledTouchSlop.toFloat()

    @Test
    fun `comma menu cycles languages`() {
        val ime = ImeHarness(cursorGesture = true)
        assertEquals("es", shown(ime))
        ime.chooseHeld(",")
        assertEquals("en", shown(ime))
        assertEquals("English", ime.view.spaceLabel)
        ime.chooseHeld(",")
        assertEquals("es", shown(ime))
        assertEquals("Español", ime.view.spaceLabel)
        assertEquals("", ime.text)
    }

    @Test
    fun `no language key in any case`() {
        for (languages in listOf(listOf("es", "en"), listOf("es"))) {
            for (cursor in listOf(true, false)) {
                for (exploring in listOf(true, false)) {
                    val ime = ImeHarness(languages = languages, cursorGesture = cursor) { touchExploration = { exploring } }
                    val where = "$languages cursor=$cursor exploring=$exploring"
                    val keys = ime.view.frame!!.keys
                    val bottom = keys.filter { it.hit.bottom == keys.maxOf { k -> k.hit.bottom } }
                    assertEquals(
                        where,
                        listOf(Key.Type.LAYER, Key.Type.CHARACTER, Key.Type.EMOJI, Key.Type.SPACE, Key.Type.CHARACTER, Key.Type.ENTER),
                        bottom.map { it.key.type }
                    )
                    keys.indices.filter { keys[it].key.type != Key.Type.EMOJI && keys[it].key.type != Key.Type.LAYER }.forEach { i ->
                        ime.touch(MotionEvent.ACTION_DOWN, 0, keys[i].plate.centerX(), keys[i].plate.centerY())
                        ime.touch(MotionEvent.ACTION_UP, 0, keys[i].plate.centerX(), keys[i].plate.centerY())
                    }
                    assertEquals(where, "es", shown(ime))
                    assertEquals(where, 0, ime.pickerShown)
                }
            }
        }
    }

    @Test
    fun `long press space opens ime picker`() {
        for (languages in listOf(listOf("es", "en"), listOf("es"))) {
            for (cursor in listOf(true, false)) {
                for (layer in listOf(Layer.LETTERS, Layer.SYMBOLS)) {
                    val ime = ImeHarness(languages = languages, cursorGesture = cursor)
                    ime.view.layer = layer
                    ime.hold(Key.Type.SPACE)
                    val where = "$languages cursor=$cursor $layer"
                    assertEquals(where, 1, ime.pickerShown)
                    assertEquals(where, "", ime.text)
                    assertEquals(where, "es", shown(ime))
                }
            }
        }
    }

    @Test
    fun `space swipe switches language`() {
        val ime = ImeHarness()
        ime.swipeSpace(slop * 3)
        assertEquals("en", shown(ime))
        assertEquals("", ime.text)
    }

    @Test
    fun `space swipe left goes back`() {
        val ime = ImeHarness()
        ime.swipeSpace(slop * 3)
        assertEquals("en", shown(ime))
        ime.swipeSpace(-slop * 3)
        assertEquals("es", shown(ime))
        assertEquals("", ime.text)
    }

    @Test
    fun `one switch per swipe`() {
        val ime = ImeHarness()
        ime.swipeSpace(slop * 20, steps = 20)
        assertEquals("en", shown(ime))
    }

    @Test
    fun `space swipe yields to cursor gesture`() {
        val ime = ImeHarness(cursorGesture = true)
        ime.swipeSpace(slop * 3)
        assertEquals("es", shown(ime))
    }

    @Test
    fun `small move on space types space`() {
        val ime = ImeHarness()
        ime.swipeSpace(slop / 2)
        assertEquals(" ", ime.text)
        assertEquals("es", shown(ime))
    }

    @Test
    fun `the default follows the phone's language`() {
        for (stored in listOf(null, listOf("es"))) {
            var phone = "es"
            val ime =
                ImeHarness(languages = stored) {
                    phoneLocales = { LocaleList.forLanguageTags(phone) }
                    suggestionLoader = Executor(Runnable::run)
                    dictionarySource = { SuggestFixtures.dictionaries[it] }
                }
            assertEquals("es", shown(ime))
            phone = "en"
            ime.service.onStartInputView(ImeHarness.textField(), false)
            val expected = if (stored == null) "en" else "es"
            assertEquals(expected, shown(ime))
            assertEquals(expected, ime.service.suggestions.language)
            assertEquals(listOf(expected), ime.service.languages.enabled)
        }
    }

    @Test
    fun `the app's language doesn't choose the keyboard's`() {
        // The resources are in Lino's own language, es; the phone is in en.
        val ime = ImeHarness(languages = null) { phoneLocales = { LocaleList.forLanguageTags("en") } }
        assertEquals(listOf("en"), ime.service.languages.enabled)
        assertEquals("en", shown(ime))
        assertEquals("Escritura", ime.service.getString(R.string.SETTINGS_TYPING))
        // Without that setting on the device, the resources' language is the phone's.
        val older = ImeHarness(languages = null) { phoneLocales = { null } }
        assertEquals(listOf("es"), older.service.languages.enabled)
    }
}
