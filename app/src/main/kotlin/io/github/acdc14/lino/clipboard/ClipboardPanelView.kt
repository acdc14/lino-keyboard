package io.github.acdc14.lino.clipboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.graphics.withClip
import androidx.core.graphics.withTranslation
import io.github.acdc14.lino.R
import io.github.acdc14.lino.panel.PanelTarget
import io.github.acdc14.lino.panel.PanelView
import io.github.acdc14.lino.theme.Icon
import io.github.acdc14.lino.theme.Spacing
import io.github.acdc14.lino.theme.Touch

/**
 * The copied texts (clipboard/R3), in the keys' place and at their height: a row per text, newest first, each with
 * its delete button, and a bar with ABC, clear or undo, and delete. The texts live only in [items] and what is drawn.
 */
class ClipboardPanelView(context: Context) : PanelView(context) {
    /** A row was tapped: its text goes to the field. */
    var onPick: (Long) -> Unit = {}
    var onRemove: (Long) -> Unit = {}

    /** About to draw: [items] must hold no expired text, also when the device slept past its hour (clipboard/R2). */
    var onRefresh: () -> Unit = {}

    private val minRow = Touch.MIN_TARGET * density
    private val textInset = Spacing.M * density
    private val rowPadding = Spacing.S * density

    /** The texts to list, newest first. */
    var items: List<Copy> = emptyList()
        set(value) {
            // The history gives the same list until it changes.
            if (field === value || field.map { it.id } == value.map { it.id }) return
            field = value
            // The row under the finger may be another one now.
            listChanged()
            rebuild()
        }

    private class Row(val copy: Copy, val text: String, val layout: StaticLayout, val top: Float, val height: Float)

    private var rows: List<Row> = emptyList()
    private var empty: StaticLayout? = null

    override val gridTop = 0f
    override val contentHeight get() = rows.lastOrNull()?.let { it.top + it.height } ?: 0f

    /** Back to the newest text. */
    fun reset() {
        stopScroll()
        scroll = 0f
        invalidate()
    }

    override fun onTheme() = rebuild()

    override fun rebuild() {
        val p = paints ?: return
        val textWidth = (inner - textInset - rowPadding - minRow).toInt()
        if (textWidth <= 0) return
        var top = 0f
        rows =
            items.map { copy ->
                val line = oneLine(copy.text)
                val layout = lay(line.take(DRAWN_CHARS), p.stripText, textWidth, Layout.Alignment.ALIGN_NORMAL, MAX_LINES)
                val height = maxOf(minRow, layout.height + rowPadding * 2)
                Row(copy, line, layout, top, height).also { top += height }
            }
        empty =
            lay(
                resources.getString(R.string.CLIPBOARD_EMPTY),
                p.secondarySmall,
                (inner - textInset * 2).toInt(),
                Layout.Alignment.ALIGN_CENTER,
                Int.MAX_VALUE
            )
        scroll = scroll.coerceIn(0f, maxScroll)
        invalidate()
        accessibility.contentChanged()
    }

