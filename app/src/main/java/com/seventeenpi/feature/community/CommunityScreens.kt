package com.seventeenpi.feature.community

import android.app.Activity
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import androidx.compose.runtime.collectAsState
import com.seventeenpi.container
import com.seventeenpi.R
import com.seventeenpi.core.community.Comment
import com.seventeenpi.core.community.FeedMode
import com.seventeenpi.core.community.MediaCheck
import com.seventeenpi.core.community.OfficialReel
import com.seventeenpi.core.community.OfficialReels
import com.seventeenpi.core.community.Post
import com.seventeenpi.core.community.ProfileCard
import com.seventeenpi.core.community.Reaction
import com.seventeenpi.core.community.Topic
import com.seventeenpi.core.community.Visibility
import com.seventeenpi.ui.components.Bright
import com.seventeenpi.ui.components.PillButton
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** Where community screens can go. `create` takes a kind: post, photo, video, reel or location. */
data class CommunityNav(
    val create: (String) -> Unit, val createStory: () -> Unit, val stories: (String) -> Unit,
    val comments: (Long) -> Unit, val search: () -> Unit, val user: (String) -> Unit, val editProfile: () -> Unit,
    val notifications: () -> Unit, val admin: () -> Unit,
    val rules: () -> Unit, val protection: () -> Unit, val settings: () -> Unit, val back: () -> Unit,
    val inbox: () -> Unit = {}, val chat: (String) -> Unit = {},
)

fun postActions(vm: CommunityViewModel, nav: CommunityNav) = PostActions(
    react = vm::react, comments = { nav.comments(it.id) }, save = vm::toggleSave, shared = vm::shared,
    follow = { vm.setFollowing(it.author, !it.followingAuthor, it.username) }, openProfile = nav.user,
    report = { p, r, d -> vm.report(p, r, d) }, block = { vm.block(it.author, it.username) }, delete = vm::delete, setHidden = vm::setHidden,
)

@Composable
fun Messages(ui: CommunityUi, vm: CommunityViewModel, host: SnackbarHostState) {
    LaunchedEffect(ui.message) { ui.message?.let { host.showSnackbar(it); vm.clearMessage() } }
}

@Composable
fun LightTopBar(title: String, onBack: () -> Unit, actions: @Composable () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Light.Ink) }
        Text(title, color = Light.Ink, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
        actions()
    }
}

@Composable
fun Centered(content: @Composable () -> Unit) = Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) { content() }

@Composable
fun Spinner() = Centered { CircularProgressIndicator(color = Bright.Blue) }

@Composable
fun InfoCard(text: String, retry: (() -> Unit)? = null) {
    LightCard(Modifier.fillMaxWidth()) {
        Text(text, color = Light.Ink, fontSize = 15.sp)
        if (retry != null) { Spacer(Modifier.height(8.dp)); PillButton("Try again", onClick = retry) }
    }
}

/** Grey placeholder shown while posts load. */
@Composable
fun SkeletonPost() {
    LightCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).clip(CircleShape).background(Light.Chip))
            Spacer(Modifier.width(10.dp))
            Column { Box(Modifier.width(140.dp).height(14.dp).clip(RoundedCornerShape(6.dp)).background(Light.Chip)); Spacer(Modifier.height(6.dp)); Box(Modifier.width(80.dp).height(10.dp).clip(RoundedCornerShape(6.dp)).background(Light.Chip)) }
        }
        Spacer(Modifier.height(12.dp))
        Box(Modifier.fillMaxWidth().height(14.dp).clip(RoundedCornerShape(6.dp)).background(Light.Chip))
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().aspectRatio(1.6f).clip(RoundedCornerShape(14.dp)).background(Light.Chip))
    }
}

// ───────────────────────── Home ─────────────────────────

/** Home: header, real protection status, stories, composer, feed and the + menu (design approved Dec 2026). */
@Composable
fun CommunityHomeScreen(ui: CommunityUi, vm: CommunityViewModel, protectionActive: Int, warnings: Int, nav: CommunityNav) {
    val host = remember { SnackbarHostState() }
    Messages(ui, vm, host)
    var fabOpen by remember { mutableStateOf(false) }
    val list = rememberLazyListState()
    LaunchedEffect(list, ui.feed.posts.size) {
        snapshotFlow { list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 }.distinctUntilChanged().collect { last ->
            if (last >= list.layoutInfo.totalItemsCount - 3) vm.loadMore()
        }
    }
    LaunchedEffect(ui.me?.id) { if (ui.me != null) { vm.refreshUnread(); vm.refreshStories() } }
    LightBackground {
        LazyColumn(Modifier.fillMaxSize().testTag("home_list"), state = list, contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 96.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item { Header(nav, ui.unread, ui.me != null) }
            item { ProtectionBanner(protectionActive, warnings, nav.protection) }
            when {
                !ui.configured -> item { InfoCard("The community is not set up in this version.") }
                !ui.signedIn -> item { JoinCard(ui, vm, nav) }
                ui.checkingProfile -> item { Spinner() }
                ui.me == null -> item { ProfileSetup(ui, vm, nav) }
                else -> {
                    item { StoriesRow(ui, vm, nav) }
                    item { Composer(ui, vm, nav) }
                    item { FeedTabs(ui.mode, vm::setMode) }
                    if (ui.feed.refreshing && ui.feed.posts.isEmpty()) { item { SkeletonPost() }; item { SkeletonPost() } }
                    ui.feed.error?.let { e -> item { InfoCard(e) { vm.refresh() } } }
                    if (!ui.feed.refreshing && ui.feed.error == null && ui.feed.posts.isEmpty()) item {
                        InfoCard(
                            when (ui.mode) {
                                FeedMode.FOLLOWING -> "Posts from people you follow appear here. Tap Follow on a post to start."
                                FeedMode.TRENDING -> "Nothing trending yet this week."
                                FeedMode.LATEST -> "No posts yet. Be the first to share something good!"
                            },
                        )
                    }
                    items(ui.feed.posts, key = { it.id }) { p -> PostCard(p, vm.community::mediaUrl, ui.me.id, ui.me.isAdmin, postActions(vm, nav)) }
                    if (ui.feed.loading) item { Spinner() }
                    if (ui.feed.end && ui.feed.posts.isNotEmpty()) item { Text("You're all caught up.", color = Light.Muted, modifier = Modifier.fillMaxWidth().padding(8.dp), textAlign = TextAlign.Center) }
                }
            }
        }
        if (ui.me != null) CreateFab(fabOpen, { fabOpen = it }, nav, Modifier.align(Alignment.BottomEnd))
        SnackbarHost(host, Modifier.align(Alignment.BottomCenter).padding(12.dp))
    }
}

