import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// app/google-services.json is downloaded from the Firebase console and kept out of git. Without it the app still
// builds and runs, with no cloud AI: the plugin is applied only when the file is there.
if (file("google-services.json").exists()) apply(plugin = "com.google.gms.google-services")

// The upload key lives outside the repo. Point ZEROBARS_SIGNING at its properties file, or keep it at the default
// path; without it, release builds are left unsigned.
val signingFile = file(System.getenv("ZEROBARS_SIGNING") ?: "${System.getProperty("user.home")}/.config/hammerlimbo/keys/zerobars-upload.properties")
val signing = Properties().apply { if (signingFile.exists()) signingFile.inputStream().use { load(it) } }

// Web search for online assistant answers (Tavily). The key stays out of git: local.properties or TAVILY_API_KEY.
// Without it the assistant simply has no search tool.
val localProps = Properties().apply { rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use { load(it) } }
val tavilyKey = (System.getenv("TAVILY_API_KEY") ?: localProps.getProperty("tavily.key") ?: "").trim()

android {
    namespace = "site.hammerlimbo.zerobars"
    compileSdk {
        version = release(37) { minorApiLevel = 2 }
    }

    defaultConfig {
        applicationId = "site.hammerlimbo.zerobars"
        minSdk = 26
        targetSdk = 36
        versionCode = 34
        versionName = "0.5.10"
        // Builds made on a computer prove themselves to App Check with a debug token; the Play build uses Play Integrity.
        buildConfigField("boolean", "APP_CHECK_DEBUG", "true")
        buildConfigField("String", "TAVILY_KEY", "\"$tavilyKey\"")
    }

    signingConfigs {
        if (signing.isNotEmpty()) {
            create("upload") {
                storeFile = file(signing.getProperty("storeFile"))
                storePassword = signing.getProperty("storePassword")
                keyAlias = signing.getProperty("keyAlias")
                keyPassword = signing.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            if (signing.isNotEmpty()) signingConfig = signingConfigs.getByName("upload")
            buildConfigField("boolean", "APP_CHECK_DEBUG", "false")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        // Release speed with the debug key and the App Check debug provider: the build for phone tests and timing.
        create("perf") {
            initWith(getByName("release"))
            buildConfigField("boolean", "APP_CHECK_DEBUG", "true")
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += "release"
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // The measured test set ships in every build, so anyone can run it on their own phone from Developer details.
    sourceSets.getByName("main").assets.directories.add("../eval")

    buildFeatures {
        compose = true
        buildConfig = true
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                // Screen renders (Roborazzi on Robolectric) write PNGs to app/build/shots with no device.
                it.systemProperty("roborazzi.test.record", "true")
                it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
                it.maxHeapSize = "3g"
            }
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.foundation)
    implementation(libs.compose.animation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.profileinstaller)
    // Foreground location for the map dot, off-route and the SOS coordinates. Never sent anywhere by the app.
    implementation(libs.play.services.location)
    // The re-check queue: runs when the phone has a network, even if the app is closed.
    implementation(libs.androidx.work)
    // Text from imported equipment manuals (PDF), for Remote Work mode. Apache-2.0.
    // Bouncy Castle comes along only for encrypted PDFs (about 8 MB of post-quantum tables): left out.
    implementation(libs.pdfbox.android) { exclude(group = "org.bouncycastle") }
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.ai)
    // On-device inference through Firebase AI Logic. Not in the Firebase BoM, so it carries its own version.
    implementation(libs.firebase.ai.ondevice)
    implementation(libs.firebase.appcheck.playintegrity)
    // The debug provider is in every build type but installed only when APP_CHECK_DEBUG is true.
    implementation(libs.firebase.appcheck.debug)
    debugImplementation(libs.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    debugImplementation(libs.compose.ui.test.manifest)
}

kotlin {
    compilerOptions {
        // Firebase AI Logic's hybrid inference is a public preview; the whole app opts in once, here.
        optIn.add("com.google.firebase.ai.type.PublicPreviewAPI")
    }
}
