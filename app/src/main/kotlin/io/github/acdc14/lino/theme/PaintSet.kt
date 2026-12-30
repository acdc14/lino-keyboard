package io.github.acdc14.lino.theme

import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface

/** Paints for the Canvas keyboard, built from a [LinoTheme]. Never allocate these in `onDraw`. */
class PaintSet(val theme: LinoTheme, private val density: Float, private val fontScale: Float) {
    private val c = theme.colors

    private fun fill(role: ColorRole) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = c[role]
    }

    private fun text(role: ColorRole, sizeSp: Float) = fill(role).apply {
        typeface = Typeface.DEFAULT
        textAlign = Paint.Align.CENTER
        textSize = KeyType.scaled(sizeSp, fontScale) * density
    }

    val keyboardBackground = fill(ColorRole.KEYBOARD_BACKGROUND)
    val key = fill(ColorRole.KEY)
    val keyPressed = fill(ColorRole.KEY_PRESSED)
    val functionKey = fill(ColorRole.FUNCTION_KEY)
    val functionKeyPressed = fill(ColorRole.FUNCTION_KEY_PRESSED)
    val accent = fill(ColorRole.ACCENT)
    val accentPressed = fill(ColorRole.ACCENT_PRESSED)
    val popupSurface = fill(ColorRole.POPUP_SURFACE)
    val numberRow = fill(ColorRole.NUMBER_ROW)
    val numberRowPressed = fill(ColorRole.NUMBER_ROW_PRESSED)

    /** The plate's soft bottom edge: the plate color darkened by [EDGE_ALPHA] black. */
    val keyEdge = fill(ColorRole.KEY).apply { color = Color.argb(edgeAlpha(), 0, 0, 0) }

    val keyLabel = text(ColorRole.TEXT, KeyType.KEY_LABEL)
    val keyLabelSmall = text(ColorRole.TEXT, KeyType.KEY_LABEL_SMALL)
    val numberRowLabel = text(ColorRole.TEXT, KeyType.NUMBER_ROW_LABEL)
    val secondarySmall = text(ColorRole.SECONDARY_TEXT, KeyType.KEY_LABEL_SMALL)

    /** The corner hint (editing/R9), drawn from its left edge. */
    val keyHint = text(ColorRole.SECONDARY_TEXT, KeyType.KEY_HINT).apply { textAlign = Paint.Align.LEFT }

    /** The same for "…", ";" or "+", larger and in bold. */
    val keyHintPunctuation = text(ColorRole.SECONDARY_TEXT, KeyType.KEY_HINT * KeyHint.PUNCTUATION_SCALE).apply {
        textAlign = Paint.Align.LEFT
        typeface = Typeface.DEFAULT_BOLD
    }
    val onAccentLabel = text(ColorRole.ON_ACCENT, KeyType.KEY_LABEL)
    val tabUnselected = text(ColorRole.SECONDARY_TEXT, KeyType.KEY_LABEL)
    val popupLabel = text(ColorRole.TEXT, KeyType.POPUP_LABEL)
    val popupItemLabel = text(ColorRole.TEXT, KeyType.KEY_LABEL)
    val emojiGlyph = text(ColorRole.TEXT, KeyType.EMOJI_GLYPH)
    val popupItemSelectedLabel = text(ColorRole.ON_ACCENT, KeyType.KEY_LABEL)
    val stripText = text(ColorRole.TEXT, KeyType.STRIP_TEXT)
    val onAccentStrip = text(ColorRole.ON_ACCENT, KeyType.STRIP_TEXT)
    val onAccentSmall = text(ColorRole.ON_ACCENT, KeyType.KEY_LABEL_SMALL)
    val stripTextHighlighted = text(ColorRole.TEXT, KeyType.STRIP_TEXT).apply { typeface = Typeface.DEFAULT_BOLD }
    val stripDivider = fill(ColorRole.SECONDARY_TEXT).apply { alpha = DIVIDER_ALPHA }

    val indicator = fill(ColorRole.ACCENT)

    /** The trail of a glide (glide/R5); its alpha changes as it fades. */
    val glideTrail = fill(ColorRole.ACCENT).apply {
        style = Paint.Style.STROKE
        strokeWidth = GlideLine.WIDTH * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    /** Shadow under popups, drawn as a blurred-free offset band to stay cheap. */
    val popupShadow = fill(ColorRole.TEXT).apply { alpha = SHADOW_ALPHA }

    /** Popup outline, dark mode only (null in light). */
    val popupOutline: Paint? =
        if (theme.isDark) {
            fill(ColorRole.SECONDARY_TEXT).apply {
                style = Paint.Style.STROKE
                strokeWidth = KeyGeometry.POPUP_OUTLINE * density
                alpha = OUTLINE_ALPHA
            }
        } else {
            null
        }

    private fun edgeAlpha() = if (theme.isDark) EDGE_ALPHA_DARK else EDGE_ALPHA_LIGHT

    private companion object {
        const val EDGE_ALPHA_LIGHT = 40
        const val EDGE_ALPHA_DARK = 90
        const val DIVIDER_ALPHA = 90
        const val SHADOW_ALPHA = 36
        const val OUTLINE_ALPHA = 115
    }
}

/** Keeps one [PaintSet]; rebuilds only when the theme (or density/scale) changes. */
class PaintSetCache(private val build: (LinoTheme, Float, Float) -> PaintSet = ::PaintSet) {
    private var current: PaintSet? = null
    private var key: Triple<LinoTheme, Float, Float>? = null

    fun get(theme: LinoTheme, density: Float, fontScale: Float): PaintSet {
        val k = Triple(theme, density, fontScale)
        current?.takeIf { key == k }?.let { return it }
        return build(theme, density, fontScale).also {
            current = it
            key = k
        }
    }
}
