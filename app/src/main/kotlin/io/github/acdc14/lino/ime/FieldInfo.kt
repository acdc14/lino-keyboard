package io.github.acdc14.lino.ime

import android.text.InputType
import android.view.inputmethod.EditorInfo
import io.github.acdc14.lino.R
import io.github.acdc14.lino.theme.EnterIcon

enum class FieldKind { TEXT, NUMBER, PHONE, DATETIME }

/** What Enter does (typing/R7): [NONE] inserts a newline, the others call `performEditorAction`. */
enum class EnterAction(val imeAction: Int, val icon: EnterIcon, val label: Int) {
    NONE(EditorInfo.IME_ACTION_NONE, EnterIcon.RETURN, R.string.KEY_ENTER),
    GO(EditorInfo.IME_ACTION_GO, EnterIcon.GO, R.string.KEY_GO),
    SEARCH(EditorInfo.IME_ACTION_SEARCH, EnterIcon.SEARCH, R.string.KEY_SEARCH),
    SEND(EditorInfo.IME_ACTION_SEND, EnterIcon.SEND, R.string.KEY_SEND),
    NEXT(EditorInfo.IME_ACTION_NEXT, EnterIcon.NEXT, R.string.KEY_NEXT),
    DONE(EditorInfo.IME_ACTION_DONE, EnterIcon.DONE, R.string.KEY_DONE),
    PREVIOUS(EditorInfo.IME_ACTION_PREVIOUS, EnterIcon.PREVIOUS, R.string.KEY_PREVIOUS)
}

/**
 * What the keyboard reads from the untrusted [EditorInfo]: known values only (allowlist),
 * anything else falls back to plain text with no action. 003 always shows the text layout;
 * field layouts arrive in 007.
 */
data class FieldInfo(val kind: FieldKind, val action: EnterAction) {
    companion object {
        val DEFAULT = FieldInfo(FieldKind.TEXT, EnterAction.NONE)

        fun from(info: EditorInfo?): FieldInfo {
            if (info == null) return DEFAULT
            val kind =
                when (info.inputType and InputType.TYPE_MASK_CLASS) {
                    InputType.TYPE_CLASS_NUMBER -> FieldKind.NUMBER
                    InputType.TYPE_CLASS_PHONE -> FieldKind.PHONE
                    InputType.TYPE_CLASS_DATETIME -> FieldKind.DATETIME
                    else -> FieldKind.TEXT
                }
            val multiLine =
                info.inputType and InputType.TYPE_MASK_CLASS == InputType.TYPE_CLASS_TEXT &&
                    info.inputType and InputType.TYPE_TEXT_FLAG_MULTI_LINE != 0
            val noAction = info.imeOptions and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0
            val masked = info.imeOptions and EditorInfo.IME_MASK_ACTION
            val action =
                if (multiLine || noAction) {
                    EnterAction.NONE
                } else {
                    EnterAction.entries.firstOrNull { it != EnterAction.NONE && it.imeAction == masked } ?: EnterAction.NONE
                }
            return FieldInfo(kind, action)
        }
    }
}
