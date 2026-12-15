package io.github.acdc14.lino.layout

import java.util.Locale
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Parses and validates one layout file (docs/layouts.md). Allowlist: known key types only,
 * every row non-empty, widths finite and > 0, characters need an output, layer keys a known page
 * the layout has, every page as many rows as the letters, currency keys on the symbol pages only
 * and shortcuts known ids on character keys without alternatives.
 */
object LayoutParser {
    fun parse(language: String, text: String): LayoutResult = try {
        parse(language, JSONObject(text))
    } catch (_: JSONException) {
        LayoutResult.Invalid(LayoutError.MALFORMED)
    }

    /** A field pad (`assets/pads/<pad>.json`, field-layouts/R2–R3): `pad` instead of `language` and `name`. */
    fun parsePad(pad: String, text: String): LayoutResult = try {
        val json = JSONObject(text)
        if (json.opt(PAD) != pad) LayoutResult.Invalid(LayoutError.LANGUAGE_MISMATCH) else pages(json, pad, "", null)
    } catch (_: JSONException) {
        LayoutResult.Invalid(LayoutError.MALFORMED)
    }

    private fun parse(language: String, json: JSONObject): LayoutResult {
        if (json.opt(LANGUAGE) != language) return LayoutResult.Invalid(LayoutError.LANGUAGE_MISMATCH)
        val name = (json.opt(NAME) as? String)?.takeIf { it.isNotBlank() } ?: return LayoutResult.Invalid(LayoutError.MISSING_NAME)
        val shortName =
            if (json.has(SHORT_NAME)) {
                (json.opt(SHORT_NAME) as? String)?.takeIf { it.isNotBlank() } ?: return LayoutResult.Invalid(LayoutError.MISSING_NAME)
            } else {
                null
            }
        return pages(json, language, name, shortName)
    }

    private fun pages(json: JSONObject, language: String, name: String, shortName: String?): LayoutResult {
        val letters = when (val r = rows(json.opt(ROWS))) {
            is RowsOrError.Ok -> r.rows
            is RowsOrError.Error -> return LayoutResult.Invalid(r.error)
        }
        val layers = HashMap<Layer, List<List<Key>>>()
        if (json.has(LAYERS)) {
            val obj = json.opt(LAYERS) as? JSONObject ?: return LayoutResult.Invalid(LayoutError.MALFORMED)
            for (name in obj.keys()) {
                val layer = Layer.fromJson(name)?.takeIf { it != Layer.LETTERS } ?: return LayoutResult.Invalid(LayoutError.UNKNOWN_LAYER)
                layers[layer] = when (val r = rows(obj.opt(name))) {
                    is RowsOrError.Ok -> r.rows
                    is RowsOrError.Error -> return LayoutResult.Invalid(r.error)
                }
                // Every page keeps the keyboard's height: no jump when switching.
                if (layers.getValue(layer).size != letters.size) return LayoutResult.Invalid(LayoutError.LAYER_ROWS)
            }
        }
        val pages = layers.values + listOf(letters)
        val targetsKnown = pages.all { rows ->
            rows.flatten().all { it.target == null || it.target == Layer.LETTERS || it.target in layers }
        }
        if (!targetsKnown) return LayoutResult.Invalid(LayoutError.UNKNOWN_LAYER)
        // The region's currency belongs to the symbol pages (editing/R5).
        if (letters.flatten().any { it.type == Key.Type.CURRENCY }) return LayoutResult.Invalid(LayoutError.BAD_CURRENCY)
        return LayoutResult.Valid(Layout(language, name, letters, layers, shortName))
    }

    private sealed interface RowsOrError {
        data class Ok(val rows: List<List<Key>>) : RowsOrError

        data class Error(val error: LayoutError) : RowsOrError
    }

