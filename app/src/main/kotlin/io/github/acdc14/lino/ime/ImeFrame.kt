package io.github.acdc14.lino.ime

import android.content.Context
import android.graphics.Canvas
import android.graphics.Picture
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.core.graphics.withTranslation
import androidx.core.view.isVisible
import io.github.acdc14.lino.clipboard.ClipboardPanelView
import io.github.acdc14.lino.emoji.EmojiPanelView
import io.github.acdc14.lino.emoji.EmojiSearchBar
import io.github.acdc14.lino.suggest.SuggestionStripView
import io.github.acdc14.lino.theme.DockSide
import io.github.acdc14.lino.theme.LinoTheme
import io.github.acdc14.lino.theme.Motion
import io.github.acdc14.lino.theme.OneHanded
import io.github.acdc14.lino.theme.SideInsets
import io.github.acdc14.lino.theme.SideMargin

/**
 * The input view: the keyboard, with the emoji or clipboard panel in the keys' place at their height, or the
 * search bar right above the keys, where the strip and the number row go (emoji/R2, R3); the emoji panel takes the
 * strip's place too, for its tabs (emoji/R10). The suggestion strip sits right above the keys
 * wherever the field allows suggestions, blank when it has nothing to offer, so the height never
 * changes while typing (suggestions/R11); the top row's press popups draw over it.
 * [contentTop] is where touches start: above it, taps reach the app (typing/R8).
 */
class ImeFrame(context: Context) : ViewGroup(context) {
    enum class Mode { LETTERS, PANEL, SEARCH, CLIPBOARD }

    val keyboard = KeyboardView(context)
    val panel = EmojiPanelView(context)
    val clipboard = ClipboardPanelView(context)
    val search = EmojiSearchBar(context)
    val strip = SuggestionStripView(context)
    val sideStrip = SideStripView(context)

    private val swap = SwapFade(context)

    /** The system's animation scale, read on each show (theme/R7). */
    internal var motion: Motion
        get() = keyboard.motion
        set(value) {
            keyboard.motion = value
        }

    init {
        // Under the keyboard: popups cover the strip and the search; touches above the keys fall through to them.
        addView(strip)
        addView(search)
        addView(keyboard)
        addView(panel)
        addView(clipboard)
        addView(swap)
        // Over them all, but it only takes touches on its buttons (typing/R19).
        addView(sideStrip)
        sideStrip.visibility = GONE
        keyboard.onAbove = ::touchAbove
        // Under a panel the keys may change: nobody sees them.
        keyboard.onPlaced = { if (keyboard.isVisible) swap.end() }
        apply(Mode.LETTERS)
    }

    var mode: Mode = Mode.LETTERS
        set(value) {
            if (field == value) return
            val fades = swapsPanel(field, value) && motion.panelSwap > 0L && width > 0
            field = value
            val words = leavingStrip
            // One motion at a time.
            endFades()
            val shown = if (fades) listOf(strip, keyboard, panel, clipboard).filter { it.isVisible } else emptyList()
            apply(value)
            if (fades) {
                swap.leave(width, height, motion.panelSwap) { canvas ->
                    for (view in shown) {
                        when {
                            view === strip && words != null -> canvas.drawPicture(words)
                            !view.isVisible -> drawAt(canvas, view)
                        }
                    }
                }
            }
            requestLayout()
        }

    /** From the letters to a panel or back: the search stays instant. */
    private fun swapsPanel(from: Mode, to: Mode) = (from == Mode.LETTERS && isPanel(to)) || (to == Mode.LETTERS && isPanel(from))

    private fun isPanel(mode: Mode) = mode == Mode.PANEL || mode == Mode.CLIPBOARD

    private fun drawAt(canvas: Canvas, view: View) = canvas.withTranslation(view.left.toFloat(), view.top.toFloat()) { view.draw(this) }

    /** The strip as it was before the word ended, until the swap that follows. */
    private var leavingStrip: Picture? = null

    /** Opening a panel ends the word, which empties the strip: what fades out is the strip as it is now (theme/R7). */
    fun keepStrip() {
        if (mode != Mode.LETTERS || motion.panelSwap <= 0L || width == 0 || !strip.isVisible) return
        leavingStrip = Picture().also {
            drawAt(it.beginRecording(width, height), strip)
            it.endRecording()
        }
    }

    /** Whether a panel swap is fading. */
    internal val swapping: Boolean get() = swap.running

    /** Whatever is leaving is gone, and nothing of it is kept: the next frame shows the final state (theme/R7). */
    fun endFades() {
        leavingStrip = null
        swap.end()
        keyboard.endPopupExit()
    }

