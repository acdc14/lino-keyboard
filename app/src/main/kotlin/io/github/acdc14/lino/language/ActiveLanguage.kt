package io.github.acdc14.lino.language

/**
 * The active language among the [enabled] ones (languages/R1, R4): the [stored] choice when it is
 * still enabled; an unknown or no longer enabled one gives the first enabled; with nothing stored,
 * the device language if enabled, else the first enabled. Each switch is handed to [save].
 */
class ActiveLanguage(val enabled: List<String>, deviceLanguage: String, stored: String?, private val save: (String) -> Unit) {
    init {
        require(enabled.isNotEmpty()) { "no enabled language" }
    }

    var current: String =
        when {
            stored != null -> stored.takeIf { it in enabled } ?: enabled.first()
            else -> deviceLanguage.takeIf { it in enabled } ?: enabled.first()
        }
        private set

    private val listeners = ArrayList<(String) -> Unit>()

    /** Called with the new language after each switch; the layout and, from 010, the dictionary follow it. */
    fun addListener(listener: (String) -> Unit) {
        listeners += listener
    }

    /** The language [step] places away in [enabled], cycling: 1 is the next, -1 the previous. */
    fun peek(step: Int): String = enabled[Math.floorMod(enabled.indexOf(current) + step, enabled.size)]

    /** Moves [step] places, saves and notifies; returns the new language. */
    fun cycle(step: Int): String {
        val language = peek(step)
        if (language == current) return language
        current = language
        save(language)
        listeners.forEach { it(language) }
        return language
    }

    companion object {
        /** Separates the languages of a stored enabled list. */
        const val SEPARATOR = ","

        /**
         * The enabled languages (languages/R1): the [stored] list (008) when it names an [available] one;
         * else only [deviceLanguage] if available, else [fallback].
         */
        fun enabled(stored: String?, deviceLanguage: String, fallback: String, available: (String) -> Boolean): List<String> {
            val chosen = stored?.split(SEPARATOR)?.filter(available)?.distinct().orEmpty()
            return chosen.ifEmpty { listOf(deviceLanguage.takeIf(available) ?: fallback) }
        }
    }
}
