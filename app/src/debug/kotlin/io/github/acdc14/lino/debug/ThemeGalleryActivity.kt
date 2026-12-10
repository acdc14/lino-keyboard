package io.github.acdc14.lino.debug

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import io.github.acdc14.lino.theme.AndroidTheme
import io.github.acdc14.lino.theme.AssetPaletteSource
import io.github.acdc14.lino.theme.LinoComposeTheme
import io.github.acdc14.lino.theme.PaletteRepository
import io.github.acdc14.lino.theme.PaletteSwatch
import io.github.acdc14.lino.theme.SectionHeader
import io.github.acdc14.lino.theme.SingleChoiceDialog
import io.github.acdc14.lino.theme.SingleChoiceList
import io.github.acdc14.lino.theme.Spacing
import io.github.acdc14.lino.theme.SwitchListItem
import io.github.acdc14.lino.theme.ThemeChoice
import io.github.acdc14.lino.theme.ThemeMode
import io.github.acdc14.lino.theme.ValueListItem

/**
 * Debug-only gallery of every component and state. For captures:
 * `am start -n io.github.acdc14.lino/.debug.ThemeGalleryActivity --es palette lino --es mode dark`.
 */
class ThemeGalleryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val palettes = PaletteRepository(AssetPaletteSource(assets))
        val resolver = AndroidTheme.resolver(this, palettes)
        val startPalette = intent.getStringExtra(EXTRA_PALETTE) ?: ThemeChoice().paletteId
        val startDark = intent.getStringExtra(EXTRA_MODE)?.let { it == MODE_DARK } ?: AndroidTheme.isNight(this)
        val ids = palettes.all.map { it.id } + listOfNotNull(ThemeChoice.DYNAMIC_ID.takeIf { resolver.dynamicAvailable })
        fun name(id: String) = palettes.find(id)?.let { AndroidTheme.paletteName(this, it) } ?: AndroidTheme.dynamicName(this)

        setContent {
            var paletteId by rememberSaveable { mutableStateOf(startPalette) }
            var dark by rememberSaveable { mutableStateOf(startDark) }
            val theme = resolver.resolve(ThemeChoice(if (dark) ThemeMode.DARK else ThemeMode.LIGHT, paletteId), dark)
            LinoComposeTheme(theme) {
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background)
                        .safeDrawingPadding()
                        .verticalScroll(rememberScrollState())
                ) {
                    Controls(ids, paletteId, dark, ::name, { paletteId = it }, { dark = it })
                    AndroidView(
                        factory = { GalleryKeyboardView(it) },
                        update = { it.theme = theme },
                        modifier = Modifier.fillMaxWidth()
                    )
                    SettingsSamples(ids, paletteId, dark, ::name, palettes) { paletteId = it }
                }
            }
        }
    }

    @Composable
    private fun Controls(
        ids: List<String>,
        paletteId: String,
        dark: Boolean,
        name: (String) -> String,
        onPalette: (String) -> Unit,
        onDark: (Boolean) -> Unit
    ) {
        var picking by remember { mutableStateOf(false) }
        ValueListItem(title = "Palette", value = name(paletteId), onClick = { picking = true })
        SingleChoiceSegmentedButtonRow(Modifier.padding(horizontal = Spacing.L.dp)) {
            listOf(false, true).forEachIndexed { i, isDark ->
                SegmentedButton(
                    selected = dark == isDark,
                    onClick = { onDark(isDark) },
                    shape = SegmentedButtonDefaults.itemShape(i, 2)
                ) { Text(if (isDark) "Dark" else "Light") }
            }
        }
        if (picking) {
            SingleChoiceDialog(
                title = "Palette",
                options = ids,
                selected = paletteId,
                label = name,
                dismissLabel = "Close",
                onSelect = {
                    onPalette(it)
                    picking = false
                },
                onDismiss = { picking = false }
            )
        }
    }

    @Composable
    private fun SettingsSamples(
        ids: List<String>,
        paletteId: String,
        dark: Boolean,
        name: (String) -> String,
        palettes: PaletteRepository,
        onPalette: (String) -> Unit
    ) {
        var on by remember { mutableStateOf(true) }
        SectionHeader("Section header")
        SwitchListItem(title = "List item with switch", summary = "Supporting text", checked = on, onCheckedChange = { on = it })
        SwitchListItem(title = "Switch off", checked = !on, onCheckedChange = { on = !it })
        SectionHeader("Palette swatches")
        Row(Modifier.padding(horizontal = Spacing.L.dp)) {
            palettes.all.forEach { palette ->
                val colors = if (dark) palette.dark else palette.light
                PaletteSwatch(colors, name(palette.id), palette.id == paletteId, onClick = { onPalette(palette.id) })
            }
        }
        SectionHeader("Single-choice dialog content")
        Card(Modifier.padding(Spacing.L.dp).fillMaxWidth()) {
            Column(Modifier.padding(Spacing.L.dp)) {
                Text("Palette", style = MaterialTheme.typography.headlineSmall)
                SingleChoiceList(ids, paletteId, name, onPalette)
            }
        }
    }

    private companion object {
        const val EXTRA_PALETTE = "palette"
        const val EXTRA_MODE = "mode"
        const val MODE_DARK = "dark"
    }
}
