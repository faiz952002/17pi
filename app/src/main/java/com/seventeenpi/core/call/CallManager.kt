package com.seventeenpi.core.call

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Build
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log
import androidx.core.content.ContextCompat
import com.seventeenpi.core.community.CallSignal
import com.seventeenpi.core.community.IceServer
import com.seventeenpi.core.community.IncomingCall
import com.seventeenpi.core.community.Peer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DataChannel
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.DefaultVideoEncoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoTrack
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

enum class CallPhase { IDLE, CALLING, RINGING, CONNECTING, ACTIVE, ENDED }

data class CallState(
    val phase: CallPhase = CallPhase.IDLE, val peer: Peer? = null, val video: Boolean = false,
    val muted: Boolean = false, val speaker: Boolean = false, val camera: Boolean = false, val frontCamera: Boolean = true,
    val connectedAt: Long? = null, val note: String? = null,
) { val live get() = phase != CallPhase.IDLE && phase != CallPhase.ENDED }

/**
 * One call at a time. Sound and video go directly between the two phones with WebRTC (always encrypted); the
 * community server only passes the connection details. Microphone and camera run only between answering / calling and hanging up.
 */
class CallManager(context: Context, private val talk: CallSignal) {
    private val ctx = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(CallState())
    val state: StateFlow<CallState> = _state
    val localVideo = MutableStateFlow<VideoTrack?>(null)
    val remoteVideo = MutableStateFlow<VideoTrack?>(null)
    val egl: EglBase by lazy { EglBase.create() }

    private var factory: PeerConnectionFactory? = null
    private var session: Session? = null
    private var ring: Ringtone? = null
    private var tone: ToneGenerator? = null
    private var ringJob: Job? = null
    private val finished = ArrayDeque<Long>()   // calls already answered, declined or missed here: never ring twice

    private class Session(val peer: Peer, val video: Boolean) {
        var id: Long? = null
        var pc: PeerConnection? = null
        var capturer: CameraVideoCapturer? = null
        var helper: SurfaceTextureHelper? = null
        val closers = mutableListOf<() -> Unit>()
        var audio: org.webrtc.AudioTrack? = null
        var camera: VideoTrack? = null
        var offer: String? = null
        var lastIce = 0L
        var remoteSet = false
        val outbox = mutableListOf<String>()
        val inbox = mutableListOf<IceCandidate>()
        var loop: Job? = null
        var lostJob: Job? = null
    }

    fun has(permission: String) = ContextCompat.checkSelfPermission(ctx, permission) == PackageManager.PERMISSION_GRANTED

    // ───── Start, ring, answer, end ─────

    /** Call someone. The microphone permission must already be given. */
    fun call(peer: Peer, video: Boolean) {
        if (_state.value.live) return
        release()
        val s = Session(peer, video).also { session = it }
        _state.value = CallState(CallPhase.CALLING, peer, video, speaker = video, camera = video && has(Manifest.permission.CAMERA))
        CallService.active(ctx, peer.name, video && has(Manifest.permission.CAMERA))
        scope.launch {
            guard(s) {
                startAudio(video)
                open(s, talk.iceServers())
                if (session !== s) return@guard
                val offer = create(s, offer = true)
                set(s, offer, local = true)
                val id = talk.startCall(peer.id, video, offer.description)
                if (session !== s) { if (id != null) talk.endCall(id); return@guard }
                if (id == null) { finish("Busy on another call"); return@guard }
                s.id = id
                startRingback()
                flush(s)
                follow(s)
                launch { talk.wakeForCall(id) }
            }
        }
    }

    /** Someone is calling me (found by the app's check or a wake-up alert). */
    fun incoming(c: IncomingCall) {
        if (c.id in finished || _state.value.live) return
        release()
        val s = Session(c.peer, c.video).also { it.id = c.id; session = it }
        _state.value = CallState(CallPhase.RINGING, c.peer, c.video, speaker = c.video, camera = c.video)
        CallService.ringing(ctx, c.peer.name, c.video)
        startRinging()
        follow(s)
    }

