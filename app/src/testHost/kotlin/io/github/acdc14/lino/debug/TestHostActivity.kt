package io.github.acdc14.lino.debug

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.text.InputFilter
import android.text.InputType
import android.view.View
import android.view.Window
import android.view.WindowInsets
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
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
 * `tap_target` (the rest of the screen) counts taps that reach the app. `--ez no_auto_show true`
 * leaves the field unfocused and the keyboard hidden until the field is tapped, as a user would (typing/R14);
 * the field's content description then holds its on-screen center, `x,y`. `--ez untyped true` makes the text field
 * give no input type, as terminals do (field-layouts/R1); `--ez no_suggestions true` makes it ask for no
 * suggestions (suggestions/R14); `--ei max_length N` limits its text (suggestions/R7). No title bar, and the fields
 * start below the status bar: drawn edge to edge (target SDK 35+), a title bar would cover the first field.
 */
class TestHostActivity : Activity() {
    private var autoShow = true

    @SuppressLint("SetTextI18n") // debug-only test host: counters and action ids, not user text
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        autoShow = !intent.getBooleanExtra(EXTRA_NO_AUTO_SHOW, false)
        if (!autoShow) {
            window.setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            )
        }
        val column =
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setOnApplyWindowInsetsListener { view, insets ->
                    view.setPadding(0, statusBarTop(insets), 0, 0)
                    insets
                }
            }
        FIELDS.forEach { (fieldId, type) ->
            column.addView(
                HostField(this, untyped = fieldId == R.id.field_text && intent.getBooleanExtra(EXTRA_UNTYPED, false)).apply {
                    id = fieldId
                    val declined = fieldId == R.id.field_text && intent.getBooleanExtra(EXTRA_NO_SUGGESTIONS, false)
                    inputType = if (declined) type or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS else type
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
            intent.getIntExtra(EXTRA_MAX_LENGTH, 0).takeIf { it > 0 }?.let { filters = arrayOf(InputFilter.LengthFilter(it)) }
            setOnEditorActionListener { _, action, _ ->
                lastAction.text = action.toString()
                true
            }
            if (autoShow) {
                requestFocus()
            } else {
                // Every layout: the status bar padding arrives after the first one.
                viewTreeObserver.addOnGlobalLayoutListener {
                    val at = IntArray(2)
                    getLocationOnScreen(at)
                    contentDescription = "${at[0] + width / 2},${at[1] + height / 2}"
                }
            }
        }
    }

    @Suppress("DEPRECATION") // systemWindowInsetTop is the API 29 way
    private fun statusBarTop(insets: WindowInsets) =
        if (Build.VERSION.SDK_INT >=
            Build.VERSION_CODES.R
        ) {
            insets.getInsets(WindowInsets.Type.systemBars()).top
        } else {
            insets.systemWindowInsetTop
        }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus &&
            autoShow
        ) {
            getSystemService(InputMethodManager::class.java).showSoftInput(currentFocus, InputMethodManager.SHOW_IMPLICIT)
        }
    }

    /** An [EditText] by itself takes no keyboard without an input type; [untyped] tells the keyboard it has none, as terminals do. */
    @SuppressLint("AppCompatCustomView", "ViewConstructor") // debug-only test host, built in code
    private class HostField(context: Context, private val untyped: Boolean) : EditText(context) {
        override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection? =
            super.onCreateInputConnection(outAttrs).also { if (untyped) outAttrs.inputType = InputType.TYPE_NULL }
    }

    companion object {
        const val EXTRA_ACTION = "ime_action"
        const val EXTRA_UNTYPED = "untyped"
        const val EXTRA_NO_SUGGESTIONS = "no_suggestions"
        const val EXTRA_MAX_LENGTH = "max_length"
        const val EXTRA_NO_AUTO_SHOW = "no_auto_show"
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
                R.id.field_password to (InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD),
                R.id.field_decimal to
                    (InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED or InputType.TYPE_NUMBER_FLAG_DECIMAL)
            )
    }
}
