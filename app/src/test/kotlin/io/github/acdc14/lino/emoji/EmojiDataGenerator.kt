package io.github.acdc14.lino.emoji

/**
 * Builds the bundled emoji data (emoji/R1) from Unicode `emoji-test.txt` and CLDR annotation files:
 * fully-qualified emoji without skin-tone modifiers, Unicode's Component group left out, groups in
 * panel order; names and keywords per language. Lives with the tests, so it never ships.
 */
object EmojiDataGenerator {
    data class Output(val list: String, val names: Map<String, String>)

    /** [annotations]: per language, its CLDR files' text (annotations, then derived). */
    fun generate(emojiTest: String, annotations: Map<String, List<String>>, header: String = ""): Output {
        val emoji = parseEmojiTest(emojiTest)
        val list =
            buildString {
                if (header.isNotEmpty()) append(EmojiAsset.COMMENT).append(' ').append(header).append('\n')
                for (group in EmojiGroup.entries) {
                    emoji.filter {
                        it.group == group
                    }.forEach { append(group.id).append(EmojiAsset.SEPARATOR).append(it.text).append('\n') }
                }
            }
        val names =
            annotations.mapValues { (_, files) ->
                val table = files.map(::parseAnnotations).fold(emptyMap<String, Pair<String?, List<String>>>()) { all, next -> all + next }
                buildString {
                    if (header.isNotEmpty()) append(EmojiAsset.COMMENT).append(' ').append(header).append('\n')
                    for (e in EmojiGroup.entries.flatMap { g -> emoji.filter { it.group == g } }) {
                        val (name, keywords) = table[key(e.text)] ?: continue
                        if (name.isNullOrEmpty()) continue
                        append(e.text).append(EmojiAsset.SEPARATOR).append(clean(name)).append(EmojiAsset.SEPARATOR)
                        append(
                            keywords.map(::clean).filter {
                                it.isNotEmpty() && it != clean(name)
                            }.joinToString(EmojiAsset.KEYWORD_SEPARATOR.toString())
                        )
                        append('\n')
                    }
                }
            }
        return Output(list, names)
    }

    private fun parseEmojiTest(text: String): List<Emoji> {
        val out = mutableListOf<Emoji>()
        var group: EmojiGroup? = null
        for (line in text.lineSequence()) {
            if (line.startsWith(GROUP)) {
                group = GROUPS[line.removePrefix(GROUP).trim()]
                continue
            }
            if (group == null || line.startsWith("#") || !line.contains(FULLY_QUALIFIED)) continue
            val points = line.substringBefore(';').trim().split(' ').filter { it.isNotEmpty() }.map { it.toInt(HEX) }
            if (points.any { it in SKIN_TONES }) continue
            out += Emoji(points.joinToString("") { String(Character.toChars(it)) }, group)
        }
        return out
    }

    /** cp → (tts name, keywords). */
    private fun parseAnnotations(xml: String): Map<String, Pair<String?, List<String>>> {
        val out = HashMap<String, Pair<String?, List<String>>>()
        for (m in ANNOTATION.findAll(xml)) {
            val cp = key(unescape(m.groupValues[1]))
            val value = unescape(m.groupValues[3])
            val (name, keywords) = out[cp] ?: (null to emptyList())
            out[cp] = if (m.groupValues[2].isNotEmpty()) value to keywords else name to value.split('|').map { it.trim() }
        }
        return out
    }

    /** CLDR keys drop the emoji presentation selector. */
    private fun key(emoji: String) = emoji.replace(VS16, "")

    private fun clean(text: String) =
        text.replace(EmojiAsset.SEPARATOR, ' ').replace(EmojiAsset.KEYWORD_SEPARATOR, ' ').replace('\n', ' ').trim()

    private fun unescape(text: String) = NUMERIC.replace(text) { m ->
        val v = m.groupValues[1]
        String(Character.toChars(if (v.startsWith("x")) v.drop(1).toInt(HEX) else v.toInt()))
    }.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&apos;", "'").replace("&amp;", "&")

    private const val GROUP = "# group:"
    private const val FULLY_QUALIFIED = "; fully-qualified"
    private const val HEX = 16
    private const val VS16 = "️"
    private val SKIN_TONES = 0x1F3FB..0x1F3FF
    private val ANNOTATION = Regex("<annotation cp=\"([^\"]+)\"( type=\"tts\")?>([^<]*)</annotation>")
    private val NUMERIC = Regex("&#(x?[0-9a-fA-F]+);")
    private val GROUPS =
        mapOf(
            "Smileys & Emotion" to EmojiGroup.SMILEYS_PEOPLE,
            "People & Body" to EmojiGroup.SMILEYS_PEOPLE,
            "Animals & Nature" to EmojiGroup.ANIMALS_NATURE,
            "Food & Drink" to EmojiGroup.FOOD_DRINK,
            "Activities" to EmojiGroup.ACTIVITIES,
            "Travel & Places" to EmojiGroup.TRAVEL_PLACES,
            "Objects" to EmojiGroup.OBJECTS,
            "Symbols" to EmojiGroup.SYMBOLS,
            "Flags" to EmojiGroup.FLAGS
        )
}
