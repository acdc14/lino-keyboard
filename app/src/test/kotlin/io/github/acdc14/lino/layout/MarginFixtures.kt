package io.github.acdc14.lino.layout

import android.text.InputType
import io.github.acdc14.lino.field.FieldPolicy
import java.io.File

/** Every layout the side margins apply to (typing/R17): es and en with and without the number row, the text fields and the pads. */
object MarginFixtures {
    fun layouts(): List<Pair<String, Layout>> {
        val pads = FieldLayouts(DirLayoutSource(File("src/main/assets/pads"))) { throw AssertionError(it) }
        val text = InputType.TYPE_CLASS_TEXT
        val fields =
            listOf(
                "text" to text,
                "email" to (text or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS),
                "url" to (text or InputType.TYPE_TEXT_VARIATION_URI),
                "password" to (text or InputType.TYPE_TEXT_VARIATION_PASSWORD),
                "number" to InputType.TYPE_CLASS_NUMBER,
                "decimal" to (InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_SIGNED or InputType.TYPE_NUMBER_FLAG_DECIMAL),
                "phone" to InputType.TYPE_CLASS_PHONE,
                "datetime" to InputType.TYPE_CLASS_DATETIME
            )
        val out = ArrayList<Pair<String, Layout>>()
        for (letters in listOf(LayoutFixtures.ES, LayoutFixtures.EN)) {
            for (numberRow in listOf(false, true)) {
                for ((name, type) in fields) {
                    out += "${letters.language} $name row=$numberRow" to pads.select(FieldPolicy.from(type, 0), letters, numberRow)
                }
            }
        }
        return out
    }

    fun layers(layout: Layout): List<Layer> = listOf(Layer.LETTERS) + layout.layers.keys.filter { it != Layer.LETTERS }
}
