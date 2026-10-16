package com.symphony.music

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.input.nestedscroll.nestedScroll
import kotlinx.coroutines.launch
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.luminance
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.animation.core.animateFloatAsState
import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.symphony.music.data.AppSettings
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import com.symphony.music.data.Song
import com.symphony.music.ui.AlbumScreen
import com.symphony.music.ui.ArtistScreen
import com.symphony.music.ui.FloatingBar
import com.symphony.music.ui.HomeScreen
import com.symphony.music.ui.MusicScreen
import com.symphony.music.ui.LocalHaze
import com.symphony.music.ui.Cascading
import com.symphony.music.ui.NewPlaylistDialog
import com.symphony.music.ui.NowPlaying
import com.symphony.music.ui.PlaylistScreen
import com.symphony.music.ui.SearchScreen
import com.symphony.music.ui.SettingsScreen
import com.symphony.music.ui.SymphonyTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { SymphonyApp() }
    }
}

private val audioPermission: String
    get() = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE

@Composable
fun SymphonyApp(vm: PlayerViewModel = viewModel()) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(granted) {
        if (granted) {
            vm.refresh()
            // Android 13+: lets the playback notification appear in the shade.
            if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // "High performance": the screen's fastest refresh rate for the app's window.
    LaunchedEffect(settings.highRefresh) {
        val activity = context as? android.app.Activity ?: return@LaunchedEffect
        if (Build.VERSION.SDK_INT < 30) return@LaunchedEffect
        runCatching {
            val display = activity.display ?: return@LaunchedEffect
            val mode = display.mode
            val best = display.supportedModes
                .filter { it.physicalWidth == mode.physicalWidth && it.physicalHeight == mode.physicalHeight }
                .maxByOrNull { it.refreshRate }
            val attrs = activity.window.attributes
            attrs.preferredDisplayModeId = if (settings.highRefresh && best != null) best.modeId else 0
            activity.window.attributes = attrs
        }
    }

    // Coming back to the app looks for songs downloaded in the meantime.
    androidx.lifecycle.compose.LifecycleResumeEffect(granted) {
        if (granted) vm.onResume()
        onPauseOrDispose { }
    }

    SymphonyTheme(settings.theme) {
      CompositionLocalProvider(com.symphony.music.ui.LocalReduceMotion provides settings.reduceMotion) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            if (granted) {
                MainScaffold(vm, settings)
            } else {
                PermissionScreen { launcher.launch(audioPermission) }
            }
        }
      }
    }
}

@Composable
private fun PermissionScreen(onGrant: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        Text(stringResource(R.string.permission_title), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.permission_text), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Spacer(Modifier.height(28.dp))
        Button(onClick = onGrant) { Text(stringResource(R.string.permission_grant), fontWeight = FontWeight.Bold) }
    }
}

