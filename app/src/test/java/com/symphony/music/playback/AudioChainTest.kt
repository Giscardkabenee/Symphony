package com.symphony.music.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import com.symphony.music.data.EqFilter
import com.symphony.music.data.HeadphoneProfile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import org.junit.After
import org.junit.Test

class AudioChainTest {
    private val processor = ParametricEqProcessor()

    @After fun reset() {
        HeadphoneEq.set(null, false)
        PlaybackInfo.bitPerfect.value = false
        Spatial3d.set(false, 60, 1)
        processor.reset()
    }

    private fun configure(encoding: Int) {
        processor.configure(AudioProcessor.AudioFormat(48000, 2, encoding))
        processor.flush()
    }

    private fun buffer(size: Int) = ByteBuffer.allocateDirect(size).order(ByteOrder.nativeOrder())

    @Test fun pcmCeilingAndUsbBypass() {
        configure(C.ENCODING_PCM_16BIT)
        val input = buffer(4)
        input.putShort(-32768).putShort(16384).flip()
        processor.queueInput(input)
        val out = processor.output
        check(out.short.toInt() == -29204)
        check(abs(out.short.toInt() - 14602) <= 1)

        PlaybackInfo.bitPerfect.value = true
        Spatial3d.set(true, 100, 2)
        input.rewind()
        processor.queueInput(input)
        input.rewind()
        check(processor.output == input)
    }

    @Test fun invalidInputDoesNotPoisonEqOrDelayLines() {
        configure(C.ENCODING_PCM_FLOAT)
        HeadphoneEq.set(HeadphoneProfile("Test", "Test", 0.0,
            listOf(EqFilter(0, 1000.0, 12.0, 1.0))), true)
        Spatial3d.set(true, 100, 2)
        val input = buffer(8 * 5000)
        input.putFloat(Float.NaN).putFloat(Float.POSITIVE_INFINITY)
        repeat(4999) { input.putFloat(0.4f).putFloat(0.4f) }
        input.flip()
        processor.queueInput(input)
        val out = processor.output
        check(out.float == 0f && out.float == 0f)
        check(out.float in 0.05f..0.12f)
        while (out.hasRemaining()) check(abs(out.float) <= AudioSafety.CEILING)
        processor.flush()
        processor.queueInput(buffer(8 * 5000))
        val silence = processor.output
        while (silence.hasRemaining()) check(silence.float == 0f)
    }
}