    /** Answer. The microphone permission must already be given. */
    fun accept() {
        val s = session ?: return
        val id = s.id ?: return
        if (_state.value.phase != CallPhase.RINGING) return
        stopSounds()
        val cam = s.video && has(Manifest.permission.CAMERA)
        _state.update { it.copy(phase = CallPhase.CONNECTING, camera = cam) }
        CallService.active(ctx, s.peer.name, cam)
        scope.launch {
            guard(s) {
                startAudio(s.video)
                val offer = s.offer ?: talk.pollCall(id, 0).offer
                if (offer == null) { finish("Call ended"); return@guard }
                open(s, talk.iceServers())
                if (session !== s) return@guard
                set(s, SessionDescription(SessionDescription.Type.OFFER, offer), local = false)
                remoteReady(s)
                val answer = create(s, offer = false)
                set(s, answer, local = true)
                if (!talk.answerCall(id, answer.description)) { finish("Call ended"); return@guard }
                flush(s)
            }
        }
    }

    /** Hang up, cancel or decline. */
    fun end() {
        val s = session ?: return
        val id = s.id
        finish(if (_state.value.phase == CallPhase.RINGING) "Declined" else "Call ended")
        if (id != null) scope.launch { for (i in 0..2) { if (runCatching { talk.endCall(id); talk.wakeForCall(id) }.isSuccess) break; delay(1_500) } }
    }

    // ───── Buttons ─────

    fun toggleMute() { val m = !_state.value.muted; session?.audio?.setEnabled(!m); _state.update { it.copy(muted = m) } }
    fun toggleSpeaker() { val v = !_state.value.speaker; route(v); _state.update { it.copy(speaker = v) } }
    fun toggleCamera() {
        val s = session ?: return
        val t = s.camera ?: return
        val on = !_state.value.camera
        t.setEnabled(on)
        runCatching { if (on) s.capturer?.startCapture(W, H, FPS) else s.capturer?.stopCapture() }
        _state.update { it.copy(camera = on) }
    }
    fun switchCamera() {
        session?.capturer?.switchCamera(object : CameraVideoCapturer.CameraSwitchHandler {
            override fun onCameraSwitchDone(front: Boolean) { _state.update { it.copy(frontCamera = front) } }
            override fun onCameraSwitchError(e: String?) { Log.w(TAG, "switch camera: $e") }
        })
    }

    // ───── WebRTC ─────

    private suspend fun guard(s: Session, block: suspend () -> Unit) {
        try { block() } catch (e: kotlinx.coroutines.CancellationException) { throw e } catch (e: Throwable) {
            Log.w(TAG, "call failed", e)
            if (session === s) {
                s.id?.let { id -> scope.launch { runCatching { talk.endCall(id) } } }
                finish(e.message?.takeIf { it.length < 140 } ?: "The call could not start")
            }
        }
    }

