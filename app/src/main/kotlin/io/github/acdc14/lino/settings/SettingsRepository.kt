package io.github.acdc14.lino.settings

import io.github.acdc14.lino.language.ActiveLanguage
import io.github.acdc14.lino.prefs.PrefsStore

/**
 * The settings over the prefs store (settings/R3). Each key is validated on its own: a missing or
 * invalid value gives that key's default and leaves the others. A key is written only when its
 * value changes, so an untouched setting keeps following its default (languages/R1).
 */
class SettingsRepository(
    private val prefs: PrefsStore,
    /** Languages with a layout. */
    private val available: List<String>,
    /** Asked at each load: the phone may change it while the process lives (languages/R1). */
    private val deviceLanguage: () -> String,
    private val fallbackLanguage: String,
    /** Whether a palette id can be shown (dynamic only on API 31+). */
    private val paletteAvailable: (String) -> Boolean
) {
    fun load(): Settings {
        val device = deviceLanguage()
        val defaults = Settings(languages = ActiveLanguage.enabled(null, device, fallbackLanguage) { it in available })
        return Settings(
            languages = ActiveLanguage.enabled(prefs.string(KEY_LANGUAGES), device, fallbackLanguage) { it in available },
            theme = enum(KEY_THEME, defaults.theme),
            palette = prefs.string(KEY_PALETTE)?.takeIf(paletteAvailable) ?: defaults.palette,
            sound = enum(KEY_SOUND, defaults.sound),
            vibration = enum(KEY_VIBRATION, defaults.vibration),
            intensity = enum(KEY_INTENSITY, defaults.intensity),
            keyPopup = bool(KEY_POPUP, defaults.keyPopup),
            keyHints = bool(KEY_HINTS, defaults.keyHints),
            linenTexture = bool(KEY_LINEN_TEXTURE, defaults.linenTexture),
            autoCaps = bool(KEY_AUTO_CAPS, defaults.autoCaps),
            autocorrect = bool(KEY_AUTOCORRECT, defaults.autocorrect),
            offensiveWords = bool(KEY_OFFENSIVE_WORDS, defaults.offensiveWords),
            alwaysSuggestions = bool(KEY_ALWAYS_SUGGESTIONS, defaults.alwaysSuggestions),
            doubleSpace = bool(KEY_DOUBLE_SPACE, defaults.doubleSpace),
            backToLetters = bool(KEY_BACK_TO_LETTERS, defaults.backToLetters),
            numberRow = bool(KEY_NUMBER_ROW, defaults.numberRow),
            longPressFirst = enum(KEY_LONG_PRESS_FIRST, defaults.longPressFirst),
            glideTyping = bool(KEY_GLIDE_TYPING, defaults.glideTyping),
            cursorGesture = bool(KEY_CURSOR_GESTURE, defaults.cursorGesture),
            deleteGesture = bool(KEY_DELETE_GESTURE, defaults.deleteGesture),
            height = enum(KEY_HEIGHT, defaults.height),
            sideMargin = enum(KEY_SIDE_MARGIN, defaults.sideMargin),
            longPressDelay = enum(KEY_LONG_PRESS, defaults.longPressDelay),
            learning = enum(KEY_LEARNING, defaults.learning),
            clipboardHistory = bool(KEY_CLIPBOARD_HISTORY, defaults.clipboardHistory)
        )
    }

    /** Writes the keys whose value differs from what [load] gives now. */
    fun save(settings: Settings) = change(load(), settings)

    /**
     * Writes only the keys that changed between [current], what the user was shown, and [settings]: the store
     * may have newer values of the others (settings/R3).
     */
    fun change(current: Settings, settings: Settings) {
        fun put(key: String, old: Any, new: Any) {
            if (old != new) prefs.putString(key, encode(new))
        }
        put(KEY_LANGUAGES, current.languages, settings.languages)
        put(KEY_THEME, current.theme, settings.theme)
        put(KEY_PALETTE, current.palette, settings.palette)
        put(KEY_SOUND, current.sound, settings.sound)
        put(KEY_VIBRATION, current.vibration, settings.vibration)
        put(KEY_INTENSITY, current.intensity, settings.intensity)
        put(KEY_POPUP, current.keyPopup, settings.keyPopup)
        put(KEY_HINTS, current.keyHints, settings.keyHints)
        put(KEY_LINEN_TEXTURE, current.linenTexture, settings.linenTexture)
        put(KEY_AUTO_CAPS, current.autoCaps, settings.autoCaps)
        put(KEY_AUTOCORRECT, current.autocorrect, settings.autocorrect)
        put(KEY_OFFENSIVE_WORDS, current.offensiveWords, settings.offensiveWords)
        put(KEY_ALWAYS_SUGGESTIONS, current.alwaysSuggestions, settings.alwaysSuggestions)
        put(KEY_DOUBLE_SPACE, current.doubleSpace, settings.doubleSpace)
        put(KEY_BACK_TO_LETTERS, current.backToLetters, settings.backToLetters)
        put(KEY_NUMBER_ROW, current.numberRow, settings.numberRow)
        put(KEY_LONG_PRESS_FIRST, current.longPressFirst, settings.longPressFirst)
        put(KEY_GLIDE_TYPING, current.glideTyping, settings.glideTyping)
        put(KEY_CURSOR_GESTURE, current.cursorGesture, settings.cursorGesture)
        put(KEY_DELETE_GESTURE, current.deleteGesture, settings.deleteGesture)
        put(KEY_HEIGHT, current.height, settings.height)
        put(KEY_SIDE_MARGIN, current.sideMargin, settings.sideMargin)
        put(KEY_LONG_PRESS, current.longPressDelay, settings.longPressDelay)
        put(KEY_LEARNING, current.learning, settings.learning)
        put(KEY_CLIPBOARD_HISTORY, current.clipboardHistory, settings.clipboardHistory)
    }

    /** Writes only [style]'s settings, over whatever the store has now (settings/R12); returns what is saved. */
    fun saveStyle(style: Style): Style {
        save(load().with(style))
        return load().style
    }

    private inline fun <reified E : Enum<E>> enum(key: String, default: E): E {
        val stored = prefs.string(key) ?: return default
        return enumValues<E>().firstOrNull { it.name.lowercase() == stored } ?: default
    }

    private fun bool(key: String, default: Boolean): Boolean = when (prefs.string(key)) {
        TRUE -> true
        FALSE -> false
        else -> default
    }

    private fun encode(value: Any): String = when (value) {
        is Enum<*> -> value.name.lowercase()
        is List<*> -> value.joinToString(ActiveLanguage.SEPARATOR)
        else -> value.toString()
    }

    companion object {
        /** Read by the keyboard too (languages/R1). */
        const val KEY_LANGUAGES = "enabled_languages"
        const val KEY_THEME = "theme"
        const val KEY_PALETTE = "palette"
        const val KEY_SOUND = "sound"
        const val KEY_VIBRATION = "vibration"
        const val KEY_INTENSITY = "vibration_intensity"
        const val KEY_POPUP = "key_popup"
        const val KEY_HINTS = "key_hints"
        const val KEY_LINEN_TEXTURE = "linen_texture"
        const val KEY_AUTO_CAPS = "auto_capitalization"
        const val KEY_AUTOCORRECT = "autocorrect"
        const val KEY_OFFENSIVE_WORDS = "offensive_words"
        const val KEY_ALWAYS_SUGGESTIONS = "always_suggestions"
        const val KEY_DOUBLE_SPACE = "double_space_period"
        const val KEY_BACK_TO_LETTERS = "back_to_letters"
        const val KEY_NUMBER_ROW = "number_row"
        const val KEY_LONG_PRESS_FIRST = "long_press_first"
        const val KEY_GLIDE_TYPING = "glide_typing"
        const val KEY_CURSOR_GESTURE = "cursor_gesture"
        const val KEY_DELETE_GESTURE = "delete_gesture"
        const val KEY_HEIGHT = "keyboard_height"
        const val KEY_SIDE_MARGIN = "side_margins"
        const val KEY_LONG_PRESS = "long_press_delay"
        const val KEY_LEARNING = PrefsStore.KEY_LEARNING
        const val KEY_CLIPBOARD_HISTORY = "clipboard_history"

        /** A switch turned on, as stored. */
        const val TRUE = "true"
        private const val FALSE = "false"
    }
}
