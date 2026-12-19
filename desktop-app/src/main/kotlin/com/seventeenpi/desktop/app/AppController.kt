package com.seventeenpi.desktop.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.seventeenpi.desktop.ai.OnnxClassifier
import com.seventeenpi.desktop.ai.STANDARD
import com.seventeenpi.desktop.ai.STRICT
import com.seventeenpi.desktop.app.core.AppPaths
import com.seventeenpi.desktop.app.core.Counters
import com.seventeenpi.desktop.app.core.DesktopBlur
import com.seventeenpi.desktop.app.core.DnsSettings
import com.seventeenpi.desktop.app.core.MediaLevelStore
import com.seventeenpi.desktop.app.core.RunningFilter
import com.seventeenpi.desktop.app.core.WebState
import com.seventeenpi.desktop.app.core.WebsiteProtection
import com.seventeenpi.desktop.app.core.FrameDecider
import com.seventeenpi.desktop.app.guard.GuardStatus
import com.seventeenpi.desktop.app.guard.ScreenGuardService
import com.seventeenpi.desktop.dns.DnsProxyServer
import com.seventeenpi.desktop.dns.UpstreamClient
import com.seventeenpi.desktop.dns.UpstreamPreset
import com.seventeenpi.desktop.dns.WindowsDnsConfigurator
import com.seventeenpi.engine.DomainMatcher
import com.seventeenpi.engine.PermanentProtection
import com.seventeenpi.engine.ProtectionLevel
import com.seventeenpi.engine.ThresholdPolicy
import com.seventeenpi.engine.dns.DnsFilter
import java.awt.image.BufferedImage
import java.io.File
import java.net.InetAddress
import java.net.InetSocketAddress
import javax.imageio.ImageIO

data class ScanItem(val name: String, val level: ProtectionLevel?, val preview: ImageBitmap?, val note: String? = null)

sealed interface ModelState {
    data object Missing : ModelState
    data class Ready(val classifier: OnnxClassifier) : ModelState
    data class Failed(val message: String) : ModelState
}

/** App-wide state and actions. All numbers come from the real filter and local counters. */
class AppController {
    private val dataDir = AppPaths.dataDir()
    val counters = Counters(File(dataDir, "counters.properties"))
    val mediaStore = MediaLevelStore(File(dataDir, "media-levels.txt"))
    private val configurator = WindowsDnsConfigurator()

    var safeSearch by mutableStateOf(true)
    var upstream by mutableStateOf(UpstreamPreset.FAMILY)
    var strict by mutableStateOf(false)
    var webState by mutableStateOf(WebState())
        private set
    var startupNote by mutableStateOf<String?>(null)
        private set
    val scanned = mutableStateListOf<ScanItem>()
    var scanning by mutableStateOf(false)
    var totalsVersion by mutableStateOf(0)
        private set

    val web = WebsiteProtection(
        dns = object : DnsSettings {
            override fun apply() = configurator.apply()
            override fun restore() = configurator.restore()
            override fun hasBackup() = configurator.hasBackup()
        },
        startFilter = ::startFilter,
    )

    val model: ModelState = loadModel()

    /** Screen Guard (Phase 2.4). Needs the AI model; frames stay in memory only. */
    private val guard: ScreenGuardService? = (model as? ModelState.Ready)?.let { ready ->
        ScreenGuardService(FrameDecider({ ready.classifier.classify(it) }) { ThresholdPolicy(if (strict) STRICT else STANDARD) }) {
            counters.add(Counters.SCREEN_COVERED, 1)
            totalsVersion++
        }
    }
    var guardStatus by mutableStateOf(GuardStatus())
        private set
    var guardMessage by mutableStateOf<String?>(null)
        private set

    init {
        if (isWindows() && web.recoverOnStartup()) startupNote = web.state().message
        // Safety net: if the JVM exits any other way, put Windows DNS back.
        Runtime.getRuntime().addShutdownHook(Thread { if (web.isOn) shutdown() })
    }

    fun refresh() {
        webState = web.state()
        guardStatus = guard?.status() ?: GuardStatus()
    }

