package io.github.acdc14.lino.theme

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** [weave]: the "Linen texture" setting (theme/R8). */
data class ThemeChoice(val mode: ThemeMode = ThemeMode.SYSTEM, val paletteId: String = Palette.LINO_ID, val weave: Boolean = true) {
    companion object {
        /** Palette id for Android 12+ dynamic color; it has no palette file. */
        const val DYNAMIC_ID = "dynamic"
    }
}

/** The one resolved theme both renderers consume. [weave] is the setting; it is part of equality, so caches follow it. */
data class LinoTheme(val paletteId: String, val isDark: Boolean, val colors: ThemeColors, val weave: Boolean = true) {
    /** The keyboard draws the weave: the setting is on and the background isn't pure black, which threads would turn grey (theme/R8). */
    val hasWeave: Boolean get() = weave && colors[ColorRole.KEYBOARD_BACKGROUND] != PURE_BLACK

    private companion object {
        const val PURE_BLACK = 0xFF000000.toInt()
    }
}

/** Android's system tonal palettes, keyed by shade (0, 10, 50, 100, 200 … 1000). */
data class SystemTonalPalettes(val accent1: Map<Int, Int>, val neutral1: Map<Int, Int>, val neutral2: Map<Int, Int>)

/** Reads the current system palettes; null when unavailable. Called on every resolve. */
fun interface DynamicColorSource {
    fun read(): SystemTonalPalettes?
}

/** The recorded tone mapping from system palettes to color roles (docs/design-system.md, Dynamic color). */
object DynamicToneMapping {
    enum class Tonal { ACCENT1, NEUTRAL1, NEUTRAL2 }

    private fun t(palette: Tonal, shade: Int) = palette to shade

    val LIGHT: Map<ColorRole, Pair<Tonal, Int>> =
        mapOf(
            ColorRole.KEYBOARD_BACKGROUND to t(Tonal.NEUTRAL2, 100),
            ColorRole.KEY to t(Tonal.NEUTRAL1, 10),
            ColorRole.FUNCTION_KEY to t(Tonal.NEUTRAL2, 200),
            ColorRole.KEY_PRESSED to t(Tonal.NEUTRAL2, 200),
            ColorRole.FUNCTION_KEY_PRESSED to t(Tonal.NEUTRAL2, 300),
            ColorRole.TEXT to t(Tonal.NEUTRAL1, 900),
            ColorRole.SECONDARY_TEXT to t(Tonal.NEUTRAL2, 700),
            ColorRole.ACCENT to t(Tonal.ACCENT1, 600),
            ColorRole.ACCENT_PRESSED to t(Tonal.ACCENT1, 700),
            ColorRole.ON_ACCENT to t(Tonal.ACCENT1, 0),
            ColorRole.POPUP_SURFACE to t(Tonal.NEUTRAL1, 10),
            ColorRole.APP_BACKGROUND to t(Tonal.NEUTRAL1, 50),
            ColorRole.CARD to t(Tonal.NEUTRAL1, 10),
            ColorRole.NUMBER_ROW to t(Tonal.NEUTRAL2, 200),
            ColorRole.NUMBER_ROW_PRESSED to t(Tonal.NEUTRAL2, 300)
        )

    val DARK: Map<ColorRole, Pair<Tonal, Int>> =
        mapOf(
            ColorRole.KEYBOARD_BACKGROUND to t(Tonal.NEUTRAL1, 900),
            ColorRole.KEY to t(Tonal.NEUTRAL2, 800),
            ColorRole.FUNCTION_KEY to t(Tonal.NEUTRAL1, 800),
            ColorRole.KEY_PRESSED to t(Tonal.NEUTRAL2, 700),
            ColorRole.FUNCTION_KEY_PRESSED to t(Tonal.NEUTRAL2, 700),
            ColorRole.TEXT to t(Tonal.NEUTRAL1, 50),
            ColorRole.SECONDARY_TEXT to t(Tonal.NEUTRAL2, 200),
            ColorRole.ACCENT to t(Tonal.ACCENT1, 200),
            ColorRole.ACCENT_PRESSED to t(Tonal.ACCENT1, 300),
            ColorRole.ON_ACCENT to t(Tonal.ACCENT1, 800),
            ColorRole.POPUP_SURFACE to t(Tonal.NEUTRAL2, 700),
            ColorRole.APP_BACKGROUND to t(Tonal.NEUTRAL1, 900),
            ColorRole.CARD to t(Tonal.NEUTRAL1, 800),
            ColorRole.NUMBER_ROW to t(Tonal.NEUTRAL1, 800),
            ColorRole.NUMBER_ROW_PRESSED to t(Tonal.NEUTRAL2, 700)
        )

