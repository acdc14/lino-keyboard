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
import io.github.acdc14.lino.ime.OneFinger
import io.github.acdc14.lino.theme.Icon
import io.github.acdc14.lino.theme.KeyIcons
import io.github.acdc14.lino.theme.KeyboardPainter
import io.github.acdc14.lino.theme.LinoTheme
import io.github.acdc14.lino.theme.PaintSet
import io.github.acdc14.lino.theme.SideInsets
import io.github.acdc14.lino.theme.Spacing
import io.github.acdc14.lino.theme.Strip
import io.github.acdc14.lino.theme.SuggestionState
import io.github.acdc14.lino.theme.Touch
import io.github.acdc14.lino.theme.Weave

/** Whether the typed word can be added to the learned words by hand, or was just added (learning/R6). */
enum class AddState { NONE, ADDABLE, ADDED }

/**
 * The suggestion strip above the keys (suggestions/R5): three equal slots, the typed word, the
 * best candidate and the second; long words end in an ellipsis. Content changes without
 * animation. Words shown here are never stored or logged. An addable word with no candidates
 * shows an add icon in the center, with its best correction, if any, on the right; a word just added shows a check there (learning/R6). Where the
 * field allows emoji, a fixed slot at the right end shows the word's emoji, if any, and the
 * word slots share the rest (suggestions/R8).
 */
class SuggestionStripView(context: Context) : View(context) {
    /** A slot was tapped: its word replaces the current one. */
    var onPick: (String) -> Unit = {}
    var onPress: () -> Unit = {}

    /** The add icon was tapped (learning/R6). */
    var onAdd: () -> Unit = {}

    /** The emoji slot was tapped (suggestions/R8). */
    var onEmoji: (String) -> Unit = {}

    /** An emoji's name for TalkBack (suggestions/R8). */
    var describe: (String) -> String = { it }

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
    internal var paints: PaintSet? = null
        private set

    /** The background texture; null without it (theme/R8). */
    internal var weave: Weave? = null
        private set
    private val accessibility = TargetAccessibility(this) { targets() }
    private var pressed = NONE
    private val finger = OneFinger()

    /** What lifting on the pressed slot does: what it showed when the finger went down (suggestions/R5). */
    private var picks: () -> Unit = {}