@Composable
internal fun Header(nav: CommunityNav, unread: Int, signedIn: Boolean) {
    Row(Modifier.statusBarsPadding().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        androidx.compose.foundation.Image(painterResource(R.drawable.logo_17pi), "17π logo", Modifier.size(54.dp).clip(CircleShape))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text("17π", color = Light.Ink, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
            Text("Safe. Focused. Growing.", color = Light.Muted, fontSize = 12.sp, lineHeight = 15.sp, maxLines = 2)
        }
        WhiteRound(Icons.Rounded.Search, "Search", nav.search)
        Spacer(Modifier.width(8.dp))
        Box {
            WhiteRound(Icons.Rounded.NotificationsNone, if (unread > 0) "Notifications, $unread new" else "Notifications") { if (signedIn) nav.notifications() }
            if (unread > 0) Text(
                if (unread > 99) "99+" else unread.toString(), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopEnd).clip(RoundedCornerShape(50)).background(Bright.Red).padding(horizontal = 5.dp, vertical = 1.dp),
            )
        }
        Spacer(Modifier.width(8.dp))
        if (!signedIn) WhiteRound(Icons.Rounded.Settings, "Settings", nav.settings) else Box {
            val waiting by LocalContext.current.container.talkCenter.unread.collectAsState()
            WhiteRound(Icons.Rounded.ChatBubbleOutline, if (waiting > 0) "Messages, $waiting new" else "Messages", nav.inbox)
            if (waiting > 0) Text(
                if (waiting > 99) "99+" else waiting.toString(), color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.TopEnd).clip(RoundedCornerShape(50)).background(Bright.Red).padding(horizontal = 5.dp, vertical = 1.dp),
            )
        }
    }
}

@Composable
private fun WhiteRound(icon: ImageVector, label: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(44.dp).shadow(3.dp, CircleShape).clip(CircleShape).background(Color.White)) { Icon(icon, label, tint = Light.Ink) }
}

/** Real status from the protection engine; tapping opens the protection dashboard. */
@Composable
internal fun ProtectionBanner(active: Int, warnings: Int, onClick: () -> Unit) {
    val ok = active == 4 && warnings == 0
    Row(
        Modifier.fillMaxWidth().shadow(6.dp, RoundedCornerShape(20.dp)).clip(RoundedCornerShape(20.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF0B2A6F), Color(0xFF123C9C)))).clickable(role = Role.Button, onClickLabel = "Open protection", onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.12f)), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Shield, null, tint = if (ok) Color(0xFF4ADE80) else Color(0xFFFBBC04))
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(if (active == 4) "Protection: all 4 layers active" else "Protection: $active of 4 layers active", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Text(
                when {
                    warnings > 0 -> "$warnings thing${if (warnings == 1) "" else "s"} need${if (warnings == 1) "s" else ""} attention"
                    active < 4 -> "Tap to turn on the rest"
                    else -> "Tap to see details"
                },
                color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp,
            )
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = Color.White)
    }
}

