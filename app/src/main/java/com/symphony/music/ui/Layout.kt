package com.symphony.music.ui

import androidx.compose.animation.core.animateDpAsState
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.material.icons.rounded.ExpandMore
import com.symphony.music.data.ArtistInfo
import com.symphony.music.data.AlbumInfo
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.symphony.music.PlayerViewModel
import com.symphony.music.R
import com.symphony.music.data.Song
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Section title with a text link on its right. */
@Composable
private fun SectionLink(title: String, action: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 16.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        TextButton(onClick = onClick) {
            Text(action, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Small capital label that separates groups of search results. */
@Composable
private fun GroupLabel(text: String) {
    Text(
        text = text.uppercase(),
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.6.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 6.dp),
    )
}

// ---------------------------------------------------------------- Home

/** Facts the home lines can mention. */
private class HomeFacts(
    val songCount: Int,
    val topArtist: String?,
    val latest: String?,
    val favorites: Int,
    val forgotten: String?,
    val playing: String?,
    val hours: Double,
)

/**
 * Title and line under it for the home screen: many phrases for each moment of the day, a few for
 * special days, and lines drawn from the library itself. They are shuffled anew each time Home opens.
 */
@Composable
private fun greeting(name: String, facts: HomeFacts): Pair<List<String>, List<String>> {
    val now = remember { java.util.Calendar.getInstance() }
    val random = remember { kotlin.random.Random(System.nanoTime()) }
    val hour = now.get(java.util.Calendar.HOUR_OF_DAY)
    val day = now.get(java.util.Calendar.DAY_OF_WEEK)
    val who = if (name.isBlank()) "" else ", " + name.trim()
    val weekend = day == java.util.Calendar.SATURDAY || day == java.util.Calendar.SUNDAY
    val slot = when (hour) {
        in 5..8 -> R.array.hello_wake
        in 9..11 -> R.array.hello_morning
        in 12..13 -> R.array.hello_noon
        in 14..17 -> R.array.hello_afternoon
        in 18..21 -> R.array.hello_evening
        else -> R.array.hello_night
    }
    val titles = stringArrayResource(slot).toMutableList()
    when {
        day == java.util.Calendar.MONDAY && hour in 5..13 -> titles += stringArrayResource(R.array.hello_monday)
        day == java.util.Calendar.FRIDAY && hour >= 16 -> titles += stringArrayResource(R.array.hello_friday)
        weekend && hour in 7..17 -> titles += stringArrayResource(R.array.hello_weekend)
        day == java.util.Calendar.SUNDAY && hour >= 18 -> titles += stringArrayResource(R.array.hello_sunday_evening)
    }
    val lines = stringArrayResource(R.array.lines_general).toMutableList()
    lines += stringResource(R.string.sub_ready, facts.songCount)
    if (facts.hours >= 0.1) lines += stringResource(R.string.sub_hours, String.format(java.util.Locale.getDefault(), "%.1f", facts.hours))
    facts.topArtist?.let { lines += stringResource(R.string.sub_artist, it) }
    facts.latest?.let { lines += stringResource(R.string.sub_latest, it) }
    facts.forgotten?.let { lines += stringResource(R.string.sub_forgotten, it) }
    facts.playing?.let { lines += stringResource(R.string.sub_playing, it) }
    if (facts.favorites > 0) lines += stringResource(R.string.sub_favorites, facts.favorites)
    lines += stringArrayResource(
        when (hour) {
            in 5..11 -> R.array.lines_morning
            in 12..17 -> R.array.lines_day
            in 18..21 -> R.array.lines_evening
            else -> R.array.lines_night
        }
    )
    return remember(name, titles.size, lines.size) {
        titles.map { String.format(it, who) }.shuffled(random) to lines.shuffled(random)
    }
}

/**
 * Home title: the greeting types itself in, shimmers gently, then rolls to the next phrase of the moment;
 * the line under it rolls on its own rhythm.
 */
@Composable
private fun AnimatedHeader(titles: List<String>, lines: List<String>, action: @Composable () -> Unit = {}) {
    var titleIndex by remember(titles) { mutableIntStateOf(0) }
    var lineIndex by remember(lines) { mutableIntStateOf(0) }
    var typed by remember(titles) { mutableIntStateOf(0) }
    val first = titles.firstOrNull().orEmpty()
    // Letter by letter, the first time.
    LaunchedEffect(titles) {
        typed = 0
        while (typed < first.length) {
            delay(38)
            typed++
        }
        while (titles.size > 1) {
            delay(7000)
            titleIndex = (titleIndex + 1) % titles.size
        }
    }
    LaunchedEffect(lines) {
        while (lines.size > 1) {
            delay(4200)
            lineIndex = (lineIndex + 1) % lines.size
        }
    }
    val ink = MaterialTheme.colorScheme.onSurface
    // The shimmer's colours follow the time of day: fresh greens in the morning, warm sun at midday,
    // sunset in the evening, deep blues at night.
    val hour = remember { java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY) }
    val glow = when (hour) {
        in 5..10 -> Color(0xFF22C55E) to Color(0xFF14B8A6)   // morning: green, teal
        in 11..15 -> Color(0xFFF59E0B) to Color(0xFFEAB308)  // midday: amber, sun yellow
        in 16..19 -> Color(0xFFF97316) to Color(0xFFEC4899)  // evening: orange, pink
        else -> Color(0xFF6366F1) to Color(0xFF0EA5E9)       // night: indigo, sky blue
    }
    val shine = androidx.compose.animation.core.rememberInfiniteTransition(label = "shine")
    val sweep by shine.animateFloat(
        initialValue = -600f,
        targetValue = 1400f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(4200, easing = androidx.compose.animation.core.LinearEasing)),
        label = "sweep",
    )
    val brush = Brush.linearGradient(
        colors = listOf(ink, ink, glow.first, glow.second, ink, ink),
        start = androidx.compose.ui.geometry.Offset(sweep, 0f),
        end = androidx.compose.ui.geometry.Offset(sweep + 700f, 120f),
    )
    val page = MaterialTheme.colorScheme.background
    Column(Modifier.fillMaxWidth()) {
    Row(
        modifier = Modifier.fillMaxWidth().background(page).statusBarsPadding().padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            val shown = if (titleIndex == 0) first.take(typed) else titles[titleIndex]
            androidx.compose.animation.AnimatedContent(
                targetState = titleIndex,
                transitionSpec = {
                    (slideInVertically(tween(520)) { it / 2 } + fadeIn(tween(520))) togetherWith
                        (slideOutVertically(tween(420)) { -it / 2 } + fadeOut(tween(300)))
                },
                label = "title",
            ) { index ->
                Text(
                    text = if (index == titleIndex) shown else titles.getOrElse(index) { "" },
                    style = MaterialTheme.typography.headlineLarge.copy(brush = brush),
                    fontWeight = FontWeight.ExtraBold,
                    minLines = 1,
                )
            }
            androidx.compose.animation.AnimatedContent(
                targetState = lines.getOrElse(lineIndex) { "" },
                transitionSpec = {
                    ((slideInVertically(tween(450)) { it / 3 } + fadeIn(tween(450, delayMillis = 120))) togetherWith
                        (slideOutVertically(tween(300)) { -it / 3 } + fadeOut(tween(200))))
                        .using(androidx.compose.animation.SizeTransform(clip = false))
                },
                label = "line",
            ) { line ->
                Text(line, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        action()
    }
    // Content scrolling under the title fades out instead of being cut by a hard edge.
    Box(Modifier.fillMaxWidth().height(16.dp).background(Brush.verticalGradient(listOf(page, page.copy(alpha = 0f)))))
    }
}

private val eraColors = listOf(Color(0xFFB45309), Color(0xFF0F766E), Color(0xFF7C3AED), Color(0xFFBE123C), Color(0xFF1D4ED8), Color(0xFF15803D))

/** One of the six shortcuts at the top of the home screen. */
@Composable
private fun QuickTile(title: String, modifier: Modifier, onClick: () -> Unit, art: @Composable () -> Unit) {
    Row(
        modifier = modifier
            .cascade()
            .height(58.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(58.dp)) { art() }
        Spacer(Modifier.width(10.dp))
        Text(title, maxLines = 2, overflow = TextOverflow.Ellipsis, fontSize = 14.sp, fontWeight = FontWeight.Bold, lineHeight = 17.sp, modifier = Modifier.padding(end = 8.dp))
    }
}

@Composable
fun HomeScreen(
    vm: PlayerViewModel,
    onSettings: () -> Unit,
    onStack: (String) -> Unit,
    onAlbum: (Long) -> Unit,
    onArtist: (String) -> Unit,
    onMore: (Song) -> Unit = {},
    onReplay: () -> Unit = {},
) {
    val songs by vm.songs.collectAsStateWithLifecycle()
    val albums by vm.albums.collectAsStateWithLifecycle()
    val artists by vm.artists.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val state by vm.state.collectAsStateWithLifecycle()
    val recent = remember(settings.recents, songs) { vm.songsFor(settings.recents) }
    val added = remember(songs) { songs.sortedByDescending { it.dateAdded }.take(50) }
    val most = remember(settings.playCounts, songs) { vm.songsFor(mostPlayedIds(settings.playCounts)) }
    val favorites = remember(settings.favorites, songs) { vm.songsFor(settings.favorites) }
    // Two albums for the grid: the ones played last, else the ones added last.
    val tileAlbums = remember(recent, added, albums) {
        (recent + added).map { it.albumId }.distinct().mapNotNull { id -> albums.firstOrNull { it.id == id } }.take(2)
    }
    // Most played songs, else the newest ones.
    val topSongs = remember(most, added) { (most.ifEmpty { added }).take(12) }
    // Artists by plays, else by number of songs.
    val topArtists = remember(settings.playCounts, artists) {
        val plays = artists.associateWith { a -> a.songs.sumOf { settings.playCounts[it.id] ?: 0 } }
        artists.sortedWith(compareByDescending<com.symphony.music.data.ArtistInfo> { plays[it] ?: 0 }.thenByDescending { it.songs.size }).take(10)
    }
    val topArtist = if (settings.playCounts.isEmpty()) null else topArtists.firstOrNull()?.name
    val day = remember { java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_YEAR) }
    // 25 songs drawn from favourites, most played and the rest, in an order that changes every day.
    val mixes = remember(songs, settings.favorites, settings.playCounts, day) {
        MIX_KEYS.map { key -> key to buildMix(key, songs, favorites, most, settings.playCounts) }
    }
    // Never played first, then the least played; five of them, different each day.
    val rediscover = remember(songs, settings.playCounts, day) {
        val random = java.util.Random(day.toLong() * 104729)
        songs.filter { (settings.playCounts[it.id] ?: 0) == 0 }.ifEmpty { songs.sortedBy { settings.playCounts[it.id] ?: 0 }.take(30) }
            .shuffled(random).take(5)
    }
    // Songs grouped by decade, oldest first, only when the files carry a year.
    val decades = remember(songs) {
        songs.filter { it.year in 1900..2100 }.groupBy { it.year / 10 * 10 }.toSortedMap().map { it.key to it.value }
    }
    val (greetings, taglines) = greeting(
        settings.userName,
        HomeFacts(
            songCount = songs.size,
            topArtist = topArtist,
            latest = added.firstOrNull()?.title,
            favorites = settings.favorites.size,
            forgotten = rediscover.firstOrNull()?.title,
            playing = state.current?.artist?.takeIf { state.isPlaying },
            hours = songs.sumOf { it.duration } / 3_600_000.0,
        ),
    )

    LazyColumn(contentPadding = PaddingValues(bottom = BarSpace)) {
        stickyHeader {
            AnimatedHeader(greetings, taglines) {
                IconButton(onClick = onSettings) {
                    Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.settings))
                }
            }
        }
        if (songs.isEmpty()) {
            item { EmptyState(stringResource(R.string.empty_library), stringResource(R.string.empty_library_hint)) }
            return@LazyColumn
        }
        item {
            val tiles = buildList<Pair<String, Pair<() -> Unit, @Composable () -> Unit>>> {
                add(stringResource(R.string.favorites) to ({ onStack(FAVORITES_KEY) } to @Composable {
                    Box(
                        Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFF5B3CC4), Color(0xFFB57BE8)))),
                        contentAlignment = Alignment.Center,
                    ) { Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color.White) }
                }))
                listOf(
                    // "Recently played" now lives in the Recents grid below; the tile opens today's mix instead.
                    Triple(R.string.daily_mix, MIX_DAY, mixes.firstOrNull { it.first == MIX_DAY }?.second ?: emptyList()),
                    Triple(R.string.recently_added, ADDED_KEY, added),
                    Triple(R.string.most_played, MOST_KEY, most),
                ).forEach { (label, key, list) ->
                    val first = list.firstOrNull()
                    // Four different covers when the list has them, so the tiles don't repeat one album.
                    val covers = list.map { it.albumId }.distinct().take(4)
                    add(stringResource(label) to ({ onStack(key) } to @Composable {
                        if (covers.size >= 4) Column(Modifier.fillMaxSize()) {
                            for (r in 0..1) Row(Modifier.weight(1f)) {
                                for (c in 0..1) Artwork(covers[r * 2 + c], label.toString(), Modifier.weight(1f).fillMaxHeight(), RectangleShape)
                            }
                        }
                        else if (first != null) Artwork(first.albumId, first.album, Modifier.fillMaxSize(), RectangleShape)
                        else Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHighest))
                    }))
                }
                tileAlbums.forEach { album ->
                    add(album.title to ({ onAlbum(album.id) } to @Composable {
                        Artwork(album.id, album.title, Modifier.fillMaxSize(), RectangleShape)
                    }))
                }
            }
            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                tiles.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { (title, action) -> QuickTile(title, Modifier.weight(1f), action.first, action.second) }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        // Recents: four songs per column, swiped column by column.
        if (recent.isNotEmpty()) {
            item {
                Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 20.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.recents), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).cascade())
                    IconButton(onClick = { onStack(RECENT_KEY) }) {
                        Icon(Icons.Rounded.GridView, contentDescription = stringResource(R.string.recently_played))
                    }
                }
            }
            item { RecentsGrid(recent.take(20), state.current?.id, onMore) { list, i -> vm.play(list, i) } }
        }
        if (topSongs.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.fav_songs)) }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(topSongs.size) { i ->
                        val song = topSongs[i]
                        val active = state.current?.id == song.id
                        Column(Modifier.cascade().width(136.dp).clip(RoundedCornerShape(16.dp)).clickable { vm.play(topSongs, i) }) {
                            Artwork(song.albumId, song.album, Modifier.size(136.dp), RoundedCornerShape(16.dp))
                            Spacer(Modifier.height(6.dp))
                            Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                            Text(song.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (topArtists.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.your_artists)) }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(topArtists.size) { i ->
                        val artist = topArtists[i]
                        Column(
                            modifier = Modifier.cascade().width(76.dp).clip(RoundedCornerShape(14.dp)).clickable { onArtist(artist.name) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            ArtistAvatar(artist.name, settings.artistPhotos, Modifier.size(72.dp))
                            Spacer(Modifier.height(6.dp))
                            Text(artist.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
                        }
                    }
                }
            }
        }
        // ---- Mixes of the day, the week and the month: a card opens the list, the round button plays it.
        if (mixes.any { it.second.isNotEmpty() }) {
            item { SectionHeader(stringResource(R.string.your_mixes)) }
            item {
                // One mix at a time, full width, swiped page by page; dots show where you are.
                val pages = buildList {
                    addAll(mixes.filter { it.second.isNotEmpty() })
                }
                val pager = androidx.compose.foundation.pager.rememberPagerState { pages.size }
                Column(Modifier.cascade()) {
                    androidx.compose.foundation.pager.HorizontalPager(
                        state = pager,
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        pageSpacing = 12.dp,
                    ) { page ->
                        val (key, mix) = pages[page]
                        val colors = when (key) {
                            MIX_DJ -> listOf(Color(0xFF050505), Color(0xFF1F1147), Color(0xFF7C3AED))
                            MIX_WEEK -> listOf(Color(0xFF042F2E), Color(0xFF0F766E), Color(0xFF0EA5E9))
                            MIX_MONTH -> listOf(Color(0xFF431407), Color(0xFFC2410C), Color(0xFFF59E0B))
                            else -> listOf(Color(0xFF1E1B4B), Color(0xFF6D28D9), Color(0xFFDB2777))
                        }
                        val title = stringResource(
                            when (key) {
                                MIX_DJ -> R.string.dj_title
                                MIX_WEEK -> R.string.weekly_mix
                                MIX_MONTH -> R.string.monthly_mix
                                else -> R.string.daily_mix
                            }
                        )
                        val eyebrow = stringResource(
                            when (key) {
                                MIX_DJ -> R.string.mix_eyebrow_dj
                                MIX_WEEK -> R.string.mix_eyebrow_week
                                MIX_MONTH -> R.string.mix_eyebrow_month
                                else -> R.string.mix_eyebrow_day
                            }
                        )
                        val minutes = mix.sumOf { it.duration } / 60_000
                        val length = if (minutes >= 60) "${minutes / 60} h ${(minutes % 60).toString().padStart(2, '0')}" else "$minutes min"
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .clip(RoundedCornerShape(26.dp))
                                .background(Brush.linearGradient(colors))
                                .clickable { onStack(key) }
                                .padding(16.dp),
                        ) {
                            Row(Modifier.fillMaxSize()) {
                                if (key == MIX_DJ) {
                                    Box(Modifier.size(158.dp).clip(RoundedCornerShape(18.dp)).background(Color.Black), contentAlignment = Alignment.Center) {
                                        PlayingBars(true, Color(0xFFF97316), Modifier.size(width = 80.dp, height = 70.dp))
                                    }
                                } else {
                                    // Four covers as a collage.
                                    Column(Modifier.size(158.dp).clip(RoundedCornerShape(18.dp))) {
                                        val covers = mix.distinctBy { it.albumId }.take(4)
                                        for (r in 0..1) Row(Modifier.weight(1f)) {
                                            for (c in 0..1) {
                                                val song = covers.getOrNull(r * 2 + c) ?: covers.firstOrNull()
                                                if (song != null) Artwork(song.albumId, song.album, Modifier.weight(1f).fillMaxHeight(), RectangleShape)
                                            }
                                        }
                                    }
                                }
                                Spacer(Modifier.width(16.dp))
                                Column(Modifier.weight(1f).fillMaxHeight()) {
                                    Text(eyebrow, color = Color.White.copy(alpha = 0.75f), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(4.dp))
                                    Text(title, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 23.sp, lineHeight = 25.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(6.dp))
                                    val artists = mix.map { it.artist }.distinct()
                                    Text(
                                        text = if (key == MIX_DJ) stringResource(R.string.dj_desc)
                                        else if (artists.size > 3) stringResource(R.string.and_others, artists.take(3).joinToString(", "))
                                        else artists.joinToString(", "),
                                        color = Color.White.copy(alpha = 0.85f),
                                        fontSize = 13.sp,
                                        lineHeight = 17.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.weight(1f))
                                    Text(
                                        pluralStringResource(R.plurals.songs_count, mix.size, mix.size) + " · " + length,
                                        color = Color.White.copy(alpha = 0.7f),
                                        fontSize = 12.sp,
                                        modifier = Modifier.padding(end = 56.dp),
                                        maxLines = 1,
                                    )
                                }
                            }
                            Box(
                                Modifier
                                    .align(Alignment.BottomEnd)
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color.White)
                                    .clickable { if (key == MIX_DJ) vm.playDj(mix) else vm.play(mix, 0) },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = stringResource(R.string.play), tint = Color.Black, modifier = Modifier.size(28.dp))
                            }
                        }
                    }
                    if (pages.size > 1) {
                        Row(
                            Modifier.fillMaxWidth().padding(top = 12.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            repeat(pages.size) { i ->
                                val selected = pager.currentPage == i
                                val w by animateDpAsState(if (selected) 18.dp else 6.dp, androidx.compose.animation.core.spring(dampingRatio = 0.7f), label = "dot")
                                Box(
                                    Modifier
                                        .padding(horizontal = 3.dp)
                                        .size(width = w, height = 6.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.22f))
                                )
                            }
                        }
                    }
                }
            }
        }
        // ---- This month's listening: minutes, listener type, top artist and song.
        item { SectionHeader(stringResource(R.string.listen_section)) }
        item { ListeningCard(vm, settings.artistPhotos, onArtist, onReplay) }
        // ---- Songs you have never (or hardly) played.
        if (rediscover.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.rediscover)) }
            items(rediscover.size) { i ->
                val song = rediscover[i]
                SongRow(song, active = state.current?.id == song.id) { vm.play(rediscover, i) }
            }
        }
        // ---- One tap per decade.
        if (decades.size > 1) {
            item { SectionHeader(stringResource(R.string.by_era)) }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(decades.size) { i ->
                        val (decade, list) = decades[i]
                        val tint = eraColors[i % eraColors.size]
                        Column(
                            modifier = Modifier
                                .cascade()
                                .width(128.dp)
                                .height(84.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(Brush.linearGradient(listOf(tint, lerp(tint, Color.Black, 0.45f))))
                                .clickable { onStack(ERA_PREFIX + decade) }
                                .padding(14.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(stringResource(R.string.era_label, decade % 100), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                            Text(pluralStringResource(R.plurals.songs_count, list.size, list.size), color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                        }
                    }
                }
            }
        }
        // ---- A few numbers about the library and listening.
        item { SectionHeader(stringResource(R.string.in_numbers)) }
        item {
            val hours = songs.sumOf { it.duration } / 3_600_000.0
            val plays = settings.playCounts.values.sum()
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(
                    String.format(java.util.Locale.getDefault(), "%.1f h", hours) to stringResource(R.string.stat_hours),
                    plays.toString() to stringResource(R.string.stat_plays),
                    settings.favorites.size.toString() to stringResource(R.string.stat_favorites),
                ).forEach { (value, label) ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).background(MaterialTheme.colorScheme.surfaceContainerLowest).padding(14.dp),
                    ) {
                        Text(value, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
                    }
                }
            }
        }
        // ---- Shuffle everything.
        item {
            Button(
                onClick = { vm.play(songs, 0, shuffle = true) },
                modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 22.dp).height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.selection, contentColor = MaterialTheme.colorScheme.surface),
            ) {
                Icon(Icons.Rounded.Shuffle, contentDescription = null)
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.shuffle_everything), fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }
    }
}

