package io.github.acdc14.lino.ime

import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.text.InputType
import android.text.TextUtils
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnectionWrapper
import io.github.acdc14.lino.clipboard.ClipboardHistory
import io.github.acdc14.lino.emoji.EmojiGroup
import io.github.acdc14.lino.emoji.EmojiPanelView
import io.github.acdc14.lino.language.ActiveLanguage
import io.github.acdc14.lino.layout.Key
import io.github.acdc14.lino.prefs.AppPrefs
import io.github.acdc14.lino.prefs.PrefsStore
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.theme.DockSide
import java.time.Duration
import java.util.concurrent.Executor
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.util.ReflectionHelpers

/** A text field with a cursor or selection and a composing region, as the app's side of the InputConnection. */
class FakeField : InputConnectionWrapper(null, false) {
    val text = StringBuilder()
    var selStart = 0
    var selEnd = 0

    /** The composing region, -1 when there is none (suggestions/R7). */
    var composingStart = -1
    var composingEnd = -1
    val composing: String? get() = if (composingStart < 0) null else text.substring(composingStart, composingEnd)
    val actions = mutableListOf<Int>()
    val keyEvents = mutableListOf<Int>()

    /** A selection report as the app sends it; it waits in [reports] until a test delivers it (typing/R18). */
    data class Report(val oldStart: Int, val oldEnd: Int, val start: Int, val end: Int, val composingStart: Int, val composingEnd: Int)

    val reports = ArrayDeque<Report>()
    private var last = Report(0, 0, 0, 0, -1, -1)
    private var batch = 0

    /** Letters that would make the text longer are dropped. */
    var maxLength = Int.MAX_VALUE

    /** Some apps never report the composing region. */
    var reportsRegion = true

    private inline fun edit(change: () -> Unit): Boolean {
        batch++
        change()
        batch--
        report()
        return true
    }

    /** Queues a report if the selection or the region changed, as a TextView does after each edit or batch. */
    fun report() {
        val now = Report(
            last.start,
            last.end,
            selStart,
            selEnd,
            if (reportsRegion) composingStart else -1,
            if (reportsRegion) composingEnd else -1
        )
        if (batch > 0 || now.copy(oldStart = last.oldStart, oldEnd = last.oldEnd) == last) return
        last = now
        reports += now
    }

    /** A new field with [value]: what the last one had to report is gone. */
    fun open(value: String, cursor: Int) {
        set(value, minOf(cursor, value.length))
        report()
        reports.clear()
    }

    fun set(value: String, start: Int = value.length, end: Int = start) {
        text.clear().append(value)
        selStart = start
        selEnd = end
        composingStart = -1
        composingEnd = -1
    }

    /** Replaces the composing text, or else the selection, with [value]; the cursor goes after it. */
    private fun replace(value: CharSequence): Int {
        val start = if (composingStart >= 0) composingStart else selStart
        val end = if (composingStart >= 0) composingEnd else selEnd
        val fits = value.take(maxOf(0, maxLength - (text.length - (end - start))))
        text.replace(start, end, fits.toString())
        selStart = start + fits.length
        selEnd = selStart
        return start
    }

    private fun dropRegion() {
        composingStart = -1
        composingEnd = -1
    }

    override fun commitText(text: CharSequence, newCursorPosition: Int): Boolean = edit {
        replace(text)
        dropRegion()
    }

    override fun setComposingText(text: CharSequence, newCursorPosition: Int): Boolean = edit {
        composingStart = replace(text)
        composingEnd = selStart
        if (composingStart == composingEnd) dropRegion()
    }

    override fun setComposingRegion(start: Int, end: Int): Boolean = edit {
        composingStart = start
        composingEnd = end
    }

    override fun finishComposingText(): Boolean = edit { dropRegion() }

    override fun getTextAfterCursor(n: Int, flags: Int): CharSequence = text.substring(selEnd, minOf(text.length, selEnd + n))

    override fun getSelectedText(flags: Int): CharSequence? = if (selStart == selEnd) null else text.substring(selStart, selEnd)

    override fun getTextBeforeCursor(n: Int, flags: Int): CharSequence = text.substring(maxOf(0, selStart - n), selStart)

    override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean = edit {
        text.delete(selEnd, minOf(text.length, selEnd + afterLength))
        text.delete(selStart - beforeLength, selStart)
        selStart -= beforeLength
        selEnd = selStart
        dropRegion()
    }

    override fun getCursorCapsMode(reqModes: Int): Int = TextUtils.getCapsMode(text, selStart, reqModes)

    override fun setSelection(start: Int, end: Int): Boolean = edit {
        selStart = start
        selEnd = end
    }

    override fun beginBatchEdit(): Boolean {
        batch++
        return true
    }

    override fun endBatchEdit(): Boolean {
        batch--
        report()
        return true
    }

