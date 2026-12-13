plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("io.github.takahirom.roborazzi")
}

/*
 * The version comes from the last commit's time: minutes since 2026-01-01 UTC. Every new commit is a higher
 * version, so it installs as an update (and update checkers see it), even after a merge or rebase. A local
 * build of a commit gets the same version as the CI build of it. Without git, it falls back to 1.
 */
val appVersionCode: Int = runCatching {
    val commitSeconds = providers.exec { commandLine("git", "log", "-1", "--format=%ct") }
        .standardOutput.asText.get().trim().toLong()
    ((commitSeconds - 1_767_225_600L) / 60).toInt().coerceAtLeast(2)
}.getOrDefault(1)

// Robolectric normally fetches its Android runtime jar from Maven Central at test time, outside Gradle.
// CI can't cache that download, and when Maven Central refuses it every screenshot test fails. Resolving
// the jars as Gradle dependencies gets them Gradle's retries and CI's Gradle cache. The versions are the
// ones Robolectric 4.14.1 uses for the tests' Android 14 (SDK 34) and for loading the app's resources at
// its compile SDK 35; update them with Robolectric.
// One configuration per jar: in a single one, Gradle would treat the two versions as a conflict and keep one.
val robolectricRuntimes = listOf(
    "org.robolectric:android-all-instrumented:14-robolectric-10818077-i7",
    "org.robolectric:android-all-instrumented:15-robolectric-12650502-i7",
).mapIndexed { i, notation ->
    configurations.create("robolectricRuntime$i") { isTransitive = false }.also { dependencies.add(it.name, notation) }
}
val robolectricJarsDir = layout.buildDirectory.dir("robolectric-jars")
val robolectricJars = tasks.register<Sync>("robolectricJars") {
    from(robolectricRuntimes)
    into(robolectricJarsDir)
}

android {
    namespace = "com.trophytracker.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.trophytracker.app"
        minSdk = 26
        targetSdk = 35
        versionCode = appVersionCode
        versionName = "1.0.$appVersionCode"
    }

    // One shared key so every build (local or CI) installs over the previous one and keeps your sign-in.
    // This key is only for sideloading; use a private key for a Play Store release.
    signingConfigs {
        create("sideload") {
            storeFile = file("signing/sideload.keystore")
            storePassword = "trophyTracker"
            keyAlias = "trophy"
            keyPassword = "trophyTracker"
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("sideload")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("sideload")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
                // Use the Android runtime that Gradle resolved (see robolectricRuntimes above) instead of
                // letting Robolectric download it from Maven Central while the tests run.
                it.dependsOn(robolectricJars)
                it.systemProperty("robolectric.offline", "true")
                it.systemProperty("robolectric.dependency.dir", robolectricJarsDir.get().asFile.absolutePath)
            }
        }
    }

    packaging {
        resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/versions/9/previous-compilation-data.bin")
    }
}

roborazzi {
    outputDir.set(file("screenshots"))
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.ui:ui-tooling-preview")
    debugImplementation("androidx.compose.ui:ui-tooling")

    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("androidx.work:work-runtime-ktx:2.10.0")

    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("io.coil-kt:coil-compose:2.7.0")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.9.0")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation(composeBom)
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.38.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.38.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
