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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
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

/** A person's profile: cover, photo, counts, follow, posts / media / saved (saved only for yourself). */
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
            .onSuccess { l -> posts.clear(); posts.addAll(if (tab == 1) l.filter { it.media.isNotEmpty() } else l) }
            .onFailure { error = it.message }
        loading = false
    }
    LightBackground {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Column {
                    LightTopBar(card?.displayName ?: "Profile", nav.back) {
                        if (isMe && ui.me?.isAdmin == true) IconButton(onClick = nav.admin) { Icon(Icons.Rounded.AdminPanelSettings, "Admin dashboard", tint = Light.Ink) }
                        if (card != null) Box {
                            IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More options", tint = Light.Ink) }
                            DropdownMenu(menu, { menu = false }) {
                                if (isMe) {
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
                    ProfileHeader(card, vm, isMe, nav) { follow ->
                        val c = card ?: return@ProfileHeader
                        card = c.copy(followedByMe = follow, followers = c.followers + if (follow) 1 else -1)
                        vm.setFollowing(c.id, follow, c.username)
                    }
                }
            }
            if (ui.me == null) item { Text("Join the community on the Home tab first.", color = Light.Muted, modifier = Modifier.padding(16.dp)) }
            else item {
                Row(Modifier.padding(horizontal = 14.dp).fillMaxWidth().clip(RoundedCornerShape(50)).background(Color.White).padding(4.dp)) {
                    (if (isMe) listOf("Posts", "Media", "Saved") else listOf("Posts", "Media")).forEachIndexed { i, l ->
                        Text(l, color = if (tab == i) Color.White else Light.Ink, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f).clip(RoundedCornerShape(50)).background(if (tab == i) Bright.Blue else Color.Transparent).clickable(role = Role.Tab) { tab = i }.padding(vertical = 9.dp))
                    }
                }
            }
            if (isMe && tab == 2) item { Text("Only you can see your saved posts.", color = Light.Muted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 18.dp)) }
            if (loading) item { Spinner() }
            error?.let { item { Box(Modifier.padding(horizontal = 14.dp)) { InfoCard(it) } } }
            if (!loading && error == null && posts.isEmpty() && ui.me != null) item {
                Text(when (tab) { 2 -> "Nothing saved yet."; 1 -> "No photos or videos yet."; else -> if (isMe) "You haven't posted yet." else "No posts yet." }, color = Light.Muted, modifier = Modifier.padding(18.dp))
            }
            items(posts, key = { it.id }) { p ->
                Box(Modifier.padding(horizontal = 14.dp)) { PostCard(p, vm.community::mediaUrl, ui.me?.id, ui.me?.isAdmin == true, postActions(vm, nav)) }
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

@Composable
private fun ProfileHeader(card: ProfileCard?, vm: CommunityViewModel, isMe: Boolean, nav: CommunityNav, onFollow: (Boolean) -> Unit) {
    if (card == null) { Spinner(); return }
    Box(Modifier.fillMaxWidth().padding(horizontal = 14.dp)) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Color.White)) {
            Box(Modifier.fillMaxWidth().height(130.dp).background(Brush.linearGradient(listOf(Color(0xFF1A73E8), Color(0xFF7C3AED), Color(0xFFEC4899))))) {
                card.coverPath?.let { AsyncImage(vm.community.mediaUrl(it), "Cover photo", Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
            }
            Column(Modifier.fillMaxWidth().padding(14.dp).padding(top = 34.dp)) {
                NameWithBadge(card.displayName, card.verified, 21)
                Text("@${card.username}" + (if (card.isAdmin) " · admin" else "") + (if (card.suspended) " · suspended" else ""), color = Light.Muted)
                if (card.bio.isNotBlank()) Text(card.bio, color = Light.Ink, fontSize = 15.sp, modifier = Modifier.padding(top = 6.dp))
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth()) {
                    Count(card.postCount, "Posts", Modifier.weight(1f)); Count(card.followers, "Followers", Modifier.weight(1f)); Count(card.following, "Following", Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                if (isMe) PillButton("Edit profile", Bright.Blue, onClick = nav.editProfile)
                else if (card.followedByMe) Text(
                    "Following ✓", color = Light.Ink, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).border(1.dp, Light.Line, RoundedCornerShape(50)).clickable(role = Role.Button, onClickLabel = "Unfollow") { onFollow(false) }.padding(12.dp),
                ) else PillButton("Follow", Bright.Blue) { onFollow(true) }
            }
        }
        Box(Modifier.align(Alignment.TopStart).padding(start = 14.dp).offset(y = 84.dp).clip(CircleShape).background(Color.White).padding(4.dp)) {
            Avatar(card.displayName, card.avatarPath?.let(vm.community::mediaUrl), 84.dp)
        }
    }
}

@Composable
private fun Count(n: Int, label: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(compact(n), color = Light.Ink, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp)
        Text(label, color = Light.Muted, fontSize = 13.sp)
    }
}

/** Edit name, bio, profile photo and cover photo (new photos are AI-checked like any upload). */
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
    val coverPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { pick(it) { p -> cover = p } }
    val host = remember { SnackbarHostState() }
    Messages(ui, vm, host)
    LightBackground {
        Column(Modifier.fillMaxSize().imePadding()) {
            LightTopBar("Edit profile", onBack)
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    LightCard(Modifier.fillMaxWidth()) {
                        Text("Cover photo", color = Light.Ink, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Box(
                            Modifier.fillMaxWidth().aspectRatio(2.6f).clip(RoundedCornerShape(16.dp)).background(Brush.linearGradient(listOf(Color(0xFF1A73E8), Color(0xFF7C3AED))))
                                .clickable(role = Role.Button, onClickLabel = "Change cover photo") { coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            contentAlignment = Alignment.Center,
                        ) {
                            val src: Any? = cover?.uri ?: me.coverPath?.let(vm.community::mediaUrl)
                            if (src != null) AsyncImage(src, "Cover photo", Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            Icon(Icons.Rounded.CameraAlt, null, tint = Color.White, modifier = Modifier.size(34.dp))
                        }
                        cover?.let { CheckLine(it, vm) }
                        Spacer(Modifier.height(12.dp))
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