    var theme: LinoTheme? = null
        set(value) {
            if (field == value) return
            field = value
            paints = value?.let { PaintSet(it, density, resources.configuration.fontScale) }
            value?.let(icons::tint)
            weave = value?.takeIf { it.hasWeave }?.let { Weave(it, density) }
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

    /** The emoji the emoji slot offers, if any (suggestions/R8). */
    var emoji: String? = null
        private set

    /** Whether the field allows emoji: the emoji slot is laid out, empty or not (suggestions/R8). */
    var emojiSlot = false
        set(value) {
            if (field == value) return
            field = value
            if (!value) emoji = null
            invalidate()
            accessibility.contentChanged()
        }

    // A handler of its own: a view's postDelayed waits for the window, and runs nothing before it.
    private val timer = Handler(Looper.getMainLooper())

    private val longPress = Runnable {
        if (pressed != TYPED) return@Runnable
        pressed = NONE
        invalidate()
        onLongPressTyped()
    }

    /**
     * Shows [typed] and its [candidates]; a [correction] is marked in the center slot; suggested
     * [corrections] fill the slots left (suggestions/R12); [emoji] goes to the emoji slot.
     */
    fun show(
        typed: String,
        candidates: List<String>,
        correction: String? = null,
        add: AddState = AddState.NONE,
        emoji: String? = null,
        corrections: SuggestedCorrections.Found = SuggestedCorrections.Found.NONE
    ) {
        val state = if (typed.isEmpty()) AddState.NONE else add
        val next = Words.slots(typed, candidates, correction, corrections, addable = state != AddState.NONE)
        val mark = if (correction != null && next[CENTER] == correction && state != AddState.ADDED) CENTER else NONE
        val offered = emoji.takeIf { emojiSlot }
        if (next == slots && mark == highlighted && state == addState && offered == this.emoji) return
        val word = slots[TYPED]
        val icon = centerIcon
        slots = next
        highlighted = mark
        addState = state
        this.emoji = offered
        // New suggestions for the word under way keep the finger's pick; the add icon is for the exact word it showed.
        if (!Words.sameWriting(word, slots[TYPED]) || (pressed == CENTER && icon != null && word != slots[TYPED])) pressed = NONE
        if (pressed != TYPED || word != slots[TYPED]) timer.removeCallbacks(longPress)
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
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), (Strip.HEIGHT * density).toInt())
    }

    /** The room at each side: the slots stay between them (typing/R17, R19). A press under way ends. */
    var insets: SideInsets = SideInsets.NONE
        set(value) {
            if (field == value) return
            field = value
            pressed = NONE
            timer.removeCallbacks(longPress)
            invalidate()
            accessibility.contentChanged()
        }

    /** Slot [i]'s bounds in this view, into [out]: the word slots, then [EMOJI] at the right end. */
    internal fun slot(i: Int, out: RectF = RectF()): RectF {
        val emojiWidth = if (emojiSlot) Touch.MIN_TARGET * density else 0f
        val end = width - insets.right
        if (i == EMOJI) {
            out.set(end - emojiWidth, 0f, end, height.toFloat())
            return out
        }
        val w = (end - insets.left - emojiWidth) / slots.size
        out.set(insets.left + i * w, 0f, insets.left + (i + 1) * w, height.toFloat())
        return out
    }

    /** How many slots there are. Walked by number where it draws: a range's iterator is an object per frame. */
    private val count get() = if (emojiSlot) EMOJI + 1 else Words.SLOTS

    private fun active(i: Int): Boolean = when (i) {
        EMOJI -> emoji != null
        CENTER -> slots[i].isNotEmpty() || centerIcon != null
        else -> slots[i].isNotEmpty()
    }

    private fun slotAt(x: Float, y: Float): Int = (0 until count).firstOrNull { active(it) && slot(it).contains(x, y) } ?: NONE

    private fun tap(i: Int) = action(i)()

    /** What tapping slot [i] does, with what it shows now. */
    private fun action(i: Int): () -> Unit {
        if (i == EMOJI) {
            val shown = emoji ?: return {}
            return { onEmoji(shown) }
        }
        val word = slots[i]
        return when (centerIcon.takeIf { i == CENTER }) {
            null -> ({ onPick(word) })
            Icon.WORD_ADDED -> onRemove
            else -> onAdd
        }
    }

    internal fun targets(): List<A11yTarget> = (0 until count).filter(::active).map { i ->
        val typed = slots[TYPED]
        val label =
            when {
                i == EMOJI -> resources.getString(R.string.SUGGESTION_EMOJI, describe(emoji.orEmpty()))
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
        A11yTarget(i, slot(i), label, longClickLabel, longClickLabel?.let { { onLongPressTyped() } }) { tap(i) }
    }

    override fun onDraw(canvas: Canvas) {
        val p = paints ?: return
        rect.set(0f, 0f, width.toFloat(), height.toFloat())
        painter.background(canvas, rect, weave, p)
        var any = false
        for (i in 0 until count) any = any || active(i)
        if (!any) return
        val icon = centerIcon
        for (i in 0 until count) {
            slot(i, bounds)
            if (i > 0) painter.stripDivider(canvas, bounds.left, bounds, p)
            if (!active(i)) continue
            val state =
                when (i) {
                    pressed -> SuggestionState.PRESSED
                    highlighted -> SuggestionState.HIGHLIGHTED
                    else -> SuggestionState.NORMAL
                }
            if (i == EMOJI) {
                painter.suggestion(canvas, bounds, "", state, p)
                painter.emojiCell(canvas, bounds, emoji.orEmpty(), false, p)
            } else if (i == CENTER && icon != null) {
                painter.suggestion(canvas, bounds, "", state, p)
                painter.icon(canvas, bounds, icons[icon])
            } else {
                painter.suggestion(canvas, bounds, fitted[i].text(slots[i], bounds.width() - padding * 2, p.stripText), state, p)
            }
        }
    }

    /** What a slot draws of its word, cut again only when the word, its room or the paint is another one. */
    private class Fitted {
        private var word = ""
        private var width = 0f
        private var paint: Paint? = null
        private var text = ""

        fun text(word: String, width: Float, paint: Paint): String {
            if (word != this.word || width != this.width || paint !== this.paint) {
                this.word = word
                this.width = width
                this.paint = paint
                text = fit(word, width, paint)
            }
            return text
        }
    }

    private val fitted = Array(Words.SLOTS) { Fitted() }

    // Slots are virtual accessibility nodes (TargetAccessibility); taps are not view clicks.
    @Suppress("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (finger.action(event) { insets.contains(it, width.toFloat()) }) {
            MotionEvent.ACTION_DOWN -> {
                pressed = slotAt(finger.x, finger.y)
                if (pressed != NONE) {
                    picks = action(pressed)
                    onPress()
                }
                if (pressed == TYPED) timer.postDelayed(longPress, longPressDelay)
            }

            MotionEvent.ACTION_MOVE -> if (pressed == TYPED && !slot(TYPED).contains(finger.x, finger.y)) timer.removeCallbacks(longPress)

            MotionEvent.ACTION_UP -> {
                timer.removeCallbacks(longPress)
                val hit = pressed != NONE && slot(pressed).contains(finger.x, finger.y)
                pressed = NONE
                if (hit) picks()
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

        /** The emoji slot's index, after the word slots (suggestions/R8). */
        const val EMOJI = Words.SLOTS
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
