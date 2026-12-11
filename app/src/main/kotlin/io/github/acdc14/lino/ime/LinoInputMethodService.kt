package io.github.acdc14.lino.ime

import android.content.res.Configuration
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.SystemClock
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewConfiguration
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import io.github.acdc14.lino.R
import io.github.acdc14.lino.layout.AssetLayoutSource
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.layout.LayoutRepository
import io.github.acdc14.lino.theme.AndroidTheme
import io.github.acdc14.lino.theme.AssetPaletteSource
import io.github.acdc14.lino.theme.PaletteRepository
import io.github.acdc14.lino.theme.RowPitch
import io.github.acdc14.lino.theme.ShiftState
import io.github.acdc14.lino.theme.ThemeChoice

/** The Lino input method: one [KeyboardView]; text goes out through the [InputConnection]. */
class LinoInputMethodService : InputMethodService() {
    private val palettes by lazy { PaletteRepository(AssetPaletteSource(assets)) }
    internal val layouts by lazy { LayoutRepository(AssetLayoutSource(assets)) }

    /** Tests swap in a fake connection. */
    internal var connection: () -> InputConnection? = { currentInputConnection }

    /** Tests drive time (shift double-tap). */
    internal var clock: () -> Long = SystemClock::uptimeMillis

    /** Tests record what TalkBack would hear. */
    @Suppress("DEPRECATION") // the IME has no focused node to carry a state change: announce directly
    internal var announce: (String) -> Unit = { keyboard?.announceForAccessibility(it) }

    internal val feedback = Feedback(SystemFeedback())

    private val doubleTapTimeout by lazy { ViewConfiguration.getDoubleTapTimeout().toLong() }
    private val shift by lazy { ShiftController(doubleTapTimeout) }

    /** Defaults until 008 makes them settings (editing/R3, R4). */
    internal var autoCapitalize = true
    internal var doubleSpacePeriod = true

    /** When the last key was a space typed after text, else [NEVER]: a second one soon after may become a period. */
    private var lastSpace = NEVER
    private val windowLocation = IntArray(2)

    internal var keyboard: KeyboardView? = null
        private set

    internal var field = FieldInfo.DEFAULT
        private set

    override fun onCreateInputView(): View = KeyboardView(this).also {
        it.onKey = ::onKey
        it.onAlternative = ::onAlternative
        it.onPress = feedback::press
        it.id = R.id.keyboard
        keyboard = it
    }

    /** No extract mode, even in landscape (typing/R11). */
    override fun onEvaluateFullscreenMode() = false

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        field = FieldInfo.from(info)
        if (!restarting) shift.reset()
        lastSpace = NEVER
        // Still the system's touch feedback switch; on API 33+ performHapticFeedback also honours it.
        @Suppress("DEPRECATION")
        feedback.haptics = systemSetting(Settings.System.HAPTIC_FEEDBACK_ENABLED, ON)
        feedback.sounds = systemSetting(Settings.System.SOUND_EFFECTS_ENABLED, OFF)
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
            enterAction = field.action
            if (!restarting) layer = Layer.LETTERS
        }
        updateAutoCaps()
        keyboard?.shift = shift.state
    }

    /** The cursor moved (also after our own edits): auto caps follows it. */
    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        updateAutoCaps()
    }

    /** Only the keys take touches; the popup strip above them lets taps reach the app (typing/R8). */
    override fun onComputeInsets(outInsets: Insets) {
        super.onComputeInsets(outInsets)
        val view = keyboard ?: return
        if (!view.isShown) return
        view.getLocationInWindow(windowLocation)
        val top = windowLocation[1] + view.keyboardTop
        outInsets.contentTopInsets = top
        outInsets.visibleTopInsets = top
        outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_REGION
        outInsets.touchableRegion.set(windowLocation[0], top, windowLocation[0] + view.width, windowLocation[1] + view.height)
    }

    // Typed text is never logged or stored (typing/R13).
    private fun onKey(key: Key) {
        val ic = connection()
        val space = key.type == Key.Type.SPACE
        when (key.type) {
            Key.Type.CHARACTER -> {
                type(ic, if (shift.state == ShiftState.OFF) key.output else key.shiftedOutput)
            }

            Key.Type.SPACE -> {
                space(ic, key.output)
            }

            Key.Type.SHIFT -> {
                val state = shift.tap(clock())
                keyboard?.shift = state
                announce(getString(ANNOUNCEMENTS.getValue(state)))
            }

            Key.Type.DELETE -> {
                ic?.let(Editing::deleteBackward)
            }

            Key.Type.ENTER -> {
                val action = field.action
                if (action == EnterAction.NONE) ic?.commitText("\n", 1) else ic?.performEditorAction(action.imeAction)
            }

            Key.Type.LAYER -> {
                key.target?.let { keyboard?.layer = it }
            }
        }
        if (!space) lastSpace = NEVER
        if (key.type != Key.Type.SHIFT && key.type != Key.Type.LAYER) updateAutoCaps()
    }

    /** A long-press alternative was chosen (editing/R2): typed like a character. */
    private fun onAlternative(text: String) {
        lastSpace = NEVER
        type(connection(), text)
        updateAutoCaps()
    }

    private fun type(ic: InputConnection?, text: String) {
        ic?.commitText(text, 1)
        if (shift.afterCharacter()) keyboard?.shift = shift.state
    }

    /** Double space → period (editing/R4): the second space within the double-tap timeout, after a letter or digit. */
    private fun space(ic: InputConnection?, text: String) {
        val now = clock()
        val period = doubleSpacePeriod && field.doubleSpacePeriod && now - lastSpace <= doubleTapTimeout
        if (ic != null && period && Editing.periodFits(ic.getTextBeforeCursor(PERIOD_LOOKBEHIND, 0))) {
            Editing.spaceToPeriod(ic)
            lastSpace = NEVER
            return
        }
        ic?.commitText(text, 1)
        lastSpace = now
    }

    /** Shift follows the field's caps mode at the cursor (editing/R3). */
    private fun updateAutoCaps() {
        val caps = field.capsMode
        val on = autoCapitalize && caps != 0 && (connection()?.getCursorCapsMode(caps) ?: 0) != 0
        if (shift.auto(on)) keyboard?.shift = shift.state
    }

    private fun systemSetting(name: String, default: Int) = Settings.System.getInt(contentResolver, name, default) != OFF

    private inner class SystemFeedback : FeedbackOutput {
        private val audio by lazy { getSystemService(AudioManager::class.java) }

        override fun vibrate() {
            keyboard?.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        }

        override fun click(type: Key.Type) {
            val effect =
                when (type) {
                    Key.Type.DELETE -> AudioManager.FX_KEYPRESS_DELETE
                    Key.Type.ENTER -> AudioManager.FX_KEYPRESS_RETURN
                    Key.Type.SPACE -> AudioManager.FX_KEYPRESS_SPACEBAR
                    Key.Type.CHARACTER, Key.Type.SHIFT, Key.Type.LAYER -> AudioManager.FX_KEYPRESS_STANDARD
                }
            audio?.playSoundEffect(effect)
        }
    }

    private companion object {
        const val ON = 1
        const val OFF = 0
        const val NEVER = Long.MIN_VALUE / 2

        /** The character before the first space, and that space. */
        const val PERIOD_LOOKBEHIND = 2
        val ANNOUNCEMENTS =
            mapOf(
                ShiftState.OFF to R.string.A11Y_SHIFT_OFF,
                ShiftState.ON to R.string.A11Y_SHIFT_ON,
                ShiftState.CAPS_LOCK to R.string.A11Y_CAPS_LOCK_ON
            )
    }
}
