package io.github.acdc14.lino.dictionary

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream

/**
 * Builds a dictionary asset from an AOSP `.combined` word list (suggestions/R2): drops non-words,
 * keeps the most frequent words within [budget] bytes and writes them in [Fold.ORDER].
 * Same input → same bytes.
 */
object DictionaryBuilder {
    data class Entry(val word: String, val frequency: Int, val offensive: Boolean)

    private const val HEADER_BYTES = 16
    private const val ENTRY_OVERHEAD = 3
    private const val MAX_FREQUENCY = 255

    /** The word lines of a `.combined` list; shortcut lines, non-words and over-long words are skipped. */
    fun parse(text: String): List<Entry> = text.lineSequence().filter { it.startsWith(" word=") }.mapNotNull { line ->
        val fields = line.trim().split(',').associate { it.substringBefore('=') to it.substringAfter('=') }
        val word = fields.getValue("word")
        val flags = fields["flags"].orEmpty().split(':')
        val nonWord = fields["not_a_word"] == "true" || "nonword" in flags
        if (nonWord || word.isEmpty() || word.encodeToByteArray().size > Dictionary.MAX_WORD_BYTES) return@mapNotNull null
        val offensive = fields["possibly_offensive"] == "true" || "offensive" in flags
        Entry(word, fields.getValue("f").toInt().coerceIn(0, MAX_FREQUENCY), offensive)
    }.toList()

    /** The words of an `unblock-<language>.txt`: one per line, `#` comments. */
    fun parseUnblock(text: String): Set<String> =
        text.lineSequence().map(String::trim).filter { it.isNotEmpty() && !it.startsWith("#") }.toSet()

    /**
     * [entries] with the offensive flag of the [unblocked] words cleared (suggestions/R2). A word
     * the source lacks or doesn't flag is an error, so a source update can't leave the list stale.
     */
    fun unblock(entries: List<Entry>, unblocked: Set<String>): List<Entry> {
        val flagged = entries.filter { it.offensive }.mapTo(HashSet()) { it.word }
        val stale = unblocked - flagged
        require(stale.isEmpty()) { "unblock list: not flagged in the source: ${stale.joinToString()}" }
        return entries.map { if (it.word in unblocked) it.copy(offensive = false) else it }
    }

    fun build(language: String, entries: List<Entry>, budget: Int): ByteArray {
        var used = HEADER_BYTES + language.encodeToByteArray().size
        val kept =
            // Rank first, so a repeated word keeps its highest frequency whatever the input order.
            entries.sortedWith(compareByDescending<Entry> { it.frequency }.thenBy { it.word }.thenBy { it.offensive })
                .distinctBy { it.word }
                .takeWhile { entry ->
                    used += ENTRY_OVERHEAD + entry.word.encodeToByteArray().size
                    used <= budget
                }
                .sortedWith(compareBy(Fold.ORDER) { it: Entry -> it.word }.thenByDescending { it.frequency }.thenBy { it.word })
        val out = ByteArrayOutputStream(budget)
        DataOutputStream(out).apply {
            write(Dictionary.MAGIC)
            writeByte(Dictionary.VERSION)
            val tag = language.encodeToByteArray()
            writeByte(tag.size)
            write(tag)
            writeInt(kept.size)
            kept.forEach { entry ->
                val bytes = entry.word.encodeToByteArray()
                writeByte(entry.frequency)
                writeByte(if (entry.offensive) Dictionary.FLAG_OFFENSIVE else 0)
                writeByte(bytes.size)
                write(bytes)
            }
            flush()
        }
        return out.toByteArray()
    }
}
