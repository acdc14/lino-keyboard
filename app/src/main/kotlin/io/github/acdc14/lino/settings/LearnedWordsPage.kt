package io.github.acdc14.lino.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.acdc14.lino.R
import io.github.acdc14.lino.settings.LearnedWordsModel.Message
import io.github.acdc14.lino.settings.LearnedWordsModel.Status
import io.github.acdc14.lino.theme.Icon as LinoIcon
import io.github.acdc14.lino.theme.IconSize
import io.github.acdc14.lino.theme.Spacing
import kotlinx.coroutines.launch

/**
 * Learned words (learning/R5): count, A–Z list loaded a page at a time as it scrolls, delete one
 * with Undo, Delete all after a confirmation, Export through the system file picker, and how many
 * deleted words are recorded (learning/R8).
 */
@Composable
internal fun LearnedWordsPage(model: LearnedWordsModel, languageName: (String) -> String, onExport: () -> Unit, back: () -> Unit) {
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var confirm by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(model) { model.load() }
    val exported = stringResource(R.string.LEARNED_EXPORTED)
    val exportFailed = stringResource(R.string.LEARNED_EXPORT_FAILED)
    LaunchedEffect(model.message) {
        val message = model.message ?: return@LaunchedEffect
        model.message = null
        scope.launch { snackbar.showSnackbar(if (message == Message.EXPORTED) exported else exportFailed) }
    }
    val any = model.status == Status.READY && (model.total > 0 || model.deleted > 0)
    PageScaffold(
        title = stringResource(R.string.SETTINGS_LEARNED_WORDS),
        onBack = back,
        snackbar = snackbar,
        // Fixed under the list, in thumb reach: the total and both list actions; the title stays one line.
        bottomBar = {
            if (any) {
                Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = Spacing.L.dp, vertical = Spacing.S.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (model.total > 0) {
                                Text(
                                    pluralStringResource(R.plurals.LEARNED_COUNT, model.total, model.total),
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f).testTag(LEARNED_COUNT_TAG)
                                )
                                TextButton(onClick = onExport) { Text(stringResource(R.string.ACTION_EXPORT)) }
                            } else {
                                DeletedCount(model.deleted, Modifier.weight(1f))
                            }
                            TextButton(onClick = { confirm = true }) {
                                Text(stringResource(R.string.LEARNED_DELETE_ALL), color = MaterialTheme.colorScheme.error)
                            }
                        }
                        if (model.total > 0 && model.deleted > 0) DeletedCount(model.deleted, Modifier.fillMaxWidth())
                    }
                }
            }
        }
    ) { padding ->
        val deleted = stringResource(R.string.LEARNED_DELETED)
        val undo = stringResource(R.string.ACTION_UNDO)
        when {
            model.status == Status.LOADING -> Centered(Modifier.padding(padding)) { CircularProgressIndicator() }

            model.status == Status.ERROR -> {
                Centered(Modifier.padding(padding)) {
                    Text(stringResource(R.string.LEARNED_ERROR), textAlign = TextAlign.Center)
                    Button(onClick = model::load, modifier = Modifier.padding(top = Spacing.L.dp)) {
                        Text(stringResource(R.string.ACTION_RETRY))
                    }
                }
            }

            model.total == 0 -> Centered(Modifier.padding(padding)) {
                Text(stringResource(R.string.LEARNED_EMPTY), textAlign = TextAlign.Center)
            }

            else -> {
                LazyColumn(Modifier.fillMaxSize().testTag(LEARNED_TAG), contentPadding = padding) {
                    items(model.words, key = { "${it.language}/${it.word}" }) { word ->
                        ListItem(
                            headlineContent = { Text(word.word) },
                            supportingContent = { Text(languageName(word.language)) },
                            trailingContent = {
                                IconButton(onClick = {
                                    val at = model.delete(word)
                                    scope.launch {
                                        snackbar.currentSnackbarData?.dismiss()
                                        val result = snackbar.showSnackbar(
                                            deleted.format(word.word),
                                            undo,
                                            duration = SnackbarDuration.Long
                                        )
                                        if (result == SnackbarResult.ActionPerformed) model.restore(word, at)
                                    }
                                }) {
                                    Icon(
                                        painterResource(LinoIcon.DELETE_ITEM.res),
                                        stringResource(R.string.A11Y_DELETE_WORD, word.word),
                                        Modifier.size(IconSize.SETTINGS.dp)
                                    )
                                }
                            }
                        )
                    }
                    if (!model.complete) {
                        // Reached when scrolled to the end: the next page loads.
                        item(key = PAGE_END) { LaunchedEffect(model.words.size) { model.loadMore() } }
                    }
                }
            }
        }
    }
    if (confirm) {
        val onlyDeleted = model.total == 0 && model.deleted > 0
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(if (onlyDeleted) R.string.LEARNED_FORGET_DELETED_TITLE else R.string.LEARNED_DELETE_ALL_TITLE)) },
            text = {
                val erased = stringResource(R.string.LEARNED_DELETE_ALL_TEXT)
                Text(
                    when {
                        onlyDeleted -> stringResource(R.string.LEARNED_FORGET_DELETED_TEXT)
                        model.deleted > 0 -> erased + " " + stringResource(R.string.LEARNED_DELETE_ALL_FORGETS)
                        else -> erased
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirm = false
                    model.deleteAll()
                }) { Text(stringResource(R.string.ACTION_DELETE), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.ACTION_CANCEL)) } }
        )
    }
}

/** How many deleted words are recorded, and what for (learning/R8). */
@Composable
private fun DeletedCount(count: Int, modifier: Modifier) {
    Text(
        pluralStringResource(R.plurals.LEARNED_DELETED_COUNT, count, count),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.testTag(LEARNED_DELETED_COUNT_TAG)
    )
}

@Composable
private fun Centered(modifier: Modifier, content: @Composable () -> Unit) {
    Box(modifier.fillMaxSize().padding(Spacing.XL.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) { content() }
    }
}

internal const val LEARNED_TAG = "settings_learned"
internal const val LEARNED_COUNT_TAG = "settings_learned_count"
internal const val LEARNED_DELETED_COUNT_TAG = "settings_learned_deleted_count"
private const val PAGE_END = "page_end"
