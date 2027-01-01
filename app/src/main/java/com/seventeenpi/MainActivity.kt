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
import com.razorpay.PaymentData
import com.razorpay.PaymentResultWithDataListener
import com.seventeenpi.core.billing.SubscriptionCheckout
import com.seventeenpi.ui.navigation.AppNavigation
import com.seventeenpi.ui.theme.SeventeenPiTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity(), PaymentResultWithDataListener {

    private var ready = false
    private var onboardingDone = false

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        com.seventeenpi.ui.components.Appearance.load(this)

        // Keep the system splash until settings are read, so the right first screen is chosen.
        splash.setKeepOnScreenCondition { !ready }
        lifecycleScope.launch {
            onboardingDone = container.settings.current().onboardingDone
            ready = true
            setContent {
                SeventeenPiTheme {
                    val done by remember { mutableStateOf(onboardingDone) }
                    val light = com.seventeenpi.ui.components.Appearance.light
                    androidx.compose.runtime.SideEffect {
                        androidx.core.view.WindowCompat.getInsetsController(window, window.decorView).apply {
                            isAppearanceLightStatusBars = light; isAppearanceLightNavigationBars = light
                        }
                    }
                    val dir = if (com.seventeenpi.ui.components.Appearance.rtl) androidx.compose.ui.unit.LayoutDirection.Rtl else androidx.compose.ui.unit.LayoutDirection.Ltr
                    androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalLayoutDirection provides dir) {
                        AppNavigation(
                            onboardingDone = done,
                            openUpdate = intent?.getBooleanExtra(com.seventeenpi.core.update.UpdateWorker.EXTRA_OPEN_UPDATE, false) == true,
                            openRoute = intent?.getStringExtra(EXTRA_ROUTE),
                        )
                    }
                }
            }
        }
    }

    // Razorpay checkout results; checked again by the 17π server before anything is unlocked.
    override fun onPaymentSuccess(paymentId: String?, data: PaymentData?) = SubscriptionCheckout.onSuccess(data)
    override fun onPaymentError(code: Int, description: String?, data: PaymentData?) = SubscriptionCheckout.onError(code, description)

    companion object {
        /** Open 17π directly at this route (used by SOS, the widget and notifications). */
        const val EXTRA_ROUTE = "open_route"
    }
}
