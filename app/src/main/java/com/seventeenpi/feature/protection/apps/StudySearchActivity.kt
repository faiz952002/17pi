package com.seventeenpi.feature.protection.apps

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.seventeenpi.core.common.StudyMode
import com.seventeenpi.engine.YouTubeStudy
import com.seventeenpi.feature.growth.life.Pill
import com.seventeenpi.ui.components.Neon
import com.seventeenpi.ui.components.Note
import com.seventeenpi.ui.components.PrimaryButton
import com.seventeenpi.ui.i18n.Text
import com.seventeenpi.ui.i18n.tr
import com.seventeenpi.ui.theme.SeventeenPiTheme

/** 5. The only way into YouTube while study mode is on: type what you want to learn, then watch. */
class StudySearchActivity : ComponentActivity() {
    @OptIn(ExperimentalLayoutApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SeventeenPiTheme {
                var q by remember { mutableStateOf("") }
                val go: () -> Unit = { if (StudyMode.search(this, q)) finish() }
                Column(
                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text("YouTube study mode", color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Text("Home feed and Shorts are closed. Search what you want to learn.", color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(20.dp))
                    OutlinedTextField(
                        q, { q = it.take(100) }, Modifier.fillMaxWidth(), singleLine = true,
                        placeholder = { androidx.compose.material3.Text(tr("e.g. class 10 physics light")) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { go() }),
                    )
                    Spacer(Modifier.height(12.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        YouTubeStudy.SUBJECTS.forEach { s -> Pill(s, selected = false, color = Neon.Rose) { q = if (q.isBlank()) s else "$s $q".take(100) } }
                    }
                    Spacer(Modifier.height(20.dp))
                    PrimaryButton("Search on YouTube", Modifier.fillMaxWidth(), enabled = q.isNotBlank()) { go() }
                    Spacer(Modifier.height(12.dp))
                    Note("You can turn study mode off in 17π → Protection → Apps, Shorts and Reels.")
                }
            }
        }
    }

    companion object {
        fun show(ctx: Context) {
            runCatching {
                ctx.startActivity(Intent(ctx, StudySearchActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION))
            }
        }
    }
}
