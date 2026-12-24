package io.github.acdc14.lino.panel

import android.content.Context
import android.graphics.Canvas
import android.graphics.RectF
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityNodeProvider
import android.widget.OverScroller
import io.github.acdc14.lino.R
import io.github.acdc14.lino.emoji.A11yTarget
import io.github.acdc14.lino.emoji.TargetAccessibility
import io.github.acdc14.lino.theme.Icon
import io.github.acdc14.lino.theme.KeyIcons
import io.github.acdc14.lino.theme.KeyKind
import io.github.acdc14.lino.theme.KeyboardPainter
import io.github.acdc14.lino.theme.LinoTheme
import io.github.acdc14.lino.theme.PaintSet
import io.github.acdc14.lino.theme.SideInsets
import io.github.acdc14.lino.theme.Spacing
import io.github.acdc14.lino.theme.Touch
import io.github.acdc14.lino.theme.Weave
import kotlin.math.abs

/** Something in a panel that takes a tap; one that [scrolls] lets go when the finger drags the content. */
internal open class PanelTarget(val bounds: RectF, val scrolls: Boolean)

/**
 * What the panels in the keys' place share (emoji/R2, clipboard/R3): content that scrolls with fling between
 * [gridTop] and [gridBottom], and a bar under it with ABC, delete and clear or undo.
 */
abstract class PanelView(context: Context) : View(context) {
    var onLetters: () -> Unit = {}
    var onDelete: () -> Unit = {}
    var onClear: () -> Unit = {}
    var onUndo: () -> Unit = {}

    /** Touch down on any target, for key feedback (typing/R9). */
    var onPress: () -> Unit = {}

    internal val density = resources.displayMetrics.density
    internal val painter = KeyboardPainter(density)

    /** Inflated once per view, tinted on theme change (theme/R11). */
    internal val icons = KeyIcons(context)
    internal val accessibility = TargetAccessibility(this) { targets().map { t -> A11yTarget(t.bounds, describe(t)) { perform(t) } } }
    private val scroller = OverScroller(context)
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val maxFling = ViewConfiguration.get(context).scaledMaximumFlingVelocity.toFloat()
    internal val barHeight = Touch.MIN_TARGET * density
    internal val padding = Spacing.XS * density
    internal val rect = RectF()
    internal var paints: PaintSet? = null
        private set

    /** The background texture; null without it (theme/R8). */
    internal var weave: Weave? = null
        private set
    private var velocity: VelocityTracker? = null

    var theme: LinoTheme? = null
        set(value) {
            if (field == value) return
            field = value
            paints = value?.let { PaintSet(it, density, resources.configuration.fontScale) }
            weave = value?.takeIf { it.hasWeave }?.let { Weave(it, density) }
            value?.let(icons::tint)
            onTheme()
            invalidate()
        }

