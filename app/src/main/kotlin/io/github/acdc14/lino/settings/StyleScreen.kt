package io.github.acdc14.lino.settings

import android.content.res.ColorStateList
import android.content.res.Configuration
import android.text.InputType
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.widget.doAfterTextChanged
import io.github.acdc14.lino.R
import io.github.acdc14.lino.ime.ImeFrame
import io.github.acdc14.lino.theme.Spacing
import io.github.acdc14.lino.theme.Swatch
import io.github.acdc14.lino.theme.SwitchListItem
import io.github.acdc14.lino.theme.Touch
import io.github.acdc14.lino.theme.ValueListItem
import kotlinx.coroutines.launch

/** How the style screen and its palette page try the style (settings/R11, R13). */
internal class StyleTrial(
    /** Lino is the active keyboard: a test field; otherwise a drawing. */
    val active: Boolean,
    /** Sets up the drawing for a style. */
    val draw: (ImeFrame, Style) -> Unit
)

/**
 * The style screen (settings/R11): the rows of how the keyboard looks, tried before saving in the
 * test field or the drawing at the bottom. [open] opens a choice dialog or the palette page.
 */
@Composable
internal fun StylePage(
    editor: StyleEditor,
    catalog: SettingsCatalog,
    dark: Boolean,
    trial: StyleTrial,
    choose: (Choice) -> Unit,
    openPalettes: () -> Unit,
    leave: () -> Unit,
    /** A dialog or the palette page is about to hide the keyboard: it comes back after (settings/R11). */
    keyboard: KeyboardReturn
) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val saved = stringResource(R.string.STYLE_SAVED)
    val discarded = stringResource(R.string.STYLE_DISCARDED)
    val undo = stringResource(R.string.ACTION_UNDO)
    val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    PageScaffold(
        stringResource(R.string.STYLE_TITLE),
        onBack = { if (editor.changed) editor.leaving = true else leave() },
        snackbar = snackbar,
        actions = {
            TextButton(onClick = {
                editor.discard()
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    val result = snackbar.showSnackbar(discarded, undo, duration = SnackbarDuration.Short)
                    if (result == SnackbarResult.ActionPerformed) editor.undo()
                }
            }, enabled = editor.changed) { Text(stringResource(R.string.STYLE_DISCARD)) }
            TextButton(onClick = {
                editor.save()
                scope.launch {
                    snackbar.currentSnackbarData?.dismiss()
                    snackbar.showSnackbar(saved)
                }
            }, enabled = editor.changed) { Text(stringResource(R.string.STYLE_SAVE)) }
        },
        bottomBar = { if (trial.active || !landscape) TrialBar(editor, trial, keyboard) }
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .testTag(STYLE_TAG)
        ) {
            // In landscape the drawing scrolls with the rows, first (settings/R13).
            if (!trial.active && landscape) DrawingBlock(editor.draft, trial)
            StyleRows(editor, catalog, dark, choose = {
                keyboard.hide()
                choose(it)
            }, openPalettes = {
                keyboard.hide()
                openPalettes()
            })
        }
    }
    if (editor.leaving) LeaveDialog(editor, leave)
}

