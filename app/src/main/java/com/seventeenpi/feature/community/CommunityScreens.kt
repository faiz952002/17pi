package com.seventeenpi.feature.community

import android.app.Activity
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.seventeenpi.core.community.Comment
import com.seventeenpi.core.community.MediaCheck
import com.seventeenpi.core.community.Post
import com.seventeenpi.core.community.Topic
import com.seventeenpi.ui.components.Bright
import com.seventeenpi.ui.components.BrightBackground
import com.seventeenpi.ui.components.PillButton
import com.seventeenpi.ui.components.SoftPill
import com.seventeenpi.ui.components.WhiteCard
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

data class CommunityNav(
    val create: () -> Unit, val comments: (Long) -> Unit, val search: () -> Unit, val profile: () -> Unit,
    val rules: () -> Unit, val protection: () -> Unit, val settings: () -> Unit, val bell: () -> Unit, val back: () -> Unit,
)

private fun actions(vm: CommunityViewModel, nav: CommunityNav) = PostActions(
    like = vm::toggleLike, comments = { nav.comments(it.id) }, save = vm::toggleSave,
    report = { p, r, d -> vm.report(p, r, d) }, block = vm::block, delete = vm::delete, setHidden = vm::setHidden,
)

@Composable
private fun Messages(ui: CommunityUi, vm: CommunityViewModel, host: SnackbarHostState) {
    LaunchedEffect(ui.message) { ui.message?.let { host.showSnackbar(it); vm.clearMessage() } }
}

@Composable
fun TopBar(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White) }
        Text(title, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
        actions()
    }
}

/** Home: the 17π community feed (design approved Dec 2026). Protection stays one tap away at the top. */
@Composable
fun CommunityHomeScreen(ui: CommunityUi, vm: CommunityViewModel, protectionActive: Int, warnings: Int, nav: CommunityNav) {
    val host = remember { SnackbarHostState() }
    Messages(ui, vm, host)
    val list = rememberLazyListState()
    LaunchedEffect(list, ui.feed.posts.size) {
        snapshotFlow { list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }.distinctUntilChanged().collect { last ->
            if (last >= list.layoutInfo.totalItemsCount - 3) vm.loadMore()
        }
    }
    BrightBackground {
        Box(Modifier.fillMaxSize()) {
            LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                item { Header(nav, warnings) }
                item {
                    SoftPill(
                        if (protectionActive == 4) "Protection: all 4 layers active" else "Protection: $protectionActive of 4 layers active",
                        Color.White.copy(alpha = 0.14f), Color.White, Icons.Rounded.Shield, if (protectionActive > 0) Color(0xFF4ADE80) else Bright.Yellow, onClick = nav.protection,
                    )
                }
                when {
                    !ui.configured -> item { Info("The community is not set up in this version.") }
                    !ui.signedIn -> item { JoinCard(ui, vm, nav) }
                    ui.checkingProfile -> item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.White) } }
                    ui.me == null -> item { ProfileSetup(ui, vm, nav) }
                    else -> {
                        item { Composer(ui.me.displayName, nav.create, nav.profile) }
                        item { Topics(ui.topic, nav.create, vm::setTopic) }
                        if (ui.feed.refreshing && ui.feed.posts.isEmpty()) item { Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.White) } }
                        ui.feed.error?.let { e -> item { Info(e) { vm.refresh() } } }
                        if (!ui.feed.refreshing && ui.feed.error == null && ui.feed.posts.isEmpty()) item {
                            Info(if (ui.topic == null) "No posts yet. Be the first to share something good!" else "No posts in ${ui.topic.label} yet.")
                        }
                        items(ui.feed.posts, key = { it.id }) { p -> PostCard(p, vm.community::mediaUrl, ui.me.id, ui.me.isAdmin, actions(vm, nav)) }
                        if (ui.feed.loading) item { Box(Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.White) } }
                        if (ui.feed.end && ui.feed.posts.isNotEmpty()) item { Text("You're all caught up.", color = Color.White.copy(alpha = 0.7f), modifier = Modifier.fillMaxWidth().padding(8.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
                    }
                }
            }
            SnackbarHost(host, Modifier.align(Alignment.BottomCenter).padding(12.dp))
        }
    }
}

