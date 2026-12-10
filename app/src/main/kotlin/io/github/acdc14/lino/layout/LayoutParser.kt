package io.github.acdc14.lino.layout

import java.util.Locale
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Parses and validates one layout file (docs/layouts.md). Allowlist: known key types only,
 * every row non-empty, widths finite and > 0, characters need an output.
 */
object LayoutParser {
    fun parse(language: String, text: String): LayoutResult = try {
        parse(language, JSONObject(text))
    } catch (_: JSONException) {
        LayoutResult.Invalid(LayoutError.MALFORMED)
    }

    private fun parse(language: String, json: JSONObject): LayoutResult {
        if (json.opt(LANGUAGE) != language) return LayoutResult.Invalid(LayoutError.LANGUAGE_MISMATCH)
        val name = (json.opt(NAME) as? String)?.takeIf { it.isNotBlank() } ?: return LayoutResult.Invalid(LayoutError.MISSING_NAME)
        val rowsJson = json.opt(ROWS) as? JSONArray
        if (rowsJson == null || rowsJson.length() == 0) return LayoutResult.Invalid(LayoutError.NO_ROWS)
        val rows = ArrayList<List<Key>>(rowsJson.length())
        for (r in 0 until rowsJson.length()) {
            val row = rowsJson.opt(r) as? JSONArray ?: return LayoutResult.Invalid(LayoutError.MALFORMED)
            if (row.length() == 0) return LayoutResult.Invalid(LayoutError.EMPTY_ROW)
            val keys = ArrayList<Key>(row.length())
            for (k in 0 until row.length()) {
                val obj = row.opt(k) as? JSONObject ?: return LayoutResult.Invalid(LayoutError.MALFORMED)
                when (val key = key(obj)) {
                    is KeyOrError.Ok -> keys += key.key
                    is KeyOrError.Error -> return LayoutResult.Invalid(key.error)
                }
            }
            rows += keys
        }
        return LayoutResult.Valid(Layout(language, name, rows))
    }

    private sealed interface KeyOrError {
        data class Ok(val key: Key) : KeyOrError

        data class Error(val error: LayoutError) : KeyOrError
    }

    private fun key(obj: JSONObject): KeyOrError {
        val type = (obj.opt(TYPE) as? String)?.let(Key.Type::fromJson) ?: return KeyOrError.Error(LayoutError.UNKNOWN_KEY_TYPE)
        val output =
            when (type) {
                Key.Type.CHARACTER -> (obj.opt(OUTPUT) as? String)?.takeIf { it.isNotEmpty() }
                    ?: return KeyOrError.Error(LayoutError.MISSING_OUTPUT)

                Key.Type.SPACE -> SPACE

                else -> ""
            }
        val width = if (obj.has(WIDTH)) (obj.opt(WIDTH) as? Number)?.toFloat() else DEFAULT_WIDTH
        if (width == null || !width.isFinite() || width <= 0f) return KeyOrError.Error(LayoutError.BAD_WIDTH)
        val longPress = longPress(obj) ?: return KeyOrError.Error(LayoutError.BAD_LONG_PRESS)
        return KeyOrError.Ok(
            Key(
                type = type,
                label = obj.opt(LABEL) as? String ?: output.takeIf { type == Key.Type.CHARACTER }.orEmpty(),
                output = output,
                shiftedOutput = obj.opt(SHIFTED) as? String ?: output.uppercase(Locale.ROOT),
                width = width,
                longPress = longPress,
                a11yKey = obj.opt(A11Y) as? String
            )
        )
    }

    private fun longPress(obj: JSONObject): List<String>? {
        if (!obj.has(LONG_PRESS)) return emptyList()
        val array = obj.opt(LONG_PRESS) as? JSONArray ?: return null
        return (0 until array.length()).map { (array.opt(it) as? String)?.takeIf(String::isNotEmpty) ?: return null }
    }

    private const val LANGUAGE = "language"
    private const val NAME = "name"
    private const val ROWS = "rows"
    private const val TYPE = "type"
    private const val LABEL = "label"
    private const val OUTPUT = "output"
    private const val SHIFTED = "shifted"
    private const val WIDTH = "width"
    private const val LONG_PRESS = "longPress"
    private const val A11Y = "a11y"
    private const val SPACE = " "
    private const val DEFAULT_WIDTH = 1f
}
