package io.github.acdc14.lino.ime

/**
 * Where the field's cursor should be after the keyboard's own edits (typing/R18). Apps report it later, sometimes
 * several edits later, so a report is compared with the steps the keyboard made itself before it counts as a move.
 * Positions only, in memory, until the field changes.
 */
internal class ExpectedCursor {
    /** A selection and its composing region, [NONE] when there is none. */
    data class Step(val start: Int, val end: Int, val composingStart: Int = NONE, val composingEnd: Int = NONE) {
        fun sameSelection(other: Step) = start == other.start && end == other.end
    }

    enum class Report {
        /** An earlier step of our own: nothing moved. */
        LATE,

        /** The field is where our edits left it. */
        CURRENT,

        /** The user or the app moved the cursor. */
        MOVED
    }

    private var now = Step(0, 0)
    private var known = false

    /** The last step the app reported, and our own steps after it, oldest first. */
    private var reported = now
    private val unreported = ArrayDeque<Step>()

    val start: Int get() = now.start
    val end: Int get() = now.end

    /** Where the cursor is; null with a selection or while it isn't known. */
    val position: Int? get() = now.start.takeIf { known && now.start == now.end }

    /** A new field; a negative position is one the app doesn't give: unknown until its first report. */
    fun reset(start: Int, end: Int) {
        follow(Step(start.coerceAtLeast(0), end.coerceAtLeast(0)))
        known = start >= 0 && end >= 0
    }

    /** The field is at [step], whatever was expected. */
    fun follow(step: Step) {
        now = step
        reported = step
        known = step.start >= 0 && step.end >= 0
        unreported.clear()
    }

    /** An edit whose effect can't be known was sent: unknown until the next report. */
    fun lose() {
        known = false
        unreported.clear()
    }

    /** The composing text, or else the selection, became [length] characters; they stay composing when [composing]. */
    fun replaced(length: Int, composing: Boolean) {
        val from = if (now.composingStart >= 0) now.composingStart else minOf(now.start, now.end)
        val to = from + length
        add(if (composing && length > 0) Step(to, to, from, to) else Step(to, to))
    }

    /** [length] characters before the selection were deleted. */
    fun deletedBefore(length: Int) {
        val by = length.coerceAtMost(minOf(now.start, now.end))
        add(Step(now.start - by, now.end - by))
    }

    fun selected(start: Int, end: Int) {
        // Unknown: only the gesture that asked for it counts on it, until the next report.
        if (known) add(now.copy(start = start, end = end)) else now = Step(start, end)
    }

    fun composing(start: Int, end: Int) = add(
        if (start ==
            end
        ) {
            now.withoutRegion()
        } else {
            now.copy(composingStart = start, composingEnd = end)
        }
    )

    fun finished() = add(now.withoutRegion())

    /** What the app's [report] says. Takes the steps up to it as reported; a move becomes the position. */
    fun report(report: Step): Report {
        if (!known) return moved(report)
        val exact = unreported.indexOf(report)
        if (exact >= 0 || report == now) {
            take(exact, report)
            return if (report == now) Report.CURRENT else Report.LATE
        }
        // Some apps never report the composing region.
        val bare = if (report.composingStart < 0) unreported.indexOfFirst { it.sameSelection(report) } else -1
        if (report.sameSelection(now)) {
            take(bare, report)
            now = report
            return Report.CURRENT
        }
        if (bare >= 0) {
            take(bare, report)
            return Report.LATE
        }
        // The same report again, with our edits still on their way.
        return if (report == reported && unreported.isNotEmpty()) Report.LATE else moved(report)
    }

    private fun moved(report: Step): Report {
        follow(report)
        return Report.MOVED
    }

    /** The steps up to [index] won't be reported any more: the app may skip some, never go back to one. */
    private fun take(index: Int, report: Step) {
        repeat(index + 1) { unreported.removeFirst() }
        reported = report
    }

    private fun add(step: Step) {
        if (!known || step == now) return
        now = step
        if (unreported.size == MAX_UNREPORTED) unreported.removeFirst()
        unreported += step
    }

    private fun Step.withoutRegion() = copy(composingStart = NONE, composingEnd = NONE)

    private companion object {
        const val NONE = -1

        /** Enough for any delay; only an app that never reports reaches it. */
        const val MAX_UNREPORTED = 256
    }
}