    /** Every shade the mapping reads, so sources can fetch only these. */
    val SHADES: Set<Int> = (LIGHT.values + DARK.values).map { it.second }.toSet()

    /** Null if a needed shade is missing from [palettes]. */
    fun map(palettes: SystemTonalPalettes, dark: Boolean): ThemeColors? {
        val table = if (dark) DARK else LIGHT
        val out =
            table.mapValues { (_, source) ->
                val tonal =
                    when (source.first) {
                        Tonal.ACCENT1 -> palettes.accent1
                        Tonal.NEUTRAL1 -> palettes.neutral1
                        Tonal.NEUTRAL2 -> palettes.neutral2
                    }
                tonal[source.second] ?: return null
            }
        val blended = out.toMutableMap()
        BLENDS.forEach { (role, toward) -> blended[role] = blend(out.getValue(role), out.getValue(toward), HALF) }
        return ThemeColors(blended)
    }

    /**
     * Roles halfway between their shade and another role's color: no system shade sits close enough
     * to the keyboard background for the number row band (theme/R9, 1.05–1.25).
     */
    private val BLENDS = mapOf(ColorRole.NUMBER_ROW to ColorRole.KEYBOARD_BACKGROUND)
    private const val HALF = 0.5f

    private fun blend(a: Int, b: Int, t: Float): Int {
        fun ch(c: Int, shift: Int) = (c shr shift) and BYTE
        fun mix(shift: Int) = (ch(a, shift) + (ch(b, shift) - ch(a, shift)) * t + ROUND).toInt() shl shift
        return OPAQUE or mix(R_SHIFT) or mix(G_SHIFT) or mix(0)
    }

    private const val BYTE = 0xFF
    private const val R_SHIFT = 16
    private const val G_SHIFT = 8
    private const val ROUND = 0.5f
    private const val OPAQUE = 0xFF shl 24
}

/**
 * Mode × palette → [LinoTheme]. Unknown palette ids, and dynamic below API 31 or when the
 * system palettes can't be read, resolve to Lino.
 */
class ThemeResolver(private val palettes: PaletteCatalog, private val dynamicSource: DynamicColorSource, private val sdkInt: Int) {
    val dynamicAvailable: Boolean get() = sdkInt >= DYNAMIC_MIN_SDK

    fun resolve(choice: ThemeChoice, isNight: Boolean): LinoTheme {
        val dark =
            when (choice.mode) {
                ThemeMode.SYSTEM -> isNight
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
        if (choice.paletteId == ThemeChoice.DYNAMIC_ID && dynamicAvailable) {
            dynamicSource.read()?.let { DynamicToneMapping.map(it, dark) }?.let {
                return LinoTheme(ThemeChoice.DYNAMIC_ID, dark, it, choice.weave)
            }
        }
        val palette = palettes.find(choice.paletteId) ?: palettes.lino
        return LinoTheme(palette.id, dark, if (dark) palette.dark else palette.light, choice.weave)
    }

    companion object {
        const val DYNAMIC_MIN_SDK = 31
    }
}

/** The loaded palettes; Lino is always present. */
interface PaletteCatalog {
    val all: List<Palette>
    val lino: Palette get() = checkNotNull(find(Palette.LINO_ID)) { "lino palette missing" }

    fun find(id: String): Palette? = all.firstOrNull { it.id == id }
}
