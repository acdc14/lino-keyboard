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

    /** Leaves the fill as tall as the bar's keys. */
    private val inset = Spacing.XS * density
    private val sideRoom = Spacing.XS * density
    private val lineRoom = LINE_ROOM * density
    private val line = RectF()

    var lines: List<String> = emptyList()
        private set

    /** Under 1 when the text needs it to keep off the edges of the fill. */
    var textScale = 1f
        private set

    /** Where the button showing [text] goes: from [start], ending [gap] or more before [end]. */
    fun layOut(text: String, paint: Paint, start: Float, end: Float, top: Float, bottom: Float): RectF {
        val room = end - gap - start
        lines = if (paint.measureText(text) <= room) listOf(text) else halves(text, paint)
        val widest = lines.maxOf(paint::measureText)
        val tall = bottom - top - (inset + lineRoom) * 2
        textScale = minOf(1f, (room - sideRoom * 2) / widest, tall / (paint.fontSpacing * lines.size))
        val width = widest * textScale + side * 2
        return RectF(start, top, start + width.coerceAtMost(room).coerceAtLeast(minSize), bottom)
    }

    /** [text] split at the space that leaves the narrowest pair of lines. */
    private fun halves(text: String, paint: Paint): List<String> = text.indices.filter { text[it] == ' ' }
        .map { listOf(text.substring(0, it), text.substring(it + 1)) }
        .minByOrNull { pair -> pair.maxOf(paint::measureText) } ?: listOf(text)

    /** The text over [fill], if any. */
    fun draw(canvas: Canvas, bounds: RectF, painter: KeyboardPainter, paint: Paint, fill: Paint?) {
        if (fill != null) {
            line.set(bounds.left, bounds.top + inset, bounds.right, bounds.bottom - inset)
            painter.buttonFill(canvas, line, fill)
        }
        val size = paint.textSize
        paint.textSize = size * textScale
        val height = paint.fontSpacing
        var top = bounds.centerY() - height * lines.size / 2
        // By index: an iterator is an object per frame.
        for (i in lines.indices) {
            line.set(bounds.left, top, bounds.right, top + height)
            painter.label(canvas, line, lines[i], paint)
            top += height
        }
        paint.textSize = size
    }

    private companion object {
        /** Free above and below the text, inside the fill, in dp. */
        const val LINE_ROOM = 2f
    }
}
