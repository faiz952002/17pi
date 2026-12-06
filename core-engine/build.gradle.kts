// Pure Kotlin/JVM module: classification policy, video aggregation, domain rules and the
// DNS packet codec. No Android dependencies, so its tests run in seconds on the JVM.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    testImplementation(libs.junit)
}
