package io.github.acdc14.lino.dictionary

import java.io.File
import java.security.MessageDigest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test

class DictionaryBuilderTest {
    private val fixture =
        """
        dictionary=main:es,locale=es,description=Español,date=1414726268,version=54
         word=de,f=225,flags=,originalFreq=225
         word=canción,f=155,flags=,originalFreq=155
         word=Canadá,f=140,flags=,originalFreq=140
         word=cancha,f=120,flags=,originalFreq=120
         word=niño,f=150,flags=,originalFreq=150
         word=xyz,f=10,flags=nonword,originalFreq=10
         word=fake,f=10,flags=,not_a_word=true
         word=insulto,f=100,flags=offensive,originalFreq=100
          shortcut=whatever,f=whitelist
        """.trimIndent()

    private fun words(dictionary: Dictionary) = (0 until dictionary.size).map { dictionary.word(it) to dictionary.frequency(it) }

    private fun flagged(dictionary: Dictionary) = (0 until dictionary.size).filter(dictionary::isOffensive).map(dictionary::word)

    private fun load(bytes: ByteArray, language: String) = (Dictionary.read(bytes, language) as Dictionary.Result.Loaded).dictionary

    @Test
    fun `round trip`() {
        val entries = DictionaryBuilder.parse(fixture)
        val dictionary = load(DictionaryBuilder.build("es", entries, BUDGET), "es")
        // Non-words and shortcut lines dropped; words in folded order with their ranks.
        assertEquals(
            listOf("Canadá" to 140, "cancha" to 120, "canción" to 155, "de" to 225, "insulto" to 100, "niño" to 150),
            words(dictionary)
        )
        assertTrue(dictionary.isOffensive(words(dictionary).indexOfFirst { it.first == "insulto" }))
        assertFalse(dictionary.isOffensive(0))
        // Deterministic: the same input gives the same bytes.
        assertArrayEquals(DictionaryBuilder.build("es", entries, BUDGET), DictionaryBuilder.build("es", entries.reversed(), BUDGET))
        // A repeated word keeps its highest frequency, whatever the input order.
        val repeated = entries + DictionaryBuilder.Entry("de", 5, false)
        val bytes = DictionaryBuilder.build("es", repeated, BUDGET)
        assertArrayEquals(bytes, DictionaryBuilder.build("es", repeated.reversed(), BUDGET))
        assertEquals(225, words(load(bytes, "es")).single { it.first == "de" }.second)
    }

    @Test
    fun `budget keeps the most frequent words`() {
        val entries = DictionaryBuilder.parse(fixture)
        val small = DictionaryBuilder.build("es", entries, SMALL_BUDGET)
        assertTrue(small.size <= SMALL_BUDGET)
        assertEquals(setOf("de", "canción", "niño"), words(load(small, "es")).map { it.first }.toSet())
    }

    @Test
    fun `unblock list clears the flag`() {
        val entries = DictionaryBuilder.parse("$fixture\n word=perro,f=130,flags=offensive,originalFreq=130")
        val list = DictionaryBuilder.parseWords("# reviewed\n\nperro\n")
        val before = load(DictionaryBuilder.build("es", entries, BUDGET), "es")
        val after = load(DictionaryBuilder.build("es", DictionaryBuilder.unblock(entries, list), BUDGET), "es")
        assertEquals(listOf("insulto", "perro"), flagged(before))
        assertEquals(listOf("insulto"), flagged(after))
        assertEquals(words(before), words(after))
    }

    @Test
    fun `stale unblock entry is rejected`() {
        val entries = DictionaryBuilder.parse(fixture)
        for (stale in listOf("ausente", "cancha")) {
            val error = assertThrows(IllegalArgumentException::class.java) { DictionaryBuilder.unblock(entries, setOf("insulto", stale)) }
            assertTrue(error.message, stale in error.message!! && "insulto" !in error.message!!)
        }
    }

    @Test
    fun `flag list sets the flag`() {
        val entries = DictionaryBuilder.parse(fixture)
        val before = load(DictionaryBuilder.build("es", entries, BUDGET), "es")
        val list = DictionaryBuilder.parseWords("# reviewed\n\ncancha\n")
        val after = load(DictionaryBuilder.build("es", DictionaryBuilder.flag(entries, list), BUDGET), "es")
        assertEquals(listOf("cancha", "insulto"), flagged(after))
        assertEquals(words(before), words(after))
        // Missing from the source, already flagged.
        for (stale in listOf("ausente", "insulto")) {
            val error = assertThrows(IllegalArgumentException::class.java) { DictionaryBuilder.flag(entries, setOf("cancha", stale)) }
            assertTrue(error.message, stale in error.message!! && "cancha" !in error.message!!)
        }
    }

    @Test
    fun `raise list sets the frequency`() {
        val entries = DictionaryBuilder.parse("$fixture\n word=hola,f=78,flags=,originalFreq=78")
        val list = DictionaryBuilder.parseRaise("# reviewed\n\nhola\n+jaja\n")
        val before = load(DictionaryBuilder.build("es", entries, BUDGET), "es")
        val bytes = DictionaryBuilder.build("es", DictionaryBuilder.raise(entries, list), BUDGET)
        val after = load(bytes, "es")
        val raised = mapOf("hola" to DictionaryBuilder.RAISED_FREQUENCY, "jaja" to DictionaryBuilder.RAISED_FREQUENCY)
        assertEquals(119, DictionaryBuilder.RAISED_FREQUENCY)
        assertEquals(words(before).toMap() + raised, words(after).toMap())
        assertEquals(before.size + 1, after.size)
        assertEquals(listOf("insulto"), flagged(after))
        assertArrayEquals(bytes, DictionaryBuilder.build("es", DictionaryBuilder.raise(entries.reversed(), list.reversed()), BUDGET))
    }

