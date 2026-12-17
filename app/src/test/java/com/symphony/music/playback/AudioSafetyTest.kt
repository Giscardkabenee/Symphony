package com.symphony.music.playback

import kotlin.math.abs
import org.junit.Test

class AudioSafetyTest {
    @Test fun invalidAndOverloadedPcm() {
        for (x in listOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY)) {
            check(AudioSafety.pcm16(x).toInt() == 0)
        }
        for (i in -10000..10000) {
            val x = i / 1000f
            val pcm = AudioSafety.pcm16(x).toInt()
            check(abs(pcm) <= 29204 && pcm * x >= 0)
            if (abs(x) < 0.89f) check(abs(pcm / 32768f - x) <= 1f / 65536)
        }
    }

    @Test fun releaseTimeConstant() {
        for (rate in listOf(44100, 48000, 96000, 192000)) {
            val guard = PeakGuard(rate)
            val frame = floatArrayOf(2f, 0f)
            guard.process(frame)
            repeat(rate * 80 / 1000) {
                frame[0] = 0.5f
                guard.process(frame)
            }
            val expected = 1.0 - (1.0 - AudioSafety.CEILING / 2) / Math.E
            check(abs(frame[0] * 2 - expected) < 0.001)
        }
    }

    @Test fun roomChangesKeepCentreAndResetClearsTails() {
        try {
            val space = Spatial3dProcessor(48000)
            val frame = FloatArray(2)
            var last = 0.25f
            for (room in listOf(0, 2, 1)) {
                Spatial3d.set(true, 100, room)
                check(space.beginBlock())
                repeat(24000) {
                    frame.fill(0.25f)
                    space.process(frame)
                    check(frame[0] == frame[1] && abs(last - frame[0]) < 0.005f)
                    last = frame[0]
                }
            }
            space.clear()
            repeat(3000) {
                frame.fill(0f)
                space.process(frame)
                check(frame[0] == 0f && frame[1] == 0f)
            }
        } finally {
            Spatial3d.set(false, 60, 1)
        }
    }
}
