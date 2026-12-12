package io.github.acdc14.lino.emoji

import io.github.acdc14.lino.layout.LayoutSource

/**
 * The emoji the panel offers (emoji/R1): the bundled list without the ones the device font can't
 * draw, with names and keywords per language. Built off the main thread (emoji/R6).
 */
class EmojiCatalog(emoji: List<Emoji>, private val names: Map<String, Map<String, Annotation>>) {
    val emoji: List<Emoji> = emoji
    val groups: Map<EmojiGroup, List<Emoji>> = emoji.groupBy { it.group }
    private val known = emoji.mapTo(HashSet()) { it.text }

    operator fun contains(text: String) = text in known

    /** [text]'s name in [language], else in English (emoji/R5). */
    fun name(text: String, language: String): String? = annotation(text, language)?.name ?: annotation(text, FALLBACK)?.name

    fun annotation(text: String, language: String): Annotation? = names[language]?.get(text)

    companion object {
        const val FALLBACK = "en"

        /** Reads the list and [languages]' names from [source]; [renderable] drops what the font lacks. */
        fun load(source: LayoutSource, languages: Collection<String>, renderable: (String) -> Boolean): EmojiCatalog {
            val list = source.read(EmojiAsset.LIST)?.let(EmojiAsset::parseList).orEmpty().filter { renderable(it.text) }
            val names = (languages + FALLBACK).distinct().associateWith {
                source.read(EmojiAsset.names(it))?.let(EmojiAsset::parseNames).orEmpty()
            }
            return EmojiCatalog(list, names)
        }
    }
}
