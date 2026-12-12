package io.github.acdc14.lino.emoji

/** Panel tabs, in order (emoji/R2); every one but [RECENTS] is a group of the bundled data. */
enum class EmojiGroup(val id: String) {
    RECENTS("recents"),
    SMILEYS_PEOPLE("smileys_people"),
    ANIMALS_NATURE("animals_nature"),
    FOOD_DRINK("food_drink"),
    ACTIVITIES("activities"),
    TRAVEL_PLACES("travel_places"),
    OBJECTS("objects"),
    SYMBOLS("symbols"),
    FLAGS("flags")
    ;

    companion object {
        fun fromId(id: String): EmojiGroup? = entries.firstOrNull { it.id == id && it != RECENTS }
    }
}

data class Emoji(val text: String, val group: EmojiGroup)

/** A CLDR name and its keywords, in one language. */
data class Annotation(val name: String, val keywords: List<String>)

/**
 * The bundled emoji data (emoji/R1), generated from pinned Unicode and CLDR files (`app/emoji-sources/`):
 * `emoji/emoji.txt` holds `group<TAB>emoji` lines in panel order; `emoji/names-<language>.txt` holds
 * `emoji<TAB>name<TAB>keyword|keyword` lines. Malformed lines are skipped.
 */
object EmojiAsset {
    const val DIR = "emoji"
    const val LIST = "emoji.txt"
    const val SEPARATOR = '\t'
    const val KEYWORD_SEPARATOR = '|'
    const val COMMENT = '#'

    fun names(language: String) = "names-$language.txt"

    fun parseList(text: String): List<Emoji> = lines(text).mapNotNull { line ->
        val parts = line.split(SEPARATOR)
        val group = parts.getOrNull(0)?.let(EmojiGroup::fromId)
        val emoji = parts.getOrNull(1)
        if (parts.size != 2 || group == null || emoji.isNullOrEmpty()) null else Emoji(emoji, group)
    }

    fun parseNames(text: String): Map<String, Annotation> = lines(text).mapNotNull { line ->
        val parts = line.split(SEPARATOR)
        if (parts.size != NAME_FIELDS || parts[0].isEmpty() || parts[1].isEmpty()) return@mapNotNull null
        parts[0] to Annotation(parts[1], parts[2].split(KEYWORD_SEPARATOR).filter { it.isNotEmpty() })
    }.toMap()

    private fun lines(text: String) = text.lineSequence().filter { it.isNotEmpty() && it[0] != COMMENT }.toList()

    private const val NAME_FIELDS = 3
}
