package io.github.acdc14.lino.ime

import android.content.res.Configuration
import android.inputmethodservice.InputMethodService
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import io.github.acdc14.lino.R
import io.github.acdc14.lino.language.ActiveLanguage
import io.github.acdc14.lino.layout.AssetLayoutSource
import io.github.acdc14.lino.layout.FieldLayouts
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.layout.Layout
import io.github.acdc14.lino.layout.LayoutRepository
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.settings.AndroidSettings
import io.github.acdc14.lino.settings.Intensity
import io.github.acdc14.lino.settings.Override
import io.github.acdc14.lino.settings.Settings as UserSettings
import io.github.acdc14.lino.settings.SettingsRepository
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
    private val fieldLayouts by lazy { FieldLayouts(AssetLayoutSource(assets, FieldLayouts.DIR)) }

    /** Tests swap in a fake connection. */
    internal var connection: () -> InputConnection? = { currentInputConnection }

    /** Tests drive time (shift double-tap). */
    internal var clock: () -> Long = SystemClock::uptimeMillis

    /** Tests record what TalkBack would hear. */
    @Suppress("DEPRECATION") // the IME has no focused node to carry a state change: announce directly
    internal var announce: (String) -> Unit = { keyboard?.announceForAccessibility(it) }

    internal val feedback = Feedback(SystemFeedback())

    /** Tests record the system keyboard picker instead of opening it. */
    internal var showPicker: () -> Unit = { getSystemService(InputMethodManager::class.java)?.showInputMethodPicker() }

    /** Tests drive touch exploration (languages/R3, R6). */
    internal var touchExploration: () -> Boolean = { accessibilityManager?.isTouchExplorationEnabled == true }

    /** Whether the system asks the keyboard to offer switching to another input method (languages/R6); tests set it. */
    internal var offerSwitching: () -> Boolean = { shouldOfferSwitchingToNextInputMethod() }

    /** The cursor-on-space gesture (gestures/R1); off until 014 adds it, so the language swipe is active (languages/R3). */
    internal var cursorGesture = false

    private val accessibilityManager by lazy { getSystemService(AccessibilityManager::class.java) }
    private val touchExplorationListener = AccessibilityManager.TouchExplorationStateChangeListener { updateLanguageKeys() }
    internal val prefs by lazy { AppPrefs.of(this) }
    internal val settings by lazy { AndroidSettings.repository(this, layouts, palettes) }

    /** The active language; the layout follows it, and from 010 the dictionary (languages/R1). Rebuilt when settings change the enabled list. */
    internal val languages: ActiveLanguage get() = activeLanguage ?: buildLanguages(null).also { activeLanguage = it }
    private var activeLanguage: ActiveLanguage? = null

    /** The settings read at the last show (settings/R4). */
    private var current: UserSettings? = null

    private val doubleTapTimeout by lazy { ViewConfiguration.getDoubleTapTimeout().toLong() }
    private val shift by lazy { ShiftController(doubleTapTimeout) }

    /** When the last key was a space typed after text, else [NEVER]: a second one soon after may become a period. */
    private var lastSpace = NEVER
    private val windowLocation = IntArray(2)

    internal var keyboard: KeyboardView? = null
        private set

    internal var field = FieldInfo.DEFAULT
        private set

    override fun onCreate() {
        super.onCreate()
        accessibilityManager?.addTouchExplorationStateChangeListener(touchExplorationListener)
    }

    override fun onDestroy() {
        accessibilityManager?.removeTouchExplorationStateChangeListener(touchExplorationListener)
        super.onDestroy()
    }

    override fun onCreateInputView(): View = KeyboardView(this).also {
        it.onKey = ::onKey
        it.onAlternative = ::onAlternative
        it.onPress = feedback::press
        it.onHold = { onHold() }
        it.onSpaceSwipe = ::onSpaceSwipe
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
        val user = settings.load().also { current = it }
        if (user.languages != languages.enabled) activeLanguage = buildLanguages(user.languages)
        applyFeedback(user)
        val config = resources.configuration
        // Before the layout, so the keyboard is placed once, globe shown or hidden.
        updateLanguageKeys()
        keyboard?.apply {
            // Re-resolved on every show: dynamic color follows the wallpaper (decisions.md).
            theme =
                AndroidTheme.resolver(
                    this@LinoInputMethodService,
                    palettes
                ).resolve(ThemeChoice(user.theme, user.palette), AndroidTheme.isNight(this@LinoInputMethodService))
            // Landscape keeps the lowest pitch whatever the height setting: the app keeps room above.
            pitch = if (config.orientation == Configuration.ORIENTATION_LANDSCAPE) RowPitch.LOW else user.height
            longPressDelay = user.longPressDelay.ms
            // Swapped here, before the next frame: no stale layout is drawn (field-layouts/R6).
            val shown = fieldLayout(languages.current)
            if (!restarting || shown !== keyboardLayout) layer = Layer.LETTERS
            keyboardLayout = shown
            pressPopups = user.keyPopup && field.policy.keyPopup
            enterAction = field.action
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

            Key.Type.LANGUAGE -> {
                if (languages.enabled.size > 1) languages.cycle(1) else showPicker()
            }

            // Never placed, so never pressed (field-layouts/R2).
            Key.Type.SPACER -> Unit
        }
        if (!space) lastSpace = NEVER
        if (key.type != Key.Type.SHIFT && key.type != Key.Type.LAYER && key.type != Key.Type.LANGUAGE) updateAutoCaps()
    }

    /** Holding the globe, or space while the globe is hidden, opens the system keyboard picker (languages/R2, R6). */
    private fun onHold() {
        lastSpace = NEVER
        showPicker()
    }

    private fun onSpaceSwipe(step: Int) {
        lastSpace = NEVER
        languages.cycle(step)
    }

    /** The enabled languages from settings, or as stored when [enabled] is null (languages/R1). */
    private fun buildLanguages(enabled: List<String>?): ActiveLanguage {
        val list = enabled ?: settings.load().languages
        return ActiveLanguage(list, AndroidSettings.deviceLanguage(this), prefs.string(KEY_LANGUAGE)) {
            prefs.putString(KEY_LANGUAGE, it)
        }.also { it.addListener(::onLanguageChanged) }
    }

    /** Sound and vibration follow the system unless the settings force them (settings/R4). */
    private fun applyFeedback(user: UserSettings) {
        // Still the system's touch feedback switch; on API 33+ performHapticFeedback also honours it.
        @Suppress("DEPRECATION")
        val systemHaptics = systemSetting(Settings.System.HAPTIC_FEEDBACK_ENABLED, ON)
        feedback.haptics = user.vibration.decide(systemHaptics)
        feedback.intensity = user.intensity.takeIf { user.vibration == Override.ON }
        feedback.sounds = user.sound.decide(systemSetting(Settings.System.SOUND_EFFECTS_ENABLED, OFF))
        feedback.forcedSound = user.sound == Override.ON
    }

    private fun Override.decide(system: Boolean) = when (this) {
        Override.SYSTEM -> system
        Override.ON -> true
        Override.OFF -> false
    }

    /** The layout follows the new language, and TalkBack names it (languages/R1, R5). */
    private fun onLanguageChanged(language: String) {
        val layout = layout(language)
        keyboard?.keyboardLayout = fieldLayout(language)
        updateLanguageKeys()
        announce(languageName(layout))
    }

    /**
     * Globe and language swipe (languages/R3, R6). Several languages: the swipe is active unless the cursor
     * gesture or touch exploration is on, and then the globe shows. One language: no swipe, and the globe
     * (which only opens the system picker) shows only while the system asks to offer switching.
     */
    private fun updateLanguageKeys() {
        val view = keyboard ?: return
        val several = languages.enabled.size > 1
        val swipe = several && !cursorGesture && !touchExploration()
        view.languageSwipe = swipe
        view.globeVisible = if (several) !swipe else offerSwitching()
        view.nextLanguage = if (several) layout(languages.peek(1)) else null
    }

    private fun layout(language: String): Layout = layouts.find(language) ?: layouts.fallback

    /** What the focused field shows in [language]: its letters, or a pad (field-layouts/R1). */
    private fun fieldLayout(language: String): Layout = fieldLayouts.select(field.policy, layout(language), current?.numberRow == true)

    private fun languageName(layout: Layout): String = namedString(layout.nameKey) ?: layout.language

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
        val period = current?.doubleSpace != false && field.doubleSpacePeriod && now - lastSpace <= doubleTapTimeout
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
        val on = current?.autoCaps != false && caps != 0 && (connection()?.getCursorCapsMode(caps) ?: 0) != 0
        if (shift.auto(on)) keyboard?.shift = shift.state
    }

    private fun systemSetting(name: String, default: Int) = Settings.System.getInt(contentResolver, name, default) != OFF

    private inner class SystemFeedback : FeedbackOutput {
        private val audio by lazy { getSystemService(AudioManager::class.java) }

        private val vibrator by lazy {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Vibrator::class.java)
            }
        }

        override fun vibrate(intensity: Intensity?) {
            if (intensity == null) {
                keyboard?.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            } else {
                vibrator?.vibrate(VibrationEffect.createPredefined(VIBRATION_EFFECTS.getValue(intensity)))
            }
        }

        override fun click(type: Key.Type, forced: Boolean) {
            val effect =
                when (type) {
                    Key.Type.DELETE -> AudioManager.FX_KEYPRESS_DELETE

                    Key.Type.ENTER -> AudioManager.FX_KEYPRESS_RETURN

                    Key.Type.SPACE -> AudioManager.FX_KEYPRESS_SPACEBAR

                    Key.Type.CHARACTER, Key.Type.SHIFT, Key.Type.LAYER, Key.Type.LANGUAGE, Key.Type.SPACER ->
                        AudioManager.FX_KEYPRESS_STANDARD
                }
            // The volume variant plays even while the system's touch sounds are off.
            if (forced) audio?.playSoundEffect(effect, SYSTEM_VOLUME) else audio?.playSoundEffect(effect)
        }
    }

    internal companion object {
        const val ON = 1
        const val OFF = 0
        const val NEVER = Long.MIN_VALUE / 2
        const val KEY_LANGUAGE = "active_language"

        /** The languages to cycle through, in order, joined by [ActiveLanguage.SEPARATOR]; settings write it (languages/R1). */
        const val KEY_ENABLED = SettingsRepository.KEY_LANGUAGES

        /** [AudioManager.playSoundEffect]: -1 plays at the system stream's volume. */
        const val SYSTEM_VOLUME = -1f

        /** Forced vibration strength → platform effect (settings/R4). */
        val VIBRATION_EFFECTS =
            mapOf(
                Intensity.SOFT to VibrationEffect.EFFECT_TICK,
                Intensity.MEDIUM to VibrationEffect.EFFECT_CLICK,
                Intensity.STRONG to VibrationEffect.EFFECT_HEAVY_CLICK
            )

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
