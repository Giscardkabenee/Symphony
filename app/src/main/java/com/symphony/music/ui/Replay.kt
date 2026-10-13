package com.symphony.music.ui

import android.content.Intent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.IosShare
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.symphony.music.PlayerViewModel
import com.symphony.music.R
import com.symphony.music.data.AlbumInfo
import com.symphony.music.data.ListeningStats
import com.symphony.music.data.Song
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/** What the Replay page shows for one period, ready to draw. */
private class Recap(
    val minutes: Long,
    val songs: List<Pair<Song, Long>>,
    val artists: List<Pair<String, Long>>,
    val albums: List<Pair<AlbumInfo, Long>>,
    val songCount: Int,
    val artistCount: Int,
    val albumCount: Int,
    /** Hour of the day with the most listening, or -1. */
    val peakHour: Int,
    /** "yyyy-MM-dd" and minutes of the biggest day, if known. */
    val bigDay: Pair<String, Long>?,
)

private fun recap(period: ListeningStats.Period, library: List<Song>, albums: List<AlbumInfo>): Recap {
    val byId = library.associateBy { it.id }
    val songs = period.songs.entries.mapNotNull { e -> byId[e.key]?.let { it to e.value } }.sortedByDescending { it.second }
    val albumById = albums.associateBy { it.id }
    val albumMs = HashMap<Long, Long>()
    songs.forEach { (s, ms) -> albumMs[s.albumId] = (albumMs[s.albumId] ?: 0L) + ms }
    val topAlbums = albumMs.entries.mapNotNull { e -> albumById[e.key]?.let { it to e.value } }.sortedByDescending { it.second }
    val peak = period.hours.indices.maxByOrNull { period.hours[it] }?.takeIf { period.hours[it] > 0 } ?: -1
    val big = period.dayMs.maxByOrNull { it.value }?.let { it.key to it.value / 60_000 }
    return Recap(
        minutes = period.ms / 60_000,
        songs = songs,
        artists = period.artists.entries.map { it.key to it.value }.sortedByDescending { it.second },
        albums = topAlbums,
        songCount = songs.size,
        artistCount = period.artists.size,
        albumCount = topAlbums.size,
        peakHour = peak,
        bigDay = big,
    )
}

private fun monthLabel(): String =
    SimpleDateFormat("LLLL yyyy", Locale.getDefault()).format(Calendar.getInstance().time).replaceFirstChar { it.titlecase(Locale.getDefault()) }

private fun dayLabel(key: String): String = runCatching {
    val date = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(key)!!
    SimpleDateFormat("d MMMM", Locale.getDefault()).format(date)
}.getOrDefault(key)

/** Colours of the cards and of the story slides. */
private val ReplayGradients = listOf(
    listOf(Color(0xFF1F3B2C), Color(0xFF3E6B3A)),
    listOf(Color(0xFF2B2F6B), Color(0xFF5B4BB0)),
    listOf(Color(0xFF4A1E4F), Color(0xFF9B2C7A)),
    listOf(Color(0xFF5A1A3A), Color(0xFFB0306F)),
    listOf(Color(0xFF3B2A1A), Color(0xFF8A5A2B)),
)

