package io.github.acdc14.lino.suggest

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeProvider
import io.github.acdc14.lino.R
import io.github.acdc14.lino.emoji.A11yTarget
import io.github.acdc14.lino.emoji.TargetAccessibility
import io.github.acdc14.lino.theme.KeyboardPainter
import io.github.acdc14.lino.theme.LinoTheme
import io.github.acdc14.lino.theme.PaintSet
import io.github.acdc14.lino.theme.Spacing
import io.github.acdc14.lino.theme.SuggestionState
import io.github.acdc14.lino.theme.Touch
import io.github.acdc14.lino.theme.Weave

/**
 * The suggestion strip above the keys (suggestions/R5): three equal slots, the typed word, the
 * best candidate and the second; long words end in an ellipsis. Content changes without
 * animation. Words shown here are never stored or logged.
 */
class SuggestionStripView(context: Context) : View(context) {
    /** A slot was tapped: its word replaces the current one. */
    var onPick: (String) -> Unit = {}
    var onPress: () -> Unit = {}

    private val density = resources.displayMetrics.density
    private val painter = KeyboardPainter(density)
    private val padding = Spacing.S * density
    private val rect = RectF()
    private val bounds = RectF()
    private var paints: PaintSet? = null
    private var weave: Weave? = null
    private val accessibility = TargetAccessibility(this) { targets() }
    private var pressed = NONE

    var theme: LinoTheme? = null
        set(value) {
            if (field == value) return
            field = value
            paints = value?.let { PaintSet(it, density, resources.configuration.fontScale) }
            weave = value?.let { Weave(it, density) }
            invalidate()
        }

    /** The words in the slots, left to right; empty strings are empty slots. */
    var slots: List<String> = Words.slots("", emptyList())
        private set

    /** The slot marked as the pending autocorrection (autocorrect/R2), or -1. */
    var highlighted = NONE
        private set

    /** Shows [typed] and its [candidates]; a [correction] is marked in the center slot. */
    fun show(typed: String, candidates: List<String>, correction: String? = null) {
        val next = Words.slots(typed, candidates, correction)
        val mark = if (correction != null && next[CENTER] == correction) CENTER else NONE
        if (next == slots && mark == highlighted) return
        slots = next
        highlighted = mark
        pressed = NONE
        invalidate()
        accessibility.contentChanged()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), (Touch.MIN_TARGET * density).toInt())
    }

    /** Slot [i]'s bounds in this view, into [out]. */
    internal fun slot(i: Int, out: RectF = RectF()): RectF {
        val w = width / slots.size.toFloat()
        out.set(i * w, 0f, (i + 1) * w, height.toFloat())
        return out
    }

    private fun slotAt(x: Float, y: Float): Int = slots.indices.firstOrNull { slots[it].isNotEmpty() && slot(it).contains(x, y) } ?: NONE

    private fun targets(): List<A11yTarget> = slots.indices.filter { slots[it].isNotEmpty() }.map { i ->
        val word = slots[i]
        A11yTarget(slot(i), resources.getString(R.string.SUGGESTION_LABEL, word)) { onPick(word) }
    }

    override fun onDraw(canvas: Canvas) {
        val p = paints ?: return
        rect.set(0f, 0f, width.toFloat(), height.toFloat())
        weave?.let { painter.background(canvas, rect, it) }
        if (slots.all(String::isEmpty)) return
        slots.forEachIndexed { i, word ->
            slot(i, bounds)
            if (i > 0) painter.stripDivider(canvas, bounds.left, bounds, p)
            if (word.isEmpty()) return@forEachIndexed
            val state =
                when (i) {
                    pressed -> SuggestionState.PRESSED
                    highlighted -> SuggestionState.HIGHLIGHTED
                    else -> SuggestionState.NORMAL
                }
            painter.suggestion(canvas, bounds, fit(word, bounds.width() - padding * 2, p.stripText), state, p)
        }
    }

    // Slots are virtual accessibility nodes (TargetAccessibility); taps are not view clicks.
    @Suppress("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pressed = slotAt(event.x, event.y)
                if (pressed != NONE) onPress()
            }

            MotionEvent.ACTION_UP -> {
                val hit = pressed.takeIf { it != NONE && it == slotAt(event.x, event.y) }
                pressed = NONE
                hit?.let { onPick(slots[it]) }
            }

            MotionEvent.ACTION_CANCEL -> pressed = NONE
        }
        invalidate()
        return true
    }

    override fun getAccessibilityNodeProvider(): AccessibilityNodeProvider = accessibility

    override fun dispatchHoverEvent(event: MotionEvent): Boolean = accessibility.onHover(event) || super.dispatchHoverEvent(event)

    internal companion object {
        private const val NONE = -1
        private const val CENTER = 1
        private const val ELLIPSIS = "…"

        /** [word] as drawn in [width] px: whole, or cut to end in an ellipsis. */
        fun fit(word: String, width: Float, paint: Paint): String {
            if (paint.measureText(word) <= width) return word
            var n = paint.breakText(word, true, (width - paint.measureText(ELLIPSIS)).coerceAtLeast(0f), null)
            if (n > 0 && Character.isHighSurrogate(word[n - 1])) n--
            return word.substring(0, n) + ELLIPSIS
        }
    }
}
