package com.symphony.music.ui

import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Translate
import android.content.Context
import android.media.AudioManager
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import kotlinx.coroutines.delay
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalView
import android.view.HapticFeedbackConstants
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.expandHorizontally
import com.symphony.music.data.LyricLine
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.Player
import com.symphony.music.PlayerState
import com.symphony.music.PlayerViewModel
import com.symphony.music.R
import com.symphony.music.data.LyricsData
import com.symphony.music.data.Song
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val DefaultTint = Color(0xFF1E1E24)
private val Soft = Color.White.copy(alpha = 0.72f)

private const val MODE_COVER = 0
private const val MODE_QUEUE = 1
private const val MODE_LYRICS = 2

/** Full-screen player: cover, queue or lyrics on top, controls below. */
@Composable
fun NowPlaying(vm: PlayerViewModel, onClose: () -> Unit, onMore: (Song) -> Unit, onArtist: (String) -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val lyrics by vm.lyrics.collectAsStateWithLifecycle()
    val lyricsStatus by vm.lyricsStatus.collectAsStateWithLifecycle()
    val lyricsError by vm.lyricsError.collectAsStateWithLifecycle()
    val song = state.current
    if (song == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }

    // White status-bar icons while the player is open, whatever the theme; restored on closing.
    val window = (LocalView.current.context as? android.app.Activity)?.window
    val barView = LocalView.current
    DisposableEffect(window) {
        val controller = window?.let { androidx.core.view.WindowCompat.getInsetsController(it, barView) }
        val before = controller?.isAppearanceLightStatusBars
        controller?.isAppearanceLightStatusBars = false
        onDispose { if (before != null) controller?.isAppearanceLightStatusBars = before }
    }

    val context = LocalContext.current
    val rawTint by produceState(DefaultTint, song.albumId) {
        val found = dominantColor(context, song.artUri)
        value = if (found != null) lerp(found, Color.Black, 0.45f) else DefaultTint
    }
    val tint by animateColorAsState(rawTint, tween(700), label = "tint")
    // The cover breathes: full size while playing, slightly smaller when paused.
    val coverScale by animateFloatAsState(
        targetValue = if (state.isPlaying) 1f else 0.93f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow),
        label = "cover",
    )
    val glows by produceState(emptyList<Color>(), song.albumId) {
        value = paletteColors(context, song.artUri)
    }
    val drift = rememberInfiniteTransition(label = "drift")
    val phase by drift.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(28_000, easing = LinearEasing)),
        label = "phase",
    )
    var mode by rememberSaveable { mutableStateOf(MODE_COVER) }
    // A short message over the player that fades after two seconds.
    var notice by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(notice) {
        if (notice != null) {
            delay(2000)
            notice = null
        }
    }
    val unavailable = stringResource(R.string.lyrics_unavailable)
    val searching = stringResource(R.string.lyrics_searching)
    // The lyrics page opens only when there are lyrics to show.
    val openMode: (Int) -> Unit = { target ->
        if (target != MODE_LYRICS || mode == MODE_LYRICS || lyrics != null) {
            mode = if (mode == target) MODE_COVER else target
        } else {
            when (lyricsStatus) {
                1 -> notice = searching
                4 -> {
                    vm.retryLyrics()
                    notice = searching
                }
                else -> notice = unavailable
            }
        }
    }
    // A new song without lyrics sends the lyrics page back to the cover.
    LaunchedEffect(lyricsStatus, mode) {
        if (mode == MODE_LYRICS && lyrics == null && (lyricsStatus == 3 || lyricsStatus == 4)) {
            mode = MODE_COVER
            notice = unavailable
        }
    }
    val activeLine = remember(lyrics, state.position) { currentLine(lyrics, state.position) }
    var showPath by remember { mutableStateOf(false) }

    CompositionLocalProvider(LocalContentColor provides Color.White) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(tint, lerp(tint, Color.Black, 0.5f))))
                .pointerInput(Unit) { detectTapGestures { } },
        ) {
            // Blurred copy of the cover behind the whole screen (Android 12 and later).
            if (settings.fullCover && Build.VERSION.SDK_INT >= 31) {
                Crossfade(targetState = song, animationSpec = tween(700), label = "backdrop") { s ->
                    Artwork(
                        s.albumId,
                        s.album,
                        Modifier.fillMaxSize().graphicsLayer {
                            scaleX = 1.5f
                            scaleY = 1.5f
                        }.blur(90.dp),
                        RectangleShape,
                    )
                }
                // Soft colour glows taken from the cover drift slowly behind everything.
                if (glows.isNotEmpty()) {
                    Canvas(Modifier.fillMaxSize()) {
                        val reach = size.width * 0.8f
                        glows.forEachIndexed { i, colour ->
                            val turn = phase * (if (i == 1) 2f else 1f) + i * 2.1f
                            val centre = Offset(
                                size.width * (0.5f + 0.4f * cos(turn)),
                                size.height * (0.62f + 0.28f * sin(turn * (if (i == 2) 2f else 1f) + i)),
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(colour.copy(alpha = 0.55f), Color.Transparent),
                                    center = centre,
                                    radius = reach,
                                ),
                                radius = reach,
                                center = centre,
                            )
                        }
                    }
                }
                // Darker towards the bottom so the controls stay readable, with no visible band.
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.08f),
                            0.5f to Color.Black.copy(alpha = 0.22f),
                            1f to Color.Black.copy(alpha = 0.58f),
                        )
                    )
                )
            }
            // A soft shade under the status bar so the time, network and battery stay readable on any cover.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.55f),
                            0.45f to Color.Black.copy(alpha = 0.25f),
                            1f to Color.Transparent,
                        )
                    )
            )
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxWidth().weight(1f)) {
                    Crossfade(targetState = mode, animationSpec = tween(320), modifier = Modifier.fillMaxSize(), label = "mode") { shown ->
                        when (shown) {
                            MODE_QUEUE -> QueueList(state, vm, onMore)
                            MODE_LYRICS -> LyricsView(lyrics, activeLine, settings.syncedLyrics, settings.blurLyrics, lyricsStatus, lyricsError, { vm.retryLyrics() }, state.position, state.isPlaying) { vm.seekTo(it) }
                            else -> Crossfade(targetState = song, animationSpec = tween(520), modifier = Modifier.fillMaxSize(), label = "song") { s ->
                                CompositionLocalProvider(LocalIsPlaying provides state.isPlaying) {
                                    Cover(s, settings.fullCover, if (settings.fullCover) 1f else coverScale, settings.doubleTapSeek, { vm.seekBy(it) }, onClose, settings.coverBleed)
                                }
                            }
                        }
                    }
                    // The closing handle only shows over the lyrics; the cover stays clean.
                    if (mode == MODE_LYRICS) Box(
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .size(width = 72.dp, height = 36.dp)
                            .clickable(onClickLabel = stringResource(R.string.close), onClick = onClose),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(Modifier.size(width = 40.dp, height = 5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.7f)))
                    }
                    androidx.compose.animation.AnimatedVisibility(
                        visible = notice != null,
                        enter = fadeIn(tween(200)),
                        exit = fadeOut(tween(300)),
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp),
                    ) {
                        var shown by remember { mutableStateOf("") }
                        notice?.let { shown = it }
                        Text(
                            text = shown,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.6f))
                                .padding(horizontal = 18.dp, vertical = 10.dp),
                        )
                    }
                }
                Controls(
                    song = song,
                    state = state,
                    vm = vm,
                    favorite = song.id in settings.favorites,
                    lyricLine = if (mode == MODE_COVER && settings.syncedLyrics && lyrics?.synced == true && activeLine >= 0) {
                        lyrics?.lines?.getOrNull(activeLine)?.text
                    } else null,
                    hasLyrics = lyrics != null,
                    mode = mode,
                    showVolume = !settings.hideVolume,
                    onMode = openMode,
                    onMore = { onMore(song) },
                    onArtist = { onArtist(song.artist) },
                )
            }
        }
    }
}