    /** Whether the last delete or clear can be undone: the bar offers undo instead of clear. */
    var canUndo: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            invalidate()
            accessibility.contentChanged()
        }

    /** Space under the bar for the navigation bar, in px. */
    var bottomInset: Int = 0
        set(value) {
            if (field == value) return
            field = value
            rebuild()
        }

    /** The room at each side: content and bar stay between them (typing/R17, R19). A press under way ends. */
    var insets: SideInsets = SideInsets.NONE
        set(value) {
            if (field == value) return
            field = value
            pressed = null
            dragging = false
            rebuild()
        }

    /** The width between the side insets. */
    internal val inner get() = insets.inner(width.toFloat())
    internal var scroll = 0f

    internal abstract val gridTop: Float
    internal val gridBottom get() = height - bottomInset - barHeight
    internal val gridHeight get() = (gridBottom - gridTop).coerceAtLeast(0f)
    internal abstract val contentHeight: Float
    internal val maxScroll get() = (contentHeight - gridHeight).coerceAtLeast(0f)

    /** Lays the content out again: the size, the insets or the content changed. */
    internal abstract fun rebuild()

    internal open fun onTheme() = Unit

    /** Everything that takes a tap, in reading order. TalkBack nodes use the same list. */
    internal abstract fun targets(): List<PanelTarget>

    /** What TalkBack reads for [target]. */
    internal abstract fun describe(target: PanelTarget): String

    internal abstract fun perform(target: PanelTarget)

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = rebuild()

    internal fun stopScroll() = scroller.forceFinished(true)

    internal fun drawBackground(canvas: Canvas, p: PaintSet) {
        rect.set(0f, 0f, width.toFloat(), height.toFloat())
        painter.background(canvas, rect, weave, p)
    }

    // The bar (emoji/R2, clipboard/R3): ABC at the start, delete at the end, clear or undo before it.

    internal fun lettersBounds() = RectF(insets.left, gridBottom, insets.left + barHeight * SIDE_KEY, gridBottom + barHeight)

    internal fun deleteBounds(): RectF {
        val end = width - insets.right
        return RectF(end - barHeight * SIDE_KEY, gridBottom, end, gridBottom + barHeight)
    }

    internal fun drawLetters(canvas: Canvas, t: PanelTarget, down: Boolean, p: PaintSet) =
        barKey(canvas, t, down, p) { painter.label(canvas, rect, LETTERS, p.keyLabelSmall) }

    internal fun drawBarIcon(canvas: Canvas, t: PanelTarget, icon: Icon, down: Boolean, p: PaintSet) =
        barKey(canvas, t, down, p) { painter.icon(canvas, rect, icons[icon]) }

    internal fun drawClear(canvas: Canvas, t: PanelTarget, p: PaintSet) =
        painter.label(canvas, t.bounds, resources.getString(if (canUndo) R.string.EMOJI_UNDO else R.string.EMOJI_CLEAR), p.stripText)

    private inline fun barKey(canvas: Canvas, t: PanelTarget, down: Boolean, p: PaintSet, content: () -> Unit) {
        rect.set(t.bounds)
        rect.inset(padding, padding)
        painter.keyPlate(canvas, rect, KeyKind.FUNCTION, down, p)
        content()
    }

    // Touch: a tap on a target performs it; a vertical drag scrolls the content, with fling.

    internal var pressed: PanelTarget? = null
        private set
    private var downX = 0f
    private var downY = 0f
    private var lastY = 0f
    private var dragging = false

    /** The gesture went down in a side margin: it does nothing until the next one (typing/R17). */
    private var inMargin = false

    /** The content under the finger changed: lifting does nothing. */
    internal fun dropPress() {
        pressed = null
    }

    // Targets are virtual accessibility nodes (TargetAccessibility); taps are not view clicks.
    @Suppress("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) inMargin = !insets.contains(event.x, width.toFloat())
        if (inMargin) return true
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                scroller.forceFinished(true)
                velocity?.recycle()
                velocity = VelocityTracker.obtain().also { it.addMovement(event) }
                downX = event.x
                downY = event.y
                lastY = event.y
                dragging = false
                pressed = targets().firstOrNull { it.bounds.contains(event.x, event.y) }
                if (pressed != null) onPress()
                invalidate()
            }

            MotionEvent.ACTION_MOVE -> {
                velocity?.addMovement(event)
                val inGrid = downY in gridTop..gridBottom
                if (!dragging && inGrid && abs(event.y - downY) > touchSlop) {
                    dragging = true
                    pressed = null
                }
                if (dragging) {
                    scrollBy(lastY - event.y)
                } else if (abs(event.x - downX) > touchSlop && pressed?.scrolls == true) {
                    pressed = null
                }
                lastY = event.y
                invalidate()
            }

            MotionEvent.ACTION_UP -> {
                velocity?.addMovement(event)
                val target = pressed
                pressed = null
                if (dragging) {
                    velocity?.let {
                        it.computeCurrentVelocity(MILLIS, maxFling)
                        scroller.fling(0, scroll.toInt(), 0, -it.yVelocity.toInt(), 0, 0, 0, maxScroll.toInt())
                        postInvalidateOnAnimation()
                    }
                } else if (target != null && target.bounds.contains(event.x, event.y)) {
                    perform(target)
                }
                dragging = false
                invalidate()
            }

            MotionEvent.ACTION_CANCEL -> {
                pressed = null
                dragging = false
                invalidate()
            }
        }
        return true
    }

    private fun scrollBy(dy: Float) {
        val next = (scroll + dy).coerceIn(0f, maxScroll)
        if (next == scroll) return
        scroll = next
        accessibility.contentChanged()
    }

    override fun computeScroll() {
        if (scroller.computeScrollOffset()) {
            scroll = scroller.currY.toFloat().coerceIn(0f, maxScroll)
            postInvalidateOnAnimation()
        }
    }

    override fun getAccessibilityNodeProvider(): AccessibilityNodeProvider = accessibility

    override fun dispatchHoverEvent(event: MotionEvent): Boolean = accessibility.onHover(event) || super.dispatchHoverEvent(event)

    internal companion object {
        /** Side keys of the bar (ABC, delete) are this many bar heights wide. */
        const val SIDE_KEY = 1.5f
        const val MILLIS = 1000
        const val LETTERS = "ABC"
    }
}
