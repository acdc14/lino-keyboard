package io.github.acdc14.lino.theme

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/** WCAG 2.x contrast ratio. */
object Contrast {
    const val TEXT_MIN = 4.5
    const val INDICATOR_MIN = 3.0

    private const val CHANNEL_MAX = 255.0
    private const val LINEAR_LIMIT = 0.04045
    private const val LINEAR_DIVISOR = 12.92
    private const val GAMMA_OFFSET = 0.055
    private const val GAMMA_DIVISOR = 1.055
    private const val GAMMA = 2.4
    private const val R_WEIGHT = 0.2126
    private const val G_WEIGHT = 0.7152
    private const val B_WEIGHT = 0.0722
    private const val FLARE = 0.05
    private const val BYTE = 0xFF
    private const val R_SHIFT = 16
    private const val G_SHIFT = 8

    fun ratio(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (max(la, lb) + FLARE) / (min(la, lb) + FLARE)
    }

    fun luminance(argb: Int): Double {
        fun channel(shift: Int): Double {
            val c = ((argb shr shift) and BYTE) / CHANNEL_MAX
            return if (c <= LINEAR_LIMIT) c / LINEAR_DIVISOR else ((c + GAMMA_OFFSET) / GAMMA_DIVISOR).pow(GAMMA)
        }
        return R_WEIGHT * channel(R_SHIFT) + G_WEIGHT * channel(G_SHIFT) + B_WEIGHT * channel(0)
    }
}

/** A foreground/background pair a component draws, with its minimum ratio. */
data class ContrastPair(val foreground: ColorRole, val background: ColorRole, val min: Double)

/** The pairs the components use (docs/design-system.md, Contrast pairs). */
object ContrastPairs {
    val ALL: List<ContrastPair> =
        listOf(
            text(ColorRole.TEXT, ColorRole.KEY),
            text(ColorRole.TEXT, ColorRole.KEY_PRESSED),
            text(ColorRole.TEXT, ColorRole.FUNCTION_KEY),
            text(ColorRole.TEXT, ColorRole.FUNCTION_KEY_PRESSED),
            text(ColorRole.TEXT, ColorRole.POPUP_SURFACE),
            text(ColorRole.TEXT, ColorRole.KEYBOARD_BACKGROUND),
            text(ColorRole.SECONDARY_TEXT, ColorRole.KEY),
            text(ColorRole.SECONDARY_TEXT, ColorRole.KEYBOARD_BACKGROUND),
            text(ColorRole.ON_ACCENT, ColorRole.ACCENT),
            text(ColorRole.ON_ACCENT, ColorRole.ACCENT_PRESSED),
            text(ColorRole.TEXT, ColorRole.APP_BACKGROUND),
            text(ColorRole.TEXT, ColorRole.CARD),
            text(ColorRole.SECONDARY_TEXT, ColorRole.APP_BACKGROUND),
            text(ColorRole.SECONDARY_TEXT, ColorRole.CARD),
            text(ColorRole.SECONDARY_TEXT, ColorRole.POPUP_SURFACE),
            text(ColorRole.ACCENT, ColorRole.APP_BACKGROUND),
            text(ColorRole.ACCENT, ColorRole.CARD),
            text(ColorRole.ACCENT, ColorRole.POPUP_SURFACE),
            text(ColorRole.TEXT, ColorRole.NUMBER_ROW),
            text(ColorRole.TEXT, ColorRole.NUMBER_ROW_PRESSED),
            indicator(ColorRole.ACCENT, ColorRole.KEYBOARD_BACKGROUND)
        )

    fun failures(colors: ThemeColors): List<String> = ALL.mapNotNull { pair ->
        val r = Contrast.ratio(colors[pair.foreground], colors[pair.background])
        if (r < pair.min) "${pair.foreground.key} on ${pair.background.key}: ${"%.2f".format(r)} < ${pair.min}" else null
    }

    private fun text(fg: ColorRole, bg: ColorRole) = ContrastPair(fg, bg, Contrast.TEXT_MIN)

    private fun indicator(fg: ColorRole, bg: ColorRole) = ContrastPair(fg, bg, Contrast.INDICATOR_MIN)
}
