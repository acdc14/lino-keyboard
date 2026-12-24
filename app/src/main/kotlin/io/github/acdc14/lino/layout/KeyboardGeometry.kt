package io.github.acdc14.lino.layout

import android.graphics.RectF
import io.github.acdc14.lino.theme.KeyGeometry
import io.github.acdc14.lino.theme.RowPitch
import io.github.acdc14.lino.theme.SideInsets
import io.github.acdc14.lino.theme.Spacing

/** A key placed on the keyboard: [hit] is its touch area, [plate] what is drawn. */
class PlacedKey(val key: Key, val hit: RectF, val plate: RectF)

/**
 * Key positions for one layout, width and row pitch, computed once per size change. Hit areas
 * tile the keyboard between the side insets (typing/R17, R19): each key owns its share of the gaps,
 * the edge keys reach the margins. The keyboard starts at [top]; the room above it is left for
 * popups and takes no touches.
 */
class KeyboardFrame(
    val keys: Array<PlacedKey>,
    private val rowStarts: IntArray,
    val width: Float,
    val height: Float,
    val top: Float,
    private val padding: Float,
    private val pitch: Float,
    private val freed: Float = 0f,
    /** The first row's pitch: the number row has its own (theme/R9). */
    private val firstPitch: Float = pitch,
    /** The room at each side: touches there belong to no key (typing/R17, R19). */
    val insets: SideInsets = SideInsets.NONE
) {
    /** Whether [x] is in a side margin or beside the docked keys. */
    fun inMargin(x: Float): Boolean = !insets.contains(x, width)

    /** Index of the key under (x, y), or -1 outside the keyboard. Allocation-free. */
    fun keyAt(x: Float, y: Float): Int {
        // The freed rows of a page shorter than the letters belong to no key (typing/R15).
        if (inMargin(x) || y < top + freed || y >= height || keys.isEmpty()) return -1
        // Rows of one pitch after the first, whose bottom is the reference.
        val below = y - top - freed - padding - firstPitch
        val row = if (below < 0f) 0 else (1 + (below / pitch).toInt()).coerceAtMost(rowStarts.size - 1)
        val end = if (row + 1 < rowStarts.size) rowStarts[row + 1] else keys.size
        for (i in rowStarts[row] until end) {
            // A spacer's slot belongs to no key (field-layouts/R2).
            if (x < keys[i].hit.right) return if (x >= keys[i].hit.left) i else -1
        }
        return if (end > rowStarts[row] && keys[end - 1].hit.right >= width - insets.right) end - 1 else -1
    }
}

object KeyboardGeometry {
    /**
     * The keys' area height, the same on every page: the letters' rows, the number row with its own pitch (theme/R9).
     * Without [topPadding] (emoji search, emoji/R3) the first row starts at the top.
     */
    fun heightDp(layout: Layout?, pitch: RowPitch, topPadding: Boolean = true): Float {
        val rows = layout?.rows?.size ?: 0
        val digits = if (layout?.numberRow == true) 1 else 0
        return Spacing.XS * (if (topPadding) 2 else 1) + digits * KeyGeometry.NUMBER_ROW_PITCH + (rows - digits) * pitch.pitchDp
    }

    fun place(
        layout: Layout,
        widthPx: Float,
        density: Float,
        pitch: RowPitch,
        topPx: Float = 0f,
        layer: Layer = Layer.LETTERS,
        emoji: Boolean = true,
        /** The room kept free at each side (typing/R17, R19). */
        insets: SideInsets = SideInsets.NONE,
        /** False while searching emoji: the first row starts at the top (emoji/R3). */
        topPadding: Boolean = true
    ): KeyboardFrame {
        val rows = layout.rows(layer).let { if (emoji) it else withoutEmoji(it) }
        // Every page keeps the letters' key size and height; a page with fewer rows (a single symbols page under
        // the number row) leaves the missing rows empty at the top, where the number row sits (typing/R15).
        val pitchPx = pitch.pitchDp * density
        val missing = layout.rows.size - rows.size
        val firstPitch = if (layout.numberRow && missing == 0) KeyGeometry.NUMBER_ROW_PITCH * density else pitchPx
        val padding = Spacing.XS * density
        val padTop = if (topPadding) padding else 0f
        val halfGap = KeyGeometry.GAP * density / 2
        val freed =
            when {
                missing <= 0 -> 0f
                layout.numberRow -> KeyGeometry.NUMBER_ROW_PITCH * density + pitchPx * (missing - 1)
                else -> pitchPx * missing
            }
        val height = topPx + freed + padTop + padding + firstPitch + pitchPx * (rows.size - 1)
        val inner = insets.inner(widthPx)
        val unit = inner / rows.maxOf { row -> row.sumOf { it.width.toDouble() } }.toFloat()
        val keys = ArrayList<PlacedKey>()
        val rowStarts = IntArray(rows.size)
        rows.forEachIndexed { r, row ->
            rowStarts[r] = keys.size
            val top = topPx + freed + padTop + if (r == 0) 0f else firstPitch + (r - 1) * pitchPx
            val bottom = top + if (r == 0) firstPitch else pitchPx
            var left = insets.left + (inner - unit * row.sumOf { it.width.toDouble() }.toFloat()) / 2
            row.forEachIndexed { k, key ->
                val right = left + unit * key.width
                if (key.type != Key.Type.SPACER) {
                    val hit =
                        RectF(
                            if (k == 0) insets.left else left,
                            if (r == 0) topPx + freed else top,
                            if (k == row.lastIndex) widthPx - insets.right else right,
                            if (r == rows.lastIndex) height else bottom
                        )
                    keys += PlacedKey(key, hit, RectF(left + halfGap, top + halfGap, right - halfGap, bottom - halfGap))
                }
                left = right
            }
        }
        return KeyboardFrame(keys.toTypedArray(), rowStarts, widthPx, height, topPx, padTop, pitchPx, freed, firstPitch, insets)
    }

    /** Rows without the emoji key; a row's space takes its width (emoji/R2). */
    private fun withoutEmoji(rows: List<List<Key>>): List<List<Key>> = rows.map { row ->
        val freed = row.filter { it.type == Key.Type.EMOJI }.sumOf { it.width.toDouble() }.toFloat()
        if (freed == 0f) return@map row
        val space = row.indexOfFirst { it.type == Key.Type.SPACE }
        row.mapIndexedNotNull { i, key ->
            when {
                key.type == Key.Type.EMOJI -> null
                i == space -> key.copy(width = key.width + freed)
                else -> key
            }
        }
    }
}
