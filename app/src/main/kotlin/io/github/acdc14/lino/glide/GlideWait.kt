package io.github.acdc14.lino.glide

/**
 * Keeps the order of what is typed while a glide's word is looked for (glide/R3): what comes after
 * it waits for the word, and is done without it if the word takes too long. Main thread only.
 */
class GlideWait(
    /** Runs a task after a delay in ms, and forgets it. */
    private val later: (Runnable, Long) -> Unit,
    private val forget: (Runnable) -> Unit,
    /** The word took too long: it won't be written. */
    private val onLate: () -> Unit
) {
    private class Waiting(val drop: () -> Unit, val run: () -> Unit)

    private val actions = ArrayDeque<Waiting>()
    private val late = Runnable {
        onLate()
        arrived()
    }

    /** A word is being looked for. */
    var waiting = false
        private set

    fun start() {
        waiting = true
    }

    /** Does [action] now, or once the word has been written; [drop] instead if it never will be ([clear]). */
    fun then(drop: () -> Unit = {}, action: () -> Unit) {
        if (!waiting) return action()
        if (actions.isEmpty()) later(late, MAX_WAIT_MS)
        actions += Waiting(drop, action)
    }

    /** The word was written, or there is none: what waited is done, up to the next glide. */
    fun arrived() {
        forget(late)
        waiting = false
        while (!waiting && actions.isNotEmpty()) actions.removeFirst().run()
        if (actions.isNotEmpty()) later(late, MAX_WAIT_MS)
    }

    /** Another field: neither the word nor what waited for it belong there. */
    fun clear() {
        forget(late)
        waiting = false
        actions.forEach { it.drop() }
        actions.clear()
    }

    companion object {
        const val MAX_WAIT_MS = 500L
    }
}
