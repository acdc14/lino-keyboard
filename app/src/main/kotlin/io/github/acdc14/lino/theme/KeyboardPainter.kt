package io.github.acdc14.lino.theme

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF

enum class KeyKind { CHARACTER, FUNCTION, ACTION }

/** Shift glyphs differ by shape, so shift on and caps lock never rely on color alone. */
enum class ShiftGlyph { OUTLINE, FILLED, FILLED_WITH_BAR }

enum class ShiftState(val glyph: ShiftGlyph) {
    OFF(ShiftGlyph.OUTLINE),
    ON(ShiftGlyph.FILLED),
    CAPS_LOCK(ShiftGlyph.FILLED_WITH_BAR)
}

enum class SuggestionState { NORMAL, PRESSED, HIGHLIGHTED }

/** Enter key glyphs, one per editor action (typing/R7). */
enum class EnterIcon { RETURN, GO, SEARCH, SEND, NEXT, PREVIOUS, DONE }

/**
 * Draws the keyboard components (docs/design-system.md, Components) from a [PaintSet].
 * Scratch geometry is preallocated: nothing is allocated while drawing.
 */
class KeyboardPainter(private val density: Float) {
    private val path = Path()
    private val rect = RectF()
    private val keyRadius = Radius.KEY * density
    private val popupRadius = Radius.POPUP * density
    private val edge = KeyGeometry.EDGE * density
    private val shadowOffset = Elevation.POPUP * density / 2
    private val indicatorHeight = INDICATOR_DP * density
    private val inset = Spacing.XS * density

    fun background(canvas: Canvas, bounds: RectF, weave: Weave) = weave.draw(canvas, bounds)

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

    fun shift(canvas: Canvas, bounds: RectF, state: ShiftState, p: PaintSet) {
        val s = minOf(bounds.width(), bounds.height()) * ICON_FRACTION
        val cx = bounds.centerX()
        val top = bounds.centerY() - s / 2
        path.reset()
        path.moveTo(cx, top)
        path.lineTo(cx + s / 2, top + s * ARROW_HEAD)
        path.lineTo(cx + s / 4, top + s * ARROW_HEAD)
        path.lineTo(cx + s / 4, top + s * ARROW_STEM)
        path.lineTo(cx - s / 4, top + s * ARROW_STEM)
        path.lineTo(cx - s / 4, top + s * ARROW_HEAD)
        path.lineTo(cx - s / 2, top + s * ARROW_HEAD)
        path.close()
        when (state.glyph) {
            ShiftGlyph.OUTLINE -> canvas.drawPath(path, p.iconStroke)

            ShiftGlyph.FILLED -> canvas.drawPath(path, p.icon)

            ShiftGlyph.FILLED_WITH_BAR -> {
                canvas.drawPath(path, p.icon)
                rect.set(cx - s / 4, top + s * BAR_TOP, cx + s / 4, top + s)
                canvas.drawRect(rect, p.icon)
            }
        }
    }

    /** The globe key's glyph (languages/R2): an outlined globe with a meridian and the equator. */
    fun globe(canvas: Canvas, bounds: RectF, p: PaintSet) {
        val r = minOf(bounds.width(), bounds.height()) * ICON_FRACTION / 2
        val cx = bounds.centerX()
        val cy = bounds.centerY()
        canvas.drawCircle(cx, cy, r, p.iconStroke)
        rect.set(cx - r * MERIDIAN, cy - r, cx + r * MERIDIAN, cy + r)
        canvas.drawOval(rect, p.iconStroke)
        canvas.drawLine(cx - r, cy, cx + r, cy, p.iconStroke)
    }

    /** A smiling face: the emoji key (emoji/R2). */
    fun emojiKey(canvas: Canvas, bounds: RectF, p: PaintSet) {
        val r = minOf(bounds.width(), bounds.height()) * ICON_FRACTION / 2
        val cx = bounds.centerX()
        val cy = bounds.centerY()
        canvas.drawCircle(cx, cy, r, p.iconStroke)
        val eye = r * FACE_EYE
        canvas.drawCircle(cx - r * FACE_EYE_X, cy - r * FACE_EYE_Y, eye, p.icon)
        canvas.drawCircle(cx + r * FACE_EYE_X, cy - r * FACE_EYE_Y, eye, p.icon)
        rect.set(cx - r * FACE_SMILE, cy - r * FACE_SMILE, cx + r * FACE_SMILE, cy + r * FACE_SMILE)
        canvas.drawArc(rect, SMILE_START, SMILE_SWEEP, false, p.iconStroke)
    }

    /** A magnifying glass in the text color: the panel's search button (emoji/R3). */
    fun searchIcon(canvas: Canvas, bounds: RectF, p: PaintSet) {
        val s = minOf(bounds.width(), bounds.height()) * ICON_FRACTION
        val radius = s * SEARCH_RADIUS
        val lensX = bounds.centerX() - s * SEARCH_OFFSET
        val lensY = bounds.centerY() - s * SEARCH_OFFSET
        canvas.drawCircle(lensX, lensY, radius, p.iconStroke)
        canvas.drawLine(
            lensX + radius * DIAGONAL,
            lensY + radius * DIAGONAL,
            bounds.centerX() + s / 2,
            bounds.centerY() + s / 2,
            p.iconStroke
        )
    }