@Composable
private fun StoriesRow(ui: CommunityUi, vm: CommunityViewModel, nav: CommunityNav) {
    val me = ui.me ?: return
    val mine = ui.stories.firstOrNull { it.author == me.id }
    val others = ui.stories.filter { it.author != me.id }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(horizontal = 2.dp)) {
        item {
            Column(Modifier.width(76.dp).clickable(role = Role.Button, onClickLabel = if (mine != null) "Open your story" else "Create a story") { if (mine != null) nav.stories(me.id) else nav.createStory() }, horizontalAlignment = Alignment.CenterHorizontally) {
                Box {
                    Avatar(me.displayName, me.avatarPath?.let(vm.community::mediaUrl), 70.dp, ring = if (mine != null) !mine.allViewed else null)
                    Box(
                        Modifier.align(Alignment.BottomEnd).size(24.dp).clip(CircleShape).background(Color.White).padding(2.dp).clip(CircleShape).background(Bright.Blue)
                            .clickable(role = Role.Button, onClickLabel = "Add to your story", onClick = nav.createStory),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(16.dp)) }
                }
                Spacer(Modifier.height(4.dp))
                Text("Your Story", color = Light.Ink, fontSize = 12.sp, maxLines = 1)
            }
        }
        items(others, key = { it.author }) { g ->
            Column(Modifier.width(76.dp).clickable(role = Role.Button, onClickLabel = "Open ${g.displayName}'s story") { nav.stories(g.author) }, horizontalAlignment = Alignment.CenterHorizontally) {
                Avatar(g.displayName, g.avatarPath?.let(vm.community::mediaUrl), 70.dp, ring = !g.allViewed)
                Spacer(Modifier.height(4.dp))
                Text(g.displayName.substringBefore(' '), color = Light.Ink, fontSize = 12.sp, maxLines = 1)
            }
        }
    }
}

@Composable
private fun Composer(ui: CommunityUi, vm: CommunityViewModel, nav: CommunityNav) {
    val me = ui.me ?: return
    LightCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clip(CircleShape).clickable(onClickLabel = "My profile") { nav.user(me.id) }) { Avatar(me.displayName, me.avatarPath?.let(vm.community::mediaUrl), 46.dp) }
            Spacer(Modifier.width(10.dp))
            Text(
                "What's on your mind?", color = Light.Muted, fontSize = 16.sp,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(50)).background(Light.Chip).clickable(role = Role.Button) { nav.create("post") }.padding(horizontal = 16.dp, vertical = 12.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            ComposerChip(Icons.Rounded.Image, "Photo", Bright.Green) { nav.create("photo") }
            ComposerChip(Icons.Rounded.Movie, "Reels", Bright.Purple) { nav.create("reel") }
            ComposerChip(Icons.Rounded.Videocam, "Video", Bright.Red) { nav.create("video") }
            ComposerChip(Icons.Rounded.Place, "Location", Bright.Orange) { nav.create("location") }
        }
    }
}

@Composable
private fun ComposerChip(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(50)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) { Icon(icon, null, tint = tint, modifier = Modifier.size(22.dp)); Spacer(Modifier.width(5.dp)); Text(label, color = Light.Ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
internal fun FeedTabs(mode: FeedMode, onSelect: (FeedMode) -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(Color.White).padding(4.dp)) {
        listOf(FeedMode.LATEST to "Latest", FeedMode.FOLLOWING to "Following", FeedMode.TRENDING to "Trending").forEach { (m, label) ->
            val on = m == mode
            Text(
                label, color = if (on) Color.White else Light.Ink, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f).clip(RoundedCornerShape(50)).background(if (on) Bright.Blue else Color.Transparent).clickable(role = Role.Tab) { onSelect(m) }.padding(vertical = 9.dp),
            )
        }
    }
}

@Composable
private fun CreateFab(open: Boolean, setOpen: (Boolean) -> Unit, nav: CommunityNav, modifier: Modifier) {
    Column(modifier.navigationBarsPadding().padding(16.dp), horizontalAlignment = Alignment.End) {
        AnimatedVisibility(open) {
            LightCard(Modifier.width(220.dp).padding(bottom = 10.dp), padding = PaddingValues(6.dp)) {
                listOf(
                    Triple(Icons.Rounded.Edit, "Create Post", "post"), Triple(Icons.Rounded.AddAPhoto, "Upload Photo", "photo"),
                    Triple(Icons.Rounded.Videocam, "Upload Video", "video"), Triple(Icons.Rounded.Movie, "Create Reel", "reel"),
                    Triple(Icons.Rounded.AutoStories, "Create Story", "story"),
                ).forEach { (icon, label, kind) ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(role = Role.Button) { setOpen(false); if (kind == "story") nav.createStory() else nav.create(kind) }.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) { Icon(icon, null, tint = Bright.Purple); Spacer(Modifier.width(12.dp)); Text(label, color = Light.Ink, fontWeight = FontWeight.SemiBold) }
                }
            }
        }
        Box(
            Modifier.size(62.dp).shadow(10.dp, CircleShape).clip(CircleShape).background(Light.Fab).clickable(role = Role.Button, onClickLabel = if (open) "Close menu" else "Create") { setOpen(!open) },
            contentAlignment = Alignment.Center,
        ) { Icon(if (open) Icons.Rounded.Close else Icons.Rounded.Add, if (open) "Close" else "Create", tint = Color.White, modifier = Modifier.size(32.dp)) }
    }
}

