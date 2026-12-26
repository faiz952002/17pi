package com.seventeenpi.core.community

import android.app.Activity
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.seventeenpi.BuildConfig
import com.seventeenpi.core.ai.AnalysisResult
import com.seventeenpi.core.ai.MediaAnalyzer
import com.seventeenpi.engine.ProtectionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.time.Instant
import java.util.UUID

enum class Topic(val id: String, val label: String) {
    GENERAL("general", "General"),
    ISLAMIC_WISDOM("islamic_wisdom", "Islamic Wisdom"),
    SELF_GROWTH("self_growth", "Self Growth"),
    LEARN_SKILLS("learn_skills", "Learn Skills"),
    PEACE_INSIDE("peace_inside", "Peace Inside");

    companion object { fun of(id: String) = entries.firstOrNull { it.id == id } ?: GENERAL }
}

data class Profile(val id: String, val username: String, val displayName: String, val bio: String, val avatarPath: String?, val isAdmin: Boolean)

data class Post(
    val id: Long, val author: String, val body: String, val topic: Topic, val mediaPath: String?, val mediaType: String?,
    val hidden: Boolean, val createdAt: Instant, val username: String, val displayName: String, val avatarPath: String?,
    val likeCount: Int, val commentCount: Int, val likedByMe: Boolean, val savedByMe: Boolean,
)

data class Comment(val id: Long, val postId: Long, val author: String, val body: String, val createdAt: Instant, val username: String, val displayName: String)

/** Result of checking a photo or video before it can be shared. */
sealed interface MediaCheck {
    data object Allowed : MediaCheck
    data class Refused(val reason: String) : MediaCheck
}

/**
 * The 17π community: Google sign-in, profiles, posts, likes, comments, saves, reports and blocks on Supabase.
 * Every photo and video is checked by the on-device AI before upload; anything not clearly safe is refused.
 */
class Community(private val context: Context, val api: Supabase, private val analyzer: MediaAnalyzer) {
    private val _me = MutableStateFlow<Profile?>(null)
    val me: StateFlow<Profile?> = _me
    val session get() = api.session

    // ───── Sign-in ─────

