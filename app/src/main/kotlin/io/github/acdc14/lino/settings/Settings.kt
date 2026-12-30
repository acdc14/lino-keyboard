package io.github.acdc14.lino.settings

import io.github.acdc14.lino.ime.LongPressDelay
import io.github.acdc14.lino.layout.LongPressFirst
import io.github.acdc14.lino.learning.LearningMode
import io.github.acdc14.lino.theme.Palette
import io.github.acdc14.lino.theme.RowPitch
import io.github.acdc14.lino.theme.SideMargin
import io.github.acdc14.lino.theme.ThemeMode

/** A feedback switch: follow the system setting, or force it on or off (settings/R3). */
enum class Override { SYSTEM, ON, OFF }

/** Vibration strength while vibration is forced on: the platform's tick, click and heavy click effects (settings/R4). */
enum class Intensity { SOFT, MEDIUM, STRONG }

/** Every user setting (settings/R3); the defaults are the table's. */
data class Settings(
    /** Enabled languages in cycle order; never empty. */
    val languages: List<String>,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val palette: String = Palette.LINO_ID,
    /** The weave behind the keys (theme/R8). */
    val linenTexture: Boolean = true,
    val sound: Override = Override.SYSTEM,
    val vibration: Override = Override.SYSTEM,
    val intensity: Intensity = Intensity.MEDIUM,
    val keyPopup: Boolean = true,
    /** The corner hints of the keys (editing/R9). */
    val keyHints: Boolean = true,
    val autoCaps: Boolean = true,
    val autocorrect: Boolean = false,
    val offensiveWords: Boolean = false,
    /** Also where the app asks for none (suggestions/R14). */
    val alwaysSuggestions: Boolean = false,
    val doubleSpace: Boolean = true,
    val backToLetters: Boolean = true,
    val numberRow: Boolean = false,
    /** Only without the number row (editing/R8). */
    val longPressFirst: LongPressFirst = LongPressFirst.ACCENTS,
    val glideTyping: Boolean = true,
    val cursorGesture: Boolean = true,
    val deleteGesture: Boolean = false,
    val height: RowPitch = RowPitch.NORMAL,
    /** Portrait only (typing/R17). */
    val sideMargin: SideMargin = SideMargin.NONE,
    val longPressDelay: LongPressDelay = LongPressDelay.NORMAL,
    /** Off by default: nothing is learned until the user opts in (learning/R1). */
    val learning: LearningMode = LearningMode.OFF,
    /** Off by default: nothing copied is read until the user opts in (clipboard/R1). */
    val clipboardHistory: Boolean = false
) {
    init {
        require(languages.isNotEmpty()) { "no enabled language" }
    }

    /** Intensity only applies while vibration is forced on (settings/R3 AC5). */
    val intensityEnabled: Boolean get() = vibration == Override.ON

    /** The digits are on long-press only while the number row is off (settings/R3). */
    val longPressFirstEnabled: Boolean get() = !numberRow

    /**
     * [language] switched on or off; on adds it at the end of the cycle. Null when it is the last
     * enabled one: at least one language stays enabled (settings/R3 AC3).
     */
    fun toggleLanguage(language: String): Settings? = when {
        language !in languages -> copy(languages = languages + language)
        languages.size == 1 -> null
        else -> copy(languages = languages - language)
    }
}

/** What the style screen holds (settings/R11): saved together, and tried before saving (settings/R12). */
data class Style(
    val theme: ThemeMode,
    val palette: String,
    val height: RowPitch,
    val sideMargin: SideMargin,
    val numberRow: Boolean,
    val longPressFirst: LongPressFirst,
    val keyHints: Boolean,
    val keyPopup: Boolean,
    val linenTexture: Boolean
) {
    /** The digits are on long-press only while the number row is off (settings/R3). */
    val longPressFirstEnabled: Boolean get() = !numberRow
}

val Settings.style: Style get() = Style(theme, palette, height, sideMargin, numberRow, longPressFirst, keyHints, keyPopup, linenTexture)

/** These settings with [style]'s values in place of their own. */
fun Settings.with(style: Style): Settings = copy(
    theme = style.theme,
    palette = style.palette,
    height = style.height,
    sideMargin = style.sideMargin,
    numberRow = style.numberRow,
    longPressFirst = style.longPressFirst,
    keyHints = style.keyHints,
    keyPopup = style.keyPopup,
    linenTexture = style.linenTexture
)
