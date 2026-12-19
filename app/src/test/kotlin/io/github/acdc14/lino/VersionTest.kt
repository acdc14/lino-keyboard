package io.github.acdc14.lino

import java.io.File
import java.util.Properties
import org.junit.Assert.assertEquals
import org.junit.Test

/** The version comes from `version.properties` and its code is derived by the build script (release/R4). */
class VersionTest {
    private fun code(version: String) = System.getProperty("lino.versionCode.$version")?.toInt()

    @Test
    fun `version code follows version name`() {
        assertEquals(100, code("0.1.0"))
        assertEquals(203, code("0.2.3"))
        assertEquals(10_000, code("1.0.0"))

        val version = Properties().apply { File("../version.properties").inputStream().use(::load) }.getProperty("version")
        assertEquals(version, BuildConfig.VERSION_NAME)
        assertEquals(code(version), BuildConfig.VERSION_CODE)
    }
}
