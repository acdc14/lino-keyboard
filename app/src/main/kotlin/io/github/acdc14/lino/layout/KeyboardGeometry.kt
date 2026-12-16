package io.github.acdc14.lino.layout

import android.graphics.RectF
import io.github.acdc14.lino.theme.KeyGeometry
import io.github.acdc14.lino.theme.RowPitch
import io.github.acdc14.lino.theme.Spacing

/** A key placed on the keyboard: [hit] is its touch area, [plate] what is drawn. */
class PlacedKey(val key: Key, val hit: RectF, val plate: RectF)

/**
 * Key positions for one layout, width and row pitch, computed once per size change. Hit areas
 * tile the keyboard: each key owns its share of the gaps, the edge keys reach the edges.
 * The keyboard starts at [top]; the room above it is left for popups and takes no touches.
 */
class KeyboardFrame(
    val keys: Array<PlacedKey>,
    private val rowStarts: IntArray,
    val width: Float,
    val height: Float,
    val top: Float,
    private val padding: Float,
    private val pitch: Float,
    private val freed: Float = 0f
) {
    /** Index of the key under (x, y), or -1 outside the keyboard. Allocation-free. */
    fun keyAt(x: Float, y: Float): Int {
        // The freed rows of a page shorter than the letters belong to no key (typing/R15).
        if (x < 0f || y < top + freed || x >= width || y >= height || keys.isEmpty()) return -1
        val row = ((y - top - freed - padding) / pitch).toInt().coerceIn(0, rowStarts.size - 1)
        val end = if (row + 1 < rowStarts.size) rowStarts[row + 1] else keys.size
        for (i in rowStarts[row] until end) {
            // A spacer's slot belongs to no key (field-layouts/R2).
            if (x < keys[i].hit.right) return if (x >= keys[i].hit.left) i else -1
        }
        return if (end > rowStarts[row] && keys[end - 1].hit.right >= width) end - 1 else -1
    }
}

object KeyboardGeometry {
    fun place(
        layout: Layout,
        widthPx: Float,
        density: Float,
        pitch: RowPitch,
        topPx: Float = 0f,
        layer: Layer = Layer.LETTERS,
        globe: Boolean = true,
        emoji: Boolean = true
    ): KeyboardFrame {
        val hidden = listOfNotNull(Key.Type.LANGUAGE.takeUnless { globe }, Key.Type.EMOJI.takeUnless { emoji })
        val rows = layout.rows(layer).let { if (hidden.isEmpty()) it else without(it, hidden) }
        // Every page keeps the letters' key size and height; a page with fewer rows (symbols under the
        // number row) leaves the missing rows empty at the top, where the number row sits (typing/R15).
        val pitchPx = pitch.pitchDp * density
        val freed = pitchPx * (layout.rows.size - rows.size).coerceAtLeast(0)
        val padding = Spacing.XS * density
        val halfGap = KeyGeometry.GAP * density / 2
        val height = topPx + freed + padding * 2 + pitchPx * rows.size
        val unit = widthPx / rows.maxOf { row -> row.sumOf { it.width.toDouble() } }.toFloat()
        val keys = ArrayList<PlacedKey>()
        val rowStarts = IntArray(rows.size)
        rows.forEachIndexed { r, row ->
            rowStarts[r] = keys.size
            val top = topPx + freed + padding + r * pitchPx
            val bottom = top + pitchPx
            var left = (widthPx - unit * row.sumOf { it.width.toDouble() }.toFloat()) / 2
            row.forEachIndexed { k, key ->
                val right = left + unit * key.width
                if (key.type != Key.Type.SPACER) {
                    val hit =
                        RectF(
                            if (k == 0) 0f else left,
                            if (r == 0) topPx + freed else top,
                            if (k == row.lastIndex) widthPx else right,
                            if (r == rows.lastIndex) height else bottom
                        )
                    keys += PlacedKey(key, hit, RectF(left + halfGap, top + halfGap, right - halfGap, bottom - halfGap))
                }
                left = right
            }
        }
        return KeyboardFrame(keys.toTypedArray(), rowStarts, widthPx, height, topPx, padding, pitchPx, freed)
    }

    /** Rows without [hidden] keys (globe, emoji); a row's space takes their width (languages/R6, emoji/R2). */
    private fun without(rows: List<List<Key>>, hidden: List<Key.Type>): List<List<Key>> = rows.map { row ->
        val freed = row.filter { it.type in hidden }.sumOf { it.width.toDouble() }.toFloat()
        if (freed == 0f) return@map row
        val space = row.indexOfFirst { it.type == Key.Type.SPACE }
        row.mapIndexedNotNull { i, key ->
            when {
                key.type in hidden -> null
                i == space -> key.copy(width = key.width + freed)
                else -> key
            }
        }
    }
}
