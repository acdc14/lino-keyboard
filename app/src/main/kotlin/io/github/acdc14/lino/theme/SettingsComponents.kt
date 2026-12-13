package io.github.acdc14.lino.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.acdc14.lino.theme.Icon as LinoIcon

private val MIN_TOUCH = Touch.MIN_TARGET.dp
private val SWATCH = Touch.SWATCH.dp

@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = Spacing.L.dp, end = Spacing.L.dp, top = Spacing.XL.dp, bottom = Spacing.S.dp)
    )
}

@Composable
fun SwitchListItem(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    summary: String? = null
) {
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = summary?.let { { Text(it) } },
        trailingContent = { Switch(checked = checked, onCheckedChange = null) },
        modifier = modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
    )
}

/** A summary row: title plus the current value, opening its own picker. Disabled rows are dimmed and take no taps. */
@Composable
fun ValueListItem(
    title: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    supporting: (@Composable () -> Unit)? = null
) {
    val colors =
        if (enabled) {
            ListItemDefaults.colors()
        } else {
            val dim = MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ALPHA)
            ListItemDefaults.colors(headlineColor = dim, supportingColor = dim)
        }
    ListItem(
        headlineContent = { Text(title) },
        supportingContent = supporting ?: { Text(value) },
        leadingContent = leading,
        colors = colors,
        modifier = modifier.selectable(selected = false, enabled = enabled, role = Role.Button, onClick = onClick)
    )
}

@Composable
fun <T> SingleChoiceList(options: List<T>, selected: T, label: (T) -> String, onSelect: (T) -> Unit, hint: ((T) -> String)? = null) {
    Column(Modifier.selectableGroup()) {
        options.forEach { option ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .heightIn(min = MIN_TOUCH)
                        .selectable(selected = option == selected, role = Role.RadioButton, onClick = { onSelect(option) })
            ) {
                RadioButton(selected = option == selected, onClick = null)
                Column(Modifier.padding(start = Spacing.L.dp, top = Spacing.S.dp, bottom = Spacing.S.dp)) {
                    Text(label(option))
                    hint?.let {
                        Text(it(option), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
fun <T> SingleChoiceDialog(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    dismissLabel: String,
    onSelect: (T) -> Unit,
    onDismiss: () -> Unit,
    /** A line under each option saying what it does. */
    hint: ((T) -> String)? = null
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { SingleChoiceList(options, selected, label, onSelect, hint) },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismissLabel) } }
    )
}

/**
 * A palette swatch: keyboard background ring around the accent. Selected shows a check mark,
 * so selection never relies on color alone.
 */
@Composable
fun PaletteSwatch(colors: ThemeColors, name: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Swatch(
        colors,
        selected,
        modifier
            .size(MIN_TOUCH)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name }
            .padding((MIN_TOUCH - SWATCH) / 2)
    )
}

/** The swatch drawing alone, for rows that carry the palette's name and the touch target themselves. */
@Composable
fun Swatch(colors: ThemeColors, selected: Boolean, modifier: Modifier = Modifier) {
    val ring = Color(colors[ColorRole.KEYBOARD_BACKGROUND])
    val accent = Color(colors[ColorRole.ACCENT])
    val check = Color(colors[ColorRole.ON_ACCENT])
    val outline = MaterialTheme.colorScheme.outline
    Box(modifier.size(SWATCH), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(SWATCH)) {
            val r = size.minDimension / 2
            drawCircle(ring, r)
            drawCircle(outline, r, style = Stroke(1.dp.toPx()))
            drawCircle(accent, r * ACCENT_FRACTION)
        }
        // The set's check on the accent disc (theme/R12), tinted onAccent.
        if (selected) Icon(painterResource(LinoIcon.CHECK.res), null, Modifier.size(IconSize.SETTINGS.dp), tint = check)
    }
}

private const val ACCENT_FRACTION = 0.62f

/** M3's disabled content opacity. */
private const val DISABLED_ALPHA = 0.38f
