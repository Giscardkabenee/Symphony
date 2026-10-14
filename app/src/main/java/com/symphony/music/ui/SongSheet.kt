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

@Composable
private fun SheetRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 4.dp, vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(22.dp))
        Text(label, fontSize = 18.sp, modifier = Modifier.weight(1f))
    }
}

/**
 * The song's options, as a plain list in the MusicBeat style: cover, title and favourite on top,
 * then one line per action with its icon.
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
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 14.dp)) {
            Artwork(song.albumId, song.album, Modifier.size(64.dp), RoundedCornerShape(10.dp))
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(song.title, fontSize = 19.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    text = song.artist + " · " + song.album,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // The heart pops when it changes.
            val pop by animateFloatAsState(if (favorite) 1.15f else 1f, spring(dampingRatio = 0.35f), label = "heart")
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .clickable(onClickLabel = stringResource(if (favorite) R.string.remove_favorite else R.string.add_favorite), onClick = onFavorite),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = null,
                    tint = if (favorite) Color(0xFFE11D48) else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(26.dp).graphicsLayer { scaleX = pop; scaleY = pop },
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Spacer(Modifier.height(6.dp))
        SheetRow(Icons.AutoMirrored.Rounded.PlaylistPlay, stringResource(R.string.swipe_next), onPlayNext)
        SheetRow(Icons.AutoMirrored.Rounded.QueueMusic, stringResource(R.string.swipe_queue), onQueue)
        SheetRow(Icons.Rounded.Album, stringResource(R.string.go_to_album), onAlbum)
        SheetRow(Icons.Rounded.Person, stringResource(R.string.go_to_artist), onArtist)
        SheetRow(Icons.AutoMirrored.Rounded.PlaylistAdd, stringResource(R.string.add_to_playlist), onPlaylist)
        SheetRow(Icons.Rounded.GraphicEq, stringResource(R.string.equalizer), onEqualizer)
        SheetRow(Icons.Rounded.DarkMode, stringResource(R.string.sleep_timer), onSleep)
        SheetRow(Icons.Rounded.Info, stringResource(R.string.details), onDetails)
        SheetRow(Icons.Rounded.Share, shareTitle) {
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
        if (onDelete != null) {
            val red = Color(0xFFE5484D)
            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onDelete).padding(horizontal = 4.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Delete, contentDescription = null, tint = red, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(22.dp))
                Text(stringResource(R.string.delete_song), fontSize = 18.sp, color = red, modifier = Modifier.weight(1f))
            }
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
