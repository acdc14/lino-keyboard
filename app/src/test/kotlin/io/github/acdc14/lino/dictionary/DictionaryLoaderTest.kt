package io.github.acdc14.lino.dictionary

import io.github.acdc14.lino.dictionary.Dictionary.Error
import io.github.acdc14.lino.dictionary.Dictionary.Result
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.suggest.SuggestionEngine
import java.util.concurrent.Executor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DictionaryLoaderTest {
    private val valid =
        DictionaryBuilder.build(
            "es",
            listOf(DictionaryBuilder.Entry("hola", 200, false), DictionaryBuilder.Entry("canción", 150, false)),
            Dictionary.BUDGET_BYTES
        )

    private fun error(bytes: ByteArray?, language: String = "es") = (Dictionary.read(bytes, language) as? Result.Failed)?.error

    @Test
    fun `corrupt asset is rejected`() {
        for (cut in listOf(2, 7, valid.size - 1)) assertEquals("cut at $cut", Error.TRUNCATED, error(valid.copyOf(cut)))
        assertEquals(Error.BAD_MAGIC, error(valid.copyOf().also { it[0] = 0 }))
        assertEquals(Error.BAD_VERSION, error(valid.copyOf().also { it[Dictionary.MAGIC.size] = 9 }))
        assertEquals(Error.WRONG_LANGUAGE, error(valid, "en"))
        assertEquals(Error.MISSING, error(null))
        assertEquals(2, (Dictionary.read(valid, "es") as Result.Loaded).dictionary.size)

        // The keyboard keeps typing with a rejected dictionary: no suggestions, the error logged without words.
        val errors = mutableListOf<Pair<String, Error>>()
        val engine = SuggestionEngine({ valid.copyOf(7) }, Runnable::run, Runnable::run) { language, e -> errors += language to e }
        engine.setLanguage("es")
        assertNull(engine.language)
        assertEquals(listOf("es" to Error.TRUNCATED), errors)
        var candidates: List<String>? = null
        engine.lookup("ho") { candidates = it }
        assertEquals(emptyList<String>(), candidates)

        val ime =
            ImeHarness {
                suggestionLoader = Executor(Runnable::run)
                dictionarySource = { valid.copyOf(7) }
            }
        assertNull(ime.service.suggestions.language)
        ime.type("hola")
        assertEquals("hola", ime.text)
    }
}
