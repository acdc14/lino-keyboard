package io.github.acdc14.lino.ime

import android.os.Build
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher
import androidx.annotation.RequiresApi

/** Where the keyboard asks the system for Back; null callback: it doesn't want it any more. */
internal fun interface BackSource {
    fun take(onBack: (() -> Unit)?)
}

/**
 * The system's Back while a panel or the search is open (emoji/R2). Since Android 13 it can go to callbacks and
 * hide the keyboard without any key event; with nothing registered, Back and its animation are the system's.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class WindowBack(private val dispatcher: () -> OnBackInvokedDispatcher?) : BackSource {
    private var registered: Pair<OnBackInvokedDispatcher, OnBackInvokedCallback>? = null

    override fun take(onBack: (() -> Unit)?) {
        registered?.let { (from, callback) -> from.unregisterOnBackInvokedCallback(callback) }
        registered = null
        if (onBack == null) return
        val to = dispatcher() ?: return
        val callback = OnBackInvokedCallback { onBack() }
        // Above the system's own callback for the keyboard, whichever was registered last.
        to.registerOnBackInvokedCallback(OnBackInvokedDispatcher.PRIORITY_OVERLAY, callback)
        registered = to to callback
    }
}

/** Takes Back from the source while [open], once, however many times it is told. */
internal class PanelBack(source: () -> BackSource?, private val onBack: () -> Unit) {
    private val source by lazy(source)

    var open = false
        set(value) {
            if (field == value) return
            field = value
            source?.take(if (value) onBack else null)
        }
}