// ---------------------------------------------------------------- Music

@Composable
private fun Pill(text: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(CircleShape)
            .background(if (selected) scheme.selection else scheme.surfaceContainerHigh)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, maxLines = 1, fontSize = 14.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold, color = if (selected) scheme.surface else scheme.onSurfaceVariant)
    }
}

private val sortLabels = listOf(R.string.sort_az, R.string.sort_za, R.string.sort_artist, R.string.sort_added, R.string.sort_modified, R.string.sort_duration)

private fun sortSongs(list: List<Song>, sort: Int): List<Song> = when (sort) {
    1 -> list.sortedByDescending { it.title.lowercase() }
    2 -> list.sortedWith(compareBy<Song> { it.artist.lowercase() }.thenBy { it.title.lowercase() })
    3 -> list.sortedByDescending { it.dateAdded }
    4 -> list.sortedByDescending { it.dateModified }
    5 -> list.sortedByDescending { it.duration }
    else -> list.sortedBy { it.title.lowercase() }
}

private fun sortAlbums(list: List<AlbumInfo>, sort: Int): List<AlbumInfo> = when (sort) {
    1 -> list.sortedByDescending { it.title.lowercase() }
    2 -> list.sortedWith(compareBy<AlbumInfo> { it.artist.lowercase() }.thenBy { it.title.lowercase() })
    3 -> list.sortedByDescending { a -> a.songs.maxOf { it.dateAdded } }
    4 -> list.sortedByDescending { a -> a.songs.maxOf { it.dateModified } }
    5 -> list.sortedByDescending { a -> a.songs.sumOf { it.duration } }
    else -> list.sortedBy { it.title.lowercase() }
}

