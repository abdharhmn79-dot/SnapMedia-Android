package com.snapmedia.app.ui.navigation

import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.snapmedia.app.core.model.AppSettings
import com.snapmedia.app.core.model.MediaType
import com.snapmedia.app.data.local.DownloadEntity
import com.snapmedia.app.di.AppContainer
import com.snapmedia.app.ui.browser.BrowserScreen
import com.snapmedia.app.ui.browser.BrowserViewModel
import com.snapmedia.app.ui.components.MiniAudioPlayerBar
import com.snapmedia.app.ui.downloads.DownloadsScreen
import com.snapmedia.app.ui.downloads.DownloadsViewModel
import com.snapmedia.app.ui.home.HomeScreen
import com.snapmedia.app.ui.home.HomeViewModel
import com.snapmedia.app.ui.library.LibraryScreen
import com.snapmedia.app.ui.library.LibraryViewModel
import com.snapmedia.app.ui.player.PlayerScreen
import com.snapmedia.app.ui.settings.SettingsScreen
import com.snapmedia.app.ui.settings.SettingsViewModel
import com.snapmedia.app.ui.vault.VaultScreen
import com.snapmedia.app.ui.vault.VaultViewModel

@Composable
fun SnapMediaNavHost(
    appContainer: AppContainer,
    settings: AppSettings,
    pendingSharedUrl: String?,
    onConsumeSharedUrl: () -> Unit,
    onSetVideoActive: (Boolean) -> Unit,
    onRequestPip: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val miniPlayerState by appContainer.playbackController.miniState.collectAsStateWithLifecycle()
    var browserInitialUrl by remember { mutableStateOf<String?>(null) }

    val showBottomBar = currentRoute in bottomNavItems.map { it.screen.route }

    fun navigateToTab(screen: Screen) {
        navController.navigate(screen.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun playMedia(item: DownloadEntity) {
        if (item.mediaTypeEnum == MediaType.AUDIO) {
            appContainer.playbackController.playAudioInBackground(item)
        } else {
            appContainer.playbackController.stopAndDismiss()
            navController.navigate(Screen.Player.createRoute(item.id))
        }
    }

    // Bring user to Home whenever a URL is shared into the app
    LaunchedEffect(pendingSharedUrl) {
        if (!pendingSharedUrl.isNullOrBlank() && currentRoute != Screen.Home.route) {
            navigateToTab(Screen.Home)
        }
    }

    var browserFullPage by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }

    Scaffold(
        bottomBar = {
            if (showBottomBar && !browserFullPage) {
                Column {
                    MiniAudioPlayerBar(
                        state = miniPlayerState,
                        onTogglePlay = { appContainer.playbackController.togglePlayPause() },
                        onDismiss = { appContainer.playbackController.stopAndDismiss() },
                        onOpenFullPlayer = { id -> navController.navigate(Screen.Player.createRoute(id)) }
                    )
                    NavigationBar {
                        bottomNavItems.forEach { item ->
                            NavigationBarItem(
                                selected = currentRoute == item.screen.route,
                                onClick = { navigateToTab(item.screen) },
                                icon = { Icon(item.icon, contentDescription = stringResource(item.labelRes)) },
                                label = { Text(stringResource(item.labelRes)) }
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Home.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            composable(Screen.Home.route) {
                val vm: HomeViewModel = viewModel(
                    factory = HomeViewModel.Factory(
                        appContainer.mediaRepository,
                        appContainer.downloadRepository,
                        appContainer.libraryRepository,
                        appContainer.settingsDataStore
                    )
                )
                HomeScreen(
                    viewModel = vm,
                    settings = settings,
                    pendingSharedUrl = pendingSharedUrl,
                    onConsumeSharedUrl = onConsumeSharedUrl,
                    onOpenPlatformInBrowser = { url ->
                        browserInitialUrl = url
                        navigateToTab(Screen.Browser)
                    },
                    onOpenSettings = { navController.navigate(Screen.Settings.route) },
                    onGoToDownloads = { navigateToTab(Screen.Downloads) }
                )
            }

            composable(Screen.Browser.route) {
                val vm: BrowserViewModel = viewModel(
                    factory = BrowserViewModel.Factory(
                        appContainer.mediaRepository,
                        appContainer.downloadRepository,
                        appContainer.libraryRepository
                    )
                )
                BrowserScreen(
                    onFullPageChange = { browserFullPage = it },
                    viewModel = vm,
                    settings = settings,
                    initialUrl = browserInitialUrl,
                    onConsumeInitialUrl = { browserInitialUrl = null },
                    onGoToDownloads = { navigateToTab(Screen.Downloads) }
                )
            }

            composable(Screen.Downloads.route) {
                val vm: DownloadsViewModel = viewModel(
                    factory = DownloadsViewModel.Factory(
                        appContainer.downloadRepository,
                        appContainer.libraryRepository
                    )
                )
                DownloadsScreen(
                    viewModel = vm,
                    onPlayMedia = { item -> playMedia(item) }
                )
            }

            composable(Screen.Library.route) {
                val vm: LibraryViewModel = viewModel(
                    factory = LibraryViewModel.Factory(
                        appContainer.downloadRepository,
                        appContainer.libraryRepository
                    )
                )
                LibraryScreen(
                    viewModel = vm,
                    onPlayMedia = { item -> playMedia(item) },
                    onOpenVault = { navController.navigate(Screen.Vault.route) }
                )
            }

            composable(Screen.Vault.route) {
                val vm: VaultViewModel = viewModel(
                    factory = VaultViewModel.Factory(
                        appContainer.downloadRepository,
                        appContainer.settingsDataStore
                    )
                )
                VaultScreen(
                    viewModel = vm,
                    onBack = { navController.popBackStack() },
                    onPlayMedia = { item ->
                        navController.navigate(Screen.Player.createRoute(item.id))
                    }
                )
            }

            composable(Screen.Settings.route) {
                val context = LocalContext.current
                val vm: SettingsViewModel = viewModel(
                    factory = SettingsViewModel.Factory(
                        context,
                        appContainer.settingsDataStore,
                        appContainer.mediaRepository
                    )
                )
                SettingsScreen(
                    viewModel = vm,
                    settings = settings,
                    onBack = { navController.popBackStack() }
                )
            }

            composable(
                route = Screen.Player.route,
                arguments = listOf(navArgument("downloadId") { type = NavType.StringType })
            ) { entry ->
                val downloadId = entry.arguments?.getString("downloadId").orEmpty()
                val item by appContainer.downloadRepository
                    .observeById(downloadId)
                    .collectAsStateWithLifecycle(initialValue = null)

                item?.let { media ->
                    PlayerScreen(
                        item = media,
                        onBack = { navController.popBackStack() },
                        onSetVideoActive = onSetVideoActive,
                        onRequestPip = onRequestPip
                    )
                }
            }
        }
    }
}