@Composable
private fun JoinCard(ui: CommunityUi, vm: CommunityViewModel, nav: CommunityNav) {
    val activity = LocalContext.current as Activity
    LightCard(Modifier.fillMaxWidth()) {
        Text("Join the 17π community", color = Light.Ink, fontWeight = FontWeight.Bold, fontSize = 20.sp)
        Spacer(Modifier.height(6.dp))
        Text("Share posts, stories and reels, follow people and learn together. Every photo and video is checked by 17π's on-device AI before it can be posted.", color = Light.Muted, fontSize = 14.sp, lineHeight = 20.sp)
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
    LightCard(Modifier.fillMaxWidth()) {
        Text("Create your community profile", color = Light.Ink, fontWeight = FontWeight.Bold, fontSize = 19.sp)
        Spacer(Modifier.height(10.dp))
        LightField(name, { name = it.take(40); error = "" }, "Your name (shown on posts)")
        Spacer(Modifier.height(8.dp))
        LightField(username, { username = it.lowercase().filter { c -> c.isLetterOrDigit() || c == '_' }.take(20); error = "" }, "Username (3–20: a–z, 0–9, _)")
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
fun CheckRow(v: Boolean, on: (Boolean) -> Unit, label: String) {
    Row(Modifier.fillMaxWidth().clickable(role = Role.Checkbox) { on(!v) }, verticalAlignment = Alignment.CenterVertically) {
        Checkbox(v, on); Text(label, color = Light.Ink, fontSize = 14.sp)
    }
}

// ───────────────────────── Create post ─────────────────────────

/** One picked photo or video and its on-device safety check. */
class Picked(val uri: Uri) {
    var check by mutableStateOf<MediaCheck?>(null)
}

/** The AI result for one file, with a way to say a refusal was a mistake. */
@Composable
fun CheckLine(p: Picked, vm: CommunityViewModel) {
    when (val c = p.check) {
        null -> Row(verticalAlignment = Alignment.CenterVertically) { CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp); Text("  Checking with 17π AI on this phone…", color = Light.Muted, fontSize = 12.sp) }
        MediaCheck.Allowed -> Text("✓ No problems found by the AI check", color = Bright.Green, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        is MediaCheck.Refused -> Column {
            Text(c.reason, color = Bright.Red, fontSize = 12.sp)
            Text("Is this a mistake?", color = Bright.Blue, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(role = Role.Button) { vm.markFalseFlag() }.padding(vertical = 4.dp))
        }
    }
}

/** Create a post: text, up to 10 photos or one video (shared as a reel), visibility, place name, topic. */
@Composable
fun CreatePostScreen(ui: CommunityUi, vm: CommunityViewModel, kind: String, onBack: () -> Unit) {
    val scope = rememberCoroutineScope()
    var text by rememberSaveable { mutableStateOf("") }
    var topic by rememberSaveable { mutableStateOf(Topic.GENERAL) }
    var visibility by rememberSaveable { mutableStateOf(Visibility.PUBLIC) }
    var location by rememberSaveable { mutableStateOf("") }
    var showLocation by rememberSaveable { mutableStateOf(kind == "location") }
    val picked = remember { mutableStateListOf<Picked>() }
    var isVideo by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }
    fun add(uris: List<Uri>, video: Boolean) {
        if (uris.isEmpty()) return
        if (video || isVideo) picked.clear()
        isVideo = video
        val room = if (video) 1 else 10 - picked.size
        uris.take(room).forEach { u ->
            val p = Picked(u); picked += p
            scope.launch { p.check = runCatching { vm.check(u, video) }.getOrElse { MediaCheck.Refused(it.message ?: "The check failed.") } }
        }
        if (uris.size > room) error = if (video) "One video per post." else "Up to 10 photos per post."
    }
    val photos = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { add(it, false) }
    val video = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { it?.let { u -> add(listOf(u), true) } }
    val pickPhotos = { photos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    val pickVideo = { video.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)) }
    var launched by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!launched) { launched = true; when (kind) { "photo" -> pickPhotos(); "video", "reel" -> pickVideo() } }
    }
    val host = remember { SnackbarHostState() }
    Messages(ui, vm, host)
    val title = when (kind) { "reel" -> "Create reel"; "video" -> "Upload video"; "photo" -> "Upload photos"; else -> "Create post" }
    LightBackground {
        Column(Modifier.fillMaxSize().imePadding()) {
            LightTopBar(title, onBack)
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    LightCard(Modifier.fillMaxWidth()) {
                        ui.me?.let { me ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Avatar(me.displayName, me.avatarPath?.let(vm.community::mediaUrl), 42.dp)
                                Spacer(Modifier.width(10.dp))
                                Column { NameWithBadge(me.displayName, me.verified, 15); VisibilityPicker(visibility) { visibility = it } }
                            }
                            Spacer(Modifier.height(10.dp))
                        }
                        LightField(text, { text = it.take(2000); error = "" }, "What's on your mind?", minLines = 4)
                        Text("${text.length}/2000 · #hashtags and @mentions work", color = Light.Muted, fontSize = 12.sp)
                        if (showLocation) {
                            Spacer(Modifier.height(8.dp))
                            LightField(location, { location = it.take(80) }, "Place name (optional, e.g. Patna)", singleLine = true)
                            Text("Only the name you type is shared. 17π never reads your GPS for posts.", color = Light.Muted, fontSize = 12.sp)
                        }
                    }
                }
                item {
                    LightCard(Modifier.fillMaxWidth()) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            SmallAction(Icons.Rounded.Image, "Photos", Bright.Green) { pickPhotos() }
                            SmallAction(Icons.Rounded.Movie, "Video / Reel", Bright.Purple) { pickVideo() }
                            SmallAction(Icons.Rounded.Place, "Location", Bright.Orange) { showLocation = true }
                        }
                        if (picked.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            if (isVideo) Text("Videos are shared as reels (up to 60 seconds, 15 MB).", color = Light.Muted, fontSize = 12.sp)
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                picked.forEach { p ->
                                    Column(Modifier.width(150.dp)) {
                                        Box {
                                            if (isVideo) VideoThumb(p.uri.toString(), "Selected video", Modifier.size(150.dp).clip(RoundedCornerShape(14.dp))) {}
                                            else AsyncImage(p.uri, "Selected photo", Modifier.size(150.dp).clip(RoundedCornerShape(14.dp)), contentScale = ContentScale.Crop)
                                            IconButton(onClick = { picked.remove(p) }, modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(30.dp).clip(CircleShape).background(Color(0x99000000))) {
                                                Icon(Icons.Rounded.Close, "Remove", tint = Color.White, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                        CheckLine(p, vm)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text("Photos are resized and their hidden location data is removed before upload. The AI check helps but is not perfect.", color = Light.Muted, fontSize = 12.sp)
                    }
                }
                item {
                    LightCard(Modifier.fillMaxWidth()) {
                        Text("Topic", color = Light.Ink, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Topic.entries.forEach { t ->
                                val on = t == topic
                                Text(t.label, color = if (on) Color.White else Light.Ink, fontSize = 13.sp,
                                    modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) Bright.Blue else Light.Chip).clickable(role = Role.RadioButton) { topic = t }.padding(horizontal = 12.dp, vertical = 8.dp))
                            }
                        }
                    }
                }
            }
            Column(Modifier.fillMaxWidth().background(Color.White).navigationBarsPadding().padding(12.dp)) {
                if (error.isNotEmpty()) Text(error, color = Bright.Red, fontSize = 13.sp)
                PillButton(if (ui.busy) "Posting…" else if (isVideo) "Share reel" else "Post", Bright.Blue, icon = Icons.AutoMirrored.Rounded.ArrowForward) {
                    error = when {
                        ui.busy -> "Please wait…"
                        picked.any { it.check == null } -> "Wait for the safety check to finish."
                        text.isBlank() && picked.isEmpty() -> "Write something or add a photo or video."
                        picked.any { it.check is MediaCheck.Refused } -> "Remove the items the safety check refused."
                        else -> ""
                    }
                    if (error.isEmpty()) vm.post(text, topic, picked.map { it.uri }, isVideo, visibility, location, onBack)
                }
            }
        }
        SnackbarHost(host, Modifier.align(Alignment.BottomCenter).padding(12.dp))
    }
}

