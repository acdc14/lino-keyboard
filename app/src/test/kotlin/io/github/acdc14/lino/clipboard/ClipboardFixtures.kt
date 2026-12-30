package io.github.acdc14.lino.clipboard

import android.content.ClipData
import android.content.ClipDescription
import android.os.PersistableBundle
import android.os.SystemClock
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.ime.ImeHarness
import io.github.acdc14.lino.ime.LinoInputMethodService
import io.github.acdc14.lino.ime.LongPressDelay
import io.github.acdc14.lino.settings.SettingsRepository
import io.github.acdc14.lino.suggest.SuggestFixtures
import org.robolectric.util.ReflectionHelpers
import org.robolectric.util.ReflectionHelpers.ClassParameter

/** The system clipboard: it stamps each copy with [wall] and counts how often its content is read. */
class FakeClips(private val wall: () -> Long) : SystemClips {
    private var current: ClipData? = null
    private var listener: (() -> Unit)? = null
    val listening: Boolean get() = listener != null
    var reads = 0
        private set

    override fun description(): ClipDescription? = current?.description

    override fun clip(): ClipData? = current.also { reads++ }

    override fun listen(listener: () -> Unit) {
        this.listener = listener
    }

    override fun stop() {
        listener = null
    }

    /** Copies [text], marked [sensitive] if given; its notice waits for [announce] when [silent]. */
    fun copy(text: String, sensitive: Boolean? = null, silent: Boolean = false) {
        val clip = ClipData.newPlainText("", text)
        sensitive?.let { clip.description.extras = PersistableBundle().apply { putBoolean(ClipboardCapture.SENSITIVE, it) } }
        copy(clip, silent)
    }

    fun copy(clip: ClipData, silent: Boolean = false) {
        // The system's own setter is hidden from apps.
        ReflectionHelpers.callInstanceMethod<Any?>(
            clip.description,
            "setTimestamp",
            ClassParameter.from(Long::class.javaPrimitiveType, wall())
        )
        current = clip
        if (!silent) announce()
    }

    fun announce() {
        listener?.invoke()
    }
}

/** A keyboard whose clipboard is [clips]; the date is [wall], moved by [ImeHarness.advance] and by [dateShift]. */
class ClipboardRig(
    info: EditorInfo = ImeHarness.textField(),
    on: Boolean = true,
    language: String = "es",
    before: FakeClips.() -> Unit = {},
    configure: LinoInputMethodService.() -> Unit = {}
) {
    var dateShift = 0L
    private val wall = { DATE + dateShift + SystemClock.elapsedRealtime() }
    val clips = FakeClips(wall).apply(before)
    val ime =
        SuggestFixtures.harness(info, language) {
            this.clips = { this@ClipboardRig.clips }
            wallClock = wall
            prefs.putString(SettingsRepository.KEY_CLIPBOARD_HISTORY, on.toString())
            configure()
        }
    val history: ClipboardHistory = ClipboardHistory.of(ime.service)
    val texts: List<String> get() = history.items.map { it.text }

    /** Copies each of [all], a moment apart. */
    fun copy(vararg all: String) = all.forEach {
        ime.advance(MOMENT)
        clips.copy(it)
    }

    /** Chooses the comma menu's last item, the clipboard. */
    fun openPanel(output: String = ",") {
        val items = ime.chooseHeld(output, menuSize() - 1)
        check(items.last() == ime.service.getString(io.github.acdc14.lino.R.string.SHORTCUT_CLIPBOARD)) { "$items" }
    }

    /** Settings, one-handed mode and the clipboard, and the language with several enabled. */
    private fun menuSize() = if (ime.service.languages.enabled.size > 1) 4 else 3

    internal fun target(kind: ClipboardPanelView.Kind, text: String? = null) =
        ime.frame.clipboard.targets().first { it.kind == kind && (text == null || it.text == text) }

    internal fun has(kind: ClipboardPanelView.Kind) = ime.frame.clipboard.targets().any { it.kind == kind }

    internal fun tap(kind: ClipboardPanelView.Kind, text: String? = null) {
        val t = target(kind, text)
        ime.tapIn(ime.frame.clipboard, t.bounds.centerX(), t.bounds.centerY())
    }

    /** Holds the clear button until it clears (emoji/R9). */
    fun holdClear() {
        val t = target(ClipboardPanelView.Kind.CLEAR)
        ime.holdIn(ime.frame.clipboard, t.bounds.centerX(), t.bounds.centerY(), LongPressDelay.NORMAL.ms)
    }

    companion object {
        const val DATE = 1_766_000_000_000L
        const val MOMENT = 1_000L
    }
}
