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
 * is used when the file has one; otherwise several excerpts are measured once, on the phone, and
 * the result is kept. The gain itself is applied by the audio processor of each player.
 */
object Loudness {
    @Volatile private var enabled = false

    fun setEnabled(value: Boolean, context: Context, player: ExoPlayer, scope: CoroutineScope) {
        if (enabled == value) return
        enabled = value
        if (!value) return
        select(context.applicationContext, 0, player.currentMediaItem, scope)
        val next = player.nextMediaItemIndex
        if (next != C.INDEX_UNSET) prepare(context.applicationContext, player.getMediaItemAt(next), scope)
    }

    /** Linear gain wanted on each player (0 = main, 1 = AutoMix's second player). */
    @Volatile private var gains = floatArrayOf(1f, 1f)
    private val playing = arrayOfNulls<String>(2)

    /** Measured loudness of each song, in dBFS (average power of the louder passages). */
    private val measured = ConcurrentHashMap<String, Float>()
    /** ReplayGain track gain read from the file's tags, in dB. */
    private val tagged = ConcurrentHashMap<String, Float>()
    private val pending = ConcurrentHashMap.newKeySet<String>()
    private var loaded = false
    private val analysis = Dispatchers.IO.limitedParallelism(1)

    private const val TARGET_DB = -14f

    fun gain(role: Int): Float = if (enabled) gains[role] else 1f

    private fun file(context: Context) = File(context.filesDir, "loudness-v2.tsv")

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
                val db = replayGain(tracks)?.takeIf { it.isFinite() } ?: return
                tagged[id] = db
                if (playing[role] == id) apply(role, id)
            }
        })
    }

    private fun select(context: Context, role: Int, item: MediaItem?, scope: CoroutineScope) {
        val id = item?.mediaId
        playing[role] = id
        if (id == null) {
            val next = gains.copyOf(); next[role] = 1f; gains = next
            return
        }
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
        if (!enabled) return
        val id = item.mediaId
        val uri: Uri = item.localConfiguration?.uri ?: item.requestMetadata.mediaUri ?: return
        // Radio streams cannot be measured ahead.
        if ((id.toLongOrNull() ?: -1L) < 0) return
        scope.launch {
            if (tagged.containsKey(id)) return@launch
            withContext(Dispatchers.IO) { load(context) }
            if (measured.containsKey(id)) {
                for (r in 0..1) if (playing[r] == id) apply(r, id)
                return@launch
            }
            if (!pending.add(id)) return@launch
            val db = try { withContext(analysis) { if (!enabled || tagged.containsKey(id)) null else measure(context, uri) } } finally { pending.remove(id) }
            if (db != null) {
                measured[id] = db
                withContext(Dispatchers.IO) { save(context, id, db) }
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
                if (p.size == 2) p[1].toFloatOrNull()?.takeIf { it.isFinite() }?.let { measured[p[0]] = it }
            }
        }
    }

    @Synchronized
    private fun save(context: Context, id: String, db: Float) {
        // Only new measurements reach this point. Avoid rewriting the library per track.
        runCatching { file(context).appendText("$id\t$db\n") }
    }

    /** Sampled gated RMS estimate, not BS.1770 integrated LUFS. */
    private fun measure(context: Context, uri: Uri): Float? = try {
        val powers = DoubleArray(900)
        var count = 0
        var sum = 0.0
        for (start in listOf(0L, 30_000L, 60_000L)) {
            SilenceScanner.decodeLevels(context, uri, start, start + 15_000L, 50) { _, _, rms ->
                if (rms.isFinite() && rms > 0.003f && count < powers.size) {
                    powers[count] = rms.toDouble() * rms
                    sum += powers[count++]
                }
                enabled && count < powers.size
            }
        }
        if (!enabled || count < 20) null else {
            val gate = sum / count * 0.1
            var included = 0
            sum = 0.0
            for (i in 0 until count) {
                if (powers[i] >= gate) {
                    sum += powers[i]
                    included++
                }
            }
            (10 * log10(sum / included)).toFloat()
        }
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
