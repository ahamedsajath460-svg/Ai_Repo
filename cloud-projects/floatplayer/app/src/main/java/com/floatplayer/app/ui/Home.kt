@file:OptIn(ExperimentalMaterial3Api::class)

package com.floatplayer.app.ui

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.floatplayer.app.Launch
import com.floatplayer.app.data.PrefsStore
import com.floatplayer.app.data.SavedVideo

@Composable
fun HomeScreen(
    vm: LibraryViewModel,
    prefs: PrefsStore,
    openLibrary: (Int) -> Unit,
    openPermissions: () -> Unit
) {
    val ctx = LocalContext.current
    val tick = AppState.resumeTick
    val dataTick = AppState.dataTick
    val overlayOk = remember(tick) { Launch.hasOverlay(ctx) }
    val history = remember(dataTick, tick) { prefs.history() }
    val favs = remember(dataTick) { prefs.favorites().map { it.uri }.toSet() }
    var urlDialog by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { u: Uri? ->
        if (u != null) {
            try {
                ctx.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (e: Exception) {
            }
            Launch.play(ctx, u.toString(), Launch.displayName(ctx, u))
        }
    }

    LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 24.dp)) {
        item {
            Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                Text("Float Player", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("Play videos above any app", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (!overlayOk) {
            item {
                Card(
                    onClick = openPermissions,
                    modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Layers, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Enable floating playback", fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                            Text(
                                "Allow display over other apps to use the floating window.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Icon(Icons.Rounded.ChevronRight, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
        item {
            Row(Modifier.padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ActionCard(Icons.Rounded.FolderOpen, "Open file", "Pick a video", Modifier.weight(1f)) {
                    picker.launch(arrayOf("video/*"))
                }
                ActionCard(Icons.Rounded.Link, "Network URL", "Stream a link", Modifier.weight(1f)) {
                    urlDialog = true
                }
            }
            Spacer(Modifier.height(12.dp))
            Card(
                onClick = { openLibrary(0) },
                modifier = Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                shape = RoundedCornerShape(20.dp)
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.VideoLibrary, null, tint = Red)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Video library", fontWeight = FontWeight.SemiBold)
                        val n = vm.videos.size
                        val f = vm.videos.map { it.folder }.distinct().size
                        Text(
                            if (hasMediaPermission(ctx)) (if (vm.loaded) "$n videos in $f folders" else "Browse all videos on this device")
                            else "Grant access to browse your videos",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(Icons.Rounded.ChevronRight, null)
                }
            }
        }
        if (history.isNotEmpty()) {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Continue watching", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { openLibrary(2) }) { Text("See all") }
                }
            }
            items(history.take(4), key = { it.uri }) { v ->
                SavedRow(v, v.uri in favs, prefs)
            }
        }
    }

    if (urlDialog) {
        var url by remember { mutableStateOf("") }
        fun valid(u: String) = u.startsWith("http://") || u.startsWith("https://") || u.startsWith("rtsp://")
        AlertDialog(
            onDismissRequest = { urlDialog = false },
            title = { Text("Play from URL") },
            text = {
                OutlinedTextField(
                    value = url, onValueChange = { url = it }, singleLine = true,
                    placeholder = { Text("https://example.com/video.mp4") }
                )
            },
            confirmButton = {
                Row {
                    TextButton(onClick = {
                        val u = url.trim()
                        if (!valid(u)) Toast.makeText(ctx, "Enter a valid http, https or rtsp link", Toast.LENGTH_SHORT).show()
                        else {
                            urlDialog = false
                            Launch.floatAndHide(ctx, u, Launch.displayName(ctx, Uri.parse(u)))
                        }
                    }) { Text("Floating") }
                    TextButton(onClick = {
                        val u = url.trim()
                        if (!valid(u)) Toast.makeText(ctx, "Enter a valid http, https or rtsp link", Toast.LENGTH_SHORT).show()
                        else {
                            urlDialog = false
                            Launch.play(ctx, u, Launch.displayName(ctx, Uri.parse(u)))
                        }
                    }) { Text("Play") }
                }
            },
            dismissButton = { TextButton(onClick = { urlDialog = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun ActionCard(icon: ImageVector, title: String, sub: String, modifier: Modifier, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(Red.copy(alpha = 0.18f)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Red)
            }
            Spacer(Modifier.height(12.dp))
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Row for history / favorites entries. */
@Composable
fun SavedRow(v: SavedVideo, favorite: Boolean, prefs: PrefsStore, subtitleOverride: String? = null) {
    val ctx = LocalContext.current
    val sub = subtitleOverride ?: android.text.format.DateUtils.getRelativeTimeSpanString(v.time).toString()
    VideoRow(
        title = v.title.ifBlank { "Video" },
        uri = v.uri,
        durationMs = v.durationMs,
        subtitle = sub,
        favorite = favorite,
        onClick = { Launch.play(ctx, v.uri, v.title) },
        onFloat = { Launch.floatAndHide(ctx, v.uri, v.title) },
        onFavorite = {
            prefs.toggleFavorite(v)
            AppState.dataTick++
        }
    )
}
