package io.github.acdc14.lino.emoji

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityNodeProvider
import androidx.core.graphics.withClip
import io.github.acdc14.lino.R
import io.github.acdc14.lino.theme.KeyKind
import io.github.acdc14.lino.theme.KeyboardPainter
import io.github.acdc14.lino.theme.LinoTheme
import io.github.acdc14.lino.theme.PaintSet
import io.github.acdc14.lino.theme.Spacing
import io.github.acdc14.lino.theme.Touch
import io.github.acdc14.lino.theme.Weave
import kotlin.math.abs

/**
 * Emoji search above the letters (emoji/R3): a query bar with ABC to leave, then one row of results
 * that scrolls sideways, best first, or "No emoji found". The query lives only here: the letters
 * type into it, never into the host field, and it is never stored or logged.
 */
class EmojiSearchBar(context: Context) : View(context) {
    var onEmoji: (String) -> Unit = {}
    var onLetters: () -> Unit = {}
    var onPress: () -> Unit = {}

    /** Labels results for TalkBack (emoji/R5). */
    var describe: (String) -> String = { it }

    private val density = resources.displayMetrics.density
    private val painter = KeyboardPainter(density)
    private val row = Touch.MIN_TARGET * density
    private val padding = Spacing.XS * density
    private val textStart = Spacing.M * density
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val rect = RectF()
    private var paints: PaintSet? = null
    private var weave: Weave? = null
    private val accessibility = TargetAccessibility(this) { targets() }

    var theme: LinoTheme? = null
        set(value) {
            if (field == value) return
            field = value
            paints = value?.let { PaintSet(it, density, resources.configuration.fontScale) }
            weave = value?.let { Weave(it, density) }
            invalidate()
        }

    var query: String = ""
        private set

    var results: List<String> = emptyList()
        private set

    private var scroll = 0f

    /** Shows [query] and its [results]: the row scrolls back to the best match. */
    fun show(query: String, results: List<String>) {
        this.query = query
        this.results = results
        scroll = 0f
        invalidate()
        accessibility.contentChanged()
    }

