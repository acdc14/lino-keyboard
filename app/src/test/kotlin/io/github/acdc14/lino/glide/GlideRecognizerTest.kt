package io.github.acdc14.lino.glide

import io.github.acdc14.lino.dictionary.Dictionary
import io.github.acdc14.lino.dictionary.DictionaryBuilder
import io.github.acdc14.lino.dictionary.DictionaryBuilder.Entry
import io.github.acdc14.lino.dictionary.DictionarySources
import io.github.acdc14.lino.layout.KeyboardFrame
import io.github.acdc14.lino.learning.LearnedIndex
import io.github.acdc14.lino.learning.LearningPolicy
import java.util.Random
import java.util.stream.Collectors
import java.util.stream.IntStream
import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** glide/R1, R2. */
@RunWith(RobolectricTestRunner::class)
class GlideRecognizerTest {
    private val none = LearnedIndex.EMPTY

    private fun recognizer(language: String, frame: KeyboardFrame = GlideFixtures.frame(GlideFixtures.layout(language))) =
        PathRecognizer(GlideFixtures.dictionaries.getValue(language), GlideKeys.of(frame))

    /** Percent of the most frequent words found first, and among the results. */
    private class Score(val first: Float, val among: Float)

    /** Each word's noise depends only on its place in the list, so they run in parallel and every geometry gets the same. */
    private fun score(language: String, frame: KeyboardFrame, noisy: Boolean): Score {
        val words = GlideFixtures.frequent(GlideFixtures.dictionaries.getValue(language), WORDS)
        assertEquals(WORDS, words.size)
        val threads = Runtime.getRuntime().availableProcessors()
        val places =
            IntStream.range(0, threads).parallel().boxed().flatMap { t ->
                val recognizer = recognizer(language, frame)
                val pen = GlideFixtures.Pen(frame)
                (t until WORDS step threads).map { i ->
                    val stroke = pen.draw(words[i], if (noisy) Random(SEED + i) else null)
                    recognizer.recognize(stroke, none, offensive = false).indexOf(words[i])
                }.stream()
            }.collect(Collectors.toList())
        return Score(places.count { it == 0 } * 100f / WORDS, places.count { it >= 0 } * 100f / WORDS)
    }

    private fun default(language: String) = GlideFixtures.frame(GlideFixtures.layout(language))

    @Test
    fun `perfect strokes find the word`() {
        for (language in LANGUAGES) {
            val score = score(language, default(language), noisy = false)
            println("glide $language perfect: first ${score.first} %, among three ${score.among} %")
            assertTrue("$language ${score.among}", score.among >= 95f)
        }
    }

    @Test
    fun `chat words are found`() {
        for (language in LANGUAGES) {
            val frame = default(language)
            val recognizer = recognizer(language, frame)

            fun found(word: String) = recognizer.recognize(GlideFixtures.stroke(frame, word), none, offensive = false)

            if (language == "es") for (word in listOf("hola", "hoja")) assertEquals(word, found(word).first())
            val words = DictionarySources.raised(language).map { it.word }
            val missed = words.filterNot { it in found(it) }
            println("glide $language chat words: ${missed.size} of ${words.size} not among three $missed")
            assertTrue("$language $missed", missed.size * 100 <= words.size * 5)
        }
    }

    @Test
    fun `noisy strokes find the word`() {
        for (language in LANGUAGES) {
            val score = score(language, default(language), noisy = true)
            println("glide $language noisy: first ${score.first} %, among three ${score.among} %")
            assertTrue("$language among ${score.among}", score.among >= 85f)
            assertTrue("$language first ${score.first}", score.first >= 65f)
        }
    }

    @Test
    fun `every geometry works`() {
        for (language in LANGUAGES) {
            val expected = score(language, default(language), noisy = true)
            for ((name, frame) in GlideFixtures.geometries(language)) {
                val score = score(language, frame, noisy = true)
                assertTrue("$language $name first ${score.first}, not ${expected.first}", abs(score.first - expected.first) <= 5f)
                assertTrue("$language $name among ${score.among}, not ${expected.among}", abs(score.among - expected.among) <= 5f)
            }
        }
    }

    @Test
    fun `accents and own keys`() {
        val frame = default("es")
        val es = recognizer("es")
        assertEquals("año", es.recognize(GlideFixtures.stroke(frame, "año"), none, offensive = true).first())
        assertFalse(es.recognize(GlideFixtures.stroke(frame, "ano"), none, offensive = true).first() == "año")
        assertEquals("canción", es.recognize(GlideFixtures.stroke(frame, "cancion"), none, offensive = false).first())
    }

