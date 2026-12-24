package io.github.acdc14.lino.clipboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipboardHistoryTest {
    private var now = 5_000L
    private val tasks = ArrayList<Pair<Long, () -> Unit>>()
    private val history = ClipboardHistory({ now }) { delay, task -> tasks += now + delay to task }
    private val texts get() = history.items.map { it.text }

    private fun add(text: String) = history.add(text, now)

    /** Time passes and the tasks due run, as the main looper would. */
    private fun pass(ms: Long) {
        val end = now + ms
        while (true) {
            val next = tasks.filter { it.first <= end }.minByOrNull { it.first } ?: break
            tasks -= next
            now = next.first
            next.second()
        }
        now = end
    }

    @Test
    fun `repeated text moves to the top`() {
        add("uno")
        pass(HALF)
        add("dos")
        add("uno")
        assertEquals(listOf("uno", "dos"), texts)
        // Its hour starts again.
        pass(HOUR - 1)
        assertEquals(listOf("uno", "dos"), texts)
        pass(1)
        assertEquals(emptyList<String>(), texts)
    }

    @Test
    fun `items expire after an hour`() {
        var changes = 0
        add("uno")
        history.onChange = { changes++ }
        pass(HOUR - 1_000)
        assertEquals(listOf("uno"), texts)
        assertEquals(0, changes)
        // Dropped on time and announced to an open panel, without anybody reading the list.
        pass(1_000)
        assertEquals(1, changes)
        assertEquals(emptyList<String>(), texts)
        assertTrue("nothing left to wait for", tasks.isEmpty())
        // The device slept past the hour and no task ran: a read never returns it.
        add("dos")
        val id = history.items.single().id
        now += HOUR
        assertEquals(null, history.text(id))
        assertEquals(emptyList<String>(), texts)
        // A notice an hour late.
        history.add("tres", now - HOUR)
        assertEquals(emptyList<String>(), texts)
    }

    @Test
    fun `keeps the last twenty`() {
        for (i in 1..21) add("t$i")
        assertEquals((21 downTo 2).map { "t$it" }, texts)
    }

    @Test
    fun `undo puts each text back in its place`() {
        listOf("a", "b", "c").forEach(::add)
        history.delete(history.items[1].id)
        assertEquals(listOf("c", "a"), texts)
        assertTrue(history.canUndo)
        history.undo()
        assertEquals(listOf("c", "b", "a"), texts)
        assertFalse(history.canUndo)
        // A new copy ends the undo.
        history.clear()
        add("d")
        assertFalse(history.canUndo)
        history.undo()
        assertEquals(listOf("d"), texts)
    }

    @Test
    fun `undo never brings back what expired`() {
        add("a")
        pass(HALF)
        add("b")
        history.clear()
        pass(HALF)
        history.undo()
        assertEquals(listOf("b"), texts)
        history.clear()
        pass(HALF)
        assertFalse(history.canUndo)
        assertTrue("nothing left to wait for", tasks.isEmpty())
    }

    @Test
    fun `erase leaves nothing to undo`() {
        listOf("a", "b").forEach(::add)
        history.delete(history.items[0].id)
        history.erase()
        assertFalse(history.canUndo)
        assertEquals(emptyList<String>(), texts)
    }

    private companion object {
        const val HOUR = ClipboardHistory.LIFETIME_MS
        const val HALF = HOUR / 2
    }
}
