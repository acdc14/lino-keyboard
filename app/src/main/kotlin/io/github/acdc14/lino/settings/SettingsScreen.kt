package io.github.acdc14.lino.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import io.github.acdc14.lino.R
import io.github.acdc14.lino.ime.ImeFrame
import io.github.acdc14.lino.ime.LongPressDelay
import io.github.acdc14.lino.layout.LongPressFirst
import io.github.acdc14.lino.learning.LearningMode
import io.github.acdc14.lino.theme.Icon as LinoIcon
import io.github.acdc14.lino.theme.IconSize
import io.github.acdc14.lino.theme.RowPitch
import io.github.acdc14.lino.theme.SectionHeader
import io.github.acdc14.lino.theme.SideMargin
import io.github.acdc14.lino.theme.SingleChoiceDialog
import io.github.acdc14.lino.theme.Spacing
import io.github.acdc14.lino.theme.Swatch
import io.github.acdc14.lino.theme.SwitchListItem
import io.github.acdc14.lino.theme.ThemeColors
import io.github.acdc14.lino.theme.ThemeMode
import io.github.acdc14.lino.theme.ValueListItem
import kotlinx.coroutines.launch

/** A language the keyboard has a layout for; [name] in its own language (settings/R5). */
data class LanguageOption(val code: String, val name: String)

/** A palette the user can pick, with its keyboard colors in both modes. */
data class PaletteOption(val id: String, val name: String, val light: ThemeColors, val dark: ThemeColors)

/** What the screens list: available languages and palettes (fakes in tests). */
data class SettingsCatalog(val languages: List<LanguageOption>, val palettes: List<PaletteOption>)

private enum class Page { MAIN, LANGUAGES, STYLE, STYLE_PALETTES, LEARNED, LICENSE, PRIVACY, NOTICES }

internal enum class Choice { THEME, HEIGHT, SIDE_MARGIN, LONG_PRESS, LONG_PRESS_FIRST, SOUND, VIBRATION, INTENSITY, LEARNING }

/** The choices of the style screen: they change the temporary style, not the store (settings/R12). */
private val STYLE_CHOICES = setOf(Choice.THEME, Choice.HEIGHT, Choice.SIDE_MARGIN, Choice.LONG_PRESS_FIRST)

/**
 * The settings (settings/R1): one scrolling main page and its sub-pages. Which page and dialog are
 * open, and the main page's scroll, survive rotation and process death; system back closes them.
 */
