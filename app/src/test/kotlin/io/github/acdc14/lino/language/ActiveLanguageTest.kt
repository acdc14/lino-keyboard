package io.github.acdc14.lino.language

import io.github.acdc14.lino.ime.ImeHarness
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ActiveLanguageTest {
    private val enabled = listOf("es", "en")

    private fun active(device: String, stored: String? = null) = ActiveLanguage(enabled, device, stored) {}.current

    private fun shown(ime: ImeHarness) = ime.view.keyboardLayout!!.language

    @Test
    fun `default enabled language from device`() {
        val available = setOf("es", "en")::contains
        assertEquals(listOf("es"), ActiveLanguage.enabled(null, "es", "en", available))
        assertEquals(listOf("en"), ActiveLanguage.enabled(null, "en", "en", available))
        assertEquals(listOf("en"), ActiveLanguage.enabled(null, "de", "en", available))
        // A stored list wins; unknown entries are dropped, and an empty result falls back to the default.
        assertEquals(listOf("en", "es"), ActiveLanguage.enabled("en,xx,es,en", "es", "en", available))
        assertEquals(listOf("es"), ActiveLanguage.enabled("xx", "es", "en", available))
        for ((qualifiers, language) in listOf("es-rMX" to "es", "en" to "en", "de" to "en")) {
            RuntimeEnvironment.setQualifiers(qualifiers)
            val ime = ImeHarness(languages = null)
            assertEquals(qualifiers, listOf(language), ime.service.languages.enabled)
            assertEquals(qualifiers, language, shown(ime))
        }
    }

    @Test
    fun `initial language from device`() {
        assertEquals("es", active("es"))
        assertEquals("en", active("en"))
        assertEquals("es", active("de"))
        RuntimeEnvironment.setQualifiers("es")
        assertEquals("es", shown(ImeHarness()))
        RuntimeEnvironment.setQualifiers("de")
        assertEquals("es", shown(ImeHarness()))
    }

    @Test
    fun `active language persists`() {
        RuntimeEnvironment.setQualifiers("es")
        val first = ImeHarness()
        assertEquals("es", shown(first))
        first.swipeSpace(first.view.width / 4f)
        assertEquals("en", shown(first))
        first.service.onDestroy()
        val restarted = ImeHarness()
        assertEquals("en", restarted.service.languages.current)
        assertEquals("en", shown(restarted))
    }

    @Test
    fun `unknown stored language falls back`() {
        assertEquals("es", active("en", stored = "xx"))
        RuntimeEnvironment.setQualifiers("en")
        val filesDir = RuntimeEnvironment.getApplication().filesDir
        File(filesDir, "prefs.json").writeText("""{"version": 1, "values": {"active_language": "xx"}}""")
        assertEquals("es", shown(ImeHarness()))
    }

    @Test
    fun `cycle wraps and notifies`() {
        val saved = mutableListOf<String>()
        val heard = mutableListOf<String>()
        val languages = ActiveLanguage(listOf("es", "en", "pt"), "es", null) { saved += it }
        languages.addListener { heard += it }
        assertEquals("pt", languages.peek(-1))
        assertEquals("en", languages.cycle(1))
        assertEquals("pt", languages.cycle(1))
        assertEquals("es", languages.cycle(1))
        assertEquals("pt", languages.cycle(-1))
        assertEquals(listOf("en", "pt", "es", "pt"), saved)
        assertEquals(saved, heard)
    }
}