@Composable
private fun StyleRows(editor: StyleEditor, catalog: SettingsCatalog, dark: Boolean, choose: (Choice) -> Unit, openPalettes: () -> Unit) {
    val style = editor.draft
    ValueListItem(stringResource(R.string.SETTINGS_THEME), themeLabel(style.theme), onClick = { choose(Choice.THEME) })
    val palette = catalog.palettes.firstOrNull { it.id == style.palette } ?: catalog.palettes.first()
    ValueListItem(
        title = stringResource(R.string.SETTINGS_PALETTE),
        value = palette.name,
        onClick = openPalettes,
        modifier = Modifier.testTag(PALETTE_SUMMARY_TAG),
        leading = { Swatch(if (dark) palette.dark else palette.light, selected = false) }
    )
    SwitchListItem(
        stringResource(R.string.SETTINGS_LINEN_TEXTURE),
        style.linenTexture,
        { editor.change(style.copy(linenTexture = it)) },
        summary = stringResource(R.string.SETTINGS_LINEN_TEXTURE_HINT)
    )
    ValueListItem(stringResource(R.string.SETTINGS_HEIGHT), heightLabel(style.height), onClick = { choose(Choice.HEIGHT) })
    ValueListItem(stringResource(R.string.SETTINGS_SIDE_MARGINS), marginLabel(style.sideMargin), onClick = { choose(Choice.SIDE_MARGIN) })
    SwitchListItem(
        stringResource(R.string.SETTINGS_NUMBER_ROW),
        style.numberRow,
        { editor.change(style.copy(numberRow = it)) },
        summary = stringResource(R.string.SETTINGS_NUMBER_ROW_HINT)
    )
    val first = longPressFirstLabel(style.longPressFirst)
    ValueListItem(
        title = stringResource(R.string.SETTINGS_LONG_PRESS_FIRST),
        value = first,
        onClick = { choose(Choice.LONG_PRESS_FIRST) },
        enabled = style.longPressFirstEnabled,
        supporting = { Text(if (style.longPressFirstEnabled) first else stringResource(R.string.SETTINGS_LONG_PRESS_FIRST_HINT)) }
    )
    SwitchListItem(
        stringResource(R.string.SETTINGS_KEY_HINTS),
        style.keyHints,
        { editor.change(style.copy(keyHints = it)) },
        summary = stringResource(R.string.SETTINGS_KEY_HINTS_HINT)
    )
    SwitchListItem(stringResource(R.string.SETTINGS_KEY_POPUP), style.keyPopup, { editor.change(style.copy(keyPopup = it)) })
}

/** The bottom of the style screen and its palette page: the test field, or the drawing (settings/R11, R13). */
@Composable
internal fun TrialBar(editor: StyleEditor, trial: StyleTrial, keyboard: KeyboardReturn) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().imePadding()) {
            if (trial.active) TestField(editor, keyboard) else DrawingBlock(editor.draft, trial)
        }
    }
}

@Composable
private fun TestField(editor: StyleEditor, keyboard: KeyboardReturn) {
    val placeholder = stringResource(R.string.STYLE_FIELD)
    val colors = MaterialTheme.colorScheme
    val minHeight = with(LocalDensity.current) { Touch.MIN_TARGET.dp.roundToPx() }
    AndroidView(
        factory = { context ->
            EditText(context).apply {
                hint = placeholder
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                maxLines = TEST_FIELD_LINES
                // No learned words or recent emoji from here (settings/R12), and no full-screen editor in landscape.
                imeOptions = EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING or EditorInfo.IME_FLAG_NO_EXTRACT_UI or
                    EditorInfo.IME_FLAG_NO_FULLSCREEN
                privateImeOptions = StyleSession.FIELD_MARKER
                // The text lives in memory only: never in the saved instance state (settings/R12).
                isSaveEnabled = false
                setText(editor.text)
                setSelection(text.length)
                doAfterTextChanged { editor.text = it?.toString().orEmpty() }
                keyboard.attach(this)
            }
        },
        // A platform view: its colors follow the screen's (temporary) theme, not the platform's.
        update = {
            it.minimumHeight = minHeight
            it.setTextColor(colors.onSurface.toArgb())
            it.setHintTextColor(colors.onSurfaceVariant.toArgb())
            it.backgroundTintList = ColorStateList.valueOf(colors.primary.toArgb())
            it.highlightColor = colors.primary.copy(alpha = SELECTION_ALPHA).toArgb()
        },
        onRelease = { keyboard.detach(it) },
        modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.L.dp, vertical = Spacing.S.dp).testTag(TEST_FIELD_TAG)
    )
}

