package io.github.acdc14.lino.layout

import java.io.File

/** The bundled currency table, read from the source tree. */
object CurrencyFixtures {
    val TABLE = File("src/main/assets/currency.json")

    fun shipped(log: (String) -> Unit = {}) = Currencies({ TABLE.readText() }, log)

    /** Regions that give each main currency, plus an unknown one. */
    val REGIONS = listOf("MX", "ES", "GB", "US", "ZZ")
}
