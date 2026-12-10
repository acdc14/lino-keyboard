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

    /** Press popup above [key], shown in the same frame as the touch (no enter animation). */
    fun pressPopup(canvas: Canvas, key: RectF, text: String, p: PaintSet) {
        val w = key.width() * POPUP_WIDTH
        rect.set(key.centerX() - w / 2, key.top - key.height() * POPUP_RISE, key.centerX() + w / 2, key.bottom - edge)
        popupSurface(canvas, rect, p)
        rect.bottom = key.top
        label(canvas, rect, text, p.popupLabel)
    }

    /** Long-press alternatives in a row above [key]; [selected] is highlighted with the accent. */
    fun longPressPopup(canvas: Canvas, key: RectF, items: List<String>, selected: Int, p: PaintSet) {
        val itemW = key.width()
        val total = itemW * items.size + inset * 2
        val left = (key.centerX() - itemW / 2 - inset).coerceAtLeast(0f)
        val top = key.top - key.height() - inset * 2
        rect.set(left, top, left + total, key.top)
        popupSurface(canvas, rect, p)
        items.forEachIndexed { i, item ->
            rect.set(left + inset + i * itemW, top + inset, left + inset + (i + 1) * itemW, key.top - inset)
            if (i == selected) {
                canvas.drawRoundRect(rect, keyRadius, keyRadius, p.accent)
                label(canvas, rect, item, p.popupItemSelectedLabel)
            } else {
                label(canvas, rect, item, p.popupItemLabel)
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
        const val POPUP_WIDTH = 1.25f
        const val POPUP_RISE = 1.15f
        const val INDICATOR_DP = 2f
        const val INDICATOR_WIDTH = 0.4f
        const val DIVIDER_FRACTION = 0.5f
    }
}
