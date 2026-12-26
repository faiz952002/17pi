package com.seventeenpi.feature.community

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.seventeenpi.core.community.MediaCheck
import com.seventeenpi.core.community.Reaction
import com.seventeenpi.core.community.StoryGroup
import com.seventeenpi.core.community.StoryViewer
import com.seventeenpi.ui.components.Bright
import com.seventeenpi.ui.components.PillButton
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** New story: one photo or video (≤60 s), checked by the on-device AI, live for 24 hours. */
@Composable
fun CreateStoryScreen(ui: CommunityUi, vm: CommunityViewModel, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var picked by remember { mutableStateOf<Picked?>(null) }
    var isVideo by remember { mutableStateOf(false) }
    var caption by rememberSaveable { mutableStateOf("") }
    var followersOnly by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    fun use(u: Uri?, video: Boolean) {
        if (u == null) return
        val p = Picked(u); picked = p; isVideo = video; error = ""
        scope.launch { p.check = runCatching { vm.check(u, video) }.getOrElse { MediaCheck.Refused(it.message ?: "The check failed.") } }
    }
    val photo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { use(it, false) }
    val video = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { use(it, true) }
    var launched by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (!launched) { launched = true; photo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) } }
    val host = remember { SnackbarHostState() }
    Messages(ui, vm, host)
    LightBackground {
        Column(Modifier.fillMaxSize().imePadding()) {
            LightTopBar("Create story", onBack)
            Column(Modifier.weight(1f).padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                LightCard(Modifier.fillMaxWidth()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PillButton("Photo", Bright.Green, icon = Icons.Rounded.Image) { photo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                        PillButton("Video", Bright.Purple, icon = Icons.Rounded.Movie) { video.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }
                    }
                    picked?.let { p ->
                        Spacer(Modifier.height(10.dp))
                        Box(Modifier.fillMaxWidth(0.6f).aspectRatio(9f / 16f).clip(RoundedCornerShape(16.dp)).background(Color.Black).align(Alignment.CenterHorizontally)) {
                            if (isVideo) VideoPlayer(p.uri.toString(), Modifier.fillMaxSize(), controls = false)
                            else AsyncImage(p.uri, "Selected photo", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        }
                        Spacer(Modifier.height(6.dp))
                        CheckLine(p, vm)
                    }
                }
                LightCard(Modifier.fillMaxWidth()) {
                    LightField(caption, { caption = it.take(200) }, "Caption (optional)")
                    Spacer(Modifier.height(6.dp))
                    CheckRow(followersOnly, { followersOnly = it }, "Only my followers can see it")
                    Text("Stories disappear after 24 hours. You can see who viewed yours.", color = Light.Muted, fontSize = 12.sp)
                }
            }
            Column(Modifier.fillMaxWidth().background(Color.White).navigationBarsPadding().padding(12.dp)) {
                if (error.isNotEmpty()) Text(error, color = Bright.Red, fontSize = 13.sp)
                PillButton(if (ui.busy) "Sharing…" else "Share to story", Bright.Blue) {
                    val p = picked
                    error = when {
                        ui.busy -> "Please wait…"
                        p == null -> "Choose a photo or video first."
                        p.check == null -> "Wait for the safety check to finish."
                        p.check is MediaCheck.Refused -> (p.check as MediaCheck.Refused).reason
                        else -> ""
                    }
                    if (error.isEmpty() && p != null) vm.postStory(p.uri, isVideo, caption, followersOnly, onBack)
                }
            }
        }
        SnackbarHost(host, Modifier.align(Alignment.BottomCenter).padding(12.dp))
    }
}