    @Test
    fun `stale raise entry is rejected`() {
        val level = DictionaryBuilder.RAISED_FREQUENCY
        val entries = DictionaryBuilder.parse(
            "$fixture\n word=hola,f=78,flags=\n word=justo,f=$level,flags=\n word=bajo,f=${level - 1},flags="
        )
        // Missing, exactly at the level, above it, already there, repeated, flagged, not only letters.
        val stale = mapOf(
            "ausente" to "ausente",
            "justo" to "justo",
            "cancha" to "cancha",
            "+bajo" to "bajo",
            "bajo\nbajo" to "bajo",
            "+jaja\n+jaja" to "jaja",
            "insulto" to "insulto",
            "+insulto" to "insulto",
            "+abc1" to "abc1",
            "+" to "not only letters"
        )
        for ((lines, named) in stale) {
            val list = DictionaryBuilder.parseRaise("hola\n$lines")
            val error = assertThrows(lines, IllegalArgumentException::class.java) { DictionaryBuilder.raise(entries, list) }
            assertTrue(error.message, named in error.message!! && "hola" !in error.message!!)
        }
        // One under the level is raised, and a non-word of the source counts as missing.
        val fine = DictionaryBuilder.raise(entries, DictionaryBuilder.parseRaise("bajo\n+xyz\n+fake"))
        for (word in listOf("bajo", "xyz", "fake")) {
            assertEquals(DictionaryBuilder.Entry(word, level, false), fine.single { it.word == word })
        }
    }

    @Test
    fun `added words respect the budget`() {
        val entries = DictionaryBuilder.parse(fixture)
        val full = DictionaryBuilder.build("es", entries, BUDGET)
        // The smallest budget every word of the fixture fits in.
        val budget = (full.size..BUDGET).first { DictionaryBuilder.build("es", entries, it).size == full.size }
        val bytes = DictionaryBuilder.build("es", DictionaryBuilder.raise(entries, DictionaryBuilder.parseRaise("+jaja")), budget)
        assertTrue(bytes.size <= budget)
        // "insulto" (100) is the least frequent.
        assertEquals(
            words(load(full, "es")).map { it.first }.toSet() - "insulto" + "jaja",
            words(load(bytes, "es")).map { it.first }.toSet()
        )
    }

    @Test
    fun `raise lists are applied`() {
        for (language in LANGUAGES) {
            val raised = DictionarySources.raised(language)
            assertTrue("$language ${raised.size}", raised.size in 1..MAX_RAISED)
            val asset = load(File(ASSETS, "$language.dict").readBytes(), language)
            for ((word) in raised) {
                val at = asset.exactRange(word).filter { asset.word(it) == word }
                assertEquals(word, listOf(DictionaryBuilder.RAISED_FREQUENCY), at.map(asset::frequency))
                assertFalse(word, asset.isOffensive(at.single()))
            }
        }
    }

    @Test
    fun `assets within size budget`() {
        for (language in LANGUAGES) {
            val asset = File(ASSETS, "$language.dict")
            assertTrue("$asset missing", asset.isFile)
            assertTrue("$asset is ${asset.length()} bytes", asset.length() <= Dictionary.BUDGET_BYTES)
        }
    }

    @Test
    fun `bundled assets match pinned sources`() {
        val sums = File(SOURCES, "SHA256SUMS").readLines().filter { it.isNotBlank() }.associate {
            it.substringAfter("  ") to
                it.substringBefore("  ")
        }
        for ((file, sum) in sums) assertEquals(file, sum, sha256(File(SOURCES, file)))
        for (language in LANGUAGES) {
            val bytes = DictionarySources.build(language)
            val asset = File(ASSETS, "$language.dict")
            assertArrayEquals("$asset is stale: regenerate (app/dictionary-sources/README.md)", bytes, asset.readBytes())
            val asSourced = load(DictionaryBuilder.build(language, DictionarySources.entries(language), Dictionary.BUDGET_BYTES), language)
            val expected = flagged(asSourced).toSet() - DictionarySources.unblocked(language) + DictionarySources.flagged(language)
            val built = load(bytes, language)
            // The budget may leave the rarest out.
            assertEquals(expected intersect words(built).map { it.first }.toSet(), flagged(built).toSet())
        }
    }

    private fun sha256(file: File) = MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }

    companion object {
        /** Regenerates the assets when asked (app/dictionary-sources/README.md), before any test reads them. */
        @BeforeClass
        @JvmStatic
        fun writeAssets() {
            if (System.getenv("LINO_WRITE_DICTIONARIES") != "1") return
            ASSETS.mkdirs()
            for (language in LANGUAGES) File(ASSETS, "$language.dict").writeBytes(DictionarySources.build(language))
        }

        private const val BUDGET = 1 shl 20
        private const val SMALL_BUDGET = 48
        private const val MAX_RAISED = 200
        private val LANGUAGES = listOf("en", "es")
        private val SOURCES = DictionarySources.DIR
        private val ASSETS = File("src/main/assets/${Dictionary.DIR}")
    }
}
