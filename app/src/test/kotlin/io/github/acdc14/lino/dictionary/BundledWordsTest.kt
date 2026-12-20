package io.github.acdc14.lino.dictionary

import io.github.acdc14.lino.autocorrect.Autocorrect
import io.github.acdc14.lino.suggest.SuggestionEngine
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the real bundled dictionaries offer. */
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

    @Test
    fun `unblocked words are corrections`() {
        assertEquals("amarillo", Autocorrect.correction(es, "amarilo"))
    }
}
