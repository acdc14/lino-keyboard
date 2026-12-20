package io.github.acdc14.lino.layout

import io.github.acdc14.lino.dictionary.Fold
import kotlin.math.abs

/**
 * Which letters sit next to each other on a layout's letters page (suggestions/R12): same or next
 * row, key centers at most one key width apart. Letters are folded ([Fold]), so ñ counts as n.
 */
class KeyNeighbours private constructor(private val near: Map<Char, Set<Char>>) {
    /** Every letter of the page, folded. */
    val letters: Set<Char> get() = near.keys

    fun adjacent(a: Char, b: Char): Boolean = near[a]?.contains(b) == true

    companion object {
        // Centers are sums of key widths: a hair over one width is still one.
        private const val REACH = 1.001f

        fun of(layout: Layout): KeyNeighbours {
            class Spot(val letter: Char, val x: Float, val row: Int)
            val rows = layout.rows(Layer.LETTERS)
            val widest = rows.maxOf { row -> row.sumOf { it.width.toDouble() } }.toFloat()
            val spots =
                rows.flatMapIndexed { r, row ->
                    var left = (widest - row.sumOf { it.width.toDouble() }.toFloat()) / 2
                    row.mapNotNull { key ->
                        val x = left + key.width / 2
                        left += key.width
                        val letter = key.output.singleOrNull()?.takeIf { key.type == Key.Type.CHARACTER && it.isLetter() }
                        letter?.let { Spot(Fold.char(it), x, r) }
                    }
                }
            val near = spots.associateTo(HashMap()) { it.letter to HashSet<Char>() }
            for (a in spots) {
                for (b in spots) {
                    if (a.letter != b.letter && abs(a.row - b.row) <= 1 && abs(a.x - b.x) <= REACH) near.getValue(a.letter) += b.letter
                }
            }
            return KeyNeighbours(near)
        }
    }
}
