package io.github.acdc14.lino.learning

/** How new words are learned (learning/R1): not at all, only by hand from the strip, or also by typing. */
enum class LearningMode {
    OFF,
    MANUAL,
    AUTOMATIC;

    /** Whether stored words are suggested and the strip offers to add words (learning/R1, R6). */
    val usesWords: Boolean get() = this != OFF
}