    @Test
    fun `which words are candidates`() {
        val words =
            listOf(
                Entry("cosa", 180, false),
                Entry("lama", 90, false),
                Entry("llama", 150, false),
                Entry("y", 200, false),
                Entry("zurullo", 90, true)
            )
        val bytes = DictionaryBuilder.build("es", words, Dictionary.BUDGET_BYTES)
        val small = (Dictionary.read(bytes, "es") as Dictionary.Result.Loaded).dictionary
        val frame = default("es")
        val recognizer = PathRecognizer(small, GlideKeys.of(frame))

        fun found(word: String, learned: LearnedIndex = none, offensive: Boolean = false) =
            recognizer.recognize(GlideFixtures.stroke(frame, word), learned, offensive)

        assertFalse("zurullo" in found("zurullo"))
        assertEquals("zurullo", found("zurullo", offensive = true).first())
        // One path: the more frequent goes first.
        assertEquals(listOf("llama", "lama"), found("lama"))
        val threshold = LearningPolicy.threshold(near = false)
        assertEquals(listOf("wifi"), found("wifi", LearnedIndex(mapOf("wifi" to threshold))))
        assertEquals(emptyList<String>(), found("wifi", LearnedIndex(mapOf("wifi" to threshold - 1))))
        assertEquals("no word fits", emptyList<String>(), found("mazo"))
    }

    @Test
    fun `strange strokes are safe`() {
        val frame = default("en")
        val en = recognizer("en")

        fun found(stroke: Stroke) = en.recognize(stroke, none, offensive = false)

        assertEquals(emptyList<String>(), found(Stroke()))
        assertEquals(emptyList<String>(), found(Stroke().apply { add(100f, 100f, 0) }))
        assertEquals(
            "a finger that didn't move",
            emptyList<String>(),
            found(
                Stroke().apply {
                    repeat(50) { add(100f, 100f, it.toLong()) }
                }
            )
        )
        assertEquals(
            "far from the keys",
            emptyList<String>(),
            found(
                Stroke().apply {
                    repeat(50) { add(-5000f - it * 100, 9000f, it.toLong()) }
                }
            )
        )
        val random = Random(SEED)
        for (size in listOf(2, 200, 10_000)) {
            val scribble = Stroke().apply {
                repeat(size) { add(random.nextFloat() * frame.width, random.nextFloat() * frame.height, it.toLong()) }
            }
            assertTrue(found(scribble).size <= GlideRecognizer.MAX_RESULTS)
        }
        // A good stroke after them is still read well.
        assertEquals("hello", found(GlideFixtures.stroke(frame, "hello")).first())
    }

    @Test
    fun `nothing of a stroke is kept`() {
        val stroke = GlideFixtures.stroke(default("es"), "secreto")
        val es = recognizer("es")
        assertEquals("secreto", es.recognize(stroke, none, offensive = false).first())
        // Its other fields depend only on the keys and the dictionary.
        for (name in listOf("xs", "ys", "nearest", "costs", "previous", "distances", "strays", "candidates", "path")) {
            val held = PathRecognizer::class.java.getDeclaredField(name).apply { isAccessible = true }.get(es)
            assertTrue(name, erased(held))
        }
        val size = stroke.size
        stroke.clear()
        assertTrue((0 until size).all { stroke.x(it) == 0f && stroke.y(it) == 0f && stroke.time(it) == 0L })
    }

    private fun erased(held: Any?): Boolean = when (held) {
        null -> true
        is FloatArray -> held.all { it == 0f }
        is LongArray -> held.all { it == 0L }
        is IntArray -> held.all { it == 0 }
        is Array<*> -> held.all(::erased)
        else -> false
    }

    @Test
    fun `most words are discarded early`() {
        for (language in LANGUAGES) {
            val dictionary = GlideFixtures.dictionaries.getValue(language)
            val frame = default(language)
            val recognizer = recognizer(language)
            val keys = GlideKeys.of(frame)
            val pen = GlideFixtures.Pen(frame)
            val random = Random(SEED)
            val every = dictionary.size / 500
            for (i in 0 until dictionary.size step every) {
                val word = dictionary.word(i)
                if (word.count(Char::isLetter) < 2 || word.any { it.isLetter() && keys.of(it) < 0 }) continue
                recognizer.recognize(pen.draw(word, random), none, offensive = true)
                assertTrue("$language $word ${recognizer.compared}", recognizer.compared * 20 <= dictionary.size)
            }
        }
    }

    private companion object {
        val LANGUAGES = listOf("es", "en")
        const val WORDS = 2000
        const val SEED = 60L
    }
}
