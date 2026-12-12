package io.github.acdc14.lino.emoji

import java.text.Normalizer
import java.util.Locale

/**
 * Emoji search (emoji/R3): every query word must start a word of an emoji's name or keywords, in
 * the keyboard language or English; accents and case are ignored. Best matches first: the whole
 * name, then a name prefix, a whole keyword, a name word, a keyword prefix; ties keep panel order.
 * Queries are never stored or logged.
 */
class EmojiSearch(private val catalog: EmojiCatalog) {
    private class Entry(
        val emoji: String,
        val order: Int,
        val names: List<String>,
        val nameWords: List<String>,
        val keywords: List<String>,
        val keywordWords: List<String>
    )

    private val indexes = HashMap<String, List<Entry>>()

    fun search(query: String, language: String): List<String> {
        val words = normalize(query).split(' ').filter { it.isNotEmpty() }
        if (words.isEmpty()) return emptyList()
        val whole = words.joinToString(" ")
        return index(language).mapNotNull { e ->
            if (!words.all { w ->
                    e.nameWords.any { it.startsWith(w) } || e.keywordWords.any { it.startsWith(w) }
                }
            ) {
                return@mapNotNull null
            }
            val rank =
                when {
                    e.names.any { it == whole } -> 0
                    e.names.any { it.startsWith(whole) } -> 1
                    e.keywords.any { it == whole } -> 2
                    e.nameWords.any { it.startsWith(words.first()) } -> 3
                    else -> 4
                }
            Triple(e.emoji, rank, e.order)
        }.sortedWith(compareBy({ it.second }, { it.third })).map { it.first }
    }

    /** Builds the index for [language] ahead of the first query; the loader runs it off the main thread. */
    fun prepare(language: String) {
        index(language)
    }

    private fun index(language: String): List<Entry> = indexes.getOrPut(language) {
        val languages = listOf(language, EmojiCatalog.FALLBACK).distinct()
        catalog.emoji.mapIndexed { i, e ->
            val annotations = languages.mapNotNull { catalog.annotation(e.text, it) }
            val names = annotations.map { normalize(it.name) }
            val keywords = annotations.flatMap { a -> a.keywords.map(::normalize) }
            Entry(e.text, i, names, names.flatMap { it.split(' ') }, keywords, keywords.flatMap { it.split(' ') }.distinct())
        }
    }

    companion object {
        private val MARKS = Regex("\\p{M}+")
        private val SPACES = Regex("[\\s:,.]+")

        fun normalize(text: String): String =
            MARKS.replace(Normalizer.normalize(text, Normalizer.Form.NFD), "").lowercase(Locale.ROOT).replace(SPACES, " ").trim()
    }
}
