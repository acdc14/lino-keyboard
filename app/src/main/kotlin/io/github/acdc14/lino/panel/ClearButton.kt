package io.github.acdc14.lino.panel

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import io.github.acdc14.lino.theme.KeyboardPainter
import io.github.acdc14.lino.theme.PaintSet
import io.github.acdc14.lino.theme.Spacing
import io.github.acdc14.lino.theme.Touch

/** The text and the size of the bar's clear button (emoji/R9): as wide as its text, in two lines if one doesn't fit. */
internal class ClearButton(density: Float) {
    private val minSize = Touch.MIN_TARGET * density
    private val side = Spacing.S * density
    private val gap = Spacing.S * density
    private val line = RectF()

    var lines: List<String> = emptyList()
        private set

    /** Where the button showing [text] goes: from [start], ending [gap] or more before [end]. */
    fun layOut(text: String, paint: Paint, start: Float, end: Float, top: Float, bottom: Float): RectF {
        val room = end - gap - start
        lines = if (paint.measureText(text) <= room) listOf(text) else halves(text, paint)
        val width = lines.maxOf(paint::measureText) + side * 2
        return RectF(start, top, start + width.coerceAtMost(room).coerceAtLeast(minSize), bottom)
    }

    /** [text] split at the space that leaves the narrowest pair of lines. */
    private fun halves(text: String, paint: Paint): List<String> = text.indices.filter { text[it] == ' ' }
        .map { listOf(text.substring(0, it), text.substring(it + 1)) }
        .minByOrNull { pair -> pair.maxOf(paint::measureText) } ?: listOf(text)

    /** [inset] leaves the pressed fill as tall as the bar's keys. */
    fun draw(canvas: Canvas, bounds: RectF, pressed: Boolean, inset: Float, painter: KeyboardPainter, paint: Paint, p: PaintSet) {
        if (pressed) {
            line.set(bounds.left, bounds.top + inset, bounds.right, bounds.bottom - inset)
            painter.pressedFill(canvas, line, p)
        }
        val height = paint.fontSpacing
        var top = bounds.centerY() - height * lines.size / 2
        for (text in lines) {
            line.set(bounds.left, top, bounds.right, top + height)
            painter.label(canvas, line, text, paint)
            top += height
        }
    }
}