    fun setScreenGuard(on: Boolean) {
        val g = guard
        guardMessage = when {
            g == null -> "Screen Guard needs the AI model."
            on -> g.start().exceptionOrNull()?.let { "Could not start Screen Guard: ${it.message}" }
            else -> { g.stop(); null }
        }
        refresh()
    }

    fun setWebsiteProtection(on: Boolean) {
        if (on) web.enable() else {
            val blocked = web.state().stats.blocked
            if (web.disable().isSuccess) counters.add(Counters.WEB_BLOCKED, blocked)
        }
        totalsVersion++
        refresh()
    }

    fun shutdown() {
        guard?.stop()
        if (web.isOn) {
            val blocked = web.state().stats.blocked
            if (web.disable().isSuccess) counters.add(Counters.WEB_BLOCKED, blocked)
        }
        (model as? ModelState.Ready)?.classifier?.close()
    }

    private fun startFilter(): RunningFilter {
        val domains = ArrayList<String>()
        javaClass.getResourceAsStream("/seed.txt")?.bufferedReader()?.useLines { domains += DomainMatcher.parseList(it) }
        val listen = listOf("127.0.0.1", "::1").map { InetSocketAddress(InetAddress.getByName(it), 53) }
        val server = DnsProxyServer(listen, DnsFilter(DomainMatcher(domains), safeSearch), UpstreamClient.of(upstream.servers)).start()
        return object : RunningFilter {
            override val stats get() = server.stats
            override fun close() = server.close()
        }
    }

    /** Scans the chosen files on this PC. Files are only read. */
    fun scan(files: List<File>) {
        val m = model as? ModelState.Ready ?: return
        val policy = ThresholdPolicy(if (strict) STRICT else STANDARD)
        for (f in files) {
            val img: BufferedImage? = runCatching { ImageIO.read(f) }.getOrNull()
            if (img == null) {
                scanned.add(0, ScanItem(f.name, null, null, "Not a readable image"))
                continue
            }
            val fresh = policy.decide(m.classifier.classify(img)).level
            val before = mediaStore.stored(f.absolutePath)
            val level = mediaStore.record(f.absolutePath, fresh)
            if (PermanentProtection.shouldRecordEvent(before, level)) {
                counters.add(if (level == ProtectionLevel.BLOCK) Counters.MEDIA_BLOCKED else Counters.MEDIA_BLURRED, 1)
            }
            val preview = when {
                !PermanentProtection.mayShowPreview(level) -> null
                PermanentProtection.mayShowOriginal(level) -> thumbnail(img).toComposeImageBitmap()
                else -> DesktopBlur.permanent(img).toComposeImageBitmap()
            }
            scanned.add(0, ScanItem(f.name, level, preview))
        }
        totalsVersion++
    }

    fun deleteAllData() {
        if (web.isOn) setWebsiteProtection(false)
        counters.clear()
        mediaStore.clear()
        scanned.clear()
        totalsVersion++
    }

    private fun thumbnail(img: BufferedImage, edge: Int = 256): BufferedImage {
        val s = edge.toDouble() / maxOf(img.width, img.height)
        if (s >= 1) return img
        val out = BufferedImage((img.width * s).toInt().coerceAtLeast(1), (img.height * s).toInt().coerceAtLeast(1), BufferedImage.TYPE_INT_RGB)
        val g = out.createGraphics(); g.drawImage(img, 0, 0, out.width, out.height, null); g.dispose()
        return out
    }

    companion object {
        fun isWindows() = System.getProperty("os.name").startsWith("Windows")

        /** Packaged app: <app>/resources/models/nsfw.onnx. Development: desktop-app/resources/common/models. */
        fun modelFile(): File? {
            val packaged = System.getProperty("compose.application.resources.dir")?.let { File(it, "models/nsfw.onnx") }
            val dev = File("resources/common/models/nsfw.onnx")
            return listOfNotNull(packaged, dev).firstOrNull { it.isFile }
        }

        private fun loadModel(): ModelState {
            val f = modelFile() ?: return ModelState.Missing
            return OnnxClassifier.load(f.toPath()).fold({ ModelState.Ready(it) }, { ModelState.Failed(it.message ?: "error") })
        }
    }
}
