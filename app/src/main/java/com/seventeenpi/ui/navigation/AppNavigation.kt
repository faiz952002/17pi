package com.seventeenpi.ui.navigation

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.seventeenpi.feature.dashboard.DashboardNav
import com.seventeenpi.feature.dashboard.DashboardScreen
import com.seventeenpi.feature.dashboard.ProtectionViewModel
import com.seventeenpi.feature.onboarding.PermissionExplanationScreen
import com.seventeenpi.feature.onboarding.SplashScreen
import com.seventeenpi.feature.onboarding.WelcomeScreen
import com.seventeenpi.feature.protection.ActivationScreen
import com.seventeenpi.feature.protection.AiStatusScreen
import com.seventeenpi.feature.protection.BatteryGuideScreen
import com.seventeenpi.feature.protection.BlockedWebsitesScreen
import com.seventeenpi.feature.protection.DeviceStatusScreen
import com.seventeenpi.feature.protection.StatisticsScreen
import com.seventeenpi.feature.protection.media.MediaScreen
import com.seventeenpi.feature.settings.AboutScreen
import com.seventeenpi.feature.settings.PermissionManagerScreen
import com.seventeenpi.feature.settings.PrivacyCenterScreen
import com.seventeenpi.feature.settings.SettingsNav
import com.seventeenpi.feature.settings.SettingsScreen
import com.seventeenpi.feature.growth.DevelopmentScreen
import com.seventeenpi.feature.growth.GoalsScreen
import com.seventeenpi.feature.growth.GrowthNav
import com.seventeenpi.feature.growth.GrowthViewModel
import com.seventeenpi.feature.growth.MindScreen
import com.seventeenpi.feature.growth.ProductivityScreen
import com.seventeenpi.feature.growth.SkillsScreen
import com.seventeenpi.ui.components.MainTab
import com.seventeenpi.ui.components.NeonBackground
import com.seventeenpi.ui.components.NeonBottomBar
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.Modifier

object Routes {
    const val SPLASH = "splash"
    const val WELCOME = "welcome"
    const val PERMISSION_EXPLAIN = "permission_explain"
    const val PERMISSIONS = "permissions"
    const val DASHBOARD = "dashboard"
    const val ACTIVATION = "activation"
    const val AI = "ai"
    const val WEBSITES = "websites"
    const val STATS = "stats"
    const val SCREEN_TIME = "screen_time"
    const val APP_LIMITS = "app_limits"
    const val DEVICE = "device"
    const val BATTERY = "battery"
    const val PRIVACY = "privacy"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
    const val MEDIA = "media"
    const val DEVELOPMENT = "development"
    const val SKILLS = "skills"
    const val GOALS = "goals"
    const val MIND = "mind"
    const val PRODUCTIVITY = "productivity"
    const val UPDATE = "update"
    const val VPN_PRIVACY = "vpn_privacy"
    const val PRIVATE_DNS = "private_dns"
    const val LOCK_CONSENT = "lock_consent"
    const val SCHEDULES = "schedules"
    const val BLOCKED_APPS = "blocked_apps"
    const val BUDDY = "buddy"
    const val SUPPORT_CHAT = "support_chat"
    const val SUBSCRIPTION = "subscription"
    const val LEARN = "learn"
    const val PROTECTION = "protection"
    const val REELS = "reels"
    const val POST_CREATE = "community/create?kind={kind}"
    fun create(kind: String) = "community/create?kind=$kind"
    const val STORY_CREATE = "community/story/new"
    fun stories(author: String) = "community/stories/$author"
    fun user(id: String) = "community/user/$id"
    const val PROFILE_EDIT = "community/edit"
    const val NOTIFICATIONS = "community/notifications"
    const val ADMIN = "community/admin"
    const val COMMUNITY_SEARCH = "community/search"
    const val COMMUNITY_FEED = "community/feed"
    const val COMMUNITY_PROFILE = "community/me"
    const val COMMUNITY_RULES = "community/rules"
    fun comments(id: Long) = "community/comments/$id"
    const val INBOX = "community/inbox"
    fun chat(id: String) = "community/chat/$id"
    const val LEARN_PROFILE = "learn/profile"
    fun course(id: String) = "learn/course/$id"
    fun read(id: String, ch: String) = "learn/read/$id/$ch"
    fun quiz(id: String, ch: String) = "learn/quiz/$id/$ch"
    fun exam(id: String) = "learn/exam/$id"
    fun project(id: String) = "learn/project/$id"
    fun certificate(id: String) = "learn/cert/$id"
    fun search(id: String) = "learn/search/$id"
}

