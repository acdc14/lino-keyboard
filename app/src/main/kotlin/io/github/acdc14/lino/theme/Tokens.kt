package io.github.acdc14.lino.theme

/** Size tokens in dp / sp (docs/design-system.md, Tokens). Renderers convert with the display density. */
object Spacing {
    const val BASE = 4f
    const val XS = BASE
    const val S = BASE * 2
    const val M = BASE * 3
    const val L = BASE * 4
    const val XL = BASE * 6
    const val XXL = BASE * 8
}

/** Minimum touch target outside the keyboard keys (decisions.md, Exceptions) and the swatch inside it. */
object Touch {
    const val MIN_TARGET = 48f
    const val SWATCH = 40f
}

/** Finger travel, in dp, of the keyboard's swipe gestures (gestures/R1, R2). */
object GestureStep {
    /** Per cursor move. */
    const val DP = 12f

    /** Per selected word, or part of an address. */
    const val WORD = 18f

    /** Back past the point that selected a word before it is dropped: a finger rolling on lift keeps it. */
    const val WORD_BACK = 8f
}

object Radius {
    const val KEY = 7f
    const val POPUP = 10f
    const val CARD = 16f
}

object Elevation {
    const val POPUP = 6f
    const val CARD = 1f
}

/** Key geometry: the row pitch is the plate height plus the gap; hit areas cover the full pitch. */
enum class RowPitch(val pitchDp: Float) {
    LOW(48f),
    NORMAL(54f),
    HIGH(60f)
    ;

    val plateDp: Float get() = pitchDp - KeyGeometry.GAP
}

object KeyGeometry {
    const val GAP = 6f
    const val MIN_WIDTH = 32f
    const val MIN_HEIGHT = 48f

    /** The number row's pitch at every [RowPitch] (theme/R9); with the top padding its hit areas are [MIN_HEIGHT] tall. */
    const val NUMBER_ROW_PITCH = 44f

    /** Bottom edge of the matte plate, drawn as a slightly darker band. */
    const val EDGE = 1.5f

    /** Dark mode only: separates popups from key plates of a similar shade. */
    const val POPUP_OUTLINE = 1f
}

/**
 * Room left free on each side of the keyboard in portrait, for screens with curved edges (typing/R17).
 * Stored by name: the dp values can change without a migration.
 */
enum class SideMargin(val dp: Float) {
    NONE(0f),
    SMALL(4f),
    MEDIUM(8f),
    LARGE(12f)
    ;

    /** The margin in px for a keyboard [widthPx] wide: narrow screens keep [MIN_KEYS_WIDTH] for the keys. */
    fun px(widthPx: Float, density: Float): Float = minOf(dp * density, (widthPx - MIN_KEYS_WIDTH * density) / 2).coerceAtLeast(0f)

    companion object {
        /** 10 keys of [KeyGeometry.MIN_WIDTH]. */
        const val MIN_KEYS_WIDTH = 320f
    }
}

/** The suggestion strip, shorter than [Touch.MIN_TARGET] (decisions.md, Exceptions); its slots are at least that wide. */
object Strip {
    const val HEIGHT = 40f
}

/** Keyboard type sizes in sp; labels follow the system font scale up to [MAX_FONT_SCALE]. */
object KeyType {
    const val KEY_LABEL = 22f
    const val KEY_LABEL_SMALL = 14f
    const val POPUP_LABEL = 30f
    const val STRIP_TEXT = 16f
    const val NUMBER_ROW_LABEL = 18f
    const val EMOJI_GLYPH = 24f
    const val KEY_HINT = 10f
    const val MAX_FONT_SCALE = 1.3f

    fun scaled(sizeSp: Float, fontScale: Float): Float = sizeSp * fontScale.coerceAtMost(MAX_FONT_SCALE)
}

/** The hint in a key's corner (editing/R9), in dp; its size in sp is [KeyType.KEY_HINT]. */
object KeyHint {
    const val INSET = 2f

    /** A hint that is neither a letter, a digit nor a currency sign covers few pixels: drawn this much larger, in bold. */
    const val PUNCTUATION_SCALE = 1.4f

    /** Smallest text size before the key's label shrinks instead. */
    const val MIN_SIZE = 8f
    const val SHRINK_STEP = 0.5f

    /** Kept free between the hint and the label. */
    const val CLEARANCE = 0.5f
}

/** Icon sizes in dp (theme/R10): the set's own 24 dp grid; icons don't follow the font scale. */
object IconSize {
    const val KEY = 24f
    const val SETTINGS = 24f
}