@Composable
private fun Header(nav: CommunityNav, warnings: Int) {
    Row(Modifier.statusBarsPadding().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(com.seventeenpi.R.drawable.logo_17pi), "17π logo", Modifier.size(52.dp).clip(CircleShape))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("17π", color = Color.White, fontSize = 27.sp, fontWeight = FontWeight.Bold)
            Text("Safe. Focused. Growing.", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp, maxLines = 1)
        }
        RoundIcon(Icons.Rounded.Search, "Search", nav.search)
        Spacer(Modifier.width(6.dp))
        Box {
            RoundIcon(Icons.Rounded.NotificationsNone, "Things that need attention", nav.bell)
            if (warnings > 0) Box(Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 4.dp).size(10.dp).clip(CircleShape).background(Bright.Red))
        }
        Spacer(Modifier.width(6.dp))
        RoundIcon(Icons.Rounded.Settings, "Settings", nav.settings)
    }
}

@Composable
private fun RoundIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(42.dp).clip(CircleShape).background(Color(0xFF1A3FB0))) { Icon(icon, label, tint = Color.White) }
}

@Composable
private fun Composer(name: String, onCreate: () -> Unit, onProfile: () -> Unit) {
    WhiteCard(Modifier.fillMaxWidth(), padding = PaddingValues(10.dp), onClick = onCreate) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clip(CircleShape).clickable(onClickLabel = "My community profile", onClick = onProfile)) { Avatar(name, 40.dp) }
            Spacer(Modifier.width(10.dp))
            Text("Share something good…", color = Bright.InkMuted, fontSize = 15.sp, modifier = Modifier.weight(1f).clip(RoundedCornerShape(50)).background(Color(0xFFF1F3F8)).padding(horizontal = 14.dp, vertical = 10.dp))
            Spacer(Modifier.width(6.dp))
            Icon(Icons.Rounded.Image, "Add photo", tint = Bright.Green, modifier = Modifier.size(26.dp))
            Spacer(Modifier.width(8.dp))
            Icon(Icons.Rounded.VideoLibrary, "Add video", tint = Bright.Purple, modifier = Modifier.size(26.dp))
        }
    }
}

@Composable
private fun Topics(selected: Topic?, onCreate: () -> Unit, onSelect: (Topic?) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Column(
            Modifier.width(92.dp).height(128.dp).clip(RoundedCornerShape(18.dp)).background(Color(0xFFE9F7EE)).clickable(role = Role.Button, onClick = onCreate),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
        ) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(Bright.Green), contentAlignment = Alignment.Center) { Icon(Icons.Rounded.Add, null, tint = Color.White) }
            Spacer(Modifier.height(8.dp))
            Text("Create\nPost", color = Bright.Ink, fontWeight = FontWeight.Bold, fontSize = 14.sp, lineHeight = 16.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        listOf(Topic.ISLAMIC_WISDOM, Topic.SELF_GROWTH, Topic.LEARN_SKILLS, Topic.PEACE_INSIDE).forEach { t ->
            TopicTile(t, selected == t) { onSelect(if (selected == t) null else t) }
        }
    }
}

@Composable
private fun Info(text: String, retry: (() -> Unit)? = null) {
    WhiteCard(Modifier.fillMaxWidth()) {
        Text(text, color = Bright.Ink, fontSize = 15.sp)
        if (retry != null) { Spacer(Modifier.height(8.dp)); PillButton("Try again", onClick = retry) }
    }
}

