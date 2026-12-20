package io.github.acdc14.lino.suggest

import android.text.InputType
import android.view.View
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.dictionary.Dictionary
import io.github.acdc14.lino.dictionary.DictionaryBuilder
import io.github.acdc14.lino.dictionary.DictionaryBuilder.Entry
import io.github.acdc14.lino.dictionary.Fold
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.KeyNeighbours
import io.github.acdc14.lino.layout.LayoutFixtures
import io.github.acdc14.lino.learning.LearnedIndex
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Corrections offered in the strip for a typo (suggestions/R12). */
@RunWith(RobolectricTestRunner::class)
class SuggestedCorrectionsTest {
    private val es = KeyNeighbours.of(LayoutFixtures.ES)

    private fun dictionary(vararg words: Pair<String, Int>, flagged: Set<String> = emptySet()): Dictionary {
        val bytes = DictionaryBuilder.build("es", words.map { (w, f) -> Entry(w, f, w in flagged) }, Dictionary.BUDGET_BYTES)
        return (Dictionary.read(bytes, "es") as Dictionary.Result.Loaded).dictionary
    }

    /** The strip's center and right slots for [typed]. */
    private fun offered(
        dictionary: Dictionary,
        typed: String,
        neighbours: KeyNeighbours = es,
        learned: LearnedIndex = LearnedIndex.EMPTY,
        offensive: Boolean = false
    ): List<String> {
        val words = SuggestionEngine.candidates(dictionary, typed, learned, offensive)
        val ranked = words.map { word -> word to (frequency(dictionary, word) ?: LEARNED) }
        val found = SuggestedCorrections.find(dictionary, typed, ranked, neighbours, learned, offensive)
        return Words.slots(typed, words, corrections = found).drop(1)
    }

    private fun frequency(dictionary: Dictionary, word: String): Int? =
        dictionary.exactRange(word).firstOrNull { dictionary.word(it).equals(word, ignoreCase = true) }?.let(dictionary::frequency)

    @Test
    fun `one edit away`() {
        val words = dictionary("planta" to 120, "sol" to 110)
        val typos =
            listOf("lanta", "plnta", "plant", "xplanta", "plaxnta", "plantax", "xlanta", "plaxta", "plantx", "lpanta", "palnta", "planat")
        // "plant" continues to it: a completion, not a correction.
        for (typo in typos) assertEquals(typo, listOf("planta", ""), offered(words, typo))
        assertEquals(listOf("Planta", ""), offered(words, "Plamta"))
        for (none in listOf("xlaxta", "plxxta", "abc1", "don't", "sl", "planta")) assertEquals(none, listOf("", ""), offered(words, none))
        assertEquals(listOf("sol", ""), offered(words, "spl"))
    }

    @Test
    fun `completions go first`() {
        val two = dictionary("camarero" to 100, "camaretas" to 90, "canare" to 120)
        assertEquals(listOf("camarero", "camaretas"), offered(two, "camare"))
        val one = dictionary("camarero" to 100, "canare" to 100)
        assertEquals(listOf("camarero", "canare"), offered(one, "camare"))
        val none = dictionary("canare" to 100, "casare" to 90)
        assertEquals(listOf("canare", "casare"), offered(none, "camare"))
    }

    @Test
    fun `reserved slot for a much more common word`() {
        fun slots(correction: Int) = offered(dictionary("camarero" to 60, "camaretas" to 50, "canare" to correction), "camare")
        assertEquals(listOf("camarero", "canare"), slots(100))
        assertEquals(listOf("camarero", "camaretas"), slots(99))
    }

    @Test
    fun `known words need a much more common correction`() {
        fun slots(correction: Int) = offered(dictionary("jueces" to 80, "jueves" to correction), "jueces")
        assertEquals(listOf("jueves", ""), slots(120))
        assertEquals(listOf("", ""), slots(119))
        // Three letters and known: none at all.
        assertEquals(listOf("", ""), offered(dictionary("con" to 60, "son" to 200), "con"))
    }

    @Test
    fun `neighbour keys rank higher`() {
        // "n" is beside "m"; "s" isn't.
        assertEquals(listOf("canare", "casare"), offered(dictionary("canare" to 100, "casare" to 100), "camare"))
        assertEquals(listOf("casare", "canare"), offered(dictionary("canare" to 100, "casare" to 121), "camare"))
        assertEquals(listOf("canare", "casare"), offered(dictionary("canare" to 100, "casare" to 119), "camare"))
        // Another layout, another order: "m" and "s" swap places.
        val key = { label: String -> LayoutFixtures.ES.rows.flatten().first { it.output == label } }
        val swapped =
            LayoutFixtures.ES.copy(
                rows = LayoutFixtures.ES.rows.map { row ->
                    row.map {
                        if (it.output == "n") {
                            key("s")
                        } else if (it.output == "s") {
                            key("n")
                        } else {
                            it
                        }
                    }
                }
            )
        assertEquals(
            listOf("casare", "canare"),
            offered(dictionary("canare" to 100, "casare" to 100), "camare", KeyNeighbours.of(swapped))
        )
        // "ñ" is a key beside "l", compared as "n".
        assertTrue(es.adjacent('l', 'n'))
        assertFalse(KeyNeighbours.of(LayoutFixtures.EN).adjacent('l', 'n'))
        assertEquals(('a'..'z').toSet(), es.letters)
    }