private fun NavHostController.openTab(route: String) {
    // A tab already in the stack (Home always is): go back to its root page instead of
    // restoring the album or playlist that was open on top of it.
    val inStack = try {
        getBackStackEntry(route)
        true
    } catch (e: IllegalArgumentException) {
        false
    }
    if (inStack) {
        popBackStack(route, inclusive = false)
        return
    }
    navigate(route) {
        popUpTo("home") { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun MainScaffold(vm: PlayerViewModel, settings: AppSettings) {
    val nav = rememberNavController()
    val state by vm.state.collectAsStateWithLifecycle()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    var playerOpen by rememberSaveable { mutableStateOf(false) }
    val hazeState = remember { HazeState() }
    var menuSong by remember { mutableStateOf<Song?>(null) }

    val openAlbum: (Long) -> Unit = { nav.navigate("album/$it") }
    val openArtist: (String) -> Unit = { nav.navigate("artist/" + Uri.encode(it)) }
    val openPlaylist: (String) -> Unit = { nav.navigate("playlist/" + Uri.encode(it)) }
    val openMenu: (Song) -> Unit = { menuSong = it }

    // The full player grows out of the mini-player: the sheet widens from the capsule to the whole
    // screen with its corners straightening, while the cover flies from its small square to the top.
    val opening = playerOpen && state.current != null
    val openness by animateFloatAsState(
        targetValue = if (opening) 1f else 0f,
        animationSpec = if (opening) spring(dampingRatio = 0.88f, stiffness = 230f) else spring(dampingRatio = 1f, stiffness = 320f),
        label = "open",
    )
    // Apple-Music-style drag: the open player follows the finger down as a card, the page behind
    // grows back to full size; let go low enough and it closes into the mini-player, else springs back.
    val dragY = remember { androidx.compose.animation.core.Animatable(0f) }
    val dragScope = androidx.compose.runtime.rememberCoroutineScope()
    var screenH by remember { mutableStateOf(1f) }
    val playerDrag = remember {
        com.symphony.music.ui.PlayerDrag(
            onDrag = { dy -> dragScope.launch { dragY.snapTo((dragY.value + dy).coerceAtLeast(0f)) } },
            onRelease = {
                if (dragY.value > screenH * 0.18f) playerOpen = false
                else dragScope.launch { dragY.animateTo(0f, spring(dampingRatio = 0.8f, stiffness = 420f)) }
            },
        )
    }
    LaunchedEffect(openness < 0.001f) { if (openness < 0.001f) dragY.snapTo(0f) }
    // The bar folds onto one line while a page scrolls down, and unfolds when it scrolls back up.
    var barFolded by remember { mutableStateOf(false) }
    val barScroll = remember {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            override fun onPostScroll(
                consumed: androidx.compose.ui.geometry.Offset,
                available: androidx.compose.ui.geometry.Offset,
                source: androidx.compose.ui.input.nestedscroll.NestedScrollSource,
            ): androidx.compose.ui.geometry.Offset {
                if (consumed.y < -8f) barFolded = true else if (consumed.y > 8f) barFolded = false
                return androidx.compose.ui.geometry.Offset.Zero
            }
        }
    }
    LaunchedEffect(route) { barFolded = false }
    Box(Modifier.fillMaxSize().onSizeChanged { screenH = it.height.toFloat().coerceAtLeast(1f) }) {
        CompositionLocalProvider(com.symphony.music.ui.LocalIsPlaying provides state.isPlaying) {
        // Tabs cross-fade quickly; detail pages slide in from the right and back out the same way.
        val tabRoutes = setOf("home", "music", "search")
        fun between(a: String?, b: String?) = a in tabRoutes && b in tabRoutes
        NavHost(
            navController = nav,
            startDestination = "home",
            modifier = Modifier
                .fillMaxSize()
                // Behind the open player the page sits slightly smaller, rounded and dimmed, like a card
                // underneath; it grows back as the player is dragged away or closes.
                .graphicsLayer {
                    val k = openness * (1f - (dragY.value / screenH).coerceIn(0f, 1f))
                    val scale = 1f - 0.06f * k
                    scaleX = scale
                    scaleY = scale
                    clip = k > 0.001f
                    shape = RoundedCornerShape((28f * k).dp)
                }
                .drawWithContent {
                    drawContent()
                    val k = openness * (1f - (dragY.value / screenH).coerceIn(0f, 1f))
                    if (k > 0.001f) drawRect(androidx.compose.ui.graphics.Color.Black, alpha = 0.35f * k)
                }
                .nestedScroll(barScroll)
                .hazeSource(hazeState),
            enterTransition = {
                if (settings.reduceMotion) fadeIn(tween(120))
                else if (between(initialState.destination.route, targetState.destination.route)) fadeIn(tween(200))
                else slideInHorizontally(tween(340, easing = FastOutSlowInEasing)) { it / 4 } + fadeIn(tween(260))
            },
            exitTransition = {
                if (settings.reduceMotion) fadeOut(tween(90))
                else if (between(initialState.destination.route, targetState.destination.route)) fadeOut(tween(160))
                else slideOutHorizontally(tween(340, easing = FastOutSlowInEasing)) { -it / 12 } + fadeOut(tween(220))
            },
            popEnterTransition = {
                if (settings.reduceMotion) fadeIn(tween(120))
                else if (between(initialState.destination.route, targetState.destination.route)) fadeIn(tween(200))
                else slideInHorizontally(tween(320, easing = FastOutSlowInEasing)) { -it / 12 } + fadeIn(tween(240))
            },
            popExitTransition = {
                if (settings.reduceMotion) fadeOut(tween(90))
                else if (between(initialState.destination.route, targetState.destination.route)) fadeOut(tween(160))
                else slideOutHorizontally(tween(300, easing = FastOutSlowInEasing)) { it / 4 } + fadeOut(tween(200))
            },
        ) {
            composable("home") { Cascading { HomeScreen(vm, { nav.navigate("settings") }, openPlaylist, openAlbum, openArtist, openMenu, onReplay = { nav.navigate("replay") }) } }
            composable("music") { Cascading { MusicScreen(vm, openAlbum, openArtist, openPlaylist, openMenu) } }
            composable("search") { Cascading { SearchScreen(vm, openAlbum, openArtist, openMenu) } }
            composable("settings") { SettingsScreen(vm, onReplay = { nav.navigate("replay") }) { nav.popBackStack() } }
            composable("replay") { com.symphony.music.ui.ReplayScreen(vm, { nav.popBackStack() }, openArtist, openAlbum) }
            composable("album/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { e ->
                Cascading { AlbumScreen(vm, e.arguments?.getLong("id") ?: 0L, { nav.popBackStack() }, openMenu) }
            }
            composable("artist/{name}") { e ->
                Cascading { ArtistScreen(vm, e.arguments?.getString("name") ?: "", { nav.popBackStack() }, openAlbum, openMenu) }
            }
            composable("playlist/{name}") { e ->
                Cascading { PlaylistScreen(vm, e.arguments?.getString("name") ?: "", { nav.popBackStack() }, openMenu) }
            }
        }
        }

        // Settings is a full page of its own: no player bar, no tabs.
        if (route != "settings") CompositionLocalProvider(LocalHaze provides hazeState) {
        // Album, artist and playlist pages are dark (blurred cover) even in light mode: the bar follows them.
        val darkPage = route?.let { it.startsWith("album/") || it.startsWith("artist/") || it.startsWith("playlist/") } == true
        // A soft fade behind the bar, so the list does not show through the gaps around its bubbles.
        if (!darkPage) {
            val bg = MaterialTheme.colorScheme.background
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(130.dp)
                    .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(bg.copy(alpha = 0f), bg.copy(alpha = 0.75f), bg.copy(alpha = 0.95f))))
            )
        }
        val bar: @Composable () -> Unit = {
            FloatingBar(
                state = state,
                glass = settings.liquidGlass,
                route = route,
                onTab = { nav.openTab(it) },
                onSearch = { nav.openTab("search") },
                onOpenPlayer = { playerOpen = true },
                onToggle = { vm.toggle() },
                onNext = { vm.next() },
                onPrevious = { vm.previous() },
                collapsed = barFolded,
                modifier = Modifier.align(Alignment.BottomCenter),
                hideLabels = settings.hideLabels,
                classic = settings.classicBar,
            )
        }
        if (darkPage) com.symphony.music.ui.AlwaysDark { bar() } else bar()
        }

        val nowSong = state.current
        // The growing sheet takes the cover's colour, the same the player itself uses, so the change is seamless.
        val morphContext = androidx.compose.ui.platform.LocalContext.current
        val coverTint by androidx.compose.runtime.produceState<androidx.compose.ui.graphics.Color?>(null, state.current?.albumId) {
            value = state.current?.let { com.symphony.music.ui.dominantColor(morphContext, it.artUri) }
        }
        val fallbackSheet = MaterialTheme.colorScheme.surfaceContainerHigh
        val capsuleColor = if (MaterialTheme.colorScheme.background.luminance() < 0.5f) MaterialTheme.colorScheme.surfaceContainerHigh
            else MaterialTheme.colorScheme.surfaceContainerLowest
        val sheetColor = coverTint?.let { androidx.compose.ui.graphics.lerp(it, androidx.compose.ui.graphics.Color.Black, 0.45f) } ?: fallbackSheet
        if (openness > 0.001f && nowSong != null) {
            val p = openness
            Box(
                Modifier
                    .fillMaxSize()
                    .drawWithContent {
                        val from = com.symphony.music.ui.PlayerMorph.capsule
                            ?: androidx.compose.ui.geometry.Rect(0f, size.height * 0.86f, size.width, size.height)
                        val dy = dragY.value
                        val l = from.left + (0f - from.left) * p
                        val t = from.top + (dy - from.top) * p
                        val r = from.right + (size.width - from.right) * p
                        val b = from.bottom + (size.height + dy - from.bottom) * p
                        // Rounded while small, and while being dragged down as a card.
                        val radius = (1f - p) * 30.dp.toPx() + p * (dy / 3f).coerceAtMost(34.dp.toPx())
                        val path = androidx.compose.ui.graphics.Path().apply {
                            addRoundRect(androidx.compose.ui.geometry.RoundRect(l, t, r, b, androidx.compose.ui.geometry.CornerRadius(radius)))
                        }
                        clipPath(path) {
                            // The sheet itself: it starts as the capsule (same colour, fading in over the
                            // mini-player) and turns into the player's colour as it grows, so no dark box
                            // ever flashes on a light page.
                            val tone = androidx.compose.ui.graphics.lerp(capsuleColor, sheetColor, (p / 0.5f).coerceIn(0f, 1f))
                            drawRect(tone, alpha = (p / 0.15f).coerceIn(0f, 1f))
                            this@drawWithContent.drawContent()
                        }
                    },
            ) {
                // The player's content only shows once the sheet is big enough, so nothing is squeezed.
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        alpha = ((p - 0.6f) / 0.3f).coerceIn(0f, 1f)
                        translationY = (1f - p) * 36.dp.toPx() + dragY.value
                    },
                ) {
                    CompositionLocalProvider(com.symphony.music.ui.LocalPlayerDrag provides playerDrag) {
                    NowPlaying(
                        vm = vm,
                        onClose = { playerOpen = false },
                        onMore = openMenu,
                        onArtist = {
                            playerOpen = false
                            openArtist(it)
                        },
                    )
                    }
                }
            }
            // The flying cover, from the mini-player's square to the top of the screen; it melts
            // into the player's own cover in the last moments.
            val start = com.symphony.music.ui.PlayerMorph.cover
            if (start != null && p < 0.995f) {
                val density = LocalDensity.current
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val w = constraints.maxWidth.toFloat()
                    val left = start.left * (1f - p)
                    val top = start.top * (1f - p) + dragY.value * p
                    val side = start.width + (w - start.width) * p
                    com.symphony.music.ui.Artwork(
                        nowSong.albumId,
                        nowSong.album,
                        Modifier
                            .offset { IntOffset(left.roundToInt(), top.roundToInt()) }
                            .size(with(density) { side.toDp() })
                            .graphicsLayer { alpha = ((1f - p) / 0.3f).coerceIn(0f, 1f) },
                        RoundedCornerShape((12f * (1f - p)).dp),
                    )
                }
            }
        }
    }

    BackHandler(enabled = playerOpen) { playerOpen = false }

    // A newer build: offered as soon as the app opens, with what changed.
    LaunchedEffect(Unit) { vm.lookForUpdate() }
    val offer by vm.offer.collectAsStateWithLifecycle()
    val updateState by vm.update.collectAsStateWithLifecycle()
    offer?.let { o ->
        com.symphony.music.ui.UpdateSheet(o, updateState, onInstall = { vm.installOffer() }, onLater = { vm.postponeUpdate() })
    }

    menuSong?.let { song ->
        SongMenu(
            song = song,
            settings = settings,
            vm = vm,
            onDismiss = { menuSong = null },
            onAlbum = {
                menuSong = null
                playerOpen = false
                openAlbum(song.albumId)
            },
            onArtist = {
                menuSong = null
                playerOpen = false
                openArtist(song.artist)
            },
        )
    }
}

