package com.seventeenpi.feature.community

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import com.seventeenpi.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.seventeenpi.core.community.AdminReport
import com.seventeenpi.core.community.MediaCheck
import com.seventeenpi.core.community.Notification
import com.seventeenpi.core.community.Post
import com.seventeenpi.core.community.ProfileCard
import com.seventeenpi.ui.components.Bright
import com.seventeenpi.ui.components.PillButton
import kotlinx.coroutines.launch
import org.json.JSONObject

val Gold = Color(0xFFE2A915)
private val GoldSoft = Color(0xFFFFF7E0)

/** 17π wordmark: navy "17" with a gold "π". */
@Composable
fun Wordmark(size: Int = 34) {
    Text(
        androidx.compose.ui.text.buildAnnotatedString {
            withStyle(androidx.compose.ui.text.SpanStyle(color = Color(0xFF0F172A))) { append("17") }
            withStyle(androidx.compose.ui.text.SpanStyle(color = Gold)) { append("π") }
        },
        fontSize = size.sp, fontWeight = FontWeight.Black, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
    )
}

/** A person's profile: photo, name, bio, counts, follow / edit, and a grid of posts, reels and (for yourself) saved posts. */
@Composable
fun UserProfileScreen(ui: CommunityUi, vm: CommunityViewModel, userId: String, nav: CommunityNav) {
    val scope = rememberCoroutineScope()
    val isMe = userId == ui.me?.id
    var card by remember { mutableStateOf<ProfileCard?>(null) }
    var tab by rememberSaveable { mutableStateOf(0) }
    val posts = remember { mutableStateListOf<Post>() }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var menu by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val host = remember { SnackbarHostState() }
    Messages(ui, vm, host)
    LaunchedEffect(userId, ui.me) {
        if (ui.me == null) return@LaunchedEffect
        runCatching { vm.community.profileCard(userId) }.onSuccess { card = it }.onFailure { error = it.message }
    }
    LaunchedEffect(userId, tab, ui.me) {
        if (ui.me == null) return@LaunchedEffect
        loading = true; error = null
        runCatching { if (tab == 2) vm.community.feed(savedOnly = true, limit = 60) else vm.community.feed(authorId = userId, limit = 60) }
            .onSuccess { l -> posts.clear(); posts.addAll(if (tab == 1) l.filter { it.isReel || it.media.firstOrNull()?.isVideo == true } else l) }
            .onFailure { error = it.message }
        loading = false
    }
    Box(Modifier.fillMaxSize().background(Color(0xFFFCFCFD))) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item {
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f).clickable(onClickLabel = "Back", onClick = nav.back)) { Wordmark() }
                    IconButton(onClick = nav.search) { Icon(Icons.Rounded.Search, "Search", tint = Light.Ink, modifier = Modifier.size(28.dp)) }
                    Box {
                        IconButton(onClick = nav.notifications) { Icon(Icons.Rounded.NotificationsNone, if (ui.unread > 0) "Notifications, ${ui.unread} new" else "Notifications", tint = Light.Ink, modifier = Modifier.size(28.dp)) }
                        if (ui.unread > 0) Box(Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 8.dp).size(10.dp).clip(CircleShape).background(Bright.Red))
                    }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.Menu, "Menu", tint = Light.Ink, modifier = Modifier.size(28.dp)) }
                        DropdownMenu(menu, { menu = false }) {
                            DropdownMenuItem({ Text("Back") }, { menu = false; nav.back() })
                            if (isMe) {
                                if (ui.me?.isAdmin == true) DropdownMenuItem({ Text("Admin dashboard") }, { menu = false; nav.admin() })
                                DropdownMenuItem({ Text("Community rules") }, { menu = false; nav.rules() })
                                DropdownMenuItem({ Text("Sign out") }, { menu = false; vm.signOut(); nav.back() })
                                DropdownMenuItem({ Text("Delete my community account", color = Bright.Red) }, { menu = false; confirmDelete = true })
                            } else card?.let { c ->
                                DropdownMenuItem({ Text("Block @${c.username}") }, { menu = false; vm.block(c.id, c.username); nav.back() })
                                if (ui.me?.isAdmin == true) {
                                    DropdownMenuItem({ Text(if (c.suspended) "Unsuspend (admin)" else "Suspend (admin)") }, {
                                        menu = false
                                        scope.launch { runCatching { vm.community.adminSetUser(c.id, suspended = !c.suspended) }.onSuccess { card = c.copy(suspended = !c.suspended) }.onFailure { vm.say(it.message) } }
                                    })
                                    DropdownMenuItem({ Text(if (c.verified) "Remove verified badge (admin)" else "Give verified badge (admin)") }, {
                                        menu = false
                                        scope.launch { runCatching { vm.community.adminSetUser(c.id, verified = !c.verified) }.onSuccess { card = c.copy(verified = !c.verified) }.onFailure { vm.say(it.message) } }
                                    })
                                }
                            }
                        }
                    }
                }
            }
            if (ui.me == null) { item { Text("Join the community on the Home tab first.", color = Light.Muted) }; return@LazyColumn }
            val c = card
            if (c == null) { item { if (error != null) InfoCard(error ?: "") else Spinner() }; return@LazyColumn }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(124.dp).clip(CircleShape).background(Brush.linearGradient(listOf(Color(0xFFF6C744), Gold, Color(0xFFF6C744)))).padding(4.dp).clip(CircleShape).background(Color.White).padding(3.dp)) {
                        Avatar(c.displayName, c.avatarPath?.let(vm.community::mediaUrl), 110.dp)
                    }
                    Spacer(Modifier.width(18.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(c.displayName, color = Light.Ink, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, maxLines = 2, modifier = Modifier.weight(1f, fill = false))
                            if (c.verified) { Spacer(Modifier.width(6.dp)); Icon(Icons.Rounded.Verified, "Verified", tint = Gold, modifier = Modifier.size(24.dp)) }
                        }
                        Text("@${c.username}" + (if (c.isAdmin) " · admin" else "") + (if (c.suspended) " · suspended" else ""), color = Light.Muted, fontSize = 17.sp)
                        if (c.bio.isNotBlank()) Row(Modifier.padding(top = 10.dp).height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
                            Box(Modifier.width(3.dp).fillMaxHeight().clip(RoundedCornerShape(2.dp)).background(Gold))
                            Spacer(Modifier.width(10.dp))
                            Text(c.bio, color = Color(0xFF374151), fontSize = 15.sp, lineHeight = 21.sp)
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth().shadow(3.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp)).background(Color.White).padding(vertical = 14.dp).height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
                    Count(c.postCount, "Posts", Modifier.weight(1f))
                    Box(Modifier.width(1.dp).fillMaxHeight().background(Light.Line))
                    Count(c.followers, "Followers", Modifier.weight(1f))
                    Box(Modifier.width(1.dp).fillMaxHeight().background(Light.Line))
                    Count(c.following, "Following", Modifier.weight(1f))
                }
            }
            item {
                val (label, icon, filled) = when {
                    isMe -> Triple("Edit Profile", Icons.Rounded.Edit, false)
                    c.followedByMe -> Triple("Following", Icons.Rounded.Check, false)
                    else -> Triple("Follow", Icons.Rounded.PersonAdd, true)
                }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).then(if (filled) Modifier.background(Gold) else Modifier.border(1.5.dp, Gold, RoundedCornerShape(50)))
                        .clickable(role = Role.Button, onClickLabel = if (!isMe && c.followedByMe) "Unfollow" else null) {
                            when {
                                isMe -> nav.editProfile()
                                else -> { val f = !c.followedByMe; card = c.copy(followedByMe = f, followers = (c.followers + if (f) 1 else -1).coerceAtLeast(0)); vm.setFollowing(c.id, f, c.username) }
                            }
                        }.padding(vertical = 14.dp),
                    horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(icon, null, tint = if (filled) Color.White else Light.Ink)
                    Spacer(Modifier.width(10.dp))
                    Text(label, color = if (filled) Color.White else Light.Ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                }
            }
            if (!isMe) item { com.seventeenpi.feature.talk.ContactButtons(c, vm, nav) }
            item {
                Row(Modifier.fillMaxWidth().shadow(2.dp, RoundedCornerShape(22.dp)).clip(RoundedCornerShape(22.dp)).background(Color.White).height(androidx.compose.foundation.layout.IntrinsicSize.Min)) {
                    val tabs = listOf(Icons.Rounded.GridView to "Posts", Icons.Rounded.Slideshow to "Reels") + if (isMe) listOf(Icons.Rounded.BookmarkBorder to "Saved") else emptyList()
                    tabs.forEachIndexed { i, (ic, l) ->
                        if (i > 0) Box(Modifier.padding(vertical = 14.dp).width(1.dp).fillMaxHeight().background(Light.Line))
                        Column(Modifier.weight(1f).clickable(role = Role.Tab) { tab = i }.padding(top = 12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(ic, null, tint = Light.Ink, modifier = Modifier.size(24.dp)); Spacer(Modifier.width(8.dp))
                                Text(l, color = if (tab == i) Light.Ink else Color(0xFF4B5563), fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Medium, fontSize = 16.sp)
                            }
                            Spacer(Modifier.height(10.dp))
                            Box(Modifier.fillMaxWidth(0.75f).height(4.dp).clip(RoundedCornerShape(2.dp)).background(if (tab == i) Gold else Color.Transparent))
                        }
                    }
                }
            }
            if (isMe && tab == 2) item { Text("Only you can see your saved posts.", color = Light.Muted, fontSize = 12.sp) }
            if (loading) item { Spinner() }
            error?.let { item { InfoCard(it) } }
            if (!loading && error == null && posts.isEmpty()) item {
                Text(when (tab) { 2 -> "Nothing saved yet."; 1 -> "No reels yet."; else -> if (isMe) "You haven't posted yet." else "No posts yet." }, color = Light.Muted, modifier = Modifier.padding(8.dp))
            }
            if (!loading) items(posts.chunked(2), key = { row -> "r" + row.first().id }) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { p -> Box(Modifier.weight(1f)) { GridTile(p, vm) { vm.open(p); nav.comments(p.id) } } }
                    if (row.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
        SnackbarHost(host, Modifier.align(Alignment.BottomCenter).padding(12.dp))
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete your community account?") },
        text = { Text("Your profile, posts, stories, photos, videos, comments, reactions, follows and saved posts will be permanently deleted from the 17π servers. This cannot be undone. Your protection settings on this phone are not affected.") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; vm.deleteAccount(nav.back) }) { Text("Delete permanently", color = Bright.Red) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
    )
}

