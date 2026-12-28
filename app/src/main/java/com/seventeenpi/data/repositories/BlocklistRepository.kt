package com.seventeenpi.data.repositories

import android.content.Context
import android.net.Uri
import com.seventeenpi.engine.DomainMatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Adult-domain database: the bundled seed list, an optional imported list, and
 * the user's own additions. Everything is stored and matched on the device.
 */
class BlocklistRepository(private val context: Context) {

    private val importedFile: File get() = File(context.filesDir, "blocklists/imported.txt")

    suspend fun seedDomains(): List<String> = withContext(Dispatchers.IO) {
        context.assets.open(SEED_ASSET).bufferedReader().useLines { DomainMatcher.parseList(it) }
    }

    suspend fun importedDomains(): List<String> = withContext(Dispatchers.IO) {
        if (!importedFile.exists()) emptyList()
        else importedFile.bufferedReader().useLines { DomainMatcher.parseList(it) }
    }

    /** Imports a hosts-format or plain domain list chosen by the user. Returns the number of valid domains. */
    suspend fun importFrom(uri: Uri): Int = withContext(Dispatchers.IO) {
        val domains = context.contentResolver.openInputStream(uri)?.bufferedReader()?.useLines { lines ->
            DomainMatcher.parseList(lines).distinct()
        } ?: emptyList()
        require(domains.size <= MAX_IMPORT) { "List is too large (${domains.size} domains, limit $MAX_IMPORT)" }
        importedFile.parentFile?.mkdirs()
        importedFile.writeText(domains.joinToString("\n"))
        domains.size
    }

    suspend fun clearImported() = withContext(Dispatchers.IO) { importedFile.delete() }

    suspend fun buildMatcher(settings: AppSettings): DomainMatcher {
        val all = ArrayList<String>()
        all += seedDomains()
        all += importedDomains()
        all += settings.customBlocked
        return DomainMatcher(all, settings.customAllowed, settings.blockedKeywords)
    }

    companion object {
        const val SEED_ASSET = "blocklists/seed.txt"
        const val MAX_IMPORT = 500_000
    }
}