@Composable
fun SettingsScreen(
    settings: Settings,
    catalog: SettingsCatalog,
    setup: SetupState,
    dark: Boolean,
    version: String,
    notices: () -> Notices,
    licenseText: (License) -> String,
    /** Lino's copyright notice and license (release/R10). */
    appLicense: () -> String,
    onChange: (Settings) -> Unit,
    onEnable: () -> Unit,
    onChoose: () -> Unit,
    /** The learned words screen's state; null hides its row (learning/R5). */
    learnedWords: LearnedWordsModel? = null,
    onExport: () -> Unit = {},
    /** The style screen's changes (settings/R11). */
    style: StyleEditor,
    /** The drawing's setup; Lino being active comes from [setup] (settings/R13). */
    drawKeyboard: (ImeFrame, Style) -> Unit = { _, _ -> },
    /** The style screen or its palette page is shown, or not: the activity publishes the temporary style meanwhile (settings/R12). */
    onStylePage: (Boolean) -> Unit = {}
) {
    var page by rememberSaveable { mutableStateOf(Page.MAIN) }
    var choice by rememberSaveable { mutableStateOf<Choice?>(null) }
    val mainScroll = rememberScrollState()
    val keyboard = remember { KeyboardReturn() }
    val trial = StyleTrial(setup == SetupState.READY, drawKeyboard)
    val onStyle = page == Page.STYLE || page == Page.STYLE_PALETTES
    DisposableEffect(onStyle) {
        onStylePage(onStyle)
        onDispose { onStylePage(false) }
    }
    if (onStyle) TrackKeyboard(keyboard, dialogOpen = choice != null || page == Page.STYLE_PALETTES)
    val leaveStyle = {
        style.close()
        page = Page.MAIN
    }
    // With the keyboard open, the system's back closes it first; then the screen leaves, asking only with changes (settings/R11).
    BackHandler(enabled = page != Page.MAIN) {
        when {
            page == Page.STYLE_PALETTES -> page = Page.STYLE
            page == Page.STYLE && style.changed -> style.leaving = true
            page == Page.STYLE -> leaveStyle()
            else -> page = Page.MAIN
        }
    }
    when (page) {
        Page.MAIN -> {
            PageScaffold(stringResource(R.string.APP_NAME), onBack = null) { padding ->
                Column(
                    Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(mainScroll)
                        .testTag(MAIN_TAG)
                ) {
                    if (setup != SetupState.READY) SetupCard(setup, onEnable, onChoose)
                    MainSections(settings, catalog, dark, version, learnedWords != null, onChange, open = {
                        if (it == Page.STYLE) style.open(settings.style)
                        page = it
                    }, choose = { choice = it })
                }
            }
        }

        Page.LANGUAGES -> {
            LanguagesPage(settings, catalog, onChange, back = { page = Page.MAIN })
        }

        Page.STYLE -> {
            StylePage(style, catalog, dark, trial, choose = {
                choice = it
            }, openPalettes = { page = Page.STYLE_PALETTES }, leave = leaveStyle, keyboard)
        }

        Page.STYLE_PALETTES -> {
            // Back returns to the style screen and asks nothing (settings/R11).
            PalettesPage(settings.with(style.draft), catalog, dark, { style.change(it.style) }, back = { page = Page.STYLE }) {
                TrialBar(style, trial, keyboard)
            }
        }

        Page.LEARNED -> {
            // Reached only from its row, shown when there is a model.
            learnedWords?.let { model ->
                LearnedWordsPage(model, { code -> catalog.languages.firstOrNull { it.code == code }?.name ?: code }, onExport) {
                    page = Page.MAIN
                }
            }
        }

        Page.LICENSE -> {
            val text = remember { appLicense() }
            TextPage(stringResource(R.string.ABOUT_LICENSE), listOf(TextSection(null, text)), back = { page = Page.MAIN })
        }

        Page.PRIVACY -> {
            TextPage(stringResource(R.string.PRIVACY_NOTICE), privacyNotice(), back = { page = Page.MAIN })
        }

        Page.NOTICES -> {
            NoticesPage(notices, licenseText, back = { page = Page.MAIN })
        }
    }
    choice?.let { c ->
        if (c in STYLE_CHOICES) {
            ChoiceDialog(c, settings.with(style.draft), { style.change(it.style) }, close = { choice = null })
        } else {
            ChoiceDialog(c, settings, onChange, close = { choice = null })
        }
    }
}