/** One square in the profile grid: first photo, a video frame, or the text of a text-only post. */
@Composable
private fun GridTile(p: Post, vm: CommunityViewModel, onClick: () -> Unit) {
    val first = p.media.firstOrNull()
    val shape = RoundedCornerShape(18.dp)
    Box(Modifier.fillMaxWidth().aspectRatio(0.9f).shadow(2.dp, shape).clip(shape).background(GoldSoft).clickable(onClickLabel = "Open post", onClick = onClick)) {
        when {
            first == null -> Text(p.body.take(140), color = Light.Ink, fontSize = 14.sp, lineHeight = 19.sp, modifier = Modifier.padding(14.dp))
            first.isVideo -> {
                val ctx = androidx.compose.ui.platform.LocalContext.current
                AsyncImage(
                    coil.request.ImageRequest.Builder(ctx).data(vm.community.mediaUrl(first.path)).decoderFactory(coil.decode.VideoFrameDecoder.Factory()).build(),
                    "Video by ${p.displayName}", Modifier.fillMaxSize().background(Color.Black), contentScale = ContentScale.Crop,
                )
                Icon(Icons.Rounded.PlayArrow, "Video", tint = Color.White, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(24.dp))
            }
            else -> {
                AsyncImage(vm.community.mediaUrl(first.path), "Photo by ${p.displayName}", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                if (p.media.size > 1) Icon(Icons.Rounded.Collections, "${p.media.size} photos", tint = Color.White, modifier = Modifier.align(Alignment.TopEnd).padding(8.dp).size(22.dp))
            }
        }
        if (p.hidden) Text("Hidden", color = Color.White, fontSize = 11.sp, modifier = Modifier.align(Alignment.BottomStart).padding(8.dp).clip(RoundedCornerShape(50)).background(Color(0xCCB45309)).padding(horizontal = 8.dp, vertical = 2.dp))
    }
}

@Composable
private fun Count(n: Int, label: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(compact(n), color = Light.Ink, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp)
        Text(label, color = Light.Muted, fontSize = 15.sp)
    }
}

