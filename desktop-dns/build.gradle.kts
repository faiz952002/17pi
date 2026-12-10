// Phase 2.1 — Windows website protection: a local DNS filter built on :core-engine.
plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin { jvmToolchain(17) }

application {
    mainClass.set("com.seventeenpi.desktop.dns.MainKt")
    applicationName = "seventeenpi-dns" // must not start with a digit: Windows .bat would read %17PI_...% as argument %1
}

// One block list for every platform: ship the Android seed list as a resource.
sourceSets["main"].resources.srcDir("../app/src/main/assets/blocklists")

dependencies {
    implementation(project(":core-engine"))
    testImplementation(libs.junit)
}
