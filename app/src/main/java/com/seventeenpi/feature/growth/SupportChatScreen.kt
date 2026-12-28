package com.seventeenpi.feature.growth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.seventeenpi.container
import com.seventeenpi.core.community.Supabase
import com.seventeenpi.engine.CrisisCheck
import com.seventeenpi.ui.components.Note
import com.seventeenpi.ui.components.PiCard
import com.seventeenpi.ui.components.PiScaffold
import com.seventeenpi.ui.components.PrimaryButton
import kotlinx.coroutines.launch

/** 17π Saathi: a supportive AI chat. The conversation lives only on this screen (gone when you leave). */
@Composable
fun SupportChatScreen(onBack: () -> Unit, onCommunity: () -> Unit) {
    val community = LocalContext.current.container.community
    val scope = rememberCoroutineScope()
    val turns = remember { mutableStateListOf<Pair<Boolean, String>>() }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf<String?>(null) }
    var crisis by remember { mutableStateOf(false) }

    PiScaffold("17π Saathi", onBack) {
        PiCard {
            Note("An AI that listens and suggests small steps when an urge or a hard moment comes. It is not a therapist or doctor. Your chat is not saved: it is gone when you leave this screen.")
            Note("Ye AI hai, doctor ya therapist nahi. Chat save nahi hoti.")
        }
        if (crisis) PiCard {
            Note("If you might hurt yourself, please get help now: ${CrisisCheck.HELP}. Talk to someone you trust. Aap akele nahi ho.", warn = true)
        }
        if (!community.isSignedIn()) {
            PiCard {
                Note("Sign in to the 17π community to use the chat (it keeps the service fair for everyone).", warn = true)
                PrimaryButton("Open community", onClick = onCommunity)
            }
            return@PiScaffold
        }
        turns.forEach { (mine, text) ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                Box(
                    Modifier.widthIn(max = 300.dp).background(
                        if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        RoundedCornerShape(16.dp),
                    ).padding(12.dp),
                ) { Text(text, style = MaterialTheme.typography.bodyMedium) }
            }
        }
        if (busy) Note("Saathi is writing…")
        problem?.let { PiCard { Note(it, warn = true) } }
        OutlinedTextField(input, { input = it.take(2000) }, label = { Text("Write how you feel…") }, modifier = Modifier.fillMaxWidth())
        PrimaryButton("Send", enabled = input.isNotBlank() && !busy) {
            val text = input.trim(); input = ""
            if (CrisisCheck.needsHelp(text)) crisis = true
            turns += true to text
            busy = true; problem = null
            scope.launch {
                runCatching { community.supportChat(turns.toList()) }
                    .onSuccess { turns += false to it }
                    .onFailure { e ->
                        problem = when ((e as? Supabase.ApiException)?.status) {
                            503, 404 -> "The AI chat is not switched on yet by 17π. Meanwhile try the breathing exercise on the previous screen."
                            429 -> "You reached today's chat limit. It opens again tomorrow."
                            401 -> "Please sign in to the community again."
                            else -> "Could not reach Saathi. Check the internet and try again."
                        }
                    }
                busy = false
            }
        }
    }
}
