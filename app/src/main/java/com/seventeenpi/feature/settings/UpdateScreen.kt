package com.seventeenpi.feature.settings

import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.seventeenpi.BuildConfig
import com.seventeenpi.container
import com.seventeenpi.core.update.UpdateStatus
import com.seventeenpi.engine.update.UpdateRules
import com.seventeenpi.feature.dashboard.ProtectionUiState
import com.seventeenpi.ui.components.Note
import com.seventeenpi.ui.components.PiCard
import com.seventeenpi.ui.components.PiScaffold
import com.seventeenpi.ui.components.PrimaryButton
import com.seventeenpi.ui.components.SecondaryButton
import com.seventeenpi.ui.components.SectionLabel
import com.seventeenpi.ui.components.ToggleRow
import kotlinx.coroutines.launch

/** App updates: check, download (verified), then Android's installer asks the user. Data is kept. */
@Composable
fun UpdateScreen(state: ProtectionUiState, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val c = ctx.container
    val updater = c.updater
    val status by updater.status.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { if (updater.enabled && status is UpdateStatus.Idle) updater.check() }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { updater.recheckPermission() }

    PiScaffold("App updates", onBack) {
        PiCard {
            Text("Installed version: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
            when (val s = status) {
                UpdateStatus.Idle, UpdateStatus.Checking -> { Note("Checking for updates…"); LinearProgressIndicator(Modifier.fillMaxWidth()) }
                UpdateStatus.UpToDate -> Note("You have the latest version.")
                is UpdateStatus.Available -> {
                    Text("Version ${s.manifest.versionName} is available.")
                    if (s.manifest.notes.isNotBlank()) Note(s.manifest.notes)
                    PrimaryButton("Update Now", Modifier.fillMaxWidth()) { scope.launch { updater.download(s.manifest) } }
                }
                is UpdateStatus.Downloading -> {
                    Note("Downloading ${s.manifest.versionName}… ${s.percent}%")
                    LinearProgressIndicator({ s.percent / 100f }, Modifier.fillMaxWidth())
                }
                is UpdateStatus.NeedsInstallPermission -> {
                    Note("Downloaded and verified. Android needs your permission once to let 17π install its own updates.")
                    PrimaryButton("Allow in Android settings", Modifier.fillMaxWidth()) { ctx.startActivity(updater.installPermissionIntent()) }
                }
                is UpdateStatus.Ready -> {
                    Note("Downloaded and verified (checksum and signature match). Android will now ask you to confirm. Your data and settings stay.")
                    PrimaryButton("Install ${s.manifest.versionName}", Modifier.fillMaxWidth()) { updater.install(s.file) }
                }
                is UpdateStatus.Failed -> {
                    Note(s.message, warn = true)
                    if (updater.enabled) SecondaryButton("Try again", Modifier.fillMaxWidth()) { scope.launch { updater.check() } }
                }
            }
            if (updater.enabled && (status is UpdateStatus.UpToDate || status is UpdateStatus.Failed)) {
                SecondaryButton("Check again", Modifier.fillMaxWidth()) { scope.launch { updater.check() } }
            }
        }
        SectionLabel("Automatic checks")
        PiCard {
            ToggleRow("Check once a day", "Shows a notification when a new version is out. Only GitHub is contacted; nothing about you is sent.", state.settings.autoUpdateCheck, enabled = updater.enabled) {
                scope.launch { c.settings.setAutoUpdateCheck(it) }
            }
        }
        SectionLabel("How updates are kept safe")
        PiCard {
            Note("• Only official 17π releases on GitHub are downloaded, over HTTPS.")
            Note("• The file's checksum must match, and it must be signed with the same key as this app.")
            Note("• Android shows its own install screen; nothing installs without your OK.")
            Note("• Updating keeps your statistics, settings, goals and progress.")
            Note("Download link: ${UpdateRules.PERMANENT_APK_URL}")
            if (!updater.enabled) Note("This is a test build, which does not update itself. Install the released app for updates.", warn = true)
        }
    }
}
