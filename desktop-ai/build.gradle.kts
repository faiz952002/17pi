// Phase 2.2 — on-device image classification for desktop (Windows first) with ONNX Runtime.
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
    mainClass.set("com.seventeenpi.desktop.ai.MainKt")
    applicationName = "seventeenpi-ai" // must not start with a digit (Windows .bat variables)
}

dependencies {
    implementation(project(":core-engine"))
    implementation(libs.onnxruntime)
    testImplementation(libs.junit)
}

// Model tests run when -PnsfwOnnx=<path to nsfw.onnx> is given (CI downloads it); otherwise they are skipped.
tasks.test {
    systemProperty("nsfw.onnx", providers.gradleProperty("nsfwOnnx").getOrElse(""))
    testLogging { events("passed", "skipped", "failed"); showStandardStreams = true }
}
