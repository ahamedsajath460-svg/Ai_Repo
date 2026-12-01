package com.example.calcvault

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class VaultActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        val store = Store(this)
        val apps = loadApps(this).filter { it.pkg != packageName }

        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                var hidden by remember { mutableStateOf(store.hidden()) }
                Surface(Modifier.fillMaxSize()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("Secret Vault", style = MaterialTheme.typography.headlineMedium)
                        Text("Switch ON = hide. App name tap panna open aagum.")
                        Button(
                            onClick = { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) },
                            modifier = Modifier.padding(vertical = 8.dp)
                        ) { Text("Default Home app set pannunga") }
                        LazyColumn {
                            items(apps.sortedByDescending { it.pkg in hidden }, key = { it.pkg }) { app ->
                                Row(
                                    Modifier.fillMaxWidth()
                                        .clickable { openApp(this@VaultActivity, app.pkg) }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AppIcon(app)
                                    Text(app.name, Modifier.weight(1f).padding(horizontal = 12.dp))
                                    Switch(
                                        checked = app.pkg in hidden,
                                        onCheckedChange = {
                                            store.setHidden(app.pkg, it)
                                            hidden = store.hidden()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Vault-a vittu veliya pona udane lock
    override fun onStop() {
        super.onStop()
        finish()
    }
}
