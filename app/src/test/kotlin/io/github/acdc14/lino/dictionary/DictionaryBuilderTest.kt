package io.github.acdc14.lino.dictionary

import java.io.File
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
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
        val list = DictionaryBuilder.parseUnblock("# reviewed\n\nperro\n")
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
            val source = GZIPInputStream(File(SOURCES, "${language}_wordlist.combined.gz").inputStream()).use {
                it.readBytes().decodeToString()
            }
            val entries = DictionaryBuilder.parse(source)
            val unblocked = DictionaryBuilder.parseUnblock(File(SOURCES, "unblock-$language.txt").readText())
            val bytes = DictionaryBuilder.build(language, DictionaryBuilder.unblock(entries, unblocked), Dictionary.BUDGET_BYTES)
            val asset = File(ASSETS, "$language.dict")
            if (System.getenv("LINO_WRITE_DICTIONARIES") == "1") {
                ASSETS.mkdirs()
                asset.writeBytes(bytes)
            }
            assertArrayEquals("$asset is stale: regenerate (app/dictionary-sources/README.md)", bytes, asset.readBytes())
            val asSourced = load(DictionaryBuilder.build(language, entries, Dictionary.BUDGET_BYTES), language)
            assertEquals(flagged(asSourced) - unblocked, flagged(load(bytes, language)))
        }
    }

    private fun sha256(file: File) = MessageDigest.getInstance("SHA-256").digest(file.readBytes()).joinToString("") { "%02x".format(it) }

    private companion object {
        const val BUDGET = 1 shl 20
        const val SMALL_BUDGET = 48
        val LANGUAGES = listOf("en", "es")
        val SOURCES = File("dictionary-sources")
        val ASSETS = File("src/main/assets/${Dictionary.DIR}")
    }
}