@Composable
private fun SongMenu(
    song: Song,
    settings: AppSettings,
    vm: PlayerViewModel,
    onDismiss: () -> Unit,
    onAlbum: () -> Unit,
    onArtist: () -> Unit,
) {
    var picking by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    val local = song.id >= 0
    val favorite = song.id in settings.favorites

    val context = LocalContext.current
    val nextLabel = stringResource(R.string.queued_next)
    val queueLabel = stringResource(R.string.queued_end)
    // 0: the menu; 1: equalizer; 2: sleep timer; 3: details. The menu closes while another sheet is up.
    var sub by remember { mutableIntStateOf(0) }
    // Deleting goes through Android's own confirmation; the file lands in the phone's trash (30 days).
    val trashedLabel = stringResource(R.string.delete_done)
    val deleter = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            vm.forgetSong(song.id)
            android.widget.Toast.makeText(context, String.format(trashedLabel, song.title), android.widget.Toast.LENGTH_SHORT).show()
        }
        onDismiss()
    }
    when (sub) {
        1 -> com.symphony.music.ui.EqualizerSheet(vm) { onDismiss() }
        2 -> com.symphony.music.ui.SleepSheet { onDismiss() }
        3 -> com.symphony.music.ui.SongDetailsDialog(song) { onDismiss() }
    }
    if (sub == 0) ModalBottomSheet(onDismissRequest = onDismiss, containerColor = MaterialTheme.colorScheme.surfaceContainerLow    ) {
        com.symphony.music.ui.SongSheet(
            song = song,
            favorite = favorite,
            onFavorite = { vm.toggleFavorite(song.id) },
            onPlayNext = {
                vm.playNext(song)
                android.widget.Toast.makeText(context, String.format(nextLabel, song.title), android.widget.Toast.LENGTH_SHORT).show()
                onDismiss()
            },
            onQueue = {
                vm.addToQueue(song)
                android.widget.Toast.makeText(context, String.format(queueLabel, song.title), android.widget.Toast.LENGTH_SHORT).show()
                onDismiss()
            },
            onPlaylist = { picking = true },
            onAlbum = onAlbum,
            onArtist = onArtist,
            onEqualizer = { sub = 1 },
            onSleep = { sub = 2 },
            onDetails = { sub = 3 },
            onDelete = if (local) ({
                runCatching {
                    if (Build.VERSION.SDK_INT >= 30) {
                        val request = android.provider.MediaStore.createTrashRequest(context.contentResolver, listOf(song.uri), true)
                        deleter.launch(androidx.activity.result.IntentSenderRequest.Builder(request.intentSender).build())
                    } else {
                        context.contentResolver.delete(song.uri, null, null)
                        vm.forgetSong(song.id)
                        android.widget.Toast.makeText(context, String.format(trashedLabel, song.title), android.widget.Toast.LENGTH_SHORT).show()
                        onDismiss()
                    }
                }.onFailure {
                    if (Build.VERSION.SDK_INT >= 29 && it is android.app.RecoverableSecurityException) {
                        deleter.launch(androidx.activity.result.IntentSenderRequest.Builder(it.userAction.actionIntent.intentSender).build())
                    }
                }
            }) else null,
        )
    }

    if (picking) {
        AlertDialog(
            onDismissRequest = { picking = false },
            title = { Text(stringResource(R.string.add_to_playlist)) },
            text = {
                Column {
                    settings.playlists.keys.forEach { name ->
                        MenuItem(Icons.Rounded.QueueMusic, name) {
                            vm.addToPlaylist(name, song.id)
                            picking = false
                            onDismiss()
                        }
                    }
                    MenuItem(Icons.Rounded.Add, stringResource(R.string.new_playlist)) { creating = true }
                }
            },
            confirmButton = {
                TextButton(onClick = { picking = false }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    if (creating) {
        NewPlaylistDialog(onDismiss = { creating = false }) { name ->
            vm.createPlaylist(name)
            vm.addToPlaylist(name, song.id)
            creating = false
            picking = false
            onDismiss()
        }
    }
}

@Composable
private fun MenuItem(icon: ImageVector, text: String, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(text) },
        leadingContent = { Icon(icon, contentDescription = null) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.clickable(onClick = onClick),
    )
}
