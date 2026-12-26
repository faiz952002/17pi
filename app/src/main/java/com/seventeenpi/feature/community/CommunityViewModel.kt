package com.seventeenpi.feature.community

import android.app.Activity
import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.seventeenpi.container
import com.seventeenpi.core.community.Comment
import com.seventeenpi.core.community.MediaCheck
import com.seventeenpi.core.community.Post
import com.seventeenpi.core.community.Profile
import com.seventeenpi.core.community.Topic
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

data class CommunityUi(
    val configured: Boolean = true,
    val signedIn: Boolean = false,
    val checkingProfile: Boolean = false,
    val me: Profile? = null,
    val topic: Topic? = null,
    val feed: FeedState = FeedState(),
    val reels: FeedState = FeedState(),
    val message: String? = null,
    val busy: Boolean = false,
)

class CommunityViewModel(app: Application) : AndroidViewModel(app) {
    val community = app.container.community
    private val topic = MutableStateFlow<Topic?>(null)
    private val feed = MutableStateFlow(FeedState())
    private val reels = MutableStateFlow(FeedState())
    private val extra = MutableStateFlow(Triple<String?, Boolean, Boolean>(null, false, false)) // message, busy, checkingProfile

    val state: StateFlow<CommunityUi> = combine(community.session, community.me, topic, combine(feed, reels) { f, r -> f to r }, extra) { s, me, t, fr, ex ->
        CommunityUi(
            configured = community.api.configured, signedIn = s != null, me = me, topic = t,
            feed = fr.first, reels = fr.second, message = ex.first, busy = ex.second, checkingProfile = ex.third,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CommunityUi(configured = community.api.configured))

    init { if (community.session.value != null) start() }

    private fun setMessage(m: String?) = extra.update { it.copy(first = m) }
    private fun setBusy(b: Boolean) = extra.update { it.copy(second = b) }
    fun clearMessage() = setMessage(null)

    private fun start() = viewModelScope.launch {
        extra.update { it.copy(third = true) }
        runCatching { community.loadMe() }.onFailure { setMessage(it.message) }
        extra.update { it.copy(third = false) }
        if (community.me.value != null) refresh()
    }

    fun signIn(activity: Activity) = viewModelScope.launch {
        setBusy(true)
        runCatching { if (community.signIn(activity)) start() }.onFailure { setMessage(it.message ?: "Sign-in failed. Please try again.") }
        setBusy(false)
    }

    fun createProfile(username: String, name: String, onDone: () -> Unit = {}) = viewModelScope.launch {
        setBusy(true)
        runCatching { community.createProfile(username, name) }
            .onSuccess { refresh(); onDone() }
            .onFailure { setMessage(it.message) }
        setBusy(false)
    }

    fun setTopic(t: Topic?) { topic.value = t; refresh() }

    fun refresh() = viewModelScope.launch {
        if (community.me.value == null) return@launch
        feed.update { it.copy(refreshing = true, error = null) }
        runCatching { community.feed(topic.value) }
            .onSuccess { list -> feed.value = FeedState(posts = list, end = list.size < 20) }
            .onFailure { e -> feed.update { it.copy(refreshing = false, error = e.message) } }
    }

    fun loadMore() = viewModelScope.launch {
        val f = feed.value
        if (f.loading || f.end || f.posts.isEmpty()) return@launch
        feed.update { it.copy(loading = true) }
        runCatching { community.feed(topic.value, before = f.posts.last().createdAt) }
            .onSuccess { list -> feed.update { it.copy(posts = (it.posts + list).distinctBy { p -> p.id }, loading = false, end = list.size < 20) } }
            .onFailure { e -> feed.update { it.copy(loading = false, error = e.message) } }
    }

    fun loadReels(more: Boolean = false) = viewModelScope.launch {
        val r = reels.value
        if (r.loading || (more && r.end)) return@launch
        reels.update { it.copy(loading = true, error = null) }
        runCatching { community.feed(videosOnly = true, before = if (more) r.posts.lastOrNull()?.createdAt else null) }
            .onSuccess { list -> reels.update { FeedState(posts = if (more) (it.posts + list).distinctBy { p -> p.id } else list, end = list.size < 20) } }
            .onFailure { e -> reels.update { it.copy(loading = false, error = e.message) } }
    }

    private fun patch(id: Long, f: (Post) -> Post) {
        feed.update { s -> s.copy(posts = s.posts.map { if (it.id == id) f(it) else it }) }
        reels.update { s -> s.copy(posts = s.posts.map { if (it.id == id) f(it) else it }) }
    }

    fun toggleLike(p: Post) {
        val now = !p.likedByMe
        patch(p.id) { it.copy(likedByMe = now, likeCount = (it.likeCount + if (now) 1 else -1).coerceAtLeast(0)) }
        viewModelScope.launch {
            runCatching { community.setLiked(p.id, now) }.onFailure {
                patch(p.id) { it.copy(likedByMe = !now, likeCount = (it.likeCount + if (now) -1 else 1).coerceAtLeast(0)) }
                setMessage(it.message)
            }
        }
    }

    fun toggleSave(p: Post) {
        val now = !p.savedByMe
        patch(p.id) { it.copy(savedByMe = now) }
        viewModelScope.launch {
            runCatching { community.setSaved(p.id, now) }.onSuccess { setMessage(if (now) "Saved" else "Removed from saved") }
                .onFailure { patch(p.id) { it.copy(savedByMe = !now) }; setMessage(it.message) }
        }
    }

    fun report(p: Post, reason: String, details: String) = viewModelScope.launch {
        runCatching { community.report(p.id, null, reason, details) }
            .onSuccess { setMessage("Thank you. The report was sent; reported posts are reviewed and hidden if needed.") }
            .onFailure { setMessage(it.message) }
    }

    fun block(p: Post) = viewModelScope.launch {
        runCatching { community.block(p.author) }
            .onSuccess { feed.update { s -> s.copy(posts = s.posts.filter { it.author != p.author }) }; reels.update { s -> s.copy(posts = s.posts.filter { it.author != p.author }) }; setMessage("You won't see posts from @${p.username} anymore.") }
            .onFailure { setMessage(it.message) }
    }

    fun delete(p: Post) = viewModelScope.launch {
        runCatching { community.deletePost(p) }
            .onSuccess { feed.update { s -> s.copy(posts = s.posts.filter { it.id != p.id }) }; reels.update { s -> s.copy(posts = s.posts.filter { it.id != p.id }) }; setMessage("Post deleted.") }
            .onFailure { setMessage(it.message) }
    }

    fun setHidden(p: Post, hidden: Boolean) = viewModelScope.launch {
        runCatching { community.setHidden(p.id, hidden) }.onSuccess { patch(p.id) { it.copy(hidden = hidden) }; setMessage(if (hidden) "Post hidden." else "Post restored.") }
            .onFailure { setMessage(it.message) }
    }

    suspend fun check(uri: Uri, isVideo: Boolean): MediaCheck = community.checkMedia(uri, isVideo)

    fun post(body: String, topic: Topic, media: Uri?, isVideo: Boolean, onDone: () -> Unit) = viewModelScope.launch {
        setBusy(true)
        runCatching { community.createPost(body, topic, media, isVideo) }
            .onSuccess { setMessage("Posted!"); refresh(); onDone() }
            .onFailure { setMessage(it.message ?: "Could not post. Please try again.") }
        setBusy(false)
    }

    suspend fun comments(postId: Long): List<Comment> = community.comments(postId)
    suspend fun addComment(postId: Long, body: String) { community.addComment(postId, body); patch(postId) { it.copy(commentCount = it.commentCount + 1) } }
    suspend fun deleteComment(postId: Long, id: Long) { community.deleteComment(id); patch(postId) { it.copy(commentCount = (it.commentCount - 1).coerceAtLeast(0)) } }
    suspend fun search(q: String): List<Post> = community.feed(query = q, limit = 40)
    suspend fun myPosts(): List<Post> = community.feed(authorId = community.me.value?.id, limit = 50)
    suspend fun saved(): List<Post> = community.feed(savedOnly = true, limit = 50)

    fun updateProfile(name: String, bio: String) = viewModelScope.launch {
        runCatching { community.updateProfile(name, bio) }.onSuccess { setMessage("Profile saved.") }.onFailure { setMessage(it.message) }
    }

    fun signOut() = viewModelScope.launch { community.signOut(); feed.value = FeedState(); reels.value = FeedState() }

    fun deleteAccount(onDone: () -> Unit) = viewModelScope.launch {
        setBusy(true)
        runCatching { community.deleteAccount() }
            .onSuccess { feed.value = FeedState(); reels.value = FeedState(); setMessage("Your community account and posts were deleted."); onDone() }
            .onFailure { setMessage(it.message) }
        setBusy(false)
    }
}