@Composable
private fun MainSections(
    settings: Settings,
    catalog: SettingsCatalog,
    dark: Boolean,
    version: String,
    learnedWords: Boolean,
    onChange: (Settings) -> Unit,
    open: (Page) -> Unit,
    choose: (Choice) -> Unit
) {
    SectionHeader(stringResource(R.string.SETTINGS_LANGUAGES))
    val names = settings.languages.map { code -> catalog.languages.firstOrNull { it.code == code }?.name ?: code }
    ValueListItem(
        title = stringResource(R.string.SETTINGS_LANGUAGES_ENABLED),
        value = names.joinToString(LIST_SEPARATOR),
        onClick = { open(Page.LANGUAGES) },
        modifier = Modifier.testTag(LANGUAGES_SUMMARY_TAG),
        supporting = { LanguageSummary(names) }
    )

    SectionHeader(stringResource(R.string.SETTINGS_APPEARANCE))
    val palette = catalog.palettes.firstOrNull { it.id == settings.palette } ?: catalog.palettes.first()
    ValueListItem(
        title = stringResource(R.string.SETTINGS_STYLE),
        value = stringResource(R.string.STYLE_SUMMARY, palette.name, themeLabel(settings.theme)),
        onClick = { open(Page.STYLE) },
        modifier = Modifier.testTag(STYLE_ROW_TAG),
        leading = { Swatch(if (dark) palette.dark else palette.light, selected = false) }
    )

    SectionHeader(stringResource(R.string.SETTINGS_TYPING))
    SwitchListItem(stringResource(R.string.SETTINGS_AUTO_CAPS), settings.autoCaps, { onChange(settings.copy(autoCaps = it)) })
    SwitchListItem(stringResource(R.string.SETTINGS_AUTOCORRECT), settings.autocorrect, { onChange(settings.copy(autocorrect = it)) })
    SwitchListItem(
        stringResource(R.string.SETTINGS_OFFENSIVE_WORDS),
        settings.offensiveWords,
        { onChange(settings.copy(offensiveWords = it)) },
        summary = stringResource(R.string.SETTINGS_OFFENSIVE_WORDS_HINT)
    )
    SwitchListItem(
        stringResource(R.string.SETTINGS_ALWAYS_SUGGESTIONS),
        settings.alwaysSuggestions,
        { onChange(settings.copy(alwaysSuggestions = it)) },
        summary = stringResource(R.string.SETTINGS_ALWAYS_SUGGESTIONS_HINT)
    )
    SwitchListItem(stringResource(R.string.SETTINGS_DOUBLE_SPACE), settings.doubleSpace, { onChange(settings.copy(doubleSpace = it)) })
    SwitchListItem(
        stringResource(R.string.SETTINGS_BACK_TO_LETTERS),
        settings.backToLetters,
        { onChange(settings.copy(backToLetters = it)) },
        summary = stringResource(R.string.SETTINGS_BACK_TO_LETTERS_HINT)
    )
    SwitchListItem(
        stringResource(R.string.SETTINGS_GLIDE_TYPING),
        settings.glideTyping,
        { onChange(settings.copy(glideTyping = it)) },
        summary = stringResource(R.string.SETTINGS_GLIDE_TYPING_HINT)
    )
    SwitchListItem(
        stringResource(R.string.SETTINGS_CURSOR_GESTURE),
        settings.cursorGesture,
        { onChange(settings.copy(cursorGesture = it)) },
        summary = stringResource(R.string.SETTINGS_CURSOR_GESTURE_HINT)
    )
    SwitchListItem(
        stringResource(R.string.SETTINGS_DELETE_GESTURE),
        settings.deleteGesture,
        { onChange(settings.copy(deleteGesture = it)) },
        summary = stringResource(R.string.SETTINGS_DELETE_GESTURE_HINT)
    )
    ValueListItem(stringResource(R.string.SETTINGS_LONG_PRESS), delayLabel(settings.longPressDelay), onClick = {
        choose(Choice.LONG_PRESS)
    })

    SectionHeader(stringResource(R.string.SETTINGS_FEEDBACK))
    ValueListItem(stringResource(R.string.SETTINGS_SOUND), overrideLabel(settings.sound), onClick = { choose(Choice.SOUND) })
    ValueListItem(stringResource(R.string.SETTINGS_VIBRATION), overrideLabel(settings.vibration), onClick = { choose(Choice.VIBRATION) })
    val intensity = intensityLabel(settings.intensity)
    ValueListItem(
        title = stringResource(R.string.SETTINGS_INTENSITY),
        value = intensity,
        onClick = { choose(Choice.INTENSITY) },
        enabled = settings.intensityEnabled,
        supporting = { Text(if (settings.intensityEnabled) intensity else stringResource(R.string.SETTINGS_INTENSITY_HINT)) }
    )

    SectionHeader(stringResource(R.string.SETTINGS_PRIVACY))
    ValueListItem(stringResource(R.string.SETTINGS_LEARN_WORDS), learningLabel(settings.learning), onClick = { choose(Choice.LEARNING) })
    if (learnedWords) {
        ValueListItem(
            title = stringResource(R.string.SETTINGS_LEARNED_WORDS),
            value = stringResource(R.string.SETTINGS_LEARNED_WORDS_SUMMARY),
            onClick = { open(Page.LEARNED) },
            modifier = Modifier.testTag(LEARNED_SUMMARY_TAG)
        )
    }
    SwitchListItem(
        stringResource(R.string.SETTINGS_CLIPBOARD_HISTORY),
        settings.clipboardHistory,
        { onChange(settings.copy(clipboardHistory = it)) },
        summary = stringResource(R.string.SETTINGS_CLIPBOARD_HISTORY_HINT)
    )

    SectionHeader(stringResource(R.string.SETTINGS_ABOUT))
    ListItem(headlineContent = { Text(stringResource(R.string.ABOUT_VERSION)) }, supportingContent = { Text(version) })
    ListItem(
        headlineContent = { Text(stringResource(R.string.ABOUT_AUTHOR)) },
        supportingContent = { Text(stringResource(R.string.ABOUT_AUTHOR_VALUE)) }
    )
    ValueListItem(
        title = stringResource(R.string.ABOUT_LICENSE),
        value = stringResource(R.string.ABOUT_LICENSE_VALUE),
        onClick = { open(Page.LICENSE) }
    )
    ValueListItem(
        title = stringResource(R.string.ABOUT_PRIVACY),
        value = stringResource(R.string.ABOUT_PRIVACY_TEXT),
        onClick = { open(Page.PRIVACY) },
        modifier = Modifier.testTag(PRIVACY_SUMMARY_TAG)
    )
    ValueListItem(
        title = stringResource(R.string.ABOUT_NOTICES),
        value = stringResource(R.string.ABOUT_NOTICES_SUMMARY),
        onClick = { open(Page.NOTICES) }
    )
}

