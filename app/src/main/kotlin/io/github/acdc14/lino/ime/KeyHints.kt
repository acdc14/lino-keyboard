package io.github.acdc14.lino.ime

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import io.github.acdc14.lino.layout.PlacedKey
import io.github.acdc14.lino.theme.KeyHint

/**
 * The hint in the top right corner of each key with something on long-press (editing/R9). Its texts, size and
 * places are computed with the labels ([fit]); drawing only reads them. One size and one baseline for the
 * whole page, so the hints line up and don't jump when shift changes their case.
 */
internal class KeyHints(private val density: Float) {
    /** A text that follows shift: [off] and [on]. */
    class Text(val off: String, val on: String) {
        fun at(shifted: Boolean) = if (shifted) on else off
    }

    private val inset = KeyHint.INSET * density
    private val clearance = KeyHint.CLEARANCE * density
    private var texts = arrayOfNulls<Text>(0)
    private var keys = emptyArray<PlacedKey>()
    private var baseline = 0f

    /** Where each hint's text starts, by case. */
    private val starts = arrayOf(FloatArray(0), FloatArray(0))
    private val ink = Rect()
    private val hint = RectF()
    private val label = RectF()

    /** Text size of the page's hints, in px. */
    var size = 0f
        private set

    /**
     * Places [texts] (null: no hint) on [keys]. When one would touch its key's label, first every hint shrinks, down
     * to [KeyHint.MIN_SIZE]; then that label does, through [labelSizes].
     */
    fun fit(
        keys: Array<PlacedKey>,
        texts: Array<Text?>,
        labels: (Int) -> Text,
        labelSizes: FloatArray,
        hintPaint: Paint,
        labelPaint: (Int) -> Paint
    ) {
        this.keys = keys
        this.texts = texts
        val min = KeyHint.MIN_SIZE * density
        size = maxOf(hintPaint.textSize, min)

        fun touching(i: Int) = CASES.any { touches(i, it, labels(i), labelSizes[i], hintPaint, labelPaint(i)) }
        align(hintPaint)
        while (size > min && texts.indices.any { texts[it] != null && touching(it) }) {
            size = maxOf(min, size - KeyHint.SHRINK_STEP * density)
            align(hintPaint)
        }
        for (i in texts.indices) {
            if (texts[i] == null) continue
            while (labelSizes[i] > min && touching(i)) labelSizes[i] -= KeyHint.SHRINK_STEP * density
        }
        for (case in CASES.indices) {
            starts[case] = FloatArray(keys.size) { if (texts[it] == null) 0f else start(it, CASES[case], hintPaint) }
        }
    }

    /** The hint's drawn pixels end at the inset from the plate's right edge; leaves them in [ink]. */
    private fun start(i: Int, shifted: Boolean, paint: Paint): Float {
        val text = checkNotNull(texts[i]).at(shifted)
        sized(paint, size) { paint.getTextBounds(text, 0, text.length, ink) }
        return keys[i].plate.right - inset - ink.right
    }

    /** The shared baseline: the tallest hint of either case ends at the inset. */
    private fun align(paint: Paint) = sized(paint, size) {
        var tallest = 0
        for (text in texts) {
            if (text == null) continue
            for (shifted in CASES) {
                paint.getTextBounds(text.at(shifted), 0, text.at(shifted).length, ink)
                tallest = maxOf(tallest, -ink.top)
            }
        }
        baseline = inset + tallest
    }

    private fun touches(i: Int, shifted: Boolean, text: Text, labelSize: Float, hintPaint: Paint, labelPaint: Paint): Boolean {
        bounds(i, shifted, hintPaint, hint)
        labelInk(keys[i].plate, text.at(shifted), labelSize, labelPaint, label)
        label.inset(-clearance, -clearance)
        return RectF.intersects(hint, label)
    }

    /** Where the drawn pixels of hint [i] go. */
    fun bounds(i: Int, shifted: Boolean, paint: Paint, out: RectF) {
        val x = start(i, shifted, paint)
        val y = keys[i].plate.top + baseline
        out.set(x + ink.left, y + ink.top, x + ink.right, y + ink.bottom)
    }

    /** Where the drawn pixels of a centered label go. */
    fun labelInk(plate: RectF, text: String, size: Float, paint: Paint, out: RectF) = sized(paint, size) {
        paint.getTextBounds(text, 0, text.length, ink)
        val x = plate.centerX() - paint.measureText(text) / 2
        val y = plate.centerY() - (paint.ascent() + paint.descent()) / 2
        out.set(x + ink.left, y + ink.top, x + ink.right, y + ink.bottom)
    }

    fun text(i: Int, shifted: Boolean): String? = texts.getOrNull(i)?.at(shifted)

    fun draw(canvas: Canvas, i: Int, shifted: Boolean, paint: Paint) {
        val text = text(i, shifted) ?: return
        val x = starts[if (shifted) 1 else 0][i]
        sized(paint, size) { canvas.drawText(text, x, keys[i].plate.top + baseline, paint) }
    }

    private inline fun sized(paint: Paint, size: Float, block: () -> Unit) {
        val base = paint.textSize
        paint.textSize = size
        block()
        paint.textSize = base
    }

    private companion object {
        val CASES = listOf(false, true)
    }
}
