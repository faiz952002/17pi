package com.seventeenpi.feature.community

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.ThumbUpOffAlt
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import com.seventeenpi.ui.i18n.Text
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
import androidx.compose.ui.draw.shadow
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
import androidx.compose.ui.window.Popup
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import coil.decode.VideoFrameDecoder
import coil.request.ImageRequest
import coil.request.videoFrameMillis
import com.seventeenpi.core.community.OfficialReel
import com.seventeenpi.core.community.Post
import com.seventeenpi.core.community.Reaction
import com.seventeenpi.core.community.Topic
import com.seventeenpi.core.community.Visibility
import com.seventeenpi.ui.components.Bright
import java.time.Duration
import java.time.Instant

/** Light theme for the community (white, Google-style colours). */
object Light {
    val Page = Color(0xFFF7F8FC)
    val Card = Color.White
    val Ink = Color(0xFF111827)
    val Muted = Color(0xFF6B7280)
    val Line = Color(0xFFE5E7EB)
    val Chip = Color(0xFFF1F3F8)
    val Navy = Color(0xFF0B2A6F)
    val Rainbow = listOf(Color(0xFF7C3AED), Color(0xFFEC4899), Color(0xFFF97316), Color(0xFFFBBC04), Color(0xFF34A853), Color(0xFF1A73E8), Color(0xFF7C3AED))
    val Fab = Brush.linearGradient(listOf(Color(0xFFEC4899), Color(0xFF7C3AED)))
}

/** White page with soft colourful corners (decorative only). */
@Composable
fun LightBackground(content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().background(Light.Page)) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width; val h = size.height
            drawCircle(Brush.radialGradient(listOf(Color(0x551A73E8), Color.Transparent), center = Offset(w * 0.95f, 0f), radius = w * 0.6f), radius = w * 0.6f, center = Offset(w * 0.95f, 0f))
            drawCircle(Brush.radialGradient(listOf(Color(0x447C3AED), Color.Transparent), center = Offset(w * 1.05f, h * 0.18f), radius = w * 0.4f), radius = w * 0.4f, center = Offset(w * 1.05f, h * 0.18f))
            drawCircle(Brush.radialGradient(listOf(Color(0x33FBBC04), Color.Transparent), center = Offset(0f, h * 0.35f), radius = w * 0.35f), radius = w * 0.35f, center = Offset(0f, h * 0.35f))
            drawCircle(Brush.radialGradient(listOf(Color(0x2234A853), Color.Transparent), center = Offset(0f, h * 0.85f), radius = w * 0.4f), radius = w * 0.4f, center = Offset(0f, h * 0.85f))
        }
        content()
    }
}

@Composable
fun LightCard(modifier: Modifier = Modifier, padding: PaddingValues = PaddingValues(14.dp), onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier.shadow(4.dp, shape, ambientColor = Color(0x22000000), spotColor = Color(0x22000000)).clip(shape).background(Light.Card)
            .let { if (onClick != null) it.clickable(role = Role.Button, onClick = onClick) else it }.padding(padding),
    ) { content() }
}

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

/** Profile photo (or the first letter) inside an optional story ring: rainbow = new story, grey = seen. */
@Composable
fun Avatar(name: String, url: String?, size: Dp = 44.dp, ring: Boolean? = null) {
    val colors = listOf(Bright.Blue, Bright.Green, Bright.Purple, Bright.Orange, Color(0xFF0E7490), Color(0xFFC2185B))
    val c = colors[(name.hashCode() and 0x7fffffff) % colors.size]
    val inner = if (ring != null) size - 8.dp else size
    Box(
        Modifier.size(size).clip(CircleShape).then(
            when (ring) {
                true -> Modifier.background(Brush.sweepGradient(Light.Rainbow))
                false -> Modifier.background(Color(0xFFD1D5DB))
                null -> Modifier
            },
        ),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(if (ring != null) inner + 4.dp else inner).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
            Box(Modifier.size(inner).clip(CircleShape).background(c), contentAlignment = Alignment.Center) {
                Text(name.trim().take(1).uppercase().ifBlank { "?" }, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (inner.value * 0.42f).sp)
                if (url != null) AsyncImage(url, "$name's photo", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
    }
}

@Composable
fun NameWithBadge(name: String, verified: Boolean, size: Int = 16) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(name, color = Light.Ink, fontWeight = FontWeight.Bold, fontSize = size.sp, maxLines = 1)
        if (verified) { Spacer(Modifier.width(4.dp)); Icon(Icons.Rounded.Verified, "Verified", tint = Bright.Blue, modifier = Modifier.size((size + 2).dp)) }
    }
}

