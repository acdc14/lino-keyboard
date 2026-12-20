package io.github.acdc14.lino.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.acdc14.lino.learning.LearnedExport
import io.github.acdc14.lino.learning.LearnedWord
import io.github.acdc14.lino.learning.LearnedWordsRepository
import java.io.IOException
import java.io.OutputStream
import kotlin.coroutines.CoroutineContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * The learned words screen's state (learning/R5): pages of 50 A–Z, deletes and export. Every
 * repository call runs on [io]; a failure to read shows the error state with retry, and a failed
 * change reloads the list, so the screen never shows rows that are not stored.
 */
class LearnedWordsModel(
    private val repository: LearnedWordsRepository,
    private val scope: CoroutineScope,
    private val io: CoroutineContext = Dispatchers.IO
) {
    enum class Status { LOADING, READY, ERROR }

    /** One-off results the screen shows as a snackbar, then clears. */
    enum class Message { EXPORTED, EXPORT_FAILED }

    var words by mutableStateOf<List<LearnedWord>>(emptyList())
        private set
    var total by mutableIntStateOf(0)
        private set

    /** Deleted words recorded so typing doesn't teach them again (learning/R8). */
    var deleted by mutableIntStateOf(0)
        private set
    var status by mutableStateOf(Status.LOADING)
        private set

    /** Every page is loaded. */
    var complete by mutableStateOf(false)
        private set
    var message by mutableStateOf<Message?>(null)

    private var paging = false

    /** Changes run one at a time and in order: an Undo never overtakes its delete. */
    private val changes = Mutex()

    /** From the first page again: on open and on retry. */
    fun load() {
        status = Status.LOADING
        paging = true
        scope.launch {
            try {
                val (count, recorded, first) =
                    withContext(io) { Triple(repository.total(), repository.deletedCount(), repository.page(null, PAGE_SIZE)) }
                words = first
                total = count
                deleted = recorded
                complete = first.size < PAGE_SIZE
                status = Status.READY
            } catch (e: RuntimeException) {
                status = Status.ERROR
            } finally {
                paging = false
            }
        }
    }

    /** The next page, after the last row shown. */
    fun loadMore() {
        if (paging || complete || status != Status.READY) return
        val last = words.lastOrNull() ?: return
        paging = true
        scope.launch {
            try {
                val next = withContext(io) { repository.page(last, PAGE_SIZE) }
                words = words + next
                complete = next.size < PAGE_SIZE
            } catch (e: RuntimeException) {
                status = Status.ERROR
            } finally {
                paging = false
            }
        }
    }

    /** Deletes [word] at once; [restore] with the returned position puts it back (Undo). */
    fun delete(word: LearnedWord): Int {
        val at = words.indexOf(word)
        if (at < 0) return at
        words = words - word
        total -= 1
        change { repository.delete(word) }
        return at
    }

    fun restore(word: LearnedWord, at: Int) {
        if (at < 0 || word in words) return
        words = words.toMutableList().apply { add(at.coerceAtMost(size), word) }
        total += 1
        change { repository.restore(word) }
    }

    /** Erases every learned word and the record of the deleted ones; the screen asks for confirmation first, there is no undo. */
    fun deleteAll() {
        words = emptyList()
        total = 0
        deleted = 0
        complete = true
        change { repository.deleteAll() }
    }

    /** Writes every learned word to the stream [open] gives (the file the user chose). */
    fun export(open: () -> OutputStream?) {
        scope.launch {
            message =
                try {
                    withContext(io) {
                        val out = open() ?: throw IOException("no output stream")
                        LearnedExport.write(repository.words(), out)
                    }
                    Message.EXPORTED
                } catch (e: IOException) {
                    Message.EXPORT_FAILED
                } catch (e: RuntimeException) {
                    Message.EXPORT_FAILED
                }
        }
    }

    private fun change(block: () -> Unit) {
        scope.launch {
            try {
                changes.withLock {
                    deleted = withContext(io) {
                        block()
                        repository.deletedCount()
                    }
                }
            } catch (e: RuntimeException) {
                load()
            }
        }
    }

    companion object {
        const val PAGE_SIZE = 50
    }
}
