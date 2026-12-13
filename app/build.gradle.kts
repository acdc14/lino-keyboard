plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "io.github.acdc14.lino"
    compileSdk = 36
    buildToolsVersion = "36.1.0"

    defaultConfig {
        applicationId = "io.github.acdc14.lino"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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
                it.systemProperty("robolectric.offline", "true")
                it.systemProperty("robolectric.dependency.dir", robolectricJars.get().asFile.absolutePath)
                it.dependsOn(copyRobolectricJars)
            }
        }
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
