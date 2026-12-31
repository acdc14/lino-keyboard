package io.github.acdc14.lino.ime

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeProvider
import androidx.annotation.RequiresApi
import androidx.core.view.isVisible
import io.github.acdc14.lino.R
import io.github.acdc14.lino.glide.GlideKeys
import io.github.acdc14.lino.glide.GlideTouch
import io.github.acdc14.lino.glide.GlideTrail
import io.github.acdc14.lino.glide.Stroke
import io.github.acdc14.lino.language.SpaceLabel
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.KeyboardFrame
import io.github.acdc14.lino.layout.KeyboardGeometry
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.layout.Layout
import io.github.acdc14.lino.layout.Shortcut
import io.github.acdc14.lino.theme.AndroidTheme
import io.github.acdc14.lino.theme.FadeOut
import io.github.acdc14.lino.theme.GestureStep
import io.github.acdc14.lino.theme.Icon
import io.github.acdc14.lino.theme.Icons
import io.github.acdc14.lino.theme.KeyGeometry
import io.github.acdc14.lino.theme.KeyIcons
import io.github.acdc14.lino.theme.KeyKind
import io.github.acdc14.lino.theme.KeyboardPainter
import io.github.acdc14.lino.theme.LinoTheme
import io.github.acdc14.lino.theme.Motion
import io.github.acdc14.lino.theme.PaintSet
import io.github.acdc14.lino.theme.RowPitch
import io.github.acdc14.lino.theme.ShiftState
import io.github.acdc14.lino.theme.SideInsets
import io.github.acdc14.lino.theme.Spacing
import io.github.acdc14.lino.theme.Weave
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil

/**
 * The whole keyboard in one Canvas view (typing/R1). Geometry, paints and label sizes are
 * computed when the layout, size or theme change; drawing and touch only read them.
 * The view is taller than the keys by [keyboardTop]: press popups of the top row draw there,
 * and the service keeps that strip out of the touchable region (typing/R8).
 */
class KeyboardView(context: Context) : View(context) {
    /** Called when a key commits, and on each delete repeat. */
    var onKey: (Key) -> Unit = {}

    /** Called on touch down, in the same frame as the pressed state (typing/R9). */
    var onPress: (Key) -> Unit = {}

    /** Called when a long-press alternative commits (editing/R2). */
    var onAlternative: (String) -> Unit = {}

    /** Called when a long-press shortcut is chosen (editing/R6). */
    var onShortcut: (Shortcut) -> Unit = {}

    /** Which of a key's shortcuts are offered now (several languages, device unlocked: editing/R6); the service decides. */
    var availableShortcuts: (List<Shortcut>) -> List<Shortcut> = { it }

    /** Called when space is held (languages/R6). */
    var onHold: () -> Unit = {}

    /** Called for TalkBack's action on space (languages/R5). */
    var onNextLanguage: () -> Unit = {}

    /** Called once per horizontal swipe on space while [languageSwipe] is on: 1 to the right, -1 to the left (languages/R3). */
    var onSpaceSwipe: (Int) -> Unit = {}

    /** The cursor gesture moved by this many steps since its last call; negative is left (gestures/R1). */
    var onCursorMove: (Int) -> Unit = {}

    /** The delete gesture now covers this many words before the cursor (gestures/R2). */
    var onDeleteWords: (Int) -> Unit = {}

    /** The delete gesture ended: its words are deleted, none when it ended at 0 or was cancelled (gestures/R2). */
    var onDeleteWordsEnd: (Int) -> Unit = {}

    /** A word was drawn over the letters, placed as in these keys (glide/R3). The stroke is the listener's to erase. */
    var onGlide: (Stroke, GlideKeys) -> Unit = { _, _ -> }

    /** The letters were placed anew while [glides] is on: what recognizes strokes can get ready. */
    var onGlideKeys: (GlideKeys) -> Unit = {}

    /** Another finger's touches above the keys, as a gesture of its own in this view's coordinates: the frame gives them to what shows there. */
    internal var onAbove: (MotionEvent) -> Unit = {}

    /** Hold time before a key's alternatives open (editing/R2). */
    var longPressDelay: Long = LongPressDelay.NORMAL.ms

    private val density = resources.displayMetrics.density
    private val painter = KeyboardPainter(density)

    /** Inflated once per view, tinted on theme change (theme/R11). */
    internal val icons = KeyIcons(context)
    private val bounds = RectF()
    private val labelPadding = Spacing.XS * density
    private val tracker = TouchTracker(::commit)
    private val repeatHandler = Handler(Looper.getMainLooper())
    private val repeat = Runnable(::repeatDelete)
    private var repeatIndex = NONE
    private var repeated = false
    private val accessibility = KeyboardAccessibility(this)
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    internal var longPress = LongPressPopup(density, touchSlop)
        private set
    private val longPressTimer = Runnable(::openLongPress)

    /** The long-press popup being drawn: the open one, or the one that leaves. */
    private var drawn = longPress
    private val cellOf: (Int) -> RectF = { drawn.cell(it) }
    private val popupIcon: (Int, Boolean) -> Drawable? = { i, selected ->
        drawn.shortcuts.getOrNull(i)?.let { if (selected) icons.onAccent(Icons.shortcut(it)) else icons[Icons.shortcut(it)] }
    }
    private var longPressIndex = NONE
    private var longPressPointer = NONE

    /** Where [longPressPointer] is: the popup's slide starts there (editing/R2). */
    private var longPressX = 0f
    private var longPressY = 0f
    internal var paints: PaintSet? = null
        private set

    /** The background texture; null without it (theme/R8). */
    internal var weave: Weave? = null
        private set
    private var labelSizes = FloatArray(0)
    private val hints = KeyHints(density)
    private var bottomInset = 0

