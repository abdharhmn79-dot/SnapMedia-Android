package com.snapmedia.app.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.ui.graphics.vector.ImageVector
import com.snapmedia.app.R

sealed class Screen(val route: String) {
    data object Home : Screen("home")
    data object Browser : Screen("browser")
    data object Downloads : Screen("downloads")
    data object Library : Screen("library")
    data object Settings : Screen("settings")
    data object Vault : Screen("vault")
    data object Player : Screen("player/{downloadId}") {
        fun createRoute(downloadId: String): String = "player/$downloadId"
    }
}

data class BottomNavItem(
    val screen: Screen,
    @StringRes val labelRes: Int,
    val icon: ImageVector
)

val bottomNavItems = listOf(
    BottomNavItem(Screen.Home, R.string.nav_home, Icons.Default.Home),
    BottomNavItem(Screen.Browser, R.string.nav_browser, Icons.Default.Public),
    BottomNavItem(Screen.Downloads, R.string.nav_downloads, Icons.Default.Download),
    BottomNavItem(Screen.Library, R.string.nav_library, Icons.Default.VideoLibrary)
)
