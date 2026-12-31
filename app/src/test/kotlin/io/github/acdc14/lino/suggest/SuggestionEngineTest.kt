package io.github.acdc14.lino.suggest

import io.github.acdc14.lino.dictionary.Dictionary
import io.github.acdc14.lino.dictionary.DictionaryBuilder
import io.github.acdc14.lino.dictionary.DictionaryBuilder.Entry
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.layout.KeyNeighbours
import io.github.acdc14.lino.layout.LayoutFixtures
import io.github.acdc14.lino.learning.FakeLearnedWords
import io.github.acdc14.lino.learning.LearningMode
import io.github.acdc14.lino.learning.LearningPolicy
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class SuggestionEngineTest {
    private val es =
        listOf(
            Entry("canción", 155, false),
            Entry("canciones", 151, false),
            Entry("canciller", 110, false),
            Entry("casa", 180, false),
            Entry("cama", 120, false),
            Entry("hola", 170, false),
            Entry("holanda", 60, false),
            Entry("hola", 170, false),
            Entry("holgazán", 40, true),
            Entry("mielga", 200, true),
            Entry("mientras", 150, false)
        )
    private val en = listOf(Entry("hello", 200, false), Entry("help", 150, false))
    private val sources = mapOf("es" to DictionaryBuilder.build("es", es, BUDGET), "en" to DictionaryBuilder.build("en", en, BUDGET))

    /** Runs queued tasks only when the test says so. */
    private class Queue : Executor {
        val tasks = ArrayDeque<Runnable>()

        override fun execute(command: Runnable) {
            tasks += command
        }

        fun runAll() {
            while (tasks.isNotEmpty()) tasks.removeFirst().run()
        }
    }

    private fun engine(background: Executor = Executor(Runnable::run), loads: MutableList<String> = mutableListOf()) = SuggestionEngine({
        loads += it
        sources[it]
    }, background, Runnable::run)

    private fun SuggestionEngine.lookupNow(word: String): List<String> {
        var out: List<String>? = null
        lookup(word) { out = it }
        return out!!
    }

    @Test
    fun `offensive words follow the setting`() {
        val engine = engine().apply { setLanguage("es") }
        assertEquals(listOf("mientras"), engine.lookupNow("mie"))
        engine.offensiveWords = true
        assertEquals(listOf("mielga", "mientras"), engine.lookupNow("mie"))
        engine.offensiveWords = false
        assertEquals(listOf("mientras"), engine.lookupNow("mie"))
    }

    @Test
    fun `accent insensitive prefix`() {
        val engine = engine().apply { setLanguage("es") }
        assertEquals(listOf("canción", "canciones"), engine.lookupNow("cancio"))
        assertEquals(listOf("canción", "canciones", "canciller"), engine.lookupNow("canci"))
        assertEquals("canción", engine.lookupNow("canció").first())
        // The bundled Spanish dictionary.
        val bundled = SuggestionEngine({ File("src/main/assets/${Dictionary.asset(it)}").readBytes() }, Runnable::run, Runnable::run)
        bundled.setLanguage("es")
        assertEquals("canción", bundled.lookupNow("cancio").first())
        val hol = bundled.lookupNow("Hol")
        assertTrue(hol.toString(), hol.size == SuggestionEngine.MAX_CANDIDATES && hol.all { it.startsWith("Hol") })
    }

    @Test
    fun `keeps typed case`() {
        val engine = engine().apply { setLanguage("es") }
        assertEquals("Hola", engine.lookupNow("Hol").first())
        assertTrue(engine.lookupNow("Hol").all { it.first().isUpperCase() })
        assertEquals("HOLA", engine.lookupNow("HOL").first())
        assertEquals("hola", engine.lookupNow("hol").first())
    }

    @Test
    fun `no match no candidates`() {
        val engine = engine().apply { setLanguage("es") }
        assertEquals(emptyList<String>(), engine.lookupNow("zzz"))
        assertEquals(emptyList<String>(), engine.lookupNow(""))
        // Offensive words are known but never offered; duplicates collapse.
        assertEquals(listOf("hola", "holanda"), engine.lookupNow("hol"))
    }

    @Test
    fun `dictionary follows active language`() {
        val loads = mutableListOf<String>()
        val background = Queue()
        val engine = engine(background, loads)
        engine.setLanguage("es")
        background.runAll()
        assertEquals("es", engine.language)
        engine.setLanguage("en")
        assertNull("es released on switch", engine.language)
        background.runAll()
        assertEquals("en", engine.language)
        var out: List<String>? = null
        engine.lookup("hel") { out = it }
        background.runAll()
        assertEquals(listOf("hello", "help"), out)
        assertEquals(listOf("es", "en"), loads)

        // The keyboard switches dictionaries with the language swipe.
        val ime = ImeHarness { suggestionLoader = Executor(Runnable::run) }
        val first = ime.service.languages.current
        assertEquals(first, ime.service.suggestions.language)
        val next = ime.service.languages.cycle(1)
        assertNotEquals(first, next)
        assertEquals(next, ime.service.suggestions.language)
    }

    @Test
    fun `stale results dropped`() {
        val background = Queue()
        val engine = engine(background).apply { setLanguage("es") }
        background.runAll()
        val results = mutableListOf<List<String>>()
        engine.lookup("ca") { results += it }
        engine.lookup("cas") { results += it }
        background.runAll()
        assertEquals(listOf(listOf("casa")), results)
    }

    @Test
    fun `lookup runs off main thread`() {
        val worker = Executors.newSingleThreadExecutor()
        val started = CountDownLatch(1)
        val release = CountDownLatch(1)
        var deliveredFrom: Thread? = null
        val background = Executor { task ->
            worker.execute {
                started.countDown()
                release.await(WAIT_S, TimeUnit.SECONDS)
                task.run()
            }
        }
        val done = CountDownLatch(1)
        val engine = SuggestionEngine({ sources[it] }, background, {
            deliveredFrom = Thread.currentThread()
            it.run()
        })
        engine.lookup("ca") { done.countDown() }
        // The call returned while the background task is still held.
        assertEquals(1L, done.count)
        assertTrue(started.await(WAIT_S, TimeUnit.SECONDS))
        release.countDown()
        assertTrue(done.await(WAIT_S, TimeUnit.SECONDS))
        assertNotEquals(Thread.currentThread(), deliveredFrom)
        worker.shutdown()
    }

    @Test
    fun `corrections never delay typing`() {
        val background = Queue()
        val learned = FakeLearnedWords("hoka" to LearningPolicy.threshold(near = true))
        val engine = SuggestionEngine({ sources[it] }, background, Runnable::run, store = learned)
        var searches = 0
        engine.onSearch = { searches++ }
        engine.setLanguage("es")
        background.runAll()
        val neighbours = KeyNeighbours.of(LayoutFixtures.ES)
        val results = mutableListOf<List<String>>()
        fun ask(word: String) = engine.lookup(word, correct = false, withEmoji = false, neighbours = neighbours) {
            results +=
                it.corrections.words
        }
        // Nothing runs on the caller; a lookup a newer key replaced searches and delivers nothing.
        ask("hoka")
        ask("cada")
        assertTrue(results.isEmpty())
        assertEquals(0, searches)
        background.runAll()
        assertEquals(1, results.size)
        assertTrue("casa" in results.single())
        assertEquals("one for an unknown word of 4", 1, searches)
        // Two letters: no search.
        results.clear()
        ask("hl")
        background.runAll()
        assertEquals(listOf(emptyList<String>()), results)
        assertEquals("none for two letters", 1, searches)
        // A learned word: none once learning is on, one before.
        ask("hoka")
        background.runAll()
        assertEquals("not learned yet", 2, searches)
        engine.setLearning(LearningMode.AUTOMATIC)
        background.runAll()
        results.clear()
        ask("hoka")
        background.runAll()
        assertEquals(listOf(emptyList<String>()), results)
        assertEquals("none for a learned word", 2, searches)
    }

    @Test
    fun `expiry runs off main thread once a day`() {
        val background = Queue()
        val store = FakeLearnedWords("zorb" to 1)
        val day = LearningPolicy.DAY_MS
        var now = 31 * day
        val engine = SuggestionEngine({ sources[it] }, background, Runnable::run, store = store, clock = { now })
        engine.expire()
        // Asked for, not run on the caller's thread.
        assertEquals(0, store.expiries)
        background.runAll()
        assertEquals(1, store.expiries)
        assertTrue(store.rows.isEmpty())
        // Again the same day: no query.
        now += day / 2
        engine.expire()
        background.runAll()
        assertEquals(1, store.expiries)
        now += day
        engine.expire()
        background.runAll()
        assertEquals(2, store.expiries)
    }

    private companion object {
        const val BUDGET = Dictionary.BUDGET_BYTES
        const val WAIT_S = 5L
    }
}
