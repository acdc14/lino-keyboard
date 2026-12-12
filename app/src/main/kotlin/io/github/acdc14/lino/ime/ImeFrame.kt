package io.github.acdc14.lino.ime

import android.content.Context
import android.view.ViewGroup
import io.github.acdc14.lino.emoji.EmojiPanelView
import io.github.acdc14.lino.emoji.EmojiSearchBar
import io.github.acdc14.lino.theme.LinoTheme

/**
 * The input view: the keyboard, with the emoji panel in the keys' place at their height, or the
 * search bar right above the keys (emoji/R2, R3). [contentTop] is where touches start: above it,
 * taps reach the app (typing/R8).
 */
class ImeFrame(context: Context) : ViewGroup(context) {
    enum class Mode { LETTERS, PANEL, SEARCH }

    val keyboard = KeyboardView(context)
    val panel = EmojiPanelView(context)
    val search = EmojiSearchBar(context)

    init {
        addView(keyboard)
        addView(panel)
        // Over the keyboard's popup strip.
        addView(search)
        apply(Mode.LETTERS)
    }

    var mode: Mode = Mode.LETTERS
        set(value) {
            if (field == value) return
            field = value
            apply(value)
            requestLayout()
        }

    var theme: LinoTheme?
        get() = keyboard.theme
        set(value) {
            keyboard.theme = value
            panel.theme = value
            search.theme = value
        }

    private fun apply(mode: Mode) {
        keyboard.visibility = if (mode == Mode.PANEL) INVISIBLE else VISIBLE
        panel.visibility = if (mode == Mode.PANEL) VISIBLE else GONE
        search.visibility = if (mode == Mode.SEARCH) VISIBLE else GONE
    }

    /** The top of the touchable area, in px from this view's top. */
    var contentTop = 0
        private set

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val exactWidth = MeasureSpec.makeMeasureSpec(width, MeasureSpec.EXACTLY)
        keyboard.measure(exactWidth, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
        val strip = keyboard.keyboardTop
        val keys = keyboard.measuredHeight - strip
        panel.bottomInset = keyboard.navigationInset
        panel.measure(exactWidth, MeasureSpec.makeMeasureSpec(keys, MeasureSpec.EXACTLY))
        search.measure(exactWidth, MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED))
        val above = if (mode == Mode.SEARCH) maxOf(strip, search.measuredHeight) else strip
        setMeasuredDimension(width, above + keys)
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val width = r - l
        val height = b - t
        val keysTop = height - (keyboard.measuredHeight - keyboard.keyboardTop)
        keyboard.layout(0, keysTop - keyboard.keyboardTop, width, height)
        panel.layout(0, keysTop, width, height)
        search.layout(0, keysTop - search.measuredHeight, width, keysTop)
        contentTop = when (mode) {
            Mode.LETTERS, Mode.PANEL -> keysTop
            Mode.SEARCH -> keysTop - search.measuredHeight
        }
    }

    /** Where the keys start, in px from this view's top. */
    val keysTop: Int get() = keyboard.top + keyboard.keyboardTop

    override fun shouldDelayChildPressedState() = false
}
