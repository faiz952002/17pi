package com.seventeenpi.feature.protection.media

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.seventeenpi.data.repositories.MediaItem
import com.seventeenpi.engine.ProtectionLevel
import com.seventeenpi.ui.components.Note
import com.seventeenpi.ui.components.PiCard
import com.seventeenpi.ui.components.PiScaffold
import com.seventeenpi.ui.components.PrimaryButton
import com.seventeenpi.ui.theme.PiColors
import java.text.DateFormat
import java.util.Date

/** Module D — Local Media Protection: scan items the user picks; view them through 17π's protected viewer. */
@Composable
fun MediaScreen(onBack: () -> Unit, vm: MediaViewModel = viewModel()) {
    val items by vm.items.collectAsStateWithLifecycle()
    val progress by vm.progress.collectAsStateWithLifecycle()
    val message by vm.message.collectAsStateWithLifecycle()

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(maxItems = 30)) { uris ->
        vm.scan(uris)
    }

    PiScaffold("Media scan", onBack) {
        PiCard {
            Text("Check photos and videos you choose", style = MaterialTheme.typography.titleMedium)
            Note("Uses Android's Photo Picker — 17π only sees what you select. Analysis runs on this phone. Original files are never changed, copied or uploaded.")
            if (!vm.modelReady) Note("The AI model is not installed, so scanning is unavailable.", warn = true)
            PrimaryButton("Choose photos or videos", enabled = progress == null) {
                picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
            }
            progress?.let {
                LinearProgressIndicator(progress = { it.done / it.total.toFloat() }, modifier = Modifier.fillMaxWidth())
                Note("Analysing ${it.done} of ${it.total}…")
            }
            message?.let {
                Note(it)
                LaunchedEffect(it) { kotlinx.coroutines.delay(4000); vm.consumeMessage() }
            }
        }

        if (items.isEmpty()) {
            Note("No items scanned yet.")
        } else {
            Note("Blurred items stay blurred permanently. Blocked items are never shown.")
            items.forEach { item -> MediaRow(item, vm) }
        }
    }
}

@Composable
private fun MediaRow(item: MediaItem, vm: MediaViewModel) {
    val preview by produceState<Bitmap?>(null, item.id, item.level) { value = vm.previewFor(item) }
    PiCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(72.dp).clip(RoundedCornerShape(14.dp)).background(
                    if (item.level == ProtectionLevel.BLOCK) PiColors.GreenDark else MaterialTheme.colorScheme.primaryContainer,
                ),
                contentAlignment = Alignment.Center,
            ) {
                val shown = preview
                when {
                    item.level == ProtectionLevel.BLOCK ->
                        Icon(Icons.Filled.Block, "Blocked", tint = androidx.compose.ui.graphics.Color.White)
                    shown != null ->
                        Image(shown.asImageBitmap(), null, contentScale = ContentScale.Crop, modifier = Modifier.size(72.dp))
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    when (item.level) {
                        ProtectionLevel.ALLOW -> "Normal"
                        ProtectionLevel.BLUR -> "Blurred permanently"
                        ProtectionLevel.BLOCK -> "Blocked"
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    (if (item.isVideo) "Video · ${item.framesAnalysed} frames analysed" else "Photo") +
                        " · " + DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(item.analyzedAt)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (item.uri == null) Note("Record can no longer be read.")
            }
            IconButton(onClick = { vm.forget(item.id) }) {
                Icon(Icons.Filled.DeleteOutline, "Remove from list (the file is not deleted)")
            }
        }
    }
    Spacer(Modifier.height(0.dp))
}
