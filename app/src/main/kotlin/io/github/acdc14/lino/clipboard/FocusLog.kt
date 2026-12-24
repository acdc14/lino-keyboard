package io.github.acdc14.lino.clipboard

/**
 * Which kind of field had the focus and when, so a copy is judged by the moment it was made and not by when its
 * notice arrives (clipboard/R1). It holds no content, only whether copies made there may be kept.
 */
class FocusLog(private val now: () -> Long) {
    private class Entry(val from: Long, val safe: Boolean)

    private val entries = ArrayDeque<Entry>()

    /** The focus moved now to a field whose copies may be kept ([safe]) or not; no field at all is safe. */
    fun focus(safe: Boolean) {
        entries.addLast(Entry(now(), safe))
        if (entries.size > MAX_ENTRIES) entries.removeFirst()
    }

    /** Whether a copy made at [time] may be kept; false when the log doesn't reach that far. */
    fun safeAt(time: Long): Boolean {
        val then = entries.lastOrNull { it.from <= time } ?: return false
        // The keyboard hears of a new focus a little after it happens.
        return then.safe && entries.none { !it.safe && it.from > time && it.from - time <= REPORT_LAG_MS }
    }

    private companion object {
        const val MAX_ENTRIES = 64
        const val REPORT_LAG_MS = 500L
    }
}