    /** The field allows suggestions: the strip shows, except in the emoji panel and while searching emoji. */
    var suggestions: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            endFades()
            apply(mode)
            requestLayout()
        }

    /** The edge one-handed mode docks to, or null when off; a window too narrow for it keeps the full width (typing/R19). */
    var dock: DockSide? = null
        set(value) {
            if (field == value) return
            field = value
            endFades()
            sideStrip.visibility = if (value == null) GONE else VISIBLE
            value?.let { sideStrip.dock = it }
            requestLayout()
        }

    /** Whether the window, once measured, is wide enough for one-handed mode. */
    val fitsOneHanded: Boolean get() = OneHanded.fits(measuredWidth.toFloat(), resources.displayMetrics.density)

    /** The side margins chosen in settings; each view gets them in px, capped for the width (typing/R17). */
    var sideMargin: SideMargin = SideMargin.NONE
        set(value) {
            if (field == value) return
            field = value
            endFades()
            requestLayout()
        }

    var theme: LinoTheme?
        get() = keyboard.theme
        set(value) {
            if (value != shownTheme) endFades()
            shownTheme = value
            keyboard.theme = value
            panel.theme = value
            clipboard.theme = value
            search.theme = value
            strip.theme = value
            sideStrip.theme = value
        }

    /** The service gives a new theme to the keyboard first: what the rest of the frame shows. */
    private var shownTheme: LinoTheme? = null

    private fun apply(mode: Mode) {
        keyboard.visibility = if (mode == Mode.PANEL || mode == Mode.CLIPBOARD) INVISIBLE else VISIBLE
        clipboard.visibility = if (mode == Mode.CLIPBOARD) VISIBLE else GONE
        panel.visibility = if (mode == Mode.PANEL) VISIBLE else GONE
        search.visibility = if (mode == Mode.SEARCH) VISIBLE else GONE
        strip.visibility = if (suggestions && (mode == Mode.LETTERS || mode == Mode.CLIPBOARD)) VISIBLE else GONE
    }

    /** What shows right above the keys and takes the finger that went down there with another one on the keys. */
    private var touchedAbove: View? = null

    /** The gesture's first finger, while it is down above the keys: what shows there has it already, and takes one at a time. */
    private var firstAbove = NONE

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        val id = event.getPointerId(event.actionIndex)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                endFades()
                val above = event.y < keysTop && keyboard.insets.contains(event.x, width.toFloat())
                firstAbove = if (above) id else NONE
            }

            MotionEvent.ACTION_POINTER_DOWN -> endFades()

            MotionEvent.ACTION_POINTER_UP -> if (id == firstAbove) firstAbove = NONE
        }
        return super.dispatchTouchEvent(event)
    }

    /** The keyboard covers the strip and the search, and gets every finger after its first one: those above the keys go on to them. */
    private fun touchAbove(event: MotionEvent) {
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            touchedAbove = if (firstAbove == NONE) listOf(search, strip).firstOrNull { it.isVisible } else null
        }
        val target = touchedAbove ?: return
        // A held key may have opened a panel: what was there takes no lift.
        if (!target.isVisible) event.action = MotionEvent.ACTION_CANCEL
        if (event.actionMasked == MotionEvent.ACTION_CANCEL || event.actionMasked == MotionEvent.ACTION_UP) touchedAbove = null
        event.offsetLocation((keyboard.left - target.left).toFloat(), (keyboard.top - target.top).toFloat())
        target.dispatchTouchEvent(event)
    }

    /** The strip's row, which the emoji panel's tabs take while it is open; none in fields without suggestions. */
    private val stripHeight: Int get() = if (suggestions) strip.measuredHeight else 0

    /** The top of the touchable area, in px from this view's top. */
    var contentTop = 0
        private set

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val insets = SideInsets.of(width.toFloat(), resources.displayMetrics.density, sideMargin, dock)
        keyboard.insets = insets
        panel.insets = insets
        clipboard.insets = insets
        search.insets = insets
        strip.insets = insets
        val exactWidth = MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY)
        keyboard.measure(exactWidth, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
        val popups = keyboard.keyboardTop
        val keys = keyboard.measuredHeight - popups
        strip.measure(exactWidth, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
        panel.bottomInset = keyboard.navigationInset
        panel.tabsInStrip = suggestions
        panel.measure(exactWidth, MeasureSpec.makeMeasureSpec(stripHeight + keys, MeasureSpec.EXACTLY))
        clipboard.bottomInset = keyboard.navigationInset
        clipboard.measure(exactWidth, MeasureSpec.makeMeasureSpec(keys, MeasureSpec.EXACTLY))
        search.measure(exactWidth, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
        val above = if (mode == Mode.SEARCH) maxOf(popups, search.measuredHeight) else maxOf(popups, stripHeight)
        setMeasuredDimension(width, above + keys)
        swap.measure(exactWidth, MeasureSpec.makeMeasureSpec(measuredHeight, MeasureSpec.EXACTLY))
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = endFades()

    override fun onDetachedFromWindow() {
        endFades()
        super.onDetachedFromWindow()
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val width = r - l
        val height = b - t
        val keysTop = height - (keyboard.measuredHeight - keyboard.keyboardTop)
        keyboard.layout(0, keysTop - keyboard.keyboardTop, width, height)
        panel.layout(0, keysTop - stripHeight, width, height)
        clipboard.layout(0, keysTop, width, height)
        search.layout(0, keysTop - search.measuredHeight, width, keysTop)
        strip.layout(0, if (strip.isVisible) keysTop - stripHeight else keysTop, width, keysTop)
        swap.layout(0, 0, width, height)
        layOutSideStrip(width, keysTop, height - keyboard.navigationInset)
        contentTop = when (mode) {
            Mode.LETTERS, Mode.PANEL, Mode.CLIPBOARD -> keysTop - stripHeight
            Mode.SEARCH -> keysTop - search.measuredHeight
        }
    }

    /** Beside the docked keys, at their height; no room at all while the width is full. */
    private fun layOutSideStrip(width: Int, top: Int, bottom: Int) {
        val insets = keyboard.insets
        when (dock.takeIf { OneHanded.fits(width.toFloat(), resources.displayMetrics.density) }) {
            DockSide.LEFT -> sideStrip.layout((width - insets.right).toInt(), top, width, bottom)
            DockSide.RIGHT -> sideStrip.layout(0, top, insets.left.toInt(), bottom)
            null -> sideStrip.layout(0, 0, 0, 0)
        }
    }

    /** Where the keys start, in px from this view's top. */
    val keysTop: Int get() = keyboard.top + keyboard.keyboardTop

    override fun shouldDelayChildPressedState() = false

    private companion object {
        const val NONE = -1
    }
}