@Composable
private fun SetupCard(setup: SetupState, onEnable: () -> Unit, onChoose: () -> Unit) {
    val app = stringResource(R.string.APP_NAME)
    val enable = setup == SetupState.NOT_ENABLED
    Card(Modifier.fillMaxWidth().padding(Spacing.L.dp).testTag(SETUP_TAG)) {
        Column(Modifier.padding(Spacing.L.dp)) {
            Text(stringResource(R.string.SETTINGS_SETUP), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(if (enable) R.string.SETUP_NOT_ENABLED else R.string.SETUP_NOT_CURRENT, app),
                modifier = Modifier.padding(vertical = Spacing.S.dp)
            )
            Button(onClick = if (enable) onEnable else onChoose) {
                Text(stringResource(if (enable) R.string.SETUP_ENABLE else R.string.SETUP_CHOOSE, app))
            }
        }
    }
}

/** The enabled languages in cycle order on one line; those that don't fit are counted as "+N" (settings/R8). */
@Composable
private fun LanguageSummary(names: List<String>) {
    val style = MaterialTheme.typography.bodyMedium
    val measurer = rememberTextMeasurer()
    val more = names.indices.map { stringResource(R.string.SETTINGS_MORE, it + 1) }
    // ListItem measures intrinsics, which rules out BoxWithConstraints: the width comes after the first layout.
    var width by remember { mutableIntStateOf(Int.MAX_VALUE) }
    val text = remember(names, width, style) { fitNames(names, width, { more[it - 1] }) { measurer.measure(it, style).size.width } }
    Text(text, style = style, maxLines = 1, modifier = Modifier.fillMaxWidth().onSizeChanged { width = it.width })
}

/** The longest "A, B +N" that is at most [width] wide; at least the first name. */
internal fun fitNames(names: List<String>, width: Int, more: (Int) -> String, measure: (String) -> Int): String {
    for (shown in names.size downTo 1) {
        val rest = names.size - shown
        val text = names.take(shown).joinToString(LIST_SEPARATOR) + if (rest > 0) " " + more(rest) else ""
        if (shown == 1 || measure(text) <= width) return text
    }
    return ""
}

