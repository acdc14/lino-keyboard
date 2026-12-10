package io.github.acdc14.lino.ime

import android.content.res.Configuration
import android.inputmethodservice.InputMethodService
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import io.github.acdc14.lino.R
import io.github.acdc14.lino.layout.AssetLayoutSource
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.LayoutRepository
import io.github.acdc14.lino.theme.AndroidTheme
import io.github.acdc14.lino.theme.AssetPaletteSource
import io.github.acdc14.lino.theme.PaletteRepository
import io.github.acdc14.lino.theme.RowPitch
import io.github.acdc14.lino.theme.ThemeChoice

/** The Lino input method: one [KeyboardView]; text goes out through the [InputConnection]. */
class LinoInputMethodService : InputMethodService() {
    private val palettes by lazy { PaletteRepository(AssetPaletteSource(assets)) }
    internal val layouts by lazy { LayoutRepository(AssetLayoutSource(assets)) }

    /** Tests swap in a fake connection. */
    internal var connection: () -> InputConnection? = { currentInputConnection }

    internal var keyboard: KeyboardView? = null
        private set

    internal var field = FieldInfo.DEFAULT
        private set

    override fun onCreateInputView(): View = KeyboardView(this).also {
        it.onKey = ::onKey
        it.id = R.id.keyboard
        keyboard = it
    }

    /** No extract mode, even in landscape (typing/R11). */
    override fun onEvaluateFullscreenMode() = false

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        field = FieldInfo.from(info)
        val config = resources.configuration
        keyboard?.apply {
            // Re-resolved on every show: dynamic color follows the wallpaper (decisions.md).
            theme =
                AndroidTheme.resolver(
                    this@LinoInputMethodService,
                    palettes
                ).resolve(ThemeChoice(), AndroidTheme.isNight(this@LinoInputMethodService))
            pitch = if (config.orientation == Configuration.ORIENTATION_LANDSCAPE) RowPitch.LOW else RowPitch.NORMAL
            keyboardLayout = layouts.forLocale(config.locales[0])
        }
    }

    // Typed text is never logged or stored (typing/R13).
    private fun onKey(key: Key) {
        when (key.type) {
            Key.Type.CHARACTER, Key.Type.SPACE -> connection()?.commitText(key.output, 1)

            // Shift, delete and Enter are drawn but inactive until 004.
            Key.Type.SHIFT, Key.Type.DELETE, Key.Type.ENTER -> Unit
        }
    }
}