    /** Draws [icon] centered on an action key plate, in the on-accent color. */
    fun enter(canvas: Canvas, bounds: RectF, icon: EnterIcon, p: PaintSet) {
        val s = minOf(bounds.width(), bounds.height()) * ICON_FRACTION
        val cx = bounds.centerX()
        val cy = bounds.centerY()
        val l = cx - s / 2
        val r = cx + s / 2
        val t = cy - s / 2
        val b = cy + s / 2
        val h = s * ARROW_TIP
        path.reset()
        when (icon) {
            EnterIcon.RETURN -> {
                path.moveTo(r, t)
                path.lineTo(r, cy)
                path.lineTo(l, cy)
                arrowHead(l, cy, h, -1f)
            }

            EnterIcon.GO -> {
                path.moveTo(l, cy)
                path.lineTo(r, cy)
                arrowHead(r, cy, h, 1f)
            }

            EnterIcon.NEXT -> {
                path.moveTo(l, cy)
                path.lineTo(r - h, cy)
                arrowHead(r - h, cy, h, 1f)
                path.moveTo(r, t + h)
                path.lineTo(r, b - h)
            }

            EnterIcon.PREVIOUS -> {
                path.moveTo(r, cy)
                path.lineTo(l + h, cy)
                arrowHead(l + h, cy, h, -1f)
                path.moveTo(l, t + h)
                path.lineTo(l, b - h)
            }

            EnterIcon.SEARCH -> {
                val radius = s * SEARCH_RADIUS
                val lensX = cx - s * SEARCH_OFFSET
                val lensY = cy - s * SEARCH_OFFSET
                path.addCircle(lensX, lensY, radius, Path.Direction.CW)
                path.moveTo(lensX + radius * DIAGONAL, lensY + radius * DIAGONAL)
                path.lineTo(r, b)
            }

            EnterIcon.SEND -> {
                path.moveTo(l, t)
                path.lineTo(r, cy)
                path.lineTo(l, b)
                path.lineTo(l + s * SEND_NOTCH, cy)
                path.close()
            }

            EnterIcon.DONE -> {
                path.moveTo(l, cy)
                path.lineTo(cx - s * DONE_KNEE, cy + s * DONE_KNEE * 2)
                path.lineTo(r, t + s * DONE_KNEE)
            }
        }
        canvas.drawPath(path, p.onAccentIconStroke)
    }

    /** Open arrow head with its tip at ([x], [y]), pointing right ([dir] 1) or left (-1). */
    private fun arrowHead(x: Float, y: Float, h: Float, dir: Float) {
        path.moveTo(x - dir * h, y - h)
        path.lineTo(x, y)
        path.lineTo(x - dir * h, y + h)
    }

    /** How far a press popup rises above a key plate of [plateHeight]: the room the top row needs. */
    fun pressPopupRise(plateHeight: Float) = plateHeight * POPUP_RISE + shadowOffset

    /** Where the press popup of [key] goes: centered on it, shifted to keep an XS margin from the edges. */
    fun pressPopupBounds(key: RectF, width: Float, out: RectF) {
        val w = key.width() * POPUP_WIDTH
        val left = (key.centerX() - w / 2).coerceIn(inset, maxOf(inset, width - w - inset))
        out.set(left, key.top - key.height() * POPUP_RISE, left + w, key.bottom - edge)
    }

    /** Press popup above [key], shown in the same frame as the touch (no enter animation). */
    fun pressPopup(canvas: Canvas, key: RectF, text: String, p: PaintSet) {
        pressPopupBounds(key, canvas.width.toFloat(), rect)
        popupSurface(canvas, rect, p)
        rect.bottom = key.top
        label(canvas, rect, text, p.popupLabel)
    }

    /**
     * Long-press alternatives: [bounds] is the popup, [cell] gives each item's rect; [selected]
     * is highlighted with the accent (-1: none).
     */
    fun longPressPopup(canvas: Canvas, bounds: RectF, items: List<String>, selected: Int, cell: (Int) -> RectF, p: PaintSet) {
        rect.set(bounds)
        popupSurface(canvas, rect, p)
        for (i in items.indices) {
            val r = cell(i)
            if (i == selected) {
                rect.set(r.left + inset / 2, r.top + inset / 2, r.right - inset / 2, r.bottom - inset / 2)
                canvas.drawRoundRect(rect, keyRadius, keyRadius, p.accent)
                label(canvas, r, items[i], p.popupItemSelectedLabel)
            } else {
                label(canvas, r, items[i], p.popupItemLabel)
            }
        }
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
        label(canvas, bounds, emoji, p.popupItemLabel)
    }

    fun panelTab(canvas: Canvas, bounds: RectF, icon: String, selected: Boolean, p: PaintSet) {
        label(canvas, bounds, icon, if (selected) p.keyLabel else p.tabUnselected)
        if (selected) indicator(canvas, bounds, p)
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
        const val ICON_FRACTION = 0.5f
        const val ARROW_HEAD = 0.5f
        const val ARROW_STEM = 0.78f
        const val BAR_TOP = 0.88f
        const val ARROW_TIP = 0.3f
        const val SEARCH_RADIUS = 0.3f
        const val SEARCH_OFFSET = 0.12f
        const val DIAGONAL = 0.7071f
        const val SEND_NOTCH = 0.25f
        const val DONE_KNEE = 0.15f
        const val MERIDIAN = 0.45f
        const val POPUP_WIDTH = 1.25f
        const val POPUP_RISE = 1.15f
        const val INDICATOR_DP = 2f
        const val INDICATOR_WIDTH = 0.4f
        const val DIVIDER_FRACTION = 0.5f
        const val FACE_EYE = 0.12f
        const val FACE_EYE_X = 0.35f
        const val FACE_EYE_Y = 0.25f
        const val FACE_SMILE = 0.55f
        const val SMILE_START = 20f
        const val SMILE_SWEEP = 140f
    }
}
