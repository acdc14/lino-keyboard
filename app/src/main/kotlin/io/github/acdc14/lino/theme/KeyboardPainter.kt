package io.github.acdc14.lino.theme

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.drawable.Drawable
import kotlin.math.ceil
import kotlin.math.floor

enum class KeyKind { CHARACTER, FUNCTION, ACTION }

/** Shift states draw three different icons of the set, so they differ by shape, not color alone (theme/R6). */
enum class ShiftState { OFF, ON, CAPS_LOCK }

enum class SuggestionState { NORMAL, PRESSED, HIGHLIGHTED }

/** Enter key glyphs, one per editor action (typing/R7). */
enum class EnterIcon { RETURN, GO, SEARCH, SEND, NEXT, PREVIOUS, DONE }

/**
 * Draws the keyboard components (docs/design-system.md, Components) from a [PaintSet].
 * Scratch geometry is preallocated: nothing is allocated while drawing.
 */
class KeyboardPainter(private val density: Float) {
    private val rect = RectF()
    private val keyRadius = Radius.KEY * density
    private val iconSize = IconSize.KEY * density
    private val iconRect = Rect()
    private val popupRadius = Radius.POPUP * density
    private val edge = KeyGeometry.EDGE * density
    private val shadowOffset = Elevation.POPUP * density / 2
    private val indicatorHeight = INDICATOR_DP * density
    private val inset = Spacing.XS * density

    /** The keyboard background: the [weave], or the plain color of [p] without it (theme/R8). */
    fun background(canvas: Canvas, bounds: RectF, weave: Weave?, p: PaintSet) {
        if (weave != null) weave.draw(canvas, bounds) else canvas.drawRect(bounds, p.keyboardBackground)
    }

    fun keyPlate(canvas: Canvas, bounds: RectF, kind: KeyKind, pressed: Boolean, p: PaintSet) {
        val fill =
            when (kind) {
                KeyKind.CHARACTER -> if (pressed) p.keyPressed else p.key
                KeyKind.FUNCTION -> if (pressed) p.functionKeyPressed else p.functionKey
                KeyKind.ACTION -> if (pressed) p.accentPressed else p.accent
            }
        // Matte plate with a soft bottom edge: the edge band peeks out below the plate.
        canvas.drawRoundRect(bounds, keyRadius, keyRadius, p.keyEdge)
        rect.set(bounds.left, bounds.top, bounds.right, bounds.bottom - edge)
        canvas.drawRoundRect(rect, keyRadius, keyRadius, fill)
    }

    /** The number row's band (theme/R9): flat, full width, no weave. */
    fun numberRowBand(canvas: Canvas, bounds: RectF, p: PaintSet) = canvas.drawRect(bounds, p.numberRow)

    /** A number row digit has no plate; pressed shows a rounded fill over the plate area (theme/R9). */
    fun numberRowDigit(canvas: Canvas, plate: RectF, pressed: Boolean, p: PaintSet) {
        if (pressed) canvas.drawRoundRect(plate, keyRadius, keyRadius, p.numberRowPressed)
    }

    fun label(canvas: Canvas, bounds: RectF, text: String, paint: Paint) {
        val y = bounds.centerY() - (paint.ascent() + paint.descent()) / 2
        canvas.drawText(text, bounds.centerX(), y, paint)
    }

    /**
     * Draws [icon] centered on [bounds] at the key icon size, smaller only if the plate is
     * (theme/R11). The drawable is already tinted (KeyIcons).
     */
    fun icon(canvas: Canvas, bounds: RectF, icon: Drawable) {
        iconBounds(bounds, iconRect)
        icon.bounds = iconRect
        icon.draw(canvas)
    }

    /** Where an icon goes on [plate]: centered, the key icon size or the plate's, whichever is smaller. */
    fun iconBounds(plate: RectF, out: Rect) {
        val half = minOf(iconSize, plate.width(), plate.height()) / 2
        // Rounded inward, so the icon never crosses the plate's edge.
        out.set(
            ceil(plate.centerX() - half).toInt(),
            ceil(plate.centerY() - half).toInt(),
            floor(plate.centerX() + half).toInt(),
            floor(plate.centerY() + half).toInt()
        )
    }

    /** How far a press popup rises above a key plate of [plateHeight]: the room the top row needs. */
    fun pressPopupRise(plateHeight: Float) = plateHeight * POPUP_RISE + shadowOffset

    /** Where the press popup of [key] goes: centered on it, shifted to keep an XS margin from the edges. */
    fun pressPopupBounds(plate: RectF, hit: RectF, width: Float, out: RectF) {
        // Clamped at the key's hit edges (mid-gap) and the screen inset, never shifted toward a neighbour (typing/R8).
        val half = plate.width() * POPUP_WIDTH / 2
        val left = maxOf(plate.centerX() - half, hit.left, inset)
        val right = minOf(plate.centerX() + half, hit.right, width - inset)
        out.set(left, plate.top - plate.height() * POPUP_RISE, right, plate.bottom - edge)
    }

    /** Press popup above [plate], shown in the same frame as the touch (no enter animation). */
    fun pressPopup(canvas: Canvas, plate: RectF, hit: RectF, text: String, p: PaintSet) {
        pressPopupBounds(plate, hit, canvas.width.toFloat(), rect)
        popupSurface(canvas, rect, p)
        rect.bottom = plate.top
        label(canvas, rect, text, p.popupLabel)
    }