/** The drawing and its line (settings/R13); it takes no touch, and TalkBack reads one label. */
@Composable
private fun DrawingBlock(style: Style, trial: StyleTrial) {
    val label = stringResource(R.string.A11Y_KEYBOARD_DRAWING)
    Column(Modifier.fillMaxWidth()) {
        Text(
            stringResource(R.string.STYLE_DRAWING_HINT),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(horizontal = Spacing.L.dp, vertical = Spacing.S.dp)
        )
        Box(Modifier.fillMaxWidth().testTag(DRAWING_TAG).clearAndSetSemantics { contentDescription = label }) {
            AndroidView(
                factory = { ImeFrame(it).apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS } },
                update = { trial.draw(it, style) },
                modifier = Modifier.fillMaxWidth()
            )
            // On top of the keys, so no touch reaches them; it consumes nothing, so a drag still scrolls the list (landscape).
            Box(
                Modifier.matchParentSize().pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent()
                    }
                }
            )
        }
    }
}

@Composable
private fun LeaveDialog(editor: StyleEditor, leave: () -> Unit) {
    val keep = { editor.leaving = false }
    AlertDialog(
        onDismissRequest = keep,
        title = { Text(stringResource(R.string.STYLE_LEAVE_TITLE)) },
        text = { Text(stringResource(R.string.STYLE_LEAVE_TEXT)) },
        confirmButton = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Spacing.XS.dp)) {
                TextButton(onClick = {
                    editor.save()
                    leave()
                }) { Text(stringResource(R.string.STYLE_SAVE)) }
                TextButton(onClick = leave) { Text(stringResource(R.string.STYLE_DISCARD)) }
                TextButton(onClick = keep) { Text(stringResource(R.string.STYLE_KEEP_EDITING)) }
            }
        }
    )
}

/**
 * Brings the keyboard back to the test field after a dialog or the palette page hid it
 * (settings/R11): [hide] notes whether it was open, and the field shows it again once its window
 * has the focus back.
 */
internal class KeyboardReturn {
    private var field: EditText? = null
    private var reopen = false

    /** Read from the composition: whether the keyboard is open now. */
    var open by mutableStateOf(false)

    fun hide() {
        reopen = open
    }

    fun attach(edit: EditText) {
        field = edit
        if (reopen) showWhenFocused(edit)
    }

    fun detach(edit: EditText) {
        if (field === edit) field = null
    }

    /** The dialog is gone: the field shows the keyboard again if it had it. */
    fun restore() {
        field?.let { if (reopen) showWhenFocused(it) }
    }

    private fun showWhenFocused(edit: EditText) {
        reopen = false
        val show = {
            edit.requestFocus()
            edit.context.getSystemService(InputMethodManager::class.java)?.showSoftInput(edit, 0)
        }
        if (edit.hasWindowFocus()) {
            edit.post { show() }
            return
        }
        edit.viewTreeObserver.addOnWindowFocusChangeListener(
            object : android.view.ViewTreeObserver.OnWindowFocusChangeListener {
                override fun onWindowFocusChanged(hasFocus: Boolean) {
                    if (!hasFocus) return
                    edit.viewTreeObserver.removeOnWindowFocusChangeListener(this)
                    edit.post { show() }
                }
            }
        )
    }
}

/** Follows the keyboard's visibility into [keyboard], and gives it back when [dialogOpen] ends. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun TrackKeyboard(keyboard: KeyboardReturn, dialogOpen: Boolean) {
    val visible = WindowInsets.isImeVisible
    LaunchedEffect(visible) { keyboard.open = visible }
    LaunchedEffect(dialogOpen) { if (!dialogOpen) keyboard.restore() }
}

private const val TEST_FIELD_LINES = 3

/** The selected text's fill, the accent faded like the platform's default. */
private const val SELECTION_ALPHA = 0.4f

internal const val STYLE_TAG = "settings_style"
internal const val STYLE_ROW_TAG = "settings_style_row"
internal const val TEST_FIELD_TAG = "settings_style_field"
internal const val DRAWING_TAG = "settings_style_drawing"