@Composable
private fun JoinCard(ui: CommunityUi, vm: CommunityViewModel, nav: CommunityNav) {
    val activity = LocalContext.current as Activity
    WhiteCard(Modifier.fillMaxWidth()) {
        Text("Join the 17π community", color = Bright.Ink, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Spacer(Modifier.height(6.dp))
        Text("Share good things, learn together and support each other. Every photo and video is checked by 17π's on-device AI before it can be posted.", color = Bright.InkMuted, fontSize = 14.sp, lineHeight = 20.sp)
        Spacer(Modifier.height(12.dp))
        PillButton(if (ui.busy) "Please wait…" else "Continue with Google", Bright.Blue) { if (!ui.busy) vm.signIn(activity) }
        Spacer(Modifier.height(8.dp))
        Text("17π gets your email address from Google, never your password. Community rules", color = Bright.Blue, fontSize = 13.sp, modifier = Modifier.clickable(onClick = nav.rules))
    }
}

@Composable
private fun ProfileSetup(ui: CommunityUi, vm: CommunityViewModel, nav: CommunityNav) {
    var username by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    var adult by rememberSaveable { mutableStateOf(false) }
    var rules by rememberSaveable { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    WhiteCard(Modifier.fillMaxWidth()) {
        Text("Create your community profile", color = Bright.Ink, fontWeight = FontWeight.Bold, fontSize = 19.sp)
        Spacer(Modifier.height(10.dp))
        Field(name, { name = it.take(40); error = "" }, "Your name (shown on posts)")
        Spacer(Modifier.height(8.dp))
        Field(username, { username = it.lowercase().filter { c -> c.isLetterOrDigit() || c == '_' }.take(20); error = "" }, "Username (3–20: a–z, 0–9, _)")
        Spacer(Modifier.height(8.dp))
        CheckRow(adult, { adult = it; error = "" }, "I am 18 or older.")
        CheckRow(rules, { rules = it; error = "" }, "I accept the community rules.")
        Text("Read the rules", color = Bright.Blue, fontSize = 13.sp, modifier = Modifier.padding(start = 48.dp).clickable(onClick = nav.rules))
        if (error.isNotEmpty()) Text(error, color = Bright.Red, fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))
        PillButton(if (ui.busy) "Please wait…" else "Join community", Bright.Green) {
            error = when {
                name.isBlank() -> "Enter your name."
                !Regex("^[a-z0-9_]{3,20}$").matches(username) -> "Username must be 3–20 characters: a–z, 0–9 or _."
                !adult -> "The community is for people aged 18 and over."
                !rules -> "Please accept the community rules."
                else -> ""
            }
            if (error.isEmpty() && !ui.busy) vm.createProfile(username, name)
        }
        Spacer(Modifier.height(6.dp))
        TextButton(onClick = { vm.signOut() }) { Text("Sign out") }
    }
}

@Composable
private fun Field(v: String, on: (String) -> Unit, label: String, minLines: Int = 1) {
    OutlinedTextField(v, on, Modifier.fillMaxWidth(), label = { Text(label) }, minLines = minLines,
        colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Bright.Ink, unfocusedTextColor = Bright.Ink))
}

@Composable
private fun CheckRow(v: Boolean, on: (Boolean) -> Unit, label: String) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Checkbox) { on(!v) }, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(v, on); Text(label, color = Bright.Ink, fontSize = 14.sp)
    }
}

