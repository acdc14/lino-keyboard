package io.github.acdc14.lino.debug

import android.annotation.SuppressLint
import android.app.Activity
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import io.github.acdc14.lino.R

/**
 * Debug-only host for E2E tests: one field per input type, found by resource id
 * (`field_text`, `field_number`…) from UiAutomator. The text field starts focused with the
 * keyboard shown, so tests don't depend on tapping it. `--es ime_action none|go|search|send|next|previous|done`
 * sets the text field's Enter action; `last_action` shows the last editor action it received and
 * `tap_target` (the rest of the screen) counts taps that reach the app.
 */
class TestHostActivity : Activity() {
    @SuppressLint("SetTextI18n") // debug-only test host: counters and action ids, not user text
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        FIELDS.forEach { (fieldId, type) ->
            column.addView(
                EditText(this).apply {
                    id = fieldId
                    inputType = type
                    importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
                }
            )
        }
        val lastAction = TextView(this).apply { id = R.id.last_action }
        column.addView(lastAction)
        var taps = 0
        column.addView(
            TextView(this).apply {
                id = R.id.tap_target
                text = "0"
                setOnClickListener { text = (++taps).toString() }
            },
            LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
        )
        setContentView(column)
        findViewById<EditText>(R.id.field_text).apply {
            ACTIONS[intent.getStringExtra(EXTRA_ACTION)]?.let { imeOptions = it }
            setOnEditorActionListener { _, action, _ ->
                lastAction.text = action.toString()
                true
            }
            requestFocus()
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) getSystemService(InputMethodManager::class.java).showSoftInput(currentFocus, InputMethodManager.SHOW_IMPLICIT)
    }

    companion object {
        const val EXTRA_ACTION = "ime_action"
        val ACTIONS =
            mapOf(
                "none" to EditorInfo.IME_ACTION_NONE,
                "go" to EditorInfo.IME_ACTION_GO,
                "search" to EditorInfo.IME_ACTION_SEARCH,
                "send" to EditorInfo.IME_ACTION_SEND,
                "next" to EditorInfo.IME_ACTION_NEXT,
                "previous" to EditorInfo.IME_ACTION_PREVIOUS,
                "done" to EditorInfo.IME_ACTION_DONE
            )

        val FIELDS =
            listOf(
                R.id.field_text to InputType.TYPE_CLASS_TEXT,
                R.id.field_number to InputType.TYPE_CLASS_NUMBER,
                R.id.field_phone to InputType.TYPE_CLASS_PHONE,
                R.id.field_email to (InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS),
                R.id.field_url to (InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI),
                R.id.field_password to (InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
            )
    }
}