    /** Room under the keys for the navigation bar, in px; the emoji panel keeps the same. */
    internal val navigationInset: Int get() = bottomInset

    /** Pointers that went down in a side margin or above the keys, by id bit: the keys ignore them until they lift (typing/R17). */
    private var marginPointers = 0

    /** The one of them whose touches go to [onAbove], and when it went down. */
    private var abovePointer = NONE
    private var aboveSince = 0L
    private var swipePointer = NONE
    private var swipeX = 0f
    private var swipeY = 0f

    /** What a horizontal move of [swipePointer] does, and whether it passed the slop and took over. */
    private var swipeKind = Swipe.LANGUAGE
    private var swiping = false
    private var swipeSteps = 0
    private val gestureStep = GestureStep.DP * density
    private val wordStep = GestureStep.WORD * density
    private val wordBack = GestureStep.WORD_BACK * density

    private val glide = GlideTouch()
    private val trail = GlideTrail()

    /** How long the trail takes to fade, 0 with animations off (glide/R5); read as each glide starts. */
    internal var trailFade: () -> Long = { AndroidTheme.motion(context).short }
    private var trailFadeMs = 0L
    private var glideKeys: GlideKeys? = null

    /** The system's animation scale, read on each show by the service: a lift reads nothing (theme/R7). */
    internal var motion = Motion(1f)

    /** The popup that fades out after its key's lift. */
    private val popupExit = PopupExit(LongPressPopup(density, touchSlop))
    private val exitLayer = RectF()

    /** Whether popups fade out; never in password fields, against shoulder-surfing. */
    var popupsFade: Boolean = true
        set(value) {
            field = value
            if (!value) endPopupExit()
        }

    /** The keys were placed anew. */
    internal var onPlaced: () -> Unit = {}

    /** Whether the delete gesture selected a word already: until then the touch is still a tap (gestures/R2). */
    private var wordsSelected = false

    /** The active language's name as the space bar shows it (languages/R2). */
    internal var spaceLabel = ""
        private set

    var frame: KeyboardFrame? = null
        private set

    /** Height of the popup strip above the keys, in px. */
    var keyboardTop = 0
        private set

    var keyboardLayout: Layout? = null
        set(value) {
            if (field == value) return
            field = value
            cancelTouches()
            requestLayout()
            place()
        }

    /** Character keys are labeled with a neutral word, not their character (typing/R10, password fields). */
    var obscureKeys = false
        set(value) {
            if (field == value) return
            field = value
            accessibility.contentChanged()
        }

    /** The page shown (editing/R1). */
    var layer: Layer = Layer.LETTERS
        set(value) {
            if (field == value) return
            field = value
            // The keys change under the fingers: a rollover presses its key again on the new page (typing/R4).
            cancelTouches()
            place()
            accessibility.contentChanged()
        }

    var pitch: RowPitch = RowPitch.NORMAL
        set(value) {
            if (field == value) return
            field = value
            requestLayout()
            place()
        }

    /** False while searching emoji: the search takes the top padding's place (emoji/R3). */
    var topPadding: Boolean = true
        set(value) {
            if (field == value) return
            field = value
            cancelTouches()
            requestLayout()
            place()
        }

    /** The room at each side of the keys, for the width (typing/R17, R19). */
    var insets: SideInsets = SideInsets.NONE
        set(value) {
            if (field == value) return
            field = value
            cancelTouches()
            place()
            accessibility.contentChanged()
        }

    var theme: LinoTheme? = null
        set(value) {
            if (field == value) return
            field = value
            endPopupExit()
            paints = value?.let { PaintSet(it, density, resources.configuration.fontScale) }
            weave = value?.takeIf { it.hasWeave }?.let { Weave(it, density) }
            value?.let(icons::tint)
            fitLabels()
            invalidate()
        }

    var shift: ShiftState = ShiftState.OFF
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    var enterAction: EnterAction = EnterAction.NONE
        set(value) {
            if (field == value) return
            field = value
            invalidate()
        }

    /** Whether the bottom row shows the emoji key (the field policy, emoji/R2); when hidden, the space takes its width. */
    var emojiVisible: Boolean = true
        set(value) {
            if (field == value) return
            field = value
            cancelTouches()
            place()
            accessibility.contentChanged()
        }

    /** Whether a horizontal swipe on space switches language (languages/R3). */
    var languageSwipe: Boolean = false

    /** Whether a horizontal swipe on space moves the cursor (gestures/R1); it takes space from [languageSwipe]. */
    var cursorSwipe: Boolean = false

    /** Whether sliding left from delete selects words (gestures/R2). */
    var deleteSwipe: Boolean = false

