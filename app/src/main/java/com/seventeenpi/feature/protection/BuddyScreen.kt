package com.seventeenpi.feature.protection

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.seventeenpi.container
import com.seventeenpi.core.community.BuddyLink
import com.seventeenpi.ui.components.Note
import com.seventeenpi.ui.components.PiCard
import com.seventeenpi.ui.components.PiScaffold
import com.seventeenpi.ui.components.PrimaryButton
import com.seventeenpi.ui.components.SectionLabel
import kotlinx.coroutines.launch

/** Accountability buddy: ask a 17π community member; once they accept, they get alerts (no site or app names). */
@Composable
fun BuddyScreen(onBack: () -> Unit, onCommunity: () -> Unit) {
    val community = LocalContext.current.container.community
    val scope = rememberCoroutineScope()
    var links by remember { mutableStateOf<List<BuddyLink>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var input by remember { mutableStateOf("") }
    var reload by remember { mutableIntStateOf(0) }
    val signedIn = community.isSignedIn()
    LaunchedEffect(reload, signedIn) {
        if (signedIn) runCatching { community.buddies() }.onSuccess { links = it; error = null }.onFailure { error = it.message ?: "Could not load" }
    }
    fun act(block: suspend () -> Unit) = scope.launch {
        runCatching { block() }.onSuccess { reload++ }.onFailure { error = it.message ?: "Something went wrong" }
    }

    PiScaffold("Accountability buddy", onBack) {
        PiCard {
            Note("Your buddy gets an alert in the 17π community when you turn off a protection, ask to unlock, or try to open blocked content several times in a day. They see only what happened, never which website, app or picture.")
            Note("Aapke buddy ko sirf ye pata chalega ki kya hua (jaise protection band kiya). Kaunsi website, app ya photo, ye kabhi nahi.")
        }
        if (!signedIn) {
            PiCard {
                Note("Both of you need a 17π community account. Sign in first, then come back.", warn = true)
                PrimaryButton("Open community", onClick = onCommunity)
            }
            return@PiScaffold
        }
        error?.let { PiCard { Note(it, warn = true) } }
        val all = links.orEmpty()
        SectionLabel("My buddies (up to 3)")
        PiCard {
            OutlinedTextField(input, { input = it }, label = { Text("Buddy's username, e.g. @friend") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            PrimaryButton("Send request", enabled = input.isNotBlank()) { val u = input; input = ""; act { community.requestBuddy(u) } }
            all.filter { it.mine }.forEach { l ->
                LinkRow(l, if (l.accepted) "Gets your alerts" else "Waiting for them to accept") { TextButton(onClick = { act { community.endBuddy(l) } }) { Text("Remove") } }
            }
            if (all.none { it.mine }) Note("No buddy yet.")
        }
        val theirs = all.filter { !it.mine }
        if (theirs.isNotEmpty()) {
            SectionLabel("People who chose you")
            PiCard {
                theirs.forEach { l ->
                    LinkRow(l, if (l.accepted) "You get their alerts" else "Wants you as their buddy") {
                        Row {
                            if (!l.accepted) TextButton(onClick = { act { community.acceptBuddy(l.owner) } }) { Text("Accept") }
                            TextButton(onClick = { act { community.endBuddy(l) } }) { Text(if (l.accepted) "Stop" else "Decline") }
                        }
                    }
                }
            }
        }
        Note("Alerts appear in Community → Notifications. Either of you can end it at any time.")
    }
}

@Composable
private fun LinkRow(l: BuddyLink, status: String, actions: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
        Column(Modifier.weight(1f)) {
            Text(l.displayName.ifBlank { l.username }, style = MaterialTheme.typography.titleSmall)
            Text("@${l.username} · $status", style = MaterialTheme.typography.bodySmall)
        }
        actions()
    }
}