/** Create a post: text, topic, optional photo or video. Media is AI-checked on the phone first. */
@Composable
fun CreatePostScreen(ui: CommunityUi, vm: CommunityViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by rememberSaveable { mutableStateOf("") }
    var topic by rememberSaveable { mutableStateOf(Topic.GENERAL) }
    var media by remember { mutableStateOf<Uri?>(null) }
    var isVideo by remember { mutableStateOf(false) }
    var check by remember { mutableStateOf<MediaCheck?>(null) }
    var checking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            media = uri
            isVideo = ctx.contentResolver.getType(uri)?.startsWith("video") == true
            check = null; checking = true; error = ""
            scope.launch { check = runCatching { vm.check(uri, isVideo) }.getOrElse { MediaCheck.Refused(it.message ?: "Check failed") }; checking = false }
        }
    }
    val host = remember { SnackbarHostState() }
    Messages(ui, vm, host)
    BrightBackground {
        Column(Modifier.fillMaxSize().imePadding()) {
            TopBar("Create post", onBack)
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    WhiteCard(Modifier.fillMaxWidth()) {
                        Field(text, { text = it.take(2000); error = "" }, "What would you like to share?", minLines = 4)
                        Text("${text.length}/2000 · use #hashtags", color = Bright.InkMuted, fontSize = 12.sp)
                    }
                }
                item {
                    WhiteCard(Modifier.fillMaxWidth()) {
                        Text("Topic", color = Bright.Ink, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Topic.entries.forEach { t ->
                                val on = t == topic
                                Text(t.label, color = if (on) Color.White else Bright.Ink, fontSize = 13.sp,
                                    modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) Bright.Blue else Color(0xFFF1F3F8)).clickable(role = Role.RadioButton) { topic = t }.padding(horizontal = 12.dp, vertical = 8.dp))
                            }
                        }
                    }
                }
                item {
                    WhiteCard(Modifier.fillMaxWidth()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PillButton("Photo", Bright.Green) { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                            PillButton("Video (≤60 s)", Bright.Purple) { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }
                        }
                        media?.let { m ->
                            Spacer(Modifier.height(10.dp))
                            Box {
                                if (isVideo) Box(Modifier.fillMaxWidth().aspectRatio(16f / 10f).clip(RoundedCornerShape(12.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
                                    Icon(Icons.Rounded.VideoLibrary, null, tint = Color.White, modifier = Modifier.size(48.dp))
                                } else AsyncImage(m, "Selected photo", Modifier.fillMaxWidth().heightIn(max = 320.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
                                IconButton(onClick = { media = null; check = null }, modifier = Modifier.align(Alignment.TopEnd).clip(CircleShape).background(Color(0x99000000))) { Icon(Icons.Rounded.Close, "Remove", tint = Color.White) }
                            }
                            Spacer(Modifier.height(6.dp))
                            when {
                                checking -> Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp); Text("  Checking with 17π AI on this phone…", color = Bright.InkMuted, fontSize = 13.sp) }
                                check is MediaCheck.Allowed -> Text("✓ Safety check passed", color = Bright.Green, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                check is MediaCheck.Refused -> Text((check as MediaCheck.Refused).reason, color = Bright.Red, fontSize = 13.sp)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("Photos are resized and their location data is removed before upload.", color = Bright.InkMuted, fontSize = 12.sp)
                    }
                }
            }
            Column(Modifier.fillMaxWidth().background(Color.White).navigationBarsPadding().padding(12.dp)) {
                if (error.isNotEmpty()) Text(error, color = Bright.Red, fontSize = 13.sp)
                PillButton(if (ui.busy) "Posting…" else "Post", Bright.Blue, icon = Icons.AutoMirrored.Rounded.ArrowForward) {
                    error = when {
                        ui.busy || checking -> "Please wait…"
                        text.isBlank() && media == null -> "Write something or add a photo or video."
                        media != null && check !is MediaCheck.Allowed -> (check as? MediaCheck.Refused)?.reason ?: "Wait for the safety check."
                        else -> ""
                    }
                    if (error.isEmpty()) vm.post(text, topic, media, isVideo, onBack)
                }
            }
        }
        SnackbarHost(host, Modifier.padding(12.dp))
    }
}

/** Comments for one post. */
@Composable
fun CommentsScreen(ui: CommunityUi, vm: CommunityViewModel, postId: Long, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    val comments = remember { mutableStateListOf<Comment>() }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var text by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf<Comment?>(null) }
    fun load() = scope.launch {
        loading = true; error = null
        runCatching { vm.comments(postId) }.onSuccess { comments.clear(); comments.addAll(it) }.onFailure { error = it.message }
        loading = false
    }
    LaunchedEffect(postId) { load() }
    val post = (ui.feed.posts + ui.reels.posts).firstOrNull { it.id == postId }
    BrightBackground {
        Column(Modifier.fillMaxSize().imePadding()) {
            TopBar("Comments", onBack)
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                post?.let { p -> item { WhiteCard(Modifier.fillMaxWidth()) { Text(p.displayName, color = Bright.Ink, fontWeight = FontWeight.Bold); if (p.body.isNotBlank()) PostText(p.body.take(400)) } } }
                if (loading) item { CircularProgressIndicator(color = Color.White) }
                error?.let { item { WhiteCard(Modifier.fillMaxWidth()) { Text(it, color = Bright.Red); PillButton("Try again") { load() } } } }
                if (!loading && error == null && comments.isEmpty()) item { Text("No comments yet. Say something kind!", color = Color.White) }
                items(comments, key = { it.id }) { c ->
                    WhiteCard(Modifier.fillMaxWidth(), padding = PaddingValues(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Avatar(c.displayName, 32.dp)
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text("${c.displayName} · ${timeAgo(c.createdAt)}", color = Bright.InkMuted, fontSize = 12.sp)
                                Text(c.body, color = Bright.Ink, fontSize = 15.sp)
                            }
                            val mine = c.author == ui.me?.id
                            TextButton(onClick = {
                                if (mine || ui.me?.isAdmin == true) scope.launch { runCatching { vm.deleteComment(postId, c.id) }.onSuccess { comments.remove(c) }.onFailure { error = it.message } }
                                else reporting = c
                            }) { Text(if (mine || ui.me?.isAdmin == true) "Delete" else "Report", fontSize = 12.sp) }
                        }
                    }
                }
            }
            Box(Modifier.fillMaxWidth().background(Color.White).navigationBarsPadding().padding(8.dp)) {
                SendRow(text, { text = it.take(500) }, "Write a comment…", text.isNotBlank() && !sending) {
                    sending = true
                    scope.launch {
                        runCatching { vm.addComment(postId, text) }.onSuccess { text = ""; load() }.onFailure { error = it.message }
                        sending = false
                    }
                }
            }
        }
    }
    reporting?.let { c ->
        ReportDialog(onDismiss = { reporting = null }) { r, d ->
            reporting = null
            scope.launch { runCatching { vm.community.report(null, c.id, r, d) }.onFailure { error = it.message } }
        }
    }
}

