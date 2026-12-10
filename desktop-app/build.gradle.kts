import org.jetbrains.compose.desktop.application.dsl.TargetFormat

// Phase 2.3 — 17π for Windows: Compose Desktop app.
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

kotlin { jvmToolchain(17) }

dependencies {
    implementation(project(":core-engine"))
    implementation(project(":desktop-dns"))
    implementation(project(":desktop-ai"))
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    testImplementation(libs.junit)
}

compose.desktop {
    application {
        mainClass = "com.seventeenpi.desktop.app.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Msi)
            packageName = "SeventeenPi"
            // MSI needs a numeric version; the in-app version is AppInfo.VERSION.
            packageVersion = "1.0.0"
            description = "17pi - block explicit content, blur inappropriate content"
            vendor = "17pi"
            // The ONNX model is placed here by CI (resources/common/models/nsfw.onnx); not committed.
            appResourcesRootDir.set(project.layout.projectDirectory.dir("resources"))
            modules("java.naming", "jdk.crypto.ec")
            windows {
                menuGroup = "17pi"
                shortcut = true
                dirChooser = true
                upgradeUuid = "6f1c7a52-17a1-4c3e-9b1e-17b1a0c0de17"
            }
        }
    }
}
