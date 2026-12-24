package io.github.acdc14.lino.glide

import io.github.acdc14.lino.dictionary.Dictionary
import io.github.acdc14.lino.layout.LayoutFixtures
import io.github.acdc14.lino.learning.LearnedIndex
import io.github.acdc14.lino.suggest.SuggestFixtures
import io.github.acdc14.lino.suggest.SuggestionEngine
import java.io.File
import java.util.concurrent.Executor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** glide/R2. */
@RunWith(RobolectricTestRunner::class)
class GlideEngineTest {
    /** Runs what it was given only when asked. */
    private class Queue : Executor {
        private val tasks = ArrayDeque<Runnable>()

        override fun execute(task: Runnable) {
            tasks += task
        }

        fun run() {
            while (tasks.isNotEmpty()) tasks.removeFirst().run()
        }
    }

    private val background = Queue()
    private val main = Queue()
    private val frame = GlideFixtures.frame(LayoutFixtures.ES)
    private val keys = GlideKeys.of(frame)
    private val results = ArrayList<List<String>>()
    private var words: GlideWords? = GlideWords(SuggestFixtures.dictionary("es"))
    private var created = 0
    private val engine =
        GlideEngine({ words }, background, main) { dictionary, keys ->
            created++
            PathRecognizer(dictionary, keys)
        }

    private fun draw(word: String) = engine.recognize(GlideFixtures.stroke(frame, word), keys) { results += it }

    @Test
    fun `stale results dropped`() {
        draw("hola")
        assertEquals("nothing runs on the caller's thread", 0, created)
        background.run()
        // The next key, or a field change, before the result arrives.
        engine.cancel()
        main.run()
        draw("hola")
        engine.cancel()
        background.run()
        main.run()
        assertEquals(emptyList<List<String>>(), results)

        draw("gato")
        background.run()
        draw("casa")
        background.run()
        main.run()
        assertEquals("only the newest stroke's", listOf("casa"), results.map { it.first() })
    }

    @Test
    fun `the stroke is read as it was when it ended`() {
        val stroke = GlideFixtures.stroke(frame, "hola")
        engine.recognize(stroke, keys) { results += it }
        stroke.clear()
        stroke.add(0f, 0f, 0)
        background.run()
        main.run()
        assertEquals("hola", results.single().first())
    }

    @Test
    fun `one recognizer per dictionary and placing`() {
        engine.prepare(keys)
        draw("hola")
        words = GlideWords(words!!.dictionary, LearnedIndex(mapOf("wifi" to 9)))
        draw("hola")
        background.run()
        assertEquals(1, created)
        engine.release()
        words = null
        draw("hola")
        background.run()
        main.run()
        assertEquals("no dictionary, no words", listOf(emptyList<String>()), results)
        assertEquals(1, created)
    }

    @Test
    fun `words come from the suggestions' dictionary`() {
        val suggestions = SuggestionEngine({ File("src/main/assets/${Dictionary.asset(it)}").readBytes() }, Runnable::run, Runnable::run)
        assertNull(suggestions.glideWords())
        suggestions.setLanguage("es")
        suggestions.offensiveWords = true
        val now = suggestions.glideWords()!!
        assertEquals("es", now.dictionary.language)
        assertEquals(true, now.offensive)
    }
}
