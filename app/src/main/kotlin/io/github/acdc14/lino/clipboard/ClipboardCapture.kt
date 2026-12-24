package io.github.acdc14.lino.clipboard

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.util.Log

/** The system clipboard as [ClipboardCapture] sees it; tests fake it. */
interface SystemClips {
    /** What the clip says of itself, without its content. */
    fun description(): ClipDescription?

    fun clip(): ClipData?

    /** Calls [listener] on each copy, until [stop]. */
    fun listen(listener: () -> Unit)

    fun stop()
}

class AndroidClips(private val manager: ClipboardManager) : SystemClips {
    private var listener: ClipboardManager.OnPrimaryClipChangedListener? = null

    override fun description(): ClipDescription? = manager.primaryClipDescription

    override fun clip(): ClipData? = manager.primaryClip

    override fun listen(listener: () -> Unit) {
        stop()
        this.listener = ClipboardManager.OnPrimaryClipChangedListener { listener() }.also(manager::addPrimaryClipChangedListener)
    }

    override fun stop() {
        listener?.let(manager::removePrimaryClipChangedListener)
        listener = null
    }
}

/**
 * Adds each text copied to [history] while it runs (clipboard/R1). A clip is untrusted: its description is checked
 * before its content is read, and again on what was read, since another copy can come in between. Whatever can't
 * be told to be safe is skipped. [now] is the history's clock and [wall] the one the system stamps clips with.
 */
class ClipboardCapture(
    private val clips: SystemClips,
    private val history: ClipboardHistory,
    private val focus: FocusLog,
    private val now: () -> Long,
    private val wall: () -> Long,
    private val locked: () -> Boolean
) {
    private var since = 0L

    /** The last clip judged, by its stamp: some systems announce the same one twice. */
    private var lastStamp = 0L

    var running = false
        private set

    /** Copies made from now on are kept; the clip already there isn't read. */
    fun start() {
        if (running) return
        running = true
        since = now()
        clips.listen(::onCopied)
    }

    fun stop() {
        if (!running) return
        running = false
        clips.stop()
    }

    private fun onCopied() {
        if (!running) return
        try {
            val announced = clips.description() ?: return
            if (announced.timestamp == lastStamp) return
            lastStamp = announced.timestamp
            if (copiedAt(announced) == null) return
            val clip = clips.clip() ?: return
            val description = clip.description ?: return
            val at = copiedAt(description) ?: return
            lastStamp = description.timestamp
            // Never coerceToText: it can open another app's content provider.
            val text = clip.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text ?: return
            if (text.length <= MAX_LENGTH && text.isNotBlank()) history.add(text.toString(), at)
        } catch (e: RuntimeException) {
            // The exception type only: its message may quote the clip.
            Log.w(TAG, "clip skipped: ${e.javaClass.simpleName}")
        }
    }

    /** When the clip was copied, on [now]'s clock, or null when it must not be kept. */
    private fun copiedAt(clip: ClipDescription): Long? {
        if (locked() || !clip.hasMimeType(TEXT) || sensitive(clip)) return null
        val age = wall() - clip.timestamp
        if (clip.timestamp <= 0 || age < 0) return null
        val at = now() - age
        return at.takeIf { it > since && focus.safeAt(it) }
    }

    /** Marked sensitive, or marked with something that isn't a plain "no". */
    private fun sensitive(clip: ClipDescription): Boolean {
        val extras = clip.extras ?: return false
        return extras.containsKey(SENSITIVE) && extras.getBoolean(SENSITIVE, true)
    }

    companion object {
        /** `ClipDescription.EXTRA_IS_SENSITIVE`, a constant only from API 33; apps set it on every version. */
        const val SENSITIVE = "android.content.extra.IS_SENSITIVE"

        /** Longer texts are skipped, not cut. */
        const val MAX_LENGTH = 10_000
        private const val TEXT = "text/*"
        private const val TAG = "LinoClipboard"
    }
}