/** "Lossless" for uncompressed formats, otherwise judged from the file's bitrate. */
@Composable
private fun qualityLabel(song: Song): String {
    val extension = song.path.substringAfterLast('.', "").lowercase()
    return when {
        extension in setOf("flac", "wav", "aiff", "aif", "ape", "alac", "dsf") -> stringResource(R.string.quality_lossless)
        song.bitrate >= 256_000 -> stringResource(R.string.quality_high)
        song.bitrate > 0 -> stringResource(R.string.quality_standard)
        else -> extension.uppercase()
    }
}

private fun currentLine(lyrics: LyricsData?, position: Long): Int {
    if (lyrics == null || !lyrics.synced) return -1
    var index = -1
    for (i in lyrics.lines.indices) {
        if (lyrics.lines[i].timeMs <= position) index = i else break
    }
    return index
}

@Composable
private fun Cover(song: Song, fullCover: Boolean, scale: Float, doubleTap: Boolean, onSeekBy: (Long) -> Unit, onClose: () -> Unit, bleed: Boolean = false) {
    // Double tap on the left or right half of the cover skips 5 seconds back or forward.
    val taps = Modifier.pointerInput(doubleTap) {
        detectTapGestures(onDoubleTap = { offset ->
            if (doubleTap) onSeekBy(if (offset.x < size.width / 2f) -5000L else 5000L)
        })
    }
    // Dragging down moves the whole player with the finger; let go far enough and it closes.
    val handler = LocalPlayerDrag.current
    val drag = Modifier.pointerInput(handler) {
        var total = 0f
        detectVerticalDragGestures(
            onDragStart = { total = 0f },
            onDragEnd = { if (handler != null) handler.onRelease() else if (total > 160f) onClose() },
            onDragCancel = { handler?.onRelease() },
        ) { _, amount ->
            total += amount
            handler?.onDrag(amount)
        }
    }
    // A new song arrives as a rounded card that grows into place, as in Apple Music.
    val arrive = remember { Animatable(1f) }
    var firstSong by remember { mutableStateOf(true) }
    LaunchedEffect(song.id) {
        if (firstSong) { firstSong = false; return@LaunchedEffect }
        arrive.snapTo(0.8f)
        arrive.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 210f))
    }
    val density = LocalDensity.current
    val arriveLayer = Modifier.graphicsLayer {
        val a = arrive.value
        scaleX = a
        scaleY = a
        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.32f)
        val corner = with(density) { (((1f - a) / 0.2f).coerceIn(0f, 1f) * 26.dp.toPx()) }
        shape = RoundedCornerShape(corner)
        clip = a < 0.999f
    }
    if (fullCover && bleed) {
        // Edge to edge from the very top, a little taller than the space above the title.
        // Going down, the picture turns into a blurred copy of itself, then into the backdrop.
        BoxWithConstraints(Modifier.fillMaxSize().then(arriveLayer).then(drag).then(taps)) {
            val tall = maxHeight * 1.12f
            // The picture lives: while the song plays it drifts and breathes very slowly
            // (a slow zoom and pan, like Apple Music's moving covers), and stops when paused.
            val playing = LocalIsPlaying.current
            val drift = remember { Animatable(0f) }
            LaunchedEffect(playing, song.id) {
                if (!playing) return@LaunchedEffect
                while (true) {
                    drift.animateTo(1f, tween(((1f - drift.value) * 14000).toInt().coerceAtLeast(1), easing = androidx.compose.animation.core.LinearOutSlowInEasing))
                    drift.animateTo(0f, tween(14000, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                }
            }
            Box(
                Modifier
                    .fillMaxWidth()
                    .wrapContentHeight(align = Alignment.Top, unbounded = true)
                    .height(tall)
                    .graphicsLayer {
                        val d = drift.value
                        val zoom = 1.03f + 0.07f * d
                        scaleX = zoom
                        scaleY = zoom
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0.25f)
                        translationX = (d - 0.5f) * 10.dp.toPx()
                        translationY = (0.5f - d) * 6.dp.toPx()
                    },
            ) {
                if (Build.VERSION.SDK_INT >= 31) {
                    Artwork(
                        song.albumId,
                        song.album,
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                drawRect(
                                    brush = Brush.verticalGradient(
                                        0f to Color.Transparent,
                                        0.38f to Color.Transparent,
                                        0.58f to Color.Black,
                                        0.78f to Color.Black.copy(alpha = 0.55f),
                                        0.95f to Color.Transparent,
                                    ),
                                    blendMode = BlendMode.DstIn,
                                )
                            }
                            .blur(28.dp),
                        RectangleShape,
                    )
                }
                // The sharp cover stays square, the whole picture across the width (nothing cut
                // on the sides), melting at its foot into the blurred copy below.
                Artwork(
                    song.albumId,
                    song.album,
                    Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                brush = Brush.verticalGradient(
                                    0f to Color.Black,
                                    0.72f to Color.Black,
                                    0.86f to Color.Black.copy(alpha = 0.45f),
                                    1f to Color.Transparent,
                                ),
                                blendMode = BlendMode.DstIn,
                            )
                        },
                    RectangleShape,
                )
            }
        }
    } else if (fullCover) {
        // Square, centred in the space above the title, melting into the blurred backdrop at the top and bottom.
        Box(Modifier.fillMaxSize().then(drag).then(taps), contentAlignment = Alignment.Center) {
            Artwork(
                song.albumId,
                song.album,
                Modifier
                    .aspectRatio(1f)
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent {
                        drawContent()
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.1f to Color.Black.copy(alpha = 0.55f),
                                0.22f to Color.Black,
                                0.62f to Color.Black,
                                0.74f to Color.Black.copy(alpha = 0.7f),
                                0.86f to Color.Black.copy(alpha = 0.3f),
                                0.95f to Color.Transparent,
                                1f to Color.Transparent,
                            ),
                            blendMode = BlendMode.DstIn,
                        )
                    },
                RectangleShape,
            )
        }
    } else {
        Box(Modifier.fillMaxSize().then(drag).then(taps).statusBarsPadding().padding(32.dp), contentAlignment = Alignment.Center) {
            Artwork(
                song.albumId,
                song.album,
                Modifier.fillMaxWidth().aspectRatio(1f).graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
                RoundedCornerShape(16.dp),
            )
        }
    }
}