/** Edit name, bio and profile photo (a new photo is AI-checked like any upload). */
@Composable
fun EditProfileScreen(ui: CommunityUi, vm: CommunityViewModel, onBack: () -> Unit) {
    val me = ui.me ?: run { LaunchedEffect(Unit) { onBack() }; return }
    val scope = rememberCoroutineScope()
    var name by rememberSaveable { mutableStateOf(me.displayName) }
    var bio by rememberSaveable { mutableStateOf(me.bio) }
    var avatar by remember { mutableStateOf<Picked?>(null) }
    var cover by remember { mutableStateOf<Picked?>(null) }
    var error by remember { mutableStateOf("") }
    fun pick(u: Uri?, set: (Picked) -> Unit) {
        if (u == null) return
        val p = Picked(u); set(p)
        scope.launch { p.check = runCatching { vm.check(u, false) }.getOrElse { MediaCheck.Refused(it.message ?: "The check failed.") } }
    }
    val avatarPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { pick(it) { p -> avatar = p } }
    val host = remember { SnackbarHostState() }
    Messages(ui, vm, host)
    LightBackground {
        Column(Modifier.fillMaxSize().imePadding()) {
            LightTopBar("Edit profile", onBack)
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    LightCard(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.clip(CircleShape).clickable(role = Role.Button, onClickLabel = "Change profile photo") { avatarPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                                val a = avatar
                                if (a != null) AsyncImage(a.uri, "Profile photo", Modifier.size(80.dp).clip(CircleShape), contentScale = ContentScale.Crop)
                                else Avatar(me.displayName, me.avatarPath?.let(vm.community::mediaUrl), 80.dp)
                                Icon(Icons.Rounded.CameraAlt, null, tint = Color.White, modifier = Modifier.align(Alignment.BottomEnd).clip(CircleShape).background(Bright.Blue).padding(5.dp).size(16.dp))
                            }
                            Spacer(Modifier.width(12.dp))
                            Column { Text("Profile photo", color = Light.Ink, fontWeight = FontWeight.Bold); avatar?.let { CheckLine(it, vm) } ?: Text("Tap the photo to change it", color = Light.Muted, fontSize = 12.sp) }
                        }
                    }
                }
                item {
                    LightCard(Modifier.fillMaxWidth()) {
                        LightField(name, { name = it.take(40); error = "" }, "Name")
                        Spacer(Modifier.height(8.dp))
                        LightField(bio, { bio = it.take(160) }, "Bio (optional)", minLines = 2)
                        Text("${bio.length}/160", color = Light.Muted, fontSize = 12.sp)
                    }
                }
            }
            Column(Modifier.fillMaxWidth().background(Color.White).navigationBarsPadding().padding(12.dp)) {
                if (error.isNotEmpty()) Text(error, color = Bright.Red, fontSize = 13.sp)
                PillButton(if (ui.busy) "Saving…" else "Save", Bright.Blue) {
                    val all = listOfNotNull(avatar, cover)
                    error = when {
                        ui.busy -> "Please wait…"
                        name.isBlank() -> "Enter your name."
                        all.any { it.check == null } -> "Wait for the safety check to finish."
                        all.any { it.check is MediaCheck.Refused } -> "Choose another photo; the safety check refused one."
                        else -> ""
                    }
                    if (error.isEmpty()) vm.updateProfile(name, bio, avatar?.uri, cover?.uri, onBack)
                }
            }
        }
        SnackbarHost(host, Modifier.align(Alignment.BottomCenter).padding(12.dp))
    }
}

