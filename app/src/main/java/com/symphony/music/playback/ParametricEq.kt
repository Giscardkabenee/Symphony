package com.symphony.music.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import com.symphony.music.data.HeadphoneProfile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** The headphone correction currently asked for; read by the audio processors of both players. */
object HeadphoneEq {
    @Volatile var profile: HeadphoneProfile? = null
        private set
    @Volatile var enabled: Boolean = false
        private set
    val version = AtomicInteger(0)

    fun set(profile: HeadphoneProfile?, enabled: Boolean) {
        if (profile == this.profile && enabled == this.enabled) return
        this.profile = profile
        this.enabled = enabled
        version.incrementAndGet()
    }
}

/**
 * Parametric equalizer inside the player: peak and shelf filters (RBJ biquads) computed for the
 * actual sample rate, applied to 16-bit or float PCM, with the profile's preamp so nothing clips.
 */
class ParametricEqProcessor(private val role: Int = 0) : BaseAudioProcessor() {
    private var channels = 2
    private var rate = 48000
    private var float = false
    private var seen = -1
    private var gain = 1f
    // Per filter: b0 b1 b2 a1 a2; per filter and channel: x1 x2 y1 y2.
    private var coef = DoubleArray(0)
    private var state = DoubleArray(0)
    private var active = false
    // DJ filters: high-pass then low-pass (b0 b1 b2 a1 a2 each), and their state per channel.
    private var djLow = 0f
    private var djHigh = 0f
    private val djCoef = DoubleArray(10)
    private var djState = DoubleArray(0)
    // Volume normalization: the gain heard now, gliding towards the one asked for.
    private var level = 1f
    private var glide = 0.0003f

    private var spatial: Spatial3dProcessor? = null
    private var bypass = false
    private var guard = PeakGuard(48000)
    private var frameSamples = FloatArray(0)

    /** Picks up the DJ cut-offs; true when at least one filter is on. */
    private fun djUpdate(): Boolean {
        val low = DjFx.lowCut(role)
        val high = DjFx.highCut(role)
        if (djState.size != channels * 8) djState = DoubleArray(channels * 8)
        if (low != djLow || high != djHigh) {
            if ((djLow == 0f && low > 0f) || (djHigh == 0f && high > 0f)) java.util.Arrays.fill(djState, 0.0)
            djLow = low
            djHigh = high
            fun set(offset: Int, f: Float, highPass: Boolean) {
                val fc = f.toDouble().coerceIn(10.0, rate / 2.2)
                val w0 = 2 * PI * fc / rate
                val alpha = sin(w0) / (2 * 0.707)
                val cw = cos(w0)
                val a0 = 1 + alpha
                val b0 = if (highPass) (1 + cw) / 2 else (1 - cw) / 2
                val b1 = if (highPass) -(1 + cw) else 1 - cw
                djCoef[offset] = b0 / a0; djCoef[offset + 1] = b1 / a0; djCoef[offset + 2] = b0 / a0
                djCoef[offset + 3] = -2 * cw / a0; djCoef[offset + 4] = (1 - alpha) / a0
            }
            if (low > 0f) set(0, low, true)
            if (high > 0f) set(5, high, false)
        }
        return djLow > 0f || djHigh > 0f
    }

