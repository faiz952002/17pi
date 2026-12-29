package com.seventeenpi.feature.growth.life

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.seventeenpi.ui.components.GradientButton
import com.seventeenpi.ui.components.Neon

/**
 * Journal lock with the phone's own fingerprint, face or screen lock (Android shows the prompt; 17π never sees it).
 * Stays open for 2 minutes after leaving the journal, so the date picker and back-and-forth work.
 */
object JournalLock {
    private const val GRACE_MS = 2 * 60_000L
    @Volatile private var unlockedUntil = 0L

    fun canLock(ctx: Context): Boolean = ctx.getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true
    fun isOpen(): Boolean = System.currentTimeMillis() < unlockedUntil
    internal fun open() { unlockedUntil = Long.MAX_VALUE }
    internal fun leave() { if (unlockedUntil == Long.MAX_VALUE) unlockedUntil = System.currentTimeMillis() + GRACE_MS }
}

/** Shows [content] only after the person unlocks, when the lock is on. */
@Composable
fun LockedJournal(locked: Boolean, onBack: () -> Unit, content: @Composable () -> Unit) {
    val ctx = LocalContext.current
    var open by remember { mutableStateOf(!locked || JournalLock.isOpen() || !JournalLock.canLock(ctx)) }
    var error by remember { mutableStateOf<String?>(null) }
    val legacy = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == Activity.RESULT_OK) { JournalLock.open(); open = true } else error = "Not unlocked."
    }
    DisposableEffect(Unit) { onDispose { JournalLock.leave() } }
    if (open) { if (locked) JournalLock.open(); content(); return }
    fun ask() {
        error = null
        val km = ctx.getSystemService(KeyguardManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val p = BiometricPrompt.Builder(ctx).setTitle("Unlock your journal").setSubtitle("Use your fingerprint, face or screen lock")
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL).build()
            p.authenticate(CancellationSignal(), ctx.mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) { JournalLock.open(); open = true }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) { error = errString?.toString() ?: "Not unlocked." }
            })
        } else {
            @Suppress("DEPRECATION")
            val i = km?.createConfirmDeviceCredentialIntent("Unlock your journal", "Use your screen lock")
            if (i != null) legacy.launch(i) else { JournalLock.open(); open = true }
        }
    }
    com.seventeenpi.feature.growth.NeonPage("Daily Journal", onBack) {
        Card(Neon.Pink) {
            H("Your journal is locked")
            Body("Unlock with your fingerprint, face or screen lock.")
            GradientButton("Unlock") { ask() }
            error?.let { Small(it, Neon.Rose) }
        }
    }
}

