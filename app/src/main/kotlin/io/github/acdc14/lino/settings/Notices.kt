package io.github.acdc14.lino.settings

import org.json.JSONException
import org.json.JSONObject

/** A license the app ships: its display name and the asset with its text. */
data class License(val id: String, val name: String, val textAsset: String)

/** A bundled component (runtime dependency or data) under [license], with the [attribution] lines it came with, quoted. */
data class Component(val id: String, val license: String, val attribution: List<String> = emptyList())

/**
 * Open-source notices (settings/R6), from `assets/notices.json`: every runtime dependency and its
 * license. A packaging error if missing or invalid, since the notices are a license obligation.
 */
data class Notices(val licenses: Map<String, License>, val components: List<Component>) {
    companion object {
        const val ASSET = "notices.json"

        fun parse(text: String): Notices = try {
            val json = JSONObject(text)
            val licenses = json.getJSONObject(LICENSES)
            val byId =
                licenses.keys().asSequence().associateWith { id ->
                    val license = licenses.getJSONObject(id)
                    License(id, license.getString(NAME), license.getString(TEXT))
                }
            val list = json.getJSONArray(COMPONENTS)
            val components =
                (0 until list.length()).map { i ->
                    val c = list.getJSONObject(i)
                    val attribution = c.optJSONArray(ATTRIBUTION)
                    val lines = List(attribution?.length() ?: 0) { attribution!!.getString(it) }
                    Component(c.getString(ID), c.getString(LICENSE), lines).also {
                        check(it.license in byId) { "notices: unknown license ${it.license}" }
                    }
                }
            Notices(byId, components)
        } catch (e: JSONException) {
            throw IllegalStateException("notices asset invalid", e)
        }

        private const val LICENSES = "licenses"
        private const val COMPONENTS = "components"
        private const val NAME = "name"
        private const val TEXT = "text"
        private const val ID = "id"
        private const val LICENSE = "license"
        private const val ATTRIBUTION = "attribution"
    }
}
