package com.symphony.music.playback

import android.content.Context
import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.log10
import kotlin.math.pow

/**
 * Volume normalization: every song comes out at about the same loudness. The song's ReplayGain tag
 * is used when the file has one; otherwise 30 seconds of it are measured once, on the phone, and
 * the result is kept. The gain itself is applied by the audio processor of each player.
 */
object Loudness {
    @Volatile var enabled = false

    /** Linear gain wanted on each player (0 = main, 1 = AutoMix's second player). */
    @Volatile private var gains = floatArrayOf(1f, 1f)
    private val playing = arrayOfNulls<String>(2)

    /** Measured loudness of each song, in dBFS (average power of the louder passages). */
    private val measured = ConcurrentHashMap<String, Float>()
    /** ReplayGain track gain read from the file's tags, in dB. */
    private val tagged = ConcurrentHashMap<String, Float>()
    private val pending = ConcurrentHashMap.newKeySet<String>()
    private var loaded = false

    private const val TARGET_DB = -14f

    fun gain(role: Int): Float = if (enabled) gains[role] else 1f

    private fun file(context: Context) = File(context.filesDir, "loudness.tsv")

    /** Lets [player] keep its gain in step with the song it carries. */
    fun follow(context: Context, player: ExoPlayer, role: Int, scope: CoroutineScope) {
        val app = context.applicationContext
        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                select(app, role, mediaItem, scope)
                // The next song is measured ahead, so it starts at the right level.
                if (role == 0) {
                    val next = player.nextMediaItemIndex
                    if (next != C.INDEX_UNSET) prepare(app, player.getMediaItemAt(next), scope)
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                val id = player.currentMediaItem?.mediaId ?: return
                val db = replayGain(tracks) ?: return
                tagged[id] = db
                if (playing[role] == id) apply(role, id)
            }
        })
    }

    private fun select(context: Context, role: Int, item: MediaItem?, scope: CoroutineScope) {
        val id = item?.mediaId
        playing[role] = id
        if (id == null) return
        apply(role, id)
        prepare(context, item, scope)
    }

    private fun apply(role: Int, id: String) {
        val db = tagged[id]?.let { it + 4f } // ReplayGain aims at -18 LUFS; Symphony a little louder.
            ?: measured[id]?.let { TARGET_DB - it }
            ?: 0f
        val next = gains.copyOf()
        next[role] = 10f.pow(db.coerceIn(-12f, 8f) / 20f)
        gains = next
    }

    private fun prepare(context: Context, item: MediaItem, scope: CoroutineScope) {
        val id = item.mediaId
        val uri: Uri = item.localConfiguration?.uri ?: item.requestMetadata.mediaUri ?: return
        // Radio streams cannot be measured ahead.
        if ((id.toLongOrNull() ?: -1L) < 0) return
        scope.launch {
            withContext(Dispatchers.IO) { load(context) }
            if (measured.containsKey(id) || !pending.add(id)) return@launch
            val db = withContext(Dispatchers.Default) { measure(context, uri) }
            pending.remove(id)
            if (db != null) {
                measured[id] = db
                withContext(Dispatchers.IO) { save(context) }
            }
            for (role in 0..1) if (playing[role] == id) apply(role, id)
        }
    }

    @Synchronized
    private fun load(context: Context) {
        if (loaded) return
        loaded = true
        runCatching {
            file(context).takeIf { it.exists() }?.readLines()?.forEach { line ->
                val p = line.split('\t')
                if (p.size == 2) p[1].toFloatOrNull()?.let { measured[p[0]] = it }
            }
        }
    }

    @Synchronized
    private fun save(context: Context) {
        runCatching { file(context).writeText(measured.entries.joinToString("\n") { "${it.key}\t${it.value}" }) }
    }

    /** 30 seconds from about a third into the song; quiet windows are left out. */
    private fun measure(context: Context, uri: Uri): Float? = try {
        val powers = ArrayList<Double>(700)
        // The length is unknown here: start 45 s in, which lands past most intros.
        SilenceScanner.decodeLevels(context, uri, 45_000, 75_000, 50) { _, _, rms ->
            if (rms > 0.003f) powers += rms.toDouble() * rms
            powers.size < 700
        }
        if (powers.size < 60) {
            // Short song: measure from the start instead.
            powers.clear()
            SilenceScanner.decodeLevels(context, uri, 0, 30_000, 50) { _, _, rms ->
                if (rms > 0.003f) powers += rms.toDouble() * rms
                powers.size < 700
            }
        }
        if (powers.size < 40) null else (10 * log10(powers.average().coerceAtLeast(1e-9))).toFloat()
    } catch (e: Exception) {
        null
    }

    /** The REPLAYGAIN_TRACK_GAIN tag (Vorbis comment or ID3 TXXX), whatever the container. */
    private fun replayGain(tracks: Tracks): Float? {
        val pattern = Regex("(?i)replaygain_track_gain\\D{0,40}?([-+]?\\d+(?:[.,]\\d+)?)")
        for (group in tracks.groups) {
            if (group.type != C.TRACK_TYPE_AUDIO) continue
            for (i in 0 until group.length) {
                val metadata = group.getTrackFormat(i).metadata ?: continue
                for (k in 0 until metadata.length()) {
                    val text = metadata.get(k).toString()
                    pattern.find(text)?.let { m -> m.groupValues[1].replace(',', '.').toFloatOrNull()?.let { return it } }
                }
            }
        }
        return null
    }
}
