package com.symphony.music.playback

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp

/** Réglages du son 3D, lus par les processeurs audio des deux lecteurs. */
object Spatial3d {
    @Volatile var enabled: Boolean = false
        private set
    /** Intensité, de 0 à 1. */
    @Volatile var amount: Float = 0.6f
        private set
    /** 0 = Proche, 1 = Salle, 2 = Grande salle. */
    @Volatile var room: Int = 1
        private set

    fun set(enabled: Boolean, amount: Int, room: Int) {
        this.enabled = enabled
        this.amount = (amount / 100f).coerceIn(0f, 1f)
        this.room = room.coerceIn(0, 2)
    }
}

/** Synthetic binaural stereo rendering with smoothed room reflections before peak protection. */
internal class Spatial3dProcessor(private val rate: Int) {
    private var bufL = FloatArray(0)
    private var bufR = FloatArray(0)
    private var mask = 0
    private var pos = 0

    private var mix = 0f
    private var glide = 0.0002f

    private val binaural = BinauralModel(rate)
    private val binauralFrame = FloatArray(2)
    private var roomMix = 1f
    private var roomTarget = 1
    private var roomTaps = emptyArray<IntArray>()
    private val roomGains = arrayOf(floatArrayOf(.12f,.09f,.06f), floatArrayOf(.13f,.09f,.07f), floatArrayOf(.14f,.10f,.08f))
    private val roomWeights = floatArrayOf(0f,1f,0f)
    private var reflL = 0f
    private var reflR = 0f
    private var reflCoef = 0f

    init {
        var size = 1
        while (size < (rate * 0.085).toInt() + 2) size = size shl 1
        bufL = FloatArray(size)
        bufR = FloatArray(size)
        mask = size - 1
        pos = 0

        clear()
        glide = (1.0 - exp(-1.0 / (rate * 0.08))).toFloat()
        roomTaps = arrayOf(doubleArrayOf(2.3,4.1,6.7), doubleArrayOf(5.9,14.3,25.7), doubleArrayOf(11.3,26.1,46.7)).map { ms -> IntArray(ms.size) { (ms[it]*rate/1000).toInt().coerceIn(1,mask) } }.toTypedArray()
        reflCoef = (1.0-exp(-2.0*PI*4800/rate)).toFloat()
    }

    private var target = 0f

    fun beginBlock(): Boolean {
        target = if (Spatial3d.enabled) Spatial3d.amount else 0f
        roomTarget = Spatial3d.room
        if (target == 0f && mix < 0.0005f) {
            if (mix != 0f) clear()
            return false
        }
        return true
    }

    fun process(stereoFrame: FloatArray) {
        val safeL = AudioSafety.clean(stereoFrame[0])
        val safeR = AudioSafety.clean(stereoFrame[1])
        mix += (target - mix) * glide
        val a = mix
        bufL[pos] = safeL
        bufR[pos] = safeR
        binaural.process(safeL, safeR, binauralFrame)
        var eL = 0f
        var eR = 0f
        for (room in roomWeights.indices) {
            val targetWeight = if (room == roomTarget) 1f else 0f
            roomWeights[room] += (targetWeight-roomWeights[room])*glide
            for (k in roomTaps[room].indices) {
                val i = (pos-roomTaps[room][k]) and mask
                val g = roomGains[room][k]*roomWeights[room]
                eL += g * if (k%2==0) bufL[i] else bufR[i]
                eR += g * if (k%2==0) bufR[i] else bufL[i]
            }
        }
        reflL += (eL-reflL)*reflCoef
        reflR += (eR-reflR)*reflCoef
        // Reduce reflections for centre-dominant material to preserve vocals.
        val sideRatio = (abs(safeL-safeR)/(abs(safeL)+abs(safeR)+0.001f)).coerceIn(0f,1f)
        roomMix += ((0.35f+0.65f*sideRatio)-roomMix)*glide
        val wetL = (binauralFrame[0]+reflL*roomMix)*0.8f
        val wetR = (binauralFrame[1]+reflR*roomMix)*0.8f
        stereoFrame[0] = safeL+(wetL-safeL)*a
        stereoFrame[1] = safeR+(wetR-safeR)*a
        pos = (pos + 1) and mask
    }

    fun clear() {
        mix = 0f
        roomWeights.fill(0f)
        roomWeights[Spatial3d.room] = 1f
        bufL.fill(0f)
        bufR.fill(0f)
        binaural.reset()
        pos = 0
        reflL = 0f
        reflR = 0f
        roomMix = 0.35f
    }
}
