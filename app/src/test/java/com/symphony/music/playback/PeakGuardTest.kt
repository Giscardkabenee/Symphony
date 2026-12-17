package com.symphony.music.playback
import kotlin.math.abs
class PeakGuardTest {
    @org.junit.Test fun linkedGainInvalidInputAndReset() {
        for (rate in listOf(44100,48000,96000,192000)) {
            val guard = PeakGuard(rate)
            val frame = floatArrayOf(0.2f,-0.1f)
            guard.process(frame); check(frame[0] == 0.2f)
            for (i in 0..20000) {
                frame[0] = i / 1000f; frame[1] = -frame[0]/2
                guard.process(frame)
                check(abs(frame[0]) <= 0.891251f)
                check(abs(frame[1] + frame[0]/2) < 0.000001f)
            }
            frame[0] = Float.NaN; frame[1] = Float.POSITIVE_INFINITY
            guard.process(frame); check(frame.all { it == 0f })
            guard.reset(); frame[0]=0.2f; guard.process(frame); check(frame[0]==0.2f)
        }
    }
}