    private suspend fun factory(): PeerConnectionFactory = factory ?: withContext(Dispatchers.Default) {
        PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(ctx).createInitializationOptions())
        PeerConnectionFactory.builder()
            .setVideoEncoderFactory(DefaultVideoEncoderFactory(egl.eglBaseContext, true, true))
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(egl.eglBaseContext))
            .createPeerConnectionFactory()
    }.also { factory = it }

    private suspend fun open(s: Session, servers: List<IceServer>) {
        val f = factory()
        if (session !== s) return
        val config = PeerConnection.RTCConfiguration(servers.map {
            PeerConnection.IceServer.builder(it.urls).setUsername(it.username).setPassword(it.credential).createIceServer()
        }).apply {
            sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN
            continualGatheringPolicy = PeerConnection.ContinualGatheringPolicy.GATHER_CONTINUALLY
        }
        val pc = f.createPeerConnection(config, observer(s)) ?: error("The call could not start")
        s.pc = pc
        val src = f.createAudioSource(MediaConstraints())
        val audio = f.createAudioTrack("a0", src)
        s.audio = audio
        s.closers += { src.dispose() }
        pc.addTrack(audio, listOf("17pi"))
        audio.setEnabled(!_state.value.muted)
        if (s.video && has(Manifest.permission.CAMERA)) startCamera(s, f, pc)
    }

    private fun startCamera(s: Session, f: PeerConnectionFactory, pc: PeerConnection) {
        val cams = Camera2Enumerator(ctx)
        val name = cams.deviceNames.firstOrNull { cams.isFrontFacing(it) } ?: cams.deviceNames.firstOrNull()
        val cap = name?.let { cams.createCapturer(it, null) } ?: run { _state.update { it.copy(camera = false) }; return }
        val helper = SurfaceTextureHelper.create("17pi-camera", egl.eglBaseContext)
        val source = f.createVideoSource(false)
        cap.initialize(helper, ctx, source.capturerObserver)
        cap.startCapture(W, H, FPS)
        val track = f.createVideoTrack("v0", source)
        pc.addTrack(track, listOf("17pi"))
        s.capturer = cap; s.helper = helper; s.camera = track
        s.closers += { source.dispose() }
        localVideo.value = track
        _state.update { it.copy(camera = true, frontCamera = cams.isFrontFacing(name)) }
    }

    private fun observer(s: Session) = object : PeerConnection.Observer {
        private fun main(block: () -> Unit) { scope.launch(Dispatchers.Main) { if (session === s) block() } }
        override fun onIceCandidate(c: IceCandidate?) {
            c ?: return
            val text = JSONObject().put("mid", c.sdpMid).put("line", c.sdpMLineIndex).put("sdp", c.sdp).toString()
            main { s.outbox += text; flush(s) }
        }
        override fun onIceConnectionChange(st: PeerConnection.IceConnectionState?) = main {
            when (st) {
                PeerConnection.IceConnectionState.CONNECTED, PeerConnection.IceConnectionState.COMPLETED -> {
                    s.lostJob?.cancel(); s.lostJob = null
                    stopSounds()
                    _state.update { it.copy(phase = CallPhase.ACTIVE, connectedAt = it.connectedAt ?: System.currentTimeMillis(), note = null) }
                }
                PeerConnection.IceConnectionState.DISCONNECTED -> lost(s, 15_000)
                PeerConnection.IceConnectionState.FAILED -> lost(s, 3_000)
                else -> Unit
            }
        }
        override fun onAddTrack(r: RtpReceiver?, streams: Array<out MediaStream>?) { (r?.track() as? VideoTrack)?.let { t -> main { remoteVideo.value = t } } }
        override fun onSignalingChange(p: PeerConnection.SignalingState?) {}
        override fun onIceConnectionReceivingChange(p: Boolean) {}
        override fun onIceGatheringChange(p: PeerConnection.IceGatheringState?) {}
        override fun onIceCandidatesRemoved(p: Array<out IceCandidate>?) {}
        override fun onAddStream(p: MediaStream?) {}
        override fun onRemoveStream(p: MediaStream?) {}
        override fun onDataChannel(p: DataChannel?) {}
        override fun onRenegotiationNeeded() {}
    }

    private fun lost(s: Session, waitMs: Long) {
        if (s.lostJob != null) return
        _state.update { it.copy(note = "Reconnecting…") }
        s.lostJob = scope.launch {
            delay(waitMs)
            if (session === s) {
                val connected = _state.value.connectedAt != null
                s.id?.let { id -> launch { runCatching { talk.endCall(id) } } }
                finish(if (connected) "Connection lost" else "These two networks could not connect. Try Wi-Fi.")
            }
        }
    }

    private fun constraints(s: Session) = MediaConstraints().apply {
        mandatory += MediaConstraints.KeyValuePair("OfferToReceiveAudio", "true")
        mandatory += MediaConstraints.KeyValuePair("OfferToReceiveVideo", s.video.toString())
    }

    private suspend fun create(s: Session, offer: Boolean): SessionDescription = suspendCancellableCoroutine { k ->
        val o = object : Sdp() {
            override fun onCreateSuccess(d: SessionDescription?) { if (k.isActive) { if (d != null) k.resume(d) else k.resumeWithException(IllegalStateException("The call could not start")) } }
            override fun onCreateFailure(e: String?) { if (k.isActive) k.resumeWithException(IllegalStateException(e ?: "The call could not start")) }
        }
        val pc = s.pc
        if (pc == null) k.cancel() else if (offer) pc.createOffer(o, constraints(s)) else pc.createAnswer(o, constraints(s))
    }

    private suspend fun set(s: Session, d: SessionDescription, local: Boolean): Unit = suspendCancellableCoroutine { k ->
        val o = object : Sdp() {
            override fun onSetSuccess() { if (k.isActive) k.resume(Unit) }
            override fun onSetFailure(e: String?) { if (k.isActive) k.resumeWithException(IllegalStateException(e ?: "The call could not start")) }
        }
        val pc = s.pc
        if (pc == null) k.cancel() else if (local) pc.setLocalDescription(o, d) else pc.setRemoteDescription(o, d)
    }

    private open class Sdp : SdpObserver {
        override fun onCreateSuccess(d: SessionDescription?) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(e: String?) {}
        override fun onSetFailure(e: String?) {}
    }

    /** Sends my connection candidates once the call has an id. */
    private fun flush(s: Session) {
        val id = s.id ?: return
        // an incoming call sends only after it is answered (candidates exist only then anyway)
        val batch = s.outbox.toList(); s.outbox.clear()
        batch.forEach { c -> scope.launch { runCatching { talk.addIce(id, c) }.onFailure { delay(1_000); runCatching { talk.addIce(id, c) } } } }
    }

    private fun remoteReady(s: Session) {
        s.remoteSet = true
        s.inbox.forEach { s.pc?.addIceCandidate(it) }
        s.inbox.clear()
    }

    /** Watches the call on the server: answer, new candidates, and whether the other side ended it. */
    private fun follow(s: Session) {
        s.loop = scope.launch {
            var errors = 0
            while (session === s) {
                val id = s.id ?: break
                val p = runCatching { talk.pollCall(id, s.lastIce) }.onFailure { errors++ }.getOrNull()
                if (session !== s) break
                if (p != null) {
                    errors = 0
                    when (p.status) {
                        "declined" -> { finish("Declined"); break }
                        "missed" -> { finish(if (_state.value.phase == CallPhase.CALLING) "No answer" else "Missed call"); break }
                        "ended", "busy" -> { finish("Call ended"); break }
                    }
                    if (p.offer != null) s.offer = p.offer
                    if (p.answer != null && !s.remoteSet && s.pc != null) {
                        stopSounds()
                        _state.update { if (it.phase == CallPhase.CALLING) it.copy(phase = CallPhase.CONNECTING) else it }
                        val ok = runCatching { set(s, SessionDescription(SessionDescription.Type.ANSWER, p.answer), local = false) }
                        if (ok.isFailure) { launch { runCatching { talk.endCall(id) } }; finish("The call could not start"); break }
                        remoteReady(s)
                    }
                    p.ice.forEach { (n, c) ->
                        s.lastIce = maxOf(s.lastIce, n)
                        runCatching { JSONObject(c).let { IceCandidate(it.getString("mid"), it.getInt("line"), it.getString("sdp")) } }.onSuccess {
                            if (s.remoteSet) s.pc?.addIceCandidate(it) else s.inbox += it
                        }
                    }
                } else if (errors > 20 && _state.value.phase != CallPhase.ACTIVE) { finish("No internet"); break }
                delay(if (_state.value.phase == CallPhase.ACTIVE) 5_000 else 1_000)
            }
        }
    }

    private fun finish(note: String) {
        val s = session ?: return
        s.id?.let { finished.addLast(it); if (finished.size > 50) finished.removeFirst() }
        stopSounds()
        session = null
        localVideo.value = null; remoteVideo.value = null
        _state.update { it.copy(phase = CallPhase.ENDED, note = note) }
        close(s)
        stopAudio()
        CallService.stop(ctx)
        scope.launch { delay(1_800); if (session == null && _state.value.phase == CallPhase.ENDED) _state.value = CallState() }
    }

    private fun release() { session?.let { s -> session = null; close(s) }; localVideo.value = null; remoteVideo.value = null }

    /** Turns off the camera and microphone and frees the connection (off the main thread: it can take a moment). */
    private fun close(s: Session) {
        s.loop?.cancel(); s.lostJob?.cancel()
        scope.launch(Dispatchers.Default) {
            delay(150)   // let the screen let go of the video tracks first
            runCatching { s.capturer?.stopCapture() }
            runCatching { s.pc?.dispose() }
            runCatching { s.capturer?.dispose() }
            runCatching { s.helper?.dispose() }
            s.closers.forEach { runCatching(it) }
        }
    }

    // ───── Sound ─────

    private val am get() = ctx.getSystemService(AudioManager::class.java)
    private var focus: AudioFocusRequest? = null
    private var near: PowerManager.WakeLock? = null

    private fun startAudio(speaker: Boolean) {
        val a = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
        focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(a).build().also { am.requestAudioFocus(it) }
        am.mode = AudioManager.MODE_IN_COMMUNICATION
        route(speaker)
        if (!speaker) runCatching {
            val pm = ctx.getSystemService(PowerManager::class.java)
            if (pm.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK))
                near = pm.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, "17pi:call").apply { acquire(4 * 3600_000L) }
        }
    }

    /** Speaker, or a connected headset, or the earpiece. */
    private fun route(speaker: Boolean) {
        if (Build.VERSION.SDK_INT >= 31) {
            val list = am.availableCommunicationDevices
            fun find(vararg t: Int) = list.firstOrNull { it.type in t }
            val d = if (speaker) find(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)
            else find(AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_BLUETOOTH_SCO, AudioDeviceInfo.TYPE_BLE_HEADSET)
                ?: find(AudioDeviceInfo.TYPE_BUILTIN_EARPIECE)
            if (d != null) runCatching { am.setCommunicationDevice(d) }
        } else @Suppress("DEPRECATION") { am.isSpeakerphoneOn = speaker }
    }

    private fun stopAudio() {
        runCatching { near?.let { if (it.isHeld) it.release() } }; near = null
        if (Build.VERSION.SDK_INT >= 31) runCatching { am.clearCommunicationDevice() } else @Suppress("DEPRECATION") { am.isSpeakerphoneOn = false }
        am.mode = AudioManager.MODE_NORMAL
        focus?.let { am.abandonAudioFocusRequest(it) }; focus = null
    }

    private val vibrator: Vibrator? get() = @Suppress("DEPRECATION") ctx.getSystemService(Vibrator::class.java)

    private fun startRinging() {
        stopSounds()
        val mode = am.ringerMode
        if (mode == AudioManager.RINGER_MODE_NORMAL) runCatching {
            ring = RingtoneManager.getRingtone(ctx, RingtoneManager.getActualDefaultRingtoneUri(ctx, RingtoneManager.TYPE_RINGTONE) ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE))?.apply {
                audioAttributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE).build()
                if (Build.VERSION.SDK_INT >= 28) isLooping = true
                play()
            }
        }
        if (mode != AudioManager.RINGER_MODE_SILENT) runCatching { vibrator?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 900, 900), 0)) }
    }

    private fun startRingback() {
        stopSounds()
        tone = runCatching { ToneGenerator(AudioManager.STREAM_VOICE_CALL, 60) }.getOrNull()
        ringJob = scope.launch { while (true) { tone?.startTone(ToneGenerator.TONE_SUP_RINGTONE, 1_000); delay(4_000) } }
    }

    private fun stopSounds() {
        ringJob?.cancel(); ringJob = null
        runCatching { tone?.release() }; tone = null
        runCatching { ring?.stop() }; ring = null
        runCatching { vibrator?.cancel() }
    }

    companion object { private const val TAG = "17piCall"; private const val W = 1280; private const val H = 720; private const val FPS = 24 }
}