/** Reels: full-screen vertical videos, one at a time. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReelsScreen(ui: CommunityUi, vm: CommunityViewModel, nav: CommunityNav) {
    LaunchedEffect(ui.signedIn, ui.me) { if (ui.me != null && ui.reels.posts.isEmpty()) vm.loadReels() }
    val posts = ui.reels.posts
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        when {
            ui.me == null -> Text("Join the community on the Home tab to watch reels.", color = Color.White, modifier = Modifier.align(Alignment.Center).padding(24.dp))
            ui.reels.loading && posts.isEmpty() -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
            ui.reels.error != null && posts.isEmpty() -> Column(Modifier.align(Alignment.Center).padding(24.dp)) { Text(ui.reels.error, color = Color.White); PillButton("Try again") { vm.loadReels() } }
            posts.isEmpty() -> Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("No reels yet. Share the first short video!", color = Color.White); Spacer(Modifier.height(10.dp)); PillButton("Create post", Bright.Green, onClick = nav.create)
            }
            else -> {
                val pager = rememberPagerState { posts.size }
                LaunchedEffect(pager.currentPage, posts.size) { if (pager.currentPage >= posts.size - 2) vm.loadReels(more = true) }
                VerticalPager(pager, Modifier.fillMaxSize(), key = { posts[it].id }) { i ->
                    val p = posts[i]
                    Box(Modifier.fillMaxSize()) {
                        if (pager.currentPage == i) VideoPlayer(vm.community.mediaUrl(p.mediaPath ?: ""), Modifier.fillMaxSize())
                        Column(Modifier.align(Alignment.BottomStart).navigationBarsPadding().padding(16.dp).fillMaxWidth(0.75f)) {
                            Text(p.displayName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            if (p.body.isNotBlank()) Text(p.body.take(200), color = Color.White, fontSize = 14.sp, maxLines = 3)
                        }
                        Column(Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            IconButton(onClick = { vm.toggleLike(p) }) { Icon(if (p.likedByMe) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Like", tint = if (p.likedByMe) Bright.Red else Color.White, modifier = Modifier.size(32.dp)) }
                            Text(compact(p.likeCount), color = Color.White, fontSize = 13.sp)
                            Spacer(Modifier.height(10.dp))
                            TextButton(onClick = { nav.comments(p.id) }) { Text("💬 ${compact(p.commentCount)}", color = Color.White) }
                        }
                    }
                }
            }
        }
        Text("Reels", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.statusBarsPadding().padding(16.dp))
    }
}

/** Search posts by words or #hashtags. */
@Composable
fun SearchScreen(ui: CommunityUi, vm: CommunityViewModel, nav: CommunityNav) {
    val scope = rememberCoroutineScope()
    var q by rememberSaveable { mutableStateOf("") }
    val results = remember { mutableStateListOf<Post>() }
    var searched by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    BrightBackground {
        Column(Modifier.fillMaxSize()) {
            TopBar("Search", nav.back)
            Row(Modifier.padding(horizontal = 12.dp)) {
                SendRow(q, { q = it.take(60) }, "Search posts or #hashtags", q.trim().length >= 2) {
                    scope.launch {
                        error = null
                        runCatching { vm.search(q) }.onSuccess { results.clear(); results.addAll(it); searched = true }.onFailure { error = it.message }
                    }
                }
            }
            LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                error?.let { item { Text(it, color = Color.White) } }
                if (searched && results.isEmpty()) item { Text("No posts found for \"$q\".", color = Color.White) }
                items(results, key = { it.id }) { p -> PostCard(p, vm.community::mediaUrl, ui.me?.id, ui.me?.isAdmin == true, actions(vm, nav)) }
            }
        }
    }
}

