package io.github.acdc14.lino.layout

import io.github.acdc14.lino.theme.RowPitch
import java.io.File
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LayoutRepositoryTest {
    @get:Rule
    val tmp = TemporaryFolder()

    /** The shipped layouts plus [extra] files. */
    private fun folder(vararg extra: Pair<String, String>): File {
        val dir = tmp.newFolder()
        LayoutFixtures.ASSETS.listFiles()!!.forEach { it.copyTo(File(dir, it.name)) }
        extra.forEach { (name, text) -> File(dir, name).writeText(text) }
        return dir
    }

    @Test
    fun `new layout file is discovered`() {
        val repo = LayoutRepository(DirLayoutSource(folder("xx.json" to LayoutFixtures.FIXTURE.readText())))
        assertTrue("xx" in repo.languages)
        val layout = repo.forLocale(Locale.forLanguageTag("xx"))
        assertEquals("xx", layout.language)
        val y = layout.rows[0][1]
        assertEquals("Y!", y.label)
        assertEquals("Ÿ", y.shiftedOutput)
        assertEquals(listOf("ÿ"), y.longPress)
        assertEquals(2f, layout.rows[0][2].width)
        // Placed and hit-tested like any bundled layout.
        val frame = KeyboardGeometry.place(layout, 360f, 1f, RowPitch.NORMAL)
        assertEquals(7, frame.keys.size)
        assertEquals("z", frame.keys[frame.keyAt(359f, 10f)].key.output)
    }

    @Test
    fun `invalid layout is rejected`() {
        val en = LayoutFixtures.ASSETS.resolve("en.json").readText()
        val es = en.replace("\"language\": \"en\"", "\"language\": \"es\"")
        val cases =
            mapOf(
                "unknown key type" to es.replaceFirst("\"character\"", "\"teleport\""),
                "language key" to es.replaceFirst("{\"type\": \"emoji\"}", "{\"type\": \"language\"}"),
                "empty row" to """{"language":"es","name":"LANGUAGE_NAME_ES","rows":[[]]}""",
                "no rows" to """{"language":"es","name":"LANGUAGE_NAME_ES","rows":[]}""",
                "zero width" to es.replaceFirst("\"width\": 1.5", "\"width\": 0"),
                "missing output" to es.replaceFirst("\"output\": \"q\"", "\"label\": \"q\""),
                "bad long-press" to es.replaceFirst("\"output\": \"q\"", "\"output\": \"q\", \"longPress\": [\"\"]"),
                "malformed" to "{\"language\": ",
                "unknown layer" to es.replaceFirst("\"to\": \"symbols\"", "\"to\": \"emoji\""),
                "layer row count" to es.replaceFirst("\"symbols\": [\n      [", "\"symbols\": [\n      [{\"type\": \"space\"}],\n      ["),
                "language mismatch" to en,
                "unknown shortcut" to es.replace("\"shortcuts\": [\"language\", \"settings\"]", "\"shortcuts\": [\"clipboard\"]"),
                "shortcut on alternatives" to
                    es.replaceFirst("\"output\": \"q\"", "\"output\": \"q\", \"longPress\": [\"1\"], \"shortcuts\": [\"settings\"]"),
                "currency on letters" to es.replaceFirst("{\"type\": \"character\", \"output\": \"q\"}", "{\"type\": \"currency\"}"),
                "currency slot out of range" to es.replace("\"slot\": 3", "\"slot\": 4"),
                "slot on a character" to es.replaceFirst("\"output\": \"q\"", "\"output\": \"q\", \"slot\": 1")
            )
        cases.forEach { (case, text) ->
            val skipped = mutableListOf<String>()
            val dir = folder("es.json" to text)
            val repo = LayoutRepository(DirLayoutSource(dir)) { skipped += it }
            assertNull(case, repo.find("es"))
            assertEquals(case, "en", repo.forLocale(LayoutFixtures.LOCALE_ES).language)
            assertTrue(case, skipped.single().startsWith("layout skipped: es.json"))
        }
    }

    @Test
    fun `every bundled layout meets minimum key size`() {
        val layouts = LayoutFixtures.bundled()
        assertEquals(LayoutFixtures.ASSETS.list()!!.size, layouts.size)
        for (layout in layouts) {
            for (density in listOf(1f, 3f)) {
                for (layer in Layer.entries) {
                    val frame = KeyboardGeometry.place(layout, 360f * density, density, RowPitch.NORMAL, layer = layer)
                    frame.keys.forEach { k ->
                        assertTrue("${layout.language} $layer ${k.key.label} width", k.hit.width() / density >= MIN_WIDTH_DP)
                        assertTrue("${layout.language} $layer ${k.key.label} height", k.hit.height() / density >= MIN_HEIGHT_DP)
                    }
                }
            }
        }
    }

    @Test
    fun `currency key and table are validated`() {
        // Layout side: covered by the cases of `invalid layout is rejected` above.
        val table = CurrencyFixtures.TABLE.readText()
        val broken =
            mapOf(
                "malformed" to "{",
                "unknown version" to table.replace("\"version\": 1", "\"version\": 2"),
                "default not listed" to table.replace("\"default\": \"$\"", "\"default\": \"₹\""),
                "region to unlisted symbol" to table.replace("\"GB\": \"£\"", "\"GB\": \"₹\""),
                "bad region code" to table.replace("\"GB\": \"£\"", "\"GBR\": \"£\""),
                "three currencies" to table.replace(",\n    {\n      \"symbol\": \"¥\",\n      \"name\": \"CURRENCY_YEN\"\n    }", "")
            )
        broken.forEach { (case, text) ->
            val logged = mutableListOf<String>()
            val currencies = Currencies({ text }, { logged += it })
            assertEquals(case, CurrencyTable.DEFAULT, currencies.table)
            assertEquals(case, "$", currencies.table.main("ES"))
            assertEquals(case, 1, logged.size)
        }
        val logged = mutableListOf<String>()
        assertEquals(CurrencyTable.DEFAULT, Currencies({ null }, { logged += it }).table)
        assertEquals(1, logged.size)
        assertEquals("€", CurrencyFixtures.shipped { error(it) }.table.main("ES"))
    }

    @Test
    fun `layouts parsed once`() {
        val source = DirLayoutSource(LayoutFixtures.ASSETS)
        val repo = LayoutRepository(source)
        repeat(5) {
            repo.forLocale(LayoutFixtures.LOCALE_ES)
            repo.forLocale(Locale.ENGLISH)
        }
        assertEquals(2, source.reads)
        assertSame(repo.forLocale(LayoutFixtures.LOCALE_ES), repo.find("es"))
    }

    @Test
    fun `device language picks the layout`() {
        val repo = LayoutFixtures.shipped()
        assertEquals("es", repo.forLocale(LayoutFixtures.LOCALE_ES).language)
        assertEquals("en", repo.forLocale(Locale.US).language)
        assertEquals("en", repo.forLocale(Locale.GERMANY).language)
    }

    @Test
    fun `missing en is a packaging error`() {
        val dir = tmp.newFolder("only-es")
        LayoutFixtures.ASSETS.resolve("es.json").copyTo(File(dir, "es.json"))
        val repo = LayoutRepository(DirLayoutSource(dir))
        assertNotNull(repo.find("es"))
        val error = runCatching { repo.forLocale(Locale.US) }.exceptionOrNull()
        assertTrue(error is IllegalStateException)
    }

    private companion object {
        const val MIN_WIDTH_DP = 32f
        const val MIN_HEIGHT_DP = 48f
    }
}
