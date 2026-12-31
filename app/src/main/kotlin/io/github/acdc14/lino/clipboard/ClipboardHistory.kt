package io.github.acdc14.lino.clipboard

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.prefs.PrefsStore
import io.github.acdc14.lino.settings.SettingsRepository
import java.util.function.LongSupplier

/** A copied text, copied [at] on the clock that never goes back. Not a data class: nothing prints its text. */
class Copy(val id: Long, val text: String, val at: Long)

/**
 * The texts copied lately, newest first (clipboard/R2): at most [MAX_ITEMS], each for [LIFETIME_MS] from its
 * copy, in memory only. [now] counts the time asleep and ignores the device's date; [later] runs a task after
 * some ms, so what expires leaves the memory without waiting for a read. Main thread only.
 */
class ClipboardHistory(private val now: LongSupplier, private val later: (Long, () -> Unit) -> Unit) {
    /** Replaced, never changed: who has the list keeps it, and reading it makes no copy. */
    private var kept: List<Copy> = emptyList()

    /** What the last delete or clear took, until the next change (clipboard/R3). */
    private var removed: List<Copy> = emptyList()
    private var nextId = 0L
    private var scheduled = false

    /** Called after every change, expiries included. */
    var onChange: () -> Unit = {}

    val items: List<Copy>
        get() {
            expire()
            return kept
        }

    val canUndo: Boolean
        get() {
            expire()
            return removed.isNotEmpty()
        }

    /** The text of [id], or null once it expired or was deleted. */
    fun text(id: Long): String? = items.firstOrNull { it.id == id }?.text

    /** A text copied [at]; one already there moves to the top with a new hour. */
    fun add(text: String, at: Long) {
        if (expired(at)) return
        removed = emptyList()
        kept = (listOf(Copy(nextId++, text, at)) + kept.filter { it.text != text }).take(MAX_ITEMS)
        schedule()
        onChange()
    }

    fun delete(id: Long) = remove { it.id == id }

    fun clear() = remove { true }

    private fun remove(which: (Copy) -> Boolean) {
        val taken = items.filter(which)
        if (taken.isEmpty()) return
        kept = kept.filterNot(which)
        removed = taken
        onChange()
    }

    /** Puts back what the last delete or clear took, each in its place, except what expired meanwhile. */
    fun undo() {
        if (!canUndo) return
        // Ids grow with each copy: newest first.
        kept = (kept + removed).sortedByDescending { it.id }
        removed = emptyList()
        onChange()
    }

    /** The last delete can no longer be undone: its texts leave the memory. */
    fun settle() {
        if (removed.isEmpty()) return
        removed = emptyList()
        onChange()
    }

    /** Erases everything at once: the setting was turned off. */
    fun erase() {
        if (kept.isEmpty() && removed.isEmpty()) return
        kept = emptyList()
        removed = emptyList()
        onChange()
    }

    private fun expired(at: Long) = now.asLong - at >= LIFETIME_MS

    private fun expire() {
        // Read on every frame of the panel: nothing is created unless something expired.
        if (!anyExpired(kept) && !anyExpired(removed)) return
        kept = kept.filterNot { expired(it.at) }
        removed = removed.filterNot { expired(it.at) }
        onChange()
    }

    private fun anyExpired(copies: List<Copy>): Boolean {
        for (i in copies.indices) if (expired(copies[i].at)) return true
        return false
    }

    /**
     * Drops expired texts on time while there are any. Delayed tasks stand still while the device sleeps, so none
     * waits longer than [CHECK_MS]: after a long sleep, that is the most an expired text stays in memory.
     */
    private fun schedule() {
        if (scheduled) return
        val oldest = (kept + removed).minOfOrNull { it.at } ?: return
        scheduled = true
        later((oldest + LIFETIME_MS - now.asLong).coerceIn(1, CHECK_MS)) {
            scheduled = false
            expire()
            schedule()
        }
    }

    companion object {
        const val MAX_ITEMS = 20
        const val LIFETIME_MS = 3_600_000L
        private const val CHECK_MS = 60_000L

        private val histories = HashMap<PrefsStore, ClipboardHistory>()

        /** The process's one history: it outlives the keyboard's service, and turning the setting off erases it whoever is alive. */
        fun of(context: Context): ClipboardHistory {
            val prefs = AppPrefs.of(context)
            return histories.getOrPut(prefs) {
                val handler = Handler(Looper.getMainLooper())
                ClipboardHistory(SystemClock::elapsedRealtime) { delay, task -> handler.postDelayed(task, delay) }.also { history ->
                    prefs.listen(SettingsRepository.KEY_CLIPBOARD_HISTORY) { if (it != SettingsRepository.TRUE) history.erase() }
                }
            }
        }
    }
}
