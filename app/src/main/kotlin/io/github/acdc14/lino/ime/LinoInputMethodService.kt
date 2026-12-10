package io.github.acdc14.lino.ime

import android.inputmethodservice.InputMethodService
import android.view.View

/** The Lino input method. Draws nothing yet: the keyboard view arrives in 003. */
class LinoInputMethodService : InputMethodService() {
    override fun onCreateInputView(): View = View(this)
}