/**
 * Replay: the listening of this month, this year or ever, in cards, top fives and habits, with a
 * story to share. Everything is counted on the phone.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReplayScreen(vm: PlayerViewModel, onBack: () -> Unit, onArtist: (String) -> Unit, onAlbum: (Long) -> Unit) {
    val context = LocalContext.current
    val library by vm.songs.collectAsStateWithLifecycle()
    val albums by vm.albums.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val version by ListeningStats.version.collectAsStateWithLifecycle()
    var kind by remember { mutableIntStateOf(1) }
    val data = remember(kind, version, library, albums) { recap(ListeningStats.period(context, kind), library, albums) }
    val periodLabel = when (kind) {
        0 -> monthLabel()
        1 -> Calendar.getInstance().get(Calendar.YEAR).toString()
        else -> stringResource(R.string.r_all_time)
    }
    var story by remember { mutableStateOf(false) }
    if (story) ReplayStory(data, periodLabel, settings.artistPhotos) { story = false }

    LazyColumn(contentPadding = PaddingValues(bottom = BarSpace)) {
        item {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 4.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.back)) }
            }
            Text("Replay", fontSize = 36.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 20.dp))
            Text(periodLabel, fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(start = 20.dp))
            Spacer(Modifier.height(14.dp))
            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(R.string.r_this_month, R.string.r_this_year, R.string.r_all_time).forEachIndexed { i, label ->
                    val on = kind == i
                    Text(
                        stringResource(label),
                        fontSize = 14.sp,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold,
                        color = if (on) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (on) MaterialTheme.colorScheme.selection else MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable { kind = i }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        // ---- Cards: minutes, then the number ones.
        item {
            val pager = rememberPagerState { 4 }
            HorizontalPager(
                state = pager,
                contentPadding = PaddingValues(start = 20.dp, end = 44.dp),
                pageSpacing = 12.dp,
            ) { page ->
                val brush = Brush.linearGradient(ReplayGradients[page % ReplayGradients.size])
                Column(
                    Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(26.dp)).background(brush).padding(18.dp),
                ) {
                    Text(stringResource(R.string.r_experience).uppercase(), color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Spacer(Modifier.weight(1f))
                    when (page) {
                        0 -> {
                            Text(data.minutes.toString(), color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 44.sp)
                            Text(stringResource(R.string.r_minutes).uppercase(), color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                        }
                        1 -> CardTop(data.artists.firstOrNull()?.first, stringResource(R.string.r_top_artist), data.artists.firstOrNull()?.second) {
                            data.artists.firstOrNull()?.let { ArtistAvatar(it.first, settings.artistPhotos, Modifier.size(56.dp)) }
                        }
                        2 -> CardTop(data.songs.firstOrNull()?.first?.title, stringResource(R.string.r_top_song), data.songs.firstOrNull()?.second) {
                            data.songs.firstOrNull()?.let { Artwork(it.first.albumId, it.first.title, Modifier.size(56.dp), RoundedCornerShape(10.dp)) }
                        }
                        else -> CardTop(data.albums.firstOrNull()?.first?.title, stringResource(R.string.r_top_album), data.albums.firstOrNull()?.second) {
                            data.albums.firstOrNull()?.let { Artwork(it.first.id, it.first.title, Modifier.size(56.dp), RoundedCornerShape(10.dp)) }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            ActionRow(Icons.Rounded.PlayArrow, stringResource(R.string.r_play)) {
                val list = data.songs.take(30).map { it.first }
                if (list.isNotEmpty()) vm.play(list, 0)
            }
        }
        if (data.minutes == 0L && data.songs.isEmpty()) {
            item { EmptyState(stringResource(R.string.r_empty)) }
            return@LazyColumn
        }
        // ---- Top fives.
        item { SectionHeader(stringResource(R.string.r_top_songs)) }
        data.songs.take(5).forEachIndexed { i, (song, ms) ->
            item {
                RankRow(i + 1, song.title, song.artist + " · " + minutesText(ms), onClick = { vm.play(data.songs.take(30).map { it.first }, i) }) {
                    Artwork(song.albumId, song.title, Modifier.size(48.dp), RoundedCornerShape(8.dp))
                }
            }
        }
        item { SectionHeader(stringResource(R.string.r_top_artists)) }
        data.artists.take(5).forEachIndexed { i, (name, ms) ->
            item {
                RankRow(i + 1, name, minutesText(ms), onClick = { onArtist(name) }) {
                    ArtistAvatar(name, settings.artistPhotos, Modifier.size(48.dp))
                }
            }
        }
        item { SectionHeader(stringResource(R.string.r_top_albums)) }
        data.albums.take(5).forEachIndexed { i, (album, ms) ->
            item {
                RankRow(i + 1, album.title, album.artist + " · " + minutesText(ms), onClick = { onAlbum(album.id) }) {
                    Artwork(album.id, album.title, Modifier.size(48.dp), RoundedCornerShape(8.dp))
                }
            }
        }
        // ---- Habits.
        item {
            SectionHeader(stringResource(R.string.r_pattern))
            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    data.songCount to R.string.r_songs,
                    data.artistCount to R.string.r_artists,
                    data.albumCount to R.string.r_albums,
                ).forEach { (count, label) ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(count.toString(), fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                        Text(stringResource(label), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (data.peakHour >= 0) Text(stringResource(R.string.r_peak, data.peakHour), color = MaterialTheme.colorScheme.onSurfaceVariant)
                data.bigDay?.let { (day, min) ->
                    Text(stringResource(R.string.r_big_day, dayLabel(day), min.toInt()), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(14.dp))
            ActionRow(Icons.Rounded.IosShare, stringResource(R.string.r_share)) { story = true }
        }
    }
}

@Composable
private fun minutesText(ms: Long): String = stringResource(R.string.listen_min, (ms / 60_000).toInt())

@Composable
private fun CardTop(title: String?, label: String, ms: Long?, image: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        image()
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title ?: "—", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                label.uppercase() + (ms?.let { " · " + (it / 60_000) + " min" } ?: ""),
                color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
            )
        }
    }
}

@Composable
private fun ActionRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.padding(horizontal = 20.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(label, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun RankRow(rank: Int, title: String, subtitle: String, onClick: () -> Unit, image: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            rank.toString(),
            modifier = Modifier.width(24.dp),
            fontWeight = FontWeight.ExtraBold,
            color = if (rank == 1) Color(0xFFFF5A5F) else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        image()
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(subtitle, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * Full-screen story, slide after slide like Instagram: a tap on the right goes on, on the left goes
 * back; the share button turns the slide into a picture.
 */