/** Full-screen story viewer: progress bars, tap left/right, auto-advance, reactions and replies. */
@Composable
fun StoryViewerScreen(ui: CommunityUi, vm: CommunityViewModel, startAuthor: String, onClose: () -> Unit) {
    val groups: List<StoryGroup> = remember(startAuthor) { ui.stories }
    var g by remember { mutableIntStateOf(groups.indexOfFirst { it.author == startAuthor }.coerceAtLeast(0)) }
    var s by remember(g) { mutableIntStateOf(groups.getOrNull(g)?.stories?.indexOfFirst { !it.viewedByMe }?.takeIf { it >= 0 } ?: 0) }
    var progress by remember { mutableFloatStateOf(0f) }
    var paused by remember { mutableStateOf(false) }
    var reply by remember { mutableStateOf("") }
    var viewers by remember { mutableStateOf<List<StoryViewer>?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    var reacted by remember { mutableStateOf<Reaction?>(null) }
    val scope = rememberCoroutineScope()
    val group = groups.getOrNull(g)
    if (group == null) { LaunchedEffect(Unit) { onClose() }; return }
    val story = group.stories.getOrNull(s) ?: group.stories.last()
    val mine = story.author == ui.me?.id
    fun next() {
        when {
            s < group.stories.size - 1 -> s++
            g < groups.size - 1 -> g++
            else -> onClose()
        }
    }
    fun prev() { if (s > 0) s-- else if (g > 0) g-- }
    LaunchedEffect(story.id) { progress = 0f; reacted = null; if (!mine) vm.markStoryViewed(story.id) }
    val isVideo = story.mediaType == "video"
    LaunchedEffect(story.id, paused, isVideo) {
        if (isVideo) return@LaunchedEffect
        while (progress < 1f) { delay(50); if (!paused) progress += 50f / 5000f }
        next()
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        val url = vm.community.mediaUrl(story.mediaPath)
        if (isVideo) VideoPlayer(url, Modifier.fillMaxSize(), loop = false, controls = false, onEnded = { next() })
        else AsyncImage(url, story.caption.ifBlank { "Story by ${story.displayName}" }, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
        // Tap zones: left third = back, rest = next
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxHeight().clickable(onClickLabel = "Previous story") { prev() })
            Box(Modifier.weight(2f).fillMaxHeight().clickable(onClickLabel = "Next story") { next() })
        }
        Column(Modifier.statusBarsPadding().padding(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                group.stories.forEachIndexed { i, _ ->
                    LinearProgressIndicator(
                        progress = { if (i < s) 1f else if (i == s) (if (isVideo) 0.5f else progress) else 0f },
                        modifier = Modifier.weight(1f).height(3.dp).clip(RoundedCornerShape(2.dp)), color = Color.White, trackColor = Color.White.copy(alpha = 0.35f),
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(story.displayName, story.avatarPath?.let(vm.community::mediaUrl), 36.dp)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(story.displayName, color = Color.White, fontWeight = FontWeight.Bold)
                    Text(timeAgo(story.createdAt) + if (story.visibility == "followers") " · Followers" else "", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                }
                if (mine) IconButton(onClick = { paused = true; confirmDelete = true }) { Icon(Icons.Rounded.Delete, "Delete story", tint = Color.White) }
                IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Close", tint = Color.White) }
            }
        }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().imePadding().padding(12.dp)) {
            if (story.caption.isNotBlank()) Text(story.caption, color = Color.White, fontSize = 15.sp, modifier = Modifier.padding(bottom = 10.dp).clip(RoundedCornerShape(10.dp)).background(Color(0x66000000)).padding(8.dp))
            if (mine) {
                Row(
                    Modifier.clip(RoundedCornerShape(50)).background(Color(0x66000000)).clickable(role = Role.Button) {
                        paused = true
                        scope.launch { viewers = runCatching { vm.community.storyViewers(story.id) }.getOrElse { vm.say(it.message); emptyList() } }
                    }.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) { Icon(Icons.Rounded.Visibility, null, tint = Color.White); Text("  Seen by ${story.viewCount ?: 0}", color = Color.White) }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Reaction.entries.forEach { r ->
                        Text(r.emoji, fontSize = 26.sp, modifier = Modifier.clip(CircleShape).background(if (reacted == r) Color.White.copy(alpha = 0.3f) else Color.Transparent)
                            .clickable(onClickLabel = "React ${r.label}") { reacted = r; scope.launch { runCatching { vm.community.viewStory(story.id, r) }.onFailure { vm.say(it.message) } } }.padding(6.dp))
                    }
                }
                Spacer(Modifier.height(6.dp))
                Box(Modifier.clip(RoundedCornerShape(24.dp)).background(Color.White)) {
                    SendRow(reply, { reply = it.take(300); paused = it.isNotEmpty() }, "Reply to ${story.displayName}…", reply.isNotBlank()) {
                        val t = reply
                        scope.launch {
                            runCatching { vm.community.replyStory(story.id, t) }.onSuccess { reply = ""; paused = false; vm.say("Reply sent.") }.onFailure { vm.say(it.message) }
                        }
                    }
                }
            }
        }
    }
    viewers?.let { list ->
        AlertDialog(
            onDismissRequest = { viewers = null; paused = false },
            title = { Text("Viewers") },
            text = {
                if (list.isEmpty()) Text("No views yet.")
                else LazyColumn {
                    items(list) { v ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Avatar(v.displayName, null, 32.dp)
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) { Text(v.displayName, fontWeight = FontWeight.SemiBold); Text("@${v.username} · ${timeAgo(v.viewedAt)}", fontSize = 12.sp, color = Light.Muted) }
                            v.reaction?.let { Text(it.emoji, fontSize = 20.sp) }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { viewers = null; paused = false }) { Text("Close") } },
        )
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false; paused = false },
        title = { Text("Delete this story?") },
        confirmButton = {
            TextButton(onClick = {
                confirmDelete = false
                scope.launch { runCatching { vm.community.deleteStory(story) }.onSuccess { vm.refreshStories(); vm.say("Story deleted."); onClose() }.onFailure { vm.say(it.message); paused = false } }
            }) { Text("Delete", color = Bright.Red) }
        },
        dismissButton = { TextButton(onClick = { confirmDelete = false; paused = false }) { Text("Cancel") } },
    )
}