private fun sortArtists(list: List<ArtistInfo>, sort: Int): List<ArtistInfo> = when (sort) {
    1 -> list.sortedByDescending { it.name.lowercase() }
    3 -> list.sortedByDescending { a -> a.songs.maxOf { it.dateAdded } }
    4 -> list.sortedByDescending { a -> a.songs.maxOf { it.dateModified } }
    5 -> list.sortedByDescending { a -> a.songs.sumOf { it.duration } }
    else -> list.sortedBy { it.name.lowercase() }
}

/** "Play all" and "Shuffle" side by side. */
@Composable
private fun PlayButtons(onPlay: () -> Unit, onShuffle: () -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
            onClick = onPlay,
            modifier = Modifier.weight(1f).height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.selection, contentColor = MaterialTheme.colorScheme.surface),
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.play_all), fontWeight = FontWeight.Bold)
        }
        FilledTonalButton(onClick = onShuffle, modifier = Modifier.weight(1f).height(48.dp)) {
            Icon(Icons.Rounded.Shuffle, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.shuffle), fontWeight = FontWeight.Bold)
        }
    }
}

/** Row for an album or an artist in list view. */
@Composable
private fun EntryRow(title: String, detail: String, onClick: () -> Unit, art: @Composable () -> Unit) {
    Row(
        modifier = Modifier.cascade().fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        art()
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyLarge)
            Text(detail, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val sortShort = listOf(R.string.sort_short_az, R.string.sort_short_za, R.string.sort_short_artist, R.string.sort_short_added, R.string.sort_short_modified, R.string.sort_short_duration)

/** Sort and list / grid as two round buttons, for the top right corner of the Music title. */
@Composable
private fun CompactControls(grid: Boolean, onGrid: (Boolean) -> Unit, sort: Int, onSort: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Box {
            Box(
                Modifier.size(40.dp).clip(CircleShape).background(scheme.surfaceContainerHigh)
                    .clickable(onClickLabel = stringResource(R.string.sort)) { open = true },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = stringResource(R.string.sort), modifier = Modifier.size(20.dp)) }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = RoundedCornerShape(18.dp)) {
                sortLabels.forEachIndexed { i, label ->
                    DropdownMenuItem(
                        text = { Text(stringResource(label), fontWeight = if (i == sort) FontWeight.Bold else FontWeight.Normal) },
                        trailingIcon = { if (i == sort) Icon(Icons.Rounded.Check, contentDescription = null) },
                        onClick = {
                            onSort(i)
                            open = false
                        },
                    )
                }
            }
        }
        Box(
            Modifier.size(40.dp).clip(CircleShape).background(scheme.surfaceContainerHigh)
                .clickable(onClickLabel = stringResource(if (grid) R.string.view_list else R.string.view_grid)) { onGrid(!grid) },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (grid) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                contentDescription = stringResource(if (grid) R.string.view_list else R.string.view_grid),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/** Sort pill with its menu on the left, list / grid switch on the right. */
@Composable
private fun ListControls(grid: Boolean, onGrid: (Boolean) -> Unit, sort: Int, onSort: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box {
            Row(
                modifier = Modifier
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(scheme.surfaceContainerHigh)
                    .clickable(onClickLabel = stringResource(R.string.sort)) { open = true }
                    .padding(start = 14.dp, end = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(stringResource(sortShort[sort]), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Icon(Icons.Rounded.ExpandMore, contentDescription = null, modifier = Modifier.size(20.dp), tint = scheme.onSurfaceVariant)
            }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }, shape = RoundedCornerShape(18.dp)) {
                sortLabels.forEachIndexed { i, label ->
                    DropdownMenuItem(
                        text = { Text(stringResource(label), fontWeight = if (i == sort) FontWeight.Bold else FontWeight.Normal) },
                        trailingIcon = { if (i == sort) Icon(Icons.Rounded.Check, contentDescription = null) },
                        onClick = {
                            onSort(i)
                            open = false
                        },
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Row(
            Modifier.height(40.dp).clip(CircleShape).background(scheme.surfaceContainerHigh).padding(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            listOf(false to Icons.AutoMirrored.Rounded.ViewList, true to Icons.Rounded.GridView).forEach { (value, icon) ->
                val selected = grid == value
                Box(
                    modifier = Modifier
                        .size(width = 46.dp, height = 32.dp)
                        .clip(CircleShape)
                        .background(if (selected) scheme.selection else Color.Transparent)
                        .clickable(onClickLabel = stringResource(if (value) R.string.view_grid else R.string.view_list)) { onGrid(value) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp), tint = if (selected) scheme.surface else scheme.onSurfaceVariant)
                }
            }
        }
    }
}

/** Everything stored on the phone: songs, albums, artists and playlists behind four pills, sortable, as a grid or a list. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun MusicScreen(
    vm: PlayerViewModel,
    onAlbum: (Long) -> Unit,
    onArtist: (String) -> Unit,
    onPlaylist: (String) -> Unit,
    onMore: (Song) -> Unit,
) {
    val songs by vm.songs.collectAsStateWithLifecycle()
    val albums by vm.albums.collectAsStateWithLifecycle()
    val artists by vm.artists.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Pill, order and layout are remembered between launches.
    val store = remember { context.getSharedPreferences("ui", Context.MODE_PRIVATE) }
    var tab by remember { mutableIntStateOf(store.getInt("music_tab", 0).coerceIn(0, 3)) }
    var sort by remember { mutableIntStateOf(store.getInt("music_sort", 0).coerceIn(0, 5)) }
    var grids by remember {
        mutableStateOf(List(3) { i -> store.getBoolean("music_grid_$i", i != 0) })
    }
    var creating by remember { mutableStateOf(false) }
    val pillCenters = remember { mutableStateMapOf<Int, androidx.compose.ui.geometry.Offset>() }
    val labels = listOf(R.string.songs, R.string.tab_albums, R.string.tab_artists, R.string.playlists)
    val sortedSongs = remember(songs, sort) { sortSongs(songs, sort) }
    val sortedAlbums = remember(albums, sort) { sortAlbums(albums, sort) }
    val sortedArtists = remember(artists, sort) { sortArtists(artists, sort) }
    val grid = tab < 3 && grids[tab]
    // Order and layout, just under the play buttons (or at the top of albums and artists).
    val controls: @Composable () -> Unit = {
        ListControls(
            grid = grid,
            onGrid = { value ->
                grids = grids.toMutableList().also { it[tab] = value }
                store.edit().putBoolean("music_grid_$tab", value).apply()
            },
            sort = sort,
            onSort = { value ->
                sort = value
                store.edit().putInt("music_sort", value).apply()
            },
        )
    }
    val context2 = LocalContext.current
    val nextLabel = stringResource(R.string.queued_next)
    val queueLabel = stringResource(R.string.queued_end)
    val playNext: (Song) -> Unit = { song ->
        vm.playNext(song)
        android.widget.Toast.makeText(context2, String.format(nextLabel, song.title), android.widget.Toast.LENGTH_SHORT).show()
    }
    val addToQueue: (Song) -> Unit = { song ->
        vm.addToQueue(song)
        android.widget.Toast.makeText(context2, String.format(queueLabel, song.title), android.widget.Toast.LENGTH_SHORT).show()
    }

    Column(Modifier.fillMaxSize()) {
        // Fixed title written in on arrival; the line under it rolls through facts about the library.
        val minutes = songs.sumOf { it.duration } / 60_000
        val latest = remember(songs) { songs.maxByOrNull { it.dateAdded } }
        val biggest = remember(artists) { artists.maxByOrNull { it.songs.size } }
        val longest = remember(albums) { albums.maxByOrNull { a -> a.songs.sumOf { it.duration } } }
        val facts = buildList {
            add(stringResource(R.string.library_summary, songs.size, albums.size, artists.size))
            if (minutes > 0) add(stringResource(R.string.music_total, minutes / 60, minutes % 60))
            latest?.let { add(stringResource(R.string.music_latest, it.title)) }
            biggest?.let { add(stringResource(R.string.music_top_artist, it.name, it.songs.size)) }
            longest?.let { add(stringResource(R.string.music_longest_album, it.title)) }
        }
        AnimatedHeader(listOf(stringResource(R.string.tab_music)), facts) {
            // Sort and layout live up here, so the songs start higher.
            if (tab < 3) CompactControls(
                grid = grid,
                onGrid = { value ->
                    grids = grids.toMutableList().also { it[tab] = value }
                    store.edit().putBoolean("music_grid_$tab", value).apply()
                },
                sort = sort,
                onSort = { value ->
                    sort = value
                    store.edit().putInt("music_sort", value).apply()
                },
            )
            Spacer(Modifier.width(12.dp))
        }
        // Four equal pills, so none is cut off at the edge.
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            labels.forEachIndexed { i, label ->
                Pill(stringResource(label), tab == i, Modifier.weight(1f).onGloballyPositioned { pillCenters[i] = it.boundsInRoot().center }) {
                    tab = i
                    store.edit().putInt("music_tab", i).apply()
                }
            }
        }
        // A new wave rises from the touched pill each time the tab, layout or order changes.
        Cascading(key = Triple(tab, grid, sort), origin = pillCenters[tab]) {
        if (songs.isEmpty() && tab < 3) {
            EmptyState(stringResource(R.string.empty_library), stringResource(R.string.empty_library_hint))
        } else when {
            // ---- Songs
            tab == 0 && grid -> LazyVerticalGrid(
                columns = GridCells.Adaptive(150.dp),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = BarSpace),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        PlayButtons({ vm.play(sortedSongs, 0) }, { vm.play(sortedSongs, 0, shuffle = true) })
                    }
                }
                items(sortedSongs.size) { i ->
                    val song = sortedSongs[i]
                    val active = state.current?.id == song.id
                    Column(Modifier.cascade().clip(RoundedCornerShape(14.dp)).clickable { vm.play(sortedSongs, i) }) {
                        Artwork(song.albumId, song.album, Modifier.fillMaxWidth().aspectRatio(1f), RoundedCornerShape(14.dp))
                        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (active) FontWeight.ExtraBold else FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                                Text(song.artist + " · " + formatTime(song.duration), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { onMore(song) }, modifier = Modifier.size(32.dp)) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.more), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            tab == 0 -> androidx.compose.material3.pulltorefresh.PullToRefreshBox(
              isRefreshing = vm.refreshing.collectAsStateWithLifecycle().value,
              onRefresh = { vm.pullRefresh() },
              modifier = Modifier.fillMaxSize(),
            ) {
              val songsList = androidx.compose.foundation.lazy.rememberLazyListState()
              LazyColumn(state = songsList, contentPadding = PaddingValues(top = 6.dp, bottom = BarSpace)) {
                item {
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        PlayButtons({ vm.play(sortedSongs, 0) }, { vm.play(sortedSongs, 0, shuffle = true) })
                    }
                }
                items(sortedSongs.size, key = { sortedSongs[it].id }) { i ->
                    val song = sortedSongs[i]
                    QueueSwipe({ playNext(song) }, { addToQueue(song) }) {
                        SongRow(song, active = state.current?.id == song.id, onMore = { onMore(song) }) { vm.play(sortedSongs, i) }
                    }
                }
              }
              // Handle on the right edge to fly through a long library.
              FastScroller(songsList, sortedSongs.size + 1, BarSpace) { i ->
                  sortedSongs.getOrNull((i - 1).coerceAtLeast(0))?.title?.trim()?.firstOrNull()?.uppercase() ?: ""
              }
            }
            // ---- Albums
            tab == 1 && grid -> LazyVerticalGrid(
                columns = GridCells.Adaptive(150.dp),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = BarSpace),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                items(sortedAlbums.size) { i ->
                    val album = sortedAlbums[i]
                    AlbumCard(album) { onAlbum(album.id) }
                }
            }
            tab == 1 -> LazyColumn(contentPadding = PaddingValues(top = 6.dp, bottom = BarSpace)) {
                items(sortedAlbums.size) { i ->
                    val album = sortedAlbums[i]
                    EntryRow(album.title, album.artist + " · " + pluralStringResource(R.plurals.songs_count, album.songs.size, album.songs.size), { onAlbum(album.id) }) {
                        Artwork(album.id, album.title, Modifier.size(56.dp), RoundedCornerShape(10.dp))
                    }
                }
            }
            // ---- Artists
            tab == 2 && grid -> LazyVerticalGrid(
                columns = GridCells.Adaptive(104.dp),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = BarSpace),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                items(sortedArtists.size) { i ->
                    val artist = sortedArtists[i]
                    Column(
                        modifier = Modifier.cascade().clip(RoundedCornerShape(16.dp)).clickable { onArtist(artist.name) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        ArtistAvatar(artist.name, settings.artistPhotos, Modifier.fillMaxWidth().aspectRatio(1f))
                        Spacer(Modifier.height(8.dp))
                        Text(artist.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
                        Text(pluralStringResource(R.plurals.songs_count, artist.songs.size, artist.songs.size), maxLines = 1, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            tab == 2 -> LazyColumn(contentPadding = PaddingValues(top = 6.dp, bottom = BarSpace)) {
                items(sortedArtists.size) { i ->
                    val artist = sortedArtists[i]
                    EntryRow(artist.name, pluralStringResource(R.plurals.songs_count, artist.songs.size, artist.songs.size), { onArtist(artist.name) }) {
                        ArtistAvatar(artist.name, settings.artistPhotos, Modifier.size(56.dp))
                    }
                }
            }
            // ---- Playlists
            else -> LazyColumn(contentPadding = PaddingValues(top = 6.dp, bottom = BarSpace)) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().clickable { creating = true }.padding(horizontal = 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(52.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.onSurface), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Add, contentDescription = null, tint = MaterialTheme.colorScheme.surface)
                        }
                        Spacer(Modifier.width(14.dp))
                        Text(stringResource(R.string.new_playlist), fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                item {
                    PlaylistRow(stringResource(R.string.favorites), settings.favorites.size, Icons.Rounded.Favorite) { onPlaylist(FAVORITES_KEY) }
                }
                val names = settings.playlists.keys.toList()
                items(names.size) { i ->
                    val name = names[i]
                    PlaylistRow(name, settings.playlists[name]?.size ?: 0, Icons.Rounded.QueueMusic) { onPlaylist(name) }
                }
            }
        }
        }
    }

    if (creating) {
        NewPlaylistDialog(onDismiss = { creating = false }) { name ->
            vm.createPlaylist(name)
            creating = false
        }
    }
}

// ---------------------------------------------------------------- Search

/** One field that looks through the songs, albums and artists on the phone. */
@Composable
fun SearchScreen(
    vm: PlayerViewModel,
    onAlbum: (Long) -> Unit,
    onArtist: (String) -> Unit,
    onMore: (Song) -> Unit,
) {
    val songs by vm.songs.collectAsStateWithLifecycle()
    val albums by vm.albums.collectAsStateWithLifecycle()
    val artists by vm.artists.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val state by vm.state.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    val q = query.trim()
    val foundSongs = remember(q, songs) {
        if (q.isEmpty()) emptyList() else songs.filter { it.title.contains(q, true) || it.artist.contains(q, true) }.take(10)
    }
    val foundAlbums = remember(q, albums) {
        if (q.isEmpty()) emptyList() else albums.filter { it.title.contains(q, true) }.take(5)
    }
    val foundArtists = remember(q, artists) {
        if (q.isEmpty()) emptyList() else artists.filter { it.name.contains(q, true) }.take(5)
    }
    val local = foundSongs.isNotEmpty() || foundAlbums.isNotEmpty() || foundArtists.isNotEmpty()

    LazyColumn(contentPadding = PaddingValues(bottom = BarSpace)) {
        stickyHeader {
            Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.background.copy(alpha = 0.96f)).statusBarsPadding()) {
                TextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text(stringResource(R.string.search_all_hint)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.clear))
                            }
                        }
                    },
                    shape = CircleShape,
                    colors = TextFieldDefaults.colors(
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    ),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                )
            }
        }
        if (q.isEmpty()) {
            item { EmptyState(stringResource(R.string.search_all_title), stringResource(R.string.search_all_text)) }
        }
        if (local) {
            item { GroupLabel(stringResource(R.string.my_music)) }
            items(foundSongs.size) { i ->
                val song = foundSongs[i]
                QueueSwipe({ vm.playNext(song) }, { vm.addToQueue(song) }) {
                    SongRow(song, active = state.current?.id == song.id, onMore = { onMore(song) }) { vm.play(foundSongs, i) }
                }
            }
            items(foundAlbums.size) { i ->
                val album = foundAlbums[i]
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { onAlbum(album.id) }.padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Artwork(album.id, album.title, Modifier.size(52.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(album.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                        Text(stringResource(R.string.album_by, album.artist), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(foundArtists.size) { i ->
                val artist = foundArtists[i]
                Row(
                    modifier = Modifier.fillMaxWidth().clickable { onArtist(artist.name) }.padding(horizontal = 20.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ArtistAvatar(artist.name, settings.artistPhotos, Modifier.size(52.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(artist.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                        Text(pluralStringResource(R.plurals.songs_count, artist.songs.size, artist.songs.size), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (q.isNotEmpty() && !local) {
            item { EmptyState(stringResource(R.string.no_results, q)) }
        }
    }
}

/** Recents, YouTube-Music style: columns of four rows, the next column peeking in from the right. */
@Composable
private fun RecentsGrid(list: List<Song>, current: Long?, onMore: (Song) -> Unit, onPlay: (List<Song>, Int) -> Unit) {
    val columns = list.chunked(4)
    val pager = androidx.compose.foundation.pager.rememberPagerState { columns.size }
    androidx.compose.foundation.pager.HorizontalPager(
        state = pager,
        contentPadding = PaddingValues(start = 20.dp, end = 44.dp),
        pageSpacing = 14.dp,
        verticalAlignment = Alignment.Top,
        modifier = Modifier.cascade(),
    ) { page ->
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            columns[page].forEachIndexed { row, song ->
                val index = page * 4 + row
                val active = song.id == current
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onPlay(list, index) },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Artwork(song.albumId, song.album, Modifier.size(54.dp), RoundedCornerShape(10.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            song.title,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodyLarge,
                            color = if (active) Color(0xFFFF5A5F) else MaterialTheme.colorScheme.onSurface,
                        )
                        Text(song.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { onMore(song) }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.more), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** Home's "Audio path" card: the live verdict and the format change, file → what reaches the ears. */
@Composable
private fun AudioPathCard(song: Song, settings: com.symphony.music.data.AppSettings) {
    val context = LocalContext.current
    var open by remember { mutableStateOf(false) }
    val input by com.symphony.music.playback.PlaybackInfo.input.collectAsStateWithLifecycle()
    val output by com.symphony.music.playback.PlaybackInfo.output.collectAsStateWithLifecycle()
    val bitPerfect by com.symphony.music.playback.PlaybackInfo.bitPerfect.collectAsStateWithLifecycle()
    val file by androidx.compose.runtime.produceState<FileFacts?>(null, song.id) { value = readFile(context, song) }
    val mixer = remember {
        (context.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager)
            .getProperty(android.media.AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE)?.toIntOrNull() ?: 0
    }
    val ext = song.path.substringAfterLast('.', "").uppercase()
    val rate = input?.sampleRate?.takeIf { it > 0 } ?: file?.rate ?: 0
    val bits = file?.bits?.takeIf { it > 0 }
    val source = listOfNotNull(ext.ifBlank { null }, bits?.let { stringResource(R.string.ap_bits, it) }, rate.takeIf { it > 0 }?.let { khz(it) }).joinToString(" · ")
    val o = output
    val finalRate = if (bitPerfect) rate else if (mixer > 0) mixer else o?.sampleRate ?: 0
    val target = if (o == null) null else encodingName(o.encoding) + (if (finalRate > 0) " · " + khz(finalRate) else "")
    val outBits = when (o?.encoding) { android.media.AudioFormat.ENCODING_PCM_16BIT -> 16; android.media.AudioFormat.ENCODING_PCM_24BIT_PACKED -> 24; else -> 32 }
    val good = Color(0xFF4ADE80)
    val warn = Color(0xFFFBBF24)
    val (verdict, tint) = when {
        o == null -> stringResource(R.string.ap_waiting) to MaterialTheme.colorScheme.onSurfaceVariant
        bitPerfect -> stringResource(R.string.ap_v_bitperfect) to good
        mixer > 0 && rate > 0 && rate != mixer -> stringResource(R.string.card_resampled) to warn
        bits != null && bits > outBits -> stringResource(R.string.card_converted) to warn
        else -> stringResource(R.string.ap_v_faithful) to good
    }
    Row(
        Modifier
            .cascade()
            .padding(start = 20.dp, end = 20.dp, top = 14.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable { open = true }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayingBars(LocalIsPlaying.current, tint, Modifier.size(width = 26.dp, height = 22.dp))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.ap_title), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
            Text(verdict, color = tint, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
            if (source.isNotEmpty()) Text(
                source + (target?.let { "  →  $it" } ?: ""),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
            )
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (open) AudioPathSheet(song, settings) { open = false }
}
