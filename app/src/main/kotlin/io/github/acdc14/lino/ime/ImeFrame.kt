package io.github.acdc14.lino.ime

import android.content.Context
import android.view.ViewGroup
import androidx.core.view.isVisible
import io.github.acdc14.lino.emoji.EmojiPanelView
import io.github.acdc14.lino.emoji.EmojiSearchBar
import io.github.acdc14.lino.suggest.SuggestionStripView
import io.github.acdc14.lino.theme.LinoTheme
import io.github.acdc14.lino.theme.SideMargin

/**
 * The input view: the keyboard, with the emoji panel in the keys' place at their height, or the
 * search bar right above the keys, where the strip and the number row go (emoji/R2, R3). The suggestion strip sits right above the keys
 * wherever the field allows suggestions, blank when it has nothing to offer, so the height never
 * changes while typing (suggestions/R11); the top row's press popups draw over it.
 * [contentTop] is where touches start: above it, taps reach the app (typing/R8).
 */
class ImeFrame(context: Context) : ViewGroup(context) {
    enum class Mode { LETTERS, PANEL, SEARCH }

    val keyboard = KeyboardView(context)
    val panel = EmojiPanelView(context)
    val search = EmojiSearchBar(context)
    val strip = SuggestionStripView(context)

    init {
        // Under the keyboard: popups cover the strip and the search; touches above the keys fall through to them.
        addView(strip)
        addView(search)
        addView(keyboard)
        addView(panel)
        apply(Mode.LETTERS)
    }

    var mode: Mode = Mode.LETTERS
        set(value) {
            if (field == value) return
            field = value
            apply(value)
            requestLayout()
        }

    /** The field allows suggestions: the strip shows, except while searching emoji. */
    var suggestions: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            apply(mode)
            requestLayout()
        }

    /** The side margins chosen in settings; each view gets them in px, capped for the width (typing/R17). */
    var sideMargin: SideMargin = SideMargin.NONE
        set(value) {
            if (field == value) return
            field = value
            requestLayout()
        }

    var theme: LinoTheme?
        get() = keyboard.theme
        set(value) {
            keyboard.theme = value
            panel.theme = value
            search.theme = value
            strip.theme = value
        }

    private fun apply(mode: Mode) {
        keyboard.visibility = if (mode == Mode.PANEL) INVISIBLE else VISIBLE
        panel.visibility = if (mode == Mode.PANEL) VISIBLE else GONE
        search.visibility = if (mode == Mode.SEARCH) VISIBLE else GONE
        strip.visibility = if (suggestions && mode != Mode.SEARCH) VISIBLE else GONE
    }

    private val stripHeight: Int get() = if (strip.isVisible) strip.measuredHeight else 0

    /** The top of the touchable area, in px from this view's top. */
    var contentTop = 0
        private set

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val margin = sideMargin.px(width.toFloat(), resources.displayMetrics.density)
        keyboard.sideMargin = margin
        panel.sideMargin = margin
        search.sideMargin = margin
        strip.sideMargin = margin
        val exactWidth = MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY)
        keyboard.measure(exactWidth, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
        val popups = keyboard.keyboardTop
        val keys = keyboard.measuredHeight - popups
        panel.bottomInset = keyboard.navigationInset
        panel.measure(exactWidth, MeasureSpec.makeMeasureSpec(keys, MeasureSpec.EXACTLY))
        search.measure(exactWidth, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
        strip.measure(exactWidth, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
        val above = if (mode == Mode.SEARCH) maxOf(popups, search.measuredHeight) else maxOf(popups, stripHeight)
        setMeasuredDimension(width, above + keys)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val width = r - l
        val height = b - t
        val keysTop = height - (keyboard.measuredHeight - keyboard.keyboardTop)
        keyboard.layout(0, keysTop - keyboard.keyboardTop, width, height)
        panel.layout(0, keysTop, width, height)
        search.layout(0, keysTop - search.measuredHeight, width, keysTop)
        strip.layout(0, keysTop - stripHeight, width, keysTop)
        contentTop = when (mode) {
            Mode.LETTERS, Mode.PANEL -> keysTop - stripHeight
            Mode.SEARCH -> keysTop - search.measuredHeight
        }
    }

    /** Where the keys start, in px from this view's top. */
    val keysTop: Int get() = keyboard.top + keyboard.keyboardTop

    override fun shouldDelayChildPressedState() = false
}
