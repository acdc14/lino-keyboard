package io.github.acdc14.lino.ime

import android.app.KeyguardManager
import android.content.ClipboardManager
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.graphics.Paint
import android.icu.text.BreakIterator
import android.inputmethodservice.InputMethodService
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.LocaleList
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import android.util.Log
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.accessibility.AccessibilityManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputMethodManager
import io.github.acdc14.lino.R
import io.github.acdc14.lino.clipboard.AndroidClips
import io.github.acdc14.lino.clipboard.ClipboardCapture
import io.github.acdc14.lino.clipboard.ClipboardHistory
import io.github.acdc14.lino.clipboard.FocusLog
import io.github.acdc14.lino.clipboard.InsertedWords
import io.github.acdc14.lino.clipboard.SystemClips
import io.github.acdc14.lino.dictionary.Dictionary
import io.github.acdc14.lino.emoji.EmojiAsset
import io.github.acdc14.lino.emoji.EmojiCatalog
import io.github.acdc14.lino.emoji.EmojiMatcher
import io.github.acdc14.lino.emoji.EmojiRecents
import io.github.acdc14.lino.emoji.EmojiSearch
import io.github.acdc14.lino.emoji.EmojiSearchBar
import io.github.acdc14.lino.field.FieldPolicy
import io.github.acdc14.lino.gestures.AddressParts
import io.github.acdc14.lino.gestures.Gestures
import io.github.acdc14.lino.glide.GlideEngine
import io.github.acdc14.lino.glide.GlideKeys
import io.github.acdc14.lino.glide.GlideWait
import io.github.acdc14.lino.glide.Stroke
import io.github.acdc14.lino.language.ActiveLanguage
import io.github.acdc14.lino.layout.AssetLayoutSource
import io.github.acdc14.lino.layout.Currencies
import io.github.acdc14.lino.layout.FieldLayouts
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.KeyNeighbours
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.layout.Layout
import io.github.acdc14.lino.layout.LayoutRepository
import io.github.acdc14.lino.layout.LayoutSource
import io.github.acdc14.lino.layout.LongPressFirst
import io.github.acdc14.lino.layout.Shortcut
import io.github.acdc14.lino.learning.LearnedStore
import io.github.acdc14.lino.learning.LearnedWordsDatabase
import io.github.acdc14.lino.learning.LearningMode
import io.github.acdc14.lino.learning.RoomLearnedWords
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.settings.AndroidSettings
import io.github.acdc14.lino.settings.Intensity
import io.github.acdc14.lino.settings.Override
import io.github.acdc14.lino.settings.Settings as UserSettings
import io.github.acdc14.lino.settings.SettingsActivity
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.settings.StyleSession
import io.github.acdc14.lino.settings.with
import io.github.acdc14.lino.suggest.AddState
import io.github.acdc14.lino.suggest.SuggestionEngine
import io.github.acdc14.lino.suggest.Words
import io.github.acdc14.lino.theme.AndroidTheme
import io.github.acdc14.lino.theme.AssetPaletteSource
import io.github.acdc14.lino.theme.DockSide
import io.github.acdc14.lino.theme.PaletteRepository
import io.github.acdc14.lino.theme.RowPitch
import io.github.acdc14.lino.theme.ShiftState
import io.github.acdc14.lino.theme.SideMargin
import io.github.acdc14.lino.theme.ThemeChoice
import java.io.IOException
import java.util.concurrent.Executor
import java.util.concurrent.Executors
import kotlin.math.abs

/** The Lino input method: one [KeyboardView]; text goes out through the [InputConnection]. */
class LinoInputMethodService : InputMethodService() {
    private val palettes by lazy { PaletteRepository(AssetPaletteSource(assets)) }

    /** Where the languages' layouts come from; tests count and block its reads (typing/R12). */
    internal var layoutSource: () -> LayoutSource = { AssetLayoutSource(assets) }
    internal val layouts by lazy { LayoutRepository(layoutSource()) }
    private val fieldLayouts by lazy { FieldLayouts(AssetLayoutSource(assets, FieldLayouts.DIR)) }
    private val currencies by lazy { Currencies(::readCurrencyTable) }

    /** The device region (first system locale's country, not the app's UI language) decides the currency key (editing/R5); tests set it. */
    internal var region: () -> String? = { Resources.getSystem().configuration.locales[0]?.country }

    /** The region read at the last show. */
    private var shownRegion: String? = null

    /** Whether the device is locked: the settings shortcut is then not offered (editing/R6); tests set it. */
    internal var keyguardLocked: () -> Boolean = { getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true }

    /** Tests swap in a fake connection. */
    internal var connection: () -> InputConnection? = { currentInputConnection }

    /** Where the field's cursor is, ahead of the app's reports (typing/R18, gestures/R1, R2). */
    private val cursor = ExpectedCursor()

    /** The editor the cursor was last reset for. */
    private var cursorInfo: EditorInfo? = null

    /** The keyboard is shown in [field]; hidden, another field may have the focus (suggestions/R7). */
    private var started = false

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

    /** A private audio output (headset, headphones, hearing aid) is connected: password keys may be spoken (typing/R10). */
    internal var headset: () -> Boolean = ::privateAudioOutput

    /** Listened to only while a password field is open; tests fake it. */
    internal val outputs: AudioOutputs by lazy { newOutputs() }
    internal var newOutputs: () -> AudioOutputs = { AndroidAudioOutputs(getSystemService(AudioManager::class.java)) }

    /** The headphones hint was announced in this password field (typing/R10). */
    private var hinted = false

