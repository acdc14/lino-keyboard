package io.github.acdc14.lino.ime

import android.view.KeyEvent
import android.view.inputmethod.InputConnection
import android.view.inputmethod.InputConnectionWrapper

/** The field's connection; every edit the keyboard sends through it also moves the [cursor] it expects (typing/R18). */
internal class TrackedConnection(private val field: InputConnection, private val cursor: ExpectedCursor) :
    InputConnectionWrapper(field, false) {
    override fun commitText(text: CharSequence, newCursorPosition: Int): Boolean {
        cursor.replaced(text.length, composing = false)
        return super.commitText(text, newCursorPosition)
    }

    override fun setComposingText(text: CharSequence, newCursorPosition: Int): Boolean {
        cursor.replaced(text.length, composing = true)
        return super.setComposingText(text, newCursorPosition)
    }

    override fun setComposingRegion(start: Int, end: Int): Boolean {
        cursor.composing(start, end)
        return super.setComposingRegion(start, end)
    }

    override fun finishComposingText(): Boolean {
        cursor.finished()
        return super.finishComposingText()
    }

    override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
        cursor.deletedBefore(beforeLength)
        return super.deleteSurroundingText(beforeLength, afterLength)
    }

    override fun setSelection(start: Int, end: Int): Boolean {
        cursor.selected(start, end)
        return super.setSelection(start, end)
    }

    /** Only delete is sent as a key: at the start of the text it changes nothing, elsewhere its effect isn't known. */
    override fun sendKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN && field.getTextBeforeCursor(1, 0)?.length != 0) cursor.lose()
        return super.sendKeyEvent(event)
    }
}
