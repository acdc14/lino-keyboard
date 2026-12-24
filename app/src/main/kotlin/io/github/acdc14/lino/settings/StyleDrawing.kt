package io.github.acdc14.lino.settings

import android.content.Context
import android.content.res.Configuration
import io.github.acdc14.lino.field.FieldPolicy
import io.github.acdc14.lino.ime.ImeFrame
import io.github.acdc14.lino.layout.AssetLayoutSource
import io.github.acdc14.lino.layout.FieldLayouts
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.layout.LayoutRepository
import io.github.acdc14.lino.theme.AndroidTheme
import io.github.acdc14.lino.theme.PaletteCatalog
import io.github.acdc14.lino.theme.RowPitch
import io.github.acdc14.lino.theme.SideMargin
import io.github.acdc14.lino.theme.ThemeChoice

/**
 * The keyboard drawing (settings/R13): the letters page of [language] as Lino shows it in a text
 * field with [style], strip included. Landscape keeps the 48 dp pitch and no side margins, as the
 * keyboard does (typing/R11, R17).
 */
class StyleDrawing(private val context: Context, private val layouts: LayoutRepository, palettes: PaletteCatalog) {
    private val fieldLayouts by lazy { FieldLayouts(AssetLayoutSource(context.assets, FieldLayouts.DIR)) }
    private val resolver = AndroidTheme.resolver(context, palettes)

    fun draw(frame: ImeFrame, style: Style, language: String) {
        val landscape = context.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        val letters = layouts.find(language) ?: layouts.fallback
        frame.suggestions = true
        frame.theme = resolver.resolve(ThemeChoice(style.theme, style.palette, style.linenTexture), AndroidTheme.isNight(context))
        frame.sideMargin = if (landscape) SideMargin.NONE else style.sideMargin
        frame.keyboard.apply {
            pitch = if (landscape) RowPitch.LOW else style.height
            keyboardLayout = fieldLayouts.select(FieldPolicy.DEFAULT, letters, style.numberRow, style.longPressFirst)
            layer = Layer.LETTERS
            showHints = style.keyHints
        }
    }
}
