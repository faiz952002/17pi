package com.seventeenpi.feature.community

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Mosque
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.decode.VideoFrameDecoder
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.seventeenpi.core.community.Post
import com.seventeenpi.core.community.Topic
import com.seventeenpi.ui.components.Bright
import com.seventeenpi.ui.components.WhiteCard
import java.time.Duration
import java.time.Instant

fun timeAgo(t: Instant): String {
    val d = Duration.between(t, Instant.now()).coerceAtLeast(Duration.ZERO)
    return when {
        d.toMinutes() < 1 -> "just now"
        d.toMinutes() < 60 -> "${d.toMinutes()}m ago"
        d.toHours() < 24 -> "${d.toHours()}h ago"
        d.toDays() < 7 -> "${d.toDays()}d ago"
        else -> java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy").withZone(java.time.ZoneId.systemDefault()).format(t)
    }
}

fun compact(n: Int): String = when {
    n >= 1_000_000 -> "%.1fM".format(n / 1_000_000f).replace(".0M", "M")
    n >= 1_000 -> "%.1fK".format(n / 1_000f).replace(".0K", "K")
    else -> n.toString()
}

fun topicStyle(t: Topic): Triple<ImageVector, Color, Color> = when (t) {
    Topic.ISLAMIC_WISDOM -> Triple(Icons.Rounded.Mosque, Color(0xFF0F766E), Color(0xFF1E3A8A))
    Topic.SELF_GROWTH -> Triple(Icons.Rounded.SelfImprovement, Color(0xFF16A34A), Color(0xFF14532D))
    Topic.LEARN_SKILLS -> Triple(Icons.Rounded.School, Color(0xFF7C3AED), Color(0xFF1D4ED8))
    Topic.PEACE_INSIDE -> Triple(Icons.Rounded.Spa, Color(0xFF065F46), Color(0xFF052E2B))
    Topic.GENERAL -> Triple(Icons.Rounded.Public, Color(0xFF1A73E8), Color(0xFF0B3D91))
}