    private fun djFilter(sample: Float, channel: Int): Float {
        var x = sample.toDouble()
        for (k in 0..1) {
            if ((k == 0 && djLow <= 0f) || (k == 1 && djHigh <= 0f)) continue
            val c = k * 5
            val s = channel * 8 + k * 4
            val y = djCoef[c] * x + djCoef[c + 1] * djState[s] + djCoef[c + 2] * djState[s + 1] - djCoef[c + 3] * djState[s + 2] - djCoef[c + 4] * djState[s + 3]
            djState[s + 1] = djState[s]; djState[s] = x
            djState[s + 3] = djState[s + 2]; djState[s + 2] = y
            x = y
        }
        return x.toFloat()
    }

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT && inputAudioFormat.encoding != C.ENCODING_PCM_FLOAT) {
            throw AudioProcessor.UnhandledAudioFormatException(inputAudioFormat)
        }
        return inputAudioFormat
    }

    // Media3 can queue the old format until flush commits a pending configuration.
    private fun configure() {
        channels = inputAudioFormat.channelCount
        rate = inputAudioFormat.sampleRate
        guard = PeakGuard(rate)
        frameSamples = FloatArray(channels)
        float = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        // About a tenth of a second to reach a new level.
        glide = (1.0 / (rate * 0.1)).toFloat()
        spatial = if (channels == 2) Spatial3dProcessor(rate) else null
        djLow = 0f
        djHigh = 0f
        seen = -1
    }

    private fun rebuild() {
        seen = HeadphoneEq.version.get()
        val profile = HeadphoneEq.profile
        active = HeadphoneEq.enabled && profile != null && profile.filters.isNotEmpty()
        if (!active || profile == null) return
        gain = 10.0.pow((if (profile.preamp.isFinite()) profile.preamp.coerceIn(-60.0, 12.0) else 0.0) / 20).toFloat()
        val list = profile.filters.filter { it.frequency > 0 && it.frequency < rate / 2.0 && it.q.isFinite() && it.q in 0.05..50.0 && it.gain.isFinite() && it.gain in -30.0..30.0 }.take(32)
        if (list.isEmpty()) {
            active = false
            return
        }
        coef = DoubleArray(list.size * 5)
        state = DoubleArray(list.size * channels * 4)
        list.forEachIndexed { i, f ->
            val a = 10.0.pow(f.gain / 40)
            val w0 = 2 * PI * f.frequency / rate
            val alpha = sin(w0) / (2 * f.q)
            val cw = cos(w0)
            var b0: Double; var b1: Double; var b2: Double; var a0: Double; var a1: Double; var a2: Double
            when (f.type) {
                1 -> { // low shelf
                    val s = 2 * sqrt(a) * alpha
                    b0 = a * ((a + 1) - (a - 1) * cw + s); b1 = 2 * a * ((a - 1) - (a + 1) * cw); b2 = a * ((a + 1) - (a - 1) * cw - s)
                    a0 = (a + 1) + (a - 1) * cw + s; a1 = -2 * ((a - 1) + (a + 1) * cw); a2 = (a + 1) + (a - 1) * cw - s
                }
                2 -> { // high shelf
                    val s = 2 * sqrt(a) * alpha
                    b0 = a * ((a + 1) + (a - 1) * cw + s); b1 = -2 * a * ((a - 1) + (a + 1) * cw); b2 = a * ((a + 1) + (a - 1) * cw - s)
                    a0 = (a + 1) - (a - 1) * cw + s; a1 = 2 * ((a - 1) - (a + 1) * cw); a2 = (a + 1) - (a - 1) * cw - s
                }
                else -> { // peak
                    b0 = 1 + alpha * a; b1 = -2 * cw; b2 = 1 - alpha * a
                    a0 = 1 + alpha / a; a1 = -2 * cw; a2 = 1 - alpha / a
                }
            }
            coef[i * 5] = b0 / a0; coef[i * 5 + 1] = b1 / a0; coef[i * 5 + 2] = b2 / a0
            coef[i * 5 + 3] = a1 / a0; coef[i * 5 + 4] = a2 / a0
        }
        reserveHeadroom(list.map { it.frequency.toDouble() })
    }

    // Conservative headroom estimated from the cascade response on a cubic grid.
    private fun reserveHeadroom(centres: List<Double>) {
        var peak = 1.0
        for (i in 0..(512 + centres.size)) {
            // Also evaluate narrow filters that may fall between grid points.
            val w = if (i <= 512) PI * (i / 512.0).pow(3.0) else 2 * PI * centres[i - 513] / rate
            val c1 = cos(w); val s1 = sin(w)
            val c2 = cos(2 * w); val s2 = sin(2 * w)
            var magnitude = 1.0
            for (k in coef.indices step 5) {
                val nr = coef[k] + coef[k+1]*c1 + coef[k+2]*c2
                val ni = coef[k+1]*s1 + coef[k+2]*s2
                val dr = 1 + coef[k+3]*c1 + coef[k+4]*c2
                val di = coef[k+3]*s1 + coef[k+4]*s2
                magnitude *= sqrt((nr*nr + ni*ni) / (dr*dr + di*di).coerceAtLeast(1e-30))
            }
            peak = maxOf(peak, magnitude)
        }
        gain = minOf(gain, (AudioSafety.CEILING / peak).toFloat())
    }

    private fun filter(sample: Float, channel: Int): Float {
        var x = (sample * gain).toDouble()
        val n = coef.size / 5
        for (i in 0 until n) {
            val c = i * 5
            val s = (i * channels + channel) * 4
            val y = coef[c] * x + coef[c + 1] * state[s] + coef[c + 2] * state[s + 1] - coef[c + 3] * state[s + 2] - coef[c + 4] * state[s + 3]
            state[s + 1] = state[s]; state[s] = x
            state[s + 3] = state[s + 2]; state[s + 2] = y
            x = y
        }
        return x.toFloat()
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val out = replaceOutputBuffer(size)
        val direct = PlaybackInfo.bitPerfect.value
        if (direct != bypass) {
            bypass = direct
            clearHistory()
        }
        if (direct) {
            out.put(inputBuffer)
            out.flip()
            return
        }
        val room = spatial?.takeIf { it.beginBlock() }
        if (seen != HeadphoneEq.version.get()) rebuild()
        val dj = djUpdate()
        val wanted = Loudness.gain(role)
        val norm = wanted != 1f || level != 1f
        if (!active && !dj && !norm && room == null && !float) {
            guard.reset()
            out.put(inputBuffer)
        } else {
            val input = inputBuffer.order(ByteOrder.nativeOrder())
            val bytes = if (float) 4 else 2
            while (input.remaining() >= channels * bytes) {
                if (norm) {
                    level += (wanted - level) * glide
                    if (kotlin.math.abs(wanted - level) < 0.0005f) level = wanted
                }
                for (ch in 0 until channels) {
                    var v = if (float) input.getFloat() else input.getShort() / 32768f
                    v = AudioSafety.clean(v)
                    if (norm) v *= level
                    if (active) v = filter(v, ch)
                    if (dj) v = djFilter(v, ch)
                    frameSamples[ch] = v
                }
                room?.process(frameSamples)
                guard.process(frameSamples)
                for (v in frameSamples) {
                    if (float) out.putFloat(v)
                    else out.putShort(AudioSafety.pcm16(v))
                }
            }
            while (input.hasRemaining()) out.put(input.get())
        }
        out.flip()
    }

    override fun onFlush() {
        if (inputAudioFormat.sampleRate > 0 && (seen == -1 || rate != inputAudioFormat.sampleRate ||
            channels != inputAudioFormat.channelCount || float != (inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT))) configure()
        clearHistory()
    }

    private fun clearHistory() {
        spatial?.clear()
        guard.reset()
        level = Loudness.gain(role)
        java.util.Arrays.fill(state, 0.0)
        java.util.Arrays.fill(djState, 0.0)
    }

    override fun onReset() {
        guard.reset()
        spatial = null
        coef = DoubleArray(0)
        state = DoubleArray(0)
        seen = -1
    }
}