@Composable
private fun ReplayStory(data: Recap, period: String, photos: Boolean, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val count = 5
    var index by remember { mutableIntStateOf(0) }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(index) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(6000, easing = LinearEasing))
        if (index < count - 1) index++
    }
    val layer = rememberGraphicsLayer()
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        if (offset.x > size.width / 3f) { if (index < count - 1) index++ else onClose() } else if (index > 0) index--
                    }
                },
        ) {
            // The slide itself, recorded so it can be shared as a picture.
            Box(
                Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        layer.record { this@drawWithContent.drawContent() }
                        drawLayer(layer)
                    }
                    .background(Brush.verticalGradient(ReplayGradients[(index + 1) % ReplayGradients.size]))
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp),
            ) {
                Column(Modifier.fillMaxSize().padding(top = 44.dp, bottom = 80.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Replay · $period", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                        Text("Symphony", color = Color.White.copy(alpha = 0.8f), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Spacer(Modifier.height(18.dp))
                    StorySlide(index, data, photos)
                }
            }
            // Progress bars and close button stay out of the shared picture.
            Column(Modifier.statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (i in 0 until count) {
                        Box(Modifier.weight(1f).height(3.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.3f))) {
                            val f = when {
                                i < index -> 1f
                                i == index -> progress.value
                                else -> 0f
                            }
                            Box(Modifier.fillMaxWidth(f).height(3.dp).background(Color.White))
                        }
                    }
                }
            }
            IconButton(onClick = onClose, modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 14.dp, end = 4.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = null, tint = Color.White)
            }
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(20.dp)
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.2f))
                    .clickable {
                        scope.launch {
                            runCatching {
                                val bitmap = layer.toImageBitmap().asAndroidBitmap()
                                val dir = java.io.File(context.cacheDir, "share").apply { mkdirs() }
                                val file = java.io.File(dir, "replay.png")
                                file.outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
                                val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".files", file)
                                val send = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri)
                                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.IosShare, contentDescription = stringResource(R.string.share), tint = Color.White)
            }
        }
    }
}

