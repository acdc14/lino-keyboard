package io.github.acdc14.lino.field

import android.text.InputType
import android.view.inputmethod.EditorInfo

/** Which keyboard a field gets (field-layouts/R1). */
enum class LayoutKind { TEXT, NUMBER, PHONE, DATETIME, EMAIL, URL, PASSWORD, NUMERIC_PASSWORD }

/**
 * What a field allows, from its untrusted `EditorInfo` values (field-layouts/R1): known class,
 * variation and flag bits only (allowlist); anything else is plain text with the defaults.
 * Suggestions (011) and learning (013) obey [suggestions] and [learning].
 */
data class FieldPolicy(
    val kind: LayoutKind = LayoutKind.TEXT,
    /** The field's caps flags (`TYPE_TEXT_FLAG_CAP_*`) for `getCursorCapsMode` (editing/R3); 0 = no auto caps. */
    val capsMode: Int = 0,
    val doubleSpacePeriod: Boolean = true,
    val suggestions: Boolean = true,
    val learning: Boolean = true,
    val emojiKey: Boolean = true,
    val keyPopup: Boolean = true,
    /** Number pad key (field-layouts/R2): `-` when signed. */
    val signed: Boolean = false,
    /** Suggestions show only because the user asks for them everywhere: the app asked for none (suggestions/R14). */
    val insisted: Boolean = false
) {
    /** Words may be learned, counted or added here (learning/R3): never where the app asked for no suggestions. */
    val learnsWords: Boolean get() = learning && !insisted

    /** Autocorrect may change words here (autocorrect/R4): where suggestions show, but never in addresses. */
    val autocorrect: Boolean get() = suggestions && kind != LayoutKind.EMAIL && kind != LayoutKind.URL

    /** Words can be written by sliding here (glide/R3): where they are corrected, so not in addresses. */
    val glide: Boolean get() = autocorrect

    /** A password of any kind, digits included. */
    val password: Boolean get() = kind == LayoutKind.PASSWORD || kind == LayoutKind.NUMERIC_PASSWORD

    companion object {
        val DEFAULT = FieldPolicy()

        /** A field without an input type, as in terminals: commands and sometimes secrets, taken as typed. */
        private val UNTYPED = FieldPolicy(doubleSpacePeriod = false, suggestions = false, learning = false)

        private const val CAPS_FLAGS =
            InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS or InputType.TYPE_TEXT_FLAG_CAP_WORDS or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES

        private val TEXT_KINDS =
            mapOf(
                InputType.TYPE_TEXT_VARIATION_PASSWORD to LayoutKind.PASSWORD,
                InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD to LayoutKind.PASSWORD,
                InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD to LayoutKind.PASSWORD,
                InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS to LayoutKind.EMAIL,
                InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS to LayoutKind.EMAIL,
                InputType.TYPE_TEXT_VARIATION_URI to LayoutKind.URL
            )

        /** Whether texts copied in the field may be remembered (clipboard/R1): not in password fields or private typing. */
        fun keepsCopies(inputType: Int, imeOptions: Int): Boolean =
            imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING == 0 && !from(inputType, imeOptions).password

        /** [alwaysSuggestions] lifts the no-suggestions flag of text, email and URL fields, and nothing else (suggestions/R14). */
        fun from(inputType: Int, imeOptions: Int, alwaysSuggestions: Boolean = false): FieldPolicy {
            if (inputType == InputType.TYPE_NULL) return UNTYPED
            val noLearning = imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0
            return when (inputType and InputType.TYPE_MASK_CLASS) {
                InputType.TYPE_CLASS_TEXT -> text(inputType, noLearning, alwaysSuggestions)
                InputType.TYPE_CLASS_NUMBER -> number(inputType, noLearning)
                InputType.TYPE_CLASS_PHONE -> pad(LayoutKind.PHONE, !noLearning)
                InputType.TYPE_CLASS_DATETIME -> pad(LayoutKind.DATETIME, !noLearning)
                else -> DEFAULT.copy(learning = !noLearning)
            }
        }

        private fun text(inputType: Int, noLearning: Boolean, alwaysSuggestions: Boolean): FieldPolicy {
            val kind = TEXT_KINDS[inputType and InputType.TYPE_MASK_VARIATION] ?: LayoutKind.TEXT
            val plain = kind == LayoutKind.TEXT
            val password = kind == LayoutKind.PASSWORD
            val declined = inputType and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0
            return FieldPolicy(
                kind = kind,
                capsMode = if (plain) inputType and CAPS_FLAGS else 0,
                doubleSpacePeriod = plain,
                suggestions = !password && (!declined || alwaysSuggestions),
                learning = plain && !noLearning,
                emojiKey = !password,
                keyPopup = !password,
                insisted = !password && declined && alwaysSuggestions
            )
        }

        private fun number(inputType: Int, noLearning: Boolean): FieldPolicy {
            if (inputType and InputType.TYPE_MASK_VARIATION == InputType.TYPE_NUMBER_VARIATION_PASSWORD) {
                return pad(LayoutKind.NUMERIC_PASSWORD, learning = false).copy(keyPopup = false)
            }
            return pad(LayoutKind.NUMBER, !noLearning).copy(signed = inputType and InputType.TYPE_NUMBER_FLAG_SIGNED != 0)
        }

        /** Pads: no suggestions, auto caps, double-space period or emoji key. */
        private fun pad(kind: LayoutKind, learning: Boolean) = FieldPolicy(
            kind = kind,
            doubleSpacePeriod = false,
            suggestions = false,
            learning = learning,
            emojiKey = false
        )
    }
}