@Composable
private fun QueueList(state: PlayerState, vm: PlayerViewModel, onMore: (Song) -> Unit) {
    // A local copy follows the finger; the player is told once the drag ends.
    var order by remember(state.queue) { mutableStateOf(state.queue.withIndex().toList()) }
    val listState = rememberLazyListState()
    val reorder = rememberReorderableLazyListState(listState) { from, to ->
        val a = order.indexOfFirst { it.index == from.key }
        val b = order.indexOfFirst { it.index == to.key }
        if (a >= 0 && b >= 0) order = order.toMutableList().apply { add(b, removeAt(a)) }
    }
    val view = LocalView.current
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(top = 44.dp, bottom = 12.dp),
    ) {
        state.current?.let { now ->
            item(key = "now") {
                Row(Modifier.fillMaxWidth().padding(start = 28.dp, end = 20.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Artwork(now.albumId, now.album, Modifier.size(56.dp), RoundedCornerShape(10.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(now.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(now.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, color = Soft)
                    }
                    if (now.hasOptions()) Box(
                        modifier = Modifier.size(40.dp).playerChip().clickable { onMore(now) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.MoreHoriz, contentDescription = stringResource(R.string.more), tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
            }
        }
        item(key = "header") {
            Row(Modifier.fillMaxWidth().padding(start = 28.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.queue), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, modifier = Modifier.weight(1f))
                TextButton(onClick = { vm.clearQueue() }) {
                    Text(stringResource(R.string.clear), color = Soft, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        items(order, key = { it.index }) { entry ->
            val song = entry.value
            val active = entry.index == state.index
            ReorderableItem(reorder, key = entry.index) { dragging ->
                val lift by animateDpAsState(if (dragging) 8.dp else 0.dp, label = "lift")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(lift, RoundedCornerShape(14.dp))
                        .background(if (dragging) Color.White.copy(alpha = 0.12f) else Color.Transparent, RoundedCornerShape(14.dp))
                        .clickable { vm.jumpTo(entry.index) }
                        .padding(start = 28.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Artwork(song.albumId, song.album, Modifier.size(46.dp), RoundedCornerShape(8.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold)
                        Text(song.artist, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, color = Soft)
                    }
                    if (active) {
                        PlayingBars(state.isPlaying, Color.White, Modifier.padding(horizontal = 14.dp))
                    } else {
                        IconButton(onClick = { vm.removeFromQueue(entry.index) }) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.remove), tint = Soft)
                        }
                    }
                    IconButton(
                        onClick = {},
                        modifier = Modifier.draggableHandle(
                            onDragStarted = { view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS) },
                            onDragStopped = {
                                val to = order.indexOfFirst { it.index == entry.index }
                                if (to >= 0 && to != entry.index) vm.moveInQueue(entry.index, to)
                            },
                        ),
                    ) {
                        Icon(Icons.Rounded.DragHandle, contentDescription = stringResource(R.string.reorder), tint = Soft)
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricsView(
    lyrics: LyricsData?,
    activeLine: Int,
    highlight: Boolean,
    blurOthers: Boolean,
    status: Int,
    error: String,
    onRetry: () -> Unit,
    positionMs: Long,
    playing: Boolean,
    onSeek: (Long) -> Unit,
) {
    if (lyrics == null) {
        Column(
            modifier = Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            if (status == 1 || status == 0) {
                CircularProgressIndicator(color = Color.White)
                Spacer(Modifier.height(16.dp))
                Text(stringResource(R.string.lyrics_searching), color = Soft)
            } else {
                Text(
                    text = if (status == 4) stringResource(R.string.lyrics_error) else stringResource(R.string.no_lyrics),
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                )
                if (status == 4 && error.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(error, color = Soft, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(16.dp))
                TextButton(onClick = onRetry) {
                    Text(stringResource(R.string.retry), color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
        return
    }
    // A smooth clock between the player's half-second updates, so words light up on time.
    var anchorPos by remember { mutableLongStateOf(positionMs) }
    var anchorAt by remember { mutableLongStateOf(System.nanoTime()) }
    LaunchedEffect(positionMs) {
        anchorPos = positionMs
        anchorAt = System.nanoTime()
    }
    val clock by produceState(positionMs, playing) {
        while (true) {
            withFrameNanos {
                value = if (playing) anchorPos + ((System.nanoTime() - anchorAt) / 1_000_000).coerceAtMost(1500) else anchorPos
            }
        }
    }
    val context = LocalContext.current
    val store = remember { context.getSharedPreferences("ui", Context.MODE_PRIVATE) }
    var target by remember {
        val saved = store.getString("lyrics_tr", "") ?: ""
        mutableStateOf(if (saved.isEmpty() || com.symphony.music.data.LyricsTranslator.targets.any { it.first == saved }) saved else "fr")
    }
    var menu by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val translated by produceState<List<String?>>(emptyList(), lyrics, target) {
        value = emptyList()
        failed = false
        if (target.isEmpty()) return@produceState
        busy = true
        val result = runCatching { com.symphony.music.data.LyricsTranslator.translate(context, lyrics.lines.map { it.text }, target) }.getOrNull()
        busy = false
        failed = result == null || result.failed
        value = result?.lines ?: emptyList()
    }
    val listState = rememberLazyListState()
    val follow = lyrics.synced && highlight
    val current = if (follow) currentLine(lyrics, clock) else -1
    LaunchedEffect(current, follow) {
        if (follow && current >= 0) listState.animateScrollToItem((current).coerceAtLeast(0))
    }
    Box(Modifier.fillMaxSize()) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 26.dp, end = 26.dp, top = 120.dp, bottom = 260.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp),
    ) {
        // Before the first line: three dots breathing, as in a long instrumental intro.
        if (follow && current < 0 && lyrics.lines.isNotEmpty()) {
            item(key = "intro") { BreathingDots() }
        }
        items(lyrics.lines.size, key = { it }) { i ->
            val line = lyrics.lines[i]
            val isActive = follow && i == current
            val past = follow && i < current
            val alpha by animateFloatAsState(
                targetValue = when {
                    !follow || isActive -> 1f
                    past -> 0.32f
                    else -> 0.45f
                },
                animationSpec = tween(450),
                label = "lineAlpha",
            )
            val scale by animateFloatAsState(
                targetValue = if (!follow || isActive) 1f else 0.94f,
                animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessLow),
                label = "lineScale",
            )
            val distance = if (current < 0) 2 else kotlin.math.abs(i - current)
            val blurred by animateDpAsState(
                targetValue = if (follow && !isActive && blurOthers) (distance.coerceAtMost(3) * 1.1f).dp else 0.dp,
                animationSpec = tween(450),
                label = "lineBlur",
            )
            val nextStart = lyrics.lines.getOrNull(i + 1)?.timeMs ?: (line.timeMs + 5000)
            Column(
                Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        this.alpha = alpha
                        transformOrigin = TransformOrigin(0f, 0.5f)
                    }
                    .blur(blurred)
                    .then(if (lyrics.synced) Modifier.clickable { onSeek(line.timeMs) } else Modifier),
            ) {
                Text(
                    text = if (isActive) sungText(line, nextStart, clock) else AnnotatedString(line.text),
                    modifier = Modifier.fillMaxWidth(),
                    fontSize = if (lyrics.synced) 30.sp else 24.sp,
                    lineHeight = if (lyrics.synced) 37.sp else 31.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                )
                // The translation, smaller and softer, right under its line.
                androidx.compose.animation.AnimatedVisibility(visible = translated.getOrNull(i) != null) {
                    Text(
                        text = translated.getOrNull(i).orEmpty(),
                        modifier = Modifier.padding(top = 6.dp),
                        fontSize = 18.sp,
                        lineHeight = 23.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White.copy(alpha = 0.62f),
                    )
                }
            }
        }
    }
    // Translate: the language pill at the top right; touch it to pick a language or turn it off.
    Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 48.dp, end = 20.dp)) {
        Row(
            Modifier
                .clip(CircleShape)
                .background(Color.White.copy(alpha = if (target.isEmpty()) 0.14f else 0.28f))
                .clickable(onClickLabel = stringResource(R.string.translate)) { menu = true }
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (busy) CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
            else Icon(Icons.Rounded.Translate, contentDescription = stringResource(R.string.translate), tint = Color.White, modifier = Modifier.size(18.dp))
            if (target.isNotEmpty()) {
                Spacer(Modifier.width(6.dp))
                Text(target.uppercase(), color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = RoundedCornerShape(18.dp)) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.translate_off), fontWeight = if (target.isEmpty()) FontWeight.Bold else FontWeight.Normal) },
                onClick = { target = ""; store.edit().putString("lyrics_tr", "").apply(); menu = false },
            )
            com.symphony.music.data.LyricsTranslator.targets.forEach { (code, name) ->
                DropdownMenuItem(
                    text = { Text(name, fontWeight = if (target == code) FontWeight.Bold else FontWeight.Normal) },
                    trailingIcon = { if (target == code) Icon(Icons.Rounded.Check, contentDescription = null) },
                    onClick = { target = code; store.edit().putString("lyrics_tr", code).apply(); menu = false },
                )
            }
        }
    }
    if (failed) {
        Text(
            stringResource(R.string.translate_failed),
            color = Color.White,
            fontSize = 13.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 20.dp)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.6f))
                .padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
    }
}

/**
 * The active line: what has been sung is bright, the word being sung brightens as it goes, the rest
 * waits dimmed. With word timing from the source this follows each word; otherwise it moves word by
 * word across the line's length.
 */
private fun sungText(line: LyricLine, nextStart: Long, clock: Long): AnnotatedString {
    val bright = Color.White
    val dim = Color.White.copy(alpha = 0.42f)
    // Pieces with their start and end times.
    val pieces: List<Triple<String, Long, Long>> = if (line.words.isNotEmpty()) {
        line.words.mapIndexed { i, w ->
            val end = line.words.getOrNull(i + 1)?.timeMs ?: minOf(nextStart, w.timeMs + 1500)
            Triple(w.text, w.timeMs, end)
        }
    } else {
        // No word timing: spread the words over the line's time, weighted by length.
        val words = Regex("""\S+\s*""").findAll(line.text).map { it.value }.toList()
        val span = (nextStart - line.timeMs).coerceIn(800, 12_000)
        val total = words.sumOf { it.length }.coerceAtLeast(1)
        var t = line.timeMs.toDouble()
        words.map { w ->
            val d = span * w.length.toDouble() / total
            val piece = Triple(w, t.toLong(), (t + d).toLong())
            t += d
            piece
        }
    }
    return buildAnnotatedString {
        var first = true
        for ((text, start, end) in pieces) {
            val shown = if (first) text.trimStart() else text
            first = false
            val color = when {
                clock >= end -> bright
                clock <= start -> dim
                else -> lerp(dim, bright, ((clock - start).toFloat() / (end - start).coerceAtLeast(1)).coerceIn(0f, 1f))
            }
            withStyle(SpanStyle(color = color)) { append(shown) }
        }
    }
}

/** Three dots that swell in turn, while the music plays before the first words. */
@Composable
private fun BreathingDots() {
    val beat = rememberInfiniteTransition(label = "dots")
    Row(Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for (i in 0..2) {
            val k by beat.animateFloat(
                initialValue = 0.6f,
                targetValue = 1.15f,
                animationSpec = infiniteRepeatable(tween(700, delayMillis = i * 180, easing = FastOutSlowInEasing), RepeatMode.Reverse),
                label = "dot$i",
            )
            Box(
                Modifier
                    .size(12.dp)
                    .graphicsLayer {
                        scaleX = k
                        scaleY = k
                        alpha = 0.4f + 0.5f * (k - 0.6f) / 0.55f
                    }
                    .clip(CircleShape)
                    .background(Color.White)
            )
        }
    }
}

@Composable
private fun Controls(
    song: Song,
    state: PlayerState,
    vm: PlayerViewModel,
    favorite: Boolean,
    lyricLine: String?,
    hasLyrics: Boolean,
    mode: Int,
    showVolume: Boolean,
    onMode: (Int) -> Unit,
    onMore: () -> Unit,
    onArtist: () -> Unit,
    onQuality: () -> Unit = {},
) {
    Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 28.dp, end = 28.dp, top = 8.dp, bottom = 16.dp)) {
        if (mode != MODE_QUEUE) Row(verticalAlignment = Alignment.CenterVertically) {
            // On the lyrics page, a small cover beside the title; touching either brings the cover back.
            AnimatedVisibility(
                visible = mode == MODE_LYRICS,
                enter = fadeIn(tween(250)) + expandHorizontally(tween(300)),
                exit = fadeOut(tween(150)) + shrinkHorizontally(tween(250)),
            ) {
                Artwork(
                    song.albumId, song.album,
                    Modifier.padding(end = 14.dp).size(52.dp).clip(RoundedCornerShape(12.dp)).clickable { onMode(MODE_LYRICS) },
                    RoundedCornerShape(12.dp),
                )
            }
            Column(Modifier.weight(1f).then(if (mode == MODE_LYRICS) Modifier.clickable { onMode(MODE_LYRICS) } else Modifier)) {
                Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    text = song.artist,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    style = MaterialTheme.typography.titleMedium,
                    color = Soft,
                    modifier = if (song.id >= 0) Modifier.clickable(onClick = onArtist) else Modifier,
                )
            }
            Spacer(Modifier.width(12.dp))
            if (song.hasOptions()) Box(
                modifier = Modifier.size(40.dp).playerChip().clickable(onClick = onMore),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.MoreHoriz, contentDescription = stringResource(R.string.more), tint = Color.White, modifier = Modifier.size(22.dp))
            }
        }

        if (mode == MODE_COVER) {
            // Current lyric line, or just the invitation, always one tap away from the full lyrics.
            val invite = stringResource(R.string.tap_for_lyrics)
            Row(
                modifier = Modifier.fillMaxWidth().clickable { onMode(MODE_LYRICS) }.padding(top = 16.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (lyricLine.isNullOrBlank()) invite else lyricLine,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier.weight(1f, fill = false),
                )
                Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = Soft, modifier = Modifier.size(20.dp))
            }
        } else {
            Spacer(Modifier.height(8.dp))
        }

        var dragging by remember { mutableStateOf<Float?>(null) }
        val duration = state.duration.coerceAtLeast(1L).toFloat()
        val shown = dragging ?: state.position.toFloat().coerceIn(0f, duration)
        ThinSlider(
            value = shown,
            max = duration,
            label = stringResource(R.string.seek),
            onChange = { dragging = it },
            onFinished = {
                dragging?.let { vm.seekTo(it.toLong()) }
                dragging = null
            },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(formatTime(shown.toLong()), style = MaterialTheme.typography.labelMedium, color = Soft)
            // The quality label only; the full audio path lives on the home screen.
            Row(
                Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Headphones, contentDescription = null, tint = Soft, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(qualityLabel(song), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, color = Soft)
            }
            Text("-" + formatTime((state.duration - shown.toLong()).coerceAtLeast(0)), style = MaterialTheme.typography.labelMedium, color = Soft)
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PressCircle(64.dp, onClick = { vm.previous() }) {
                Icon(Icons.Rounded.FastRewind, contentDescription = stringResource(R.string.previous), modifier = Modifier.size(44.dp))
            }
            PressCircle(76.dp, onClick = { vm.toggle() }) {
                PlayPauseMorph(state.isPlaying, 60.dp, stringResource(if (state.isPlaying) R.string.pause else R.string.play))
            }
            PressCircle(64.dp, onClick = { vm.next() }) {
                Icon(Icons.Rounded.FastForward, contentDescription = stringResource(R.string.next), modifier = Modifier.size(44.dp))
            }
        }

        val context = LocalContext.current
        val audio = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
        val maxVolume = remember { audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
        var volume by remember { mutableFloatStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat()) }
        // Follow the phone's own volume buttons (and any other app changing it) while this screen is open.
        DisposableEffect(audio) {
            val observer = object : android.database.ContentObserver(android.os.Handler(android.os.Looper.getMainLooper())) {
                override fun onChange(selfChange: Boolean) {
                    val now = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
                    if (now != volume.roundToInt()) volume = now.toFloat()
                }
            }
            context.contentResolver.registerContentObserver(android.provider.Settings.System.CONTENT_URI, true, observer)
            val receiver = object : android.content.BroadcastReceiver() {
                override fun onReceive(c: Context?, i: android.content.Intent?) { observer.onChange(false) }
            }
            androidx.core.content.ContextCompat.registerReceiver(
                context, receiver, android.content.IntentFilter("android.media.VOLUME_CHANGED_ACTION"),
                androidx.core.content.ContextCompat.RECEIVER_EXPORTED,
            )
            onDispose {
                context.contentResolver.unregisterContentObserver(observer)
                runCatching { context.unregisterReceiver(receiver) }
            }
        }
        val volumeLabel = stringResource(R.string.volume)
        if (showVolume) Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Symbols.Speaker, contentDescription = null, tint = Soft, modifier = Modifier.size(22.dp))
            ThinSlider(
                value = volume,
                max = maxVolume.toFloat(),
                label = volumeLabel,
                modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                subtle = true,
                onChange = {
                    volume = it
                    audio.setStreamVolume(AudioManager.STREAM_MUSIC, it.roundToInt(), 0)
                },
            )
            Icon(Symbols.SpeakerWaves, contentDescription = volumeLabel, tint = Soft, modifier = Modifier.size(24.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToggleIcon(Symbols.Shuffle, stringResource(R.string.shuffle), state.shuffle) { vm.toggleShuffle() }
            ToggleIcon(
                icon = if (state.repeat == Player.REPEAT_MODE_ONE) Symbols.RepeatOne else Symbols.Repeat,
                label = stringResource(R.string.repeat),
                active = state.repeat != Player.REPEAT_MODE_OFF,
            ) { vm.cycleRepeat() }
            if (song.hasOptions()) ToggleIcon(
                icon = if (favorite) Symbols.HeartFill else Symbols.Heart,
                label = stringResource(R.string.favorite),
                active = favorite,
            ) { vm.toggleFavorite(song.id) }
            // Queue; lyrics open from the line under the title, the sleep timer from the ⋯ menu.
            ToggleIcon(Symbols.Queue, stringResource(R.string.queue), mode == MODE_QUEUE) { onMode(MODE_QUEUE) }
        }
    }
}

