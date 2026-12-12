package io.github.acdc14.lino.theme

import java.io.File
import org.robolectric.RuntimeEnvironment

/** The icon set's drawable files, read from the source tree (module working directory). */
object IconFiles {
    val DIR = File("src/main/res/drawable")
    private const val LAUNCHER = "ic_launcher_foreground"

    fun name(icon: Icon): String = RuntimeEnvironment.getApplication().resources.getResourceEntryName(icon.res)

    fun file(icon: Icon) = File(DIR, name(icon) + ".xml")

    /** Every `ic_*` drawable of the set (the launcher's excluded). */
    fun all(): List<File> = DIR.listFiles()!!.filter { it.name.startsWith("ic_") && it.nameWithoutExtension != LAUNCHER }

    fun pathData(icon: Icon): String =
        Regex("android:pathData=\"([^\"]+)\"").findAll(file(icon).readText()).joinToString { it.groupValues[1] }
}