    /** The empty state shows: a query without results. */
    val showsNoResults: Boolean get() = query.isNotBlank() && results.isEmpty()

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), (row * 2).toInt())
    }

    /** Each side margin in px, already capped for the width: everything stays between them (typing/R17). */
    var sideMargin: Float = 0f
        set(value) {
            if (field == value) return
            field = value
            scroll = scroll.coerceIn(0f, maxScroll)
            invalidate()
            accessibility.contentChanged()
        }

    private val end get() = width - sideMargin
    private val letters get() = RectF(sideMargin, 0f, sideMargin + row * SIDE_KEY, row)
    private val maxScroll get() = (results.size * row - (end - sideMargin)).coerceAtLeast(0f)

    /** The result cells on screen, between the side margins. */
    internal fun resultCells(): List<Pair<String, RectF>> = results.mapIndexedNotNull { i, emoji ->
        val left = sideMargin + i * row - scroll
        if (left + row <= sideMargin || left >= end) null else emoji to RectF(left, row, left + row, row * 2)
    }

    private fun targets(): List<A11yTarget> {
        val out = ArrayList<A11yTarget>()
        out += A11yTarget(letters, resources.getString(R.string.KEY_LETTERS), click = onLetters)
        val box = RectF(letters.right, 0f, end, row)
        out += A11yTarget(box, query.ifEmpty { resources.getString(R.string.EMOJI_SEARCH) }) {}
        if (showsNoResults) {
            out += A11yTarget(RectF(sideMargin, row, end, row * 2), resources.getString(R.string.EMOJI_NO_RESULTS)) {}
        }
        // A result cut by the margin is a node only where it shows (typing/R17).
        resultCells().forEach { (emoji, bounds) ->
            bounds.intersect(sideMargin, bounds.top, end, bounds.bottom)
            out += A11yTarget(bounds, describe(emoji)) { onEmoji(emoji) }
        }
        return out
    }

    /** Where [text] must be anchored so it starts at [left]: shared paints may be centered or right-aligned. */
    internal fun anchorFor(text: String, left: Float, paint: Paint): Float = when (paint.textAlign) {
        Paint.Align.CENTER -> left + paint.measureText(text) / 2
        Paint.Align.RIGHT -> left + paint.measureText(text)
        else -> left
    }

    override fun onDraw(canvas: Canvas) {
        val p = paints ?: return
        rect.set(0f, 0f, width.toFloat(), height.toFloat())
        weave?.let { painter.background(canvas, rect, it) }
        rect.set(letters)
        rect.inset(padding, padding)
        painter.keyPlate(canvas, rect, KeyKind.FUNCTION, pressedLetters, p)
        painter.label(canvas, rect, EmojiPanelView.LETTERS, p.keyLabelSmall)
        // The query box: a key-colored field with the text, or the hint, and a caret.
        rect.set(letters.right + padding, padding, end - padding, row - padding)
        painter.keyPlate(canvas, rect, KeyKind.CHARACTER, false, p)
        val paint = if (query.isEmpty()) p.secondarySmall else p.stripText
        val text = query.ifEmpty { resources.getString(R.string.EMOJI_SEARCH) }
        val baseline = rect.centerY() - (paint.ascent() + paint.descent()) / 2
        val x = rect.left + textStart
        canvas.withClip(rect) {
            drawText(text, anchorFor(text, x, paint), baseline, paint)
            val caret = x + if (query.isEmpty()) 0f else paint.measureText(query)
            drawRect(caret, rect.top + padding * 2, caret + this@EmojiSearchBar.density * CARET, rect.bottom - padding * 2, p.indicator)
        }
        rect.set(sideMargin, row, end, row * 2)
        if (showsNoResults) {
            painter.label(canvas, rect, resources.getString(R.string.EMOJI_NO_RESULTS), p.secondarySmall)
            return
        }
        canvas.withClip(rect) {
            resultCells().forEach { (emoji, bounds) -> painter.emojiCell(this, bounds, emoji, emoji == pressed, p) }
        }
    }

    private var pressed: String? = null
    private var pressedLetters = false
    private var downX = 0f
    private var lastX = 0f
    private var dragging = false

    /** The gesture went down in a side margin: it does nothing until the next one (typing/R17). */
    private var inMargin = false

    // Targets are virtual accessibility nodes (TargetAccessibility); taps are not view clicks.
    @Suppress("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) inMargin = event.x < sideMargin || event.x >= end
        if (inMargin) return true
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                lastX = event.x
                dragging = false
                pressedLetters = letters.contains(event.x, event.y)
                pressed = resultCells().firstOrNull { it.second.contains(event.x, event.y) }?.first
                if (pressedLetters || pressed != null) onPress()
            }

            MotionEvent.ACTION_MOVE -> {
                if (!dragging && event.y >= row && abs(event.x - downX) > touchSlop) {
                    dragging = true
                    pressed = null
                }
                if (dragging) scroll = (scroll + lastX - event.x).coerceIn(0f, maxScroll)
                lastX = event.x
            }

            MotionEvent.ACTION_UP -> {
                val hitLetters = pressedLetters && letters.contains(event.x, event.y)
                val result = pressed?.takeIf { e -> resultCells().any { it.first == e && it.second.contains(event.x, event.y) } }
                pressed = null
                pressedLetters = false
                if (dragging) accessibility.contentChanged()
                dragging = false
                if (hitLetters) onLetters() else result?.let(onEmoji)
            }

            MotionEvent.ACTION_CANCEL -> {
                pressed = null
                pressedLetters = false
                dragging = false
            }
        }
        invalidate()
        return true
    }

    override fun getAccessibilityNodeProvider(): AccessibilityNodeProvider = accessibility

    override fun dispatchHoverEvent(event: MotionEvent): Boolean = accessibility.onHover(event) || super.dispatchHoverEvent(event)

    private companion object {
        const val SIDE_KEY = 1.5f
        const val CARET = 2f
    }
}