    /** Whether sliding across the letters writes a word (glide/R3). */
    var glides: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            if (value) offerGlideKeys() else cancelGlide()
        }

    /** The layout a switch goes to, named by TalkBack's action on space; null with one language (languages/R5). */
    var nextLanguage: Layout? = null

    init {
        isSoundEffectsEnabled = false
    }

    fun isKeyPressed(index: Int) = tracker.isPressed(index)

    /** Press popups on character keys; off in password fields, against shoulder-surfing (field-layouts/R5). */
    var pressPopups: Boolean = true

    /** The corner hints (editing/R9); off, no key shows one and the labels get the room back. */
    var showHints: Boolean = true
        set(value) {
            if (field == value) return
            field = value
            fitLabels()
            invalidate()
        }

    /** Whether [index] shows its press popup: character keys only, never space or function keys. */
    fun isPopupShown(index: Int): Boolean {
        val f = frame ?: return false
        return pressPopups && f.keys[index].key.type == Key.Type.CHARACTER && tracker.isPressed(index) && longPress.key != index
    }

    /** Opens [index]'s alternatives or shortcuts without a touch (accessibility long click); false if it has none. */
    internal fun openAlternatives(index: Int): Boolean {
        val placed = frame?.keys?.getOrNull(index) ?: return false
        if (!openPopup(index, placed.key, placed.plate, placed.hit, placed.plate.centerX(), placed.plate.centerY())) return false
        invalidate()
        return true
    }

    /** Opens [key]'s popup for a finger at ([x], [y]): its alternatives, else the shortcuts offered now; false when there is neither. */
    private fun openPopup(index: Int, key: Key, plate: RectF, hit: RectF, x: Float, y: Float): Boolean {
        if (key.longPress.isNotEmpty()) {
            longPress.open(index, cased(key.longPress), plate, hit, width.toFloat(), x, y, insets = insets)
            return true
        }
        val shortcuts = shortcuts(key)
        if (shortcuts.isEmpty()) return false
        longPress.open(index, shortcuts.map(::shortcutLabel), plate, hit, width.toFloat(), x, y, shortcuts, insets)
        return true
    }

    /** Whether an open popup is drawn at ([x], [y]). */
    internal fun popupAt(x: Float, y: Float): Boolean = longPress.isOpen && longPress.bounds.contains(x, y)

    private fun shortcuts(key: Key): List<Shortcut> = if (key.shortcuts.isEmpty()) emptyList() else availableShortcuts(key.shortcuts)

    /** The name TalkBack reads for [shortcut]; the popup draws its icon. */
    private fun shortcutLabel(shortcut: Shortcut): String = when (shortcut) {
        Shortcut.SETTINGS -> resources.getString(R.string.SHORTCUT_SETTINGS, resources.getString(R.string.APP_NAME))
        Shortcut.LANGUAGE -> resources.getString(R.string.SHORTCUT_SWITCH_LANGUAGE)
        Shortcut.ONE_HANDED -> resources.getString(R.string.SHORTCUT_ONE_HANDED)
        Shortcut.CLIPBOARD -> resources.getString(R.string.SHORTCUT_CLIPBOARD)
    }

    /** Commits alternative [i] of the open popup and closes it. */
    internal fun commitAlternative(i: Int) {
        if (i !in longPress.items.indices) return
        val item = longPress.items[i]
        val shortcut = longPress.shortcuts.getOrNull(i)
        closeLongPress()
        if (shortcut != null) onShortcut(shortcut) else onAlternative(item)
    }

    /** Closes the long-press popup, if open; it [fades] out only on a lift (theme/R7). */
    internal fun closeLongPress(fades: Boolean = false) {
        repeatHandler.removeCallbacks(longPressTimer)
        longPressIndex = NONE
        longPressPointer = NONE
        if (!longPress.isOpen) return
        if (fades && motion.popupExit > 0L) longPress = popupExit.longPress(longPress, motion.popupExit) else longPress.close()
        invalidate()
        accessibility.contentChanged()
    }

    /** What is left of a popup goes at once: the next frame shows the final state (theme/R7). */
    internal fun endPopupExit() {
        if (!popupExit.running) return
        popupExit.end()
        invalidate()
    }

    /** Whether a popup is fading out, for tests. */
    internal val popupLeaving: Boolean get() = popupExit.running

    /** Whether the popup of the finger that [event] lifts may fade out: no other one is on the keys. */
    private fun fades(event: MotionEvent) = popupsFade && event.pointerCount - 1 == marginPointers.countOneBits()

    /** The popup of [pointer]'s key, if it shows one, starts to leave: before the key commits, as it is now. */
    private fun leavePopup(pointer: Int, f: KeyboardFrame) {
        val index = tracker.keyOf(pointer)
        if (index < 0 || motion.popupExit <= 0L || !isPopupShown(index)) return
        val placed = f.keys[index]
        popupExit.key(placed.plate, placed.hit, displayLabel(placed.key), motion.popupExit)
    }

    /** Alternatives follow the shift state, like the key's label. */
    private fun cased(items: List<String>) = if (shift == ShiftState.OFF) items else items.map(::uppercase)

    private fun uppercase(item: String) = item.uppercase(Locale.ROOT)

    /** The label drawn on [key]: letters follow the shift state (typing/R5). */
    fun displayLabel(key: Key): String = if (shift != ShiftState.OFF && key.label == key.output) key.shiftedOutput else key.label

    private fun named(name: String) = context.namedString(name)

    /** What TalkBack reads for [key] (typing/R10). */
    fun describe(key: Key): String {
        // Password fields: character keys speak one neutral word (typing/R10).
        if (obscureKeys && key.type == Key.Type.CHARACTER) return resources.getString(R.string.KEY_OBSCURED)
        key.a11yKey?.let(::named)?.let { return it }
        return when (key.type) {
            Key.Type.SHIFT -> resources.getString(R.string.KEY_SHIFT)

            Key.Type.DELETE -> resources.getString(R.string.KEY_DELETE)

            Key.Type.SPACE -> resources.getString(R.string.KEY_SPACE)

            Key.Type.ENTER -> resources.getString(enterAction.label)

            Key.Type.CHARACTER, Key.Type.CURRENCY -> displayLabel(key)

            Key.Type.LAYER -> resources.getString(
                when (key.target) {
                    Layer.SYMBOLS -> R.string.KEY_SYMBOLS
                    Layer.SYMBOLS_2 -> R.string.KEY_MORE_SYMBOLS
                    Layer.LETTERS, null -> R.string.KEY_LETTERS
                }
            )

            Key.Type.EMOJI -> resources.getString(R.string.KEY_EMOJI)

            Key.Type.SPACER -> ""
        }
    }

    /** What TalkBack reads for item [i] of the open popup: neutral in password fields, shortcuts keep their names (typing/R10). */
    internal fun describeAlternative(i: Int): String? {
        val item = longPress.items.getOrNull(i) ?: return null
        return if (obscureKeys && longPress.shortcuts.isEmpty()) resources.getString(R.string.KEY_OBSCURED) else item
    }

    /** What TalkBack's action on [index] reads: the next language, on space with several enabled; else null (languages/R5). */
    internal fun nextLanguageAction(index: Int): String? {
        if (frame?.keys?.getOrNull(index)?.key?.type != Key.Type.SPACE) return null
        return nextLanguage?.let { resources.getString(R.string.KEY_NEXT_LANGUAGE, named(it.nameKey) ?: it.language) }
    }

    /** Whether holding [key] acts without alternatives: space opens the system picker (languages/R6). */
    private fun holds(key: Key) = key.type == Key.Type.SPACE

    /** Holds [index] as a long press would, for an accessibility long click; false if holding it does nothing. */
    internal fun hold(index: Int): Boolean {
        val key = frame?.keys?.getOrNull(index)?.key ?: return false
        if (!holds(key)) return false
        onHold()
        return true
    }

    /** Whether a long press on [index] opens a popup: alternatives, or shortcuts offered now. */
    internal fun hasPopup(index: Int): Boolean =
        frame?.keys?.getOrNull(index)?.key?.let { it.longPress.isNotEmpty() || shortcuts(it).isNotEmpty() } == true

    internal fun hasHoldAction(index: Int): Boolean = frame?.keys?.getOrNull(index)?.key?.let(::holds) == true

    /** Commits [index] as a tap would; used by accessibility clicks and touch exploration. */
    internal fun typeKey(index: Int) {
        frame?.keys?.getOrNull(index)?.let { onKey(it.key) }
    }

    override fun getAccessibilityNodeProvider(): AccessibilityNodeProvider = accessibility

    override fun dispatchHoverEvent(event: MotionEvent): Boolean = accessibility.onHover(event) || super.dispatchHoverEvent(event)

    // The IME window may not dispatch insets before the first measure: read them on attach too,
    // so the bottom row never starts under the navigation bar.
    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        updateBottomInset(rootWindowInsets)
        requestApplyInsets()
    }

    override fun onDetachedFromWindow() {
        cancelTouches()
        super.onDetachedFromWindow()
    }

    override fun onApplyWindowInsets(insets: WindowInsets): WindowInsets {
        updateBottomInset(insets)
        return insets
    }

    private fun updateBottomInset(insets: WindowInsets?) {
        val bottom =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                maxOf(insets?.let(::navBottom) ?: 0, windowNavBottom())
            } else {
                @Suppress("DEPRECATION")
                insets?.systemWindowInsetBottom ?: return
            }
        if (bottom != bottomInset) {
            bottomInset = bottom
            requestLayout()
        }
    }

    /**
     * The navigation bar inset the window metrics report. On the first show after a boot the IME
     * window gets navigation bar insets of 0 before the real ones and keeps the height of that first
     * measure, leaving the bottom row under the bar (typing/R11); this floor keeps a transient 0 from
     * shrinking the keyboard. Replaceable in tests.
     */
    internal var windowNavBottom: () -> Int = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            navBottom(context.getSystemService(WindowManager::class.java).currentWindowMetrics.windowInsets)
        } else {
            0
        }
    }

    @RequiresApi(Build.VERSION_CODES.R)
    private fun navBottom(insets: WindowInsets) = insets.getInsets(WindowInsets.Type.navigationBars()).bottom

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        keyboardTop = popupStrip(density, pitch)
        val keyboard = KeyboardGeometry.heightDp(keyboardLayout, pitch, topPadding) * density
        setMeasuredDimension(width, keyboardTop + keyboard.toInt() + bottomInset)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = place()

    private fun place() {
        endPopupExit()
        val l = keyboardLayout
        frame =
            if (l != null && width > 0) {
                KeyboardGeometry.place(
                    l,
                    width.toFloat(),
                    density,
                    pitch,
                    keyboardTop.toFloat(),
                    layer,
                    emojiVisible,
                    insets,
                    topPadding
                )
            } else {
                null
            }
        fitLabels()
        invalidate()
        glideKeys = null
        offerGlideKeys()
        onPlaced()
    }

    /** The letters as placed now, read once per placing: another one would build the word index again. */
    private fun placedLetters(): GlideKeys? = glideKeys ?: frame?.let { GlideKeys.of(it) }.also { glideKeys = it }

    private fun offerGlideKeys() {
        if (glides && layer == Layer.LETTERS) placedLetters()?.let(onGlideKeys)
    }

    /** Shrinks a label below the font-scale cap only when it wouldn't fit its plate, in either case. */
    private fun fitLabels() {
        val f = frame
        val p = paints
        if (f == null || p == null) return
        labelSizes = FloatArray(f.keys.size) { i ->
            val placed = f.keys[i]
            val key = placed.key
            val paint = labelPaint(i, key, p)
            if (key.label.isEmpty()) return@FloatArray paint.textSize
            val shifted = if (key.label == key.output) key.shiftedOutput else key.label
            val width = maxOf(paint.measureText(key.label), paint.measureText(shifted))
            val height = paint.descent() - paint.ascent()
            val fit = minOf(1f, (placed.plate.width() - labelPadding * 2) / width, (placed.plate.height() - labelPadding * 2) / height)
            paint.textSize * fit
        }
        val labels = Array(f.keys.size) { f.keys[it].key.run { KeyHints.Text(label, if (label == output) shiftedOutput else label) } }
        hints.fit(
            f.keys,
            Array(f.keys.size) {
                hintOf(f.keys[it].key)
            },
            labels::get,
            labelSizes,
            p
        ) { labelPaint(it, f.keys[it].key, p) }
        val space = f.keys.firstOrNull { it.key.type == Key.Type.SPACE }
        val l = keyboardLayout
        spaceLabel =
            if (space == null || l == null) {
                ""
            } else {
                val max = space.plate.width() - labelPadding * 2
                SpaceLabel.fit(named(l.nameKey) ?: l.language, l.shortNameKey?.let(::named), max, p.secondarySmall::measureText)
            }
    }

    /** What holding [key] does, for its corner: the popup's first alternative, or [MENU_HINT]; null when it opens nothing (editing/R9). */
    private fun hintOf(key: Key): KeyHints.Text? {
        if (!showHints) return null
        val first = key.longPress.firstOrNull()
        return when {
            first != null -> KeyHints.Text(first, uppercase(first))
            shortcuts(key).isNotEmpty() -> KeyHints.Text(MENU_HINT, MENU_HINT)
            else -> null
        }
    }

    /** The shortcuts offered may have changed since the last show: so do their hints (editing/R9). */
    fun refreshHints() {
        val keys = frame?.keys ?: return
        if (keys.indices.all { hints.text(it, shifted = false) == hintOf(keys[it].key)?.off }) return
        fitLabels()
        invalidate()
    }

    /** The hint drawn now on [index], or null. */
    internal fun shownHint(index: Int): String? = if (tracker.isPressed(index)) null else hints.text(index, shift != ShiftState.OFF)

    /** Text size of [index]'s hint, and where its pixels and the label's go, for tests. */
    internal fun hintInk(index: Int, hint: RectF, label: RectF): Float {
        val p = checkNotNull(paints)
        val placed = checkNotNull(frame).keys[index]
        hints.bounds(index, shift != ShiftState.OFF, p, hint)
        hints.labelInk(placed.plate, displayLabel(placed.key), labelSizes[index], labelPaint(index, placed.key, p), label)
        return hints.sizeOf(index)
    }

    internal fun labelSize(index: Int) = labelSizes[index]

    /** Where [index]'s label is drawn, for tests; false until laid out and themed. */
    internal fun labelBounds(index: Int, out: RectF): Boolean {
        val f = frame ?: return false
        val p = paints ?: return false
        val placed = f.keys[index]
        val space = placed.key.type == Key.Type.SPACE
        val paint = if (space) p.secondarySmall else labelPaint(index, placed.key, p)
        val base = paint.textSize
        if (!space) paint.textSize = labelSizes[index]
        val w = paint.measureText(if (space) spaceLabel else displayLabel(placed.key))
        val cy = placed.plate.centerY()
        val baseline = cy - (paint.ascent() + paint.descent()) / 2
        out.set(placed.plate.centerX() - w / 2, baseline + paint.ascent(), placed.plate.centerX() + w / 2, baseline + paint.descent())
        paint.textSize = base
        return true
    }

    override fun onDraw(canvas: Canvas) {
        val p = paints ?: return
        val f = frame ?: return
        bounds.set(0f, keyboardTop.toFloat(), width.toFloat(), height.toFloat())
        painter.background(canvas, bounds, weave, p)
        val keys = f.keys
        val strip = numberRowKeys()
        if (strip > 0) {
            bounds.set(0f, keyboardTop.toFloat(), width.toFloat(), keys[0].hit.bottom)
            painter.numberRowBand(canvas, bounds, p)
        }
        for (i in keys.indices) {
            val placed = keys[i]
            val key = placed.key
            if (i < strip) {
                painter.numberRowDigit(canvas, placed.plate, tracker.isPressed(i), p)
            } else {
                painter.keyPlate(canvas, placed.plate, kind(key), tracker.isPressed(i), p)
            }
            val icon = Icons.forKey(key.type, shift, enterAction.icon)
            when {
                icon != null -> {
                    painter.icon(canvas, placed.plate, icons[icon])
                }

                key.type == Key.Type.SPACE -> {
                    if (spaceLabel.isNotEmpty()) painter.label(canvas, placed.plate, spaceLabel, p.secondarySmall)
                }

                key.label.isNotEmpty() -> {
                    val paint = labelPaint(i, key, p)
                    val base = paint.textSize
                    paint.textSize = labelSizes[i]
                    painter.label(canvas, placed.plate, displayLabel(key), paint)
                    paint.textSize = base
                }
            }
        }
        for (i in keys.indices) {
            if (!tracker.isPressed(i)) hints.draw(canvas, i, shift != ShiftState.OFF, p)
        }
        // Popups last, over the neighbouring keys.
        for (i in keys.indices) {
            if (isPopupShown(i)) painter.pressPopup(canvas, keys[i].plate, keys[i].hit, displayLabel(keys[i].key), p)
        }
        if (longPress.isOpen) drawLongPress(canvas, longPress, p)
        if (popupExit.running) drawPopupExit(canvas, p)
        // A glide's trail goes under no popup (glide/R5).
        if (trail.draw(canvas, p.glideTrail, SystemClock.uptimeMillis())) postInvalidateOnAnimation()
    }

    private fun drawLongPress(canvas: Canvas, popup: LongPressPopup, p: PaintSet) {
        drawn = popup
        painter.longPressPopup(canvas, popup.bounds, popup.items, popup.selected, cellOf, p, popupIcon)
    }

    /** The popup that leaves, whole in a layer, so its parts never show through each other. */
    private fun drawPopupExit(canvas: Canvas, p: PaintSet) {
        val alpha = popupExit.alpha(SystemClock.uptimeMillis())
        if (alpha == 0) return
        val label = popupExit.label
        if (label == null) {
            exitLayer.set(popupExit.longPress.bounds)
        } else {
            painter.pressPopupBounds(popupExit.plate, popupExit.hit, width.toFloat(), exitLayer)
        }
        // Room for the shadow.
        exitLayer.inset(-labelPadding, -labelPadding)
        val restore = if (alpha < FadeOut.OPAQUE) canvas.saveLayerAlpha(exitLayer, alpha) else canvas.save()
        if (label == null) {
            drawLongPress(canvas, popupExit.longPress, p)
        } else {
            painter.pressPopup(canvas, popupExit.plate, popupExit.hit, label, p)
        }
        canvas.restoreToCount(restore)
        postInvalidateOnAnimation()
    }

    // Keys are virtual accessibility nodes (KeyboardAccessibility); taps are not view clicks.
    @Suppress("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val f = frame ?: return false
        if (event.actionMasked == MotionEvent.ACTION_DOWN || event.actionMasked == MotionEvent.ACTION_POINTER_DOWN) endPopupExit()
        // A gesture that starts above the keys belongs to the suggestion strip under this view (suggestions/R5).
        if (event.actionMasked == MotionEvent.ACTION_DOWN && event.y < keyboardTop) return false
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            marginPointers = 0
            abovePointer = NONE
        }
        followAbove(event)
        if (ignoresMargin(event, f)) return true
        val changed =
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                    // Another finger while alternatives are open: they close, nothing is committed.
                    val dropped = longPress.isOpen && tracker.drop(longPressPointer)
                    closeLongPress()
                    endSwipe(cancel = true)
                    // Another finger ends the glide: its word goes before that finger's key (glide/R3).
                    val glided = finishGlide()
                    val i = event.actionIndex
                    var index = f.keyAt(event.getX(i), event.getY(i))
                    val down = tracker.down(event.getPointerId(i), index)
                    // A rollover commit may have switched the page: the finger presses the key now under it
                    // (typing/R4), unless the emoji panel took the keys' place.
                    val shown = frame
                    if (shown !== f) {
                        tracker.cancelAll()
                        index = if (shown != null && isVisible) shown.keyAt(event.getX(i), event.getY(i)) else NONE
                        tracker.down(event.getPointerId(i), index)
                    }
                    if (shown != null && index >= 0) {
                        pressed(index, event.getPointerId(i), shown, event.getX(i), event.getY(i))
                        if (glides && layer == Layer.LETTERS && GlideKeys.isLetter(shown.keys[index].key)) {
                            // The edge keys' touch areas are wider.
                            val width = shown.keys[index].plate.width() + KeyGeometry.GAP * density
                            glide.down(event.getPointerId(i), index, width, event.getX(i), event.getY(i), event.eventTime)
                        }
                        swipeKind(shown.keys[index].key.type)?.let { kind ->
                            swipePointer = event.getPointerId(i)
                            swipeKind = kind
                            swipeX = event.getX(i)
                            swipeY = event.getY(i)
                        }
                    }
                    down || dropped || glided
                }

                MotionEvent.ACTION_MOVE -> {
                    var any = false
                    for (i in 0 until event.pointerCount) {
                        val id = event.getPointerId(i)
                        if (isMarginPointer(id)) continue
                        if (id == longPressPointer && !longPress.isOpen) {
                            longPressX = event.getX(i)
                            longPressY = event.getY(i)
                        }
                        if (longPress.isOpen && id == longPressPointer) {
                            val before = longPress.selected
                            longPress.move(event.getX(i), event.getY(i))
                            any = longPress.selected != before || any
                        } else if (glide.follows(id) && glides(event, i, f)) {
                            any = true
                        } else if (id == swipePointer && (swiping || swiped(event.getX(i), event.getY(i)))) {
                            any = swipe(id, event.getX(i), f.keyAt(event.getX(i), event.getY(i))) || any
                        } else {
                            any = tracker.move(id, f.keyAt(event.getX(i), event.getY(i))) || any
                        }
                    }
                    any
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                    val i = event.actionIndex
                    val id = event.getPointerId(i)
                    if (id == swipePointer) endSwipe(cancel = false)
                    if (glide.follows(id) && glides(event, i, f)) {
                        finishGlide()
                    } else if (longPress.isOpen && id == longPressPointer) {
                        tracker.drop(id)
                        val shortcuts = longPress.shortcuts
                        val items = longPress.items
                        longPress.move(event.getX(i), event.getY(i))
                        val item = items.getOrNull(longPress.selected)
                        // A shortcut opens something else or changes the keys: one motion at a time.
                        closeLongPress(fades = fades(event) && (item == null || shortcuts.isEmpty()))
                        if (item != null) {
                            if (shortcuts.isEmpty()) onAlternative(item) else onShortcut(shortcuts[items.indexOf(item)])
                        }
                        true
                    } else {
                        if (glide.follows(id)) glide.cancel()
                        if (fades(event)) leavePopup(id, f)
                        tracker.up(id)
                    }
                }

                MotionEvent.ACTION_CANCEL -> {
                    marginPointers = 0
                    endSwipe(cancel = true)
                    cancelGlide()
                    val open = longPress.isOpen
                    closeLongPress()
                    tracker.cancelAll() || open
                }

                else -> false
            }
        if (repeatIndex != NONE && !tracker.isPressed(repeatIndex)) stopRepeat()
        if (longPressIndex != NONE && !longPress.isOpen && !tracker.isPressed(longPressIndex)) closeLongPress()
        if (changed) invalidate()
        return true
    }

    /**
     * A finger that goes down in a side margin, and its lift, do nothing: no key, no feedback, and the
     * other fingers' keys, popups and repeats go on (typing/R17). True when [event] is one of those.
     */
    private fun ignoresMargin(event: MotionEvent, f: KeyboardFrame): Boolean {
        val i = event.actionIndex
        val id = event.getPointerId(i)
        return when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val margin = f.insets != SideInsets.NONE && f.inMargin(event.getX(i))
                val ignored = (margin || event.getY(i) < keyboardTop) && id < Int.SIZE_BITS
                if (ignored) marginPointers = marginPointers or (1 shl id)
                ignored
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                val ignored = isMarginPointer(id)
                if (ignored) marginPointers = marginPointers and (1 shl id).inv()
                ignored
            }

            else -> false
        }
    }

    /**
     * Another finger touches above the keys: the held ones commit first, as on another key (typing/R4), and what shows
     * there gets its gesture (suggestions/R5). A stroke, a swipe or a repeat under way, or a popup drawn there, only ends.
     */
    private fun followAbove(event: MotionEvent) {
        val i = event.actionIndex
        when (event.actionMasked) {
            MotionEvent.ACTION_POINTER_DOWN -> {
                if (event.getY(i) >= keyboardTop) return
                val x = event.getX(i)
                val margin = !insets.contains(x, width.toFloat())
                if (margin) return
                val ends = glide.gliding || swiping || repeated || popupAt(x, event.getY(i))
                if (!ends && abovePointer == NONE) {
                    abovePointer = event.getPointerId(i)
                    aboveSince = event.eventTime
                    // Before the held keys: they may change what shows under this finger.
                    sendAbove(event, i, MotionEvent.ACTION_DOWN)
                }
                fingerBeside()
            }

            MotionEvent.ACTION_MOVE -> {
                val above = if (abovePointer == NONE) NONE else event.findPointerIndex(abovePointer)
                if (above != NONE) sendAbove(event, above, MotionEvent.ACTION_MOVE)
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                if (abovePointer == NONE || event.getPointerId(i) != abovePointer) return
                abovePointer = NONE
                sendAbove(event, i, MotionEvent.ACTION_UP)
            }

            MotionEvent.ACTION_CANCEL -> {
                if (abovePointer == NONE) return
                abovePointer = NONE
                sendAbove(event, i, MotionEvent.ACTION_CANCEL)
            }
        }
    }

    private fun sendAbove(event: MotionEvent, i: Int, action: Int) {
        val own = MotionEvent.obtain(aboveSince, event.eventTime, action, event.getX(i), event.getY(i), event.metaState)
        own.source = event.source
        try {
            onAbove(own)
        } finally {
            own.recycle()
        }
    }

    /** Pointer [i] of [event] moved or lifted: whether it is drawing a word. Once it is, its key's press, popup and timer end (glide/R3). */
    private fun glides(event: MotionEvent, i: Int, f: KeyboardFrame): Boolean {
        val already = glide.gliding
        if (!glide.move(event, i, f.keyAt(event.getX(i), event.getY(i)))) return false
        if (!already) {
            tracker.drop(event.getPointerId(i))
            closeLongPress()
            trailFadeMs = trailFade()
        }
        trail.follow(glide)
        return true
    }

    /** The glide under way, if any, ends: its word is asked for. */
    private fun finishGlide(): Boolean {
        val drawn = glide.finish() ?: return false
        trail.lift(SystemClock.uptimeMillis(), trailFadeMs)
        invalidate()
        placedLetters()?.let { onGlide(drawn, it) }
        return true
    }

    /** The glide under way, if any, writes nothing, and its trail is erased. */
    internal fun cancelGlide() {
        if (glide.gliding) invalidate()
        glide.cancel()
        trail.clear()
    }

    /** How much of the trail shows now, for tests. */
    internal val trailStrength: Float get() = trail.strength(SystemClock.uptimeMillis())

    private fun isMarginPointer(id: Int) = id < Int.SIZE_BITS && marginPointers and (1 shl id) != 0

    private fun pressed(index: Int, pointer: Int, f: KeyboardFrame, x: Float, y: Float) {
        val key = f.keys[index].key
        onPress(key)
        if (key.type == Key.Type.DELETE) {
            stopRepeat()
            repeatIndex = index
            repeatHandler.postDelayed(repeat, ViewConfiguration.getKeyRepeatTimeout().toLong())
        }
        if (key.longPress.isNotEmpty() || holds(key) || shortcuts(key).isNotEmpty()) {
            repeatHandler.removeCallbacks(longPressTimer)
            longPressIndex = index
            longPressPointer = pointer
            longPressX = x
            longPressY = y
            repeatHandler.postDelayed(longPressTimer, longPressDelay)
        }
    }

    /** The key was held for [longPressDelay]: its alternatives open, the first one selected (editing/R2). */
    private fun openLongPress() {
        val f = frame ?: return
        val index = longPressIndex
        if (index == NONE || !tracker.isPressed(index)) return
        val placed = f.keys[index]
        if (openPopup(index, placed.key, placed.plate, placed.hit, longPressX, longPressY)) {
            // From here on, sliding selects in the popup (editing/R2).
            glide.cancel()
            invalidate()
            accessibility.contentChanged()
            return
        }
        // Shortcuts gone since the press (e.g. the device locked): the key types as a tap would.
        if (!holds(placed.key)) return
        // A hold action: the key is released without typing.
        tracker.drop(longPressPointer)
        if (swipePointer == longPressPointer && !swiping) swipePointer = NONE
        longPressIndex = NONE
        longPressPointer = NONE
        invalidate()
        onHold()
    }

    /** Whether the finger moved from where it went down past the touch slop, mostly sideways; the delete gesture only goes left. */
    private fun swiped(x: Float, y: Float): Boolean {
        val dx = abs(x - swipeX)
        return dx > touchSlop && dx >= abs(y - swipeY) && (swipeKind != Swipe.DELETE || x < swipeX)
    }

    /** The gesture a press on a key of [type] may start, if any (languages/R3, gestures/R1, R2). */
    private fun swipeKind(type: Key.Type): Swipe? = when {
        type == Key.Type.SPACE && cursorSwipe -> Swipe.CURSOR
        type == Key.Type.SPACE && languageSwipe -> Swipe.LANGUAGE
        type == Key.Type.DELETE && deleteSwipe -> Swipe.DELETE
        else -> null
    }

    /**
     * [pointer]'s swipe at [x], over [key]: the key press is dropped (nothing typed) and the gesture acts; true when
     * the view must redraw.
     */
    private fun swipe(pointer: Int, x: Float, key: Int): Boolean {
        val first = !swiping
        if (first) {
            swiping = true
            // Delete is still a tap until its first word, unless it was repeating.
            if (swipeKind != Swipe.DELETE || repeated) tracker.drop(pointer)
            stopRepeat()
            closeLongPress()
            // Steps count from where the move passed the slop, not from the touch down.
            swipeX += if (x > swipeX) touchSlop else -touchSlop
        }
        when (swipeKind) {
            Swipe.LANGUAGE -> {
                // One switch per swipe.
                val direction = if (x > swipeX) 1 else -1
                endSwipe(cancel = true)
                onSpaceSwipe(direction)
            }

            Swipe.CURSOR -> {
                val steps = ((x - swipeX) / gestureStep).toInt()
                if (steps != swipeSteps) onCursorMove(steps - swipeSteps)
                swipeSteps = steps
            }

            Swipe.DELETE -> {
                val words = wordsAt(swipeX - x)
                if (words != swipeSteps) {
                    swipeSteps = words
                    val released = !wordsSelected && tracker.drop(pointer)
                    wordsSelected = true
                    onDeleteWords(words)
                    return released || first
                }
                if (!wordsSelected) return tracker.move(pointer, key) || first
            }
        }
        return first
    }

    /** Words the delete gesture covers at [travel] past the slop: one per step, each kept until the finger comes back [wordBack]. */
    private fun wordsAt(travel: Float): Int {
        val reached = (travel / wordStep).toInt()
        val kept = ceil((travel + wordBack) / wordStep).toInt() - 1
        return maxOf(reached, minOf(swipeSteps, kept), 0)
    }

    /** Ends the swipe in progress; a delete gesture deletes its words unless [cancel]. */
    private fun endSwipe(cancel: Boolean) {
        val deleting = wordsSelected
        val words = swipeSteps
        swipePointer = NONE
        swiping = false
        swipeSteps = 0
        wordsSelected = false
        if (deleting) onDeleteWordsEnd(if (cancel) 0 else words)
    }

    private enum class Swipe { LANGUAGE, CURSOR, DELETE }

    /** Hold on delete repeats with the system timings (typing/R6); the lift after repeats types nothing. */
    private fun repeatDelete() {
        if (repeatIndex == NONE) return
        repeated = true
        typeKey(repeatIndex)
        repeatHandler.postDelayed(repeat, ViewConfiguration.getKeyRepeatDelay().toLong())
    }

    private fun commit(index: Int) {
        val skip = index == repeatIndex && repeated
        if (index == repeatIndex) stopRepeat()
        if (!skip) typeKey(index)
    }

    private fun stopRepeat() {
        repeatHandler.removeCallbacks(repeat)
        repeatIndex = NONE
        repeated = false
    }

    /**
     * Another field starts: gestures, popups and repeats end. Only a character key goes on held, and types
     * if its page and layout stay (typing/R4).
     */
    internal fun fieldChanged() {
        if (longPress.isOpen) tracker.drop(longPressPointer)
        closeLongPress()
        endSwipe(cancel = true)
        cancelGlide()
        endPopupExit()
        stopRepeat()
        tracker.cancel { !isCharacter(it) }
        if (!isCharacter(accessibility.hovered)) accessibility.dropHover()
        invalidate()
    }

    private fun isCharacter(index: Int) = frame?.keys?.getOrNull(index)?.let { kind(it.key) } == KeyKind.CHARACTER

    private fun cancelTouches() {
        accessibility.dropHover()
        endSwipe(cancel = true)
        cancelGlide()
        tracker.cancelAll()
        stopRepeat()
        closeLongPress()
        endPopupExit()
    }

    /** A finger went down beside or above the keys: as on another key, the held ones commit and gestures end (typing/R4, R19). */
    internal fun fingerBeside() {
        if (longPress.isOpen) tracker.drop(longPressPointer)
        closeLongPress()
        endSwipe(cancel = true)
        finishGlide()
        tracker.down(NONE, NONE)
        stopRepeat()
        invalidate()
    }

    private fun kind(key: Key) = when (key.type) {
        Key.Type.CHARACTER, Key.Type.SPACE, Key.Type.CURRENCY -> KeyKind.CHARACTER
        Key.Type.SHIFT, Key.Type.DELETE, Key.Type.LAYER, Key.Type.EMOJI, Key.Type.SPACER -> KeyKind.FUNCTION
        Key.Type.ENTER -> KeyKind.ACTION
    }

    /** How many of the frame's first keys form the number row strip (theme/R9): every page that shows it, with all its rows. */
    internal fun numberRowKeys(): Int {
        val l = keyboardLayout ?: return 0
        return if (l.numberRow && l.rows(layer).size == l.rows.size) l.rows.first().size else 0
    }

    private fun labelPaint(index: Int, key: Key, p: PaintSet): Paint = if (index < numberRowKeys()) p.numberRowLabel else labelPaint(key, p)

    private fun labelPaint(key: Key, p: PaintSet): Paint = when (key.type) {
        Key.Type.ENTER -> p.onAccentLabel
        Key.Type.LAYER -> p.keyLabelSmall
        else -> p.keyLabel
    }

    companion object {
        private const val NONE = -1

        /** Holding the key opens a menu instead of typing (editing/R9). */
        internal const val MENU_HINT = "…"

        /** Height in px of the strip above the keys that holds the top row's press popups. */
        fun popupStrip(density: Float, pitch: RowPitch): Int =
            ceil(KeyboardPainter(density).pressPopupRise(pitch.plateDp * density)).toInt()
    }
}
