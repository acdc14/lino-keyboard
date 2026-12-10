package io.github.acdc14.lino.theme

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MotionTest {
    @Test
    fun `components read motion from tokens`() {
        val offenders =
            listOf(File("src/main/kotlin"), File("src/debug/kotlin"))
                .flatMap { it.walkTopDown().filter { f -> f.extension == "kt" && f.name != "Motion.kt" }.toList() }
                .flatMap { file ->
                    file.readLines().mapIndexedNotNull { i, line ->
                        if (LITERAL_TIMING.containsMatchIn(line)) "${file.path}:${i + 1}: ${line.trim()}" else null
                    }
                }
        assertTrue(offenders.joinToString("\n"), offenders.isEmpty())
    }

    @Test
    fun `reduced motion disables transitions`() {
        val off = Motion(animatorScale = 0f)
        assertEquals(listOf(0L, 0L, 0L, 0L, 0L, 0L), listOf(off.short, off.medium, off.long, off.popupEnter, off.popupExit, off.panelSwap))
    }

    @Test
    fun `durations follow tokens and scale`() {
        val normal = Motion(animatorScale = 1f)
        assertEquals(MotionTokens.SHORT_MS, normal.short)
        assertEquals(MotionTokens.MEDIUM_MS, normal.medium)
        assertEquals(MotionTokens.LONG_MS, normal.long)
        assertEquals(0L, normal.popupEnter)
        assertEquals(MotionTokens.SHORT_MS, normal.popupExit)
        assertEquals(MotionTokens.SHORT_MS * 2, Motion(animatorScale = 2f).short)
    }

    private companion object {
        /** A duration or easing written as a literal instead of read from [MotionTokens]. */
        val LITERAL_TIMING =
            Regex(
                "(setDuration|setStartDelay|tween|durationMillis\\s*=|duration\\s*=|delayMillis\\s*=|" +
                    "PathInterpolator|CubicBezierEasing)\\s*\\(?\\s*[0-9]"
            )
    }
}
