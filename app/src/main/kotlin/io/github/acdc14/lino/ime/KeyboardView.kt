package io.github.acdc14.lino.ime

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeProvider
import androidx.annotation.RequiresApi
import io.github.acdc14.lino.R
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.layout.KeyboardFrame
import io.github.acdc14.lino.layout.KeyboardGeometry
import io.github.acdc14.lino.layout.Layer
import io.github.acdc14.lino.layout.Layout
import io.github.acdc14.lino.theme.KeyKind
import io.github.acdc14.lino.theme.KeyboardPainter
import io.github.acdc14.lino.theme.LinoTheme
import io.github.acdc14.lino.theme.PaintSet
import io.github.acdc14.lino.theme.RowPitch
import io.github.acdc14.lino.theme.ShiftState
import io.github.acdc14.lino.theme.Spacing
import io.github.acdc14.lino.theme.Weave
import java.util.Locale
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

    /** Hold time before a key's alternatives open (editing/R2). */
    var longPressDelay: Long = LongPressDelay.NORMAL.ms

    private val density = resources.displayMetrics.density
    private val painter = KeyboardPainter(density)
    private val bounds = RectF()
    private val labelPadding = Spacing.XS * density
    private val tracker = TouchTracker(::commit)
    private val repeatHandler = Handler(Looper.getMainLooper())
    private val repeat = Runnable(::repeatDelete)
    private var repeatIndex = NONE
    private var repeated = false
    private val accessibility = KeyboardAccessibility(this)
    internal val longPress = LongPressPopup(density, ViewConfiguration.get(context).scaledTouchSlop.toFloat())
    private val longPressTimer = Runnable(::openLongPress)
    private val cellOf: (Int) -> RectF = longPress::cell
    private var longPressIndex = NONE
    private var longPressPointer = NONE
    private var paints: PaintSet? = null
    private var weave: Weave? = null
    private var labelSizes = FloatArray(0)
    private var bottomInset = 0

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

    /** The page shown (editing/R1). */
    var layer: Layer = Layer.LETTERS
        set(value) {
            if (field == value) return
            field = value
            closeLongPress()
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

    var theme: LinoTheme? = null
        set(value) {
            if (field == value) return
            field = value
            paints = value?.let { PaintSet(it, density, resources.configuration.fontScale) }
            weave = value?.let { Weave(it, density) }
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

    init {
        isSoundEffectsEnabled = false
    }

    fun isKeyPressed(index: Int) = tracker.isPressed(index)

    /** Whether [index] shows its press popup: character keys only, never space or function keys. */
    fun isPopupShown(index: Int): Boolean {
        val f = frame ?: return false
        return f.keys[index].key.type == Key.Type.CHARACTER && tracker.isPressed(index) && longPress.key != index
    }

    /** Opens [index]'s alternatives without a touch (accessibility long click); false if it has none. */
    internal fun openAlternatives(index: Int): Boolean {
        val placed = frame?.keys?.getOrNull(index) ?: return false
        if (placed.key.longPress.isEmpty()) return false
        longPress.open(index, cased(placed.key.longPress), placed.plate, placed.hit, width.toFloat())
        invalidate()
        return true
    }

    /** Commits alternative [i] of the open popup and closes it. */
    internal fun commitAlternative(i: Int) {
        val item = longPress.items.getOrNull(i) ?: return
        closeLongPress()
        onAlternative(item)
    }

    internal fun closeLongPress() {
        repeatHandler.removeCallbacks(longPressTimer)
        longPressIndex = NONE
        longPressPointer = NONE
        if (!longPress.isOpen) return
        longPress.close()
        invalidate()
        accessibility.contentChanged()
    }

    /** Alternatives follow the shift state, like the key's label. */
    private fun cased(items: List<String>) = if (shift == ShiftState.OFF) items else items.map { it.uppercase(Locale.ROOT) }

    /** The label drawn on [key]: letters follow the shift state (typing/R5). */
    fun displayLabel(key: Key): String = if (shift != ShiftState.OFF && key.label == key.output) key.shiftedOutput else key.label

    /** What TalkBack reads for [key] (typing/R10). */
    fun describe(key: Key): String {
        key.a11yKey?.let { name ->
            @Suppress("DiscouragedApi") // layouts are data: their a11y keys are looked up by name
            val id = resources.getIdentifier(name, "string", context.packageName)
            if (id != 0) return resources.getString(id)
        }
        return when (key.type) {
            Key.Type.SHIFT -> resources.getString(R.string.KEY_SHIFT)

            Key.Type.DELETE -> resources.getString(R.string.KEY_DELETE)

            Key.Type.SPACE -> resources.getString(R.string.KEY_SPACE)

            Key.Type.ENTER -> resources.getString(enterAction.label)

            Key.Type.CHARACTER -> displayLabel(key)

            Key.Type.LAYER -> resources.getString(
                when (key.target) {
                    Layer.SYMBOLS -> R.string.KEY_SYMBOLS
                    Layer.SYMBOLS_2 -> R.string.KEY_MORE_SYMBOLS
                    Layer.LETTERS, null -> R.string.KEY_LETTERS
                }
            )
        }
    }

    /** Commits [index] as a tap would; used by accessibility clicks and touch exploration. */
    internal fun typeKey(index: Int) {
        frame?.let { onKey(it.keys[index].key) }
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
        val rows = keyboardLayout?.rows?.size ?: 0
        keyboardTop = popupStrip(density, pitch)
        val keyboard = Spacing.XS * density * 2 + pitch.pitchDp * density * rows
        setMeasuredDimension(width, keyboardTop + keyboard.toInt() + bottomInset)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) = place()

    private fun place() {
        val l = keyboardLayout
        frame =
            if (l != null && width > 0) KeyboardGeometry.place(l, width.toFloat(), density, pitch, keyboardTop.toFloat(), layer) else null
        fitLabels()
        invalidate()
    }

    /** Shrinks a label below the font-scale cap only when it wouldn't fit its plate, in either case. */
    private fun fitLabels() {
        val f = frame
        val p = paints
        if (f == null || p == null) return
        labelSizes = FloatArray(f.keys.size) { i ->
            val placed = f.keys[i]
            val key = placed.key
            val paint = labelPaint(key, p)
            if (key.label.isEmpty()) return@FloatArray paint.textSize
            val shifted = if (key.label == key.output) key.shiftedOutput else key.label
            val width = maxOf(paint.measureText(key.label), paint.measureText(shifted))
            val height = paint.descent() - paint.ascent()
            val fit = minOf(1f, (placed.plate.width() - labelPadding * 2) / width, (placed.plate.height() - labelPadding * 2) / height)
            paint.textSize * fit
        }
    }

    internal fun labelSize(index: Int) = labelSizes[index]

    /** Where [index]'s label is drawn, for tests; false until laid out and themed. */
    internal fun labelBounds(index: Int, out: RectF): Boolean {
        val f = frame ?: return false
        val p = paints ?: return false
        val placed = f.keys[index]
        val paint = labelPaint(placed.key, p)
        val base = paint.textSize
        paint.textSize = labelSizes[index]
        val w = paint.measureText(displayLabel(placed.key))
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
        weave?.let { painter.background(canvas, bounds, it) }
        val keys = f.keys
        for (i in keys.indices) {
            val placed = keys[i]
            val key = placed.key
            painter.keyPlate(canvas, placed.plate, kind(key), tracker.isPressed(i), p)
            when {
                key.type == Key.Type.SHIFT -> {
                    painter.shift(canvas, placed.plate, shift, p)
                }

                key.type == Key.Type.ENTER -> {
                    painter.enter(canvas, placed.plate, enterAction.icon, p)
                }

                key.label.isNotEmpty() -> {
                    val paint = labelPaint(key, p)
                    val base = paint.textSize
                    paint.textSize = labelSizes[i]
                    painter.label(canvas, placed.plate, displayLabel(key), paint)
                    paint.textSize = base
                }
            }
        }
        // Popups last, over the neighbouring keys.
        for (i in keys.indices) {
            if (isPopupShown(i)) painter.pressPopup(canvas, keys[i].plate, displayLabel(keys[i].key), p)
        }
        if (longPress.isOpen) {
            painter.longPressPopup(canvas, longPress.bounds, longPress.items, longPress.selected, cellOf, p)
        }
    }

    // Keys are virtual accessibility nodes (KeyboardAccessibility); taps are not view clicks.
    @Suppress("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val f = frame ?: return false
        val changed =
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                    // Another finger while alternatives are open: they close, nothing is committed.
                    val dropped = longPress.isOpen && tracker.drop(longPressPointer)
                    closeLongPress()
                    val i = event.actionIndex
                    val index = f.keyAt(event.getX(i), event.getY(i))
                    val down = tracker.down(event.getPointerId(i), index)
                    // A rollover commit may have switched the page: the index belongs to the old one.
                    if (frame !== f) {
                        tracker.cancelAll()
                    } else if (index >= 0) {
                        pressed(index, event.getPointerId(i), f)
                    }
                    down || dropped
                }

                MotionEvent.ACTION_MOVE -> {
                    var any = false
                    for (i in 0 until event.pointerCount) {
                        val id = event.getPointerId(i)
                        if (longPress.isOpen && id == longPressPointer) {
                            val before = longPress.selected
                            longPress.move(event.getX(i), event.getY(i))
                            any = longPress.selected != before || any
                        } else {
                            any = tracker.move(id, f.keyAt(event.getX(i), event.getY(i))) || any
                        }
                    }
                    any
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                    val i = event.actionIndex
                    val id = event.getPointerId(i)
                    if (longPress.isOpen && id == longPressPointer) {
                        tracker.drop(id)
                        val item = longPress.lift(event.getX(i), event.getY(i))
                        closeLongPress()
                        item?.let(onAlternative)
                        true
                    } else {
                        tracker.up(id)
                    }
                }

                MotionEvent.ACTION_CANCEL -> {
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

    private fun pressed(index: Int, pointer: Int, f: KeyboardFrame) {
        val key = f.keys[index].key
        onPress(key)
        if (key.type == Key.Type.DELETE) {
            stopRepeat()
            repeatIndex = index
            repeatHandler.postDelayed(repeat, ViewConfiguration.getKeyRepeatTimeout().toLong())
        }
        if (key.longPress.isNotEmpty()) {
            repeatHandler.removeCallbacks(longPressTimer)
            longPressIndex = index
            longPressPointer = pointer
            repeatHandler.postDelayed(longPressTimer, longPressDelay)
        }
    }

    /** The key was held for [longPressDelay]: its alternatives open, the first one selected (editing/R2). */
    private fun openLongPress() {
        val f = frame ?: return
        val index = longPressIndex
        if (index == NONE || !tracker.isPressed(index)) return
        val placed = f.keys[index]
        longPress.open(index, cased(placed.key.longPress), placed.plate, placed.hit, width.toFloat())
        invalidate()
        accessibility.contentChanged()
    }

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

    private fun cancelTouches() {
        tracker.cancelAll()
        stopRepeat()
        closeLongPress()
    }

    private fun kind(key: Key) = when (key.type) {
        Key.Type.CHARACTER, Key.Type.SPACE -> KeyKind.CHARACTER
        Key.Type.SHIFT, Key.Type.DELETE, Key.Type.LAYER -> KeyKind.FUNCTION
        Key.Type.ENTER -> KeyKind.ACTION
    }

    private fun labelPaint(key: Key, p: PaintSet): Paint = when (key.type) {
        Key.Type.ENTER -> p.onAccentLabel
        Key.Type.LAYER -> p.keyLabelSmall
        else -> p.keyLabel
    }

    companion object {
        private const val NONE = -1

        /** Height in px of the strip above the keys that holds the top row's press popups. */
        fun popupStrip(density: Float, pitch: RowPitch): Int =
            ceil(KeyboardPainter(density).pressPopupRise(pitch.plateDp * density)).toInt()
    }
}
