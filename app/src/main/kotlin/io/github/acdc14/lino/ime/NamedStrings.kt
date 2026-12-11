package io.github.acdc14.lino.ime

import android.content.Context

/** The string resource named [name], or null; layouts are data, so their string keys are looked up by name. */
fun Context.namedString(name: String): String? {
    @Suppress("DiscouragedApi")
    val id = resources.getIdentifier(name, "string", packageName)
    return if (id != 0) resources.getString(id) else null
}
