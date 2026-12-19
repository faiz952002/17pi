package com.seventeenpi.desktop.app.core

import com.seventeenpi.engine.PermanentProtection
import com.seventeenpi.engine.ProtectionLevel
import java.io.File
import java.security.MessageDigest
import java.util.Properties

/** Where 17π keeps its few local files on Windows (%APPDATA%\17pi). */
object AppPaths {
    fun dataDir(): File {
        val base = System.getenv("APPDATA") ?: System.getProperty("user.home")
        return File(base, "17pi").apply { mkdirs() }
    }
}

/**
 * Permanent protection for scanned files without storing file names: only a salted hash of
 * the path and the level. A file that was blurred or blocked stays so if it is scanned again,
 * even after a restart or with different settings.
 */
class MediaLevelStore(private val file: File) {
    private val levels = HashMap<String, ProtectionLevel>()

    init {
        if (file.exists()) {
            file.readLines().forEach { line ->
                val (h, l) = line.split('|').takeIf { it.size == 2 } ?: return@forEach
                PermanentProtection.parseStored(l)?.let { levels[h] = it }
            }
        }
    }

    @Synchronized
    fun stored(path: String): ProtectionLevel? = levels[hash(path)]

    /** Merges [fresh] with what is stored (never relaxes) and saves. Returns the final level. */
    @Synchronized
    fun record(path: String, fresh: ProtectionLevel): ProtectionLevel {
        val h = hash(path)
        val final = PermanentProtection.merge(levels[h], fresh)
        if (levels[h] != final) {
            levels[h] = final
            save()
        }
        return final
    }

    @Synchronized
    fun clear() {
        levels.clear()
        file.delete()
    }

    val size: Int @Synchronized get() = levels.size

    private fun save() {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(levels.entries.joinToString("\n") { "${it.key}|${it.value.name}" })
        if (!tmp.renameTo(file)) { file.delete(); tmp.renameTo(file) }
    }

    companion object {
        fun hash(path: String): String =
            MessageDigest.getInstance("SHA-256").digest(("17pi-desktop:" + path.lowercase()).toByteArray())
                .joinToString("") { "%02x".format(it) }
    }
}

/** Lifetime counters (numbers only). Website counts are added when protection is switched off or the app closes. */
class Counters(private val file: File) {
    private val p = Properties()

    init { if (file.exists()) file.inputStream().use { p.load(it) } }

    @Synchronized fun get(key: String): Long = p.getProperty(key)?.toLongOrNull() ?: 0L

    @Synchronized fun add(key: String, n: Long) {
        if (n <= 0) return
        p.setProperty(key, (get(key) + n).toString())
        file.parentFile?.mkdirs()
        file.outputStream().use { p.store(it, "17pi counters - numbers only") }
    }

    @Synchronized fun clear() { p.clear(); file.delete() }

    companion object {
        const val WEB_BLOCKED = "web.blocked"
        const val MEDIA_BLOCKED = "media.blocked"
        const val MEDIA_BLURRED = "media.blurred"
        const val SCREEN_COVERED = "screen.covered"
    }
}
