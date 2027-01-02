package com.seventeenpi.feature.onboarding

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import com.seventeenpi.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.seventeenpi.core.permissions.PermissionKind
import com.seventeenpi.ui.components.Note
import com.seventeenpi.ui.components.PiCard
import com.seventeenpi.ui.components.PiLogo
import com.seventeenpi.ui.components.PiScaffold
import com.seventeenpi.ui.components.PrimaryButton
import com.seventeenpi.ui.components.SecondaryButton

/** 1. Splash — short animated logo after the system splash. */
@Composable
fun SplashScreen(onDone: () -> Unit) {
    val scale = remember { Animatable(0.85f) }
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        alpha.animateTo(1f, tween(450))
        scale.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
        kotlinx.coroutines.delay(350)
        onDone()
    }
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.alpha(alpha.value).scale(scale.value)) {
            PiLogo(112.dp)
            Spacer(Modifier.height(12.dp))
            Text("17π", style = MaterialTheme.typography.displaySmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}

/** 2. Welcome. */
@Composable
fun WelcomeScreen(onContinue: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
            .statusBarsPadding().navigationBarsPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            PiLogo(96.dp)
            Text("Welcome to 17π", style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onBackground)
            Text(
                "Block explicit content. Blur inappropriate content. Keep normal internet free.",
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(8.dp))
            PiCard {
                Text("Permission first", style = MaterialTheme.typography.titleMedium)
                Note("Nothing starts until you switch it on, and every Android permission is explained before it is requested.")
                Text("Privacy always", style = MaterialTheme.typography.titleMedium)
                Note("AI analysis runs on this phone. No photos, videos, screens or browsing history are uploaded.")
                Text("Honest protection", style = MaterialTheme.typography.titleMedium)
                Note("17π shows exactly what each layer can and cannot cover on your device.")
            }
        }
        PrimaryButton("Get started", onClick = onContinue)
    }
}

/** 3. Permission explanation — read before anything is requested. */
@Composable
fun PermissionExplanationScreen(onFinish: () -> Unit) {
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onFinish() }
    PiScaffold("Before you start") {
        Note("17π asks for a permission only when you turn on the feature that needs it. Here is everything it may ask for, and why.")
        PermissionKind.entries.forEach { k ->
            PiCard {
                Text(k.title, style = MaterialTheme.typography.titleMedium)
                Note(k.why)
                Note("Used by: ${k.usedBy}")
            }
        }
        PiCard {
            Text("Never requested", style = MaterialTheme.typography.titleMedium)
            Note("Contacts, SMS, location, passwords, or device-admin control. Camera and microphone are asked for only when you make or answer a call.")
        }
        if (Build.VERSION.SDK_INT >= 33) {
            PrimaryButton("Allow notifications and continue") { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
            SecondaryButton("Continue without notifications", onClick = onFinish)
        } else {
            PrimaryButton("Continue", onClick = onFinish)
        }
    }
}
