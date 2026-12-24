import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.TaskAction

// Phase 2.3 — 17π for Windows: Compose Desktop app.
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

kotlin { jvmToolchain(17) }

// Phase 2.3b — shrink the MSI. The ONNX Runtime jar ships native libraries for every OS
// (linux, macOS, android, windows). This app only runs on Windows, so we ship a copy of the
// jar that keeps only the Windows natives and drop the original from every classpath.
val onnxResolve by configurations.creating { isTransitive = false }
dependencies { onnxResolve(libs.onnxruntime) }

configurations.matching { it.name != onnxResolve.name }.configureEach {
    exclude(group = "com.microsoft.onnxruntime", module = "onnxruntime")
}

val onnxWindowsJar = layout.buildDirectory.file("onnx/onnxruntime-windows-only.jar")

// A typed task (not a lambda) so the configuration cache can serialize it.
abstract class FilterOnnxNativesTask : DefaultTask() {
    @get:InputFiles
    abstract val source: ConfigurableFileCollection

    @get:OutputFile
    abstract val target: RegularFileProperty

    @TaskAction
    fun filter() {
        val input = source.singleFile
        val out = target.get().asFile
        out.parentFile.mkdirs()
        out.delete()
        var kept = 0
        var dropped = 0
        ZipFile(input).use { zin ->
            ZipOutputStream(out.outputStream().buffered()).use { zout ->
                for (entry in zin.entries()) {
                    if (entry.isDirectory) continue
                    // Keep everything that is not a native library, and only the Windows natives.
                    val isNative = entry.name.contains("/native/")
                    if (isNative && !entry.name.contains("/native/win-")) {
                        dropped++
                        continue
                    }
                    zout.putNextEntry(ZipEntry(entry.name))
                    zin.getInputStream(entry).use { it.copyTo(zout) }
                    zout.closeEntry()
                    kept++
                }
            }
        }
        logger.lifecycle("ONNX Runtime: kept $kept entries, dropped $dropped non-Windows native entries -> ${out.name} (${out.length() / 1024 / 1024} MB)")
    }
}

val filterOnnxNatives by tasks.registering(FilterOnnxNativesTask::class) {
    source.from(onnxResolve)
    target.set(onnxWindowsJar)
}

dependencies {
    implementation(project(":core-engine"))
    implementation(project(":desktop-dns"))
    implementation(project(":desktop-ai"))
    implementation(files(onnxWindowsJar).builtBy(filterOnnxNatives))
    implementation(libs.jna) // Screen Guard: shield window styles (click-through, hidden from capture)
    implementation(libs.jna.platform) // Windows service (Service Control Manager)
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation("org.jetbrains.compose.material:material-icons-core:${libs.versions.composeMultiplatform.get()}")
    testImplementation(libs.junit)
}

compose.desktop {
    application {
        mainClass = "com.seventeenpi.desktop.app.MainKt"
        // Phase 2.3b: ProGuard shrinks the release build (unused classes from Compose/Skiko and
        // the JDK libraries). Release tasks are used for the MSI: packageReleaseMsi.
        buildTypes.release.proguard {
            isEnabled.set(true)
            version.set("7.6.1")
            configurationFiles.from(project.file("proguard-rules.pro"))
        }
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
                iconFile.set(project.file("icons/17pi.ico"))
            }
        }
    }
}
