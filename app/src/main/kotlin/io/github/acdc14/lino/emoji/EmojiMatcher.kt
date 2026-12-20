package io.github.acdc14.lino.emoji

import java.util.concurrent.ConcurrentHashMap

/**
 * The emoji for a typed word (suggestions/R8): the word, folded like emoji search (emoji/R3), equals
 * a whole CLDR name or keyword in the keyboard language or English. Best match: the most recently
 * used, then a name before a keyword, then panel order. Indexes are built off the main thread;
 * words are never stored or logged.
 */
class EmojiMatcher(private val catalog: EmojiCatalog) {
    private class Hit(val emoji: String, val rank: Int, val order: Int)

    private val indexes = ConcurrentHashMap<String, Map<String, List<Hit>>>()

    /** [recents] are the emoji used last, newest first (emoji/R4). */
    fun match(word: String, language: String, recents: List<String> = emptyList()): String? {
        val key = EmojiSearch.normalize(word)
        if (key.count(Char::isLetter) < MIN_LETTERS) return null
        val hits = listOf(language, EmojiCatalog.FALLBACK).distinct().flatMap { index(it)[key].orEmpty() }
        return recents.firstOrNull { recent -> hits.any { it.emoji == recent } }
            ?: hits.minWithOrNull(compareBy({ it.rank }, { it.order }))?.emoji
    }

    /** Builds [language]'s and English's indexes ahead of the first word. */
    fun prepare(language: String) {
        index(language)
        index(EmojiCatalog.FALLBACK)
    }

    private fun index(language: String): Map<String, List<Hit>> = indexes.getOrPut(language) {
        val index = HashMap<String, MutableList<Hit>>()
        fun put(key: String, hit: Hit) {
            // Most keys have a single emoji.
            if (key.isNotEmpty()) index.getOrPut(key) { ArrayList(1) } += hit
        }
        catalog.emoji.forEachIndexed { i, e ->
            val annotation = catalog.annotation(e.text, language) ?: return@forEachIndexed
            put(EmojiSearch.normalize(annotation.name), Hit(e.text, NAME, i))
            val keyword = Hit(e.text, KEYWORD, i)
            annotation.keywords.forEach { put(EmojiSearch.normalize(it), keyword) }
        }
        index
    }

    private companion object {
        const val MIN_LETTERS = 2
        const val NAME = 0
        const val KEYWORD = 1
    }
}
