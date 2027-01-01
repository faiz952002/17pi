package com.seventeenpi.core.common

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.seventeenpi.engine.FocusNoise
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Plays a focus sound made by the app (no recordings). One sound at a time; keeps playing when you leave the screen. */
object FocusSound {
    private const val RATE = 22_050
    private val _playing = MutableStateFlow<FocusNoise.Kind?>(null)
    val playing: StateFlow<FocusNoise.Kind?> = _playing
    @Volatile private var volume = 0.6
    @Volatile private var thread: Thread? = null

    fun setVolume(v: Float) { volume = v.toDouble().coerceIn(0.0, 1.0) }
    fun volume(): Float = volume.toFloat()

    fun play(ctx: Context, kind: FocusNoise.Kind) {
        stop()
        _playing.value = kind
        val t = Thread({
            val min = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
            val track = runCatching {
                AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(AudioFormat.Builder().setSampleRate(RATE).setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build())
                    .setBufferSizeInBytes(maxOf(min, RATE)).setTransferMode(AudioTrack.MODE_STREAM).build()
            }.getOrNull() ?: run { _playing.value = null; return@Thread }
            val gen = FocusNoise(kind, RATE, System.nanoTime())
            val buf = ShortArray(RATE / 10)
            try {
                track.play()
                var fade = 0.0
                while (!Thread.currentThread().isInterrupted) {
                    fade = (fade + 0.05).coerceAtMost(1.0)          // gentle start
                    gen.fill(buf, volume * fade)
                    if (track.write(buf, 0, buf.size) < 0) break
                }
            } catch (_: Throwable) {
            } finally {
                runCatching { track.stop() }; track.release()
            }
        }, "focus-sound")
        thread = t
        t.start()
    }

    fun stop() {
        thread?.interrupt(); thread = null
        _playing.value = null
    }
}