/** Topic tile (drawn illustration, not a photo). */
@Composable
fun TopicTile(t: Topic, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val (icon, a, b) = topicStyle(t)
    Box(
        modifier.width(92.dp).height(128.dp).clip(RoundedCornerShape(18.dp))
            .background(Brush.verticalGradient(listOf(a, b)))
            .then(if (selected) Modifier.border(3.dp, Bright.Yellow, RoundedCornerShape(18.dp)) else Modifier)
            .clickable(role = Role.Button, onClick = onClick),
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(Color.White.copy(alpha = 0.12f), radius = size.width * 0.55f, center = Offset(size.width * 0.9f, size.height * 0.15f))
            drawCircle(Color.White.copy(alpha = 0.08f), radius = size.width * 0.4f, center = Offset(0f, size.height))
        }
        Icon(icon, null, tint = Color.White, modifier = Modifier.align(Alignment.Center).padding(bottom = 22.dp).size(42.dp))
        Text(t.label, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp, lineHeight = 15.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(8.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
fun Avatar(name: String, size: Dp = 44.dp) {
    val colors = listOf(Bright.Blue, Bright.Green, Bright.Purple, Bright.Orange, Color(0xFF0E7490), Color(0xFFC2185B))
    val c = colors[(name.hashCode() and 0x7fffffff) % colors.size]
    Box(Modifier.size(size).clip(CircleShape).background(c), contentAlignment = Alignment.Center) {
        Text(name.trim().take(1).uppercase().ifBlank { "?" }, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (size.value * 0.42f).sp)
    }
}

/** Text with #hashtags highlighted. */
@Composable
fun PostText(body: String) {
    val s = buildAnnotatedString {
        Regex("(#\\w+)|([^#]+|#)").findAll(body).forEach { m ->
            if (m.groupValues[1].isNotEmpty()) withStyle(SpanStyle(color = Bright.Blue, fontWeight = FontWeight.SemiBold)) { append(m.value) } else append(m.value)
        }
    }
    Text(s, color = Bright.Ink, fontSize = 15.sp, lineHeight = 21.sp)
}

@Composable
fun VideoPlayer(url: String, modifier: Modifier = Modifier, autoplay: Boolean = true, loop: Boolean = true) {
    val ctx = LocalContext.current
    val player = remember(url) {
        ExoPlayer.Builder(ctx).build().apply {
            setMediaItem(MediaItem.fromUri(url))
            repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            playWhenReady = autoplay
            prepare()
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    AndroidView({ PlayerView(it).apply { this.player = player; useController = true } }, modifier, update = { it.player = player })
}

@Composable
fun MediaView(p: Post, url: String, playInline: Boolean, onPlay: () -> Unit) {
    val ctx = LocalContext.current
    if (p.mediaType == "video") {
        if (playInline) VideoPlayer(url, Modifier.fillMaxWidth().aspectRatio(9f / 12f).background(Color.Black))
        else Box(Modifier.fillMaxWidth().aspectRatio(16f / 10f).background(Color.Black).clickable(onClick = onPlay), contentAlignment = Alignment.Center) {
            AsyncImage(
                ImageRequest.Builder(ctx).data(url).decoderFactory(VideoFrameDecoder.Factory()).videoFrameMillis(1000).crossfade(true).build(),
                "Video by ${p.displayName}", Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
            )
            Icon(Icons.Rounded.PlayCircle, "Play video", tint = Color.White, modifier = Modifier.size(64.dp))
        }
    } else {
        AsyncImage(
            ImageRequest.Builder(ctx).data(url).crossfade(true).build(),
            "Photo by ${p.displayName}", Modifier.fillMaxWidth().heightIn(min = 160.dp, max = 520.dp).background(Color(0xFFF3F4F6)),
            contentScale = ContentScale.FillWidth,
        )
    }
}

data class PostActions(
    val like: (Post) -> Unit, val comments: (Post) -> Unit, val save: (Post) -> Unit,
    val report: (Post, String, String) -> Unit, val block: (Post) -> Unit, val delete: (Post) -> Unit, val setHidden: (Post, Boolean) -> Unit,
)

val REPORT_REASONS = listOf(
    "adult" to "Adult or sexual content", "child_safety" to "Child safety", "violence" to "Violence", "hate" to "Hate speech",
    "harassment" to "Harassment or bullying", "spam" to "Spam or scam", "false_info" to "False information", "other" to "Something else",
)

@Composable
fun PostCard(p: Post, mediaUrl: (String) -> String, meId: String?, isAdmin: Boolean, actions: PostActions) {
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var play by remember { mutableStateOf(false) }
    val mine = p.author == meId
    WhiteCard(Modifier.fillMaxWidth(), padding = PaddingValues(0.dp)) {
        Row(Modifier.padding(start = 14.dp, end = 4.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Avatar(p.displayName)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(p.displayName, color = Bright.Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1)
                Text("@${p.username} · ${timeAgo(p.createdAt)} · ${p.topic.label}", color = Bright.InkMuted, fontSize = 12.sp, maxLines = 1)
            }
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreHoriz, "More options", tint = Bright.Ink) }
                DropdownMenu(menu, { menu = false }) {
                    if (!mine) DropdownMenuItem({ Text("Report post") }, { menu = false; reporting = true })
                    if (!mine) DropdownMenuItem({ Text("Block @${p.username}") }, { menu = false; actions.block(p) })
                    if (mine || isAdmin) DropdownMenuItem({ Text("Delete post") }, { menu = false; confirmDelete = true })
                    if (isAdmin) DropdownMenuItem({ Text(if (p.hidden) "Restore (admin)" else "Hide (admin)") }, { menu = false; actions.setHidden(p, !p.hidden) })
                }
            }
        }
        if (p.hidden) Row(Modifier.padding(horizontal = 14.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.VisibilityOff, null, tint = Color(0xFFB45309), modifier = Modifier.size(16.dp))
            Text(" Hidden after reports — only you" + (if (isAdmin) " and admins" else "") + " can see it.", color = Color(0xFFB45309), fontSize = 12.sp)
        }
        if (p.body.isNotBlank()) Box(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) { PostText(p.body) }
        else Spacer(Modifier.height(8.dp))
        p.mediaPath?.let { MediaView(p, mediaUrl(it), play) { play = true } }
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            ActionButton(if (p.likedByMe) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, compact(p.likeCount), if (p.likedByMe) Bright.Red else Bright.Ink, if (p.likedByMe) "Unlike" else "Like") { actions.like(p) }
            ActionButton(Icons.Rounded.ChatBubbleOutline, compact(p.commentCount), Bright.Ink, "Comments") { actions.comments(p) }
            ActionButton(Icons.Rounded.Share, "Share", Bright.Ink, "Share") {
                val text = buildString {
                    append(p.displayName).append(" on 17π:\n").append(p.body.take(500))
                    p.mediaPath?.let { append("\n").append(mediaUrl(it)) }
                }
                ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share post"))
            }
            Spacer(Modifier.weight(1f))
            ActionButton(if (p.savedByMe) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, "Save", if (p.savedByMe) Bright.Blue else Bright.Ink, if (p.savedByMe) "Remove from saved" else "Save") { actions.save(p) }
        }
    }
    if (reporting) ReportDialog(onDismiss = { reporting = false }) { r, d -> reporting = false; actions.report(p, r, d) }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete this post?") }, text = { Text("It will be removed for everyone. This cannot be undone.") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; actions.delete(p) }) { Text("Delete", color = Bright.Red) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
    )
}

@Composable
private fun ActionButton(icon: ImageVector, label: String, tint: Color, description: String, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).clickable(role = Role.Button, onClickLabel = description, onClick = onClick).padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, description, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(6.dp))
        Text(label, color = Bright.Ink, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun ReportDialog(onDismiss: () -> Unit, onSend: (String, String) -> Unit) {
    var reason by remember { mutableStateOf<String?>(null) }
    var details by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Report") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                REPORT_REASONS.forEach { (id, label) ->
                    Row(Modifier.fillMaxWidth().clickable(role = Role.RadioButton) { reason = id; error = "" }, verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = reason == id, onClick = { reason = id; error = "" }); Text(label)
                    }
                }
                OutlinedTextField(details, { details = it.take(500) }, Modifier.fillMaxWidth(), placeholder = { Text("More details (optional)") })
                if (error.isNotEmpty()) Text(error, color = Bright.Red, fontSize = 13.sp)
                Text("For danger to someone's life, contact local emergency services.", fontSize = 12.sp, color = Bright.InkMuted)
            }
        },
        confirmButton = { TextButton(onClick = { val r = reason; if (r == null) error = "Choose a reason first." else onSend(r, details) }) { Text("Send report") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun SendRow(value: String, onChange: (String) -> Unit, placeholder: String, enabled: Boolean, onSend: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(value, onChange, Modifier.weight(1f), placeholder = { Text(placeholder) }, maxLines = 4,
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(focusedTextColor = Bright.Ink, unfocusedTextColor = Bright.Ink, focusedContainerColor = Color.White, unfocusedContainerColor = Color.White))
        IconButton(onClick = onSend, enabled = enabled) { Icon(Icons.AutoMirrored.Rounded.Send, "Send", tint = if (enabled) Bright.Blue else Color(0xFF9CA3AF)) }
    }
}