@Composable
private fun SmallAction(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    Row(Modifier.clip(RoundedCornerShape(50)).background(Light.Chip).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(5.dp)); Text(label, color = Light.Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun VisibilityPicker(v: Visibility, onChange: (Visibility) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        Row(
            Modifier.padding(top = 3.dp).clip(RoundedCornerShape(50)).background(Light.Chip).clickable(role = Role.Button, onClickLabel = "Change who can see this") { open = true }.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) { Icon(visibilityIcon(v), null, tint = Light.Ink, modifier = Modifier.size(14.dp)); Text(" ${v.label} ▾", color = Light.Ink, fontSize = 12.sp) }
        androidx.compose.material3.DropdownMenu(open, { open = false }) {
            Visibility.entries.forEach { x ->
                androidx.compose.material3.DropdownMenuItem({ Text(x.label) }, { open = false; onChange(x) }, leadingIcon = { Icon(visibilityIcon(x), null) })
            }
        }
    }
}

// ───────────────────────── Comments ─────────────────────────

/** Comments with one level of replies and likes. */
@Composable
fun CommentsScreen(ui: CommunityUi, vm: CommunityViewModel, postId: Long, nav: CommunityNav) {
    val scope = rememberCoroutineScope()
    val comments = remember { mutableStateListOf<Comment>() }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var text by remember { mutableStateOf("") }
    var sending by remember { mutableStateOf(false) }
    var replyTo by remember { mutableStateOf<Comment?>(null) }
    var reporting by remember { mutableStateOf<Comment?>(null) }
    fun load() = scope.launch {
        loading = true; error = null
        runCatching { vm.comments(postId) }.onSuccess { comments.clear(); comments.addAll(it) }.onFailure { error = it.message }
        loading = false
    }
    LaunchedEffect(postId) { load() }
    fun toggleLike(c: Comment) {
        val i = comments.indexOfFirst { it.id == c.id }; if (i < 0) return
        val now = !c.likedByMe
        comments[i] = c.copy(likedByMe = now, likeCount = (c.likeCount + if (now) 1 else -1).coerceAtLeast(0))
        scope.launch { runCatching { vm.community.setCommentLiked(c.id, now) }.onFailure { val j = comments.indexOfFirst { it.id == c.id }; if (j >= 0) comments[j] = c; error = it.message } }
    }
    val post = (ui.feed.posts + ui.reels.posts).firstOrNull { it.id == postId } ?: vm.opened[postId]
    val top = comments.filter { it.parentId == null }
    val replies = comments.filter { it.parentId != null }.groupBy { it.parentId }
    LightBackground {
        Column(Modifier.fillMaxSize().imePadding()) {
            LightTopBar("Comments", nav.back)
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                post?.let { p -> item { PostCard(p, vm.community::mediaUrl, ui.me?.id, ui.me?.isAdmin == true, postActions(vm, nav).copy(comments = {}, delete = { vm.delete(it); nav.back() })) } }
                if (loading && comments.isEmpty()) item { Spinner() }
                error?.let { item { InfoCard(it) { load() } } }
                if (!loading && error == null && comments.isEmpty()) item { Text("No comments yet. Say something kind!", color = Light.Muted, modifier = Modifier.padding(8.dp)) }
                top.forEach { c ->
                    item(key = c.id) { CommentRow(c, ui, vm, nav, false, { replyTo = c }, { toggleLike(c) }, { reporting = c }) { scope.launch { runCatching { vm.deleteComment(postId, c.id) }.onSuccess { load() }.onFailure { error = it.message } } } }
                    replies[c.id].orEmpty().forEach { r ->
                        item(key = r.id) { CommentRow(r, ui, vm, nav, true, { replyTo = c }, { toggleLike(r) }, { reporting = r }) { scope.launch { runCatching { vm.deleteComment(postId, r.id) }.onSuccess { load() }.onFailure { error = it.message } } } }
                    }
                }
            }
            Column(Modifier.fillMaxWidth().background(Color.White).navigationBarsPadding().padding(8.dp)) {
                replyTo?.let { r ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Replying to ${r.displayName}", color = Light.Muted, fontSize = 12.sp, modifier = Modifier.weight(1f).padding(start = 8.dp))
                        IconButton(onClick = { replyTo = null }, modifier = Modifier.size(28.dp)) { Icon(Icons.Rounded.Close, "Cancel reply", tint = Light.Muted, modifier = Modifier.size(16.dp)) }
                    }
                }
                SendRow(text, { text = it.take(500) }, if (replyTo != null) "Write a reply…" else "Write a comment…", text.isNotBlank() && !sending) {
                    sending = true
                    scope.launch {
                        runCatching { vm.addComment(postId, text, replyTo?.id) }.onSuccess { text = ""; replyTo = null; load() }.onFailure { error = it.message }
                        sending = false
                    }
                }
            }
        }
    }
    reporting?.let { c ->
        ReportDialog(onDismiss = { reporting = null }) { r, d ->
            reporting = null
            scope.launch { runCatching { vm.community.report(null, c.id, r, d) }.onSuccess { vm.say("Thank you. The report was sent.") }.onFailure { error = it.message } }
        }
    }
}

