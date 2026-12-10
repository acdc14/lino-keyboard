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

    private val shift by lazy { ShiftController(ViewConfiguration.getDoubleTapTimeout().toLong()) }
    private val windowLocation = IntArray(2)

    internal var keyboard: KeyboardView? = null
        private set

    internal var field = FieldInfo.DEFAULT
        private set

    override fun onCreateInputView(): View = KeyboardView(this).also {
        it.onKey = ::onKey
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
            this.shift = this@LinoInputMethodService.shift.state
        }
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
        when (key.type) {
            Key.Type.CHARACTER -> {
                ic?.commitText(if (shift.state == ShiftState.OFF) key.output else key.shiftedOutput, 1)
                if (shift.afterCharacter()) keyboard?.shift = shift.state
            }

            Key.Type.SPACE -> {
                ic?.commitText(key.output, 1)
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
        }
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
                    Key.Type.CHARACTER, Key.Type.SHIFT -> AudioManager.FX_KEYPRESS_STANDARD
                }
            audio?.playSoundEffect(effect)
        }
    }

    private companion object {
        const val ON = 1
        const val OFF = 0
        val ANNOUNCEMENTS =
            mapOf(
                ShiftState.OFF to R.string.A11Y_SHIFT_OFF,
                ShiftState.ON to R.string.A11Y_SHIFT_ON,
                ShiftState.CAPS_LOCK to R.string.A11Y_CAPS_LOCK_ON
            )
    }
}