    /**
     * Long-press alternatives: [bounds] is the popup, [cell] gives each item's rect; [selected]
     * is highlighted with the accent (-1: none). An item with an [icon] (a shortcut, editing/R6) draws it instead of its label.
     */
    fun longPressPopup(
        canvas: Canvas,
        bounds: RectF,
        items: List<String>,
        selected: Int,
        cell: (Int) -> RectF,
        p: PaintSet,
        icon: (Int, Boolean) -> Drawable? = NO_ICON
    ) {
        rect.set(bounds)
        popupSurface(canvas, rect, p)
        for (i in items.indices) {
            val r = cell(i)
            val chosen = i == selected
            if (chosen) {
                rect.set(r.left + inset / 2, r.top + inset / 2, r.right - inset / 2, r.bottom - inset / 2)
                canvas.drawRoundRect(rect, keyRadius, keyRadius, p.accent)
            }
            val drawable = icon(i, chosen)
            when {
                drawable != null -> icon(canvas, r, drawable)
                chosen -> label(canvas, r, items[i], p.popupItemSelectedLabel)
                else -> label(canvas, r, items[i], p.popupItemLabel)
            }
        }
    }

    /** The fill under a pressed row or button that has no plate. */
    fun pressedFill(canvas: Canvas, bounds: RectF, p: PaintSet) = buttonFill(canvas, bounds, p.keyPressed)

    /** A fill of another color for a button that has no plate. */
    fun buttonFill(canvas: Canvas, bounds: RectF, fill: Paint) = canvas.drawRoundRect(bounds, keyRadius, keyRadius, fill)

    /** A button beside the docked keys (typing/R19) or in a clipboard row (clipboard/R3): its icon on the keyboard background, a fill while [pressed]. */
    fun sideButton(canvas: Canvas, bounds: RectF, icon: Drawable, pressed: Boolean, p: PaintSet) {
        if (pressed) pressedFill(canvas, bounds, p)
        icon(canvas, bounds, icon)
    }

    fun suggestion(canvas: Canvas, bounds: RectF, text: String, state: SuggestionState, p: PaintSet) {
        if (state == SuggestionState.PRESSED) {
            rect.set(bounds.left + inset, bounds.top + inset, bounds.right - inset, bounds.bottom - inset)
            canvas.drawRoundRect(rect, keyRadius, keyRadius, p.keyPressed)
        }
        val paint = if (state == SuggestionState.HIGHLIGHTED) p.stripTextHighlighted else p.stripText
        label(canvas, bounds, text, paint)
        if (state == SuggestionState.HIGHLIGHTED) indicator(canvas, bounds, p)
    }

    fun stripDivider(canvas: Canvas, x: Float, bounds: RectF, p: PaintSet) {
        val h = bounds.height() * DIVIDER_FRACTION
        canvas.drawRect(x, bounds.centerY() - h / 2, x + density, bounds.centerY() + h / 2, p.stripDivider)
    }

    fun emojiCell(canvas: Canvas, bounds: RectF, emoji: String, pressed: Boolean, p: PaintSet) {
        if (pressed) canvas.drawRoundRect(bounds, keyRadius, keyRadius, p.keyPressed)
        label(canvas, bounds, emoji, p.emojiGlyph)
    }

    /** A category tab; [paint] draws its icon, by default at the size of a tab as tall as a target ([tabPaint]). */
    fun panelTab(
        canvas: Canvas,
        bounds: RectF,
        icon: String,
        selected: Boolean,
        p: PaintSet,
        paint: Paint = if (selected) p.keyLabel else p.tabUnselected
    ) {
        label(canvas, bounds, icon, paint)
        if (selected) indicator(canvas, bounds, p)
    }

    /** [paint], or a smaller one if any of [icons] would be cut in a tab [height] px tall or reach its underline (emoji/R10). */
    fun tabPaint(paint: Paint, icons: Collection<String>, height: Float): Paint {
        val above = height / 2
        // A line's height of air over the underline.
        val below = height / 2 - indicatorHeight * 3
        val baseline = -(paint.ascent() + paint.descent()) / 2
        var scale = 1f
        for (icon in icons) {
            paint.getTextBounds(icon, 0, icon.length, iconRect)
            val top = -(baseline + iconRect.top)
            val bottom = baseline + iconRect.bottom
            if (top > above) scale = minOf(scale, above / top)
            if (bottom > below) scale = minOf(scale, below / bottom)
        }
        return if (scale == 1f) paint else Paint(paint).apply { textSize *= scale }
    }

    private fun indicator(canvas: Canvas, bounds: RectF, p: PaintSet) {
        val w = bounds.width() * INDICATOR_WIDTH
        rect.set(bounds.centerX() - w / 2, bounds.bottom - indicatorHeight * 2, bounds.centerX() + w / 2, bounds.bottom - indicatorHeight)
        canvas.drawRoundRect(rect, indicatorHeight, indicatorHeight, p.indicator)
    }

    private fun popupSurface(canvas: Canvas, bounds: RectF, p: PaintSet) {
        bounds.offset(0f, shadowOffset)
        canvas.drawRoundRect(bounds, popupRadius, popupRadius, p.popupShadow)
        bounds.offset(0f, -shadowOffset)
        canvas.drawRoundRect(bounds, popupRadius, popupRadius, p.popupSurface)
        p.popupOutline?.let { outline ->
            val half = outline.strokeWidth / 2
            bounds.inset(half, half)
            canvas.drawRoundRect(bounds, popupRadius, popupRadius, outline)
            bounds.inset(-half, -half)
        }
    }

    private companion object {
        const val POPUP_WIDTH = 1.25f
        const val POPUP_RISE = 1.15f
        const val INDICATOR_DP = 2f
        const val INDICATOR_WIDTH = 0.4f
        const val DIVIDER_FRACTION = 0.5f
        val NO_ICON: (Int, Boolean) -> Drawable? = { _, _ -> null }
    }
}
