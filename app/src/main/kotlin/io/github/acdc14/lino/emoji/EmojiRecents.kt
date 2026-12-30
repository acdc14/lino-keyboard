package io.github.acdc14.lino.emoji

/**
 * Recent emoji (emoji/R4): the last [LIMIT] distinct ones, newest first, kept in the prefs store
 * under [KEY]. Entries that aren't emoji are dropped on load, and once the catalog is known, those
 * it doesn't hold. [clear] can be undone, also after using others, until [settle], when the panel closes.
 */
class EmojiRecents(private val read: () -> String?, private val write: (String) -> Unit) {
    var items: List<String> = decode(read())
        private set
    private var cleared: List<String>? = null

    val canUndo: Boolean get() = cleared != null

    fun add(emoji: String) {
        if (!plausible(emoji)) return
        update((listOf(emoji) + items.filter { it != emoji }).take(LIMIT))
    }

    fun clear() {
        if (items.isEmpty()) return
        cleared = items
        update(emptyList())
    }

    /** Puts the cleared ones back, after those used since. */
    fun undo() {
        val previous = cleared ?: return
        cleared = null
        update((items + previous).distinct().take(LIMIT))
    }

    /** The panel closed: a clear can no longer be undone. */
    fun settle() {
        cleared = null
    }

    /** Drops entries the catalog doesn't hold (removed from the data, or not drawable here). */
    fun keepOnly(known: (String) -> Boolean) {
        cleared = cleared?.filter(known)
        val kept = items.filter(known)
        if (kept.size != items.size) update(kept)
    }

    private fun update(list: List<String>) {
        items = list
        write(list.joinToString(SEPARATOR))
    }

    companion object {
        const val KEY = "emoji_recents"
        const val LIMIT = 30
        private const val SEPARATOR = " "
        private const val MAX_LENGTH = 32

        /** The one emoji Unicode counts as a letter. */
        private const val INFORMATION = '\u2139'

        /** Emoji only: no letters, digits on their own, or whitespace. */
        private fun plausible(text: String): Boolean {
            if (text.isEmpty() || text.length > MAX_LENGTH || text.all { it.isDigit() }) return false
            return text.none { it.isWhitespace() || (it.isLetter() && it != INFORMATION) }
        }

        private fun decode(value: String?): List<String> = value.orEmpty().split(SEPARATOR).filter(::plausible).distinct().take(LIMIT)
    }
}
