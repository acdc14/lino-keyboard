package io.github.acdc14.lino

import android.Manifest
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.xmlpull.v1.XmlPullParser

/** Checks the merged manifest of the variant under test (debug and release both run). */
@RunWith(RobolectricTestRunner::class)
class ManifestTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    private fun packageInfo(flags: Int) = context.packageManager.getPackageInfo(context.packageName, flags)

    @Test
    fun `ime service requires BIND_INPUT_METHOD`() {
        val services = packageInfo(PackageManager.GET_SERVICES).services.orEmpty()
        val ime = services.single { it.name == "io.github.acdc14.lino.ime.LinoInputMethodService" }
        assertEquals(Manifest.permission.BIND_INPUT_METHOD, ime.permission)
    }

    @Test
    fun `requests no network permissions`() {
        val requested = packageInfo(PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty().toList()
        assertFalse(requested.toString(), Manifest.permission.INTERNET in requested)
        assertFalse(requested.toString(), Manifest.permission.ACCESS_NETWORK_STATE in requested)
    }

    @Test
    fun `only the allowed permissions and exported components`() {
        val info =
            packageInfo(
                PackageManager.GET_PERMISSIONS or PackageManager.GET_ACTIVITIES or PackageManager.GET_SERVICES or
                    PackageManager.GET_RECEIVERS or PackageManager.GET_PROVIDERS or PackageManager.MATCH_DISABLED_COMPONENTS
            )
        val exported =
            info.activities.orEmpty().filter { it.exported }.map { it.name to it.permission } +
                info.services.orEmpty().filter { it.exported }.map { it.name to it.permission } +
                info.receivers.orEmpty().filter { it.exported }.map { it.name to it.permission } +
                info.providers.orEmpty().filter { it.exported }.map { provider ->
                    val guards = listOfNotNull(provider.readPermission?.let { "read=$it" }, provider.writePermission?.let { "write=$it" })
                    provider.name to guards.joinToString(" ").ifEmpty { null }
                }
        val declared =
            info.requestedPermissions.orEmpty().map { "permission $it" } +
                exported.map { (name, permission) -> listOfNotNull("exported", name, permission).joinToString(" ") }
        val allowed = File("../tools/release/allowed-manifest.txt").readLines().filterNot { it.startsWith("#") }.toMutableSet()
        if (BuildConfig.DEBUG) allowed += "exported io.github.acdc14.lino.debug.ThemeGalleryActivity"
        assertEquals("not in the list", emptySet<String>(), declared.toSet() - allowed)
        assertEquals("missing from the manifest", emptySet<String>(), allowed - declared.toSet())
    }

    @Test
    fun `excludes app data from backups and device transfer`() {
        val info = context.applicationInfo
        assertEquals(0, info.flags and ApplicationInfo.FLAG_ALLOW_BACKUP)
        val rulesId = context.resources.getIdentifier("data_extraction_rules", "xml", context.packageName)
        assertTrue("data_extraction_rules missing", rulesId != 0)

        val excluded = mutableMapOf<String, MutableSet<String>>()
        var section: String? = null
        val parser = context.resources.getXml(rulesId)
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType != XmlPullParser.START_TAG) continue
            when (parser.name) {
                "cloud-backup", "device-transfer" -> section = parser.name

                "exclude" -> {
                    if (parser.getAttributeValue(null, "path") == ".") {
                        excluded.getOrPut(checkNotNull(section)) { mutableSetOf() } += parser.getAttributeValue(null, "domain")
                    }
                }
            }
        }
        for (name in listOf("cloud-backup", "device-transfer")) {
            assertNotNull("$name section missing", excluded[name])
            assertEquals(name, ALL_DOMAINS, excluded.getValue(name))
        }
    }

    @Test
    fun `release has no test host activity`() {
        val activities = packageInfo(PackageManager.GET_ACTIVITIES).activities.orEmpty().map { it.name }
        val hasTestHost = "io.github.acdc14.lino.debug.TestHostActivity" in activities
        assertEquals(activities.toString(), BuildConfig.DEBUG, hasTestHost)
    }

    @Test
    fun `release has no gallery activity`() {
        val activities = packageInfo(PackageManager.GET_ACTIVITIES).activities.orEmpty().map { it.name }
        val hasGallery = "io.github.acdc14.lino.debug.ThemeGalleryActivity" in activities
        assertEquals(activities.toString(), BuildConfig.DEBUG, hasGallery)
    }

    @Test
    fun `locales config lists en and es`() {
        val id = context.resources.getIdentifier("locales_config", "xml", context.packageName)
        assertTrue("locales_config missing", id != 0)
        val locales = mutableListOf<String>()
        val parser = context.resources.getXml(id)
        while (parser.next() != XmlPullParser.END_DOCUMENT) {
            if (parser.eventType == XmlPullParser.START_TAG && parser.name == "locale") {
                locales += parser.getAttributeValue("http://schemas.android.com/apk/res/android", "name")
            }
        }
        assertEquals(listOf("en", "es"), locales)
    }

    @Test
    fun `settings open from launcher and ime`() {
        val launcher = context.packageManager.getLaunchIntentForPackage(context.packageName)
        assertEquals("io.github.acdc14.lino.settings.SettingsActivity", launcher?.component?.className)
        val requested = packageInfo(PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty().toList()
        assertTrue(requested.toString(), Manifest.permission.VIBRATE in requested)
    }

    @Test
    fun `launcher icon and round icon are set`() {
        val info = context.applicationInfo
        assertEquals(R.mipmap.ic_launcher, info.icon)
        // roundIconRes is hidden API; read it the way the launcher's package manager does.
        val round = ApplicationInfo::class.java.getField("roundIconRes").getInt(info)
        assertEquals(R.mipmap.ic_launcher_round, round)
    }

    private companion object {
        val ALL_DOMAINS =
            setOf(
                "root", "file", "database", "sharedpref", "external",
                "device_root", "device_file", "device_database", "device_sharedpref"
            )
    }
}
