package com.seventeenpi.feature.talk

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.seventeenpi.container
import com.seventeenpi.core.call.CallManager
import com.seventeenpi.core.call.CallPhase
import com.seventeenpi.core.call.CallState
import com.seventeenpi.core.community.Peer
import com.seventeenpi.engine.CallText
import com.seventeenpi.feature.community.Avatar
import com.seventeenpi.ui.i18n.Text
import com.seventeenpi.ui.theme.SeventeenPiTheme
import kotlinx.coroutines.delay
import org.webrtc.EglBase
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack

/** The call screen, also over the lock screen. Microphone and camera are asked for here, when they are needed. */
class CallActivity : ComponentActivity() {
    private val calls: CallManager get() = container.calls
    private var then: (() -> Unit)? = null
    private var problem by mutableStateOf<String?>(null)
    private val ask = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        val go = then; then = null
        if (calls.has(Manifest.permission.RECORD_AUDIO)) go?.invoke()
        else { problem = "Calls need the microphone. Allow it in Android Settings → Apps → 17π → Permissions."; if (!calls.state.value.live) window.decorView.postDelayed({ finish() }, 3_500) }
    }

    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        enableEdgeToEdge()
        if (b == null) handle(intent)
        setContent {
            SeventeenPiTheme {
                val s by calls.state.collectAsState()
                val started = remember { mutableStateOf(false) }
                LaunchedEffect(s.phase) {
                    if (s.phase != CallPhase.IDLE) started.value = true
                    else { if (!started.value) delay(700); if (calls.state.value.phase == CallPhase.IDLE && then == null && problem == null) finish() }
                }
                LaunchedEffect(s.video, s.phase) {
                    val keep = s.video && s.live
                    if (keep) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                val local by calls.localVideo.collectAsState()
                val remote by calls.remoteVideo.collectAsState()
                CallView(
                    s, problem, s.peer?.avatarPath?.let { container.community.mediaUrl(it) },
                    remoteVideo = remote?.let { t -> { VideoView(t, calls.egl, Modifier.fillMaxSize()) } },
                    localVideo = local?.takeIf { s.camera }?.let { t -> { VideoView(t, calls.egl, Modifier.fillMaxSize(), mirror = s.frontCamera, onTop = true) } },
                    onAnswer = { answer() }, onEnd = { calls.end() }, onMute = calls::toggleMute, onSpeaker = calls::toggleSpeaker, onCamera = calls::toggleCamera, onSwitch = calls::switchCamera,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); handle(intent) }

    private fun handle(i: Intent) {
        val to = i.getStringExtra(TO)
        if (to != null) {
            val peer = Peer(to, i.getStringExtra(NAME).orEmpty(), avatarPath = i.getStringExtra(AVATAR))
            val video = i.getBooleanExtra(VIDEO, false)
            i.removeExtra(TO)
            withPermissions(video) { calls.call(peer, video) }
        } else if (i.getBooleanExtra(ANSWER, false)) { i.removeExtra(ANSWER); answer() }
    }

    private fun answer() = withPermissions(calls.state.value.video) { calls.accept() }

    private fun withPermissions(video: Boolean, go: () -> Unit) {
        val need = listOfNotNull(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA.takeIf { video }).filterNot(calls::has)
        if (need.isEmpty()) go() else { then = go; ask.launch(need.toTypedArray()) }
    }

    companion object {
        const val ANSWER = "answer"
        private const val TO = "to"; private const val NAME = "name"; private const val AVATAR = "avatar"; private const val VIDEO = "video"
        fun show(ctx: Context) { runCatching { ctx.startActivity(Intent(ctx, CallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
        fun call(ctx: Context, p: Peer, video: Boolean) = ctx.startActivity(
            Intent(ctx, CallActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra(TO, p.id).putExtra(NAME, p.name).putExtra(AVATAR, p.avatarPath).putExtra(VIDEO, video))
    }
}

@Composable
private fun VideoView(track: VideoTrack, egl: EglBase, modifier: Modifier, mirror: Boolean = false, onTop: Boolean = false) {
    val holder = remember(track) { arrayOfNulls<SurfaceViewRenderer>(1) }
    androidx.compose.runtime.key(track) {
        AndroidView(
            factory = { c -> SurfaceViewRenderer(c).apply {
                init(egl.eglBaseContext, null)
                setScalingType(RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                setEnableHardwareScaler(true)
                if (onTop) setZOrderMediaOverlay(true)
                holder[0] = this
                runCatching { track.addSink(this) }
            } },
            update = { it.setMirror(mirror) }, modifier = modifier,
        )
        DisposableEffect(track) { onDispose { holder[0]?.let { v -> runCatching { track.removeSink(v) }; v.release() } } }
    }
}

@Composable
internal fun CallView(
    s: CallState, problem: String?, avatarUrl: String?, remoteVideo: (@Composable () -> Unit)?, localVideo: (@Composable () -> Unit)?,
    onAnswer: () -> Unit, onEnd: () -> Unit, onMute: () -> Unit, onSpeaker: () -> Unit, onCamera: () -> Unit, onSwitch: () -> Unit,
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(s.connectedAt) { while (s.connectedAt != null) { now = System.currentTimeMillis(); delay(500) } }
    val name = s.peer?.name.orEmpty()
    val status = problem ?: s.note ?: when (s.phase) {
        CallPhase.CALLING -> "Calling…"
        CallPhase.RINGING -> if (s.video) "Incoming video call" else "Incoming voice call"
        CallPhase.CONNECTING -> "Connecting…"
        CallPhase.ACTIVE -> CallText.clock(((now - (s.connectedAt ?: now)) / 1000).toInt())
        else -> ""
    }
    val onVideo = remoteVideo != null && s.phase == CallPhase.ACTIVE
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF0B2A6F), Color(0xFF050B33))))) {
        if (onVideo) remoteVideo?.invoke()
        if (onVideo) Column(Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(Color(0xB0000000), Color.Transparent))).statusBarsPadding().padding(20.dp)) {
            androidx.compose.material3.Text(name, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(status, color = Color(0xFFE5E7EB), fontSize = 15.sp)
        } else Column(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 96.dp, start = 24.dp, end = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(148.dp).clip(CircleShape).background(Color(0x33FFFFFF)), contentAlignment = Alignment.Center) { Avatar(name, avatarUrl, 132.dp) }
            Spacer(Modifier.height(22.dp))
            androidx.compose.material3.Text(name, color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 2)
            Spacer(Modifier.height(8.dp))
            Text(status, color = Color(0xFFCBD5F5), fontSize = 17.sp, textAlign = TextAlign.Center)
        }
        if (localVideo != null && s.live) Box(
            Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 76.dp, end = 16.dp).size(108.dp, 156.dp).clip(RoundedCornerShape(18.dp)).background(Color.Black),
        ) { localVideo() }
        Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().navigationBarsPadding().padding(bottom = 28.dp, start = 16.dp, end = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (s.phase == CallPhase.RINGING) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Round(Icons.Rounded.CallEnd, "Decline", Color(0xFFE11D2E), onClick = onEnd)
                Round(if (s.video) Icons.Rounded.Videocam else Icons.Rounded.Call, "Answer", Color(0xFF16A34A), onClick = onAnswer)
            } else if (s.live) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    Round(if (s.muted) Icons.Rounded.MicOff else Icons.Rounded.Mic, if (s.muted) "Unmute" else "Mute", toggled = s.muted, small = true, onClick = onMute)
                    Round(if (s.speaker) Icons.Rounded.VolumeUp else Icons.Rounded.VolumeDown, "Speaker", toggled = s.speaker, small = true, onClick = onSpeaker)
                    if (s.video) {
                        Round(if (s.camera) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff, "Camera", toggled = !s.camera, small = true, onClick = onCamera)
                        Round(Icons.Rounded.Cameraswitch, "Flip", small = true, onClick = onSwitch)
                    }
                }
                Spacer(Modifier.height(24.dp))
                Round(Icons.Rounded.CallEnd, "Hang up", Color(0xFFE11D2E), onClick = onEnd)
            }
        }
    }
}

@Composable
private fun Round(icon: ImageVector, label: String, color: Color = Color(0x40FFFFFF), toggled: Boolean = false, small: Boolean = false, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(if (small) 58.dp else 72.dp).clip(CircleShape).background(if (toggled) Color.White else color).clickable(role = Role.Button, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = if (toggled) Color(0xFF0B2A6F) else Color.White, modifier = Modifier.size(if (small) 27.dp else 34.dp)) }
        Spacer(Modifier.height(8.dp))
        Text(label, color = Color.White, fontSize = 13.sp, maxLines = 1)
    }
}