@Composable
private fun LanguagesPage(settings: Settings, catalog: SettingsCatalog, onChange: (Settings) -> Unit, back: () -> Unit) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val last = stringResource(R.string.LANGUAGES_LAST)
    // Cycle order: the enabled ones as they cycle, then the rest.
    val rows = settings.languages.mapNotNull { code -> catalog.languages.firstOrNull { it.code == code } } +
        catalog.languages.filter { it.code !in settings.languages }
    PageScaffold(stringResource(R.string.SETTINGS_LANGUAGES), onBack = back, snackbar = snackbar) { padding ->
        LazyColumn(Modifier.fillMaxSize().testTag(LANGUAGES_TAG), contentPadding = padding) {
            items(rows, key = { it.code }) { language ->
                val checked = language.code in settings.languages
                ListItem(
                    headlineContent = { Text(language.name) },
                    leadingContent = { Checkbox(checked = checked, onCheckedChange = null) },
                    modifier =
                        Modifier.toggleable(value = checked, role = Role.Checkbox) {
                            val next = settings.toggleLanguage(language.code)
                            if (next != null) onChange(next) else scope.launch { snackbar.showSnackbar(last) }
                        }
                )
            }
        }
    }
}

@Composable
private fun PalettesPage(
    settings: Settings,
    catalog: SettingsCatalog,
    dark: Boolean,
    onChange: (Settings) -> Unit,
    back: () -> Unit,
    bottomBar: @Composable () -> Unit = {}
) {
    PageScaffold(stringResource(R.string.SETTINGS_PALETTE), onBack = back, bottomBar = bottomBar) { padding ->
        LazyColumn(Modifier.fillMaxSize().testTag(PALETTES_TAG), contentPadding = padding) {
            items(catalog.palettes, key = { it.id }) { palette ->
                val selected = palette.id == settings.palette
                ListItem(
                    headlineContent = { Text(palette.name) },
                    leadingContent = { Swatch(if (dark) palette.dark else palette.light, selected) },
                    modifier = Modifier.selectable(selected = selected, role = Role.RadioButton) {
                        onChange(settings.copy(palette = palette.id))
                    }
                )
            }
        }
    }
}

/** One block of a text page, under an optional heading. */
private data class TextSection(val title: String?, val text: String)

/** A page of plain text: Lino's license and the privacy notice (settings/R6). */
@Composable
private fun TextPage(title: String, sections: List<TextSection>, back: () -> Unit) {
    PageScaffold(title, onBack = back) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            items(sections) { TextBlock(it) }
        }
    }
}

@Composable
private fun TextBlock(section: TextSection) {
    Column(Modifier.padding(Spacing.L.dp)) {
        section.title?.let { Text(it, style = MaterialTheme.typography.titleMedium, modifier = Modifier.semantics { heading() }) }
        Text(section.text, style = MaterialTheme.typography.bodyMedium)
    }
}

/** The privacy notice (release/R6); `PRIVACY.md` carries the same text. */
@Composable
private fun privacyNotice(): List<TextSection> = listOf(
    TextSection(null, stringResource(R.string.PRIVACY_SUMMARY)),
    TextSection(stringResource(R.string.PRIVACY_TYPED_TITLE), stringResource(R.string.PRIVACY_TYPED)),
    TextSection(stringResource(R.string.PRIVACY_STORED_TITLE), stringResource(R.string.PRIVACY_STORED)),
    TextSection(stringResource(R.string.PRIVACY_DELETE_TITLE), stringResource(R.string.PRIVACY_DELETE)),
    TextSection(stringResource(R.string.PRIVACY_RIGHTS_TITLE), stringResource(R.string.PRIVACY_RIGHTS)),
    TextSection(stringResource(R.string.PRIVACY_CONTACT_TITLE), stringResource(R.string.PRIVACY_CONTACT))
)

