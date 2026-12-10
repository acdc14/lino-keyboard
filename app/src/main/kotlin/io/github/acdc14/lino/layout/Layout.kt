package io.github.acdc14.lino.layout

/** A keyboard layout: one per language, loaded from `assets/layouts/<language>.json` (docs/layouts.md). */
data class Layout(val language: String, val nameKey: String, val rows: List<List<Key>>)

data class Key(
    val type: Type,
    val label: String,
    val output: String,
    val shiftedOutput: String,
    /** Width in key units; a row of ten 1.0 keys spans the keyboard. */
    val width: Float,
    val longPress: List<String>,
    /** String key read by TalkBack (004); null means the label is spoken. */
    val a11yKey: String?
) {
    enum class Type(val json: String) {
        CHARACTER("character"),
        SPACE("space"),
        SHIFT("shift"),
        DELETE("delete"),
        ENTER("enter")
        ;

        companion object {
            fun fromJson(value: String): Type? = entries.firstOrNull { it.json == value }
        }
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
    BAD_LONG_PRESS
}

sealed interface LayoutResult {
    data class Valid(val layout: Layout) : LayoutResult

    data class Invalid(val error: LayoutError) : LayoutResult
}
