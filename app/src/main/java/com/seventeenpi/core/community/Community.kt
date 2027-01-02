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
import org.json.JSONArray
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

data class Profile(val id: String, val username: String, val displayName: String, val bio: String, val avatarPath: String?, val isAdmin: Boolean, val coverPath: String? = null, val verified: Boolean = false, val suspended: Boolean = false)

data class ProfileCard(
    val id: String, val username: String, val displayName: String, val bio: String, val avatarPath: String?, val coverPath: String?,
    val verified: Boolean, val suspended: Boolean, val isAdmin: Boolean, val followers: Int, val following: Int, val postCount: Int, val followedByMe: Boolean,
)

data class Media(val path: String, val type: String) { val isVideo get() = type == "video" }

enum class Reaction(val id: String, val emoji: String, val label: String) {
    LIKE("like", "👍", "Like"), LOVE("love", "❤️", "Love"), HAHA("haha", "😂", "Haha"), WOW("wow", "😮", "Wow"), SAD("sad", "😢", "Sad");
    companion object { fun of(id: String?) = entries.firstOrNull { it.id == id } }
}

enum class Visibility(val id: String, val label: String) {
    PUBLIC("public", "Public"), FOLLOWERS("followers", "Followers"), PRIVATE("private", "Only me");
    companion object { fun of(id: String?) = entries.firstOrNull { it.id == id } ?: PUBLIC }
}

enum class FeedMode { LATEST, FOLLOWING, TRENDING }

data class Post(
    val id: Long, val author: String, val body: String, val topic: Topic, val media: List<Media>, val visibility: Visibility, val location: String?,
    val isReel: Boolean, val hidden: Boolean, val createdAt: Instant, val username: String, val displayName: String, val avatarPath: String?, val verified: Boolean,
    val reactionCount: Int, val topReactions: List<Reaction>, val myReaction: Reaction?, val commentCount: Int, val shareCount: Int,
    val savedByMe: Boolean, val followingAuthor: Boolean,
) {
    val firstMediaPath: String? get() = media.firstOrNull()?.path
}

data class Comment(
    val id: Long, val postId: Long, val parentId: Long?, val author: String, val body: String, val createdAt: Instant,
    val username: String, val displayName: String, val avatarPath: String?, val verified: Boolean, val likeCount: Int, val likedByMe: Boolean,
)

data class Story(
    val id: Long, val author: String, val mediaPath: String, val mediaType: String, val caption: String, val visibility: String,
    val createdAt: Instant, val expiresAt: Instant, val username: String, val displayName: String, val avatarPath: String?, val viewedByMe: Boolean, val viewCount: Int?,
)

/** All live stories of one person, oldest first (as they are watched). */
data class StoryGroup(val author: String, val username: String, val displayName: String, val avatarPath: String?, val stories: List<Story>) {
    val allViewed get() = stories.all { it.viewedByMe }
}

data class StoryViewer(val username: String, val displayName: String, val reaction: Reaction?, val viewedAt: Instant)

/** [mine]: I asked them (they get my alerts). Otherwise they asked me (I get theirs). */
data class FocusPerson(val id: String, val username: String, val displayName: String, val minutes: Int, val me: Boolean)
data class FocusRoom(val id: Long, val code: String, val name: String, val minutes: Int, val host: String, val startedAt: Long?, val serverNow: Long, val members: List<FocusPerson>, val iAmHost: Boolean)
data class BuddyLink(val owner: String, val buddy: String, val mine: Boolean, val username: String, val displayName: String, val accepted: Boolean)

data class Notification(
    val id: Long, val kind: String, val actor: String, val actorUsername: String, val actorName: String, val actorAvatar: String?,
    val postId: Long?, val commentId: Long?, val storyId: Long?, val read: Boolean, val createdAt: Instant,
    val detail: String? = null, val amount: Int? = null,
) {
    val text: String get() = when (kind) {
        "follow" -> "started following you"
        "reaction" -> "reacted to your post"
        "comment" -> "commented on your post"
        "reply" -> "replied to your comment"
        "mention" -> "mentioned you"
        "story_reaction" -> "reacted to your story"
        "story_reply" -> "replied to your story"
        "share" -> "shared your post"
        "buddy_request" -> "wants you as their accountability buddy (Protection → Accountability buddy)"
        "buddy_accept" -> "is now your accountability buddy"
        "buddy_alert" -> com.seventeenpi.core.buddy.BuddyAlerts.text(detail, amount)
        else -> "did something"
    }
}

