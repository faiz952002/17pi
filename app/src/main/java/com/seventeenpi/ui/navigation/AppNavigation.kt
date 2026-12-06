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
    const val DEVICE = "device"
    const val BATTERY = "battery"
    const val PRIVACY = "privacy"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
    const val MEDIA = "media"
}

@Composable
fun AppNavigation(onboardingDone: Boolean, nav: NavHostController = rememberNavController()) {
    val vm: ProtectionViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.refresh() }

    val back: () -> Unit = { nav.popBackStack() }
    fun go(route: String): () -> Unit = { nav.navigate(route) { launchSingleTop = true } }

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
            DashboardScreen(
                state,
                DashboardNav(
                    activation = go(Routes.ACTIVATION),
                    aiStatus = go(Routes.AI),
                    websites = go(Routes.WEBSITES),
                    statistics = go(Routes.STATS),
                    device = go(Routes.DEVICE),
                    permissions = go(Routes.PERMISSIONS),
                    media = go(Routes.MEDIA),
                    settings = go(Routes.SETTINGS),
                ),
            )
        }
        composable(Routes.PERMISSIONS) { PermissionManagerScreen(state, vm, back) }
        composable(Routes.ACTIVATION) { ActivationScreen(state, vm, back, go(Routes.PERMISSIONS)) }
        composable(Routes.AI) { AiStatusScreen(state, vm, back) }
        composable(Routes.WEBSITES) { BlockedWebsitesScreen(state, vm, back) }
        composable(Routes.STATS) { StatisticsScreen(state, vm, back) }
        composable(Routes.DEVICE) { DeviceStatusScreen(state, back, go(Routes.BATTERY)) }
        composable(Routes.BATTERY) { BatteryGuideScreen(state, back) }
        composable(Routes.PRIVACY) { PrivacyCenterScreen(state, vm, back) }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                state, vm,
                SettingsNav(
                    protection = go(Routes.ACTIVATION),
                    permissions = go(Routes.PERMISSIONS),
                    ai = go(Routes.AI),
                    device = go(Routes.DEVICE),
                    battery = go(Routes.BATTERY),
                    privacy = go(Routes.PRIVACY),
                    about = go(Routes.ABOUT),
                ),
                back,
            )
        }
        composable(Routes.ABOUT) { AboutScreen(back) }
        composable(Routes.MEDIA) { MediaScreen(back) }
    }
}
