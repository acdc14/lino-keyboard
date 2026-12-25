package io.github.acdc14.lino.dictionary

import io.github.acdc14.lino.autocorrect.Autocorrect
import io.github.acdc14.lino.layout.KeyNeighbours
import io.github.acdc14.lino.layout.LayoutFixtures
import io.github.acdc14.lino.suggest.SuggestionEngine
import io.github.acdc14.lino.suggest.Words
import java.io.File
import java.util.Random
import java.util.stream.Collectors
import java.util.stream.IntStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
    }

    @Test
    fun `offensive words stay hidden`() {
        for (dictionary in listOf(es, en)) {
            val source = DictionarySources.entries(dictionary.language).filter { it.offensive }.map { it.word }
            val words = source - DictionarySources.unblocked(dictionary.language) + DictionarySources.flagged(dictionary.language)
            // Without those that share their letters with an everyday word.
            val hidden = words.filter { word -> dictionary.exactRange(word).all(dictionary::isOffensive) }
            assertTrue(hidden.size > 1)
            // No word in the messages: these stay out of logs and reports.
            assertTrue(
                "a word lost its flag",
                words.all { word ->
                    dictionary.exactRange(word).none {
                        dictionary.word(it) == word &&
                            !dictionary.isOffensive(it)
                    }
                }
            )
            assertTrue("a flagged word is suggested", hidden.none { it in SuggestionEngine.candidates(dictionary, it) })
        }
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

    @Test
    fun `chat words are suggested`() {
        assertEquals("hola", SuggestionEngine.candidates(es, "hol").first())
        assertEquals("Hola", SuggestionEngine.candidates(es, "Hol").first())
        assertTrue("jaja" in SuggestionEngine.candidates(es, "jaj"))
        assertTrue("gonna" in SuggestionEngine.candidates(en, "gon"))
        for (autocorrect in listOf(false, true)) assertFalse("hola" in offered(es, "hoja", autocorrect))
    }

    @Test
    fun `chat words are corrections`() {
        assertEquals("hola", Autocorrect.correction(es, "holq"))
        assertEquals("vienes", Autocorrect.correction(es, "vienrs"))
        assertEquals("dime", Autocorrect.correction(es, "dimr"))
        assertEquals("gonna", Autocorrect.correction(en, "gonns"))
    }

    @Test
    fun `raised words never replace known words`() {
        for (word in listOf("hoja", "hora", "mama", "papa", "llego", "tenias")) assertNull(word, Autocorrect.correction(es, word))
        for (dictionary in listOf(es, en)) {
            val before = unraised(dictionary.language)
            for ((word) in DictionarySources.raised(dictionary.language)) {
                for (i in dictionary.exactRange(word)) {
                    val twin = dictionary.word(i)
                    if (twin != word) assertEquals(twin, Autocorrect.correction(before, twin), Autocorrect.correction(dictionary, twin))
                }
            }
        }
    }

    @Test
    fun `raised words keep other corrections`() {
        for (dictionary in listOf(es, en)) {
            val language = dictionary.language
            val before = unraised(language)
            val raised = DictionarySources.raised(language).mapTo(HashSet()) { it.word }
            val common = (0 until before.size).filter { i ->
                val word = before.word(i)
                before.frequency(i) >= COMMON && !before.isOffensive(i) && word !in raised && word.length >= 3 && word.all(Char::isLetter)
            }
            // Each typo depends only on its number, so they are made in parallel and are the same on every run.
            val changed = IntStream.range(0, TYPOS).parallel().mapToObj { n ->
                val random = Random(SEED + n)
                val (word, typo) = generateSequence { common[random.nextInt(common.size)] }
                    .map { it to typo(before.word(it).lowercase(), random) }
                    .first { (i, typo) -> Autocorrect.correction(before, typo) == before.word(i) }
                val now = Autocorrect.correction(dictionary, typo)
                if (now == before.word(word)) null else Triple(typo, word, now)
            }.collect(Collectors.toList()).filterNotNull()
            println("raised words $language: ${changed.size} of $TYPOS corrections changed")
            val shown = changed.map { (typo, word, now) -> "$typo: ${before.word(word)} -> $now" }
            assertTrue("$language $shown", changed.size * 100 <= TYPOS)
            assertTrue("$language $shown", changed.none { before.frequency(it.second) >= OUT_OF_REACH })
        }
    }

    private fun unraised(language: String) =
        (Dictionary.read(DictionarySources.build(language, raise = false), language) as Dictionary.Result.Loaded).dictionary

    /** [word] with one letter missing, extra or changed, or two neighbours swapped. */
    private fun typo(word: String, random: Random): String {
        val at = random.nextInt(word.length)
        val letter = 'a' + random.nextInt('z' - 'a' + 1)
        return when (random.nextInt(4)) {
            0 -> word.removeRange(at, at + 1)

            1 -> word.substring(0, at) + letter + word.substring(at)

            2 -> word.replaceRange(at, at + 1, "$letter")

            else -> if (at ==
                0
            ) {
                word.substring(1, 2) + word[0] + word.substring(2)
            } else {
                word.substring(0, at - 1) + word[at] + word[at - 1] +
                    word.substring(at + 1)
            }
        }
    }

    private companion object {
        const val TYPOS = 2000
        const val SEED = 62L

        /** The frequency autocorrect needs to apply a word one edit away. */
        const val COMMON = Autocorrect.MIN_FREQUENCY_ONE_EDIT

        /** From here a raised word can't come within autocorrect's clear lead. */
        const val OUT_OF_REACH = DictionaryBuilder.RAISED_FREQUENCY + Autocorrect.CLEAR_LEAD
    }
}