    private fun lay(text: String, paint: Paint, width: Int, alignment: Layout.Alignment, lines: Int): StaticLayout {
        val left = TextPaint(paint).apply { textAlign = Paint.Align.LEFT }
        return StaticLayout.Builder.obtain(text, 0, text.length, left, width)
            .setAlignment(alignment)
            .setIncludePad(false)
            .setMaxLines(lines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
    }

    internal enum class Kind { ITEM, REMOVE, LETTERS, CLEAR, DELETE }

    internal class Target(val kind: Kind, bounds: RectF, val id: Long = NONE, val text: String = "") :
        PanelTarget(bounds, scrolls = kind == Kind.ITEM || kind == Kind.REMOVE, clears = kind == Kind.CLEAR) {
        override val key: Any get() = if (kind == Kind.ITEM || kind == Kind.REMOVE) kind to id else kind
    }

    override val offersClear get() = items.isNotEmpty() || canUndo

    override fun targets(): List<Target> {
        val out = ArrayList<Target>()
        eachVisible { row, top ->
            val split = width - insets.right - minRow
            val text = RectF(insets.left, top, split, top + row.height)
            val middle = top + row.height / 2
            val remove = RectF(split, middle - minRow / 2, width - insets.right, middle + minRow / 2)
            // Only the part in view takes taps.
            if (text.intersect(0f, gridTop, width.toFloat(), gridBottom)) out += Target(Kind.ITEM, text, row.copy.id, row.text)
            if (remove.intersect(0f, gridTop, width.toFloat(), gridBottom)) out += Target(Kind.REMOVE, remove, row.copy.id, row.text)
        }
        for (target in bar()) out += target as Target
        return out
    }

    override fun layOutBar(showsClear: Boolean): List<Target> {
        val letters = Target(Kind.LETTERS, lettersBounds())
        val clear = if (showsClear) Target(Kind.CLEAR, clearBounds(letters.bounds.right)) else null
        return listOfNotNull(letters, clear, Target(Kind.DELETE, deleteBounds()))
    }

    private inline fun eachVisible(each: (Row, Float) -> Unit) {
        // By index: an iterator is an object per frame.
        for (i in rows.indices) {
            val row = rows[i]
            val top = gridTop + row.top - scroll
            if (top < gridBottom && top + row.height > gridTop) each(row, top)
        }
    }

    override fun describe(target: PanelTarget): String {
        target as Target
        return when (target.kind) {
            Kind.ITEM -> target.text
            Kind.REMOVE -> resources.getString(R.string.A11Y_DELETE_WORD, target.text.take(SPOKEN_CHARS))
            Kind.LETTERS -> resources.getString(R.string.KEY_LETTERS)
            Kind.CLEAR -> resources.getString(if (canUndo) R.string.EMOJI_UNDO else R.string.CLIPBOARD_CLEAR)
            Kind.DELETE -> resources.getString(R.string.KEY_DELETE)
        }
    }

    override fun perform(target: PanelTarget) {
        target as Target
        when (target.kind) {
            Kind.ITEM -> onPick(target.id)
            Kind.REMOVE -> onRemove(target.id)
            Kind.LETTERS -> onLetters()
            Kind.CLEAR -> if (canUndo) onUndo() else onClear()
            Kind.DELETE -> onDelete()
        }
    }

    /** Nothing else redraws the panel when the device wakes. */
    override fun onScreenStateChanged(screenState: Int) {
        super.onScreenStateChanged(screenState)
        if (screenState == SCREEN_STATE_ON) invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        onRefresh()
        val p = paints ?: return
        drawBackground(canvas, p)
        val down = pressed as Target?
        val bar = bar()
        for (i in bar.indices) {
            val t = bar[i] as Target
            when (t.kind) {
                Kind.LETTERS -> drawLetters(canvas, t, down?.kind == t.kind, p)
                Kind.DELETE -> drawBarIcon(canvas, t, Icon.DELETE, down?.kind == t.kind, p)
                Kind.CLEAR -> drawClear(canvas, t, down?.kind == t.kind, p)
                Kind.ITEM, Kind.REMOVE -> Unit
            }
        }
        canvas.withClip(0f, gridTop, width.toFloat(), gridBottom) {
            eachVisible { row, top ->
                val split = this@ClipboardPanelView.width - insets.right - minRow
                val middle = top + row.height / 2
                rect.set(insets.left + padding, top + padding / 2, split, top + row.height - padding / 2)
                if (down?.kind == Kind.ITEM && down.id == row.copy.id) painter.pressedFill(canvas, rect, p)
                withTranslation(insets.left + textInset, middle - row.layout.height / 2f) { row.layout.draw(this) }
                rect.set(split, middle - minRow / 2, split + minRow, middle + minRow / 2)
                painter.sideButton(canvas, rect, icons[Icon.DELETE_ITEM], down?.kind == Kind.REMOVE && down.id == row.copy.id, p)
            }
            empty?.takeIf { rows.isEmpty() }?.let { message ->
                withTranslation(insets.left + textInset, gridTop + (gridHeight - message.height) / 2) { message.draw(this) }
            }
        }
    }

    internal companion object {
        const val NONE = -1L
        const val MAX_LINES = 2

        /** More than two lines ever hold: a long text isn't laid out whole. */
        const val DRAWN_CHARS = 400

        /** A delete button names enough of its text to tell it apart. */
        const val SPOKEN_CHARS = 100
        private val BREAKS = Regex("\\s*[\\n\\r\\u000B\\u000C\\u0085\\u2028\\u2029]\\s*")

        fun oneLine(text: String) = text.replace(BREAKS, " ")
    }
}
