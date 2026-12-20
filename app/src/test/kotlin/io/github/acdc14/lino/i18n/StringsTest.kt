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

    private fun keys(dir: File): Set<String> = strings(dir).keys + strings(dir, "plurals").keys

    private fun strings(dir: File, tag: String = "string"): Map<String, String> {
        val file = File(dir, "strings.xml")
        if (!file.exists()) return emptyMap()
        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
        val nodes = doc.getElementsByTagName(tag)
        return (0 until nodes.length).associate {
            nodes.item(it).attributes.getNamedItem("name").nodeValue to nodes.item(it).textContent
        }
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

    @Test
    fun `app name only in resources`() {
        val name = strings(File(res, "values")).getValue("APP_NAME")
        val offenders =
            File("src/main").walkTopDown()
                // NOTICE.txt credits the product by name (release/R10).
                .filter { it.isFile && it.extension in TEXT_FILES && it.name !in setOf("strings.xml", "NOTICE.txt") }
                .filter { name in it.readText() }
                .map { it.path }
                .toList()
        assertTrue(offenders.joinToString("\n"), offenders.isEmpty())
    }

    @Test
    fun `PRIVACY md matches the privacy notice in the app`() {
        val published = File("../PRIVACY.md").readText()
        for (dir in listOf("values") + SUPPORTED.map { "values-$it" }) {
            val notice = strings(File(res, dir)).filterKeys { it.startsWith("PRIVACY_") }
            assertTrue("no privacy notice in $dir", notice.isNotEmpty())
            notice.filterKeys { it != "PRIVACY_NOTICE" }.forEach { (key, text) ->
                assertTrue("$dir $key not in PRIVACY.md", text.replace("\\n", "\n") in published)
            }
        }
    }

    private companion object {
        val TEXT_FILES = setOf("kt", "xml", "json", "txt")
        val SUPPORTED = listOf("es")
        val KEY = Regex("^[A-Z][A-Z0-9]*_[A-Z0-9_]+$")
        val LITERAL = Regex("\"(?:[^\"\\\\\\n]|\\\\.)*\"")
        const val ASCII_MAX = 127
    }
}
