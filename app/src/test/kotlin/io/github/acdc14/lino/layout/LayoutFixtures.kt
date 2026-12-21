package io.github.acdc14.lino.layout

import java.io.File
import java.util.Locale

/** Layout files from a folder; [reads] counts file reads. */
class DirLayoutSource(private val dir: File) : LayoutSource {
    var reads = 0
        private set

    override fun list() = dir.listFiles().orEmpty().map { it.name }.filter { it.endsWith(".json") }.sorted()

    override fun read(name: String): String? {
        reads++
        return File(dir, name).takeIf { it.exists() }?.readText()
    }
}

object LayoutFixtures {
    val ASSETS = File("src/main/assets/layouts")
    val FIXTURE = File("src/test/resources/layouts/xx.json")

    fun shipped(log: (String) -> Unit = {}) = LayoutRepository(DirLayoutSource(ASSETS), log)

    fun layout(language: String): Layout = checkNotNull(shipped().find(language)) { "no $language layout" }

    fun bundled(): List<Layout> = shipped().let { repo -> repo.languages.map { checkNotNull(repo.find(it)) { "$it invalid" } } }

    val ES: Layout get() = layout("es")
    val EN: Layout get() = layout("en")

    /** es without a second symbols page: page 1 keeps its digits under the number row (typing/R15). */
    val ONE_SYMBOLS_PAGE: Layout get() = ES.copy(layers = ES.layers - Layer.SYMBOLS_2)

    val LOCALE_ES: Locale = Locale.forLanguageTag("es-MX")
}
