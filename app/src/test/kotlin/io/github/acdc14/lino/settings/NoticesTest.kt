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
    fun `icon set has a notice`() {
        val notices = Notices.parse(File(assets, Notices.ASSET).readText())
        val icons = notices.components.single { it.id.startsWith("Material Symbols") }
        assertEquals("Apache-2.0", icons.license)
    }

    private companion object {
        const val RUNTIME = "releaseRuntimeClasspath"
    }
}
