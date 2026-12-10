package io.github.acdc14.lino.theme

/** A named color set with light and dark values. [nameKey] is a string resource (`PALETTE_*`). */
data class Palette(val id: String, val nameKey: String, val light: ThemeColors, val dark: ThemeColors) {
    companion object {
        const val LINO_ID = "lino"
    }
}

/** A palette file as read, before validation. Null fields were absent or of the wrong type. */
data class PaletteDocument(val id: String?, val nameKey: String?, val light: Map<String, String>?, val dark: Map<String, String>?)

sealed interface PaletteError {
    data object Unreadable : PaletteError

    data object MissingId : PaletteError

    data object MissingName : PaletteError

    data class MissingRole(val mode: String, val role: String) : PaletteError

    data class BadHex(val mode: String, val role: String, val value: String) : PaletteError

    data class DuplicateId(val id: String) : PaletteError
}

sealed interface PaletteResult {
    data class Valid(val palette: Palette) : PaletteResult

    data class Invalid(val source: String, val error: PaletteError) : PaletteResult
}

object PaletteValidator {
    private val ID = Regex("^[a-z][a-z0-9_]*$")
    private val NAME_KEY = Regex("^PALETTE_[A-Z0-9_]+$")
    private val HEX = Regex("^#[0-9A-Fa-f]{6}$")
    private const val OPAQUE = 0xFF000000.toInt()
    private const val HEX_RADIX = 16

    fun validate(source: String, doc: PaletteDocument?): PaletteResult {
        if (doc == null) return PaletteResult.Invalid(source, PaletteError.Unreadable)
        val id = doc.id?.takeIf { ID.matches(it) } ?: return PaletteResult.Invalid(source, PaletteError.MissingId)
        val name = doc.nameKey?.takeIf { NAME_KEY.matches(it) } ?: return PaletteResult.Invalid(source, PaletteError.MissingName)
        val light = colors("light", doc.light)
        val dark = colors("dark", doc.dark)
        return when {
            light is Either.Error -> PaletteResult.Invalid(source, light.error)
            dark is Either.Error -> PaletteResult.Invalid(source, dark.error)
            else -> PaletteResult.Valid(Palette(id, name, (light as Either.Ok).colors, (dark as Either.Ok).colors))
        }
    }

    /** Validates every document; a later file reusing an id is rejected so the first one wins. */
    fun validateAll(docs: List<Pair<String, PaletteDocument?>>): List<PaletteResult> {
        val seen = mutableSetOf<String>()
        return docs.map { (source, doc) ->
            when (val result = validate(source, doc)) {
                is PaletteResult.Valid ->
                    if (seen.add(result.palette.id)) result else PaletteResult.Invalid(source, PaletteError.DuplicateId(result.palette.id))

                is PaletteResult.Invalid -> result
            }
        }
    }

    fun parseHex(value: String): Int? = if (HEX.matches(value)) OPAQUE or value.substring(1).toInt(HEX_RADIX) else null

    private sealed interface Either {
        data class Ok(val colors: ThemeColors) : Either

        data class Error(val error: PaletteError) : Either
    }

    private fun colors(mode: String, values: Map<String, String>?): Either {
        val out = mutableMapOf<ColorRole, Int>()
        for (role in ColorRole.entries) {
            val raw = values?.get(role.key) ?: return Either.Error(PaletteError.MissingRole(mode, role.key))
            out[role] = parseHex(raw) ?: return Either.Error(PaletteError.BadHex(mode, role.key, raw))
        }
        return Either.Ok(ThemeColors(out))
    }
}
