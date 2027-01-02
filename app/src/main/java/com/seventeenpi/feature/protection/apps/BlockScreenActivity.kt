package com.seventeenpi.feature.protection.apps

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import com.seventeenpi.ui.i18n.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.seventeenpi.container
import com.seventeenpi.engine.BlockScreenQuotes
import com.seventeenpi.ui.components.PrimaryButton
import com.seventeenpi.ui.theme.SeventeenPiTheme
import java.io.File
import java.time.LocalDate

/** Shown over the home screen when a blocked app is opened: the person's own photo and line (or 17π's). */
class BlockScreenActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val reason = intent.getStringExtra(EXTRA_REASON) ?: "Blocked by 17π"
        val s = kotlinx.coroutines.runBlocking { container.settings.current() }
        val quote = BlockScreenQuotes.forDay(LocalDate.now().dayOfYear, s.blockScreenQuote)
        val photo = imageFile(this).takeIf { it.exists() }?.let { f -> runCatching { BitmapFactory.decodeFile(f.path)?.asImageBitmap() }.getOrNull() }
        setContent {
            SeventeenPiTheme {
                Column(
                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).padding(24.dp),
                    verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    photo?.let {
                        Image(it, null, Modifier.fillMaxWidth().height(260.dp).clip(RoundedCornerShape(20.dp)), contentScale = ContentScale.Crop)
                        Spacer(Modifier.height(24.dp))
                    }
                    Text(reason, color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(16.dp))
                    Text(quote, color = MaterialTheme.colorScheme.onBackground, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                    Spacer(Modifier.height(32.dp))
                    PrimaryButton("OK", Modifier.fillMaxWidth()) { finish() }
                }
            }
        }
    }

    companion object {
        private const val EXTRA_REASON = "reason"
        fun imageFile(ctx: Context) = File(ctx.filesDir, "block_screen.jpg")
        fun show(ctx: Context, reason: String) {
            runCatching {
                ctx.startActivity(
                    Intent(ctx, BlockScreenActivity::class.java).putExtra(EXTRA_REASON, reason)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION),
                )
            }
        }
    }
}
