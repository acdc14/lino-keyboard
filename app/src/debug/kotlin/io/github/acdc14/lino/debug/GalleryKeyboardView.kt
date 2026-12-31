package io.github.acdc14.lino.debug

import android.content.Context
import android.graphics.Canvas
import android.graphics.RectF
import android.view.View
import io.github.acdc14.lino.ime.KeyHints
import io.github.acdc14.lino.ime.LongPressPopup
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.PlacedKey
import io.github.acdc14.lino.theme.EnterIcon
import io.github.acdc14.lino.theme.Icon
import io.github.acdc14.lino.theme.Icons
import io.github.acdc14.lino.theme.KeyGeometry
import io.github.acdc14.lino.theme.KeyIcons
import io.github.acdc14.lino.theme.KeyKind
import io.github.acdc14.lino.theme.KeyboardPainter
import io.github.acdc14.lino.theme.LinoTheme
import io.github.acdc14.lino.theme.PaintSet
import io.github.acdc14.lino.theme.RowPitch
import io.github.acdc14.lino.theme.ShiftState
import io.github.acdc14.lino.theme.SuggestionState
import io.github.acdc14.lino.theme.Weave

/** Debug only: every keyboard component and state, drawn with the theme's Canvas renderer. */
class GalleryKeyboardView(context: Context) : View(context) {
    var theme: LinoTheme? = null
        set(value) {
            if (field == value) return
            field = value
            paints = value?.let { PaintSet(it, density, resources.configuration.fontScale) }
            weave = value?.takeIf { it.hasWeave }?.let { Weave(it, density) }
            value?.let(icons::tint)
            invalidate()
        }

