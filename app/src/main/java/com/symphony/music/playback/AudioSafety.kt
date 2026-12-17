package com.symphony.music.playback

import kotlin.math.roundToInt

internal object AudioSafety {
    const val CEILING = 0.8912509f
    fun clean(x: Float) = if (x.isFinite()) x.coerceIn(-16f, 16f) else 0f
    // Round only once. 29204 is the largest PCM16 magnitude below -1 dBFS.
    fun pcm16(x: Float) = (clean(x) * 32768f).roundToInt().coerceIn(-29204, 29204).toShort()
}