/** Notifications: follows, reactions, comments, replies, mentions, story reactions and replies, shares. */
@Composable
fun NotificationsScreen(ui: CommunityUi, vm: CommunityViewModel, nav: CommunityNav) {
    val scope = rememberCoroutineScope()
    val list = remember { mutableStateListOf<Notification>() }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    fun load() = scope.launch {
        loading = true; error = null
        runCatching { vm.community.notifications() }.onSuccess { list.clear(); list.addAll(it) }.onFailure { error = it.message }
        loading = false
    }
    LaunchedEffect(ui.me?.id) { if (ui.me != null) load() }
    fun markAll() = scope.launch {
        runCatching { vm.community.markAllRead() }.onSuccess { val l = list.map { it.copy(read = true) }; list.clear(); list.addAll(l); vm.refreshUnread() }.onFailure { vm.say(it.message) }
    }
    LightBackground {
        Column(Modifier.fillMaxSize()) {
            LightTopBar("Notifications", nav.back) { if (list.any { !it.read }) TextButton(onClick = { markAll() }) { Text("Mark all read") } }
            LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (loading && list.isEmpty()) item { Spinner() }
                error?.let { item { InfoCard(it) { load() } } }
                if (!loading && error == null && list.isEmpty()) item { Text("No notifications yet.", color = Light.Muted, modifier = Modifier.padding(8.dp)) }
                items(list, key = { it.id }) { n ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(if (n.read) Color.White else Color(0xFFE8F0FE))
                            .clickable(role = Role.Button) {
                                if (!n.read) markAll()
                                when {
                                    n.postId != null -> nav.comments(n.postId)
                                    else -> nav.user(n.actor)
                                }
                            }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(n.actorName.ifBlank { "?" }, n.actorAvatar?.let(vm.community::mediaUrl), 44.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(n.actorName.ifBlank { "Someone" } + " " + n.text, color = Light.Ink, fontSize = 14.sp, fontWeight = if (n.read) FontWeight.Normal else FontWeight.SemiBold)
                            Text(timeAgo(n.createdAt), color = Light.Muted, fontSize = 12.sp)
                        }
                        if (!n.read) Box(Modifier.size(10.dp).clip(CircleShape).background(Bright.Blue))
                    }
                }
            }
        }
    }
}

