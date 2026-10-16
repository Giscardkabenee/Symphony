package com.symphony.music.ui

import android.content.Intent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Album
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.automirrored.outlined.PlaylistAdd
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.symphony.music.R
import com.symphony.music.data.Song

/** Apple Music's accent red for the menu icons. */
private val MenuAccent = Color(0xFFFA2D48)

@Composable
private fun SheetRow(icon: ImageVector, label: String, tint: Color = MenuAccent, textColor: Color = Color.Unspecified, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(28.dp))
        Spacer(Modifier.width(24.dp))
        Text(label, fontSize = 20.sp, color = if (textColor == Color.Unspecified) MaterialTheme.colorScheme.onSurface else textColor, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/**
 * The song's options, Apple Music style: cover, title, artist in red and album on top, a full-width
 * line, then one row per action with a red outlined icon.
 */
@Composable
fun SongSheet(
    song: Song,
    favorite: Boolean,
    onFavorite: () -> Unit,
    onPlayNext: () -> Unit,
    onQueue: () -> Unit,
    onPlaylist: () -> Unit,
    onAlbum: () -> Unit,
    onArtist: () -> Unit,
    onEqualizer: () -> Unit = {},
    onSleep: () -> Unit = {},
    onDetails: () -> Unit = {},
    onDelete: (() -> Unit)? = null,
) {
    val context = LocalContext.current
    val shareTitle = stringResource(R.string.share_file)
    Column(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 8.dp).verticalScroll(rememberScrollState()),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp)) {
            Artwork(song.albumId, song.album, Modifier.size(88.dp), RoundedCornerShape(6.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(song.title, fontSize = 21.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(song.artist, fontSize = 19.sp, color = MenuAccent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(song.album, fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
        Spacer(Modifier.height(4.dp))
        SheetRow(Icons.AutoMirrored.Outlined.PlaylistPlay, stringResource(R.string.swipe_next), onClick = onPlayNext)
        SheetRow(Icons.AutoMirrored.Outlined.QueueMusic, stringResource(R.string.swipe_queue), onClick = onQueue)
        SheetRow(Icons.AutoMirrored.Outlined.PlaylistAdd, stringResource(R.string.add_to_playlist), onClick = onPlaylist)
        SheetRow(Icons.Outlined.Share, shareTitle) {
            try {
                val send = Intent(Intent.ACTION_SEND)
                    .setType("audio/*")
                    .putExtra(Intent.EXTRA_STREAM, song.uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                context.startActivity(Intent.createChooser(send, shareTitle).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: Exception) {
                // No app can receive the file.
            }
        }
        SheetRow(Icons.Outlined.Album, stringResource(R.string.go_to_album), onClick = onAlbum)
        SheetRow(Icons.Outlined.Person, stringResource(R.string.go_to_artist), onClick = onArtist)
        SheetRow(Icons.Outlined.Info, stringResource(R.string.details), onClick = onDetails)
        SheetRow(Icons.Outlined.GraphicEq, stringResource(R.string.equalizer), onClick = onEqualizer)
        SheetRow(Icons.Rounded.DarkMode, stringResource(R.string.sleep_timer), onClick = onSleep)
        SheetRow(
            if (favorite) Icons.Rounded.Star else Icons.Outlined.StarBorder,
            stringResource(if (favorite) R.string.remove_favorite else R.string.favorite),
            onClick = onFavorite,
        )
        if (onDelete != null) {
            SheetRow(Icons.Outlined.Delete, stringResource(R.string.delete_song), textColor = MenuAccent, onClick = onDelete)
        }
    }
}

/** Everything known about the file. */
@Composable
fun SongDetailsDialog(song: Song, onDismiss: () -> Unit) {
    val rows = buildList {
        add(stringResource(R.string.d_title) to song.title)
        add(stringResource(R.string.d_artist) to song.artist)
        add(stringResource(R.string.d_album) to song.album)
        if (song.track > 0) add(stringResource(R.string.d_track) to (song.track % 1000).toString())
        if (song.year > 0) add(stringResource(R.string.d_year) to song.year.toString())
        add(stringResource(R.string.d_duration) to formatTime(song.duration))
        val ext = song.path.substringAfterLast('.', "").uppercase()
        if (ext.isNotBlank()) add(stringResource(R.string.d_format) to ext)
        if (song.bitrate > 0) add(stringResource(R.string.d_bitrate) to "${song.bitrate / 1000} kbps")
        val size = runCatching { java.io.File(song.path).length() }.getOrDefault(0L)
        if (size > 0) add(stringResource(R.string.d_size) to String.format(java.util.Locale.getDefault(), "%.1f Mo", size / 1_048_576f))
        if (song.dateAdded > 0) add(stringResource(R.string.d_added) to java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date(song.dateAdded * 1000)))
        add(stringResource(R.string.d_path) to song.path)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.details), fontWeight = FontWeight.Bold) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { (label, value) ->
                    Column {
                        Text(label.uppercase(), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(value, fontSize = 15.sp)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.ok)) } },
    )
}
