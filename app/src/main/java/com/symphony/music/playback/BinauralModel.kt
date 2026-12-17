package com.symphony.music.playback

import kotlin.math.*

/** Symmetric synthetic head model for virtual speakers at +/-30 degrees.
 * Not measured HRTF data; no head tracking. No allocations per frame. */
internal class BinauralModel(private val rate: Int) {
    private val delay = rate * (0.0875 / 343.0) * (PI / 6 + sin(PI / 6))
    private val whole = floor(delay).toInt()
    private val fraction = (delay - whole).toFloat()
    private val left = FloatArray(whole + 2)
    private val right = FloatArray(whole + 2)
    private var pos = 0
    private val alpha = (1 - exp(-2 * PI * 1600 / rate)).toFloat()
    private var lowL = 0f
    private var lowR = 0f
    fun process(l: Float, r: Float, out: FloatArray) {
        left[pos] = l; right[pos] = r
        val i = (pos - whole + left.size) % left.size
        val j = (i - 1 + left.size) % left.size
        val dl = left[i] * (1-fraction) + left[j] * fraction
        val dr = right[i] * (1-fraction) + right[j] * fraction
        lowL += alpha * (dl-lowL); lowR += alpha * (dr-lowR)
        // Far-ear head shadow: high frequencies attenuated more than bass.
        out[0] = 0.76f*l + 0.24f*(0.35f*dr + 0.65f*lowR)
        out[1] = 0.76f*r + 0.24f*(0.35f*dl + 0.65f*lowL)
        pos = (pos+1) % left.size
    }
    fun reset() { left.fill(0f); right.fill(0f); pos=0; lowL=0f; lowR=0f }
}
