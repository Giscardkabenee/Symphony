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
fun ListeningStrip(onReplay: () -> Unit) {
    val context = LocalContext.current
    val version by ListeningStats.version.collectAsStateWithLifecycle()
    val month = remember(version) { ListeningStats.month(context) }
    val type = listenerType(month)
    val minutes = month.ms / 60_000
    val white = Color.White
    Row(
        Modifier
            .padding(horizontal = 20.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF2E1A7A), Color(0xFF9B2C7A), Color(0xFFE5793A))))
            .clickable(onClick = onReplay)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.listen_title, monthName(0)).uppercase(),
                color = white.copy(alpha = 0.8f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, maxLines = 1,
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text(NumberFormat.getIntegerInstance().format(minutes), color = white, fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 38.sp)
                Spacer(Modifier.width(8.dp))
                Text(pluralStringResource(R.plurals.listen_minutes, minutes.toInt()), color = white.copy(alpha = 0.85f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 6.dp))
            }
            Spacer(Modifier.height(6.dp))
            Row(
                Modifier.clip(CircleShape).background(white.copy(alpha = 0.18f)).padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(type.icon, contentDescription = null, tint = white, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(type.name), color = white, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(46.dp).clip(CircleShape).background(white.copy(alpha = 0.2f)), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.BarChart, contentDescription = null, tint = white)
            }
            Spacer(Modifier.height(4.dp))
            Text("Replay ›", color = white.copy(alpha = 0.9f), fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}