@Composable
private fun NoticesPage(notices: () -> Notices, licenseText: (License) -> String, back: () -> Unit) {
    val loaded = remember { notices() }
    PageScaffold(stringResource(R.string.ABOUT_NOTICES), onBack = back) { padding ->
        LazyColumn(Modifier.fillMaxSize(), contentPadding = padding) {
            items(loaded.components, key = { it.id }) { component ->
                ListItem(
                    headlineContent = { Text(component.id) },
                    supportingContent = {
                        Column {
                            component.attribution.forEach { Text(it) }
                            Text(loaded.licenses.getValue(component.license).name)
                        }
                    }
                )
            }
            items(loaded.licenses.values.toList(), key = { it.id }) { license ->
                TextBlock(TextSection(license.name, licenseText(license)))
            }
        }
    }
}

@Composable
private fun ChoiceDialog(choice: Choice, settings: Settings, onChange: (Settings) -> Unit, close: () -> Unit) {
    val dismiss = stringResource(R.string.ACTION_CLOSE)

    @Composable
    fun <T> dialog(
        title: Int,
        options: List<T>,
        selected: T,
        label: @Composable (T) -> String,
        hint: (@Composable (T) -> String)? = null,
        update: (T) -> Settings
    ) {
        val labels = options.associateWith { label(it) }
        val hints = hint?.let { h -> options.associateWith { h(it) } }
        SingleChoiceDialog(stringResource(title), options, selected, { labels.getValue(it) }, dismiss, onSelect = {
            onChange(update(it))
            close()
        }, onDismiss = close, hint = hints?.let { it::getValue })
    }
    when (choice) {
        Choice.THEME -> dialog(R.string.SETTINGS_THEME, ThemeMode.entries, settings.theme, { themeLabel(it) }) { settings.copy(theme = it) }

        Choice.HEIGHT -> dialog(R.string.SETTINGS_HEIGHT, RowPitch.entries, settings.height, {
            heightLabel(it)
        }) { settings.copy(height = it) }

        Choice.SIDE_MARGIN -> dialog(R.string.SETTINGS_SIDE_MARGINS, SideMargin.entries, settings.sideMargin, {
            marginLabel(it)
        }) { settings.copy(sideMargin = it) }

        Choice.LONG_PRESS -> {
            dialog(R.string.SETTINGS_LONG_PRESS, LongPressDelay.entries, settings.longPressDelay, { delayLabel(it) }) {
                settings.copy(longPressDelay = it)
            }
        }

        Choice.LONG_PRESS_FIRST -> {
            dialog(R.string.SETTINGS_LONG_PRESS_FIRST, LongPressFirst.entries, settings.longPressFirst, {
                longPressFirstLabel(it)
            }, { longPressFirstHint(it) }) { settings.copy(longPressFirst = it) }
        }

        Choice.SOUND -> dialog(R.string.SETTINGS_SOUND, Override.entries, settings.sound, {
            overrideLabel(it)
        }) { settings.copy(sound = it) }

        Choice.VIBRATION -> {
            dialog(R.string.SETTINGS_VIBRATION, Override.entries, settings.vibration, {
                overrideLabel(it)
            }) { settings.copy(vibration = it) }
        }

        Choice.INTENSITY -> {
            dialog(R.string.SETTINGS_INTENSITY, Intensity.entries, settings.intensity, {
                intensityLabel(it)
            }) { settings.copy(intensity = it) }
        }

        Choice.LEARNING -> {
            dialog(R.string.SETTINGS_LEARN_WORDS, LearningMode.entries, settings.learning, { learningLabel(it) }, { learningHint(it) }) {
                settings.copy(learning = it)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PageScaffold(
    title: String,
    onBack: (() -> Unit)?,
    snackbar: SnackbarHostState? = null,
    actions: @Composable RowScope.() -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(
                                painterResource(LinoIcon.BACK.res),
                                stringResource(R.string.ACTION_BACK),
                                Modifier.size(IconSize.SETTINGS.dp)
                            )
                        }
                    }
                },
                actions = actions
            )
        },
        bottomBar = bottomBar,
        snackbarHost = { snackbar?.let { SnackbarHost(it) } },
        content = content
    )
}

