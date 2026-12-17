package com.symphony.music.playback
import kotlin.math.abs
class BinauralModelTest {
    @org.junit.Test fun impulseAndCentreSymmetry() {
        for (rate in listOf(44100,48000,96000,192000)) {
            val model = BinauralModel(rate); val out = FloatArray(2)
            model.process(1f,0f,out); check(abs(out[0]-.76f)<1e-6); check(out[1]==0f)
            var far = 0f
            repeat(rate/100) { model.process(0f,0f,out); far += out[1] }
            check(abs(far-.24f)<.001f)
            model.reset()
            repeat(rate/10) { model.process(.5f,.5f,out); check(abs(out[0]-out[1])<1e-6) }
            check(abs(out[0]-.5f)<.001f)
            model.reset(); model.process(0f,0f,out); check(out.all { it==0f })
        }
    }

    @org.junit.Test fun farEarDelayAndShadow() {
        for (rate in listOf(44100, 48000, 96000, 192000)) {
            val model = BinauralModel(rate)
            val frame = FloatArray(2)
            var onset = -1
            repeat(rate / 500) { i ->
                model.process(0f, if (i == 0) 1f else 0f, frame)
                if (frame[0] > 0f && onset < 0) onset = i
            }
            check(abs(onset - 0.000261 * rate) < 1.1)

            fun power(hz: Double): Double {
                model.reset()
                var sum = 0.0
                repeat(rate / 10) { i ->
                    val sample = kotlin.math.sin(2 * Math.PI * hz * i / rate).toFloat()
                    model.process(sample, 0f, frame)
                    if (i >= rate / 20) sum += frame[1] * frame[1]
                }
                return sum
            }
            check(power(8000.0) < 0.4 * power(200.0))
        }
    }
}
