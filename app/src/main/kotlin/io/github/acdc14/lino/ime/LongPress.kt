package io.github.acdc14.lino.ime

import android.graphics.RectF
import io.github.acdc14.lino.layout.Shortcut
import io.github.acdc14.lino.theme.KeyGeometry
import io.github.acdc14.lino.theme.SideInsets
import io.github.acdc14.lino.theme.Spacing
import kotlin.math.abs

/** How long a key is held before its alternatives open (editing/R2); 008 exposes the choice. */
enum class LongPressDelay(val ms: Long) {
    SHORT(200L),
    NORMAL(300L),
    LONG(500L)
}

/**
 * The long-press popup (editing/R2): where it and its items go, and which item is selected.
 * It holds characters, or shortcuts (editing/R6) drawn as icons in 48 dp cells, with [items] as their labels.
 * In a single row the first item is over the key, the next ones go to its right and, when there's no more room,
 * to its left, nearest first. Several rows fill left to right, the first row next to the key; rows hold at most
 * [MAX_COLUMNS] items and wrap sooner when the keyboard is narrower. The popup is kept inside the view, between
its side insets (typing/R17, R19).
 * Allocation-free after [open].
 */
class LongPressPopup(density: Float, private val touchSlop: Float) {
    private val inset = Spacing.XS * density
    private val minWidth = KeyGeometry.MIN_WIDTH * density
    private val minHeight = KeyGeometry.MIN_HEIGHT * density

    /** Index of the key whose alternatives are open, or -1. */
    var key = NONE
        private set

    var items: List<String> = emptyList()
        private set

    /** The shortcut behind each item, or empty when the items are characters. */
    var shortcuts: List<Shortcut> = emptyList()
        private set

    /** Selected item, or -1 when the finger is outside the popup. */
    var selected = NONE
        private set

    val bounds = RectF()
    var columns = 0
        private set
    var rows = 0
        private set

    /** Items to the left of the first one, in a single row. */
    private var before = 0

    private var cells = emptyArray<RectF>()
    private var itemWidth = 0f
    private var itemHeight = 0f
    private var areaBottom = 0f
    private var startX = 0f
    private var startY = 0f
    private var moved = false

    val isOpen: Boolean get() = key != NONE

    /**
     * Opens [items] for the key at [index]: [plate] is drawn, [hit] its touch area; first item selected.
     * [width] is the view's, [insets] the room kept free at its sides.
     */
    fun open(
        index: Int,
        items: List<String>,
        plate: RectF,
        hit: RectF,
        width: Float,
        x: Float = plate.centerX(),
        y: Float = plate.centerY(),
        shortcuts: List<Shortcut> = emptyList(),
        insets: SideInsets = SideInsets.NONE
    ) {
        key = index
        this.items = items
        this.shortcuts = shortcuts
        // Shortcut cells are full touch targets, not character cells (ui-ux.md).
        itemWidth = maxOf(if (shortcuts.isEmpty()) minWidth else minHeight, hit.width())
        itemHeight = maxOf(minHeight, plate.height())
        val inner = insets.inner(width)
        val perRow = ((inner - inset * 4) / itemWidth).toInt().coerceIn(1, MAX_COLUMNS)
        columns = minOf(items.size, perRow)
        rows = (items.size + columns - 1) / columns
        val w = columns * itemWidth + inset * 2
        val h = rows * itemHeight + inset * 2
        val center = plate.centerX()
        val room = maxOf(0f, inner - w)

        fun left(before: Int) = (center - itemWidth * (before + HALF) - inset).coerceIn(insets.left, insets.left + room)
        before = if (rows > 1) 0 else (0 until columns).firstOrNull { left(it) + inset + (it + 1) * itemWidth > center } ?: 0
        val left = left(before)
        // Above the key; moved down when it would leave the view.
        val bottom = maxOf(plate.top, h)
        bounds.set(left, bottom - h, left + w, bottom)
        areaBottom = maxOf(hit.bottom, bottom)
        if (cells.size < items.size) cells = Array(items.size) { RectF() }
        for (i in items.indices) {
            val l = left + inset + column(i) * itemWidth
            val b = bottom - inset - (i / columns) * itemHeight
            cells[i].set(l, b - itemHeight, l + itemWidth, b)
        }
        selected = 0
        startX = x
        startY = y
        moved = false
    }

    fun cell(i: Int): RectF = cells[i]

    /** The column of item [i]; with [before] items on the left, the last ones, going outwards. */
    private fun column(i: Int): Int {
        val column = i % columns
        return if (column < columns - before) before + column else columns - 1 - column
    }

    /** The finger moved to ([x], [y]): selects the item under it once past the touch slop. */
    fun move(x: Float, y: Float) {
        if (!moved && abs(x - startX) <= touchSlop && abs(y - startY) <= touchSlop) return
        moved = true
        selected = itemAt(x, y)
    }

    /** The item a lift at ([x], [y]) commits, or null; closes the popup. */
    fun lift(x: Float, y: Float): String? {
        move(x, y)
        val item = items.getOrNull(selected)
        close()
        return item
    }

    fun close() {
        key = NONE
        items = emptyList()
        shortcuts = emptyList()
        selected = NONE
    }

    /** Item under ([x], [y]): the popup and the strip below it down to the key's bottom. */
    fun itemAt(x: Float, y: Float): Int {
        if (!isOpen || x < bounds.left || x >= bounds.right || y < bounds.top || y >= areaBottom) return NONE
        val col = ((x - bounds.left - inset) / itemWidth).toInt().coerceIn(0, columns - 1)
        val row = ((bounds.bottom - inset - y) / itemHeight).toInt().coerceIn(0, rows - 1)
        val i = row * columns + if (col >= before) col - before else columns - 1 - col
        return if (i < items.size) i else NONE
    }

    companion object {
        /** A compact popup keeps the slide to any item short (editing/R2). */
        const val MAX_COLUMNS = 5
        private const val NONE = -1
        private const val HALF = 0.5f
    }
}
