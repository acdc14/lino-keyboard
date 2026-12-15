package io.github.acdc14.lino.emoji

import java.util.concurrent.ConcurrentHashMap

/**
 * The emoji for a typed word (suggestions/R8): the word, folded like emoji search (emoji/R3), equals
 * a whole CLDR name or keyword in the keyboard language or English. Best match: a name before a
 * keyword, then panel order. Indexes are built off the main thread; words are never stored or logged.
 */
class EmojiMatcher(private val catalog: EmojiCatalog) {
    private class Hit(val emoji: String, val rank: Int, val order: Int)

    private val indexes = ConcurrentHashMap<String, Map<String, Hit>>()

    fun match(word: String, language: String): String? {
        val key = EmojiSearch.normalize(word)
        if (key.count(Char::isLetter) < MIN_LETTERS) return null
        return listOf(language, EmojiCatalog.FALLBACK).distinct().mapNotNull { index(it)[key] }
            .minWithOrNull(compareBy({ it.rank }, { it.order }))?.emoji
    }

    /** Builds [language]'s and English's indexes ahead of the first word. */
    fun prepare(language: String) {
        index(language)
        index(EmojiCatalog.FALLBACK)
    }

    private fun index(language: String): Map<String, Hit> = indexes.getOrPut(language) {
        val index = HashMap<String, Hit>()
        fun put(key: String, hit: Hit) {
            val old = index[key]
            if (key.isNotEmpty() && (old == null || hit.rank < old.rank)) index[key] = hit
        }
        catalog.emoji.forEachIndexed { i, e ->
            val annotation = catalog.annotation(e.text, language) ?: return@forEachIndexed
            put(EmojiSearch.normalize(annotation.name), Hit(e.text, NAME, i))
            annotation.keywords.forEach { put(EmojiSearch.normalize(it), Hit(e.text, KEYWORD, i)) }
        }
        index
    }

    private companion object {
        const val MIN_LETTERS = 2
        const val NAME = 0
        const val KEYWORD = 1
    }
}