data class AdminReport(
    val id: Long, val postId: Long?, val commentId: Long?, val reason: String, val details: String, val createdAt: Instant,
    val reporter: String, val targetUser: String?, val targetUsername: String?, val targetText: String?, val targetHidden: Boolean?,
)

/** Result of checking a photo or video before it can be shared. */
sealed interface MediaCheck {
    data object Allowed : MediaCheck
    data class Refused(val reason: String) : MediaCheck
}

/**
 * The 17π community: Google sign-in, profiles, posts, stories, follows, reactions, comments, notifications,
 * reports and admin tools on Supabase. Every photo and video is checked by the on-device AI before upload;
 * anything the model does not rate as safe is refused. The check is not perfect, so reports and admins back it up.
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
        val uid = uid()
        val u = username.trim().lowercase()
        require(Regex("^[a-z0-9_]{3,20}$").matches(u)) { "Username: 3–20 letters, numbers or _ only." }
        require(displayName.trim().length in 1..40) { "Name: 1–40 characters." }
        api.insert("profiles", JSONObject().put("id", uid).put("username", u).put("display_name", displayName.trim()).put("adult_confirmed", true), returning = false)
        loadMe()
    }

    /** Name, bio and optionally a new profile or cover photo (AI-checked like any upload). */
    suspend fun updateProfile(displayName: String, bio: String, avatar: Uri? = null, cover: Uri? = null) {
        require(displayName.trim().length in 1..40) { "Name: 1–40 characters." }
        val me = _me.value ?: error("Please sign in")
        val newAvatar = avatar?.let { uploadPhoto(it, maxEdge = 640) }
        val newCover = cover?.let { uploadPhoto(it, maxEdge = 1600) }
        api.rpc(
            "update_my_profile_v2",
            JSONObject().put("p_display_name", displayName.trim()).put("p_bio", bio.trim().take(160))
                .put("p_avatar_path", newAvatar ?: me.avatarPath ?: JSONObject.NULL)
                .put("p_cover_path", newCover ?: me.coverPath ?: JSONObject.NULL),
        )
        listOfNotNull(if (newAvatar != null) me.avatarPath else null, if (newCover != null) me.coverPath else null).let { api.removeFiles(it) }
        loadMe()
    }

    suspend fun profileCard(userId: String): ProfileCard? = api.get("profile_cards?id=eq.$userId&select=*").optJSONObject(0)?.let { card(it) }

    // ───── Feed ─────

    suspend fun feed(
        mode: FeedMode = FeedMode.LATEST, before: Instant? = null, offset: Int = 0, reelsOnly: Boolean = false, query: String? = null,
        authorId: String? = null, savedOnly: Boolean = false, limit: Int = 20,
    ): List<Post> {
        val f = StringBuilder("feed?select=*&limit=$limit")
        if (mode == FeedMode.TRENDING) {
            f.append("&order=trend_score.desc,created_at.desc&offset=$offset&created_at=gt.").append(Supabase.enc(Instant.now().minusSeconds(14 * 86400L).toString()))
        } else {
            f.append("&order=created_at.desc")
            if (before != null) f.append("&created_at=lt.${Supabase.enc(before.toString())}")
        }
        if (mode == FeedMode.FOLLOWING) f.append("&following_author=is.true")
        if (reelsOnly) f.append("&is_reel=is.true")
        if (!query.isNullOrBlank()) f.append("&body=ilike.").append(Supabase.enc("*" + query.trim().replace("*", "").replace(",", " ") + "*"))
        if (authorId != null) f.append("&author=eq.$authorId")
        if (savedOnly) f.append("&saved_by_me=is.true")
        val arr = api.get(f.toString())
        return (0 until arr.length()).map { post(arr.getJSONObject(it)) }
    }

    suspend fun react(postId: Long, r: Reaction?) { api.rpc("react", JSONObject().put("p_post", postId).put("p_kind", r?.id ?: JSONObject.NULL)) }

    suspend fun setSaved(postId: Long, saved: Boolean) {
        if (saved) ignoreDuplicate { api.insert("saves", JSONObject().put("post_id", postId), returning = false) }
        else api.delete("saves", "post_id=eq.$postId&user_id=eq.${uid()}")
    }

    suspend fun recordShare(postId: Long) { api.insert("shares", JSONObject().put("post_id", postId), returning = false) }

    suspend fun setFollowing(userId: String, follow: Boolean) {
        if (follow) ignoreDuplicate { api.insert("follows", JSONObject().put("followee", userId), returning = false) }
        else api.delete("follows", "follower=eq.${uid()}&followee=eq.$userId")
    }

    /** People I follow who also follow me: the ones I can message and call. */
    suspend fun friends(): List<ProfileCard> {
        val me = uid()
        fun ids(a: JSONArray, k: String) = (0 until a.length()).map { a.getJSONObject(it).getString(k) }.toSet()
        val both = ids(api.get("follows?follower=eq.$me&select=followee&limit=500"), "followee") intersect ids(api.get("follows?followee=eq.$me&select=follower&limit=500"), "follower")
        if (both.isEmpty()) return emptyList()
        val a = api.get("profile_cards?id=in.(${both.take(100).joinToString(",")})&select=*&order=display_name.asc")
        return (0 until a.length()).map { card(a.getJSONObject(it)) }.filter { !it.suspended }
    }

    suspend fun canContact(userId: String): Boolean = api.rpc("can_contact", JSONObject().put("p_other", userId))?.toString() == "true"

    // ───── Comments ─────

    suspend fun comments(postId: Long): List<Comment> {
        val arr = api.get("comment_list?post_id=eq.$postId&select=*&order=created_at.asc&limit=300")
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Comment(
                o.getLong("id"), o.getLong("post_id"), o.optLong("parent_id").takeIf { v -> v > 0 && !o.isNull("parent_id") }, o.getString("author"), o.getString("body"),
                Instant.parse(o.getString("created_at").fixTime()), o.getString("username"), o.getString("display_name"), o.str("avatar_path"),
                o.optBoolean("verified"), o.optInt("like_count"), o.optBoolean("liked_by_me"),
            )
        }
    }

    suspend fun addComment(postId: Long, body: String, parentId: Long? = null) {
        val t = body.trim()
        require(t.length in 1..500) { "Comment: 1–500 characters." }
        val row = JSONObject().put("post_id", postId).put("body", t)
        if (parentId != null) row.put("parent_id", parentId)
        api.insert("comments", row, returning = false)
    }

    suspend fun setCommentLiked(commentId: Long, liked: Boolean) {
        if (liked) ignoreDuplicate { api.insert("comment_likes", JSONObject().put("comment_id", commentId), returning = false) }
        else api.delete("comment_likes", "comment_id=eq.$commentId&user_id=eq.${uid()}")
    }

    suspend fun deleteComment(id: Long) = api.delete("comments", "id=eq.$id")

    // ───── Safety ─────

    suspend fun report(postId: Long?, commentId: Long?, reason: String, details: String) {
        val row = JSONObject().put("reason", reason).put("details", details.take(500))
        if (postId != null) row.put("post_id", postId) else row.put("comment_id", commentId)
        runCatching { api.insert("reports", row, returning = false) }
            .onFailure { if ((it.message ?: "").contains("duplicate", true)) error("You already reported this.") else throw it }
    }

    suspend fun block(userId: String) {
        ignoreDuplicate { api.insert("blocks", JSONObject().put("blocked", userId), returning = false) }
        runCatching { setFollowing(userId, false) }
    }

    suspend fun deletePost(p: Post) {
        api.delete("posts", "id=eq.${p.id}")
        api.removeFiles(p.media.map { it.path })
    }

    suspend fun setHidden(postId: Long, hidden: Boolean) { api.rpc("set_post_hidden", JSONObject().put("p_id", postId).put("p_hidden", hidden)) }

    /** Deletes my files, then my account (the database removes everything else). */
    suspend fun deleteAccount() {
        val uid = uid()
        val files = mutableListOf<String>()
        api.get("post_media?select=path&path=like.$uid%2F*").let { a -> for (i in 0 until a.length()) files += a.getJSONObject(i).getString("path") }
        api.get("stories?author=eq.$uid&select=media_path").let { a -> for (i in 0 until a.length()) files += a.getJSONObject(i).getString("media_path") }
        _me.value?.avatarPath?.let { files += it }
        _me.value?.coverPath?.let { files += it }
        api.removeFiles(files.distinct())
        api.rpc("delete_my_account")
        api.clear()
        _me.value = null
    }

    // ───── Stories ─────

    suspend fun storyGroups(): List<StoryGroup> {
        val arr = api.get("story_feed?select=*&order=created_at.asc&limit=300")
        val stories = (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            Story(
                o.getLong("id"), o.getString("author"), o.getString("media_path"), o.getString("media_type"), o.optString("caption"), o.optString("visibility"),
                Instant.parse(o.getString("created_at").fixTime()), Instant.parse(o.getString("expires_at").fixTime()), o.getString("username"), o.getString("display_name"),
                o.str("avatar_path"), o.optBoolean("viewed_by_me"), if (o.isNull("view_count")) null else o.optInt("view_count"),
            )
        }
        val me = api.session.value?.userId
        return stories.groupBy { it.author }.map { (a, l) -> StoryGroup(a, l[0].username, l[0].displayName, l[0].avatarPath, l) }
            .sortedWith(compareBy<StoryGroup>({ it.author != me }, { it.allViewed }, { -(it.stories.last().createdAt.epochSecond) }))
    }

    suspend fun createStory(uri: Uri, isVideo: Boolean, caption: String, followersOnly: Boolean) {
        val uid = uid()
        val check = checkMedia(uri, isVideo)
        if (check is MediaCheck.Refused) error(check.reason)
        val path = upload(uid, uri, isVideo)
        val row = JSONObject().put("media_path", path).put("media_type", if (isVideo) "video" else "image")
            .put("caption", caption.trim().take(200)).put("visibility", if (followersOnly) "followers" else "public").put("ai_checked", true)
        try { api.insert("stories", row, returning = false) } catch (e: Exception) { api.removeFiles(listOf(path)); throw e }
    }

    suspend fun viewStory(id: Long, reaction: Reaction? = null) { api.rpc("view_story", JSONObject().put("p_story", id).put("p_reaction", reaction?.id ?: JSONObject.NULL)) }

    suspend fun replyStory(id: Long, body: String) {
        val t = body.trim()
        require(t.length in 1..300) { "Reply: 1–300 characters." }
        api.insert("story_replies", JSONObject().put("story_id", id).put("body", t), returning = false)
    }

    suspend fun storyViewers(id: Long): List<StoryViewer> {
        val arr = api.get("story_views?story_id=eq.$id&select=reaction,viewed_at,profiles(username,display_name)&order=viewed_at.desc&limit=200")
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it); val p = o.optJSONObject("profiles") ?: JSONObject()
            StoryViewer(p.optString("username"), p.optString("display_name"), Reaction.of(o.str("reaction")), Instant.parse(o.getString("viewed_at").fixTime()))
        }
    }

    suspend fun deleteStory(s: Story) { api.delete("stories", "id=eq.${s.id}"); api.removeFiles(listOf(s.mediaPath)) }

    // ───── Notifications ─────

    suspend fun notifications(): List<Notification> {
        val arr = api.get("notifications?select=*,actor_profile:profiles!notifications_actor_fkey(username,display_name,avatar_path)&order=created_at.desc&limit=100")
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it); val a = o.optJSONObject("actor_profile") ?: JSONObject()
            Notification(
                o.getLong("id"), o.getString("kind"), o.getString("actor"), a.optString("username"), a.optString("display_name"), a.str("avatar_path"),
                o.long("post_id"), o.long("comment_id"), o.long("story_id"), o.optBoolean("read"), Instant.parse(o.getString("created_at").fixTime()),
                o.str("detail"), if (o.isNull("amount")) null else o.optInt("amount"),
            )
        }
    }

    suspend fun unreadCount(): Int = api.get("notifications?read=is.false&select=id&limit=100").length()

    suspend fun markAllRead() { api.rpc("mark_notifications_read") }

    // ───── Accountability buddy ─────

    fun isSignedIn(): Boolean = api.session.value != null

    /** Both directions: my buddies (I am owner) and people who chose me (I am buddy). */
    suspend fun buddies(): List<BuddyLink> {
        val me = uid()
        val arr = api.get("buddies?select=*,owner_p:profiles!buddies_owner_fkey(username,display_name),buddy_p:profiles!buddies_buddy_fkey(username,display_name)&order=created_at.desc")
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            val mine = o.getString("owner") == me
            val other = (if (mine) o.optJSONObject("buddy_p") else o.optJSONObject("owner_p")) ?: JSONObject()
            BuddyLink(o.getString("owner"), o.getString("buddy"), mine, other.optString("username"), other.optString("display_name"), o.getString("status") == "accepted")
        }
    }

    /** Ask a community member (by username) to be my buddy. */
    suspend fun requestBuddy(username: String) {
        val u = username.trim().removePrefix("@")
        val id = api.get("profile_cards?username=eq.${Supabase.enc(u)}&select=id").optJSONObject(0)?.optString("id")
            ?: error("No member with username @$u")
        api.rpc("buddy_request", JSONObject().put("p_buddy", id))
    }

    suspend fun acceptBuddy(ownerId: String) { api.rpc("buddy_accept", JSONObject().put("p_owner", ownerId)) }

    suspend fun endBuddy(link: BuddyLink) = api.delete("buddies", "owner=eq.${link.owner}&buddy=eq.${link.buddy}")

    suspend fun sendBuddyAlert(code: String, amount: Int) {
        api.rpc("buddy_alert", JSONObject().put("p_code", code).put("p_amount", amount))
    }

    // ───── Focus rooms ─────
    // Minutes are counted by the server from the room's start time; the app never sends a number of minutes.

    suspend fun createFocusRoom(name: String, minutes: Int): String =
        api.rpc("focus_room_create", JSONObject().put("p_name", name).put("p_minutes", minutes)).toString().trim('"')

    suspend fun joinFocusRoom(code: String): Long =
        api.rpc("focus_room_join", JSONObject().put("p_code", code)).toString().trim('"').toLong()

    suspend fun startFocusRoom(room: Long) { api.rpc("focus_room_start", JSONObject().put("p_room", room)) }

    suspend fun leaveFocusRoom(room: Long): Int =
        api.rpc("focus_room_leave", JSONObject().put("p_room", room))?.toString()?.trim('"')?.toIntOrNull() ?: 0

    suspend fun focusRoom(room: Long): FocusRoom {
        val o = api.rpc("focus_room_state", JSONObject().put("p_room", room)) as JSONObject
        val m = o.optJSONArray("members") ?: JSONArray()
        return FocusRoom(
            o.getLong("id"), o.getString("code"), o.getString("name"), o.getInt("minutes"), o.getString("host"),
            o.optString("started_at").takeIf { it.isNotBlank() && it != "null" }?.let(::parseTime),
            parseTime(o.getString("now")),
            (0 until m.length()).map { i -> m.getJSONObject(i).let { p -> FocusPerson(p.getString("id"), p.optString("username"), p.optString("display_name"), 0, false) } },
            o.getString("host") == uid(),
        )
    }

    suspend fun myFocusRooms(): List<Triple<Long, String, String>> {
        val a = api.rpc("focus_my_rooms") as? JSONArray ?: return emptyList()
        return (0 until a.length()).map { a.getJSONObject(it).let { o -> Triple(o.getLong("id"), o.getString("code"), o.getString("name")) } }
    }

    /** Last 7 days of room minutes: me and the people I follow. */
    suspend fun focusLeaderboard(): List<FocusPerson> {
        val a = api.rpc("focus_leaderboard") as? JSONArray ?: return emptyList()
        return (0 until a.length()).map { a.getJSONObject(it).let { p -> FocusPerson(p.getString("id"), p.optString("username"), p.optString("display_name"), p.optInt("minutes"), p.optBoolean("me")) } }
    }

    private fun parseTime(t: String): Long = java.time.OffsetDateTime.parse(t.replace(' ', 'T').let { if (Regex("[+-]\\d\\d$").containsMatchIn(it)) "$it:00" else it }).toInstant().toEpochMilli()

    // ───── Support chat ─────

    /** Sends the recent conversation to the 17π support chat function; nothing is stored there. */
    suspend fun supportChat(turns: List<Pair<Boolean, String>>, mode: String = "support", context: String? = null): String {
        val arr = org.json.JSONArray()
        turns.takeLast(20).forEach { (mine, text) -> arr.put(JSONObject().put("role", if (mine) "user" else "assistant").put("text", text)) }
        val body = JSONObject().put("messages", arr).put("mode", mode)
        if (context != null) body.put("context", context.take(4000))
        val r = api.function("support-chat", body) as? JSONObject ?: error("No answer")
        return r.optString("text").ifBlank { error("No answer") }
    }

    // ───── Admin ─────

    suspend fun adminStats(): JSONObject = api.rpc("admin_stats") as? JSONObject ?: JSONObject()

    suspend fun adminReports(): List<AdminReport> {
        val arr = api.get("admin_reports?select=*&order=created_at.desc&limit=100")
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            AdminReport(
                o.getLong("id"), o.long("post_id"), o.long("comment_id"), o.getString("reason"), o.optString("details"), Instant.parse(o.getString("created_at").fixTime()),
                o.optString("reporter_username"), o.str("target_user"), o.str("target_username"), o.str("target_text"), if (o.isNull("target_hidden")) null else o.optBoolean("target_hidden"),
            )
        }
    }

    suspend fun adminSetUser(userId: String, suspended: Boolean? = null, verified: Boolean? = null) {
        api.rpc("admin_set_user", JSONObject().put("p_user", userId).put("p_suspended", suspended ?: JSONObject.NULL).put("p_verified", verified ?: JSONObject.NULL))
    }

    suspend fun findUsers(q: String): List<ProfileCard> {
        val arr = api.get("profile_cards?select=*&order=created_at.desc&limit=50" + if (q.isNotBlank()) "&username=ilike." + Supabase.enc("*" + q.trim().replace("*", "") + "*") else "")
        return (0 until arr.length()).map { card(arr.getJSONObject(it)) }
    }

    suspend fun adminDeletePost(postId: Long) = api.delete("posts", "id=eq.$postId")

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
            else MediaCheck.Refused("17π's safety check flagged this as possibly unsuitable, so it can't be shared.")
        }
    }

    /** Up to 10 photos, or one video (posted as a reel). */
    suspend fun createPost(body: String, topic: Topic, media: List<Uri>, isVideo: Boolean, visibility: Visibility, location: String) {
        val uid = uid()
        val text = body.trim()
        require(text.length <= 2000) { "Posts can be up to 2000 characters." }
        require(text.isNotEmpty() || media.isNotEmpty()) { "Write something or add a photo or video." }
        require(media.size <= if (isVideo) 1 else 10) { if (isVideo) "One video per post." else "Up to 10 photos per post." }
        for (m in media) { val c = checkMedia(m, isVideo); if (c is MediaCheck.Refused) error(c.reason) }
        val uploaded = mutableListOf<String>()
        try {
            for (m in media) uploaded += upload(uid, m, isVideo)
            val type = if (isVideo) "video" else "image"
            val row = JSONObject().put("body", text).put("topic", topic.id).put("visibility", visibility.id).put("is_reel", isVideo)
            location.trim().take(80).takeIf { it.isNotEmpty() }?.let { row.put("location", it) }
            if (uploaded.isNotEmpty()) row.put("media_path", uploaded[0]).put("media_type", type).put("ai_checked", true)
            val id = api.insert("posts", row)?.getLong("id") ?: error("Could not create the post.")
            uploaded.forEachIndexed { i, path -> api.insert("post_media", JSONObject().put("post_id", id).put("idx", i).put("path", path).put("type", type), returning = false) }
        } catch (e: Exception) {
            api.removeFiles(uploaded)
            throw e
        }
    }

    fun mediaUrl(path: String) = api.publicUrl(path)

    // ───── Helpers ─────

    private fun uid() = api.session.value?.userId ?: error("Please sign in")

    private suspend fun ignoreDuplicate(block: suspend () -> Unit) {
        runCatching { block() }.onFailure { if (!(it.message ?: "").contains("duplicate", true)) throw it }
    }

    private suspend fun upload(uid: String, uri: Uri, isVideo: Boolean): String {
        val (bytes, type, ext) = if (isVideo) Triple(readAll(uri), "video/mp4", "mp4") else Triple(jpeg(uri, 1600), "image/jpeg", "jpg")
        require(bytes.size <= MAX_BYTES) { "The file is larger than 15 MB." }
        val path = "$uid/${UUID.randomUUID()}.$ext"
        api.upload(path, bytes, type)
        return path
    }

    private suspend fun uploadPhoto(uri: Uri, maxEdge: Int): String {
        val c = checkMedia(uri, false)
        if (c is MediaCheck.Refused) error(c.reason)
        val path = "${uid()}/${UUID.randomUUID()}.jpg"
        api.upload(path, jpeg(uri, maxEdge), "image/jpeg")
        return path
    }

    /** Re-encodes photos as JPEG. This also drops EXIF data such as GPS location. */
    private suspend fun jpeg(uri: Uri, maxEdge: Int): ByteArray = withContext(Dispatchers.IO) {
        val bmp = analyzer.decodeSampled(uri, maxEdge) ?: error("Could not read the photo.")
        try {
            val scale = minOf(1f, maxEdge.toFloat() / maxOf(bmp.width, bmp.height))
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

    private fun profile(o: JSONObject) = Profile(
        o.getString("id"), o.getString("username"), o.getString("display_name"), o.optString("bio"), o.str("avatar_path"), o.optBoolean("is_admin"),
        o.str("cover_path"), o.optBoolean("verified"), o.optBoolean("suspended"),
    )

    private fun card(o: JSONObject) = ProfileCard(
        o.getString("id"), o.getString("username"), o.getString("display_name"), o.optString("bio"), o.str("avatar_path"), o.str("cover_path"),
        o.optBoolean("verified"), o.optBoolean("suspended"), o.optBoolean("is_admin"), o.optInt("followers"), o.optInt("following"), o.optInt("post_count"), o.optBoolean("followed_by_me"),
    )

    private fun post(o: JSONObject): Post {
        val m = o.optJSONArray("media") ?: JSONArray()
        val tops = o.optJSONArray("top_reactions") ?: JSONArray()
        return Post(
            id = o.getLong("id"), author = o.getString("author"), body = o.optString("body"), topic = Topic.of(o.optString("topic")),
            media = (0 until m.length()).map { Media(m.getJSONObject(it).getString("path"), m.getJSONObject(it).getString("type")) },
            visibility = Visibility.of(o.str("visibility")), location = o.str("location"), isReel = o.optBoolean("is_reel"), hidden = o.optBoolean("hidden"),
            createdAt = Instant.parse(o.getString("created_at").fixTime()), username = o.getString("username"), displayName = o.getString("display_name"),
            avatarPath = o.str("avatar_path"), verified = o.optBoolean("verified"), reactionCount = o.optInt("reaction_count"),
            topReactions = (0 until tops.length()).mapNotNull { Reaction.of(tops.optString(it)) }, myReaction = Reaction.of(o.str("my_reaction")),
            commentCount = o.optInt("comment_count"), shareCount = o.optInt("share_count"), savedByMe = o.optBoolean("saved_by_me"), followingAuthor = o.optBoolean("following_author"),
        )
    }

    companion object {
        const val MAX_BYTES = 15L * 1024 * 1024
        const val MAX_VIDEO_MS = 60_000L
    }
}

internal fun JSONObject.str(k: String): String? = if (isNull(k)) null else optString(k).takeIf { it.isNotBlank() && it != "null" }
internal fun JSONObject.long(k: String): Long? = if (isNull(k) || !has(k)) null else optLong(k)

/** Postgres timestamps like "2026-12-26T06:40:12.123456+00:00" → ISO instant. */
internal fun String.fixTime(): String = replace(" ", "T").let { if (it.endsWith("+00:00")) it.removeSuffix("+00:00") + "Z" else it }
