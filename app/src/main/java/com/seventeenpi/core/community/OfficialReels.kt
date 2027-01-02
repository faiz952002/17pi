package com.seventeenpi.core.community

import android.content.Context
import org.json.JSONObject
import kotlin.random.Random

/** A short motivational video made by 17π. [credit] names the photographer and licence when a real photo is used. */
data class OfficialReel(val id: String, val url: String, val caption: String, val credit: String?)

/**
 * 17π's own reels. The list ships in the app (assets/reels/official.json); the videos are files of the GitHub release
 * "reels-v1" of the official repository and are streamed only when watched. They need no community account, are not
 * community posts, and so have no likes or comments (no made-up numbers).
 */
object OfficialReels {
    private const val ASSET = "reels/official.json"

    fun parse(json: String): List<OfficialReel> {
        val o = JSONObject(json)
        val base = o.getString("base")
        require(base.startsWith("https://github.com/faiz952002/17pi/releases/download/")) { "Unexpected address for reels" }
        val list = o.getJSONArray("reels")
        return (0 until list.length()).map { i ->
            val r = list.getJSONObject(i)
            OfficialReel(r.getString("id"), base + r.getString("file"), r.getString("caption"), r.optString("credit").ifBlank { null })
        }
    }

    /** All official reels in an order that changes with [seed], so the first one is not always the same. */
    fun load(context: Context, seed: Long): List<OfficialReel> = runCatching {
        parse(context.assets.open(ASSET).bufferedReader().use { it.readText() }).shuffled(Random(seed))
    }.getOrDefault(emptyList())
}
