package com.seventeenpi.feature.community

import android.app.Activity
import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.seventeenpi.container
import com.seventeenpi.core.community.Comment
import com.seventeenpi.core.community.FeedMode
import com.seventeenpi.core.community.MediaCheck
import com.seventeenpi.core.community.Post
import com.seventeenpi.core.community.Profile
import com.seventeenpi.core.community.Reaction
import com.seventeenpi.core.community.StoryGroup
import com.seventeenpi.core.community.Topic
import com.seventeenpi.core.community.Visibility
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FeedState(
    val posts: List<Post> = emptyList(),
    val loading: Boolean = false,
    val refreshing: Boolean = false,
    val end: Boolean = false,
    val error: String? = null,
)

data class Extras(
    val message: String? = null, val busy: Boolean = false, val checkingProfile: Boolean = false,
    val stories: List<StoryGroup> = emptyList(), val unread: Int = 0, val mode: FeedMode = FeedMode.LATEST,
)

data class CommunityUi(
    val configured: Boolean = true,
    val signedIn: Boolean = false,
    val checkingProfile: Boolean = false,
    val me: Profile? = null,
    val mode: FeedMode = FeedMode.LATEST,
    val feed: FeedState = FeedState(),
    val reels: FeedState = FeedState(),
    val stories: List<StoryGroup> = emptyList(),
    val unread: Int = 0,
    val message: String? = null,
    val busy: Boolean = false,
)

class CommunityViewModel(app: Application) : AndroidViewModel(app) {
    val community = app.container.community
    private val feed = MutableStateFlow(FeedState())
    private val reels = MutableStateFlow(FeedState())
    private val extra = MutableStateFlow(Extras())

