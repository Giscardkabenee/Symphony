package com.symphony.music.playback
import kotlin.math.abs
class BinauralModelTest {
    @org.junit.Test fun verify() {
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
}
