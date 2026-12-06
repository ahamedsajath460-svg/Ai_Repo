@file:OptIn(ExperimentalMaterial3Api::class)

package com.floatplayer.app.ui

import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.floatplayer.app.data.PrefsStore

@Composable
fun SettingsScreen(prefs: PrefsStore, onThemeChange: (Int) -> Unit, openPermissions: () -> Unit) {
    val ctx = LocalContext.current
    var t by remember { mutableIntStateOf(0) }
    @Suppress("UNUSED_VARIABLE") val read = t
    fun refresh() { t++ }
    val vSize = prefs.floatSize
    val vRemWin = prefs.rememberWindow
    val vSnap = prefs.edgeSnap
    val vSpeed = prefs.defaultSpeed
    val vHide = prefs.autoHideSec
    val vRemPos = prefs.rememberPosition
    val vBg = prefs.backgroundPlayback
    val vPip = prefs.autoPip
    val vTheme = prefs.theme

    var dlg by remember { mutableStateOf("") }

    LazyColumn {
        item {
            Text(
                "Settings", Modifier.padding(start = 20.dp, top = 16.dp, bottom = 8.dp),
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold
            )
        }
        item { Header("Floating player") }
        item {
            ChoiceRow(Icons.Rounded.AspectRatio, "Default window size", listOf("Small", "Medium", "Large")[vSize.coerceIn(0, 2)]) { dlg = "size" }
        }
        item {
            SwitchRow(Icons.Rounded.Layers, "Remember window position and size", "Reopen the floating window where you left it", vRemWin) {
                prefs.rememberWindow = it; refresh()
            }
        }
        item {
            SwitchRow(Icons.Rounded.Layers, "Snap to screen edges", "The window glides to the nearest edge when released", vSnap) {
                prefs.edgeSnap = it; refresh()
            }
        }
        item {
            ChoiceRow(Icons.Rounded.RestartAlt, "Reset window position", "Move the floating window back to its default place") {
                prefs.resetWindow()
                Toast.makeText(ctx, "Floating window position reset", Toast.LENGTH_SHORT).show()
            }
        }
        item { Header("Playback") }
        item {
            ChoiceRow(Icons.Rounded.Speed, "Default playback speed", speedText(vSpeed)) { dlg = "speed" }
        }
        item {
            ChoiceRow(
                Icons.Rounded.Timer, "Auto-hide controls",
                if (vHide == 0) "Never" else "After $vHide seconds"
            ) { dlg = "hide" }
        }
        item {
            SwitchRow(Icons.Rounded.PlayArrow, "Remember playback position", "Resume videos where you stopped", vRemPos) {
                prefs.rememberPosition = it; refresh()
            }
        }
        item {
            SwitchRow(Icons.Rounded.VideoLibrary, "Background playback", "Keep audio playing when the player screen is left", vBg) {
                prefs.backgroundPlayback = it; refresh()
            }
        }
        item {
            SwitchRow(Icons.Rounded.PictureInPictureAlt, "Auto Picture-in-Picture", "Enter Picture-in-Picture when leaving a playing video", vPip) {
                prefs.autoPip = it; refresh()
            }
        }
        item { Header("Appearance") }
        item {
            ChoiceRow(Icons.Rounded.Palette, "Theme", if (vTheme == 1) "Charcoal" else "Pure black") { dlg = "theme" }
        }
        item { Header("Data and permissions") }
        item {
            ChoiceRow(Icons.Rounded.Lock, "Permissions", "Video access, display over other apps, notifications") { openPermissions() }
        }
        item {
            ChoiceRow(Icons.Rounded.Delete, "Clear playback history", "Removes recent videos and saved positions") { dlg = "clear" }
        }
        item {
            HorizontalDivider(Modifier.padding(vertical = 12.dp))
            Text(
                "Float Player 1.0.0\nVideos are played on your device only. Nothing is uploaded.",
                Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(24.dp))
        }
    }

    when (dlg) {
        "size" -> ChoiceDialog("Default window size", listOf("Small" to 0, "Medium" to 1, "Large" to 2), prefs.floatSize, { prefs.floatSize = it; prefs.resetWindow(); refresh() }) { dlg = "" }
        "speed" -> ChoiceDialog(
            "Default playback speed",
            listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f).map { speedText(it) to it },
            prefs.defaultSpeed, { prefs.defaultSpeed = it; refresh() }
        ) { dlg = "" }
        "hide" -> ChoiceDialog(
            "Auto-hide controls",
            listOf("After 3 seconds" to 3, "After 4 seconds" to 4, "After 6 seconds" to 6, "After 10 seconds" to 10, "Never" to 0),
            prefs.autoHideSec, { prefs.autoHideSec = it; refresh() }
        ) { dlg = "" }
        "theme" -> ChoiceDialog("Theme", listOf("Pure black" to 0, "Charcoal" to 1), prefs.theme, { onThemeChange(it); refresh() }) { dlg = "" }
        "clear" -> AlertDialog(
            onDismissRequest = { dlg = "" },
            title = { Text("Clear playback history?") },
            text = { Text("This removes recent videos and saved playback positions. Favorites are kept.") },
            confirmButton = {
                TextButton(onClick = {
                    prefs.clearHistory()
                    AppState.dataTick++
                    dlg = ""
                    Toast.makeText(ctx, "History cleared", Toast.LENGTH_SHORT).show()
                }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { dlg = "" }) { Text("Cancel") } }
        )
    }
}

private fun speedText(s: Float): String = (if (s % 1f == 0f) s.toInt().toString() else s.toString()) + "x"

@Composable
private fun Header(text: String) {
    Text(
        text, Modifier.padding(start = 20.dp, top = 20.dp, bottom = 4.dp),
        style = MaterialTheme.typography.labelLarge, color = Red, fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun ChoiceRow(icon: ImageVector, title: String, sub: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SwitchRow(icon: ImageVector, title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedTrackColor = Red, checkedThumbColor = Color.White)
        )
    }
}