/** Admin dashboard: real counts, recent reports with hide/restore/delete, and member search to suspend or verify. */
@Composable
fun AdminScreen(ui: CommunityUi, vm: CommunityViewModel, nav: CommunityNav) {
    val scope = rememberCoroutineScope()
    var stats by remember { mutableStateOf<JSONObject?>(null) }
    val reports = remember { mutableStateListOf<AdminReport>() }
    val people = remember { mutableStateListOf<ProfileCard>() }
    var q by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(true) }
    fun load() = scope.launch {
        loading = true; error = null
        runCatching { stats = vm.community.adminStats(); val r = vm.community.adminReports(); reports.clear(); reports.addAll(r) }.onFailure { error = it.message }
        loading = false
    }
    LaunchedEffect(Unit) { if (ui.me?.isAdmin == true) load() }
    LightBackground {
        Column(Modifier.fillMaxSize()) {
            LightTopBar("Admin dashboard", nav.back)
            if (ui.me?.isAdmin != true) { Text("Only admins can open this page.", color = Light.Muted, modifier = Modifier.padding(16.dp)); return@Column }
            LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                error?.let { item { InfoCard(it) { load() } } }
                if (loading && stats == null) item { Spinner() }
                stats?.let { s ->
                    item {
                        LightCard(Modifier.fillMaxWidth()) {
                            Text("Community", color = Light.Ink, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            Spacer(Modifier.height(8.dp))
                            listOf(
                                "members" to "Members", "suspended" to "Suspended", "posts" to "Posts", "posts_7d" to "Posts (7 days)",
                                "hidden_posts" to "Hidden posts", "comments_7d" to "Comments (7 days)", "stories_live" to "Live stories", "open_reports" to "Reports (30 days)",
                            ).chunked(2).forEach { row ->
                                Row(Modifier.fillMaxWidth()) { row.forEach { (k, l) -> Count(s.optInt(k), l, Modifier.weight(1f)) } }
                                Spacer(Modifier.height(8.dp))
                            }
                        }
                    }
                }
                item { Text("Recent reports", color = Light.Ink, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.padding(top = 4.dp)) }
                if (!loading && reports.isEmpty() && error == null) item { Text("No reports.", color = Light.Muted) }
                item { com.seventeenpi.feature.talk.MessageReports(nav) }
                items(reports, key = { it.id }) { r ->
                    LightCard(Modifier.fillMaxWidth(), padding = PaddingValues(12.dp)) {
                        Text("${REPORT_REASONS.firstOrNull { it.first == r.reason }?.second ?: r.reason} · ${timeAgo(r.createdAt)}", color = Bright.Red, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("By @${r.reporter} about @${r.targetUsername ?: "?"}" + if (r.commentId != null) " (comment)" else " (post)", color = Light.Muted, fontSize = 12.sp)
                        if (r.details.isNotBlank()) Text("“${r.details}”", color = Light.Ink, fontSize = 13.sp)
                        r.targetText?.takeIf { it.isNotBlank() }?.let { Text(it.take(300), color = Light.Ink, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp).clip(RoundedCornerShape(10.dp)).background(Light.Chip).padding(8.dp)) }
                        if (r.targetHidden == true) Text("Currently hidden", color = Color(0xFFB45309), fontSize = 12.sp)
                        Row {
                            r.postId?.let { pid ->
                                TextButton(onClick = { nav.comments(pid) }) { Text("Open") }
                                TextButton(onClick = {
                                    scope.launch { runCatching { vm.community.setHidden(pid, r.targetHidden != true) }.onSuccess { vm.say("Done."); load() }.onFailure { vm.say(it.message) } }
                                }) { Text(if (r.targetHidden == true) "Restore" else "Hide") }
                                TextButton(onClick = {
                                    scope.launch { runCatching { vm.community.adminDeletePost(pid) }.onSuccess { vm.say("Post removed."); load(); vm.refresh() }.onFailure { vm.say(it.message) } }
                                }) { Text("Remove", color = Bright.Red) }
                            }
                            r.targetUser?.let { u -> TextButton(onClick = { nav.user(u) }) { Text("User") } }
                        }
                    }
                }
                item { Text("Members", color = Light.Ink, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.padding(top = 4.dp)) }
                item {
                    SendRow(q, { q = it.take(30) }, "Search username", true) {
                        scope.launch { runCatching { vm.community.findUsers(q) }.onSuccess { people.clear(); people.addAll(it) }.onFailure { vm.say(it.message) } }
                    }
                }
                items(people, key = { "u" + it.id }) { u ->
                    PersonRow(u, vm, trailing = {
                        Column(horizontalAlignment = Alignment.End) {
                            TextButton(onClick = {
                                scope.launch { runCatching { vm.community.adminSetUser(u.id, suspended = !u.suspended) }.onSuccess { val i = people.indexOf(u); if (i >= 0) people[i] = u.copy(suspended = !u.suspended) }.onFailure { vm.say(it.message) } }
                            }) { Text(if (u.suspended) "Unsuspend" else "Suspend", color = if (u.suspended) Bright.Green else Bright.Red, fontSize = 12.sp) }
                            TextButton(onClick = {
                                scope.launch { runCatching { vm.community.adminSetUser(u.id, verified = !u.verified) }.onSuccess { val i = people.indexOf(u); if (i >= 0) people[i] = u.copy(verified = !u.verified) }.onFailure { vm.say(it.message) } }
                            }) { Text(if (u.verified) "Unverify" else "Verify", fontSize = 12.sp) }
                        }
                    }) { nav.user(u.id) }
                }
            }
        }
    }
}
