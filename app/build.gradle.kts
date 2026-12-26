plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Game renamed to Starship Salamis (CEO, 2026-12-21). The app id lives here (one line) and the display
// name in res/values/strings.xml (app_name). The Kotlin namespace/package stays com.lillywhite.gravityrun:
// it is internal only and never shown to players.
val starshipSalamisAppId = "com.lillywhite.starshipsalamis"

android {
    namespace = "com.lillywhite.gravityrun"
    compileSdk = 36

    defaultConfig {
        applicationId = starshipSalamisAppId
        minSdk = 24
        targetSdk = 36
        versionCode = 25
        versionName = "0.11.5"
    }

    testOptions {
        // The preview test loads the ship vector drawables and strings
        unitTests.isIncludeAndroidResources = true
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            // Coverage report on request: ./gradlew createDebugUnitTestCoverageReport -Pcoverage
            enableUnitTestCoverage = project.hasProperty("coverage")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
        allWarningsAsErrors = true
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    // Renders real game frames to PNG on the JVM (PreviewRenderTest -> previews/latest.png)
    testImplementation("org.robolectric:robolectric:4.18.1")
}

// Profiling aid: GR_TEST_JVMARGS="-XX:StartFlightRecording=..." passes JVM flags to the unit-test JVM
tasks.withType<Test>().configureEach {
    System.getenv("GR_TEST_JVMARGS")?.let { jvmArgs(it.split(' ')) }
}

// Robolectric loads app classes through its own class loader; without this JaCoCo reports them as 0% covered
afterEvaluate {
    tasks.withType<Test>().configureEach {
        extensions.findByType<JacocoTaskExtension>()?.apply {
            isIncludeNoLocationClasses = true
            excludes = listOf("jdk.internal.*")
        }
    }
}
