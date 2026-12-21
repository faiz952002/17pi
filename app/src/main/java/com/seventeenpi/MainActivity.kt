package com.seventeenpi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.lifecycleScope
import com.seventeenpi.ui.navigation.AppNavigation
import com.seventeenpi.ui.theme.SeventeenPiTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var ready = false
    private var onboardingDone = false

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Keep the system splash until settings are read, so the right first screen is chosen.
        splash.setKeepOnScreenCondition { !ready }
        lifecycleScope.launch {
            onboardingDone = container.settings.current().onboardingDone
            ready = true
            setContent {
                SeventeenPiTheme {
                    val done by remember { mutableStateOf(onboardingDone) }
                    AppNavigation(onboardingDone = done, openUpdate = intent?.getBooleanExtra(com.seventeenpi.core.update.UpdateWorker.EXTRA_OPEN_UPDATE, false) == true)
                }
            }
        }
    }
}