    val state: StateFlow<CommunityUi> = combine(community.session, community.me, feed, reels, extra) { s, me, f, r, ex ->
        CommunityUi(
            configured = community.api.configured, signedIn = s != null, me = me, mode = ex.mode, feed = f, reels = r,
            stories = ex.stories, unread = ex.unread, message = ex.message, busy = ex.busy, checkingProfile = ex.checkingProfile,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CommunityUi(configured = community.api.configured))

    init { if (community.session.value != null) start() }

    fun say(m: String?) = extra.update { it.copy(message = m) }
    private fun setBusy(b: Boolean) = extra.update { it.copy(busy = b) }
    fun clearMessage() = say(null)

    private fun start() = viewModelScope.launch {
        extra.update { it.copy(checkingProfile = true) }
        runCatching { community.loadMe() }.onFailure { say(it.message) }
        extra.update { it.copy(checkingProfile = false) }
        if (community.me.value != null) refreshAll()
    }

    fun signIn(activity: Activity) = viewModelScope.launch {
        setBusy(true)
        runCatching { if (community.signIn(activity)) start() }.onFailure { say(it.message ?: "Sign-in failed. Please try again.") }
        setBusy(false)
    }

    fun createProfile(username: String, name: String) = viewModelScope.launch {
        setBusy(true)
        runCatching { community.createProfile(username, name) }.onSuccess { refreshAll() }.onFailure { say(it.message) }
        setBusy(false)
    }

    fun setMode(m: FeedMode) { extra.update { it.copy(mode = m) }; refresh() }

    /** Feed + stories + unread badge. */
    fun refreshAll() { refresh(); refreshStories(); refreshUnread() }

    fun refreshStories() = viewModelScope.launch {
        if (community.me.value == null) return@launch
        runCatching { community.storyGroups() }.onSuccess { g -> extra.update { it.copy(stories = g) } }
    }

    fun refreshUnread() = viewModelScope.launch {
        if (community.me.value == null) return@launch
        runCatching { community.unreadCount() }.onSuccess { n -> extra.update { it.copy(unread = n) } }
    }

    fun refresh() = viewModelScope.launch {
        if (community.me.value == null) return@launch
        feed.update { it.copy(refreshing = true, error = null) }
        runCatching { community.feed(extra.value.mode) }
            .onSuccess { list -> feed.value = FeedState(posts = list, end = list.size < 20) }
            .onFailure { e -> feed.update { it.copy(refreshing = false, error = e.message) } }
    }

    fun loadMore() = viewModelScope.launch {
        val f = feed.value
        if (f.loading || f.refreshing || f.end || f.posts.isEmpty()) return@launch
        feed.update { it.copy(loading = true) }
        val mode = extra.value.mode
        runCatching { if (mode == FeedMode.TRENDING) community.feed(mode, offset = f.posts.size) else community.feed(mode, before = f.posts.last().createdAt) }
            .onSuccess { list -> feed.update { it.copy(posts = (it.posts + list).distinctBy { p -> p.id }, loading = false, end = list.size < 20) } }
            .onFailure { e -> feed.update { it.copy(loading = false, error = e.message) } }
    }

    fun loadReels(more: Boolean = false) = viewModelScope.launch {
        val r = reels.value
        if (r.loading || (more && r.end)) return@launch
        reels.update { it.copy(loading = true, error = null) }
        runCatching { community.feed(reelsOnly = true, before = if (more) r.posts.lastOrNull()?.createdAt else null) }
            .onSuccess { list -> reels.update { FeedState(posts = if (more) (it.posts + list).distinctBy { p -> p.id } else list, end = list.size < 20) } }
            .onFailure { e -> reels.update { it.copy(loading = false, error = e.message) } }
    }

    /** Posts opened from a profile grid or a notification, so the post page can show them in full. */
    val opened = androidx.compose.runtime.mutableStateMapOf<Long, Post>()
    fun open(p: Post) { opened[p.id] = p }

    private fun patch(id: Long, f: (Post) -> Post) {
        opened[id]?.let { opened[id] = f(it) }
        feed.update { s -> s.copy(posts = s.posts.map { if (it.id == id) f(it) else it }) }
        reels.update { s -> s.copy(posts = s.posts.map { if (it.id == id) f(it) else it }) }
    }

    private fun patchAuthor(author: String, f: (Post) -> Post) {
        feed.update { s -> s.copy(posts = s.posts.map { if (it.author == author) f(it) else it }) }
        reels.update { s -> s.copy(posts = s.posts.map { if (it.author == author) f(it) else it }) }
    }

    /** Tap = like / remove; long-press picks another reaction. One reaction per person. */
    fun react(p: Post, r: Reaction?) {
        val before = p
        val next = if (r != null && p.myReaction == r) null else r
        patch(p.id) {
            val count = it.reactionCount + (if (it.myReaction == null && next != null) 1 else 0) - (if (it.myReaction != null && next == null) 1 else 0)
            val tops = (listOfNotNull(next) + it.topReactions).distinct().take(3).let { t -> if (next == null && it.myReaction != null && count == 0) emptyList() else t }
            it.copy(myReaction = next, reactionCount = count.coerceAtLeast(0), topReactions = tops)
        }
        viewModelScope.launch { runCatching { community.react(p.id, next) }.onFailure { patch(p.id) { before }; say(it.message) } }
    }

    fun toggleSave(p: Post) {
        val now = !p.savedByMe
        patch(p.id) { it.copy(savedByMe = now) }
        viewModelScope.launch {
            runCatching { community.setSaved(p.id, now) }.onSuccess { say(if (now) "Saved" else "Removed from saved") }
                .onFailure { patch(p.id) { it.copy(savedByMe = !now) }; say(it.message) }
        }
    }

    fun shared(p: Post) {
        patch(p.id) { it.copy(shareCount = it.shareCount + 1) }
        viewModelScope.launch { runCatching { community.recordShare(p.id) }.onFailure { patch(p.id) { it.copy(shareCount = (it.shareCount - 1).coerceAtLeast(0)) } } }
    }

    fun setFollowing(userId: String, follow: Boolean, username: String) {
        patchAuthor(userId) { it.copy(followingAuthor = follow) }
        viewModelScope.launch {
            runCatching { community.setFollowing(userId, follow) }
                .onSuccess { say(if (follow) "Following @$username" else "Unfollowed @$username"); refreshStories() }
                .onFailure { patchAuthor(userId) { p -> p.copy(followingAuthor = !follow) }; say(it.message) }
        }
    }

    fun report(p: Post, reason: String, details: String) = viewModelScope.launch {
        runCatching { community.report(p.id, null, reason, details) }
            .onSuccess { say("Thank you. The report was sent; reported posts are reviewed and hidden if needed.") }
            .onFailure { say(it.message) }
    }

    fun block(userId: String, username: String) = viewModelScope.launch {
        runCatching { community.block(userId) }
            .onSuccess {
                feed.update { s -> s.copy(posts = s.posts.filter { it.author != userId }) }
                reels.update { s -> s.copy(posts = s.posts.filter { it.author != userId }) }
                extra.update { e -> e.copy(stories = e.stories.filter { it.author != userId }) }
                say("You won't see @$username anymore.")
            }
            .onFailure { say(it.message) }
    }

    fun delete(p: Post) = viewModelScope.launch {
        runCatching { community.deletePost(p) }
            .onSuccess { opened.remove(p.id); feed.update { s -> s.copy(posts = s.posts.filter { it.id != p.id }) }; reels.update { s -> s.copy(posts = s.posts.filter { it.id != p.id }) }; say("Post deleted.") }
            .onFailure { say(it.message) }
    }

    fun setHidden(p: Post, hidden: Boolean) = viewModelScope.launch {
        runCatching { community.setHidden(p.id, hidden) }.onSuccess { patch(p.id) { it.copy(hidden = hidden) }; say(if (hidden) "Post hidden." else "Post restored.") }
            .onFailure { say(it.message) }
    }

    suspend fun check(uri: Uri, isVideo: Boolean): MediaCheck = community.checkMedia(uri, isVideo)

    /** The person says the AI flagged their own photo or video by mistake. Counted on this phone only; nothing is uploaded. */
    fun markFalseFlag() = viewModelScope.launch {
        runCatching { getApplication<Application>().container.settings.addFalseAlarm() }
        say("Thanks. Noted on this phone to help improve the check. The file still can't be shared.")
    }

    fun post(body: String, topic: Topic, media: List<Uri>, isVideo: Boolean, visibility: Visibility, location: String, onDone: () -> Unit) = viewModelScope.launch {
        setBusy(true)
        runCatching { community.createPost(body, topic, media, isVideo, visibility, location) }
            .onSuccess { say(if (isVideo) "Reel posted!" else "Posted!"); refresh(); if (isVideo) loadReels(); onDone() }
            .onFailure { say(it.message ?: "Could not post. Please try again.") }
        setBusy(false)
    }

    fun postStory(uri: Uri, isVideo: Boolean, caption: String, followersOnly: Boolean, onDone: () -> Unit) = viewModelScope.launch {
        setBusy(true)
        runCatching { community.createStory(uri, isVideo, caption, followersOnly) }
            .onSuccess { say("Story shared for 24 hours."); refreshStories(); onDone() }
            .onFailure { say(it.message ?: "Could not share the story.") }
        setBusy(false)
    }

    fun markStoryViewed(storyId: Long) {
        extra.update { e -> e.copy(stories = e.stories.map { g -> g.copy(stories = g.stories.map { if (it.id == storyId) it.copy(viewedByMe = true) else it }) }) }
        viewModelScope.launch { runCatching { community.viewStory(storyId) } }
    }

    suspend fun comments(postId: Long): List<Comment> = community.comments(postId)
    suspend fun addComment(postId: Long, body: String, parentId: Long?) { community.addComment(postId, body, parentId); patch(postId) { it.copy(commentCount = it.commentCount + 1) } }
    suspend fun deleteComment(postId: Long, id: Long) { community.deleteComment(id); patch(postId) { it.copy(commentCount = (it.commentCount - 1).coerceAtLeast(0)) } }
    suspend fun search(q: String): List<Post> = community.feed(query = q, limit = 40)

    fun updateProfile(name: String, bio: String, avatar: Uri?, cover: Uri?, onDone: () -> Unit) = viewModelScope.launch {
        setBusy(true)
        runCatching { community.updateProfile(name, bio, avatar, cover) }.onSuccess { say("Profile saved."); onDone() }.onFailure { say(it.message) }
        setBusy(false)
    }

    fun signOut() = viewModelScope.launch {
        getApplication<Application>().container.talkCenter.forgetPush()
        community.signOut(); feed.value = FeedState(); reels.value = FeedState(); extra.update { Extras() }
    }

    fun deleteAccount(onDone: () -> Unit) = viewModelScope.launch {
        setBusy(true)
        runCatching { community.deleteAccount() }
            .onSuccess { feed.value = FeedState(); reels.value = FeedState(); extra.update { Extras(message = "Your community account and posts were deleted.") }; onDone() }
            .onFailure { say(it.message) }
        setBusy(false)
    }
}
