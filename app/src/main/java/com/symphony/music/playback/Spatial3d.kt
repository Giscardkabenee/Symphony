package com.symphony.music.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sign
import kotlin.math.tanh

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

/**
 * Son 3D au casque, fait par Symphony lui-même (indépendant de l'effet d'Android).
 *
 * Trois étages, sur les morceaux stéréo :
 * 1. élargissement : la différence gauche/droite (le « côté ») est renforcée ;
 * 2. croisement : chaque oreille reçoit un peu de l'autre canal, retardé d'environ 0,3 ms et
 *    adouci dans les aigus, comme avec des enceintes : le son sort de la tête ;
 * 3. premières réflexions : quelques échos très courts, alternés entre les oreilles, qui donnent
 *    la taille de la pièce.
 * L'intensité glisse doucement à chaque changement, sans clic, et un écrêtage doux protège des saturations.
 */
class Spatial3dProcessor : BaseAudioProcessor() {
    private var rate = 48000
    private var float = false

    private var bufL = FloatArray(0)
    private var bufR = FloatArray(0)
    private var mask = 0
    private var pos = 0

    private var mix = 0f
    private var glide = 0.0002f

    private var itd = 0
    private var crossCoef = 0f
    private var crossL = 0f
    private var crossR = 0f

    private var builtRoom = -1
    private var taps = IntArray(0)
    private var gains = FloatArray(0)
    private var reflCoef = 0f
    private var reflL = 0f
    private var reflR = 0f

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val pcm = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT || inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        // Uniquement la stéréo PCM ; tout le reste passe sans traitement.
        if (!pcm || inputAudioFormat.channelCount != 2) return AudioProcessor.AudioFormat.NOT_SET
        rate = inputAudioFormat.sampleRate
        float = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT

        var size = 1
        while (size < (rate * 0.085).toInt() + 2) size = size shl 1
        bufL = FloatArray(size)
        bufR = FloatArray(size)
        mask = size - 1
        pos = 0

        itd = (rate * 0.00028).toInt().coerceAtLeast(1)
        crossCoef = onePole(900.0)
        // Environ un quart de seconde pour suivre un nouveau réglage.
        glide = (1.0 / (rate * 0.25)).toFloat()
        builtRoom = -1
        return inputAudioFormat
    }

    private fun onePole(hz: Double): Float = (1.0 - exp(-2.0 * PI * hz / rate)).toFloat()

    private fun buildRoom(room: Int) {
        builtRoom = room
        val (ms, g, damp) = when (room) {
            0 -> Triple(doubleArrayOf(2.3, 4.1, 6.7, 9.2), floatArrayOf(0.22f, 0.17f, 0.13f, 0.10f), 6500.0)
            2 -> Triple(
                doubleArrayOf(11.3, 17.9, 26.1, 35.3, 46.7, 59.9, 73.1),
                floatArrayOf(0.22f, 0.19f, 0.16f, 0.13f, 0.11f, 0.08f, 0.06f),
                3500.0,
            )
            else -> Triple(
                doubleArrayOf(5.9, 9.7, 14.3, 19.1, 25.7, 33.1),
                floatArrayOf(0.22f, 0.18f, 0.15f, 0.12f, 0.09f, 0.07f),
                4800.0,
            )
        }
        taps = IntArray(ms.size) { (ms[it] * rate / 1000.0).toInt().coerceIn(1, mask) }
        gains = g
        reflCoef = onePole(damp)
    }

    private fun soft(v: Float): Float {
        val a = abs(v)
        return if (a <= 0.9f) v else sign(v) * (0.9f + 0.1f * tanh((a - 0.9f) / 0.1f))
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val out = replaceOutputBuffer(size)
        val target = if (Spatial3d.enabled) Spatial3d.amount else 0f

        // Effet éteint et déjà retombé à zéro : on recopie tel quel.
        if (target == 0f && mix < 0.0005f) {
            if (mix != 0f) {
                mix = 0f
                clear()
            }
            out.put(inputBuffer)
            out.flip()
            return
        }
        if (builtRoom != Spatial3d.room) buildRoom(Spatial3d.room)

        val input = inputBuffer.order(ByteOrder.nativeOrder())
        val frame = if (float) 8 else 4
        while (input.remaining() >= frame) {
            val l: Float
            val r: Float
            if (float) {
                l = input.getFloat()
                r = input.getFloat()
            } else {
                l = input.getShort() / 32768f
                r = input.getShort() / 32768f
            }

            mix += (target - mix) * glide
            val a = mix

            bufL[pos] = l
            bufR[pos] = r

            // 1. Élargissement.
            val mid = (l + r) * 0.5f
            val side = (l - r) * 0.5f * (1f + 0.7f * a)
            var oL = mid + side
            var oR = mid - side

            // 2. Croisement retardé et adouci.
            val d = (pos - itd) and mask
            crossL += (bufR[d] - crossL) * crossCoef
            crossR += (bufL[d] - crossR) * crossCoef
            oL += crossL * 0.32f * a
            oR += crossR * 0.32f * a

            // 3. Premières réflexions, alternées entre les oreilles.
            var eL = 0f
            var eR = 0f
            for (k in taps.indices) {
                val i = (pos - taps[k]) and mask
                val g = gains[k]
                if (k % 2 == 0) {
                    eL += g * bufL[i]
                    eR += g * bufR[i]
                } else {
                    eL += g * bufR[i]
                    eR += g * bufL[i]
                }
            }
            reflL += (eL - reflL) * reflCoef
            reflR += (eR - reflR) * reflCoef
            oL += reflL * a
            oR += reflR * a

            // Volume compensé pour rester au niveau du son d'origine.
            val norm = 1f / (1f + 0.45f * a)
            oL = soft(oL * norm)
            oR = soft(oR * norm)

            if (float) {
                out.putFloat(oL)
                out.putFloat(oR)
            } else {
                out.putShort((oL * 32767f).toInt().toShort())
                out.putShort((oR * 32767f).toInt().toShort())
            }
            pos = (pos + 1) and mask
        }
        // Un éventuel reste incomplet (ne devrait pas arriver) est recopié.
        while (input.remaining() > 0) out.put(input.get())
        out.flip()
    }

    private fun clear() {
        java.util.Arrays.fill(bufL, 0f)
        java.util.Arrays.fill(bufR, 0f)
        crossL = 0f; crossR = 0f; reflL = 0f; reflR = 0f
    }

    override fun onFlush() {
        clear()
    }

    override fun onReset() {
        bufL = FloatArray(0)
        bufR = FloatArray(0)
        mask = 0
        pos = 0
        mix = 0f
        builtRoom = -1
    }
}
