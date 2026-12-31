package io.github.acdc14.lino.emoji

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityNodeProvider
import androidx.core.graphics.withClip
import io.github.acdc14.lino.R
import io.github.acdc14.lino.ime.OneFinger
import io.github.acdc14.lino.panel.PanelView
import io.github.acdc14.lino.theme.KeyKind
import io.github.acdc14.lino.theme.KeyboardPainter
import io.github.acdc14.lino.theme.LinoTheme
import io.github.acdc14.lino.theme.PaintSet
import io.github.acdc14.lino.theme.SideInsets
import io.github.acdc14.lino.theme.Spacing
import io.github.acdc14.lino.theme.Strip
import io.github.acdc14.lino.theme.Touch
import io.github.acdc14.lino.theme.Weave
import kotlin.math.abs

/**
 * Emoji search right above the letters (emoji/R3): a 40 dp query bar with ABC to leave, then one 48 dp row of
 * results that scrolls sideways, best first, or why there are none. With the number row on it takes the strip's and the
 * number row's place, so the keyboard keeps its height. The query lives only here: the letters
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

    /** The query bar, as tall as the suggestion strip; the results row under it keeps full touch targets (emoji/R3). */
    private val bar = Strip.HEIGHT * density
    private val row = Touch.MIN_TARGET * density
    private val padding = Spacing.XS * density
    private val textStart = Spacing.M * density
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val rect = RectF()
    internal var paints: PaintSet? = null
        private set

    /** The background texture; null without it (theme/R8). */
    internal var weave: Weave? = null
        private set
    private val accessibility = TargetAccessibility(this) { targets() }

    var theme: LinoTheme? = null
        set(value) {
            if (field == value) return
            field = value
            paints = value?.let { PaintSet(it, density, resources.configuration.fontScale) }
            weave = value?.takeIf { it.hasWeave }?.let { Weave(it, density) }
            invalidate()
        }

    var query: String = ""
        private set

    var results: List<String> = emptyList()
        private set

    private var scroll = 0f

    /** Whether the emoji to search are there (emoji/R3). */
    enum class Source { LOADING, READY, FAILED }

    private var source = Source.READY

    /** Shows [query] and its [results] in [source]: the row scrolls back to the best match. */
    fun show(query: String, results: List<String>, source: Source) {
        this.query = query
        this.results = results
        this.source = source
        scroll = 0f
        invalidate()
        accessibility.contentChanged()
    }

    /** What the row says instead of results: the emoji failed to load, or none matches. Nothing while they load. */
    val message: String?
        get() = when {
            source == Source.FAILED -> resources.getString(R.string.EMOJI_LOAD_FAILED)
            source == Source.READY && query.isNotBlank() && results.isEmpty() -> resources.getString(R.string.EMOJI_NO_RESULTS)
            else -> null
        }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), (bar + row).toInt())
    }

    /** The room at each side: everything stays between them (typing/R17, R19). A press under way ends. */
    var insets: SideInsets = SideInsets.NONE
        set(value) {
            if (field == value) return
            field = value
            pressed = null
            pressedLetters = false
            scroll = scroll.coerceIn(0f, maxScroll)
            invalidate()
            accessibility.contentChanged()
        }

    private val end get() = width - insets.right
    private val lettersEnd get() = insets.left + row * SIDE_KEY
    private val maxScroll get() = (results.size * row - (end - insets.left)).coerceAtLeast(0f)

    /** The result cells on screen, between the side margins. */
    internal fun resultCells(): List<Pair<String, RectF>> {
        val out = ArrayList<Pair<String, RectF>>()
        eachResult { emoji, left -> out += emoji to RectF(left, bar, left + row, bar + row) }
        return out
    }

    /** The results on screen and where each starts. */
    private inline fun eachResult(each: (String, Float) -> Unit) {
        for (i in results.indices) {
            val left = insets.left + i * row - scroll
            if (left + row > insets.left && left < end) each(results[i], left)
        }
    }

    private fun letters(out: RectF) = out.set(insets.left, 0f, lettersEnd, bar)

    /** The nodes that aren't results; a result's key is its emoji (emoji/R11). */
    private enum class Part { LETTERS, QUERY, MESSAGE }

    internal fun targets(): List<A11yTarget> {
        val out = ArrayList<A11yTarget>()
        out += A11yTarget(Part.LETTERS, RectF().also(::letters), resources.getString(R.string.KEY_LETTERS), click = onLetters)
        val box = RectF(lettersEnd, 0f, end, bar)
        out += A11yTarget(Part.QUERY, box, query.ifEmpty { resources.getString(R.string.EMOJI_SEARCH) }) {}
        message?.let { out += A11yTarget(Part.MESSAGE, RectF(insets.left, bar, end, bar + row), it) {} }
        // A result cut by the margin is a node only where it shows (typing/R17).
        resultCells().forEach { (emoji, bounds) ->
            bounds.intersect(insets.left, bounds.top, end, bounds.bottom)
            out += A11yTarget(emoji, bounds, describe(emoji)) { onEmoji(emoji) }
        }
        return out
    }

    private fun box(out: RectF) = out.set(lettersEnd + padding, padding, end - padding, bar - padding)

    private fun queryPaint(p: PaintSet): Paint = if (query.isEmpty()) p.secondarySmall else p.stripText

    private fun baseline(box: RectF, paint: Paint) = box.centerY() - (paint.ascent() + paint.descent()) / 2

    /** Where the query, or the hint, and the ABC label draw their ink, with their plates; for tests. */
    internal fun ink(query: Rect, queryBox: RectF, letters: Rect, lettersPlate: RectF) {
        val p = checkNotNull(paints)
        box(queryBox)
        val paint = queryPaint(p)
        val text = this.query.ifEmpty { resources.getString(R.string.EMOJI_SEARCH) }
        paint.getTextBounds(text, 0, text.length, query)
        // Drawn from [anchorFor], so the ink starts at the text start whatever the paint's alignment.
        query.offset((queryBox.left + textStart).toInt(), baseline(queryBox, paint).toInt())
        letters(lettersPlate)
        lettersPlate.inset(padding, padding)
        val label = p.keyLabelSmall
        label.getTextBounds(PanelView.LETTERS, 0, PanelView.LETTERS.length, letters)
        // KeyboardPainter.label: centered on the plate.
        val width = label.measureText(PanelView.LETTERS)
        letters.offset((lettersPlate.centerX() - width / 2).toInt(), baseline(lettersPlate, label).toInt())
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
        painter.background(canvas, rect, weave, p)
        letters(rect)
        rect.inset(padding, padding)
        painter.keyPlate(canvas, rect, KeyKind.FUNCTION, pressedLetters, p)
        painter.label(canvas, rect, PanelView.LETTERS, p.keyLabelSmall)
        // The query box: a key-colored field with the text, or the hint, and a caret.
        box(rect)
        painter.keyPlate(canvas, rect, KeyKind.CHARACTER, false, p)
        val paint = queryPaint(p)
        val text = query.ifEmpty { resources.getString(R.string.EMOJI_SEARCH) }
        val baseline = baseline(rect, paint)
        val x = rect.left + textStart
        canvas.withClip(rect) {
            drawText(text, anchorFor(text, x, paint), baseline, paint)
            val caret = x + if (query.isEmpty()) 0f else paint.measureText(query)
            drawRect(caret, rect.top + padding * 2, caret + this@EmojiSearchBar.density * CARET, rect.bottom - padding * 2, p.indicator)
        }
        rect.set(insets.left, bar, end, bar + row)
        message?.let {
            painter.label(canvas, rect, it, p.secondarySmall)
            return
        }
        canvas.withClip(rect) {
            eachResult { emoji, left ->
                rect.set(left, bar, left + row, bar + row)
                painter.emojiCell(this, rect, emoji, emoji == pressed, p)
            }
        }
    }

    private var pressed: String? = null

    /** Where the pressed result was when the finger went down: a key held then types first and the row changes (emoji/R3). */
    private val pressedCell = RectF()
    private var pressedLetters = false
    private var downX = 0f
    private var lastX = 0f
    private var dragging = false

    private val finger = OneFinger()

    private fun onLettersKey(): Boolean {
        letters(rect)
        return rect.contains(finger.x, finger.y)
    }

    // Targets are virtual accessibility nodes (TargetAccessibility); taps are not view clicks.
    @Suppress("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (finger.action(event) { insets.contains(it, width.toFloat()) }) {
            MotionEvent.ACTION_DOWN -> {
                downX = finger.x
                lastX = finger.x
                dragging = false
                pressedLetters = onLettersKey()
                val cell = resultCells().firstOrNull { it.second.contains(finger.x, finger.y) }
                pressed = cell?.first
                cell?.second?.let(pressedCell::set)
                if (pressedLetters || pressed != null) onPress()
            }

            MotionEvent.ACTION_MOVE -> {
                if (!dragging && finger.y >= bar && abs(finger.x - downX) > touchSlop) {
                    dragging = true
                    pressed = null
                }
                if (dragging) scroll = (scroll + lastX - finger.x).coerceIn(0f, maxScroll)
                lastX = finger.x
            }

            MotionEvent.ACTION_UP -> {
                val hitLetters = pressedLetters && onLettersKey()
                val result = pressed?.takeIf { pressedCell.contains(finger.x, finger.y) }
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
