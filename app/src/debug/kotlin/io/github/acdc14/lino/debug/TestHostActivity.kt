package io.github.acdc14.lino.debug

import android.app.Activity
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout

/**
 * Debug-only host for E2E tests: one field per input type, found by tag
 * (`field_text`, `field_number`…) from UiAutomator.
 */
class TestHostActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        FIELDS.forEach { (tag, type) ->
            column.addView(
                EditText(this).apply {
                    this.tag = tag
                    inputType = type
                    importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
                }
            )
        }
        setContentView(column)
    }

    companion object {
        val FIELDS =
            listOf(
                "field_text" to InputType.TYPE_CLASS_TEXT,
                "field_number" to InputType.TYPE_CLASS_NUMBER,
                "field_phone" to InputType.TYPE_CLASS_PHONE,
                "field_email" to (InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS),
                "field_url" to (InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI),
                "field_password" to (InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD)
            )
    }
}