    override fun performEditorAction(editorAction: Int): Boolean {
        actions += editorAction
        return true
    }

    override fun sendKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) keyEvents += event.keyCode
        return true
    }
}

/**
 * The service with its keyboard laid out at 360 dp and a fake text field; [configure] runs before the first show.
 * [languages] are stored as the enabled list (es and en, as 006's ACs assume); null stores none (the default, languages/R1).
 * [cursorGesture] off (stored) gives space swipes to the language switch, as 006's ACs assume (gestures/R3).
 */
class ImeHarness(
    info: EditorInfo? = textField(),
    languages: List<String>? = BOTH_LANGUAGES,
    cursorGesture: Boolean = false,
    configure: LinoInputMethodService.() -> Unit = {}
) {
    val service: LinoInputMethodService = Robolectric.buildService(LinoInputMethodService::class.java).create().get()
    val frame = service.onCreateInputView() as ImeFrame
    val view = frame.keyboard
    val input = FakeField()
    val text: String get() = input.text.toString()
    var now = 0L
    val announcements = mutableListOf<String>()
    var pickerShown = 0

    init {
        service.connection = { input }
        service.clock = { now }
        service.announce = { announcements += it }
        AppPrefs.writer = Executor(Runnable::run)
        // The stores live as long as the process and tell their keyboards: those of finished tests would never be freed.
        val stores: MutableMap<String, PrefsStore> = ReflectionHelpers.getField(AppPrefs, "stores")
        stores.keys.removeAll { !it.startsWith(service.filesDir.path) }
        val histories: MutableMap<PrefsStore, *> = ReflectionHelpers.getStaticField(ClipboardHistory::class.java, "histories")
        histories.keys.retainAll(stores.values.toSet())
        val scale = Settings.Global.getFloat(service.contentResolver, ANIMATIONS, 0f)
        Settings.Global.putFloat(service.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, scale)
        languages?.let { service.prefs.putString(LinoInputMethodService.KEY_ENABLED, it.joinToString(ActiveLanguage.SEPARATOR)) }
        service.prefs.putString(SettingsRepository.KEY_CURSOR_GESTURE, cursorGesture.toString())
        service.showPicker = { pickerShown++ }
        service.touchExploration = { false }
        service.headset = { false }
        service.emojiLoader = Executor(Runnable::run)
        // Dictionaries stay unloaded unless a test runs the loader itself.
        service.suggestionLoader = Executor {}
        service.glideLoader = Executor(Runnable::run)
        service.emojiRenderable = { true }
        service.configure()
        service.onStartInput(info, false)
        service.onStartInputView(info, false)
        layOut(frame)
    }

    /** Stores a setting as the settings screen would, then shows the keyboard again in [info] (settings/R4). */
    fun setting(key: String, value: String, info: EditorInfo? = textField()) {
        service.prefs.putString(key, value)
        service.onStartInputView(info, false)
        layOut(frame)
    }

    fun tap(output: String) = output.forEach { c ->
        val (x, y) = center(c.toString())
        touch(MotionEvent.ACTION_DOWN, 0, x, y)
        touch(MotionEvent.ACTION_UP, 0, x, y)
    }

    fun type(text: String) = text.forEach { tap(it.toString()) }

    fun center(output: String): Pair<Float, Float> {
        val key = view.frame!!.keys.first { it.key.output == output }
        return key.plate.centerX() to key.plate.centerY()
    }

    fun index(output: String) = view.frame!!.keys.indexOfFirst { it.key.output == output }

    /** Index of the key drawn with [label] (layer keys have no output). */
    fun indexOfLabel(label: String) = view.frame!!.keys.indexOfFirst { it.key.label == label }

    /** Taps the key drawn with [label]. */
    fun tapLabel(label: String) {
        val key = view.frame!!.keys[indexOfLabel(label)]
        touch(MotionEvent.ACTION_DOWN, 0, key.plate.centerX(), key.plate.centerY())
        touch(MotionEvent.ACTION_UP, 0, key.plate.centerX(), key.plate.centerY())
    }

    /** Swipes on the space bar from its center by [dx] px, in [steps] moves, and lifts. */
    fun swipeSpace(dx: Float, steps: Int = 4) {
        val key = view.frame!!.keys[index(Key.Type.SPACE)].plate
        val x = key.centerX()
        val y = key.centerY()
        touch(MotionEvent.ACTION_DOWN, 0, x, y)
        for (i in 1..steps) touch(MotionEvent.ACTION_MOVE, 0, x + dx * i / steps, y)
        touch(MotionEvent.ACTION_UP, 0, x + dx, y)
    }

    /** Holds the first key of [type] past the long-press delay and lifts. */
    fun hold(type: Key.Type) {
        val key = view.frame!!.keys[index(type)].plate
        touch(MotionEvent.ACTION_DOWN, 0, key.centerX(), key.centerY())
        advance(LongPressDelay.NORMAL.ms + 1)
        touch(MotionEvent.ACTION_UP, 0, key.centerX(), key.centerY())
    }

    /** Holds the key typing [output] in the bottom row until its popup opens, and chooses item [i] of it; returns the items. */
    fun chooseHeld(output: String, i: Int = 0): List<String> {
        val bottom = view.frame!!.keys.last { it.key.output == output }.plate
        touch(MotionEvent.ACTION_DOWN, 0, bottom.centerX(), bottom.centerY())
        advance(view.longPressDelay)
        val items = view.longPress.items.toList()
        var x = bottom.centerX()
        var y = bottom.centerY()
        // The first item is preselected: choosing it takes no move.
        if (i > 0) {
            val cell = view.longPress.cell(i)
            x = cell.centerX()
            y = cell.centerY()
            touch(MotionEvent.ACTION_MOVE, 0, x, y)
        }
        touch(MotionEvent.ACTION_UP, 0, x, y)
        layOut(frame)
        return items
    }

    /** Tells the service the field's selection changed, as the editor would after an edit or a tap (suggestions/R7). */
    fun selectionChanged(start: Int = input.selStart, end: Int = start) {
        val old = input.selStart
        input.selStart = start
        input.selEnd = end
        service.onUpdateSelection(old, old, start, end, input.composingStart, input.composingEnd)
    }

    /** Delivers the [count] oldest waiting reports, or with [merged] only the last of them, as a slow app would (typing/R18). */
    fun deliver(count: Int = input.reports.size, merged: Boolean = false) {
        val due = List(count) { input.reports.removeFirst() }
        val sent = if (merged &&
            due.isNotEmpty()
        ) {
            listOf(due.last().copy(oldStart = due.first().oldStart, oldEnd = due.first().oldEnd))
        } else {
            due
        }
        sent.forEach { service.onUpdateSelection(it.oldStart, it.oldEnd, it.start, it.end, it.composingStart, it.composingEnd) }
    }

    /** Moves to another, empty field. */
    fun newField(info: EditorInfo) {
        service.onFinishInputView(false)
        input.open("", info.initialSelStart.coerceAtLeast(0))
        service.onStartInput(info, false)
        service.onStartInputView(info, false)
        layOut(frame)
    }

    /** The app restarts the field that has the focus, now described by [info] (field-layouts/R8). */
    fun restart(info: EditorInfo = textField()) {
        info.initialSelStart = input.selStart
        info.initialSelEnd = input.selEnd
        service.onStartInput(info, true)
        service.onStartInputView(info, true)
        layOut(frame)
    }

    /** The user taps in the field at [position]: the composing region stays, as in a TextView. Its report waits. */
    fun tapField(position: Int) {
        input.setSelection(position, position)
    }

    /** The app sets its text to [value], cursor at the end. Its report waits. */
    fun appSets(value: String) {
        input.set(value)
        input.report()
    }

    /** Empties the field and tells the keyboard. */
    fun clear() {
        appSets("")
        deliver()
    }

    /** Runs what the main looper has queued (the emoji catalog arriving), then lays the frame out as the next pass would. */
    fun idle() {
        shadowOf(Looper.getMainLooper()).idle()
        layOut(frame)
    }

    /** Taps the emoji key and lays out the panel (emoji/R2). */
    fun openEmoji() {
        tap(Key.Type.EMOJI)
        idle()
        layOut(frame)
    }

    /** A tap at ([x], [y]) in [target]'s coordinates. */
    fun tapIn(target: View, x: Float, y: Float) {
        val now = SystemClock.uptimeMillis()
        for (action in listOf(MotionEvent.ACTION_DOWN, MotionEvent.ACTION_UP)) {
            val event = MotionEvent.obtain(now, now, action, x, y, 0)
            target.dispatchTouchEvent(event)
            event.recycle()
        }
        layOut(frame)
    }

    /** A press at ([x], [y]) in [target]'s coordinates held for [ms] before lifting. */
    fun holdIn(target: View, x: Float, y: Float, ms: Long) {
        val start = SystemClock.uptimeMillis()
        val down = MotionEvent.obtain(start, start, MotionEvent.ACTION_DOWN, x, y, 0)
        target.dispatchTouchEvent(down)
        down.recycle()
        advance(ms)
        val now = SystemClock.uptimeMillis()
        val up = MotionEvent.obtain(start, now, MotionEvent.ACTION_UP, x, y, 0)
        target.dispatchTouchEvent(up)
        up.recycle()
        layOut(frame)
    }

    /** Taps [emoji] in the panel, scrolling to it first. */
    fun tapEmoji(emoji: String) {
        val cell = checkNotNull(frame.panel.cellOf(emoji)) { "$emoji not in the panel" }
        tapIn(frame.panel, cell.bounds.centerX(), cell.bounds.centerY())
    }

    /** Taps the panel's first target of [kind] (a tab: the one for [group]). */
    internal fun tapPanel(kind: EmojiPanelView.Kind, group: EmojiGroup? = null) {
        val t = frame.panel.targets().first { it.kind == kind && (group == null || it.group == group) }
        tapIn(frame.panel, t.bounds.centerX(), t.bounds.centerY())
    }

    /** Holds the emoji panel's clear button until it clears (emoji/R9). */
    fun holdClear() {
        val t = frame.panel.targets().first { it.kind == EmojiPanelView.Kind.CLEAR }
        holdIn(frame.panel, t.bounds.centerX(), t.bounds.centerY(), LongPressDelay.NORMAL.ms)
    }

    /** Runs the main looper's delayed work for [ms] (long-press and repeat timers). */
    fun advance(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

    /** As [touch], through the whole frame, which gives each finger to the view under it; ([x], [y]) are in the frame. */
    fun touchFrame(action: Int, pointer: Int, x: Float, y: Float) = touch(action, pointer, x, y, frame)

    /** The center of the key typing [output], in the frame. */
    fun centerInFrame(output: String): Pair<Float, Float> = center(output).let { (x, y) -> x to y + view.top }

    /** The center of a side strip button, in the frame (typing/R19). */
    internal fun sideButton(button: SideStripView.Button): Pair<Float, Float> =
        frame.sideStrip.bounds(button).let { it.centerX() + frame.sideStrip.left to it.centerY() + frame.sideStrip.top }

    internal fun tapSide(button: SideStripView.Button) {
        val (x, y) = sideButton(button)
        touchFrame(MotionEvent.ACTION_DOWN, 0, x, y)
        touchFrame(MotionEvent.ACTION_UP, 0, x, y)
        idle()
    }

    /** Turns one-handed mode on at [side], as a stored choice, and shows the keyboard again; null turns it off. */
    fun oneHanded(side: DockSide?, info: EditorInfo? = textField()) {
        side?.let { service.prefs.putString(OneHandedMode.KEY_SIDE, it.name.lowercase()) }
        setting(OneHandedMode.KEY_ON, if (side == null) OneHandedMode.OFF else OneHandedMode.ON, info)
    }

    fun index(type: Key.Type) = view.frame!!.keys.indexOfFirst { it.key.type == type }

    /** Taps the first key of [type]. */
    fun tap(type: Key.Type) {
        val key = view.frame!!.keys[index(type)]
        touch(MotionEvent.ACTION_DOWN, 0, key.plate.centerX(), key.plate.centerY())
        touch(MotionEvent.ACTION_UP, 0, key.plate.centerX(), key.plate.centerY())
    }

    /** One pointer event; [x], [y] are the acting pointer's, the others stay where they went down. */
    fun touch(action: Int, pointer: Int, x: Float, y: Float, target: View = view) {
        down[pointer] = x to y
        val ids = down.keys.sorted()
        val props = ids.map { id -> MotionEvent.PointerProperties().apply { this.id = id } }.toTypedArray()
        val coords = ids.map { id ->
            MotionEvent.PointerCoords().apply {
                this.x = down.getValue(id).first
                this.y = down.getValue(id).second
            }
        }.toTypedArray()
        val masked =
            when {
                ids.size > 1 && action == MotionEvent.ACTION_DOWN -> MotionEvent.ACTION_POINTER_DOWN
                ids.size > 1 && action == MotionEvent.ACTION_UP -> MotionEvent.ACTION_POINTER_UP
                else -> action
            }
        val full = masked or (ids.indexOf(pointer) shl MotionEvent.ACTION_POINTER_INDEX_SHIFT)
        val now = SystemClock.uptimeMillis()
        val event = MotionEvent.obtain(now, now, full, ids.size, props, coords, 0, 0, 1f, 1f, 0, 0, 0, 0)
        target.dispatchTouchEvent(event)
        event.recycle()
        if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) down.remove(pointer)
    }

    private val down = HashMap<Int, Pair<Float, Float>>()

    companion object {
        const val WIDTH_DP = 360
        val BOTH_LANGUAGES = listOf("es", "en")

        private const val ANIMATIONS = "test_animations"

        /** The system's animation scale for the keyboards made after this: off otherwise, as most tests look at the final state. */
        fun animations(scale: Float) {
            Settings.Global.putFloat(RuntimeEnvironment.getApplication().contentResolver, ANIMATIONS, scale)
        }

        fun textField() = EditorInfo().apply { inputType = InputType.TYPE_CLASS_TEXT }

        fun layOut(view: View) {
            val width = (WIDTH_DP * view.resources.displayMetrics.density).toInt()
            view.measure(
                View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
            )
            view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        }
    }
}
