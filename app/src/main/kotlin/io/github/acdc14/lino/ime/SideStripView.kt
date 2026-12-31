package io.github.acdc14.lino.ime

import android.content.Context
import android.graphics.Canvas
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeProvider
import io.github.acdc14.lino.R
import io.github.acdc14.lino.emoji.A11yTarget
import io.github.acdc14.lino.emoji.TargetAccessibility
import io.github.acdc14.lino.theme.DockSide
import io.github.acdc14.lino.theme.Icon
import io.github.acdc14.lino.theme.KeyIcons
import io.github.acdc14.lino.theme.KeyboardPainter
import io.github.acdc14.lino.theme.LinoTheme
import io.github.acdc14.lino.theme.PaintSet
import io.github.acdc14.lino.theme.Spacing
import io.github.acdc14.lino.theme.Touch

/**
 * The room beside the docked keys in one-handed mode (typing/R19): change side and full size, one above the other.
 * It draws only its buttons, over the keyboard's background, and leaves every other touch to the views below,
 * where it is a touch in a side margin.
 */
class SideStripView(context: Context) : View(context) {
    /** The buttons, top to bottom. */
    internal enum class Button { CHANGE_SIDE, FULL_SIZE }

    /** Called when a finger goes down on a button, before anything changes. */
    var onPress: () -> Unit = {}
    var onChangeSide: () -> Unit = {}
    var onFullSize: () -> Unit = {}

    private val density = resources.displayMetrics.density
    private val painter = KeyboardPainter(density)
    private val icons = KeyIcons(context)
    private val target = Touch.MIN_TARGET * density
    private val gap = Spacing.S * density
    private val rect = RectF()
    internal var paints: PaintSet? = null
        private set
    private var pressed: Button? = null
    private val accessibility = TargetAccessibility(this) { targets() }

    var theme: LinoTheme? = null
        set(value) {
            if (field == value) return
            field = value
            paints = value?.let { PaintSet(it, density, resources.configuration.fontScale) }
            value?.let(icons::tint)
            invalidate()
        }

    /** The edge the keyboard is docked to: the first button points to the other one. */
    var dock: DockSide = DockSide.RIGHT
        set(value) {
            if (field == value) return
            field = value
            pressed = null
            invalidate()
            accessibility.contentChanged()
        }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = accessibility.contentChanged()

    /** Where [button] goes, into [out]: both centered in the strip. */
    internal fun bounds(button: Button, out: RectF = RectF()): RectF {
        val left = (width - target) / 2
        val top = (height - target * 2 - gap) / 2 + button.ordinal * (target + gap)
        out.set(left, top, left + target, top + target)
        return out
    }

    internal fun icon(button: Button): Icon = when (button) {
        Button.CHANGE_SIDE -> if (dock == DockSide.RIGHT) Icon.MOVE_LEFT else Icon.MOVE_RIGHT
        Button.FULL_SIZE -> Icon.FULL_SIZE
    }

    private fun label(button: Button): String = resources.getString(
        when (button) {
            Button.CHANGE_SIDE -> if (dock == DockSide.RIGHT) R.string.ONE_HANDED_MOVE_LEFT else R.string.ONE_HANDED_MOVE_RIGHT
            Button.FULL_SIZE -> R.string.ONE_HANDED_FULL_SIZE
        }
    )

    private fun targets(): List<A11yTarget> =
        if (width == 0) emptyList() else Button.entries.map { A11yTarget(it, bounds(it), label(it)) { perform(it) } }

    private fun perform(button: Button) = when (button) {
        Button.CHANGE_SIDE -> onChangeSide()
        Button.FULL_SIZE -> onFullSize()
    }

    private fun buttonAt(x: Float, y: Float): Button? = Button.entries.firstOrNull { bounds(it, rect).contains(x, y) }

    override fun onDraw(canvas: Canvas) {
        val p = paints ?: return
        // By index: an iterator is an object per frame.
        for (i in Button.entries.indices) {
            val button = Button.entries[i]
            painter.sideButton(canvas, bounds(button, rect), icons[icon(button)], button == pressed, p)
        }
    }

    // Buttons are virtual accessibility nodes (TargetAccessibility); taps are not view clicks.
    @Suppress("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                pressed = buttonAt(event.x, event.y) ?: return false
                onPress()
            }

            MotionEvent.ACTION_UP -> {
                val hit = pressed.takeIf { it != null && it == buttonAt(event.x, event.y) }
                pressed = null
                hit?.let(::perform)
            }

            MotionEvent.ACTION_CANCEL -> pressed = null
        }
        invalidate()
        return true
    }

    override fun getAccessibilityNodeProvider(): AccessibilityNodeProvider = accessibility

    override fun dispatchHoverEvent(event: MotionEvent): Boolean = accessibility.onHover(event) || super.dispatchHoverEvent(event)
}