    private fun rows(value: Any?): RowsOrError {
        val rowsJson = value as? JSONArray
        if (rowsJson == null || rowsJson.length() == 0) return RowsOrError.Error(LayoutError.NO_ROWS)
        val rows = ArrayList<List<Key>>(rowsJson.length())
        for (r in 0 until rowsJson.length()) {
            val row = rowsJson.opt(r) as? JSONArray ?: return RowsOrError.Error(LayoutError.MALFORMED)
            if (row.length() == 0) return RowsOrError.Error(LayoutError.EMPTY_ROW)
            val keys = ArrayList<Key>(row.length())
            for (k in 0 until row.length()) {
                val obj = row.opt(k) as? JSONObject ?: return RowsOrError.Error(LayoutError.MALFORMED)
                when (val key = key(obj)) {
                    is KeyOrError.Ok -> keys += key.key
                    is KeyOrError.Error -> return RowsOrError.Error(key.error)
                }
            }
            rows += keys
        }
        return RowsOrError.Ok(rows)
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
        val shortcuts = shortcuts(obj) ?: return KeyOrError.Error(LayoutError.BAD_SHORTCUT)
        if (shortcuts.isNotEmpty() && (type != Key.Type.CHARACTER || longPress.isNotEmpty())) {
            return KeyOrError.Error(LayoutError.BAD_SHORTCUT)
        }
        val slot = if (obj.has(SLOT)) (obj.opt(SLOT) as? Int) else 0
        if (slot == null || slot !in 0..MAX_SLOT ||
            (slot != 0 && type != Key.Type.CURRENCY)
        ) {
            return KeyOrError.Error(LayoutError.BAD_CURRENCY)
        }
        val target =
            if (type == Key.Type.LAYER) {
                (obj.opt(TO) as? String)?.let(Layer::fromJson) ?: return KeyOrError.Error(LayoutError.UNKNOWN_LAYER)
            } else {
                null
            }
        return KeyOrError.Ok(
            Key(
                type = type,
                label = obj.opt(LABEL) as? String ?: output.takeIf { type == Key.Type.CHARACTER }.orEmpty(),
                output = output,
                shiftedOutput = obj.opt(SHIFTED) as? String ?: output.uppercase(Locale.ROOT),
                width = width,
                longPress = longPress,
                a11yKey = obj.opt(A11Y) as? String,
                target = target,
                shortcuts = shortcuts,
                slot = slot
            )
        )
    }

    private fun longPress(obj: JSONObject): List<String>? {
        if (!obj.has(LONG_PRESS)) return emptyList()
        val array = obj.opt(LONG_PRESS) as? JSONArray ?: return null
        return (0 until array.length()).map { (array.opt(it) as? String)?.takeIf(String::isNotEmpty) ?: return null }
    }

    private fun shortcuts(obj: JSONObject): List<Shortcut>? {
        if (!obj.has(SHORTCUTS)) return emptyList()
        val array = obj.opt(SHORTCUTS) as? JSONArray ?: return null
        val ids = (0 until array.length()).map { (array.opt(it) as? String)?.let(Shortcut::fromJson) ?: return null }
        return ids.takeIf { it.isNotEmpty() && it.distinct().size == it.size }
    }

    private const val LANGUAGE = "language"
    private const val PAD = "pad"
    private const val NAME = "name"
    private const val SHORT_NAME = "shortName"
    private const val ROWS = "rows"
    private const val TYPE = "type"
    private const val LABEL = "label"
    private const val OUTPUT = "output"
    private const val SHIFTED = "shifted"
    private const val WIDTH = "width"
    private const val LONG_PRESS = "longPress"
    private const val A11Y = "a11y"
    private const val LAYERS = "layers"
    private const val TO = "to"
    private const val SHORTCUTS = "shortcuts"
    private const val SLOT = "slot"

    /** Currency keys show the main currency (0) or one of the three others (editing/R5). */
    private const val MAX_SLOT = 3
    private const val SPACE = " "
    private const val DEFAULT_WIDTH = 1f
}