@Composable
private fun CommentRow(c: Comment, ui: CommunityUi, vm: CommunityViewModel, nav: CommunityNav, reply: Boolean, onReply: () -> Unit, onLike: () -> Unit, onReport: () -> Unit, onDelete: () -> Unit) {
    val mine = c.author == ui.me?.id
    val canDelete = mine || ui.me?.isAdmin == true
    Row(Modifier.fillMaxWidth().padding(start = if (reply) 44.dp else 0.dp)) {
        Box(Modifier.clip(CircleShape).clickable(onClickLabel = "Open profile") { nav.user(c.author) }) { Avatar(c.displayName, c.avatarPath?.let(vm.community::mediaUrl), if (reply) 30.dp else 38.dp) }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Column(Modifier.clip(RoundedCornerShape(16.dp)).background(Color.White).padding(horizontal = 12.dp, vertical = 8.dp)) {
                NameWithBadge(c.displayName, c.verified, 14)
                PostText(c.body, 14)
            }
            Row(Modifier.padding(start = 8.dp, top = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(timeAgo(c.createdAt), color = Light.Muted, fontSize = 12.sp)
                Text("   Reply", color = Light.Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable(role = Role.Button, onClick = onReply))
                Text("   " + if (canDelete) "Delete" else "Report", color = Light.Muted, fontSize = 12.sp, modifier = Modifier.clickable(role = Role.Button, onClick = if (canDelete) onDelete else onReport))
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            IconButton(onClick = onLike, modifier = Modifier.size(32.dp)) {
                Icon(if (c.likedByMe) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, if (c.likedByMe) "Unlike comment" else "Like comment", tint = if (c.likedByMe) Bright.Red else Light.Muted, modifier = Modifier.size(18.dp))
            }
            if (c.likeCount > 0) Text(compact(c.likeCount), color = Light.Muted, fontSize = 11.sp)
        }
    }
}

// ───────────────────────── Reels ─────────────────────────

/** Reels: full-screen vertical videos. Community reels first, then 17π's own (these need no account). */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReelsScreen(ui: CommunityUi, vm: CommunityViewModel, nav: CommunityNav) {
    val ctx = LocalContext.current
    LaunchedEffect(ui.me?.id) { if (ui.me != null && ui.reels.posts.isEmpty()) vm.loadReels() }
    val posts = ui.reels.posts.filter { it.media.firstOrNull()?.isVideo == true }
    val seed = rememberSaveable { System.currentTimeMillis() }
    val official = remember(seed) { OfficialReels.load(ctx, seed) }
    val community = if (ui.me == null) emptyList() else posts
    val total = community.size + official.size
    var reporting by remember { mutableStateOf<Post?>(null) }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        when {
            ui.me == null && official.isEmpty() -> Text("Join the community on the Home tab to watch reels.", color = Color.White, modifier = Modifier.align(Alignment.Center).padding(24.dp))
            ui.reels.loading && total == 0 -> CircularProgressIndicator(Modifier.align(Alignment.Center), color = Color.White)
            ui.reels.error != null && total == 0 -> Column(Modifier.align(Alignment.Center).padding(24.dp)) { Text(ui.reels.error, color = Color.White); PillButton("Try again") { vm.loadReels() } }
            total == 0 -> Column(Modifier.align(Alignment.Center).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("No reels yet. Share the first short video!", color = Color.White); Spacer(Modifier.height(10.dp)); PillButton("Create reel", Bright.Purple) { nav.create("reel") }
            }
            else -> {
                val pager = rememberPagerState { total }
                LaunchedEffect(pager.currentPage, community.size) { if (ui.me != null && community.isNotEmpty() && pager.currentPage >= community.size - 2) vm.loadReels(more = true) }
                VerticalPager(pager, Modifier.fillMaxSize(), key = { if (it < community.size) "post-${community[it].id}" else "17pi-${official[it - community.size].id}" }) { i ->
                    if (i >= community.size) { OfficialReelPage(official[i - community.size], playing = pager.currentPage == i); return@VerticalPager }
                    val p = community[i]
                    val mine = p.author == ui.me?.id
                    Box(Modifier.fillMaxSize()) {
                        if (pager.currentPage == i) VideoPlayer(vm.community.mediaUrl(p.media[0].path), Modifier.fillMaxSize(), controls = false)
                        Column(Modifier.align(Alignment.BottomStart).navigationBarsPadding().padding(16.dp).fillMaxWidth(0.74f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable(onClickLabel = "Open profile") { nav.user(p.author) }) {
                                Avatar(p.displayName, p.avatarPath?.let(vm.community::mediaUrl), 36.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(p.displayName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1)
                                if (!mine && !p.followingAuthor) Text(
                                    "Follow", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(start = 10.dp).border(1.dp, Color.White, RoundedCornerShape(50)).clickable(role = Role.Button) { vm.setFollowing(p.author, true, p.username) }.padding(horizontal = 12.dp, vertical = 4.dp),
                                )
                            }
                            if (p.body.isNotBlank()) Text(p.body.take(200), color = Color.White, fontSize = 14.sp, maxLines = 3, modifier = Modifier.padding(top = 6.dp))
                        }
                        Column(Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            val r = p.myReaction
                            IconButton(onClick = { vm.react(p, if (r == null) Reaction.LIKE else r) }) {
                                if (r != null) Text(r.emoji, fontSize = 28.sp) else Icon(Icons.Rounded.FavoriteBorder, "Like", tint = Color.White, modifier = Modifier.size(32.dp))
                            }
                            Text(compact(p.reactionCount), color = Color.White, fontSize = 13.sp)
                            IconButton(onClick = { nav.comments(p.id) }) { Icon(Icons.Rounded.ChatBubbleOutline, "Comments", tint = Color.White, modifier = Modifier.size(30.dp)) }
                            Text(compact(p.commentCount), color = Color.White, fontSize = 13.sp)
                            IconButton(onClick = { sharePost(ctx, p, vm.community::mediaUrl); vm.shared(p) }) { Icon(Icons.Rounded.Share, "Share", tint = Color.White, modifier = Modifier.size(30.dp)) }
                            Text(compact(p.shareCount), color = Color.White, fontSize = 13.sp)
                            IconButton(onClick = { vm.toggleSave(p) }) { Icon(if (p.savedByMe) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, if (p.savedByMe) "Saved" else "Save", tint = Color.White, modifier = Modifier.size(30.dp)) }
                            if (!mine) Text("Report", color = Color.White, fontSize = 12.sp, modifier = Modifier.clickable(role = Role.Button) { reporting = p }.padding(6.dp))
                        }
                    }
                }
            }
        }
        Row(Modifier.statusBarsPadding().padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Reels", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 22.sp, modifier = Modifier.weight(1f))
            if (ui.me != null) IconButton(onClick = { nav.create("reel") }) { Icon(Icons.Rounded.AddAPhoto, "Create reel", tint = Color.White) }
        }
    }
    reporting?.let { p -> ReportDialog(onDismiss = { reporting = null }) { r, d -> reporting = null; vm.report(p, r, d) } }
}

/** One of 17π's own reels: video, caption, photo credit and share. No likes or comments, because it is not a community post. */
@Composable
private fun OfficialReelPage(r: OfficialReel, playing: Boolean) {
    val ctx = LocalContext.current
    Box(Modifier.fillMaxSize()) {
        if (playing) VideoPlayer(r.url, Modifier.fillMaxSize(), controls = false)
        Column(Modifier.align(Alignment.BottomStart).navigationBarsPadding().padding(16.dp).fillMaxWidth(0.74f)) {
            Text("17π Official", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp, maxLines = 1)
            Text(r.caption, color = Color.White, fontSize = 14.sp, maxLines = 3, modifier = Modifier.padding(top = 6.dp))
            r.credit?.let { Text(it, color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp, maxLines = 2, modifier = Modifier.padding(top = 4.dp)) }
        }
        IconButton(onClick = { shareReel(ctx, r) }, modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(10.dp)) {
            Icon(Icons.Rounded.Share, "Share", tint = Color.White, modifier = Modifier.size(30.dp))
        }
    }
}

// ───────────────────────── Search ─────────────────────────

/** Search posts (words, #hashtags) and people. */
@Composable
fun SearchScreen(ui: CommunityUi, vm: CommunityViewModel, nav: CommunityNav) {
    val scope = rememberCoroutineScope()
    var q by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableStateOf(0) }
    val posts = remember { mutableStateListOf<Post>() }
    val people = remember { mutableStateListOf<ProfileCard>() }
    var searched by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    fun run() = scope.launch {
        error = null; loading = true
        runCatching {
            val p = vm.search(q); val u = vm.community.findUsers(q.trim().removePrefix("@"))
            posts.clear(); posts.addAll(p); people.clear(); people.addAll(u.filter { !it.suspended })
        }.onSuccess { searched = true }.onFailure { error = it.message }
        loading = false
    }
    LightBackground {
        Column(Modifier.fillMaxSize()) {
            LightTopBar("Search", nav.back)
            Box(Modifier.padding(horizontal = 12.dp)) { SendRow(q, { q = it.take(60) }, "Search posts, #hashtags or people", q.trim().length >= 2 && !loading) { run() } }
            if (ui.me == null) { Text("Join the community on the Home tab to search.", color = Light.Muted, modifier = Modifier.padding(16.dp)); return@Column }
            Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Posts", "People").forEachIndexed { i, l ->
                    Text(l, color = if (tab == i) Color.White else Light.Ink, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clip(RoundedCornerShape(50)).background(if (tab == i) Bright.Blue else Color.White).clickable(role = Role.Tab) { tab = i }.padding(horizontal = 16.dp, vertical = 8.dp))
                }
            }
            LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (loading) item { Spinner() }
                error?.let { item { InfoCard(it) } }
                if (tab == 0) {
                    if (searched && posts.isEmpty()) item { Text("No posts found for \"$q\".", color = Light.Muted) }
                    items(posts, key = { it.id }) { p -> PostCard(p, vm.community::mediaUrl, ui.me.id, ui.me.isAdmin, postActions(vm, nav)) }
                } else {
                    if (searched && people.isEmpty()) item { Text("No people found for \"$q\".", color = Light.Muted) }
                    items(people, key = { it.id }) { u -> PersonRow(u, vm) { nav.user(u.id) } }
                }
            }
        }
    }
}

