import com.android.build.api.variant.HostTestBuilder
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// version.properties is the only source of the version; the code is derived, so every release has a higher one (release/R4).
val appVersion: String =
    Properties().apply { rootProject.file("version.properties").inputStream().use(::load) }.getProperty("version").orEmpty()
fun versionCodeOf(version: String): Int {
    val parts =
        requireNotNull(Regex("""(0|[1-9]\d*)\.(0|[1-9]\d?)\.(0|[1-9]\d?)""").matchEntire(version)) {
            "version.properties: \"$version\" is not MAJOR.MINOR.PATCH (MINOR and PATCH at most 99)"
        }
    val (major, minor, patch) = parts.destructured
    return major.toInt() * 10_000 + minor.toInt() * 100 + patch.toInt()
}

android {
    namespace = "io.github.acdc14.lino"
    compileSdk = 36
    buildToolsVersion = "36.1.0"

    defaultConfig {
        applicationId = "io.github.acdc14.lino"
        minSdk = 29
        targetSdk = 36
        versionCode = versionCodeOf(appVersion)
        versionName = appVersion
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
        // What ships plus the E2E host screen, signed with the debug key; never distributed (release/R2).
        create("benchmark") {
            initWith(getByName("release"))
            matchingFallbacks += "release"
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles("proguard-benchmark.pro")
            testProguardFiles("proguard-benchmark-test.pro")
        }
    }
    // The build type the E2E runs on: debug, or benchmark with -Plino.testBuildType=benchmark (tools/e2e.sh).
    testBuildType = providers.gradleProperty("lino.testBuildType").getOrElse("debug")

    sourceSets {
        listOf("debug", "benchmark").forEach {
            getByName(it) {
                kotlin.directories += "src/testHost/kotlin"
                res.directories += "src/testHost/res"
            }
        }
    }

    buildFeatures {
        buildConfig = true
        compose = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        warningsAsErrors = true
        abortOnError = true
        checkDependencies = true
        checkReleaseBuilds = true
        error += "MissingTranslation"
        lintConfig = file("lint.xml")
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.maxParallelForks = (Runtime.getRuntime().availableProcessors() / 2).coerceAtLeast(1)
                it.maxHeapSize = "1g" // The default 512 MB fills up with every test in one or two processes, as in CI.
                it.inputs.file(rootProject.file("tools/release/allowed-manifest.txt")) // read by ManifestTest
                it.systemProperty("robolectric.offline", "true")
                it.systemProperty("robolectric.dependency.dir", robolectricJars.get().asFile.absolutePath)
                // VersionTest checks the build's own derivation.
                listOf(appVersion, "0.1.0", "0.2.3", "1.0.0").forEach { v ->
                    it.systemProperty("lino.versionCode.$v", versionCodeOf(v))
                }
                it.dependsOn(copyRobolectricJars)
            }
        }
    }
}

// benchmark is release plus the test host: its unit tests would only repeat release's.
androidComponents {
    beforeVariants(selector().withBuildType("benchmark")) {
        it.hostTests[HostTestBuilder.UNIT_TEST_TYPE]?.enable = false
    }
}

// Room writes each database version's schema here, committed for future migrations (learning/R4).
ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

// Robolectric's Android runtime comes through Gradle (version-locked)
// instead of being fetched at test time.
val robolectricRuntime: Configuration by configurations.creating
val robolectricJars = layout.buildDirectory.dir("robolectric-jars")
val copyRobolectricJars by tasks.registering(Copy::class) {
    from(robolectricRuntime)
    into(robolectricJars)
}

dependencies {
    @Suppress("UNCHECKED_CAST")
    (rootProject.extra["toolingSecurityPins"] as List<String>).forEach {
        constraints.add("androidLintTool", it)
        // Room's annotation processor (KSP) brings an older Guava too; build time only (013).
        constraints.add("ksp", it)
    }

    robolectricRuntime(libs.robolectric.android.all) { isTransitive = false }

    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.room.runtime)
    ksp(libs.room.compiler)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)

    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.uiautomator)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.accessibility.test.framework)
    androidTestCompileOnly(libs.guava.android)
    // Accessibility Test Framework's transitives with known vulnerabilities, raised within their majors (008). E2E APK only.
    listOf(libs.guava.android.get().toString(), "com.google.protobuf:protobuf-javalite:3.25.5", "org.jsoup:jsoup:1.23.2")
        .forEach { constraints.add("androidTestImplementation", it) }
}