/** The four main tabs share a bottom bar (neon design). */
@Composable
private fun Tabbed(selected: MainTab, onSelect: (MainTab) -> Unit, content: @Composable () -> Unit) {
    NeonBackground {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) { content() }
            NeonBottomBar(selected, onSelect)
        }
    }
}

@Composable
fun AppNavigation(onboardingDone: Boolean, openUpdate: Boolean = false, openRoute: String? = null, nav: NavHostController = rememberNavController()) {
    val vm: ProtectionViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val growthVm: GrowthViewModel = viewModel()
    val growth by growthVm.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refresh(); growthVm.refresh() }

    val back: () -> Unit = { nav.popBackStack() }
    fun go(route: String): () -> Unit = { nav.navigate(route) { launchSingleTop = true } }
    val selectTab: (MainTab) -> Unit = { tab ->
        val route = when (tab) {
            MainTab.HOME -> Routes.DASHBOARD
            MainTab.REELS -> Routes.REELS
            MainTab.STATS -> Routes.STATS
            MainTab.DEVELOPMENT -> Routes.DEVELOPMENT
            MainTab.SETTINGS -> Routes.SETTINGS
        }
        nav.navigate(route) { popUpTo(Routes.DASHBOARD); launchSingleTop = true }
    }
    val communityVm: com.seventeenpi.feature.community.CommunityViewModel = viewModel()
    val community by communityVm.state.collectAsStateWithLifecycle()
    val communityNav = com.seventeenpi.feature.community.CommunityNav(
        create = { kind -> nav.navigate(Routes.create(kind)) { launchSingleTop = true } },
        createStory = go(Routes.STORY_CREATE),
        stories = { a -> nav.navigate(Routes.stories(a)) { launchSingleTop = true } },
        comments = { id -> nav.navigate(Routes.comments(id)) { launchSingleTop = true } },
        search = go(Routes.COMMUNITY_SEARCH),
        user = { id -> nav.navigate(Routes.user(id)) { launchSingleTop = true } },
        editProfile = go(Routes.PROFILE_EDIT),
        notifications = go(Routes.NOTIFICATIONS),
        admin = go(Routes.ADMIN),
        rules = go(Routes.COMMUNITY_RULES),
        protection = go(Routes.PROTECTION),
        settings = { selectTab(MainTab.SETTINGS) },
        back = back,
        inbox = go(Routes.INBOX),
        chat = { id -> nav.navigate(Routes.chat(id)) { launchSingleTop = true } },
    )
    val lifeVm: com.seventeenpi.feature.growth.life.LifeViewModel = viewModel()
    val growthNav = GrowthNav(go(Routes.LEARN), go(Routes.GOALS), go(Routes.MIND), go(Routes.PRODUCTIVITY)) { key -> nav.navigate("life/$key") { launchSingleTop = true } }
    val learnVm: com.seventeenpi.feature.learn.LearnViewModel = viewModel()
    val learn by learnVm.state.collectAsStateWithLifecycle()
    val learnNav = com.seventeenpi.feature.learn.LearnNav(
        back = back,
        course = { id -> nav.navigate(Routes.course(id)) { launchSingleTop = true } },
        read = { id, ch -> nav.navigate(Routes.read(id, ch)) { launchSingleTop = true } },
        quiz = { id, ch -> nav.navigate(Routes.quiz(id, ch)) { launchSingleTop = true } },
        exam = { id -> nav.navigate(Routes.exam(id)) { launchSingleTop = true } },
        project = { id -> nav.navigate(Routes.project(id)) { launchSingleTop = true } },
        certificate = { id -> nav.navigate(Routes.certificate(id)) { launchSingleTop = true } },
        profile = go(Routes.LEARN_PROFILE),
        search = { id -> nav.navigate(Routes.search(id)) { launchSingleTop = true } },
    )

    NavHost(
        navController = nav,
        startDestination = Routes.SPLASH,
        enterTransition = { slideInHorizontally(tween(280)) { it / 6 } + fadeIn(tween(280)) },
        exitTransition = { fadeOut(tween(180)) },
        popEnterTransition = { fadeIn(tween(220)) },
        popExitTransition = { slideOutHorizontally(tween(260)) { it / 6 } + fadeOut(tween(220)) },
    ) {
        composable(Routes.SPLASH) {
            SplashScreen {
                nav.navigate(if (onboardingDone) Routes.DASHBOARD else Routes.WELCOME) {
                    popUpTo(Routes.SPLASH) { inclusive = true }
                }
                if (onboardingDone && openUpdate) nav.navigate(Routes.UPDATE)
                if (onboardingDone && openRoute != null && isOpenableRoute(openRoute)) runCatching { nav.navigate(openRoute) }
            }
        }
        composable(Routes.WELCOME) { WelcomeScreen(go(Routes.PERMISSION_EXPLAIN)) }
        composable(Routes.PERMISSION_EXPLAIN) {
            PermissionExplanationScreen {
                vm.completeOnboarding()
                vm.refresh()
                nav.navigate(Routes.DASHBOARD) { popUpTo(0) { inclusive = true } }
            }
        }
        composable(Routes.DASHBOARD) {
            val d by lifeVm.data.collectAsStateWithLifecycle()
            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { lifeVm.refresh() }
            Tabbed(MainTab.HOME, selectTab) {
                com.seventeenpi.feature.home.HomeScreen(
                    d, state.settings.schedules, com.seventeenpi.feature.dashboard.warnings(state),
                    com.seventeenpi.feature.home.HomeNav(
                        premium = go(Routes.SUBSCRIPTION), alerts = go(Routes.PROTECTION), focus = go(Routes.PRODUCTIVITY),
                        plan = { nav.navigate("life/productivity") }, progress = { nav.navigate("life/analytics") },
                        allCategories = { selectTab(MainTab.DEVELOPMENT) }, category = { k -> nav.navigate("life/$k") },
                        community = go(Routes.COMMUNITY_FEED),
                        blockApps = go(Routes.BLOCKED_APPS), blockWebsites = go(Routes.WEBSITES), shorts = go(Routes.ACTIVATION),
                        blockImages = go(Routes.ACTIVATION), moreTools = go(Routes.PROTECTION),
                    ),
                )
            }
        }
        composable(Routes.COMMUNITY_FEED) {
            Tabbed(MainTab.HOME, selectTab) {
                com.seventeenpi.feature.community.CommunityHomeScreen(
                    community, communityVm,
                    protectionActive = com.seventeenpi.feature.dashboard.activeLayers(state),
                    warnings = com.seventeenpi.feature.dashboard.warnings(state),
                    nav = communityNav,
                )
            }
        }
        composable(Routes.REELS) { Tabbed(MainTab.REELS, selectTab) { com.seventeenpi.feature.community.ReelsScreen(community, communityVm, communityNav) } }
        composable(Routes.POST_CREATE, arguments = listOf(androidx.navigation.navArgument("kind") { type = androidx.navigation.NavType.StringType; defaultValue = "post" })) { e -> com.seventeenpi.feature.community.CreatePostScreen(community, communityVm, e.arguments?.getString("kind") ?: "post", back) }
        composable(Routes.STORY_CREATE) { com.seventeenpi.feature.community.CreateStoryScreen(community, communityVm, back) }
        composable("community/stories/{author}") { e -> com.seventeenpi.feature.community.StoryViewerScreen(community, communityVm, e.arguments?.getString("author") ?: "", back) }
        composable("community/user/{id}") { e -> com.seventeenpi.feature.community.UserProfileScreen(community, communityVm, e.arguments?.getString("id") ?: "", communityNav) }
        composable(Routes.PROFILE_EDIT) { com.seventeenpi.feature.community.EditProfileScreen(community, communityVm, back) }
        composable(Routes.NOTIFICATIONS) { com.seventeenpi.feature.community.NotificationsScreen(community, communityVm, communityNav) }
        composable(Routes.ADMIN) { com.seventeenpi.feature.community.AdminScreen(community, communityVm, communityNav) }
        composable(Routes.COMMUNITY_SEARCH) { com.seventeenpi.feature.community.SearchScreen(community, communityVm, communityNav) }
        composable(Routes.COMMUNITY_PROFILE) {
            val id = community.me?.id
            if (id != null) com.seventeenpi.feature.community.UserProfileScreen(community, communityVm, id, communityNav)
            else com.seventeenpi.feature.community.CommunityRulesScreen(back)
        }
        composable(Routes.INBOX) { com.seventeenpi.feature.talk.InboxScreen(community, communityVm, communityNav) }
        composable("community/chat/{id}") { e -> com.seventeenpi.feature.talk.ChatScreen(community, communityVm, e.arguments?.getString("id") ?: "", communityNav) }
        composable(Routes.COMMUNITY_RULES) { com.seventeenpi.feature.community.CommunityRulesScreen(back) }
        composable("community/comments/{id}") { e -> com.seventeenpi.feature.community.CommentsScreen(community, communityVm, e.arguments?.getString("id")?.toLongOrNull() ?: 0L, communityNav) }
        composable(Routes.PROTECTION) {
            Tabbed(MainTab.HOME, selectTab) { DashboardScreen(
                state,
                DashboardNav(
                    activation = go(Routes.ACTIVATION),
                    aiStatus = go(Routes.AI),
                    websites = go(Routes.WEBSITES),
                    statistics = go(Routes.STATS),
                    device = go(Routes.DEVICE),
                    permissions = go(Routes.PERMISSIONS),
                    media = go(Routes.MEDIA),
                    settings = { selectTab(MainTab.SETTINGS) },
                    development = { selectTab(MainTab.DEVELOPMENT) },
                    skills = go(Routes.LEARN),
                    goals = go(Routes.GOALS),
                    mind = go(Routes.MIND),
                    productivity = go(Routes.PRODUCTIVITY),
                    update = go(Routes.UPDATE),
                    privateDns = go(Routes.PRIVATE_DNS),
                ),
                vm, growth,
            ) }
        }
        composable(Routes.DEVELOPMENT) { Tabbed(MainTab.DEVELOPMENT, selectTab) { DevelopmentScreen(growthVm, growthNav, lifeVm = lifeVm) } }
        composable("life/{page}") { e ->
            LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { lifeVm.refresh(); growthVm.refresh() }
            val d by lifeVm.data.collectAsStateWithLifecycle()
            val g by growthVm.state.collectAsStateWithLifecycle()
            fun open(p: String): () -> Unit = { nav.navigate("life/$p") { launchSingleTop = true } }
            val lesson: (String) -> Unit = { k -> nav.navigate("life/lesson:$k") { launchSingleTop = true } }
            val page = e.arguments?.getString("page").orEmpty()
            val L = com.seventeenpi.feature.growth.life.Life
            when {
                page.startsWith("lesson:") -> L.lesson(page.removePrefix("lesson:"), back)
                page.startsWith("session:") -> L.session(page.removePrefix("session:"), d, lifeVm, back)
                page.startsWith("workout:") -> L.workout(page.removePrefix("workout:"), d, lifeVm, back)
                page == "mind" -> L.mind(d, lifeVm, back, go(Routes.MIND), { k -> nav.navigate("life/session:$k") }, open("memory"), open("journal"), go(Routes.SUPPORT_CHAT), lesson)
                page == "memory" -> L.memory(d, back)
                page == "fitness" -> L.fitness(d, lifeVm, back) { k -> nav.navigate("life/workout:$k") }
                page == "learning" -> L.learning(d, lifeVm, back, go(Routes.LEARN), go(Routes.SKILLS), lesson)
                page == "career" -> L.career(d, lifeVm, back, lesson, go(Routes.LEARN))
                page == "productivity" -> L.productivity(d, lifeVm, back, go(Routes.PRODUCTIVITY))
                page == "habits" -> L.habits(d, lifeVm, back)
                page == "goals" -> L.goals(d, lifeVm, back, go(Routes.GOALS), lesson)
                page == "money" -> L.money(d, lifeVm, back, lesson)
                page == "relationships" -> L.people(false, d, lifeVm, back, lesson, open("journal"), open("challenges"))
                page == "character" -> L.people(true, d, lifeVm, back, lesson, open("journal"), open("challenges"))
                page == "coach" -> L.coach(d, lifeVm, back, go(Routes.COMMUNITY_PROFILE))
                page == "journal" -> L.journal(d, lifeVm, back)
                page == "challenges" -> L.challenges(d, lifeVm, back)
                page == "analytics" -> L.analytics(d, g.week.goals.completionPercent, back)
                page == "settings" -> L.settings(d, lifeVm, back)
                page in setOf("self", "communication", "spiritual", "creativity") -> L.area(page, d, back, lesson, open("journal"))
                else -> L.lesson("", back)
            }
        }
        composable(Routes.SKILLS) { SkillsScreen(growthVm, back) }
        composable(Routes.LEARN) { com.seventeenpi.feature.learn.LibraryScreen(learn, learnVm, learnNav) }
        composable(Routes.LEARN_PROFILE) { com.seventeenpi.feature.learn.LearnProfileScreen(learn, learnVm, learnNav) }
        composable("learn/course/{id}") { e -> com.seventeenpi.feature.learn.CourseScreen(learn, learnVm, e.arguments?.getString("id").orEmpty(), learnNav) }
        composable("learn/search/{id}") { e -> com.seventeenpi.feature.learn.CourseSearchScreen(learn, e.arguments?.getString("id").orEmpty(), learnNav) }
        composable("learn/read/{id}/{ch}") { e ->
            val id = e.arguments?.getString("id").orEmpty()
            val ch = e.arguments?.getString("ch").orEmpty()
            com.seventeenpi.feature.learn.ReaderScreen(learn, learnVm, id, ch, learnNav) { other ->
                nav.popBackStack(); nav.navigate(Routes.read(id, other))
            }
        }
        composable("learn/quiz/{id}/{ch}") { e ->
            val id = e.arguments?.getString("id").orEmpty()
            val ch = e.arguments?.getString("ch").orEmpty()
            com.seventeenpi.feature.learn.QuizScreen(learn, id, ch, learnNav, onResult = { p -> learnVm.quizResult(id, ch, p); if (p >= com.seventeenpi.engine.learn.Learning.PASS_PERCENT) learnVm.setCompleted(id, ch, true) },
                onNextChapter = { next -> nav.popBackStack(); nav.popBackStack(); nav.navigate(Routes.read(id, next)) })
        }
        composable("learn/exam/{id}") { e ->
            val id = e.arguments?.getString("id").orEmpty()
            com.seventeenpi.feature.learn.QuizScreen(learn, id, null, learnNav, onResult = { p -> learnVm.examResult(id, p) })
        }
        composable("learn/project/{id}") { e -> com.seventeenpi.feature.learn.ProjectScreen(learn, learnVm, e.arguments?.getString("id").orEmpty(), learnNav) }
        composable("learn/cert/{id}") { e -> com.seventeenpi.feature.learn.CertificateScreen(learn, learnVm, e.arguments?.getString("id").orEmpty(), learnNav) }
        composable(Routes.GOALS) { GoalsScreen(growthVm, back) }
        composable(Routes.MIND) { MindScreen(growthVm, back, go(Routes.SUPPORT_CHAT)) }
        composable(Routes.SUPPORT_CHAT) { com.seventeenpi.feature.growth.SupportChatScreen(back, go(Routes.COMMUNITY_PROFILE)) }
        composable(Routes.PRODUCTIVITY) { ProductivityScreen(growthVm, back) }
        composable(Routes.SUBSCRIPTION) { com.seventeenpi.feature.settings.SubscriptionScreen(state, back) }
        composable(Routes.UPDATE) { com.seventeenpi.feature.settings.UpdateScreen(state, back) }
        composable(Routes.PERMISSIONS) { PermissionManagerScreen(state, vm, back) }
        composable(Routes.ACTIVATION) { ActivationScreen(state, vm, back, go(Routes.PERMISSIONS), go(Routes.VPN_PRIVACY), go(Routes.PRIVATE_DNS), go(Routes.LOCK_CONSENT), go(Routes.SCHEDULES), go(Routes.BLOCKED_APPS), go(Routes.BUDDY)) }
        composable(Routes.BUDDY) { com.seventeenpi.feature.protection.BuddyScreen(back, go(Routes.COMMUNITY_PROFILE)) }
        composable(Routes.BLOCKED_APPS) { com.seventeenpi.feature.protection.BlockedAppsScreen(state, vm, back, go(Routes.APP_LIMITS)) }
        composable(Routes.SCREEN_TIME) { com.seventeenpi.feature.protection.apps.ScreenTimeScreen(back) { pkg -> nav.navigate(Routes.APP_LIMITS + "?pkg=" + pkg) } }
        composable(Routes.APP_LIMITS + "?pkg={pkg}", arguments = listOf(androidx.navigation.navArgument("pkg") { type = androidx.navigation.NavType.StringType; nullable = true; defaultValue = null })) { e ->
            com.seventeenpi.feature.protection.apps.AppLimitsScreen(state, vm, back, e.arguments?.getString("pkg"))
        }
        composable(Routes.SCHEDULES) { com.seventeenpi.feature.protection.ScheduleScreen(state, vm, back) }
        composable(Routes.LOCK_CONSENT) { com.seventeenpi.feature.protection.LockConsentScreen(state, vm, back, go(Routes.PRIVATE_DNS)) }
        composable(Routes.PRIVATE_DNS) { com.seventeenpi.feature.protection.PrivateDnsScreen(state, vm, back) }
        composable(Routes.AI) { AiStatusScreen(state, vm, back) }
        composable(Routes.WEBSITES) { BlockedWebsitesScreen(state, vm, back) }
        composable(Routes.STATS) { Tabbed(MainTab.STATS, selectTab) { StatisticsScreen(state, vm, back, go(Routes.SCREEN_TIME)) } }
        composable(Routes.DEVICE) { DeviceStatusScreen(state, back, go(Routes.BATTERY)) }
        composable(Routes.BATTERY) { BatteryGuideScreen(state, back) }
        composable(Routes.PRIVACY) { PrivacyCenterScreen(state, vm, back, go(Routes.VPN_PRIVACY)) }
        composable(Routes.VPN_PRIVACY) { com.seventeenpi.feature.protection.VpnPrivacyScreen(state, back, go(Routes.SETTINGS)) }
        composable(Routes.SETTINGS) {
            Tabbed(MainTab.SETTINGS, selectTab) { SettingsScreen(
                state, vm,
                SettingsNav(
                    community = go(Routes.COMMUNITY_PROFILE),
                    protection = go(Routes.ACTIVATION),
                    permissions = go(Routes.PERMISSIONS),
                    ai = go(Routes.AI),
                    device = go(Routes.DEVICE),
                    battery = go(Routes.BATTERY),
                    privacy = go(Routes.PRIVACY),
                    about = go(Routes.ABOUT),
                    updates = go(Routes.UPDATE),
                    subscription = go(Routes.SUBSCRIPTION),
                ),
                back,
            ) }
        }
        composable(Routes.ABOUT) { AboutScreen(back) }
        composable(Routes.MEDIA) { MediaScreen(back) }
    }
}


/** MainActivity is started by the launcher and so by any app: only the screens our widget and SOS open may be asked for. */
internal fun isOpenableRoute(r: String): Boolean =
    r == Routes.SUPPORT_CHAT || Regex("""community/chat/[0-9a-f-]{36}""").matches(r) || Regex("""life/[a-z]+(:[a-z0-9_-]{1,40})?""").matches(r)