@Composable
fun PersonRow(u: ProfileCard, vm: CommunityViewModel, trailing: @Composable () -> Unit = {}, onClick: () -> Unit) {
    LightCard(Modifier.fillMaxWidth(), padding = PaddingValues(12.dp), onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(u.displayName, u.avatarPath?.let(vm.community::mediaUrl), 44.dp)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                NameWithBadge(u.displayName, u.verified, 15)
                Text("@${u.username} · ${compact(u.followers)} followers", color = Light.Muted, fontSize = 13.sp)
            }
            trailing()
        }
    }
}

// ───────────────────────── Rules ─────────────────────────

@Composable
fun CommunityRulesScreen(onBack: () -> Unit) {
    LightBackground {
        Column(Modifier.fillMaxSize()) {
            LightTopBar("Community rules", onBack)
            LazyColumn(contentPadding = PaddingValues(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    LightCard(Modifier.fillMaxWidth()) {
                        listOf(
                            "Be kind and respectful. No hate, bullying, threats or harassment.",
                            "No sexual or adult content, and no violent or shocking content. Photos and videos are checked by 17π's AI before posting.",
                            "Never post anything that sexualises or endangers children. It is removed and may be reported to authorities.",
                            "No spam, scams, fake news or misleading information.",
                            "Respect privacy: don't share other people's photos or personal details without permission.",
                            "Share only content you own or have the right to share.",
                            "The community is for people aged 18 and over.",
                        ).forEachIndexed { i, r -> Text("${i + 1}. $r", color = Light.Ink, fontSize = 15.sp, lineHeight = 21.sp, modifier = Modifier.padding(vertical = 4.dp)) }
                    }
                }
                item {
                    LightCard(Modifier.fillMaxWidth()) {
                        Text("How we keep it safe", color = Light.Ink, fontWeight = FontWeight.Bold)
                        Text(
                            "• Every photo and video is checked by the AI on your phone before upload. The check helps but is not perfect.\n" +
                                "• Report any post, comment or reel from its menu. Content reported by 3 people is hidden automatically; a child-safety report hides it at once, and admins review reports.\n" +
                                "• Block anyone to stop seeing their posts and stories.\n" +
                                "• Only people who follow each other can message or call. Calls are encrypted from phone to phone and never recorded by 17π. Messages are stored on the community server so both people can read them.\n" +
                                "• Choose who sees each post: Public, Followers or Only me. Stories disappear after 24 hours.\n" +
                                "• You can delete your posts, stories or your whole community account at any time.\n" +
                                "• Your community data is stored on the 17π community server (Supabase, Asia-Pacific). Photos and videos can be viewed by anyone who has their link.",
                            color = Light.Ink, fontSize = 14.sp, lineHeight = 20.sp,
                        )
                    }
                }
            }
        }
    }
}
