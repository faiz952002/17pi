import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

// Release signing is read from keystore.properties (never committed). See docs/release/RELEASE.md.
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

// Firebase client settings (public identifiers, not secrets; the API key is restricted to this app in Google Cloud).
val firebaseProps = Properties().apply {
    val f = file("firebase.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun fb(name: String) = "\"" + firebaseProps.getProperty(name, "") + "\""
val supabaseProps = Properties().apply {
    val f = file("supabase.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun sb(name: String) = "\"" + supabaseProps.getProperty(name, "") + "\""

android {
    namespace = "com.seventeenpi"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.seventeenpi"
        minSdk = 26
        targetSdk = 35
        // versionCodeOverride exists only for the CI update test (install N, then N+1 over it).
        versionCode = (project.findProperty("versionCodeOverride") as String?)?.toInt() ?: 59
        versionName = "0.16.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables { useSupportLibrary = true }
        buildConfigField("String", "FIREBASE_PROJECT_ID", fb("projectId"))
        buildConfigField("String", "FIREBASE_APP_ID", fb("appId"))
        buildConfigField("String", "FIREBASE_API_KEY", fb("apiKey"))
        buildConfigField("String", "GOOGLE_WEB_CLIENT_ID", fb("webClientId"))
        buildConfigField("String", "SUPABASE_URL", sb("url"))
        buildConfigField("String", "SUPABASE_KEY", sb("publishableKey"))
        buildConfigField("boolean", "PLAY_STORE", "false")
    }

    signingConfigs {
        if (keystoreProps.isNotEmpty()) {
            create("release") {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            // Test builds are a separate app ("com.seventeenpi.debug") and never update themselves.
            buildConfigField("boolean", "UPDATES_ENABLED", "false")
            buildConfigField("boolean", "SUBSCRIPTIONS_LIVE", "false")
        }
        release {
            // Shrinking stays off until the release build has its own on-device test run (R8 can break
            // reflection used by Room, LiteRT and Compose). Size is acceptable without it.
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
            buildConfigField("boolean", "UPDATES_ENABLED", "true")
            // Stays false until Razorpay and the 17π server are live: nobody is locked out before they can pay.
            buildConfigField("boolean", "SUBSCRIPTIONS_LIVE", "false")
        }
        // The app for Google Play (docs/release/PLAY_STORE.md): the same app without what Play does not allow, which is
        // updating itself (src/play/AndroidManifest.xml takes the permissions out) and a payment outside Google's own.
        // Signed by the owner with the upload key, so the bundle comes out unsigned here.
        create("play") {
            initWith(getByName("release"))
            matchingFallbacks += "release"
            signingConfig = null
            buildConfigField("boolean", "UPDATES_ENABLED", "false")
            buildConfigField("boolean", "SUBSCRIPTIONS_LIVE", "false")
            buildConfigField("boolean", "PLAY_STORE", "true")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    // The .tflite model must stay uncompressed so LiteRT can memory-map it.
    androidResources { noCompress += "tflite" }

    packaging {
        resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" }
        jniLibs { excludes += "lib/x86/libjingle_peerconnection_so.so" }   // no 32-bit x86 phones: smaller download
    }

    testOptions { unitTests.isReturnDefaultValues = true }
}

// Google Play takes new apps only with target API 36; the other builds stay as they are tested.
androidComponents {
    beforeVariants(selector().withBuildType("play")) { it.targetSdk = 36 }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(project(":core-engine"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.service)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.kotlinx.coroutines.android)

    implementation(libs.litert)

    // Account + subscription (sign-in with Google, Firebase server calls, Razorpay checkout)
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.functions)
    implementation(libs.androidx.credentials)
    implementation(libs.androidx.credentials.play)
    implementation(libs.googleid)
    implementation(libs.razorpay.checkout)
    implementation(libs.kotlinx.coroutines.play.services)

    // Community: images and short videos
    implementation(libs.coil.compose)
    implementation(libs.coil.video)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.ui)

    // Voice and video calls (WebRTC, phone to phone) and call alerts
    implementation(libs.webrtc)
    implementation(libs.firebase.messaging)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.room.testing)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
