package io.github.acdc14.lino.dictionary

import java.io.File
import java.util.zip.GZIPInputStream

/** The pinned word lists of `app/dictionary-sources` and what the builder makes from them (suggestions/R2). */
object DictionarySources {
    val DIR = File("dictionary-sources")

    /** [language]'s source words, as vendored. */
    fun entries(language: String): List<DictionaryBuilder.Entry> =
        GZIPInputStream(File(DIR, "${language}_wordlist.combined.gz").inputStream()).use {
            DictionaryBuilder.parse(it.readBytes().decodeToString())
        }

    fun unblocked(language: String): Set<String> = DictionaryBuilder.parseWords(File(DIR, "unblock-$language.txt").readText())

    fun flagged(language: String): Set<String> = DictionaryBuilder.parseWords(File(DIR, "flag-$language.txt").readText())

    fun raised(language: String): List<DictionaryBuilder.Raise> = DictionaryBuilder.parseRaise(File(DIR, "raise-$language.txt").readText())

    /** [language]'s asset; without [raise], as it would be with no raise list. */
    fun build(language: String, raise: Boolean = true): ByteArray {
        val reviewed = DictionaryBuilder.unblock(DictionaryBuilder.flag(entries(language), flagged(language)), unblocked(language))
        val words = if (raise) DictionaryBuilder.raise(reviewed, raised(language)) else reviewed
        return DictionaryBuilder.build(language, words, Dictionary.BUDGET_BYTES)
    }
}
