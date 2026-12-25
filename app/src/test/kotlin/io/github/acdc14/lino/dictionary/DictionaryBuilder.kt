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

    /** What a raised word gets: just under autocorrect's minimum for two edits, so it is only applied one edit away. */
    const val RAISED_FREQUENCY = 119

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

    /** The words of an `unblock-<language>.txt` or a `flag-<language>.txt`: one per line, `#` comments. */
    fun parseWords(text: String): Set<String> =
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

    /**
     * [entries] with the [flagged] words marked as offensive (suggestions/R2). A word the source
     * lacks or already flags is an error, as in [unblock].
     */
    fun flag(entries: List<Entry>, flagged: Set<String>): List<Entry> {
        val unflagged = entries.filterNot { it.offensive }.mapTo(HashSet()) { it.word }
        val stale = flagged - unflagged
        require(stale.isEmpty()) { "flag list: missing or already flagged in the source: ${stale.joinToString()}" }
        return entries.map { if (it.word in flagged) it.copy(offensive = true) else it }
    }

    /** A line of a `raise-<language>.txt`; [added] (`+word`) when the source lacks the word. */
    data class Raise(val word: String, val added: Boolean)

    /** The entries of a `raise-<language>.txt`: one per line, `#` comments; repeated ones are kept for [raise] to reject. */
    fun parseRaise(text: String): List<Raise> = text.lineSequence().map(String::trim)
        .filter { it.isNotEmpty() && !it.startsWith("#") }
        .map { Raise(it.removePrefix("+"), it.startsWith("+")) }
        .toList()

    /**
     * [entries] with the [raised] words at [RAISED_FREQUENCY], those the source lacks added unflagged
     * (suggestions/R2). It never lowers a frequency, and an entry that no longer makes sense is an
     * error, so a source update can't leave the list stale.
     */
    fun raise(entries: List<Entry>, raised: List<Raise>): List<Entry> {
        val source = entries.groupBy { it.word }
        val seen = HashSet<String>()
        val problems = raised.mapNotNull { (word, added) ->
            val known = source[word]
            val problem =
                when {
                    !seen.add(word) -> "repeated"
                    word.isEmpty() || !word.all(Char::isLetter) -> "not only letters"
                    known == null -> "not in the source".takeUnless { added }
                    known.any { it.offensive } -> "flagged"
                    added -> "already in the source"
                    known.maxOf { it.frequency } >= RAISED_FREQUENCY -> "already frequent"
                    else -> null
                }
            problem?.let { "$word ($it)" }
        }
        require(problems.isEmpty()) { "raise list: ${problems.joinToString()}" }
        return entries.map { if (it.word in seen) it.copy(frequency = RAISED_FREQUENCY) else it } +
            raised.filter { it.added }.map { Entry(it.word, RAISED_FREQUENCY, offensive = false) }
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
