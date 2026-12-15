package io.github.acdc14.lino.layout

/**
 * A keyboard layout: one per language, loaded from `assets/layouts/<language>.json` (docs/layouts.md).
 * [rows] are the letters; [layers] holds the other pages (symbols), each with as many rows.
 */
data class Layout(
    val language: String,
    val nameKey: String,
    val rows: List<List<Key>>,
    val layers: Map<Layer, List<List<Key>>> = emptyMap(),
    /** String key of a shorter name for the space bar, when the full one may not fit (languages/R2). */
    val shortNameKey: String? = null,
    /** The letters' first row is the number row (settings/R4), drawn as a strip (theme/R9). */
    val numberRow: Boolean = false
) {
    /** The rows of [layer]; letters when the layout has no such layer. */
    fun rows(layer: Layer): List<List<Key>> = if (layer == Layer.LETTERS) rows else layers[layer] ?: rows
}

/** Pages of a layout (editing/R1). */
enum class Layer(val json: String) {
    LETTERS("letters"),
    SYMBOLS("symbols"),
    SYMBOLS_2("symbols2")
    ;

    companion object {
        fun fromJson(value: String): Layer? = entries.firstOrNull { it.json == value }
    }
}

data class Key(
    val type: Type,
    val label: String,
    val output: String,
    val shiftedOutput: String,
    /** Width in key units; a row of ten 1.0 keys spans the keyboard. */
    val width: Float,
    val longPress: List<String>,
    /** String key read by TalkBack (004); null means the label is spoken. */
    val a11yKey: String?,
    /** The page a [Type.LAYER] key opens; null for other keys. */
    val target: Layer? = null,
    /** Shortcuts its long-press offers instead of characters (editing/R6). */
    val shortcuts: List<Shortcut> = emptyList(),
    /** Which currency a [Type.CURRENCY] key shows: 0 the region's main one, 1–3 the others in order (editing/R5). */
    val slot: Int = 0
) {
    enum class Type(val json: String) {
        CHARACTER("character"),
        SPACE("space"),
        SHIFT("shift"),
        DELETE("delete"),
        ENTER("enter"),
        LAYER("layer"),

        /** The globe key: next language on tap, system keyboard picker on hold (languages/R2). */
        LANGUAGE("language"),

        /** Opens the emoji panel (emoji/R2); hidden where the field policy turns it off, and the row's space takes its width. */
        EMOJI("emoji"),

        /** An empty slot that keeps a pad's columns aligned: not placed, drawn or touchable (field-layouts/R2). */
        SPACER("spacer"),

        /** A currency of the device region, resolved into a character before it is shown (editing/R5); symbol pages only. */
        CURRENCY("currency")
        ;

        companion object {
            fun fromJson(value: String): Type? = entries.firstOrNull { it.json == value }
        }
    }
}

/** What a long-press shortcut does (editing/R6). */
enum class Shortcut(val json: String) {
    SETTINGS("settings"),
    LANGUAGE("language")
    ;

    companion object {
        fun fromJson(value: String): Shortcut? = entries.firstOrNull { it.json == value }
    }
}

enum class LayoutError {
    MALFORMED,
    LANGUAGE_MISMATCH,
    MISSING_NAME,
    NO_ROWS,
    EMPTY_ROW,
    UNKNOWN_KEY_TYPE,
    MISSING_OUTPUT,
    BAD_WIDTH,
    BAD_LONG_PRESS,
    UNKNOWN_LAYER,
    LAYER_ROWS,
    BAD_SHORTCUT,
    BAD_CURRENCY
}

sealed interface LayoutResult {
    data class Valid(val layout: Layout) : LayoutResult

    data class Invalid(val error: LayoutError) : LayoutResult
}