    private val density = resources.displayMetrics.density
    private var paints: PaintSet? = null
    private var weave: Weave? = null
    private val painter = KeyboardPainter(density)
    private val icons = KeyIcons(context)
    private val r = RectF()
    private val anchor = RectF()
    private val anchorHit = RectF()
    private val bounds = RectF()
    private val pitch = RowPitch.NORMAL.pitchDp * density
    private val plate = RowPitch.NORMAL.plateDp * density
    private val gap = (RowPitch.NORMAL.pitchDp - RowPitch.NORMAL.plateDp) * density
    private val popupSpace = pitch * POPUP_ROWS
    private val stripH = STRIP_DP * density
    private val keyHints = KeyHints(density)
    private val longPress = LongPressPopup(density, 0f)
    private val cellOf: (Int) -> RectF = longPress::cell

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val h = popupSpace + pitch + popupSpace + pitch + pitch + pitch + stripH + pitch + pitch * 2 + gap
        setMeasuredDimension(MeasureSpec.getSize(widthMeasureSpec), h.toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val p = paints ?: return
        bounds.set(0f, 0f, width.toFloat(), height.toFloat())
        painter.background(canvas, bounds, weave, p)
        val keyW = (width - gap) / KEYS_PER_ROW

        fun key(i: Int, top: Float) = r.set(gap / 2 + i * keyW + gap / 2, top, gap / 2 + (i + 1) * keyW - gap / 2, top + plate)

        // Row 1: plates and the press popup.
        var top = popupSpace
        key(0, top)
        painter.keyPlate(canvas, r, KeyKind.CHARACTER, false, p)
        painter.label(canvas, r, "q", p.keyLabel)
        key(2, top)
        painter.keyPlate(canvas, r, KeyKind.FUNCTION, false, p)
        painter.icon(canvas, r, icons[Icons.shift(ShiftState.OFF)])
        key(3, top)
        painter.keyPlate(canvas, r, KeyKind.FUNCTION, false, p)
        painter.icon(canvas, r, icons[Icons.shift(ShiftState.ON)])
        key(4, top)
        painter.keyPlate(canvas, r, KeyKind.FUNCTION, false, p)
        painter.icon(canvas, r, icons[Icons.shift(ShiftState.CAPS_LOCK)])
        key(5, top)
        painter.keyPlate(canvas, r, KeyKind.FUNCTION, true, p)
        painter.icon(canvas, r, icons[Icon.DELETE])
        key(6, top)
        painter.keyPlate(canvas, r, KeyKind.ACTION, false, p)
        painter.icon(canvas, r, icons[Icons.enter(EnterIcon.RETURN)])
        key(7, top)
        painter.keyPlate(canvas, r, KeyKind.ACTION, true, p)
        painter.icon(canvas, r, icons[Icons.enter(EnterIcon.RETURN)])
        key(1, top)
        painter.keyPlate(canvas, r, KeyKind.CHARACTER, true, p)
        painter.label(canvas, r, "q", p.keyLabel)
        anchor.set(r)
        anchorHit.set(r)
        anchorHit.inset(-KeyGeometry.GAP * density / 2, 0f)
        painter.pressPopup(canvas, anchor, anchorHit, "Q", p)

        // Row 2: long-press popup with a selected item.
        top += pitch + popupSpace
        key(0, top)
        painter.keyPlate(canvas, r, KeyKind.CHARACTER, false, p)
        painter.label(canvas, r, "a", p.keyLabel)
        key(1, top)
        painter.keyPlate(canvas, r, KeyKind.CHARACTER, true, p)
        painter.label(canvas, r, "e", p.keyLabel)
        anchor.set(r)
        longPress.open(1, ACCENTS, anchor, anchor, width.toFloat())
        longPress.move(anchor.centerX() + anchor.width(), anchor.top - 1f)
        painter.longPressPopup(canvas, longPress.bounds, longPress.items, longPress.selected, cellOf, p)

        // Row 3: every Enter action icon.
        top += pitch
        EnterIcon.entries.forEachIndexed { i, icon ->
            key(i, top)
            painter.keyPlate(canvas, r, KeyKind.ACTION, false, p)
            painter.icon(canvas, r, icons[Icons.enter(icon)])
        }

        // Row 4: the other function-key and panel icons.
        top += pitch
        listOf(Icon.GLOBE, Icon.EMOJI, Icon.EMOJI_SEARCH, Icon.DELETE).forEachIndexed { i, icon ->
            key(i, top)
            painter.keyPlate(canvas, r, KeyKind.FUNCTION, false, p)
            painter.icon(canvas, r, icons[icon])
        }

        // Suggestion strip.
        top += pitch
        val third = width / SUGGESTIONS.size.toFloat()
        SUGGESTIONS.forEachIndexed { i, (word, state) ->
            r.set(i * third, top, (i + 1) * third, top + stripH)
            painter.suggestion(canvas, r, word, state, p)
            if (i > 0) painter.stripDivider(canvas, i * third, r, p)
        }

        // Emoji cells and panel tabs.
        top += stripH
        key(0, top)
        painter.emojiCell(canvas, r, GRIN, false, p)
        key(1, top)
        painter.emojiCell(canvas, r, GRIN, true, p)
        key(3, top)
        painter.panelTab(canvas, r, CLOCK, true, p)
        key(4, top)
        painter.panelTab(canvas, r, GRIN, false, p)

        // Number row strip (band, digit normal and pressed) above a letter row.
        top += pitch
        bounds.set(0f, top - gap / 2, width.toFloat(), top + pitch - gap / 2)
        painter.numberRowBand(canvas, bounds, p)
        for (i in 0 until KEYS_PER_ROW) {
            key(i, top)
            painter.numberRowDigit(canvas, r, i == 1, p)
            painter.label(canvas, r, "${i + 1}", p.numberRowLabel)
        }
        top += pitch
        for (i in 0 until KEYS_PER_ROW) {
            key(i, top)
            painter.keyPlate(canvas, r, KeyKind.CHARACTER, false, p)
            painter.label(canvas, r, LETTERS[i], p.keyLabel)
        }
        hints(top, ::key, canvas, p)
    }

    /** The corner hints of the last letter row (editing/R9). */
    private fun hints(top: Float, key: (Int, Float) -> Unit, canvas: Canvas, p: PaintSet) {
        val keys =
            Array(KEYS_PER_ROW) {
                key(it, top)
                PlacedKey(Key(Key.Type.CHARACTER, LETTERS[it], LETTERS[it], LETTERS[it], 1f, emptyList(), null), RectF(r), RectF(r))
            }
        val sizes = FloatArray(KEYS_PER_ROW) { p.keyLabel.textSize }
        keyHints.fit(
            keys,
            Array(KEYS_PER_ROW) { KeyHints.Text(HINTS[it], HINTS[it]) },
            { KeyHints.Text(LETTERS[it], LETTERS[it]) },
            sizes,
            p
        ) { p.keyLabel }
        for (i in 0 until KEYS_PER_ROW) keyHints.draw(canvas, i, shifted = false, p)
    }

    private companion object {
        const val KEYS_PER_ROW = 8
        const val POPUP_ROWS = 1.3f
        const val STRIP_DP = 44f
        const val GRIN = "😀"
        const val CLOCK = "🕘"
        val ACCENTS = listOf("é", "è", "ê", "ë")
        val LETTERS = listOf("q", "w", "e", "r", "t", "y", "u", "i")
        val HINTS = listOf("1", "2", "é", "4", "5", "6", "ú", "…")
        val SUGGESTIONS =
            listOf(
                "hola" to SuggestionState.NORMAL,
                "Hola" to SuggestionState.PRESSED,
                "holas" to SuggestionState.HIGHLIGHTED
            )
    }
}