    /** The system's Back (emoji/R2); null before Android 13, where it comes as a key. Tests fake it. */
    internal var backSource: () -> BackSource? = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) WindowBack { window?.onBackInvokedDispatcher } else null
    }
    private val panelBack = PanelBack({ backSource() }, ::onPanelBack)

    private val accessibilityManager by lazy { getSystemService(AccessibilityManager::class.java) }
    private val touchExplorationListener = AccessibilityManager.TouchExplorationStateChangeListener { updateGestures() }
    internal val prefs by lazy { AppPrefs.of(this) }

    /** The phone's languages (languages/R1). Tests give their own. */
    internal var phoneLocales: () -> LocaleList? = { AndroidSettings.phoneLocales(this) }

    internal val settings by lazy { AndroidSettings.repository(this, layouts, palettes) { phoneLocales() } }

    private val oneHanded by lazy { OneHandedMode(prefs::string, prefs::putString) }

    /** The system clipboard (clipboard/R1); tests fake it. */
    internal var clips: () -> SystemClips = { AndroidClips(getSystemService(ClipboardManager::class.java)) }

    /** Time since boot, sleep included, and the date the system stamps clips with; tests drive both. */
    internal var elapsed: () -> Long = SystemClock::elapsedRealtime
    internal var wallClock: () -> Long = System::currentTimeMillis

    /** The texts copied lately (clipboard/R2). */
    private val history by lazy { ClipboardHistory.of(this) }
    private val focusLog by lazy { FocusLog { elapsed() } }
    private val capture by lazy { ClipboardCapture(clips(), history, focusLog, { elapsed() }, { wallClock() }, { keyguardLocked() }) }

    /** Turned off, it stops at once; turned on, it starts at the next show (settings/R4). */
    private val clipboardSetting: (String) -> Unit = { if (it != SettingsRepository.TRUE) stopCapture() }

    /** The active language; the layout follows it, and from 010 the dictionary (languages/R1). Rebuilt when settings change the enabled list. */
    internal val languages: ActiveLanguage get() = activeLanguage ?: buildLanguages(null).also { activeLanguage = it }
    private var activeLanguage: ActiveLanguage? = null

    /** The settings read at the last show (settings/R4), with the temporary style in the style screen's test field (settings/R12). */
    private var current: UserSettings? = null

    /** The uid of the app whose field is bound, as the system reports it; tests fake it. */
    internal var callerUid: () -> Int = { currentInputBinding?.uid ?: -1 }

    /** The keyboard is open for the style screen's test field (settings/R12). */
    private var testField = false

    private val temporaryStyle: () -> Unit = ::onTemporaryStyle

    private val doubleTapTimeout by lazy { ViewConfiguration.getDoubleTapTimeout().toLong() }
    private val shift by lazy { ShiftController(doubleTapTimeout) }

    /** When the last key was a space typed after text, else [NEVER]: a second one soon after may become a period. */
    private var lastSpace = NEVER
    private val windowLocation = IntArray(2)

    internal var keyboard: KeyboardView? = null
        private set

    internal var frame: ImeFrame? = null
        private set

    /** Loads the emoji catalog off the main thread (emoji/R6); tests run it when they choose. */
    internal var emojiLoader: Executor = Executor { EMOJI_THREAD.execute(it) }

    /** Where the emoji list and names are read from; tests fake it. Called on the loader thread. */
    internal var emojiSource: () -> LayoutSource = { AssetLayoutSource(assets, EmojiAsset.DIR) }

    /** Whether the device font draws an emoji (emoji/R1); tests fake it. Called on the loader thread. */
    internal var emojiRenderable: (String) -> Boolean = { Paint().hasGlyph(it) }

    /** Loads the dictionary and runs lookups off the main thread (suggestions/R3, R6); tests run it when they choose. */
    internal var suggestionLoader: Executor = Executor { SUGGEST_THREAD.execute(it) }

    /** Recognizes glides, apart from the suggestions: they don't wait while its word index is built (glide/R2). */
    internal var glideLoader: Executor = Executor { GLIDE_THREAD.execute(it) }

    /** A language's dictionary asset, null when missing; tests fake it. Called on the loader thread. */
    internal var dictionarySource: (String) -> ByteArray? = ::dictionaryBytes

    /** Where learned words are kept (learning/R4); tests fake it. Read when the engine is first used. */
    internal var learnedStore: () -> LearnedStore = { RoomLearnedWords(LearnedWordsDatabase.get(this).words()) }

    /** Completions for the active language (suggestions/R3), shown in the strip (suggestions/R5). */
    internal val suggestions by lazy {
        SuggestionEngine(
            { dictionarySource(it) },
            suggestionLoader,
            { mainHandler.post(it) },
            onError = { language, error -> Log.w(TAG, "dictionary $language rejected: $error") },
            store = learnedStore(),
            // The exception type only: its message may quote a word (learning/R4).
            onStoreError = { Log.w(TAG, "learned words unavailable: ${it.javaClass.simpleName}") }
        )
    }

    /**
     * The word just ended by a separator, learned once the next action shows it wasn't undone: a
     * delete right after drops it (learning/R2). Memory only.
     */
    private var toLearn: String? = null

    /** The current word, while it is the one just added by hand: the strip shows its check (learning/R6). */
    private var added: String? = null

    /** The word a space just ended, as committed: its emoji stays offered until the next key or cursor move (suggestions/R8). Memory only. */
    private var justTyped: String? = null

    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    /** The word being typed, as composing text (suggestions/R7). */
    internal val word = CurrentWord(::onWordChanged)
    private var emojiCatalog: EmojiCatalog? = null
    private var emojiLoading = false

    /** The last load failed: the next one waits for the panel to open or the keyboard to show again (emoji/R6). */
    private var emojiFailed = false
    private var emojiSearch: EmojiSearch? = null
    internal val recents by lazy { EmojiRecents({ prefs.string(EmojiRecents.KEY) }, { prefs.putString(EmojiRecents.KEY, it) }) }

    /** The emoji search query; it never leaves the keyboard (emoji/R3). */
    private var query = ""

    /** Each language's neighbouring keys, read from its layout once (suggestions/R12). */
    private val keyNeighbours = HashMap<String, KeyNeighbours>()

    /** The current word's autocorrection as the last lookup found it (autocorrect/R2); memory only. */
    private var pending: Pair<String, String>? = null

    /** The correction just applied, undone by the next delete (autocorrect/R3). */
    private var undo: Correction? = null

    /** Where the delete gesture started and the text before it; null when none is running (gestures/R2). */
    private var deleteAnchor = -1
    private var deleteEnd = -1
    private var deleteBefore: CharSequence = ""

    /** What was typed on the symbols pages, for the automatic return to the letters (editing/R7). */
    private val backToLetters = BackToLetters()

    /** Words whose correction was undone in this field; never corrected again until focus changes (autocorrect/R3). */
    private val rejected = HashSet<String>()

    /** Words inserted from the clipboard panel in this field: never learned or corrected (clipboard/R3). */
    private val insertedWords = InsertedWords()
    private val settleWord = Runnable { editor()?.let(word::settle) }

    /** Finds the word a stroke draws, with the suggestions' dictionary (glide/R1, R2). */
    private val glide by lazy { GlideEngine({ suggestions.glideWords() }, glideLoader, { mainHandler.post(it) }) }
    private val glideWait =
        GlideWait({ task, ms -> mainHandler.postDelayed(task, ms) }, { mainHandler.removeCallbacks(it) }) { glide.cancel() }

    /** The letters as last placed, to get ready for. */
    private var glideKeys: GlideKeys? = null

    /** The language whose dictionary [glide] may hold. */
    private var glideLanguage: String? = null

    /** The current word while it is as a glide wrote it (glide/R4); memory only. */
    private var glided: Glided? = null

    /** The glide just written, whole word and space, goes with the next delete (glide/R4). */
    private var undoGlide: Glided? = null

    /** The word the cursor is inside of, shown in the strip; in memory only, while the cursor is there (suggestions/R13). */
    private var inside: Words.Around? = null

    internal var field = FieldInfo.DEFAULT
        private set

    override fun onCreate() {
        super.onCreate()
        accessibilityManager?.addTouchExplorationStateChangeListener(touchExplorationListener)
    }

    /** Called with the keyboard hidden too: the field with the focus decides whether its copies are kept (clipboard/R1). */
    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        val saved = settings.load()
        dropGlide(sameField = restarting && FieldInfo.from(attribute, saved.alwaysSuggestions).policy.glide)
        focusLog.focus(attribute == null || FieldPolicy.keepsCopies(attribute.inputType, attribute.imeOptions))
        if (saved.clipboardHistory) startCapture()
    }

    override fun onFinishInput() {
        super.onFinishInput()
        focusLog.focus(safe = true)
    }

    override fun onDestroy() {
        started = false
        dropGlide()
        panelBack.open = false
        outputs.stop()
        glide.release()
        accessibilityManager?.removeTouchExplorationStateChangeListener(touchExplorationListener)
        StyleSession.stopListening(temporaryStyle)
        stopCapture()
        super.onDestroy()
    }

    override fun onCreateInputView(): View = ImeFrame(this).also { f ->
        f.keyboard.apply {
            // While a glide's word is looked for, what the fingers do next waits for it (glide/R3).
            onKey = { key -> glideWait.then { this@LinoInputMethodService.onKey(key) } }
            onAlternative = { text -> glideWait.then { this@LinoInputMethodService.onAlternative(text) } }
            onShortcut = { shortcut -> glideWait.then { this@LinoInputMethodService.onShortcut(shortcut) } }
            onGlide = { stroke, keys -> glideWait.then(drop = stroke::clear) { this@LinoInputMethodService.onGlide(stroke, keys) } }
            onGlideKeys = ::prepareGlide
            availableShortcuts = ::offeredShortcuts
            onPress = feedback::press
            onHold = { glideWait.then { this@LinoInputMethodService.onHold() } }
            onNextLanguage = { switchLanguage(1) }
            onSpaceSwipe = { step -> glideWait.then { switchLanguage(step) } }
            onCursorMove = { steps -> glideWait.then { moveCursor(steps) } }
            onDeleteWords = { words -> glideWait.then { selectWords(words) } }
            onDeleteWordsEnd = { words -> glideWait.then { deleteWords(words) } }
            id = R.id.keyboard
        }
        f.panel.apply {
            // A view recreated after the load (rotation, system theme) gets no other chance to receive it (emoji/R6).
            catalog = emojiCatalog
            onEmoji = ::commitEmoji
            onLetters = ::leavePanel
            onSearch = { openSearch() }
            onDelete = { editor()?.let(Editing::deleteBackward) }
            onClear = { this@LinoInputMethodService.recents.clear().also { syncRecents() } }
            onUndo = { this@LinoInputMethodService.recents.undo().also { syncRecents() } }
            onPress = { feedback.press(PANEL_KEY) }
        }
        f.clipboard.apply {
            onPick = ::insertCopy
            onRefresh = { if (frame?.mode == ImeFrame.Mode.CLIPBOARD) syncClipboard() }
            onRemove = {
                history.delete(it)
                announce(getString(R.string.A11Y_CLIPBOARD_DELETED))
            }
            onLetters = ::leavePanel
            onDelete = { editor()?.let(Editing::deleteBackward) }
            onClear = {
                history.clear()
                announce(getString(R.string.A11Y_CLIPBOARD_CLEARED))
            }
            onUndo = {
                history.undo()
                announce(getString(R.string.A11Y_CLIPBOARD_RESTORED))
            }
            onPress = { feedback.press(PANEL_KEY) }
        }
        f.strip.apply {
            // Until the glide's word is there, the strip still shows the one before.
            onPick = { if (!glideWait.waiting) pickSuggestion(it) }
            onPress = { feedback.press(PANEL_KEY) }
            onAdd = ::addWord
            onRemove = ::removeWord
            onLongPressTyped = { if (added == word.word) removeWord() else addWord() }
            onEmoji = { if (!glideWait.waiting) pickEmoji(it) }
            describe = { emojiCatalog?.name(it, uiLanguage()) ?: it }
        }
        f.search.apply {
            onEmoji = ::commitEmoji
            onLetters = ::leavePanel
            onPress = { feedback.press(PANEL_KEY) }
            describe = { emojiCatalog?.name(it, uiLanguage()) ?: it }
        }
        f.sideStrip.apply {
            onPress = {
                f.keyboard.fingerBeside()
                feedback.press(PANEL_KEY)
            }
            onChangeSide = { dock(oneHanded.changeSide()) }
            onFullSize = { dock(oneHanded.toggle()) }
        }
        frame = f
        keyboard = f.keyboard
        // A new view starts on the letters.
        panelBack.open = false
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        started = false
        outputs.stop()
        dropGlide()
        testField = false
        StyleSession.stopListening(temporaryStyle)
        learnPending()
        // The field loses the keyboard: its word stays as typed (suggestions/R7).
        word.finish(editor())
        showLetters()
        frame?.endFades()
    }

    /** Back leaves the emoji panel or search, or the clipboard panel, first (emoji/R3, clipboard/R3). */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val f = frame
        if (keyCode == KeyEvent.KEYCODE_BACK && isInputViewShown && f != null && f.mode != ImeFrame.Mode.LETTERS) {
            leavePanel()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    /** No extract mode, even in landscape (typing/R11). */
    override fun onEvaluateFullscreenMode() = false

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        val saved = settings.load()
        field = FieldInfo.from(info, saved.alwaysSuggestions)
        dropGlide(sameField = restarting && field.policy.glide)
        // Shown again in the same editor, its initial selection is old; the reports kept coming meanwhile.
        val again = info != null && info === cursorInfo
        started = true
        if (restarting || !again) cursor.reset(info?.initialSelStart ?: 0, info?.initialSelEnd ?: 0)
        cursorInfo = info
        deleteAnchor = -1
        if (!restarting) keyboard?.fieldChanged()
        learnPending()
        // What was composing stays as typed: the next edit would replace it (suggestions/R7).
        editor()?.finishComposingText()
        word.reset()
        justTyped = null
        pending = null
        undo = null
        if (!restarting) {
            rejected.clear()
            insertedWords.clear()
            word.newField()
            emojiFailed = false
        }
        if (!restarting || !allows(frame?.mode)) {
            showLetters()
            frame?.endFades()
        }
        frame?.motion = AndroidTheme.motion(this)
        if (!restarting) shift.reset()
        lastSpace = NEVER
        // The field's own words are untrusted: only the uid the system reports proves it is Lino's (settings/R12).
        testField = info?.privateImeOptions == StyleSession.FIELD_MARKER && callerUid() == Process.myUid()
        // Listens only while the test field is shown: the session keeps no keyboard alive otherwise.
        if (testField) StyleSession.listen(temporaryStyle) else StyleSession.stopListening(temporaryStyle)
        val user = styled(saved).also { current = it }
        if (user.languages != languages.enabled) activeLanguage = buildLanguages(user.languages)
        if (user.clipboardHistory) startCapture()
        useDictionary(languages.current)
        suggestions.expire()
        suggestions.setLearning(user.learning)
        suggestions.offensiveWords = user.offensiveWords
        frame?.strip?.longPressDelay = user.longPressDelay.ms
        frame?.panel?.longPressDelay = user.longPressDelay.ms
        frame?.clipboard?.longPressDelay = user.longPressDelay.ms
        applyFeedback(user)
        shownRegion = region()
        updateGestures()
        applyLook(user, restarting)
        frame?.suggestions = field.policy.suggestions
        // Whatever shows now: a restart may keep a panel open over the strip.
        frame?.strip?.emojiSlot = field.policy.suggestions && field.policy.emojiKey
        resumeWord()
        updateAutoCaps()
        keyboard?.shift = shift.state
        if (!restarting) hinted = false
        hintHeadphones()
        if (field.policy.password) outputs.start(::onOutputs) else outputs.stop()
    }

    /** An output came or went with a password field open: its labels follow at once (typing/R10). */
    private fun onOutputs() {
        if (!started || !field.policy.password) return
        keyboard?.obscureKeys = obscured()
        hintHeadphones()
    }

    /** Once per password field, the first time its keys are obscured (typing/R10). */
    private fun hintHeadphones() {
        if (hinted || keyboard?.obscureKeys != true) return
        hinted = true
        announce(getString(R.string.A11Y_PASSWORD_HEADPHONES))
    }

    /** [saved], or in the style screen's test field the temporary style over it (settings/R12). */
    private fun styled(saved: UserSettings): UserSettings = StyleSession.shown?.takeIf { testField }?.let(saved::with) ?: saved

    private val landscape: Boolean get() = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    /** Everything [user] decides about how the keyboard looks; on a show, or on the open keyboard as the style changes. */
    private fun applyLook(user: UserSettings, restarting: Boolean) {
        keyboard?.apply {
            // Re-resolved on every show: dynamic color follows the wallpaper (decisions.md).
            theme =
                AndroidTheme.resolver(
                    this@LinoInputMethodService,
                    palettes
                ).resolve(ThemeChoice(user.theme, user.palette, user.linenTexture), AndroidTheme.isNight(this@LinoInputMethodService))
            // Landscape keeps the 48 dp pitch whatever the height setting (typing/R11).
            pitch = if (landscape) RowPitch.LOW else user.height
            longPressDelay = user.longPressDelay.ms
            // Swapped here, before the next frame: no stale layout is drawn (field-layouts/R6).
            val shown = fieldLayout(languages.current)
            if (!restarting || shown !== keyboardLayout) layer = Layer.LETTERS
            keyboardLayout = shown
            pressPopups = user.keyPopup && field.policy.keyPopup
            popupsFade = !field.policy.password
            obscureKeys = obscured()
            emojiVisible = field.policy.emojiKey
            enterAction = field.action
            showHints = user.keyHints
            refreshHints()
        }
        frame?.theme = keyboard?.theme
        // Landscape's sides are the phone's top and bottom, not curved (typing/R17).
        frame?.sideMargin = if (landscape) SideMargin.NONE else user.sideMargin
        frame?.dock = if (landscape) null else oneHanded.dock
    }

    /** The style screen changed the temporary style, or left the front: the open test field shows it at once, its text untouched (settings/R12). */
    private fun onTemporaryStyle() {
        if (!testField) return
        current = styled(settings.load())
        applyLook(checkNotNull(current), restarting = true)
        keyboard?.shift = shift.state
    }

    /**
     * Password keys are spoken only through a private audio output (typing/R10). The system's
     * "speak passwords" setting is ignored: deprecated in API 26 and forced on.
     */
    private fun obscured(): Boolean = field.policy.password && !headset()

    private fun privateAudioOutput(): Boolean {
        val audio = getSystemService(AudioManager::class.java) ?: return false
        return audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in PRIVATE_OUTPUTS }
    }

    /** The suggestions' dictionary, and so the glides', follows the language; the previous one is let go. */
    private fun useDictionary(language: String) {
        if (language != glideLanguage) {
            releaseGlide()
            glideLanguage = language
        }
        suggestions.setLanguage(language)
    }

    /** The cursor moved (also after our own edits): auto caps and the current word follow it, unless the report is late (typing/R18). */
    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        val ic = editor()
        val report = ExpectedCursor.Step(newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        val kind = cursor.report(report)
        // Hidden, only the position is followed: the report may be another field's, a password's too (suggestions/R7).
        if (!started) return
        if (kind == ExpectedCursor.Report.LATE) {
            if (ic == null || word.isIn(ic)) return
            // A word the field cut short stays marked when it is taken again below (suggestions/R7).
            word.settle(ic)
            // The app changed the text under the word: not our step, whatever its position.
            cursor.follow(report)
            word.finish(ic)
        }
        if (ic != null && composes()) word.selectionChanged(ic, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        justTyped?.let { if (newSelStart != newSelEnd || ic?.getTextBeforeCursor(it.length + 1, 0)?.toString() != "$it ") dropJustTyped() }
        lookInside(ic)
        updateAutoCaps()
        if (kind == ExpectedCursor.Report.MOVED && glideWait.waiting) {
            // The word was drawn for where the cursor was; what came after it goes where it is now.
            glide.cancel()
            glideWait.arrived()
        }
    }

    /** Only the keys take touches; the popup strip above them lets taps reach the app (typing/R8). */
    override fun onComputeInsets(outInsets: Insets) {
        super.onComputeInsets(outInsets)
        val view = frame ?: return
        if (!view.isShown) return
        view.getLocationInWindow(windowLocation)
        val top = windowLocation[1] + view.contentTop
        outInsets.contentTopInsets = top
        outInsets.visibleTopInsets = top
        outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_REGION
        outInsets.touchableRegion.set(windowLocation[0], top, windowLocation[0] + view.width, windowLocation[1] + view.height)
    }

    // Typed text is never logged or stored (typing/R13).
    private fun onKey(key: Key) {
        if (frame?.mode == ImeFrame.Mode.SEARCH && searchKey(key)) return
        val ic = editor()
        val space = key.type == Key.Type.SPACE
        val undone = undo
        val undoneGlide = undoGlide
        undo = null
        undoGlide = null
        dropJustTyped()
        if (key.type == Key.Type.DELETE) toLearn = null else learnPending()
        // Every way into the symbols pages is a key on the letters: they start with nothing typed.
        if (key.type == Key.Type.DELETE || keyboard?.layer == Layer.LETTERS) backToLetters.forget()
        when (key.type) {
            Key.Type.CHARACTER -> {
                val text = if (shift.state == ShiftState.OFF) key.output else key.shiftedOutput
                type(ic, text)
                returnToLetters { typed(text) }
            }

            Key.Type.SPACE -> {
                val typed = word.word
                val corrected =
                    separate(ic) {
                        word.finish(ic)
                        space(ic, key.output)
                    }
                undo = corrected?.copy(separator = key.output)
                offerEmojiFor(corrected?.corrected ?: typed)
                returnToLetters { space() }
            }

            Key.Type.SHIFT -> {
                val state = shift.tap(clock())
                keyboard?.shift = state
                announce(getString(ANNOUNCEMENTS.getValue(state)))
            }

            Key.Type.DELETE -> {
                if (ic != null) {
                    word.settle(ic)
                    val whole = (undone != null && undoCorrection(ic, undone)) || (undoneGlide != null && removeGlided(ic, undoneGlide))
                    if (!whole && !word.delete(ic)) Editing.deleteBackward(ic)
                }
            }

            Key.Type.ENTER -> {
                val action = field.action
                val corrected =
                    separate(ic) {
                        word.finish(ic)
                        if (action == EnterAction.NONE) ic?.commitText(NEWLINE, 1)
                    }
                if (action == EnterAction.NONE) undo = corrected?.copy(separator = NEWLINE) else ic?.performEditorAction(action.imeAction)
            }

            Key.Type.LAYER -> {
                key.target?.let { keyboard?.layer = it }
            }

            Key.Type.EMOJI -> {
                openPanel()
            }

            // Never placed, so never pressed (field-layouts/R2); currency keys are characters once resolved (editing/R5).
            Key.Type.SPACER, Key.Type.CURRENCY -> Unit
        }
        if (!space) lastSpace = NEVER
        // A delete can join two words.
        if (inside != null || (key.type == Key.Type.DELETE && word.word.isEmpty())) lookInside(ic)
        if (key.type != Key.Type.SHIFT && key.type != Key.Type.LAYER) updateAutoCaps()
    }

    /** Gets ready for [keys] once the dictionary is there: its load is ahead on the suggestions' thread. */
    private fun prepareGlide(keys: GlideKeys) {
        glideKeys = keys
        suggestionLoader.execute { mainHandler.post { if (keys === glideKeys && keyboard?.glides == true) glide.prepare(keys) } }
    }

    /** A word was drawn (glide/R4): it is written once found; without a dictionary there is none. */
    private fun onGlide(stroke: Stroke, keys: GlideKeys) {
        if (suggestions.glideWords() != null && composes()) {
            glideWait.start()
            glide.recognize(stroke, keys) { words ->
                writeGlided(words)
                glideWait.arrived()
            }
        }
        stroke.clear()
    }

    /** Lets the dictionary go; a word still looked for won't come, so what waited for it goes on. */
    private fun releaseGlide() {
        glide.release()
        if (glideWait.waiting) glideWait.arrived()
    }

    /**
     * The field is changing: a word still looked for isn't for the next one (glide/R2), nor is one
     * being drawn, unless it is the [sameField] started again, where both go on (field-layouts/R8).
     */
    private fun dropGlide(sameField: Boolean = false) {
        if (!sameField) {
            keyboard?.cancelGlide()
            glide.cancel()
            glideWait.clear()
        }
        glided = null
        undoGlide = null
    }

    /**
     * Writes the best of [words] as the current word, with a space first when it would touch the word
     * before it, which ends as with any space; the others wait in the strip (glide/R4).
     */
    private fun writeGlided(words: List<String>) {
        if (words.isEmpty()) {
            frame?.strip?.show("", emptyList())
            return
        }
        val ic = editor() ?: return
        dropJustTyped()
        learnPending()
        backToLetters.forget()
        lastSpace = NEVER
        ic.beginBatchEdit()
        val touches =
            cursor.start == cursor.end && ic.getTextBeforeCursor(1, 0)?.lastOrNull()?.let { Words.isWordChar(it) || it.isDigit() } == true
        if (touches) {
            separate(ic) {
                word.finish(ic)
                ic.commitText(WORD_SEPARATOR, 1)
            }
            // A field that capitalizes words wants it after the space too (editing/R3).
            updateAutoCaps()
        } else {
            word.finish(ic)
        }
        val shown = words.map(::inShiftCase)
        val written = Glided(shown.first(), shown.drop(1), touches)
        glided = written
        undoGlide = written
        // Delete takes the glided word, not the correction of the one before.
        undo = null
        insertedWords.wordStarted()
        word.write(ic, written.word)
        ic.endBatchEdit()
        settleSoon()
        if (shift.afterCharacter()) keyboard?.shift = shift.state
        updateAutoCaps()
    }

    private fun inShiftCase(text: String): String = when (shift.state) {
        ShiftState.OFF -> text
        ShiftState.ON -> text.replaceFirstChar { it.uppercaseChar() }
        ShiftState.CAPS_LOCK -> text.uppercase()
    }

    /** Delete right after a glide takes the whole word and the space it added, if they are still there (glide/R4). */
    private fun removeGlided(ic: InputConnection, last: Glided): Boolean {
        if (word.word != last.word || !word.isIn(ic)) return false
        ic.beginBatchEdit()
        word.remove(ic)
        if (last.spaced && ic.getTextBeforeCursor(1, 0)?.toString() == WORD_SEPARATOR) ic.deleteSurroundingText(1, 0)
        ic.endBatchEdit()
        lastSpace = NEVER
        return true
    }

    /** On a symbols page, shows the letters when [returns] says what was just typed ends it (editing/R7). */
    private inline fun returnToLetters(returns: BackToLetters.() -> Boolean) {
        val view = keyboard ?: return
        if (view.layer == Layer.LETTERS || !backToLetters.returns() || current?.backToLetters == false) return
        view.layer = Layer.LETTERS
        // Nobody pressed a layer key: with touch exploration the change would be silent.
        if (touchExploration()) announce(getString(R.string.KEY_LETTERS))
    }

    /** The field's connection; its edits keep [cursor] up to date. */
    private fun editor(): InputConnection? = connection()?.let { TrackedConnection(it, cursor) }

    /** The cursor gesture moved [steps] graphemes; the cursor stops at the text bounds (gestures/R1). */
    private fun moveCursor(steps: Int) {
        val ic = editor() ?: return
        lastSpace = NEVER
        undo = null
        learnPending()
        word.finish(ic)
        val reach = abs(steps) * Gestures.GRAPHEME_LOOKAROUND
        val before = ic.getTextBeforeCursor(reach, 0) ?: ""
        val after = ic.getTextAfterCursor(reach, 0) ?: ""
        val from = if (steps < 0) cursor.start else cursor.end
        val to = from + Gestures.cursorOffset(before, after, steps)
        ic.setSelection(to, to)
    }

    /**
     * The delete gesture covers [words] steps, shown selected before the cursor where it started. With text
     * already selected, the first step covers just that and the rest add words, or parts of an address, before it
     * (gestures/R2, R4).
     */
    private fun selectWords(words: Int) {
        val ic = editor() ?: return
        if (deleteAnchor < 0) {
            lastSpace = NEVER
            undo = null
            // Deleting words right after one is an undo too (learning/R2).
            toLearn = null
            backToLetters.forget()
            word.finish(ic)
            // Some editors report a selection with its ends reversed.
            deleteAnchor = minOf(cursor.start, cursor.end)
            deleteEnd = maxOf(cursor.start, cursor.end)
            deleteBefore = ic.getTextBeforeCursor(Gestures.WORDS_LOOKBEHIND, 0) ?: ""
        }
        ic.setSelection(deleteStart(words), deleteEnd)
    }

    /** Where the text covered by [words] steps of the delete gesture starts; it ends at [deleteEnd]. */
    private fun deleteStart(words: Int): Int {
        val added = if (deleteEnd > deleteAnchor) words - 1 else words
        return deleteAnchor - Gestures.wordsLength(deleteBefore, added.coerceAtLeast(0), AddressParts.Scope.of(field.policy.kind))
    }

    /** The delete gesture ended on [words] steps: what they cover is deleted; none puts the cursor or selection back (gestures/R2). */
    private fun deleteWords(words: Int) {
        val ic = editor()
        val anchor = deleteAnchor
        val end = deleteEnd
        val covers = words > 0 && deleteStart(words) < end
        deleteAnchor = -1
        deleteEnd = -1
        deleteBefore = ""
        if (ic == null || anchor < 0) return
        if (covers) {
            // The selection set by selectWords: replaced with nothing.
            ic.commitText("", 1)
        } else {
            ic.setSelection(anchor, end)
        }
        updateAutoCaps()
    }

    /** The emoji panel in the keys' place (emoji/R2); the catalog starts loading on the first open. */
    private fun openPanel() {
        val f = frame ?: return
        f.keepStrip()
        dropJustTyped()
        word.finish(editor())
        emojiFailed = false
        loadEmoji()
        syncRecents()
        f.panel.uiLanguage = uiLanguage()
        showPanel()
        f.panel.reset()
    }

    /** The panel takes the keys' place; leaving it shows the letters, whatever page it was opened from (emoji/R2). */
    private fun showPanel() {
        val f = frame ?: return
        setMode(ImeFrame.Mode.PANEL)
        // After the swap, which fades the page it was opened from.
        f.keyboard.layer = Layer.LETTERS
    }

    /** The clipboard panel in the keys' place (clipboard/R3): the word being typed ends as typed. */
    private fun openClipboard() {
        val f = frame ?: return
        f.keepStrip()
        dropJustTyped()
        undo = null
        word.finish(editor())
        syncClipboard()
        setMode(ImeFrame.Mode.CLIPBOARD)
        f.keyboard.layer = Layer.LETTERS
        f.clipboard.reset()
        announce(getString(R.string.SHORTCUT_CLIPBOARD))
    }

    /** A copied text goes to the field whole, over any selection; it is neither corrected nor learned (clipboard/R3). */
    private fun insertCopy(id: Long) {
        if (keyguardLocked()) return leavePanel()
        val text = history.text(id) ?: return syncClipboard()
        lastSpace = NEVER
        undo = null
        learnPending()
        val ic = editor()
        word.finish(ic)
        ic?.commitText(text, 1)
        insertedWords.inserted(text)
        leavePanel()
        updateAutoCaps()
    }

    /** The panel holds the texts only while it is open. */
    private fun syncClipboard() {
        val panel = frame?.clipboard ?: return
        panel.items = history.items
        panel.canUndo = history.canUndo
    }

    private fun startCapture() {
        if (capture.running) return
        history.onChange = { if (frame?.mode == ImeFrame.Mode.CLIPBOARD) syncClipboard() }
        prefs.listen(SettingsRepository.KEY_CLIPBOARD_HISTORY, clipboardSetting)
        capture.start()
    }

    private fun stopCapture() {
        // The clipboard isn't touched while the setting has never been on.
        if (!capture.running) return
        capture.stop()
        prefs.stopListening(clipboardSetting)
        history.onChange = {}
        // The history outlives the service; what was deleted leaves the memory with the panel.
        history.settle()
        if (frame?.mode == ImeFrame.Mode.CLIPBOARD) leavePanel()
        // It may hold copied texts.
        frame?.endFades()
    }

    private fun openSearch() {
        val f = frame ?: return
        query = ""
        f.keyboard.layer = Layer.LETTERS
        setMode(ImeFrame.Mode.SEARCH)
        updateSearch()
    }

    /** The system's Back with a panel or the search open; it may come late, with the letters already there. */
    private fun onPanelBack() {
        if (frame?.mode != ImeFrame.Mode.LETTERS) leavePanel()
    }

    /** From a panel or the emoji search back to the letters, where the word at the cursor goes on (suggestions/R7). */
    private fun leavePanel() {
        showLetters()
        // Copied texts don't stay for a fade over the lock screen (clipboard/R3).
        if (keyguardLocked()) frame?.endFades()
        resumeWord()
    }

    /** Whether the field, started again by the app, still allows the panel or the search in [mode] (field-layouts/R8). */
    private fun allows(mode: ImeFrame.Mode?): Boolean = when (mode) {
        ImeFrame.Mode.PANEL, ImeFrame.Mode.SEARCH -> field.policy.emojiKey
        ImeFrame.Mode.CLIPBOARD -> Shortcut.CLIPBOARD in offeredShortcuts(listOf(Shortcut.CLIPBOARD))
        ImeFrame.Mode.LETTERS, null -> false
    }

    /** Back to the letters; a cleared recents list can no longer be undone (emoji/R4). */
    private fun showLetters() {
        recents.settle()
        query = ""
        setMode(ImeFrame.Mode.LETTERS)
        // After the swap, which fades the panel as it was. The view keeps no copied text while it is closed.
        frame?.panel?.canUndo = false
        frame?.clipboard?.items = emptyList()
        // Whatever the mode: a view recreated with the panel open starts on the letters.
        if (capture.running) history.settle()
    }

    /**
     * Entering or leaving emoji search: the search takes the number row's place and the top padding, so every
     * page is as with the number row off (emoji/R3, typing/R15); the gestures that act on the app's field stop (gestures/R3).
     */
    private fun setMode(mode: ImeFrame.Mode) {
        val f = frame ?: return
        val was = f.mode
        f.mode = mode
        leaveInside()
        panelBack.open = mode != ImeFrame.Mode.LETTERS
        if ((was == ImeFrame.Mode.SEARCH) == (mode == ImeFrame.Mode.SEARCH)) return
        // Leaving search shows the letters, as leaving the panel does.
        f.keyboard.layer = Layer.LETTERS
        f.keyboard.topPadding = mode != ImeFrame.Mode.SEARCH
        f.keyboard.keyboardLayout = fieldLayout(languages.current)
        updateGestures()
    }

    /** Letters type into the search query, not the host field (emoji/R3 AC4); false lets [onKey] handle [key]. */
    private fun searchKey(key: Key): Boolean {
        when (key.type) {
            Key.Type.CHARACTER -> return true.also { searchType(if (shift.state == ShiftState.OFF) key.output else key.shiftedOutput) }
            Key.Type.SPACE -> query += key.output
            Key.Type.DELETE -> query = query.dropLastGrapheme()
            Key.Type.EMOJI -> showPanel()
            Key.Type.ENTER -> Unit
            else -> return false
        }
        updateSearch()
        return true
    }

    /** A character, tapped or held, goes to the search query. */
    private fun searchType(text: String) {
        query += text
        if (shift.afterCharacter()) keyboard?.shift = shift.state
        updateSearch()
    }

    private fun updateSearch() {
        val search = emojiSearch
        val results = if (search == null || query.isBlank()) emptyList() else search.search(query, languages.current)
        val source =
            when {
                search != null -> EmojiSearchBar.Source.READY
                emojiFailed -> EmojiSearchBar.Source.FAILED
                else -> EmojiSearchBar.Source.LOADING
            }
        frame?.search?.show(query, results, source)
    }

    private fun String.dropLastGrapheme(): String {
        if (isEmpty()) return this
        val graphemes = BreakIterator.getCharacterInstance()
        graphemes.setText(this)
        return substring(0, graphemes.preceding(length).coerceAtLeast(0))
    }

    /** An emoji from the panel or search goes to the host field and, where learning is allowed, to the recents (emoji/R4). */
    private fun commitEmoji(emoji: String) {
        lastSpace = NEVER
        undo = null
        learnPending()
        val ic = editor()
        word.finish(ic)
        ic?.commitText(emoji, 1)
        if (field.policy.learning) recordEmoji(emoji)
    }

    /** Stored at once; the panel keeps the order it opened with until it closes (emoji/R4). */
    private fun recordEmoji(emoji: String) {
        recents.add(emoji)
        val panel = frame?.panel ?: return
        if (frame?.mode == ImeFrame.Mode.LETTERS) {
            syncRecents()
        } else {
            panel.listChanged()
            panel.hasRecents = true
            panel.canUndo = recents.canUndo
        }
    }

    private fun syncRecents() {
        val panel = frame?.panel ?: return
        panel.recents = recents.items
        panel.hasRecents = recents.items.isNotEmpty()
        panel.canUndo = recents.canUndo
    }

    private fun loadEmoji() {
        if (emojiCatalog != null || emojiLoading || emojiFailed) return
        emojiLoading = true
        val source = emojiSource
        val names = (languages.enabled + uiLanguage()).distinct()
        val renderable = emojiRenderable
        val language = languages.current
        emojiLoader.execute {
            try {
                val catalog = EmojiCatalog.load(source(), names, renderable)
                // Kept as good, an empty list would delete the stored recents.
                check(catalog.emoji.isNotEmpty()) { "no emoji" }
                val search = EmojiSearch(catalog).apply { prepare(language) }
                val matcher = EmojiMatcher(catalog).apply { prepare(language) }
                mainHandler.post { onEmojiLoaded(catalog, search, matcher) }
            } catch (e: Exception) {
                Log.w(TAG, "emoji unavailable: ${e.javaClass.simpleName}")
                mainHandler.post(::onEmojiFailed)
            }
        }
    }

    /** Nothing stored changes, and the panel stays as while loading (emoji/R6); the search says it (emoji/R3). */
    private fun onEmojiFailed() {
        emojiLoading = false
        emojiFailed = true
        if (frame?.mode == ImeFrame.Mode.SEARCH) updateSearch()
    }

    private fun onEmojiLoaded(catalog: EmojiCatalog, search: EmojiSearch, matcher: EmojiMatcher) {
        emojiCatalog = catalog
        emojiSearch = search
        emojiLoading = false
        suggestions.emoji = matcher
        // The word on screen gets its emoji now (suggestions/R8).
        val ended = justTyped
        if (ended != null) {
            offerEmojiFor(ended)
        } else if (word.word.isNotEmpty()) {
            onWordChanged(word.word)
        }
        recents.keepOnly(catalog::contains)
        val panel = frame?.panel
        panel?.catalog = catalog
        if (frame?.mode == ImeFrame.Mode.LETTERS) syncRecents() else panel?.let { it.recents = it.recents.filter(catalog::contains) }
        if (frame?.mode == ImeFrame.Mode.SEARCH) updateSearch()
    }

    private fun dictionaryBytes(language: String): ByteArray? = try {
        assets.open(Dictionary.asset(language)).use { it.readBytes() }
    } catch (_: IOException) {
        null
    }

    private fun uiLanguage(): String = resources.configuration.locales[0].language

    /** Holding space opens the system keyboard picker (languages/R6). */
    private fun onHold() {
        lastSpace = NEVER
        showPicker()
    }

    /** Every way to switch (comma menu, space swipe, TalkBack's action) goes through here (languages/R2). */
    private fun switchLanguage(step: Int) {
        lastSpace = NEVER
        undo = null
        undoGlide = null
        learnPending()
        languages.cycle(step)
    }

    /** The enabled languages from settings, or as stored when [enabled] is null (languages/R1). */
    private fun buildLanguages(enabled: List<String>?): ActiveLanguage {
        val list = enabled ?: settings.load().languages
        return ActiveLanguage(list, AndroidSettings.deviceLanguage(this, phoneLocales()), prefs.string(KEY_LANGUAGE)) {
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
        // Before the keys change: placing them gets the glides of this language ready.
        useDictionary(language)
        keyboard?.keyboardLayout = fieldLayout(language)
        // Queued after the new dictionary's load on the same thread.
        val tapped = inside != null
        onWordChanged(word.word)
        if (tapped) lookInside(editor())
        updateGestures()
        announce(languageName(layout))
    }

    /**
     * What a swipe on space or delete does, and the language a switch goes to (languages/R3, R5, gestures/R3).
     * The language swipe needs several languages, and the cursor gesture and touch exploration off.
     */
    private fun updateGestures() {
        val view = keyboard ?: return
        val several = languages.enabled.size > 1
        val exploring = touchExploration()
        val cursorGesture = current?.cursorGesture != false
        // Explore-by-touch keeps every touch; while searching emoji they would act on the app's field (gestures/R3).
        val searching = frame?.mode == ImeFrame.Mode.SEARCH
        view.cursorSwipe = cursorGesture && !exploring && !searching
        view.deleteSwipe = current?.deleteGesture == true && !exploring && !searching
        view.glides = current?.glideTyping != false && field.policy.glide && !exploring && !searching
        if (!view.glides) releaseGlide()
        view.languageSwipe = several && !cursorGesture && !exploring
        view.nextLanguage = if (several) layout(languages.peek(1)) else null
    }

    private fun layout(language: String): Layout = layouts.find(language) ?: layouts.fallback

    /** What the focused field shows in [language]: its letters, or a pad (field-layouts/R1). */
    private fun fieldLayout(language: String): Layout = currencies.resolve(
        fieldLayouts.select(
            field.policy,
            layout(language),
            current?.numberRow == true,
            current?.longPressFirst ?: LongPressFirst.ACCENTS,
            searching = frame?.mode == ImeFrame.Mode.SEARCH
        ),
        shownRegion
    )

    private fun readCurrencyTable(): String? = try {
        assets.open(CURRENCY_TABLE).bufferedReader().use { it.readText() }
    } catch (e: IOException) {
        Log.w(TAG, "currency table unreadable", e)
        null
    }

    /** The shortcuts a long-press offers now (editing/R6): settings unless locked, language with several enabled, one-handed mode where it fits, the clipboard while its history is on, but not over a password or a locked device. */
    private fun offeredShortcuts(shortcuts: List<Shortcut>): List<Shortcut> = shortcuts.filter {
        when (it) {
            Shortcut.SETTINGS -> !keyguardLocked()
            Shortcut.LANGUAGE -> languages.enabled.size > 1
            Shortcut.ONE_HANDED -> !landscape && frame?.fitsOneHanded == true
            Shortcut.CLIPBOARD -> capture.running && !field.policy.password && !keyguardLocked()
        }
    }

    /** A long-press shortcut was chosen (editing/R6): nothing is typed. */
    private fun onShortcut(shortcut: Shortcut) {
        lastSpace = NEVER
        when (shortcut) {
            // Only the app's own screen, and nothing from the field goes into the intent.
            Shortcut.SETTINGS -> {
                // From the style screen's test field that screen is already in front: nothing opens (editing/R6).
                if (!(testField && StyleSession.shown != null)) {
                    startActivity(Intent(this, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }

            Shortcut.LANGUAGE -> switchLanguage(1)

            Shortcut.ONE_HANDED -> dock(oneHanded.toggle())

            Shortcut.CLIPBOARD -> openClipboard()
        }
    }

    /** The keyboard docks to [side], or takes the full width again with null, at once; TalkBack hears it (typing/R19). */
    private fun dock(side: DockSide?) {
        frame?.dock = side
        announce(
            getString(
                when (side) {
                    DockSide.LEFT -> R.string.A11Y_KEYBOARD_LEFT
                    DockSide.RIGHT -> R.string.A11Y_KEYBOARD_RIGHT
                    null -> R.string.ONE_HANDED_FULL_SIZE
                }
            )
        )
    }

    private fun languageName(layout: Layout): String = namedString(layout.nameKey) ?: layout.language

    /** A long-press alternative was chosen (editing/R2): typed like a character. */
    private fun onAlternative(text: String) {
        lastSpace = NEVER
        undo = null
        if (frame?.mode == ImeFrame.Mode.SEARCH) return searchType(text)
        dropJustTyped()
        learnPending()
        type(editor(), text)
        returnToLetters { typed(text) }
        if (inside != null) lookInside(editor())
        updateAutoCaps()
    }

    private fun type(ic: InputConnection?, text: String) {
        // Inside a word nothing starts a word of its own, over a selected part of it either (suggestions/R13).
        if (ic != null && composes() && cursor.start != cursor.end) inside = wordAround(ic, ic.getTextAfterCursor(Words.LOOKBEHIND, 0))
        val starts = inside == null
        if (starts && word.word.isEmpty() && Words.extends("", text)) insertedWords.wordStarted()
        val commit = { if (ic != null && !(starts && composes() && word.type(ic, text))) ic.commitText(text, 1) }
        val corrected = if (Words.isSeparator(text)) separate(ic, commit) else commit().let { null }
        settleSoon()
        undo = corrected?.copy(separator = text)
        if (shift.afterCharacter()) keyboard?.shift = shift.state
    }

    /** Asks the field for the word it took once typing pauses, unless it reports it before: the key never waits (suggestions/R7). */
    private fun settleSoon() {
        mainHandler.removeCallbacks(settleWord)
        if (!word.settled) mainHandler.postDelayed(settleWord, SETTLE_MS)
    }

    /** Whether the current word may be corrected now (autocorrect/R1, R3, R4). */
    private fun corrects(typed: String): Boolean =
        current?.autocorrect == true && field.policy.autocorrect && composes() && typed.lowercase() !in rejected &&
            typed !in insertedWords && typed != glided?.word && !word.isCut(typed) && !word.fragment

    /**
     * A separator ends the word: it becomes its pending correction, if the lookup found one for
     * this very word, and TalkBack hears it (autocorrect/R2, R5). A lookup still running corrects nothing.
     */
    private fun autocorrect(ic: InputConnection?): Correction? {
        val typed = word.word
        val (target, fixed) = pending ?: return null
        if (ic == null || target != typed || !corrects(typed)) return null
        word.correct(ic, fixed)
        announce(getString(R.string.A11Y_CORRECTED, fixed))
        return Correction(typed, fixed, "")
    }

    /** Corrects the word and types its [separator] in one batch edit, so both show in the same frame. */
    private inline fun separate(ic: InputConnection?, separator: () -> Unit): Correction? {
        ic?.let(word::settle)
        ic?.beginBatchEdit()
        try {
            val typed = word.word
            val fragment = isFragment(ic)
            return autocorrect(ic).also {
                // A corrected word was not the user's: only words kept as typed are learned (learning/R2).
                if (it == null) learnLater(typed, fragment)
                separator()
            }
        } finally {
            ic?.endBatchEdit()
        }
    }

    /** Delete right after a correction puts the typed word back, keeping the separator (autocorrect/R3). */
    private fun undoCorrection(ic: InputConnection, last: Correction): Boolean {
        val applied = last.corrected + last.separator
        if (ic.getTextBeforeCursor(applied.length, 0)?.toString() != applied) return false
        ic.beginBatchEdit()
        ic.deleteSurroundingText(applied.length, 0)
        ic.commitText(last.typed + last.separator, 1)
        ic.endBatchEdit()
        rejected += last.typed.lowercase()
        lastSpace = NEVER
        return true
    }

    /** Whether the current word is a fragment for learning, where a hyphen right after it counts too (learning/R2). */
    private fun isFragment(ic: InputConnection?): Boolean =
        word.fragment || (word.word.isNotEmpty() && ic?.getTextAfterCursor(1, 0)?.firstOrNull() == Words.HYPHEN)

    /** Keeps [typed] to learn at the next action, where the user and the field allow it (learning/R1, R3); a [fragment] never is. */
    private fun learnLater(typed: String, fragment: Boolean) {
        toLearn =
            typed.takeIf {
                !fragment && it.isNotEmpty() && it !in insertedWords && !word.isCut(it) && current?.learning == LearningMode.AUTOMATIC &&
                    field.policy.learnsWords && composes()
            }
    }

    private fun learnPending() {
        toLearn?.let(suggestions::learn)
        toLearn = null
    }

    /** Letters build a composing word only on the letters, where the field allows suggestions (suggestions/R5, R7). */
    private fun composes(): Boolean = field.policy.suggestions && frame?.mode == ImeFrame.Mode.LETTERS

    /** The word at the cursor is the current one again, where words are tracked and the position is known (suggestions/R7). */
    private fun resumeWord() {
        val position = cursor.position ?: return
        if (!composes()) return
        val ic = editor() ?: return
        word.resume(ic, position)
        lookInside(ic)
    }

    /**
     * With the cursor inside a word, the strip shows the whole word (suggestions/R13). It isn't the current word:
     * nothing composes, and only a pick changes the field.
     */
    private fun lookInside(ic: InputConnection?) {
        val reads = ic != null && composes() && word.word.isEmpty() && cursor.start == cursor.end
        val found = if (reads) wordAround(ic, ic.getTextAfterCursor(Words.LOOKBEHIND, 0)) else null
        if (found == null) return leaveInside()
        val shown = inside?.text == found.text
        inside = found
        if (shown) return
        suggestions.lookup(found.text, correct = false, withEmoji = false, neighbours()) {
            if (inside?.text == found.text) frame?.strip?.show(found.text, it.completions, corrections = it.corrections)
        }
    }

    private fun wordAround(ic: InputConnection, after: CharSequence?): Words.Around? =
        Words.around(ic.getTextBeforeCursor(Words.LOOKBEHIND, 0), after)

    private fun leaveInside() {
        if (inside == null) return
        inside = null
        if (word.word.isEmpty()) frame?.strip?.show("", emptyList())
    }

    /** A strip slot was tapped with the cursor inside a word: the whole word is replaced, if it is still there (suggestions/R13). */
    private fun pickInside(ic: InputConnection, text: String) {
        val after = ic.getTextAfterCursor(Words.LOOKBEHIND, 0)
        val now = wordAround(ic, after) ?: return
        val shown = frame?.strip?.slots?.first().orEmpty()
        if (!Words.sameWriting(shown, now.text) || now.text != inside?.text || !ic.getSelectedText(0).isNullOrEmpty()) return
        lastSpace = NEVER
        undo = null
        learnPending()
        ic.beginBatchEdit()
        ic.deleteSurroundingText(now.before, now.after)
        ic.commitText(text, 1)
        Editing.spaceAfterPick(ic, after?.drop(now.after))
        ic.endBatchEdit()
        leaveInside()
        updateAutoCaps()
    }

    /** The strip follows the current word; an empty word clears it at once and drops pending lookups. */
    private fun onWordChanged(current: String) {
        val strip = frame?.strip
        // The word the cursor was inside of isn't offered in the place of this one.
        if (inside != null && current.isNotEmpty()) strip?.show("", emptyList())
        inside = null
        pending = null
        if (current != added) added = null
        if (current != glided?.word) {
            glided = null
            undoGlide = null
        }
        // A glided word keeps the stroke's other words beside it, and nothing corrects it (glide/R4).
        val others = glided?.others
        if (others != null) strip?.show(current, others)
        if (current.isEmpty()) strip?.show("", emptyList())
        val withEmoji = current.isNotEmpty() && emojiSuggestions()
        if (withEmoji) loadEmoji()
        suggestions.lookup(current, corrects(current), withEmoji, neighbours().takeIf { others == null }, recents.items) { found ->
            if (others != null) {
                strip?.show(current, others, emoji = found.emoji)
                return@lookup
            }
            pending = found.correction?.let { current to it }
            strip?.show(current, found.completions, found.correction, addState(current), found.emoji, found.corrections)
        }
    }

    /** The active language's neighbouring keys, where typos get suggested corrections: not in addresses (suggestions/R12). */
    private fun neighbours(): KeyNeighbours? {
        if (!field.policy.autocorrect) return null
        val letters = layout(languages.current)
        return keyNeighbours.getOrPut(letters.language) { KeyNeighbours.of(letters) }
    }

    /** Emoji suggestions follow the emoji key: where the field shows both the strip and the key (suggestions/R8). */
    private fun emojiSuggestions(): Boolean = field.policy.suggestions && field.policy.emojiKey && frame?.mode == ImeFrame.Mode.LETTERS

    /** After a space ends [committed], its emoji is offered until the next key or cursor move (suggestions/R8). */
    private fun offerEmojiFor(committed: String) {
        if (committed.isEmpty() || !emojiSuggestions()) return
        justTyped = committed
        loadEmoji()
        suggestions.emojiFor(committed, recents.items) { emoji ->
            if (justTyped == committed && word.word.isEmpty()) {
                frame?.strip?.show("", emptyList(), emoji = emoji)
            }
        }
    }

    private fun dropJustTyped() {
        if (justTyped == null) return
        justTyped = null
        if (word.word.isEmpty()) frame?.strip?.show("", emptyList())
    }

    /**
     * The emoji slot was tapped (suggestions/R8): the emoji and a space replace the word being typed,
     * or the one a space just ended together with that space. A replaced word is not learned
     * (learning/R2); recents follow the learning policy (emoji/R4).
     */
    private fun pickEmoji(emoji: String) {
        val ic = editor() ?: return
        lastSpace = NEVER
        undo = null
        val ended = justTyped?.plus(WORD_SEPARATOR)
        justTyped = null
        word.settle(ic)
        ic.beginBatchEdit()
        // Only that very text is deleted: the app may have changed the field meanwhile.
        if (word.word.isEmpty() && ended != null && ic.getTextBeforeCursor(ended.length, 0)?.toString() == ended) {
            toLearn = null
            ic.deleteSurroundingText(ended.length, 0)
        }
        learnPending()
        word.replace(ic, emoji)
        ic.endBatchEdit()
        if (field.policy.learning) recordEmoji(emoji)
        frame?.strip?.show("", emptyList())
        updateAutoCaps()
    }

    /** Whether [typed] can be added by hand here, or was just added (learning/R6); the field policy as for learning (learning/R3). */
    private fun addState(typed: String): AddState = when {
        typed.isEmpty() -> AddState.NONE
        typed == added -> AddState.ADDED
        canAdd(typed) -> AddState.ADDABLE
        else -> AddState.NONE
    }

    private fun canAdd(typed: String): Boolean =
        current?.learning?.usesWords == true && field.policy.learnsWords && composes() && !isFragment(editor()) &&
            !word.isCut(typed) && suggestions.addable(typed)

    /** Adds the current word to the learned words by hand (learning/R6); TalkBack hears it. */
    private fun addWord() {
        editor()?.let(word::settle)
        val typed = word.word
        if (!canAdd(typed)) return
        suggestions.add(typed)
        added = typed
        announce(getString(R.string.A11Y_WORD_ADDED, typed))
        onWordChanged(typed)
    }

    /** Undoes the add of the current word (learning/R6). */
    private fun removeWord() {
        val typed = word.word
        if (added != typed) return
        suggestions.undoAdd(typed)
        added = null
        announce(getString(R.string.A11Y_WORD_REMOVED, typed))
        onWordChanged(typed)
    }

    /** A strip slot was tapped: its word and a space replace the current word (suggestions/R5). */
    private fun pickSuggestion(text: String) {
        val ic = editor() ?: return
        if (inside != null) return pickInside(ic, text)
        lastSpace = NEVER
        undo = null
        justTyped = null
        learnPending()
        word.settle(ic)
        // The typed word's own slot commits it as typed; any other slot replaces it (learning/R2).
        val typed = word.word
        val fragment = isFragment(ic)
        word.replace(ic, text)
        if (text == typed) learnLater(typed, fragment)
        updateAutoCaps()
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
        val on = current?.autoCaps != false && caps != 0 && (editor()?.getCursorCapsMode(caps) ?: 0) != 0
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

                    Key.Type.CHARACTER, Key.Type.SHIFT, Key.Type.LAYER, Key.Type.EMOJI, Key.Type.SPACER,
                    Key.Type.CURRENCY -> AudioManager.FX_KEYPRESS_STANDARD
                }
            // The volume variant plays even while the system's touch sounds are off.
            if (forced) audio?.playSoundEffect(effect, SYSTEM_VOLUME) else audio?.playSoundEffect(effect)
        }
    }

    /** What a glide wrote (glide/R4): the [word], the stroke's [others], and whether it put a space first. */
    private class Glided(val word: String, val others: List<String>, val spaced: Boolean)

    internal companion object {
        const val ON = 1
        const val OFF = 0
        const val NEVER = Long.MIN_VALUE / 2
        const val KEY_LANGUAGE = "active_language"
        const val NEWLINE = "\n"

        /** Follows an emoji inserted from the strip (suggestions/R8). */
        const val WORD_SEPARATOR = " "

        /** After the last letter, before asking the field for the word it took; most fields report it sooner. */
        const val SETTLE_MS = 100L
        private const val TAG = "LinoSuggest"
        private const val CURRENCY_TABLE = "currency.json"

        /** Outputs only the user hears; BLE headsets exist from API 31. */
        val PRIVATE_OUTPUTS: Set<Int> =
            setOfNotNull(
                AudioDeviceInfo.TYPE_WIRED_HEADSET,
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                AudioDeviceInfo.TYPE_USB_HEADSET,
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                AudioDeviceInfo.TYPE_HEARING_AID,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) AudioDeviceInfo.TYPE_BLE_HEADSET else null
            )

        /** Panel and search buttons give a plain key's feedback (typing/R9). */
        val PANEL_KEY = Key(Key.Type.CHARACTER, "", "", "", 1f, emptyList(), null)

        private val EMOJI_THREAD: Executor by lazy { Executors.newSingleThreadExecutor() }
        private val SUGGEST_THREAD: Executor by lazy { Executors.newSingleThreadExecutor() }
        private val GLIDE_THREAD: Executor by lazy { Executors.newSingleThreadExecutor() }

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

/** An applied autocorrection: [typed] became [corrected], then [separator] was typed (autocorrect/R3). */
internal data class Correction(val typed: String, val corrected: String, val separator: String)