@Composable
private fun learningLabel(mode: LearningMode) = stringResource(
    when (mode) {
        LearningMode.OFF -> R.string.LEARNING_OFF
        LearningMode.MANUAL -> R.string.LEARNING_MANUAL
        LearningMode.AUTOMATIC -> R.string.LEARNING_AUTOMATIC
    }
)

@Composable
private fun learningHint(mode: LearningMode) = stringResource(
    when (mode) {
        LearningMode.OFF -> R.string.LEARNING_OFF_HINT
        LearningMode.MANUAL -> R.string.LEARNING_MANUAL_HINT
        LearningMode.AUTOMATIC -> R.string.LEARNING_AUTOMATIC_HINT
    }
)

@Composable
internal fun themeLabel(mode: ThemeMode) = stringResource(
    when (mode) {
        ThemeMode.SYSTEM -> R.string.THEME_SYSTEM
        ThemeMode.LIGHT -> R.string.THEME_LIGHT
        ThemeMode.DARK -> R.string.THEME_DARK
    }
)

@Composable
internal fun heightLabel(pitch: RowPitch) = stringResource(
    when (pitch) {
        RowPitch.LOW -> R.string.HEIGHT_LOW
        RowPitch.NORMAL -> R.string.HEIGHT_NORMAL
        RowPitch.HIGH -> R.string.HEIGHT_HIGH
    }
)

@Composable
internal fun marginLabel(margin: SideMargin) = stringResource(
    when (margin) {
        SideMargin.NONE -> R.string.SIDE_MARGIN_NONE
        SideMargin.SMALL -> R.string.SIDE_MARGIN_SMALL
        SideMargin.MEDIUM -> R.string.SIDE_MARGIN_MEDIUM
        SideMargin.LARGE -> R.string.SIDE_MARGIN_LARGE
    }
)

@Composable
private fun delayLabel(delay: LongPressDelay) = stringResource(
    when (delay) {
        LongPressDelay.SHORT -> R.string.DELAY_SHORT
        LongPressDelay.NORMAL -> R.string.DELAY_NORMAL
        LongPressDelay.LONG -> R.string.DELAY_LONG
    }
)

@Composable
private fun overrideLabel(value: Override) = stringResource(
    when (value) {
        Override.SYSTEM -> R.string.OVERRIDE_SYSTEM
        Override.ON -> R.string.OVERRIDE_ON
        Override.OFF -> R.string.OVERRIDE_OFF
    }
)

@Composable
internal fun longPressFirstLabel(value: LongPressFirst) = stringResource(
    when (value) {
        LongPressFirst.ACCENTS -> R.string.LONG_PRESS_FIRST_ACCENTS
        LongPressFirst.NUMBERS -> R.string.LONG_PRESS_FIRST_NUMBERS
    }
)

@Composable
private fun longPressFirstHint(value: LongPressFirst) = stringResource(
    when (value) {
        LongPressFirst.ACCENTS -> R.string.LONG_PRESS_FIRST_ACCENTS_HINT
        LongPressFirst.NUMBERS -> R.string.LONG_PRESS_FIRST_NUMBERS_HINT
    }
)

@Composable
private fun intensityLabel(value: Intensity) = stringResource(
    when (value) {
        Intensity.SOFT -> R.string.INTENSITY_SOFT
        Intensity.MEDIUM -> R.string.INTENSITY_MEDIUM
        Intensity.STRONG -> R.string.INTENSITY_STRONG
    }
)

private const val LIST_SEPARATOR = ", "
internal const val MAIN_TAG = "settings_main"
internal const val SETUP_TAG = "settings_setup"
internal const val LANGUAGES_TAG = "settings_languages"
internal const val LANGUAGES_SUMMARY_TAG = "settings_languages_summary"
internal const val PALETTE_SUMMARY_TAG = "settings_palette_summary"
internal const val PALETTES_TAG = "settings_palettes"
internal const val LEARNED_SUMMARY_TAG = "settings_learned_summary"
internal const val PRIVACY_SUMMARY_TAG = "settings_privacy_summary"
