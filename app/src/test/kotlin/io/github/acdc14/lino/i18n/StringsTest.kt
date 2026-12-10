package io.github.acdc14.lino.i18n

import java.io.File
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Source-level checks over the string resources and the Kotlin sources (ui-ux.md, Languages). */
class StringsTest {
    private val res = File("src/main/res")
    private val sources = File("src/main/kotlin")

    private fun keys(dir: File): Set<String> {
        val file = File(dir, "strings.xml")
        if (!file.exists()) return emptySet()
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName("string")
        return (0 until nodes.length).map { nodes.item(it).attributes.getNamedItem("name").nodeValue }.toSet()
    }

    @Test
    fun `every key exists in every language`() {
        val default = keys(File(res, "values"))
        assertTrue("no strings in values/", default.isNotEmpty())
        for (language in SUPPORTED) {
            assertEquals("values-$language", default, keys(File(res, "values-$language")))
        }
        default.forEach { assertTrue("$it is not AREA_NAME", KEY.matches(it)) }
    }

    @Test
    fun `no user-facing literals in code`() {
        val offenders =
            sources
                .walkTopDown()
                .filter { it.extension == "kt" }
                .flatMap { file ->
                    LITERAL.findAll(file.readText()).filter { lit -> lit.value.any { it.isLetter() && it.code > ASCII_MAX } }
                        .map { "${file.path}: ${it.value}" }
                }.toList()
        assertTrue(offenders.joinToString("\n"), offenders.isEmpty())
    }

    private companion object {
        val SUPPORTED = listOf("es")
        val KEY = Regex("^[A-Z][A-Z0-9]*_[A-Z0-9_]+$")
        val LITERAL = Regex("\"(?:[^\"\\\\\\n]|\\\\.)*\"")
        const val ASCII_MAX = 127
    }
}