/** Text with #hashtags and @mentions highlighted. */
@Composable
fun PostText(body: String, size: Int = 15) {
    val s = buildAnnotatedString {
        Regex("([#@][A-Za-z0-9_]+)|([^#@]+|[#@])").findAll(body).forEach { m ->
            if (m.groupValues[1].isNotEmpty()) withStyle(SpanStyle(color = Bright.Blue, fontWeight = FontWeight.SemiBold)) { append(m.value) } else append(m.value)
        }
    }
    Text(s, color = Light.Ink, fontSize = size.sp, lineHeight = (size + 6).sp)
}

@Composable
fun VideoPlayer(url: String, modifier: Modifier = Modifier, autoplay: Boolean = true, loop: Boolean = true, controls: Boolean = true, onEnded: (() -> Unit)? = null) {
    val ctx = LocalContext.current
    val player = remember(url) {
        ExoPlayer.Builder(ctx).build().apply {
            setMediaItem(MediaItem.fromUri(url))
            repeatMode = if (loop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
            playWhenReady = autoplay
            prepare()
        }
    }
    DisposableEffect(player) {
        val l = object : Player.Listener { override fun onPlaybackStateChanged(state: Int) { if (state == Player.STATE_ENDED) onEnded?.invoke() } }
        player.addListener(l)
        onDispose { player.removeListener(l); player.release() }
    }
    AndroidView({ PlayerView(it).apply { this.player = player; useController = controls } }, modifier, update = { it.player = player })
}

@Composable
fun VideoThumb(url: String, description: String, modifier: Modifier, onPlay: () -> Unit) {
    val ctx = LocalContext.current
    Box(modifier.background(Color.Black).clickable(onClickLabel = "Play video", onClick = onPlay), contentAlignment = Alignment.Center) {
        AsyncImage(ImageRequest.Builder(ctx).data(url).decoderFactory(VideoFrameDecoder.Factory()).videoFrameMillis(1000).crossfade(true).build(), description, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        Icon(Icons.Rounded.PlayCircle, "Play video", tint = Color.White, modifier = Modifier.size(64.dp))
    }
}

/** Photo gallery (swipe) or video for a post. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PostMedia(p: Post, mediaUrl: (String) -> String) {
    var play by remember { mutableStateOf(false) }
    if (p.media.isEmpty()) return
    val first = p.media[0]
    if (first.isVideo) {
        val url = mediaUrl(first.path)
        if (play) VideoPlayer(url, Modifier.fillMaxWidth().aspectRatio(4f / 5f).background(Color.Black))
        else VideoThumb(url, "Video by ${p.displayName}", Modifier.fillMaxWidth().aspectRatio(4f / 5f)) { play = true }
        return
    }
    val pager = rememberPagerState { p.media.size }
    Box {
        HorizontalPager(pager, Modifier.fillMaxWidth().aspectRatio(1f)) { i ->
            AsyncImage(mediaUrl(p.media[i].path), "Photo ${i + 1} of ${p.media.size} by ${p.displayName}", Modifier.fillMaxSize().background(Light.Chip), contentScale = ContentScale.Crop)
        }
        if (p.media.size > 1) {
            Text("${pager.currentPage + 1}/${p.media.size}", color = Color.White, fontSize = 12.sp,
                modifier = Modifier.align(Alignment.TopEnd).padding(10.dp).clip(RoundedCornerShape(50)).background(Color(0x99000000)).padding(horizontal = 8.dp, vertical = 3.dp))
            Row(Modifier.align(Alignment.BottomCenter).padding(8.dp), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(p.media.size) { Box(Modifier.size(7.dp).clip(CircleShape).background(if (it == pager.currentPage) Color.White else Color(0x88FFFFFF))) }
            }
        }
    }
}

data class PostActions(
    val react: (Post, Reaction?) -> Unit, val comments: (Post) -> Unit, val save: (Post) -> Unit, val shared: (Post) -> Unit,
    val follow: (Post) -> Unit, val openProfile: (String) -> Unit,
    val report: (Post, String, String) -> Unit, val block: (Post) -> Unit, val delete: (Post) -> Unit, val setHidden: (Post, Boolean) -> Unit,
)

val REPORT_REASONS = listOf(
    "adult" to "Adult or sexual content", "child_safety" to "Child safety", "violence" to "Violence", "hate" to "Hate speech",
    "harassment" to "Harassment or bullying", "spam" to "Spam or scam", "false_info" to "False information", "other" to "Something else",
)

fun visibilityIcon(v: Visibility): ImageVector = when (v) { Visibility.PUBLIC -> Icons.Rounded.Public; Visibility.FOLLOWERS -> Icons.Rounded.Group; Visibility.PRIVATE -> Icons.Rounded.Lock }

fun sharePost(ctx: Context, p: Post, mediaUrl: (String) -> String) {
    val text = buildString {
        append(p.displayName).append(" on 17π:\n").append(p.body.take(500))
        p.media.firstOrNull()?.let { append("\n").append(mediaUrl(it.path)) }
    }
    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Share post"))
}

fun shareReel(ctx: Context, r: OfficialReel) {
    ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "${r.caption}\n17π\n${r.url}"), "Share"))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PostCard(p: Post, mediaUrl: (String) -> String, meId: String?, isAdmin: Boolean, actions: PostActions) {
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var picker by remember { mutableStateOf(false) }
    val mine = p.author == meId
    LightCard(Modifier.fillMaxWidth(), padding = PaddingValues(0.dp)) {
        Row(Modifier.padding(start = 14.dp, end = 2.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clip(CircleShape).clickable(onClickLabel = "Open profile") { actions.openProfile(p.author) }) { Avatar(p.displayName, p.avatarPath?.let(mediaUrl), 48.dp, ring = false) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f).clickable(onClickLabel = "Open profile") { actions.openProfile(p.author) }) {
                NameWithBadge(p.displayName, p.verified)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(timeAgo(p.createdAt) + " · ", color = Light.Muted, fontSize = 13.sp)
                    Icon(visibilityIcon(p.visibility), p.visibility.label, tint = Light.Muted, modifier = Modifier.size(14.dp))
                    p.location?.let { Text("  ", fontSize = 13.sp); Icon(Icons.Rounded.Place, null, tint = Light.Muted, modifier = Modifier.size(14.dp)); Text(it, color = Light.Muted, fontSize = 13.sp, maxLines = 1) }
                }
            }
            if (!mine && !p.followingAuthor) Text("Follow", color = Bright.Blue, fontWeight = FontWeight.Bold, fontSize = 14.sp,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(Color(0xFFE8F0FE)).clickable(role = Role.Button) { actions.follow(p) }.padding(horizontal = 14.dp, vertical = 7.dp))
            Box {
                IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More options", tint = Light.Ink) }
                DropdownMenu(menu, { menu = false }) {
                    if (p.body.isNotBlank()) DropdownMenuItem({ Text("Copy text") }, {
                        menu = false
                        (ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("17π post", p.body))
                    })
                    if (!mine && p.followingAuthor) DropdownMenuItem({ Text("Unfollow @${p.username}") }, { menu = false; actions.follow(p) })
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
        if (p.body.isNotBlank()) Box(Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) { PostText(p.body, 16) } else Spacer(Modifier.height(8.dp))
        PostMedia(p, mediaUrl)
        // Counts row (real numbers from the server)
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                if (p.topReactions.isNotEmpty()) {
                    Box(Modifier.width((18 + 14 * (p.topReactions.size - 1)).dp)) {
                        p.topReactions.forEachIndexed { i, r -> Text(r.emoji, fontSize = 16.sp, modifier = Modifier.offset(x = (14 * i).dp)) }
                    }
                    Spacer(Modifier.width(6.dp))
                }
                Text(compact(p.reactionCount), color = Light.Ink, fontSize = 14.sp)
            }
            Icon(Icons.Rounded.ChatBubbleOutline, null, tint = Light.Ink, modifier = Modifier.size(18.dp)); Text(" ${compact(p.commentCount)}", color = Light.Ink, fontSize = 14.sp)
            Spacer(Modifier.width(18.dp))
            Icon(Icons.Rounded.Share, null, tint = Light.Ink, modifier = Modifier.size(18.dp)); Text(" ${compact(p.shareCount)}", color = Light.Ink, fontSize = 14.sp)
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(Light.Line))
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            val r = p.myReaction
            Box(Modifier.weight(1f)) {
                Pill(
                    if (r == null) Icons.Rounded.ThumbUpOffAlt else null, r?.emoji, r?.label ?: "Like", if (r != null) Bright.Blue else Light.Ink,
                    onClick = { actions.react(p, if (r == null) Reaction.LIKE else r) }, onLongClick = { picker = true },
                )
                if (picker) Popup(alignment = Alignment.TopStart, offset = androidx.compose.ui.unit.IntOffset(0, -150), onDismissRequest = { picker = false }) {
                    Row(Modifier.shadow(8.dp, RoundedCornerShape(50)).clip(RoundedCornerShape(50)).background(Color.White).padding(horizontal = 8.dp, vertical = 6.dp)) {
                        Reaction.entries.forEach { x ->
                            Text(x.emoji, fontSize = 28.sp, modifier = Modifier.clip(CircleShape).clickable(onClickLabel = x.label) { picker = false; actions.react(p, x) }.padding(6.dp))
                        }
                    }
                }
            }
            Box(Modifier.weight(1f)) { Pill(Icons.Rounded.ChatBubbleOutline, null, "Comment", Light.Ink, onClick = { actions.comments(p) }) }
            Box(Modifier.weight(1f)) { Pill(Icons.Rounded.Share, null, "Share", Light.Ink, onClick = { sharePost(ctx, p, mediaUrl); actions.shared(p) }) }
            Box(Modifier.weight(1f)) { Pill(if (p.savedByMe) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, null, if (p.savedByMe) "Saved" else "Save", if (p.savedByMe) Bright.Blue else Light.Ink, onClick = { actions.save(p) }) }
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

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Pill(icon: ImageVector?, emoji: String?, label: String, tint: Color, onClick: () -> Unit, onLongClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).border(1.dp, Light.Line, RoundedCornerShape(50))
            .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick, onLongClickLabel = if (onLongClick != null) "Choose a reaction" else null)
            .padding(vertical = 9.dp),
        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
    ) {
        if (emoji != null) Text(emoji, fontSize = 15.sp) else if (icon != null) Icon(icon, null, tint = tint, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(3.dp))
        Text(label, color = tint, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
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
                Text("For danger to someone's life, contact local emergency services.", fontSize = 12.sp, color = Light.Muted)
            }
        },
        confirmButton = { TextButton(onClick = { val r = reason; if (r == null) error = "Choose a reason first." else onSend(r, details) }) { Text("Send report") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun SendRow(value: String, onChange: (String) -> Unit, placeholder: String, enabled: Boolean, onSend: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(value, onChange, Modifier.weight(1f), placeholder = { Text(placeholder) }, maxLines = 4, shape = RoundedCornerShape(24.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Light.Ink, unfocusedTextColor = Light.Ink, focusedContainerColor = Color.White, unfocusedContainerColor = Color.White))
        IconButton(onClick = onSend, enabled = enabled) { Icon(Icons.AutoMirrored.Rounded.Send, "Send", tint = if (enabled) Bright.Blue else Color(0xFF9CA3AF)) }
    }
}

@Composable
fun LightField(v: String, on: (String) -> Unit, label: String, modifier: Modifier = Modifier.fillMaxWidth(), minLines: Int = 1, singleLine: Boolean = false) {
    OutlinedTextField(v, on, modifier, label = { Text(label) }, minLines = minLines, singleLine = singleLine, shape = RoundedCornerShape(16.dp),
        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Light.Ink, unfocusedTextColor = Light.Ink, focusedContainerColor = Color.White, unfocusedContainerColor = Color.White))
}

fun topicLabel(t: Topic) = t.label