@Composable
private fun StorySlide(index: Int, data: Recap, photos: Boolean) {
    val white = Color.White
    @Composable
    fun Headline(plain: String, bold: String, after: String = "") {
        Text(
            buildAnnotatedString {
                append(plain)
                withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold)) { append(bold) }
                append(after)
            },
            color = white, fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Medium,
        )
    }
    @Composable
    fun Others(list: List<Pair<String, Long>>) {
        Spacer(Modifier.height(24.dp))
        list.drop(1).take(4).forEachIndexed { i, (name, ms) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text((i + 2).toString(), color = white.copy(alpha = 0.7f), fontWeight = FontWeight.Bold, modifier = Modifier.width(26.dp))
                Text(name, color = white, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${ms / 60_000} min", color = white.copy(alpha = 0.7f), fontSize = 13.sp)
            }
        }
    }
    when (index) {
        0 -> {
            Headline(stringResource(R.string.r_s1_a), " " + data.minutes + " min ", stringResource(R.string.r_s1_b))
            Spacer(Modifier.height(30.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                data.albums.take(3).forEach { (album, _) ->
                    Artwork(album.id, album.title, Modifier.weight(1f).height(110.dp), RoundedCornerShape(14.dp))
                }
            }
            if (data.peakHour >= 0) {
                Spacer(Modifier.height(24.dp))
                Text(stringResource(R.string.r_peak, data.peakHour), color = white.copy(alpha = 0.85f), fontSize = 16.sp)
            }
        }
        1 -> {
            Headline(stringResource(R.string.r_s2_a), " " + stringResource(R.string.r_s2_b), " " + stringResource(R.string.r_s2_c))
            Spacer(Modifier.height(30.dp))
            data.artists.firstOrNull()?.let { (name, ms) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ArtistAvatar(name, photos, Modifier.size(110.dp))
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(name, color = white, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2)
                        Text("${ms / 60_000} min", color = white.copy(alpha = 0.8f))
                    }
                }
            }
            Others(data.artists)
        }
        2 -> {
            Headline(stringResource(R.string.r_s3_a), " " + stringResource(R.string.r_s3_b), " " + stringResource(R.string.r_s3_c))
            Spacer(Modifier.height(30.dp))
            data.albums.firstOrNull()?.let { (album, ms) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Artwork(album.id, album.title, Modifier.size(120.dp), RoundedCornerShape(12.dp))
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text(album.title, color = white, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Text(album.artist, color = white.copy(alpha = 0.85f))
                        Text("${ms / 60_000} min", color = white.copy(alpha = 0.7f))
                    }
                }
            }
            Others(data.albums.map { it.first.title to it.second })
        }
        3 -> {
            Headline(stringResource(R.string.r_s4_a), " " + stringResource(R.string.r_s4_b))
            Spacer(Modifier.height(30.dp))
            data.songs.firstOrNull()?.let { (song, ms) ->
                Artwork(song.albumId, song.title, Modifier.fillMaxWidth().height(260.dp), RoundedCornerShape(18.dp))
                Spacer(Modifier.height(16.dp))
                Text(song.title, color = white, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2)
                Text(song.artist + " · " + (ms / 60_000) + " min", color = white.copy(alpha = 0.85f))
            }
        }
        else -> {
            Headline(stringResource(R.string.r_s5_a), " " + stringResource(R.string.r_s5_b))
            Spacer(Modifier.height(30.dp))
            listOf(
                stringResource(R.string.r_minutes_short) to data.minutes.toString(),
                stringResource(R.string.r_top_song) to (data.songs.firstOrNull()?.first?.title ?: "—"),
                stringResource(R.string.r_top_artist) to (data.artists.firstOrNull()?.first ?: "—"),
                stringResource(R.string.r_top_album) to (data.albums.firstOrNull()?.first?.title ?: "—"),
            ).forEach { (label, value) ->
                Row(Modifier.padding(vertical = 8.dp)) {
                    Text(label, color = white.copy(alpha = 0.7f), modifier = Modifier.width(120.dp))
                    Text(value, color = white, fontWeight = FontWeight.Bold, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.height(48.dp))
            Text(stringResource(R.string.r_share_hint), color = white.copy(alpha = 0.7f), fontSize = 13.sp)
        }
    }
}