    suspend fun signIn(activity: Activity): Boolean {
        check(BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()) { "Google sign-in is not set up." }
        val raw = ByteArray(16).also { SecureRandom().nextBytes(it) }.joinToString("") { "%02x".format(it) }
        val hashed = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray()).joinToString("") { "%02x".format(it) }
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID).setNonce(hashed).build())
            .build()
        val result = try { CredentialManager.create(activity).getCredential(activity, request) } catch (_: GetCredentialCancellationException) { return false }
        val google = GoogleIdTokenCredential.createFrom(result.credential.data)
        api.signInWithGoogle(google.idToken, raw)
        loadMe()
        return true
    }

    suspend fun signOut() { api.signOut(); _me.value = null }

    suspend fun loadMe(): Profile? {
        val uid = api.session.value?.userId ?: return null.also { _me.value = null }
        val row = api.get("profiles?id=eq.$uid&select=*").optJSONObject(0)
        return row?.let { profile(it) }.also { _me.value = it }
    }

    suspend fun createProfile(username: String, displayName: String) {
        val uid = api.session.value?.userId ?: error("Please sign in")
        val u = username.trim().lowercase()
        require(Regex("^[a-z0-9_]{3,20}$").matches(u)) { "Username: 3–20 letters, numbers or _ only." }
        require(displayName.trim().length in 1..40) { "Name: 1–40 characters." }
        api.insert("profiles", JSONObject().put("id", uid).put("username", u).put("display_name", displayName.trim()).put("adult_confirmed", true), returning = false)
        loadMe()
    }

    suspend fun updateProfile(displayName: String, bio: String) {
        require(displayName.trim().length in 1..40) { "Name: 1–40 characters." }
        api.rpc("update_my_profile", JSONObject().put("p_display_name", displayName.trim()).put("p_bio", bio.trim().take(160)).put("p_avatar_path", _me.value?.avatarPath ?: JSONObject.NULL))
        loadMe()
    }

    // ───── Feed ─────

    suspend fun feed(topic: Topic? = null, before: Instant? = null, videosOnly: Boolean = false, query: String? = null, authorId: String? = null, savedOnly: Boolean = false, limit: Int = 20): List<Post> {
        val f = StringBuilder("feed?select=*&order=created_at.desc&limit=$limit")
        if (topic != null) f.append("&topic=eq.${topic.id}")
        if (before != null) f.append("&created_at=lt.${Supabase.enc(before.toString())}")
        if (videosOnly) f.append("&media_type=eq.video")
        if (!query.isNullOrBlank()) f.append("&body=ilike.").append(Supabase.enc("*" + query.trim().replace("*", "").replace(",", " ") + "*"))
        if (authorId != null) f.append("&author=eq.$authorId")
        if (savedOnly) f.append("&saved_by_me=is.true")
        val arr = api.get(f.toString())
        return (0 until arr.length()).map { post(arr.getJSONObject(it)) }
    }

    suspend fun setLiked(postId: Long, liked: Boolean) {
        if (liked) runCatching { api.insert("likes", JSONObject().put("post_id", postId), returning = false) }
            .onFailure { if (!(it.message ?: "").contains("duplicate", true)) throw it }
        else api.delete("likes", "post_id=eq.$postId&user_id=eq.${uid()}")
    }

    suspend fun setSaved(postId: Long, saved: Boolean) {
        if (saved) runCatching { api.insert("saves", JSONObject().put("post_id", postId), returning = false) }
            .onFailure { if (!(it.message ?: "").contains("duplicate", true)) throw it }
        else api.delete("saves", "post_id=eq.$postId&user_id=eq.${uid()}")
    }

    suspend fun comments(postId: Long): List<Comment> {
        val arr = api.get("comment_list?post_id=eq.$postId&select=*&order=created_at.asc&limit=200")
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Comment(o.getLong("id"), o.getLong("post_id"), o.getString("author"), o.getString("body"), Instant.parse(o.getString("created_at").fixTime()), o.getString("username"), o.getString("display_name"))
        }
    }

    suspend fun addComment(postId: Long, body: String) {
        val t = body.trim()
        require(t.length in 1..500) { "Comment: 1–500 characters." }
        api.insert("comments", JSONObject().put("post_id", postId).put("body", t), returning = false)
    }

    suspend fun deleteComment(id: Long) = api.delete("comments", "id=eq.$id")

    suspend fun report(postId: Long?, commentId: Long?, reason: String, details: String) {
        val row = JSONObject().put("reason", reason).put("details", details.take(500))
        if (postId != null) row.put("post_id", postId) else row.put("comment_id", commentId)
        runCatching { api.insert("reports", row, returning = false) }
            .onFailure { if ((it.message ?: "").contains("duplicate", true)) error("You already reported this.") else throw it }
    }

    suspend fun block(userId: String) {
        runCatching { api.insert("blocks", JSONObject().put("blocked", userId), returning = false) }
            .onFailure { if (!(it.message ?: "").contains("duplicate", true)) throw it }
    }

    suspend fun deletePost(p: Post) {
        api.delete("posts", "id=eq.${p.id}")
        p.mediaPath?.let { api.removeFiles(listOf(it)) }
    }

    suspend fun setHidden(postId: Long, hidden: Boolean) { api.rpc("set_post_hidden", JSONObject().put("p_id", postId).put("p_hidden", hidden)) }

    /** Deletes my files, then my account (the database removes my profile, posts, likes, comments and saves). */
    suspend fun deleteAccount() {
        val uid = uid()
        val mine = api.get("posts?author=eq.$uid&media_path=not.is.null&select=media_path")
        api.removeFiles((0 until mine.length()).map { mine.getJSONObject(it).getString("media_path") })
        api.rpc("delete_my_account")
        api.clear()
        _me.value = null
    }

    // ───── Creating posts ─────

    /** On-device AI check. Only content the model rates as safe (ALLOW) may be shared. */
    suspend fun checkMedia(uri: Uri, isVideo: Boolean): MediaCheck {
        if (isVideo) {
            val size = sizeOf(uri)
            if (size > MAX_BYTES) return MediaCheck.Refused("Video is larger than 15 MB. Please trim it.")
            val dur = durationMs(uri)
            if (dur == null || dur > MAX_VIDEO_MS) return MediaCheck.Refused("Videos can be up to 60 seconds long.")
        }
        return when (val r = analyzer.analyze(uri, isVideo)) {
            AnalysisResult.ModelUnavailable -> MediaCheck.Refused("The safety check is not ready on this phone, so media cannot be shared yet.")
            is AnalysisResult.Unreadable -> MediaCheck.Refused("This file could not be checked: ${r.reason}")
            else -> if (r.level == ProtectionLevel.ALLOW) MediaCheck.Allowed
            else MediaCheck.Refused("17π's safety check found this may not be suitable for the community, so it can't be shared.")
        }
    }

    suspend fun createPost(body: String, topic: Topic, media: Uri?, isVideo: Boolean) {
        val uid = uid()
        val text = body.trim()
        require(text.length <= 2000) { "Posts can be up to 2000 characters." }
        require(text.isNotEmpty() || media != null) { "Write something or add a photo or video." }
        val row = JSONObject().put("body", text).put("topic", topic.id)
        if (media != null) {
            val check = checkMedia(media, isVideo)
            if (check is MediaCheck.Refused) error(check.reason)
            val (bytes, type, ext) = if (isVideo) Triple(readAll(media), "video/mp4", "mp4") else Triple(jpeg(media), "image/jpeg", "jpg")
            require(bytes.size <= MAX_BYTES) { "The file is larger than 15 MB." }
            val path = "$uid/${UUID.randomUUID()}.$ext"
            api.upload(path, bytes, type)
            row.put("media_path", path).put("media_type", if (isVideo) "video" else "image").put("ai_checked", true)
            try { api.insert("posts", row, returning = false) } catch (e: Exception) { api.removeFiles(listOf(path)); throw e }
        } else {
            api.insert("posts", row, returning = false)
        }
    }

    fun mediaUrl(path: String) = api.publicUrl(path)

    // ───── Helpers ─────

    private fun uid() = api.session.value?.userId ?: error("Please sign in")

    /** Re-encodes photos as JPEG (max 1600 px). This also drops EXIF data such as GPS location. */
    private suspend fun jpeg(uri: Uri): ByteArray = withContext(Dispatchers.IO) {
        val bmp = analyzer.decodeSampled(uri, 1600) ?: error("Could not read the photo.")
        try {
            val scale = minOf(1f, 1600f / maxOf(bmp.width, bmp.height))
            val out = if (scale < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt(), (bmp.height * scale).toInt(), true) else bmp
            ByteArrayOutputStream().also { out.compress(Bitmap.CompressFormat.JPEG, 85, it); if (out !== bmp) out.recycle() }.toByteArray()
        } finally { bmp.recycle() }
    }

    private suspend fun readAll(uri: Uri): ByteArray = withContext(Dispatchers.IO) {
        context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("Could not read the video.")
    }

    private fun sizeOf(uri: Uri): Long = context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use {
        if (it.moveToFirst()) it.getLong(0) else Long.MAX_VALUE
    } ?: Long.MAX_VALUE

    private fun durationMs(uri: Uri): Long? = runCatching {
        MediaMetadataRetriever().run { try { setDataSource(context, uri); extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() } finally { release() } }
    }.getOrNull()

    private fun profile(o: JSONObject) = Profile(o.getString("id"), o.getString("username"), o.getString("display_name"), o.optString("bio"), o.optString("avatar_path").takeIf { it.isNotBlank() && it != "null" }, o.optBoolean("is_admin"))

    private fun post(o: JSONObject) = Post(
        id = o.getLong("id"), author = o.getString("author"), body = o.optString("body"), topic = Topic.of(o.optString("topic")),
        mediaPath = o.optString("media_path").takeIf { it.isNotBlank() && it != "null" }, mediaType = o.optString("media_type").takeIf { it.isNotBlank() && it != "null" },
        hidden = o.optBoolean("hidden"), createdAt = Instant.parse(o.getString("created_at").fixTime()),
        username = o.getString("username"), displayName = o.getString("display_name"), avatarPath = o.optString("avatar_path").takeIf { it.isNotBlank() && it != "null" },
        likeCount = o.optInt("like_count"), commentCount = o.optInt("comment_count"), likedByMe = o.optBoolean("liked_by_me"), savedByMe = o.optBoolean("saved_by_me"),
    )

    companion object {
        const val MAX_BYTES = 15L * 1024 * 1024
        const val MAX_VIDEO_MS = 60_000L
    }
}

/** Postgres timestamps like "2026-12-26T06:40:12.123456+00:00" → ISO instant. */
internal fun String.fixTime(): String = replace(" ", "T").let { if (it.endsWith("+00:00")) it.removeSuffix("+00:00") + "Z" else it }
