package io.github.acdc14.lino.debug

import android.app.Activity
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import io.github.acdc14.lino.R

/**
 * Debug-only host for E2E tests: one field per input type, found by resource id
 * (`field_text`, `field_number`…) from UiAutomator. The text field starts focused with the
 * keyboard shown, so tests don't depend on tapping it.
 */
class TestHostActivity : Activity() {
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
        setContentView(column)
        findViewById<View>(R.id.field_text).requestFocus()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) getSystemService(InputMethodManager::class.java).showSoftInput(currentFocus, InputMethodManager.SHOW_IMPLICIT)
    }

    companion object {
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
