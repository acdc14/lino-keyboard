package io.github.acdc14.lino.dictionary

import io.github.acdc14.lino.autocorrect.Autocorrect
import io.github.acdc14.lino.layout.KeyNeighbours
import io.github.acdc14.lino.layout.LayoutFixtures
import io.github.acdc14.lino.suggest.SuggestionEngine
import io.github.acdc14.lino.suggest.Words
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What the real bundled dictionaries offer. */
@RunWith(RobolectricTestRunner::class)
class BundledWordsTest {
    private val es by lazy { load("es") }
    private val en by lazy { load("en") }

    private fun load(language: String) = (
        Dictionary.read(
            File("src/main/assets/${Dictionary.asset(language)}").readBytes(),
            language
        ) as Dictionary.Result.Loaded
        ).dictionary

    private fun Dictionary.flagged(word: String) = exactRange(word).any { word(it) == word && isOffensive(it) }

    @Test
    fun `everyday words are suggested`() {
        assertEquals("perro", SuggestionEngine.candidates(es, "perr").first())
        assertEquals("serie", SuggestionEngine.candidates(es, "seri").first())
        assertTrue(SuggestionEngine.candidates(en, "screw").containsAll(listOf("screw", "screws")))
        assertTrue(es.flagged("sexo"))
        assertTrue(es.flagged("puta"))
        assertTrue(en.flagged("fuck"))
    }

    /** What the strip offers for [typed], in slot order without the typed word. */
    private fun offered(dictionary: Dictionary, typed: String, autocorrect: Boolean): List<String> {
        var slots = emptyList<String>()
        val engine = SuggestionEngine({ File("src/main/assets/${Dictionary.asset(it)}").readBytes() }, Runnable::run, Runnable::run)
        engine.setLanguage(dictionary.language)
        val neighbours = KeyNeighbours.of(if (dictionary === es) LayoutFixtures.ES else LayoutFixtures.EN)
        engine.lookup(typed, correct = autocorrect, withEmoji = false, neighbours = neighbours) {
            slots = Words.slots(typed, it.completions, it.correction, it.corrections)
        }
        return slots.drop(1).filter(String::isNotEmpty)
    }

    @Test
    fun `typos get their word`() {
        for (autocorrect in listOf(false, true)) {
            assertTrue("world" in offered(en, "werld", autocorrect))
            assertEquals(setOf("cerro", "perro"), offered(es, "werro", autocorrect).toSet())
        }
    }

    @Test
    fun `known words only get much more common corrections`() {
        assertTrue("hello" in offered(en, "jello", autocorrect = false))
        assertFalse("jueves" in offered(es, "jueces", autocorrect = false))
    }

    @Test
    fun `a typo at the start still completes`() {
        for (autocorrect in listOf(false, true)) {
            assertTrue("certificado" in offered(es, "xertif", autocorrect))
            assertTrue("certificado" in offered(es, "wertif", autocorrect))
            assertTrue("tomorrow" in offered(en, "yomorr", autocorrect))
            assertEquals(SuggestionEngine.candidates(es, "certif").take(2), offered(es, "certif", autocorrect))
        }
    }

    @Test
    fun `short words get their correction`() {
        assertTrue("que" in offered(es, "qeu", autocorrect = false))
        assertTrue("the" in offered(en, "teh", autocorrect = false))
        assertTrue("the" in offered(en, "hte", autocorrect = false))
        assertEquals(SuggestionEngine.candidates(es, "con").filter { it != "con" }.take(2), offered(es, "con", autocorrect = false))
    }

    @Test
    fun `unblocked words are corrections`() {
        assertEquals("amarillo", Autocorrect.correction(es, "amarilo"))
    }
}
