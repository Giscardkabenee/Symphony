package com.symphony.music.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.symphony.music.R
import com.symphony.music.data.UpdateUi
import com.symphony.music.data.Updater
import java.util.Locale

/** Cleans a change line for reading: drops a leading "Area :" tag's spacing quirks and capitalises. */
private fun tidy(line: String): String = line.trim().replaceFirstChar { it.uppercase() }

/** Shown by itself when the app opens and a newer build is out: what is new, then install or later. */
@Composable
fun UpdateSheet(offer: Updater.Offer, progress: UpdateUi, onInstall: () -> Unit, onLater: () -> Unit) {
    val downloading = progress.status == UpdateUi.DOWNLOADING
    ModalBottomSheet(
        onDismissRequest = { if (!downloading) onLater() },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp).navigationBarsPadding().padding(bottom = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.selection),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.SystemUpdate, contentDescription = null, tint = MaterialTheme.colorScheme.surface) }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text(stringResource(R.string.upd_title), fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                    val mb = if (offer.release.size > 0) " · " + String.format(Locale.getDefault(), "%.1f Mo", offer.release.size / 1_048_576f) else ""
                    Text(stringResource(R.string.upd_build, offer.release.build) + mb, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(stringResource(R.string.upd_whats_new), fontWeight = FontWeight.Bold, fontSize = 16.sp)
            Spacer(Modifier.height(8.dp))
            Column(
                Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val lines = offer.changes.ifEmpty { listOf(stringResource(R.string.upd_no_details)) }
                lines.take(15).forEach { line ->
                    Row(verticalAlignment = Alignment.Top) {
                        Box(Modifier.padding(top = 8.dp).size(6.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurfaceVariant))
                        Spacer(Modifier.width(12.dp))
                        Text(tidy(line), style = MaterialTheme.typography.bodyMedium, lineHeight = 20.sp)
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            if (downloading) {
                LinearProgressIndicator(
                    progress = { progress.progress / 100f },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                )
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.update_downloading, progress.progress), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                if (progress.status == UpdateUi.ERROR) {
                    Text(stringResource(R.string.update_error), color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(8.dp))
                }
                Button(
                    onClick = onInstall,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.selection, contentColor = MaterialTheme.colorScheme.surface),
                ) { Text(stringResource(R.string.upd_install), fontWeight = FontWeight.Bold, fontSize = 16.sp) }
                TextButton(onClick = onLater, modifier = Modifier.fillMaxWidth()) {
                    Text(stringResource(R.string.upd_later), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
