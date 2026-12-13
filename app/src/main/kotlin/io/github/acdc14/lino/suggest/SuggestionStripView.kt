package io.github.acdc14.lino.suggest

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeProvider
import io.github.acdc14.lino.R
import io.github.acdc14.lino.emoji.A11yTarget
import io.github.acdc14.lino.emoji.TargetAccessibility
import io.github.acdc14.lino.ime.LongPressDelay
import io.github.acdc14.lino.theme.Icon
import io.github.acdc14.lino.theme.KeyIcons
import io.github.acdc14.lino.theme.KeyboardPainter
import io.github.acdc14.lino.theme.LinoTheme
import io.github.acdc14.lino.theme.PaintSet
import io.github.acdc14.lino.theme.Spacing
import io.github.acdc14.lino.theme.SuggestionState
import io.github.acdc14.lino.theme.Touch
import io.github.acdc14.lino.theme.Weave

/** Whether the typed word can be added to the learned words by hand, or was just added (learning/R6). */
enum class AddState { NONE, ADDABLE, ADDED }

/**
 * The suggestion strip above the keys (suggestions/R5): three equal slots, the typed word, the
 * best candidate and the second; long words end in an ellipsis. Content changes without
 * animation. Words shown here are never stored or logged. An addable word with no candidates
 * shows an add icon in the center; a word just added shows a check there (learning/R6).
 */
class SuggestionStripView(context: Context) : View(context) {
    /** A slot was tapped: its word replaces the current one. */
    var onPick: (String) -> Unit = {}
    var onPress: () -> Unit = {}

    /** The add icon was tapped (learning/R6). */
    var onAdd: () -> Unit = {}

    /** The check was tapped: the add is undone (learning/R6). */
    var onRemove: () -> Unit = {}

    /** The typed word's slot was long-pressed: it is added, or its add undone (learning/R6). */
    var onLongPressTyped: () -> Unit = {}

    var longPressDelay: Long = LongPressDelay.NORMAL.ms

    internal val icons = KeyIcons(context)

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
            value?.let(icons::tint)
            weave = value?.let { Weave(it, density) }
            invalidate()
        }

    /** The words in the slots, left to right; empty strings are empty slots. */
    var slots: List<String> = Words.slots("", emptyList())
        private set

    /** The slot marked as the pending autocorrection (autocorrect/R2), or -1. */
    var highlighted = NONE
        private set

    var addState = AddState.NONE
        private set

    // A handler of its own: a view's postDelayed waits for the window, and runs nothing before it.
    private val timer = Handler(Looper.getMainLooper())

    private val longPress = Runnable {
        if (pressed != TYPED) return@Runnable
        pressed = NONE
        invalidate()
        onLongPressTyped()
    }

    /** Shows [typed] and its [candidates]; a [correction] is marked in the center slot. */
    fun show(typed: String, candidates: List<String>, correction: String? = null, add: AddState = AddState.NONE) {
        val next = Words.slots(typed, candidates, correction)
        val state = if (typed.isEmpty()) AddState.NONE else add
        val mark = if (correction != null && next[CENTER] == correction && state != AddState.ADDED) CENTER else NONE
        if (next == slots && mark == highlighted && state == addState) return
        slots = next
        highlighted = mark
        addState = state
        pressed = NONE
        timer.removeCallbacks(longPress)
        invalidate()
        accessibility.contentChanged()
    }

    /** The icon the center slot shows instead of a word, if any (learning/R6). */
    internal val centerIcon: Icon?
        get() = when {
            addState == AddState.ADDED -> Icon.WORD_ADDED
            addState == AddState.ADDABLE && slots[CENTER].isEmpty() -> Icon.ADD_WORD
            else -> null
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

    private fun active(i: Int): Boolean = slots[i].isNotEmpty() || (i == CENTER && centerIcon != null)

    private fun slotAt(x: Float, y: Float): Int = slots.indices.firstOrNull { active(it) && slot(it).contains(x, y) } ?: NONE

    private fun tap(i: Int) = when {
        i != CENTER || centerIcon == null -> onPick(slots[i])
        centerIcon == Icon.WORD_ADDED -> onRemove()
        else -> onAdd()
    }

    private fun targets(): List<A11yTarget> = slots.indices.filter(::active).map { i ->
        val typed = slots[TYPED]
        val label =
            when {
                i == CENTER && centerIcon == Icon.WORD_ADDED -> resources.getString(R.string.A11Y_REMOVE_WORD, typed)
                i == CENTER && centerIcon == Icon.ADD_WORD -> resources.getString(R.string.A11Y_ADD_WORD, typed)
                else -> resources.getString(R.string.SUGGESTION_LABEL, slots[i])
            }
        val longClickLabel =
            when (addState.takeIf { i == TYPED }) {
                AddState.ADDABLE -> resources.getString(R.string.A11Y_ADD_WORD, typed)
                AddState.ADDED -> resources.getString(R.string.A11Y_REMOVE_WORD, typed)
                else -> null
            }
        A11yTarget(slot(i), label, longClickLabel, longClickLabel?.let { { onLongPressTyped() } }) { tap(i) }
    }

    override fun onDraw(canvas: Canvas) {
        val p = paints ?: return
        rect.set(0f, 0f, width.toFloat(), height.toFloat())
        weave?.let { painter.background(canvas, rect, it) }
        if (slots.all(String::isEmpty)) return
        val icon = centerIcon
        slots.forEachIndexed { i, word ->
            slot(i, bounds)
            if (i > 0) painter.stripDivider(canvas, bounds.left, bounds, p)
            if (!active(i)) return@forEachIndexed
            val state =
                when (i) {
                    pressed -> SuggestionState.PRESSED
                    highlighted -> SuggestionState.HIGHLIGHTED
                    else -> SuggestionState.NORMAL
                }
            if (i == CENTER && icon != null) {
                painter.suggestion(canvas, bounds, "", state, p)
                painter.icon(canvas, bounds, icons[icon])
            } else {
                painter.suggestion(canvas, bounds, fit(word, bounds.width() - padding * 2, p.stripText), state, p)
            }
        }
    }

    // Slots are virtual accessibility nodes (TargetAccessibility); taps are not view clicks.
    @Suppress("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pressed = slotAt(event.x, event.y)
                if (pressed != NONE) onPress()
                if (pressed == TYPED) timer.postDelayed(longPress, longPressDelay)
            }

            MotionEvent.ACTION_MOVE -> if (pressed == TYPED && slotAt(event.x, event.y) != TYPED) timer.removeCallbacks(longPress)

            MotionEvent.ACTION_UP -> {
                timer.removeCallbacks(longPress)
                val hit = pressed.takeIf { it != NONE && it == slotAt(event.x, event.y) }
                pressed = NONE
                hit?.let(::tap)
            }

            MotionEvent.ACTION_CANCEL -> {
                timer.removeCallbacks(longPress)
                pressed = NONE
            }
        }
        invalidate()
        return true
    }

    override fun getAccessibilityNodeProvider(): AccessibilityNodeProvider = accessibility

    override fun dispatchHoverEvent(event: MotionEvent): Boolean = accessibility.onHover(event) || super.dispatchHoverEvent(event)

    internal companion object {
        private const val NONE = -1
        private const val TYPED = 0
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
