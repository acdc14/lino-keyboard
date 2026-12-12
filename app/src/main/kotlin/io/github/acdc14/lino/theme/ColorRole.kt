package io.github.acdc14.lino.theme

/** Semantic color roles; [key] is the field name in palette JSON files. */
enum class ColorRole(val key: String) {
    KEYBOARD_BACKGROUND("keyboardBackground"),
    KEY("key"),
    FUNCTION_KEY("functionKey"),
    KEY_PRESSED("keyPressed"),
    FUNCTION_KEY_PRESSED("functionKeyPressed"),
    TEXT("text"),
    SECONDARY_TEXT("secondaryText"),
    ACCENT("accent"),
    ACCENT_PRESSED("accentPressed"),
    ON_ACCENT("onAccent"),
    POPUP_SURFACE("popupSurface"),
    APP_BACKGROUND("appBackground"),
    CARD("card"),
    NUMBER_ROW("numberRow"),
    NUMBER_ROW_PRESSED("numberRowPressed")
}

/** One color (ARGB) per role; construction fails if any role is missing. */
class ThemeColors(values: Map<ColorRole, Int>) {
    private val values: Map<ColorRole, Int> = values.toMap()

    init {
        val missing = ColorRole.entries - values.keys
        require(missing.isEmpty()) { "missing roles: $missing" }
    }

    operator fun get(role: ColorRole): Int = values.getValue(role)

    override fun equals(other: Any?) = other is ThemeColors && other.values == values

    override fun hashCode() = values.hashCode()

    override fun toString() = values.entries.joinToString { "${it.key.key}=#%06X".format(it.value and RGB_MASK) }

    private companion object {
        const val RGB_MASK = 0xFFFFFF
    }
}
