package com.symphony.music.playback

import kotlin.math.abs
import kotlin.math.exp

/** Linked-channel, zero-lookahead sample peak limiter. Not a true-peak meter. */
internal class PeakGuard(rate: Int, private val ceiling: Float = AudioSafety.CEILING) {
    private val release = (1.0 - exp(-1.0 / (rate.coerceAtLeast(1) * 0.08))).toFloat()
    private var gain = 1f
    fun reset() { gain = 1f }
    fun process(frame: FloatArray) {
        var peak = 0f
        for (i in frame.indices) {
            if (!frame[i].isFinite()) frame[i] = 0f
            peak = maxOf(peak, abs(frame[i]))
        }
        val target = if (peak > ceiling) ceiling / peak else 1f
        gain = if (target < gain) target else minOf(target, gain + (1f - gain) * release)
        for (i in frame.indices) frame[i] = (frame[i] * gain).coerceIn(-ceiling, ceiling)
    }
}