/**
 * A transport button with Apple Music's touch: a dark disc swells behind the icon under the finger,
 * the icon dips a little, then both settle back.
 */
@Composable
private fun PressCircle(size: Dp, onClick: () -> Unit, content: @Composable () -> Unit) {
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val disc by animateFloatAsState(if (pressed) 1f else 0f, if (pressed) tween(120) else tween(420), label = "disc")
    val dip by animateFloatAsState(if (pressed) 0.86f else 1f, spring(dampingRatio = 0.45f, stiffness = 600f), label = "dip")
    Box(
        Modifier.size(size).clickable(interactionSource = source, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer { scaleX = 0.6f + 0.4f * disc; scaleY = 0.6f + 0.4f * disc; alpha = disc }
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.38f))
        )
        Box(Modifier.graphicsLayer { scaleX = dip; scaleY = dip }) { content() }
    }
}

/** Thin bar without a thumb; it thickens while a finger drags it. */
@Composable
private fun ThinSlider(
    value: Float,
    max: Float,
    label: String,
    modifier: Modifier = Modifier,
    subtle: Boolean = false,
    onFinished: () -> Unit = {},
    onChange: (Float) -> Unit,
) {
    var active by remember { mutableStateOf(false) }
    val thickness by animateDpAsState(
        if (subtle) (if (active) 10.dp else 7.dp) else (if (active) 11.dp else 7.dp),
        label = "thickness",
    )
    val fraction = if (max > 0f) (value / max).coerceIn(0f, 1f) else 0f
    val change by rememberUpdatedState(onChange)
    val finished by rememberUpdatedState(onFinished)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(30.dp)
            .semantics {
                contentDescription = label
                progressBarRangeInfo = ProgressBarRangeInfo(value, 0f..max)
                setProgress { target ->
                    change(target.coerceIn(0f, max))
                    finished()
                    true
                }
            }
            .pointerInput(max) {
                detectTapGestures { offset ->
                    change((offset.x / size.width).coerceIn(0f, 1f) * max)
                    finished()
                }
            }
            .pointerInput(max) {
                detectHorizontalDragGestures(
                    onDragStart = { active = true },
                    onDragEnd = {
                        active = false
                        finished()
                    },
                    onDragCancel = {
                        active = false
                        finished()
                    },
                ) { input, _ ->
                    change((input.position.x / size.width).coerceIn(0f, 1f) * max)
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(Modifier.fillMaxWidth().height(thickness).clip(CircleShape).background(Color.White.copy(alpha = if (subtle) 0.22f else 0.3f))) {
            Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(Color.White.copy(alpha = if (subtle && !active) 0.7f else 1f)))
        }
    }
}

/** Plain icon; a soft translucent disc behind it marks the active state. */
@Composable
private fun ToggleIcon(icon: ImageVector, label: String, active: Boolean, onClick: () -> Unit) {
    val fill by animateColorAsState(if (active) Color.White.copy(alpha = 0.22f) else Color.Transparent, tween(220), label = "fill")
    val tint by animateColorAsState(if (active) Color.White else Color.White.copy(alpha = 0.82f), tween(220), label = "tint")
    Box(
        modifier = Modifier
            .size(52.dp)
            .clip(CircleShape)
            .background(fill)
            .clickable(onClickLabel = label, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(30.dp))
    }
}
