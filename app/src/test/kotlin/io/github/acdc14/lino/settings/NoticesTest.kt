package io.github.acdc14.lino.settings

import io.github.acdc14.lino.dictionary.Dictionary
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NoticesTest {
    private val assets = File("src/main/assets")

    @Test
    fun `every dependency has a notice`() {
        val runtime =
            File("gradle.lockfile").readLines()
                .filter { line -> RUNTIME in line.substringAfter('=').split(',') }
                .map { it.substringBefore('=').substringBeforeLast(':') }
        assertTrue("no runtime dependencies in the lockfile", runtime.isNotEmpty())
        val notices = Notices.parse(File(assets, Notices.ASSET).readText())
        val listed = notices.components.map { it.id }.toSet()
        val missing = runtime.filter { it !in listed }
        assertTrue("no notice for: $missing", missing.isEmpty())
        notices.licenses.values.forEach { assertTrue(it.textAsset, File(assets, it.textAsset).length() > 0) }
    }

    @Test
    fun `every dictionary has a notice`() {
        val notices = Notices.parse(File(assets, Notices.ASSET).readText())
        val dictionaries = File(assets, Dictionary.DIR).listFiles { f -> f.extension == "dict" }.orEmpty()
        assertTrue("no bundled dictionaries", dictionaries.isNotEmpty())
        for (file in dictionaries) {
            val component = notices.components.singleOrNull { it.id.endsWith("(${file.nameWithoutExtension})") }
            assertNotNull("no notice for ${file.name}", component)
            assertTrue(File(assets, notices.licenses.getValue(component!!.license).textAsset).length() > 0)
        }
        val repoLicense = File("dictionary-sources/NOTICE").readText()
        assertTrue(
            "dictionary license missing from the repo",
            "Apache License" in repoLicense && "Android Open Source Project" in repoLicense
        )
    }

    @Test
    fun `dictionaries carry their attribution`() {
        val quoted =
            File("dictionary-sources/NOTICE").readLines()
                .filter { "Copyright (c)" in it || "©" in it }
                .map { words(it).joinToString(" ") }
        assertEquals("attribution lines in the repo's NOTICE: $quoted", 2, quoted.size)
        val dictionaries = Notices.parse(File(assets, Notices.ASSET).readText()).components.filter { "word list" in it.id }
        assertEquals(File(assets, Dictionary.DIR).list().orEmpty().count { it.endsWith(".dict") }, dictionaries.size)
        for (dictionary in dictionaries) assertEquals(dictionary.id, quoted, dictionary.attribution)
    }

    @Test
    fun `icon set has a notice`() {
        val notices = Notices.parse(File(assets, Notices.ASSET).readText())
        val icons = notices.components.single { it.id.startsWith("Material Symbols") }
        assertEquals("Apache-2.0", icons.license)
    }

    @Test
    fun `adapted code has a notice`() {
        val notices = Notices.parse(File(assets, Notices.ASSET).readText())
        assertEquals("Apache-2.0", notices.components.single { it.id.startsWith("FlorisBoard") }.license)
    }

    @Test
    fun `app license matches LICENSE`() {
        val license = File("../LICENSE").readText()
        assertTrue("Apache License" in license && "Version 2.0, January 2004" in license)
        // The asset is unwrapped for the phone: same words, other line breaks.
        assertEquals(words(license), words(File(assets, "licenses/Apache-2.0.txt").readText()))
        val notice = File("../NOTICE").readText()
        assertTrue("Copyright 2026 acdc14" in notice)
        assertEquals(notice, File(assets, "licenses/NOTICE.txt").readText())
    }

    private fun words(text: String) = text.split(Regex("\\s+")).filter { it.isNotEmpty() }

    private companion object {
        const val RUNTIME = "releaseRuntimeClasspath"
    }
}
