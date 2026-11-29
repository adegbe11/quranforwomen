import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Quran for Women's screens and data, shared by Android and iPhone: Compose
// Multiplatform. Nothing in commonMain may touch Android or iOS directly;
// platform pieces are expect/actual (androidMain, iosMain).
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.library")
    id("org.jetbrains.compose")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

kotlin {
    androidTarget {
        compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    }
    // Built on a Mac (GitHub Actions); skipped on Windows. The iPhone app links this framework.
    listOf(iosArm64(), iosSimulatorArm64()).forEach {
        it.binaries.framework {
            baseName = "QuranForWomenUI"
            isStatic = true
        }
    }

    sourceSets {
        all {
            languageSettings.optIn("androidx.compose.ui.ExperimentalComposeUiApi")
            languageSettings.optIn("androidx.compose.material3.ExperimentalMaterial3Api")
            languageSettings.optIn("androidx.compose.foundation.ExperimentalFoundationApi")
            languageSettings.optIn("androidx.compose.animation.ExperimentalAnimationApi")
            languageSettings.optIn("androidx.compose.foundation.layout.ExperimentalLayoutApi")
            languageSettings.optIn("kotlinx.cinterop.ExperimentalForeignApi")
            languageSettings.optIn("kotlinx.cinterop.BetaInteropApi")
            languageSettings.optIn("kotlin.uuid.ExperimentalUuidApi")
        }
        commonMain.dependencies {
            api(compose.runtime)
            api(compose.foundation)
            api(compose.animation)
            api(compose.ui)
            api(compose.material3)
            api(compose.materialIconsExtended)
            api(compose.components.resources)
            api("org.jetbrains.compose.ui:ui-backhandler:1.8.2")
            api("org.jetbrains.androidx.lifecycle:lifecycle-runtime-compose:2.9.0")
            api("org.jetbrains.kotlinx:kotlinx-datetime:0.6.2")
            api("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
            api("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0")
        }
        androidMain.dependencies {
            api("androidx.core:core-ktx:1.15.0")
            api("androidx.activity:activity-compose:1.10.1")
            api("androidx.appcompat:appcompat:1.7.0")
            api("androidx.biometric:biometric:1.1.0")
            api("androidx.lifecycle:lifecycle-process:2.9.0")
            api("androidx.media3:media3-exoplayer:1.5.1")
            api("androidx.media3:media3-session:1.5.1")
            api("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
        // JVM tests of the data, rules and date code against the bundled files and java.time.
        val androidUnitTest by getting {
            dependencies {
                implementation("junit:junit:4.13.2")
                implementation("org.json:json:20240303")
            }
        }
    }
}

compose.resources {
    publicResClass = true
    packageOfResClass = "com.quranforwomen.app.resources"
    generateResClass = always
}

android {
    namespace = "com.quranforwomen.app.shared"
    testOptions { unitTests.isReturnDefaultValues = true }
    compileSdk = 36
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}
