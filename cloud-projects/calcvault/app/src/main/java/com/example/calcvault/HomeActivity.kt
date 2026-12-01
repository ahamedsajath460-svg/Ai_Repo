package com.example.calcvault

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Simple launcher: hidden apps-a thavira ellam kaattum. */
class HomeActivity : ComponentActivity() {
    private var apps by mutableStateOf(emptyList<AppInfo>())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                BackHandler { }
                Surface(Modifier.fillMaxSize()) {
                    LazyVerticalGrid(GridCells.Fixed(4), Modifier.padding(8.dp)) {
                        items(apps, key = { it.pkg }) { app ->
                            Column(
                                Modifier.clickable { openApp(this@HomeActivity, app.pkg) }
                                    .padding(8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                AppIcon(app)
                                Text(app.name, fontSize = 12.sp, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val hidden = Store(this).hidden()
        apps = loadApps(this).filter { it.pkg !in hidden }
    }
}
