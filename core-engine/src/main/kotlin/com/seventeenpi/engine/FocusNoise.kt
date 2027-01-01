package com.seventeenpi.engine

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/**
 * Focus sounds made by the app itself (no recordings, so nothing to license):
 * white, pink and brown noise, soft rain (filtered noise with drops) and slow ocean waves.
 * Pure Kotlin so it can be tested; the app feeds the samples to AudioTrack.
 */
class FocusNoise(val kind: Kind, private val sampleRate: Int = 22_050, seed: Long = 17L) {
    enum class Kind(val label: String) { WHITE("White noise"), PINK("Pink noise"), BROWN("Brown noise"), RAIN("Rain"), WAVES("Ocean waves") }

    private var rnd = seed xor 0x5DEECE66DL
    private var brown = 0.0
    private var b0 = 0.0; private var b1 = 0.0; private var b2 = 0.0
    private var lp = 0.0
    private var drop = 0.0
    private var t = 0L

    private fun white(): Double {            // xorshift, in -1..1
        rnd = rnd xor (rnd shl 13); rnd = rnd xor (rnd ushr 7); rnd = rnd xor (rnd shl 17)
        return ((rnd ushr 11).toDouble() / (1L shl 53)) * 2 - 1
    }

    private fun sample(): Double {
        val w = white()
        return when (kind) {
            Kind.WHITE -> w * 0.35
            Kind.PINK -> { b0 = 0.99765 * b0 + w * 0.0990460; b1 = 0.96300 * b1 + w * 0.2965164; b2 = 0.57000 * b2 + w * 1.0526913
                (b0 + b1 + b2 + w * 0.1848) * 0.09 }
            Kind.BROWN -> { brown = (brown + w * 0.02) / 1.002; brown.coerceIn(-1.0, 1.0) * 0.9 }
            Kind.RAIN -> {
                lp += 0.35 * (w - lp)                                // soft hiss
                if (white() > 0.9993) drop = 0.6 + 0.4 * abs(white()) // a drop now and then
                drop *= 0.992
                (lp * 0.35 + w * drop * 0.25)
            }
            Kind.WAVES -> {
                brown = (brown + w * 0.02) / 1.002
                val sec = t.toDouble() / sampleRate
                val swell = 0.55 + 0.45 * sin(2 * PI * sec / 9.0)     // one wave every ~9 s
                brown.coerceIn(-1.0, 1.0) * swell * 0.9
            }
        }
    }

    /** Fills [out] with 16-bit samples at [volume] 0..1. */
    fun fill(out: ShortArray, volume: Double = 0.6) {
        val v = volume.coerceIn(0.0, 1.0)
        for (i in out.indices) { out[i] = (sample() * v * Short.MAX_VALUE).coerceIn(-32767.0, 32767.0).toInt().toShort(); t++ }
    }
}
