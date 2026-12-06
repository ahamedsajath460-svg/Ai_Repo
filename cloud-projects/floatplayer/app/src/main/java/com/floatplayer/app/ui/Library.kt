@file:OptIn(ExperimentalMaterial3Api::class)

package com.floatplayer.app.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.floatplayer.app.Launch
import com.floatplayer.app.data.PrefsStore
import com.floatplayer.app.data.VideoItem
import com.floatplayer.app.data.toSaved

private val sortLabels = listOf("Name", "Date added", "Duration")

@Composable
fun LibraryScreen(vm: LibraryViewModel, prefs: PrefsStore, openPermissions: () -> Unit) {
    val ctx = LocalContext.current
    val tick = AppState.resumeTick
    val dataTick = AppState.dataTick
    val hasPerm = remember(tick) { hasMediaPermission(ctx) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { AppState.resumeTick++ }

    LaunchedEffect(tick, hasPerm) { if (hasPerm) vm.refresh() }

    var tab by remember { mutableIntStateOf(AppState.libraryTab) }
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var sortIdx by remember { mutableIntStateOf(1) }
    var asc by remember { mutableStateOf(false) }
    var sortMenu by remember { mutableStateOf(false) }
    var folder by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<VideoItem?>(null) }

    BackHandler(enabled = folder != null) { folder = null }

    val favs = remember(dataTick) { prefs.favorites().map { it.uri }.toSet() }
    val filtered = remember(vm.videos, query, sortIdx, asc, folder) {
        var l = vm.videos
        val f = folder
        if (f != null) l = l.filter { it.folder == f }
        if (query.isNotBlank()) l = l.filter { it.title.contains(query, true) || it.folder.contains(query, true) }
        val cmp: Comparator<VideoItem> = when (sortIdx) {
            0 -> compareBy<VideoItem> { it.title.lowercase() }
            1 -> compareBy<VideoItem> { it.dateAdded }
            else -> compareBy<VideoItem> { it.durationMs }
        }
        l.sortedWith(if (asc) cmp else cmp.reversed())
    }
    val folders = remember(vm.videos, query) {
        vm.videos
            .filter { query.isBlank() || it.folder.contains(query, true) }
            .groupBy { it.folder }.toList().sortedBy { it.first.lowercase() }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 4.dp, top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (searching) {
                OutlinedTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    placeholder = { Text("Search videos") }, modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { searching = false; query = "" }) { Icon(Icons.Rounded.Close, "Close search") }
            } else {
                Text("Library", Modifier.weight(1f), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                IconButton(onClick = { searching = true }) { Icon(Icons.Rounded.Search, "Search") }
                Column {
                    IconButton(onClick = { sortMenu = true }) { Icon(Icons.Rounded.Sort, "Sort") }
                    DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                        sortLabels.forEachIndexed { i, label ->
                            DropdownMenuItem(
                                text = { Text(label + if (i == sortIdx) "  (selected)" else "") },
                                onClick = { sortIdx = i; sortMenu = false }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(if (asc) "Ascending" else "Descending") },
                            leadingIcon = { Icon(if (asc) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward, null) },
                            onClick = { asc = !asc; sortMenu = false }
                        )
                    }
                }
                IconButton(onClick = { vm.refresh() }) { Icon(Icons.Rounded.Refresh, "Refresh") }
            }
        }
        TabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.background, contentColor = Red) {
            listOf("All videos", "Folders", "Recent").forEachIndexed { i, t ->
                Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) })
            }
        }

        if (tab == 2) {
            RecentContent(prefs)
        } else if (!hasPerm) {
            EmptyState(
                Icons.Rounded.VideoLibrary, "Allow video access",
                "Grant access so Float Player can show the videos on your phone and SD card."
            ) {
                Button(onClick = { permLauncher.launch(mediaPermissionName()) }) { Text("Allow access") }
            }
        } else if (vm.loading && !vm.loaded) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                CircularProgressIndicator(color = Red)
            }
        } else if (tab == 1 && folder == null) {
            if (folders.isEmpty()) {
                EmptyState(Icons.Rounded.Folder, "No folders", "No videos were found on this device.")
            } else {
                LazyColumn {
                    items(folders, key = { it.first }) { (name, list) ->
                        Row(
                            Modifier.fillMaxWidth().clickable { folder = name; tab = 0 }.padding(horizontal = 20.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Folder, null, tint = Red)
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f)) {
                                Text(name, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${list.size} videos", style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        } else {
            val f = folder
            if (f != null) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Folder, null, tint = Red)
                    Spacer(Modifier.width(8.dp))
                    Text(f, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                    TextButton(onClick = { folder = null }) { Text("Show all") }
                }
            }
            if (filtered.isEmpty()) {
                EmptyState(
                    Icons.Rounded.VideoLibrary,
                    if (query.isBlank()) "No videos found" else "No results",
                    if (query.isBlank()) "Videos stored on your phone and SD card will appear here." else "Try a different search."
                )
            } else {
                LazyColumn {
                    items(filtered, key = { it.uri }) { v ->
                        val fav = v.uri in favs
                        VideoRow(
                            title = v.title, uri = v.uri, durationMs = v.durationMs,
                            subtitle = videoSubtitle(v), favorite = fav,
                            onClick = { Launch.play(ctx, v.uri, v.title) },
                            onFloat = { Launch.floatAndHide(ctx, v.uri, v.title) },
                            onFavorite = { prefs.toggleFavorite(v.toSaved()); AppState.dataTick++ },
                            onInfo = { info = v }
                        )
                    }
                }
            }
        }
    }
    info?.let { VideoInfoDialog(it) { info = null } }
}

@Composable
fun RecentContent(prefs: PrefsStore) {
    val dataTick = AppState.dataTick
    val history = remember(dataTick) { prefs.history() }
    val favs = remember(dataTick) { prefs.favorites().map { it.uri }.toSet() }
    var confirm by remember { mutableStateOf(false) }
    if (history.isEmpty()) {
        EmptyState(Icons.Rounded.History, "No recent videos", "Videos you play will show up here.")
    } else {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { confirm = true }) {
                    Icon(Icons.Rounded.DeleteSweep, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Clear history")
                }
            }
            LazyColumn {
                items(history, key = { it.uri }) { v -> SavedRow(v, v.uri in favs, prefs) }
            }
        }
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text("Clear playback history?") },
            text = { Text("This also clears saved playback positions. Favorites are kept.") },
            confirmButton = {
                TextButton(onClick = { prefs.clearHistory(); AppState.dataTick++; confirm = false }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun FavoritesScreen(prefs: PrefsStore) {
    val dataTick = AppState.dataTick
    val favs = remember(dataTick) { prefs.favorites() }
    Column(Modifier.fillMaxSize()) {
        Text(
            "Favorites", Modifier.padding(start = 20.dp, top = 16.dp, bottom = 8.dp),
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold
        )
        if (favs.isEmpty()) {
            EmptyState(Icons.Rounded.Favorite, "No favorites yet", "Use the menu on any video and choose Add to favorites.")
        } else {
            LazyColumn {
                items(favs, key = { it.uri }) { v ->
                    SavedRow(v, true, prefs, subtitleOverride = if (v.durationMs > 0) formatDuration(v.durationMs) else "Network or shared video")
                }
            }
        }
    }
}
