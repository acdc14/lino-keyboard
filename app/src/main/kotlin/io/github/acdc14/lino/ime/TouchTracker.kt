package io.github.acdc14.lino.ime

/**
 * Touch rules (typing/R4), pure and allocation-free: a key is pressed on down and commits on
 * lift; leaving the key cancels it; a new finger down commits the keys still held (rollover).
 * Each event returns whether the pressed keys changed, so the view redraws only then.
 */
class TouchTracker(private val onCommit: (Int) -> Unit) {
    private val pointers = IntArray(MAX_POINTERS) { NONE }
    private val keys = IntArray(MAX_POINTERS) { NONE }

    fun down(pointer: Int, key: Int): Boolean {
        var changed = false
        for (i in pointers.indices) {
            if (pointers[i] != NONE) {
                val held = keys[i]
                release(i)
                onCommit(held)
                changed = true
            }
        }
        if (key < 0) return changed
        val slot = pointers.indexOf(NONE)
        if (slot < 0) return changed
        pointers[slot] = pointer
        keys[slot] = key
        return true
    }

    fun move(pointer: Int, key: Int): Boolean {
        val slot = pointers.indexOf(pointer)
        if (slot < 0 || keys[slot] == key) return false
        release(slot)
        return true
    }

    fun up(pointer: Int): Boolean {
        val slot = pointers.indexOf(pointer)
        if (slot < 0) return false
        val key = keys[slot]
        release(slot)
        onCommit(key)
        return true
    }

    /** Releases [pointer]'s key without committing it. */
    fun drop(pointer: Int): Boolean {
        val slot = pointers.indexOf(pointer)
        if (slot < 0) return false
        release(slot)
        return true
    }

    /** The key [pointer] presses, or -1. */
    fun keyOf(pointer: Int): Int {
        val slot = pointers.indexOf(pointer)
        return if (slot < 0) NONE else keys[slot]
    }

    fun cancelAll(): Boolean = cancel { true }

    /** Releases, without committing them, the pressed keys that [matches] picks. */
    fun cancel(matches: (Int) -> Boolean): Boolean {
        var changed = false
        for (i in pointers.indices) {
            if (pointers[i] != NONE && matches(keys[i])) {
                release(i)
                changed = true
            }
        }
        return changed
    }

    fun isPressed(key: Int): Boolean {
        for (i in keys.indices) if (pointers[i] != NONE && keys[i] == key) return true
        return false
    }

    private fun release(slot: Int) {
        pointers[slot] = NONE
        keys[slot] = NONE
    }

    private companion object {
        const val MAX_POINTERS = 10
        const val NONE = -1
    }
}
