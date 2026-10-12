package com.symphony.music.data

import android.content.Context
import android.content.SharedPreferences
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/**
 * Time spent listening, kept month by month on the phone: total, hour of the day, artists, songs
 * and days. Fed by the player, read by the "your listening" card. Nothing leaves the phone.
 */
object ListeningStats {
    class Month(
        val key: String,
        val ms: Long,
        /** Listening time by hour of the day, 0 to 23. */
        val hours: LongArray,
        val artists: Map<String, Long>,
        val songs: Map<Long, Long>,
        /** Days of the month with some listening. */
        val days: Set<Int>,
    )

    /** Bumps each time new listening time is written, so the card refreshes. */
    val version = MutableStateFlow(0)

    private var prefs: SharedPreferences? = null
    private var current: Month? = null
    private var songId: Long = -1
    private var artist: String? = null
    private var since = 0L

    fun init(context: Context) {
        if (prefs == null) prefs = context.applicationContext.getSharedPreferences("listening", Context.MODE_PRIVATE)
    }

    fun key(offset: Int = 0): String {
        val c = Calendar.getInstance()
        if (offset != 0) c.add(Calendar.MONTH, offset)
        return "%04d-%02d".format(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1)
    }

    /** A song started (or carried on) playing. */
    @Synchronized
    fun begin(id: Long?, artistName: String?) {
        end()
        if (id == null || id < 0) return
        songId = id
        artist = artistName?.takeIf { it.isNotBlank() }
        since = SystemClock.elapsedRealtime()
    }

    /** Playback paused or moved on: what was heard is added to this month. */
    @Synchronized
    fun end() {
        val start = since
        since = 0L
        if (start == 0L || songId < 0) return
        val heard = SystemClock.elapsedRealtime() - start
        // Short blips (skips) and impossible spans (phone asleep with a stuck clock) are ignored.
        if (heard < 3_000 || heard > 6 * 3_600_000L) return
        add(songId, artist, heard)
    }

    /** Writes the running span without stopping it, so a long session is never lost. */
    @Synchronized
    fun checkpoint() {
        if (since == 0L) return
        val id = songId
        val name = artist
        end()
        begin(id, name)
    }

    private fun add(id: Long, artistName: String?, heard: Long) {
        val store = prefs ?: return
        val k = key()
        val m = month(k)
        val now = Calendar.getInstance()
        val hours = m.hours.copyOf().also { it[now.get(Calendar.HOUR_OF_DAY)] += heard }
        val artists = m.artists.toMutableMap().also { map -> artistName?.let { map[it] = (map[it] ?: 0L) + heard } }
        val songs = m.songs.toMutableMap().also { it[id] = (it[id] ?: 0L) + heard }
        val days = m.days + now.get(Calendar.DAY_OF_MONTH)
        val fresh = Month(k, m.ms + heard, hours, artists, songs, days)
        current = fresh
        runCatching { store.edit().putString("m_$k", encode(fresh)).apply() }
        version.value++
    }

    /** One month of listening; [offset] 0 is this month, -1 the one before. */
    @Synchronized
    fun month(context: Context, offset: Int = 0): Month {
        init(context)
        return month(key(offset))
    }

    private fun month(k: String): Month {
        current?.takeIf { it.key == k }?.let { return it }
        val raw = prefs?.getString("m_$k", null)
        val m = decode(k, raw)
        if (k == key()) current = m
        return m
    }

    private fun encode(m: Month): String = JSONObject().apply {
        put("ms", m.ms)
        put("h", JSONArray(m.hours.toList()))
        put("a", JSONObject().also { o -> m.artists.forEach { (name, ms) -> o.put(name, ms) } })
        put("s", JSONObject().also { o -> m.songs.forEach { (id, ms) -> o.put(id.toString(), ms) } })
        put("d", JSONArray(m.days.toList()))
    }.toString()

    private fun decode(k: String, raw: String?): Month {
        if (raw.isNullOrBlank()) return Month(k, 0L, LongArray(24), emptyMap(), emptyMap(), emptySet())
        return try {
            val o = JSONObject(raw)
            val h = o.optJSONArray("h")
            val hours = LongArray(24) { i -> h?.optLong(i) ?: 0L }
            val artists = HashMap<String, Long>()
            o.optJSONObject("a")?.let { a -> a.keys().forEach { artists[it] = a.optLong(it) } }
            val songs = HashMap<Long, Long>()
            o.optJSONObject("s")?.let { s -> s.keys().forEach { id -> id.toLongOrNull()?.let { songs[it] = s.optLong(id) } } }
            val days = HashSet<Int>()
            o.optJSONArray("d")?.let { d -> for (i in 0 until d.length()) days += d.optInt(i) }
            Month(k, o.optLong("ms"), hours, artists, songs, days)
        } catch (e: Exception) {
            Month(k, 0L, LongArray(24), emptyMap(), emptyMap(), emptySet())
        }
    }
}
