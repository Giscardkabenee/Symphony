package com.symphony.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.symphony.music.PlayerViewModel
import com.symphony.music.R
import com.symphony.music.data.ListeningStats
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private class ListenerType(val icon: ImageVector, val name: Int, val description: Int, val arg: Any? = null)

/** What kind of listener this month shows, from the hours, the artists and the days. */
private fun listenerType(month: ListeningStats.Month): ListenerType {
    val total = month.ms.coerceAtLeast(1).toFloat()
    val night = listOf(22, 23, 0, 1, 2, 3).sumOf { month.hours[it] } / total
    val morning = (5..9).sumOf { month.hours[it] } / total
    val top = month.artists.maxByOrNull { it.value }
    val today = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
    return when {
        month.ms < 30 * 60_000L -> ListenerType(Icons.Rounded.HourglassTop, R.string.type_new, R.string.type_new_desc)
        night > 0.35f -> ListenerType(Icons.Rounded.NightsStay, R.string.type_night, R.string.type_night_desc)
        morning > 0.35f -> ListenerType(Icons.Rounded.WbSunny, R.string.type_early, R.string.type_early_desc)
        top != null && top.value / total > 0.4f -> ListenerType(Icons.Rounded.Favorite, R.string.type_loyal, R.string.type_loyal_desc, top.key)
        month.artists.size >= 25 -> ListenerType(Icons.Rounded.Explore, R.string.type_explorer, R.string.type_explorer_desc, month.artists.size)
        today >= 7 && month.days.size >= today * 0.75f -> ListenerType(Icons.Rounded.EventAvailable, R.string.type_regular, R.string.type_regular_desc)
        else -> ListenerType(Icons.Rounded.AutoAwesome, R.string.type_eclectic, R.string.type_eclectic_desc)
    }
}

private fun monthName(offset: Int): String {
    val c = Calendar.getInstance()
    c.add(Calendar.MONTH, offset)
    return SimpleDateFormat("LLLL", Locale.getDefault()).format(c.time).replaceFirstChar { it.titlecase(Locale.getDefault()) }
}

/**
 * "Your month in music": minutes listened, a listener type, the top artist and song, all counted on
 * the phone. In the spirit of the yearly recaps of the streaming apps, but every month.
 */
