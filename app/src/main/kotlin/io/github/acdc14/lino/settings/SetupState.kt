package io.github.acdc14.lino.settings

/** What the setup card asks for (settings/R2). */
enum class SetupState {
    /** Lino is not an enabled input method: the card opens the system input method settings. */
    NOT_ENABLED,

    /** Enabled but another keyboard is in use: the card opens the system picker. */
    NOT_CURRENT,

    /** Enabled and in use: no card. */
    READY
    ;

    companion object {
        fun of(enabled: Boolean, current: Boolean): SetupState = when {
            !enabled -> NOT_ENABLED
            !current -> NOT_CURRENT
            else -> READY
        }
    }
}
