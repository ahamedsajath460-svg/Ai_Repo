@file:OptIn(ExperimentalMaterial3Api::class)

package com.floatplayer.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import com.floatplayer.app.data.PrefsStore

@Composable
fun AppRoot() {
    val ctx = LocalContext.current
    val prefs = remember { PrefsStore(ctx) }
    val vm: LibraryViewModel = viewModel()
    var theme by remember { mutableIntStateOf(prefs.theme) }
    var route by rememberSaveable { mutableStateOf("splash") }
    var permReturn by rememberSaveable { mutableStateOf("home") }

    FPTheme(charcoal = theme == 1) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            when (route) {
                "splash" -> SplashScreen { route = if (prefs.onboarded) "home" else "onboarding" }
                "onboarding" -> OnboardingScreen {
                    prefs.onboarded = true
                    permReturn = "home"
                    route = "permissions"
                }
                "permissions" -> {
                    BackHandler { route = permReturn }
                    PermissionScreen(onDone = { route = permReturn })
                }
                else -> MainShell(
                    route = route,
                    onRoute = { route = it },
                    vm = vm,
                    prefs = prefs,
                    onThemeChange = { theme = it; prefs.theme = it },
                    openPermissions = { permReturn = route; route = "permissions" }
                )
            }
        }
    }
}

private data class NavItem(val route: String, val label: String, val icon: ImageVector)

@Composable
private fun MainShell(
    route: String,
    onRoute: (String) -> Unit,
    vm: LibraryViewModel,
    prefs: PrefsStore,
    onThemeChange: (Int) -> Unit,
    openPermissions: () -> Unit
) {
    val items = listOf(
        NavItem("home", "Home", Icons.Rounded.Home),
        NavItem("library", "Library", Icons.Rounded.VideoLibrary),
        NavItem("favorites", "Favorites", Icons.Rounded.Favorite),
        NavItem("settings", "Settings", Icons.Rounded.Settings)
    )
    BackHandler(enabled = route != "home") { onRoute("home") }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                items.forEach { item ->
                    NavigationBarItem(
                        selected = route == item.route,
                        onClick = {
                            if (item.route == "library") AppState.libraryTab = 0
                            onRoute(item.route)
                        },
                        icon = { Icon(item.icon, item.label) },
                        label = { Text(item.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = androidx.compose.ui.graphics.Color.White,
                            indicatorColor = Red,
                            selectedTextColor = Red
                        )
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (route) {
                "library" -> LibraryScreen(vm, prefs, openPermissions)
                "favorites" -> FavoritesScreen(prefs)
                "settings" -> SettingsScreen(prefs, onThemeChange, openPermissions)
                else -> HomeScreen(
                    vm, prefs,
                    openLibrary = { tab -> AppState.libraryTab = tab; onRoute("library") },
                    openPermissions = openPermissions
                )
            }
        }
    }
}
