package io.github.acdc14.lino.ime

import android.text.InputType
import android.view.inputmethod.EditorInfo

enum class FieldKind { TEXT, NUMBER, PHONE, DATETIME }

enum class EnterAction { NONE, GO, SEARCH, SEND, NEXT, DONE, PREVIOUS }

/**
 * What the keyboard reads from the untrusted [EditorInfo]: known values only (allowlist),
 * anything else falls back to plain text with no action. 003 always shows the text layout;
 * field layouts arrive in 007, Enter actions in 004.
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
            val action =
                when (info.imeOptions and EditorInfo.IME_MASK_ACTION) {
                    EditorInfo.IME_ACTION_GO -> EnterAction.GO
                    EditorInfo.IME_ACTION_SEARCH -> EnterAction.SEARCH
                    EditorInfo.IME_ACTION_SEND -> EnterAction.SEND
                    EditorInfo.IME_ACTION_NEXT -> EnterAction.NEXT
                    EditorInfo.IME_ACTION_DONE -> EnterAction.DONE
                    EditorInfo.IME_ACTION_PREVIOUS -> EnterAction.PREVIOUS
                    else -> EnterAction.NONE
                }
            return FieldInfo(kind, action)
        }
    }
}