/** My community profile: posts, saved, edit, sign out, delete account. */
@Composable
fun MyProfileScreen(ui: CommunityUi, vm: CommunityViewModel, nav: CommunityNav) {
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableStateOf(0) }
    val list = remember { mutableStateListOf<Post>() }
    var loading by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    LaunchedEffect(tab, ui.me) {
        if (ui.me == null) return@LaunchedEffect
        loading = true
        runCatching { if (tab == 0) vm.myPosts() else vm.saved() }.onSuccess { list.clear(); list.addAll(it) }
        loading = false
    }
    BrightBackground {
        Column(Modifier.fillMaxSize()) {
            TopBar("My community profile", nav.back)
            val me = ui.me
            if (me == null) { Text("You're not signed in to the community.", color = Color.White, modifier = Modifier.padding(16.dp)); return@Column }
            LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    WhiteCard(Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Avatar(me.displayName, 56.dp)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(me.displayName, color = Bright.Ink, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                                Text("@${me.username}" + if (me.isAdmin) " · admin" else "", color = Bright.InkMuted)
                            }
                            IconButton(onClick = { editing = true }) { Icon(Icons.Rounded.Edit, "Edit profile", tint = Bright.Ink) }
                        }
                        if (me.bio.isNotBlank()) Text(me.bio, color = Bright.Ink, modifier = Modifier.padding(top = 8.dp))
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SoftPill("My posts", if (tab == 0) Bright.Blue else Color(0xFFF1F3F8), if (tab == 0) Color.White else Bright.Ink) { tab = 0 }
                            SoftPill("Saved", if (tab == 1) Bright.Blue else Color(0xFFF1F3F8), if (tab == 1) Color.White else Bright.Ink) { tab = 1 }
                        }
                    }
                }
                if (loading) item { CircularProgressIndicator(color = Color.White) }
                if (!loading && list.isEmpty()) item { Text(if (tab == 0) "You haven't posted yet." else "Nothing saved yet.", color = Color.White) }
                items(list, key = { it.id }) { p -> PostCard(p, vm.community::mediaUrl, me.id, me.isAdmin, actions(vm, nav)) }
                item {
                    WhiteCard(Modifier.fillMaxWidth()) {
                        TextButton(onClick = nav.rules) { Text("Community rules") }
                        TextButton(onClick = { vm.signOut(); nav.back() }) { Text("Sign out") }
                        TextButton(onClick = { confirmDelete = true }) { Text("Delete my community account", color = Bright.Red) }
                    }
                }
            }
        }
    }
    if (editing) ui.me?.let { me ->
        var name by remember { mutableStateOf(me.displayName) }
        var bio by remember { mutableStateOf(me.bio) }
        AlertDialog(
            onDismissRequest = { editing = false }, title = { Text("Edit profile") },
            text = { Column { Field(name, { name = it.take(40) }, "Name"); Spacer(Modifier.height(8.dp)); Field(bio, { bio = it.take(160) }, "Bio (optional)", 2) } },
            confirmButton = { TextButton(onClick = { editing = false; vm.updateProfile(name, bio) }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { editing = false }) { Text("Cancel") } },
        )
    }
    if (confirmDelete) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete your community account?") },
        text = { Text("Your profile, posts, photos, videos, comments, likes and saved posts will be permanently deleted from the 17π servers. This cannot be undone. Your protection settings on this phone are not affected.") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; vm.deleteAccount(nav.back) }) { Text("Delete permanently", color = Bright.Red) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
    )
}

@Composable
fun CommunityRulesScreen(onBack: () -> Unit) {
    BrightBackground {
        Column(Modifier.fillMaxSize()) {
            TopBar("Community rules", onBack)
            LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    WhiteCard(Modifier.fillMaxWidth()) {
                        listOf(
                            "Be kind and respectful. No hate, bullying, threats or harassment.",
                            "No sexual or adult content, and no violent or shocking content. Photos and videos are checked by 17π's AI before posting.",
                            "Never post anything that sexualises or endangers children. It is removed and may be reported to authorities.",
                            "No spam, scams, fake news or misleading information.",
                            "Respect privacy: don't share other people's photos or personal details without permission.",
                            "Share only content you own or have the right to share.",
                            "The community is for people aged 18 and over.",
                        ).forEachIndexed { i, r -> Text("${i + 1}. $r", color = Bright.Ink, fontSize = 15.sp, lineHeight = 21.sp, modifier = Modifier.padding(vertical = 4.dp)) }
                    }
                }
                item {
                    WhiteCard(Modifier.fillMaxWidth()) {
                        Text("How we keep it safe", color = Bright.Ink, fontWeight = FontWeight.Bold)
                        Text("• Report any post or comment from its menu. Content reported by 3 people is hidden automatically; a child-safety report hides it at once, and admins review reports.\n• Block anyone to stop seeing their posts.\n• You can delete your posts or your whole community account at any time.\n• Your community data (profile, posts, likes, comments) is stored on the 17π community server (Supabase, Asia-Pacific). Photos and videos are publicly viewable by link once posted.", color = Bright.Ink, fontSize = 14.sp, lineHeight = 20.sp)
                    }
                }
            }
        }
    }
}