    @Test
    fun `learned words are corrections`() {
        val words = dictionary("casa" to 100)
        val learned = LearnedIndex(mapOf("zorblat" to 3))
        assertEquals(listOf("zorblat", ""), offered(words, "zorblst", learned = learned))
        assertEquals(listOf("", ""), offered(words, "zorblst", learned = LearnedIndex(mapOf("zorblat" to 2))))
        assertEquals(listOf("", ""), offered(words, "zorblst"))
        // A learned word is right as typed.
        assertEquals(listOf("", ""), offered(words, "zorblst", learned = LearnedIndex(mapOf("zorblat" to 3, "zorblst" to 3))))
        for (typo in listOf("orblat", "zorbat", "zorblatx", "ozrblat", "zorblta")) {
            assertEquals(typo, listOf("zorblat", ""), offered(words, typo, learned = learned))
        }
        assertEquals(listOf("", ""), offered(words, "zorblsx", learned = learned))
    }

    @Test
    fun `offensive corrections follow the setting`() {
        val words = dictionary("zurullo" to 150, flagged = setOf("zurullo"))
        assertEquals(listOf("", ""), offered(words, "zurulo"))
        assertEquals(listOf("zurullo", ""), offered(words, "zurulo", offensive = true))
        assertEquals(listOf("", ""), offered(words, "xurul"))
        assertEquals(listOf("zurullo", ""), offered(words, "xurul", offensive = true))
    }

    @Test
    fun `no corrections in addresses`() {
        for (variation in listOf(InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, InputType.TYPE_TEXT_VARIATION_URI)) {
            val ime = SuggestFixtures.harness(EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT or variation })
            ime.type("hoka")
            ime.idle()
            assertEquals(listOf("hoka", "", ""), ime.frame.strip.slots)
            repeat("hoka".length) { ime.tap(Key.Type.DELETE) }
            ime.type("cancio")
            ime.idle()
            assertEquals(listOf("cancio", "canción", "canciones"), ime.frame.strip.slots)
        }
        for (private in listOf(InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS)) {
            val ime = SuggestFixtures.harness(EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT or private })
            ime.type("hoka")
            ime.idle()
            assertEquals(View.GONE, ime.frame.strip.visibility)
            assertEquals(listOf("", "", ""), ime.frame.strip.slots)
        }
        val text = SuggestFixtures.harness(ImeHarness.textField())
        text.type("hoka")
        text.idle()
        assertTrue("hola" in text.frame.strip.slots)
    }

    @Test
    fun `completes a corrected start`() {
        val words = dictionary("certificado" to 120, "certificar" to 100, "certeza" to 90, "serpiente" to 110)
        assertEquals(listOf("certificado", "certificar"), offered(words, "xertif"))
        assertEquals(listOf("Certificado", "Certificar"), offered(words, "Xertif"))
        // A start with a word of its own gets that word only.
        assertEquals(listOf("serpiente", ""), offered(words, "serp"))
        // The whole word's correction first.
        val whole = dictionary("certificado" to 200, "certi" to 60)
        assertEquals(listOf("certi", "certificado"), offered(whole, "xerti"))
        // Three letters, or two typos: none.
        assertEquals(listOf("", ""), offered(words, "xer"))
        assertEquals(listOf("", ""), offered(words, "xwrtif"))
        // "n" is beside "m"; "s" isn't.
        assertEquals(listOf("canarero", "casarero"), offered(dictionary("canarero" to 100, "casarero" to 100), "camarer"))
    }

    @Test
    fun `corrected starts stay bounded`() {
        for ((language, layout) in listOf("es" to LayoutFixtures.ES, "en" to LayoutFixtures.EN)) {
            val bytes = File("src/main/assets/${Dictionary.asset(language)}").readBytes()
            val dictionary = (Dictionary.read(bytes, language) as Dictionary.Result.Loaded).dictionary
            val neighbours = KeyNeighbours.of(layout)
            val folded = List(dictionary.size) { Fold.word(dictionary.word(it)) }
            val sizes = HashMap<String, Int>()
            for (word in folded) for (n in 3..5) if (word.length >= n) sizes.merge(word.substring(0, n), 1, Int::plus)
            // The 4-letter start with the most words one typo away.
            fun reach(key: String) = SuggestedCorrections.starts(key, neighbours).keys.sumOf { sizes[it] ?: 0 }
            val worst = sizes.keys.filter { it.length == 4 && it.all { c -> c in neighbours.letters } }.maxBy(::reach)
            val costs = SuggestedCorrections.starts(worst, neighbours)

            var visited = 0
            val fast = SuggestedCorrections.completed(dictionary, worst, neighbours, false, emptySet()) { visited++ }
            val plain =
                folded.indices.filter { !dictionary.isOffensive(it) && dictionary.frequency(it) >= SuggestedCorrections.MIN_FREQUENCY }
                    .mapNotNull { i ->
                        val cost = (3..5).mapNotNull { n ->
                            folded[i].takeIf { it.length >= n }?.let { costs[it.substring(0, n)] }
                        }.minOrNull()
                        cost?.let { Triple(dictionary.frequency(i) - it, dictionary.frequency(i), i) }
                    }
                    .sortedWith(compareByDescending<Triple<Int, Int, Int>> { it.first }.thenByDescending { it.second }.thenBy { it.third })
                    .distinctBy { folded[it.third] }
                    .take(2)
            assertEquals("$language $worst", plain.map { it.first to folded[it.third] }, fast.map { it.score to it.folded })
            assertTrue("$language $worst: $visited", visited <= reach(worst))
        }
    }

    private companion object {
        const val LEARNED = 150
    }
}