@Composable
fun ListeningCard(vm: PlayerViewModel, photos: Boolean, onArtist: (String) -> Unit, onReplay: () -> Unit = {}) {
    val context = LocalContext.current
    val version by ListeningStats.version.collectAsStateWithLifecycle()
    val songs by vm.songs.collectAsStateWithLifecycle()
    val month = remember(version) { ListeningStats.month(context) }
    val last = remember(version) { ListeningStats.month(context, -1) }
    val type = listenerType(month)
    val minutes = month.ms / 60_000
    val topArtist = month.artists.maxByOrNull { it.value }
    val topSong = remember(month, songs) {
        month.songs.entries.sortedByDescending { it.value }.firstNotNullOfOrNull { e -> songs.firstOrNull { it.id == e.key }?.let { it to e.value } }
    }
    val white = Color.White
    Column(
        Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF2E1A7A), Color(0xFF9B2C7A), Color(0xFFE5793A))))
            .clickable(onClick = onReplay)
            .padding(20.dp),
    ) {
        Text(
            stringResource(R.string.listen_title, monthName(0)).uppercase(),
            color = white.copy(alpha = 0.8f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp,
        )
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.Bottom) {
            Text(NumberFormat.getIntegerInstance().format(minutes), color = white, fontSize = 52.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 52.sp)
            Spacer(Modifier.width(10.dp))
            Text(pluralStringResource(R.plurals.listen_minutes, minutes.toInt()), color = white.copy(alpha = 0.85f), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 9.dp))
        }
        val notes = buildList {
            if (month.days.isNotEmpty()) add(pluralStringResource(R.plurals.listen_days, month.days.size, month.days.size))
            if (last.ms > 0 && month.ms > 0) {
                val change = ((month.ms - last.ms) * 100 / last.ms).toInt()
                add(stringResource(R.string.listen_vs, (if (change >= 0) "+" else "") + change + " %", monthName(-1).lowercase()))
            }
        }
        if (notes.isNotEmpty()) {
            Text(notes.joinToString(" · "), color = white.copy(alpha = 0.75f), fontSize = 13.sp)
        }
        Spacer(Modifier.height(16.dp))
        // The listener type, as a badge.
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(white.copy(alpha = 0.16f)).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(white.copy(alpha = 0.22f)), contentAlignment = Alignment.Center) {
                Icon(type.icon, contentDescription = null, tint = white, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(type.name), color = white, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                val description = if (type.arg != null) stringResource(type.description, type.arg) else stringResource(type.description)
                Text(description, color = white.copy(alpha = 0.8f), fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        if (topArtist != null || topSong != null) {
            Spacer(Modifier.height(12.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (topArtist != null) {
                    TopTile(
                        label = stringResource(R.string.listen_top_artist),
                        title = topArtist.key,
                        minutes = topArtist.value / 60_000,
                        modifier = Modifier.weight(1f),
                        onClick = { onArtist(topArtist.key) },
                    ) { ArtistAvatar(topArtist.key, photos, Modifier.size(42.dp)) }
                }
                if (topSong != null) {
                    val (song, ms) = topSong
                    TopTile(
                        label = stringResource(R.string.listen_top_song),
                        title = song.title,
                        minutes = ms / 60_000,
                        modifier = Modifier.weight(1f),
                        onClick = { vm.play(listOf(song), 0) },
                    ) { Artwork(song.albumId, song.title, Modifier.size(42.dp), RoundedCornerShape(10.dp)) }
                }
            }
        }
    }
}

@Composable
private fun TopTile(label: String, title: String, minutes: Long, modifier: Modifier, onClick: () -> Unit, image: @Composable () -> Unit) {
    val white = Color.White
    Row(
        modifier.clip(RoundedCornerShape(18.dp)).background(Color.Black.copy(alpha = 0.18f)).clickable(onClick = onClick).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        image()
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(label.uppercase(), color = white.copy(alpha = 0.7f), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.6.sp, maxLines = 1)
            Text(title, color = white, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(stringResource(R.string.listen_min, minutes.toInt()), color = white.copy(alpha = 0.75f), fontSize = 12.sp, maxLines = 1)
        }
    }
}

/** The compact version for the home screen: minutes, listener type and a way into Replay. */
@Composable
fun ListeningStrip(photos: Boolean) {
    val context = LocalContext.current
    val version by ListeningStats.version.collectAsStateWithLifecycle()
    val month = remember(version) { ListeningStats.month(context) }
    val before = remember(version) { ListeningStats.month(context, -1) }
    val today = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
    val minutes = month.ms / 60_000
    // Compared with the same days of last month, so the start of a month is not unfair.
    val beforeMs = before.dayMs.filterKeys { it <= today }.values.sum()
    val trend = if (beforeMs > 0) ((month.ms - beforeMs) * 100 / beforeMs).toInt() else null
    val lastMonth = remember { SimpleDateFormat("MMM", Locale.getDefault()).format(Calendar.getInstance().apply { add(Calendar.MONTH, -1) }.time).trimEnd('.') }
    val topArtist = month.artists.maxByOrNull { it.value }?.key
    val scheme = MaterialTheme.colorScheme
    val tile = Modifier.height(122.dp).clip(RoundedCornerShape(20.dp)).background(scheme.surfaceContainerHigh).padding(12.dp)
    Row(Modifier.padding(horizontal = 20.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        // Minutes this month, and how it compares.
        Column(tile.weight(1f), verticalArrangement = Arrangement.SpaceBetween) {
            StripLabel(stringResource(R.string.listen_minutes_label))
            Column {
                Text(NumberFormat.getIntegerInstance().format(minutes), fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 28.sp, maxLines = 1)
                if (trend != null) {
                    val up = trend >= 0
                    Text(
                        (if (up) "▲ " else "▼ ") + stringResource(R.string.listen_trend, kotlin.math.abs(trend), lastMonth),
                        fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = if (up) Color(0xFF22A06B) else Color(0xFFE5484D),
                    )
                } else {
                    Text(pluralStringResource(R.plurals.listen_minutes, minutes.toInt()), fontSize = 11.sp, color = scheme.onSurfaceVariant, maxLines = 1)
                }
            }
        }
        // The artist heard most.
        Column(tile.weight(1f), verticalArrangement = Arrangement.SpaceBetween) {
            StripLabel(stringResource(R.string.listen_top_artist))
            Column {
                if (topArtist != null) {
                    ArtistAvatar(topArtist, photos, Modifier.size(38.dp))
                    Spacer(Modifier.height(4.dp))
                    Text(topArtist, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                } else {
                    Text("—", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
        // Days with music so far this month.
        Column(tile.weight(1f), verticalArrangement = Arrangement.SpaceBetween) {
            StripLabel(stringResource(R.string.listen_days_label))
            Column {
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("${month.days.size}", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 28.sp)
                    Text("/$today", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = scheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 3.dp))
                }
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth().height(5.dp).clip(CircleShape).background(scheme.onSurface.copy(alpha = 0.1f))) {
                    Box(Modifier.fillMaxWidth((month.days.size.toFloat() / today).coerceIn(0f, 1f)).height(5.dp).clip(CircleShape).background(Color(0xFFEC4899)))
                }
            }
        }
    }
}

@Composable
private fun StripLabel(text: String) {
    Text(text, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
}
