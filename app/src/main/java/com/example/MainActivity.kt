package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.PulseStreamViewModel
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.PlaylistPickerSheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.QueueScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.PulseStreamTheme
import kotlinx.serialization.Serializable

@Serializable object RouteHome

@Serializable object RouteQueue

@Serializable object RouteLibrary

@Serializable object RouteSettings

private data class NavDestinationItem(
  val label: String,
  val route: Any,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      val vm: PulseStreamViewModel = viewModel()
      val settings by vm.settings.collectAsStateWithLifecycle()

      PulseStreamTheme(themeMode = settings.themeMode) {
        PulseStreamApp(vm = vm)
      }
    }
  }
}

@Composable
fun PulseStreamApp(vm: PulseStreamViewModel) {
  val context = LocalContext.current
  val navController = rememberNavController()
  val snackbarHostState = remember { SnackbarHostState() }

  val homeState by vm.homeState.collectAsStateWithLifecycle()
  val playerState by vm.playerState.collectAsStateWithLifecycle()
  val mediaController by vm.mediaController.collectAsStateWithLifecycle()
  val settings by vm.settings.collectAsStateWithLifecycle()
  val favorites by vm.favorites.collectAsStateWithLifecycle()
  val favoriteUrls by vm.favoriteUrls.collectAsStateWithLifecycle()
  val history by vm.history.collectAsStateWithLifecycle()
  val playlists by vm.playlists.collectAsStateWithLifecycle()
  val isPlayerExpanded by vm.isPlayerExpanded.collectAsStateWithLifecycle()
  val isFullscreen by vm.isFullscreen.collectAsStateWithLifecycle()
  val playlistPickerVideo by vm.playlistPickerVideo.collectAsStateWithLifecycle()
  val connectionTestState by vm.connectionTestState.collectAsStateWithLifecycle()

  val notificationLauncher =
    rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { _ -> }

  LaunchedEffect(Unit) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
          PackageManager.PERMISSION_GRANTED
      if (!granted) {
        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
      }
    }
  }

  LaunchedEffect(Unit) {
    vm.snackbarEvents.collect { msg -> snackbarHostState.showSnackbar(msg) }
  }

  val navItems = remember {
    listOf(
      NavDestinationItem(
        label = "Discover",
        route = RouteHome,
        selectedIcon = Icons.Rounded.Explore,
        unselectedIcon = Icons.Outlined.Explore,
        testTag = "nav_home",
      ),
      NavDestinationItem(
        label = "Queue",
        route = RouteQueue,
        selectedIcon = Icons.AutoMirrored.Rounded.QueueMusic,
        unselectedIcon = Icons.AutoMirrored.Outlined.QueueMusic,
        testTag = "nav_queue",
      ),
      NavDestinationItem(
        label = "Library",
        route = RouteLibrary,
        selectedIcon = Icons.Rounded.VideoLibrary,
        unselectedIcon = Icons.Outlined.VideoLibrary,
        testTag = "nav_library",
      ),
      NavDestinationItem(
        label = "Settings",
        route = RouteSettings,
        selectedIcon = Icons.Rounded.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        testTag = "nav_settings",
      ),
    )
  }

  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = backStackEntry?.destination

  fun navigateToTab(route: Any) {
    vm.setPlayerExpanded(false)
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 640.dp

    Scaffold(
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      bottomBar = {
        if (!useRail && !isPlayerExpanded) {
          Column {
            if (playerState.activeVideo != null) {
              MiniPlayerBar(
                playerState = playerState,
                onExpand = { vm.setPlayerExpanded(true) },
                onTogglePlayPause = vm::togglePlayPause,
                onNext = vm::playNext,
                onClose = vm::clearQueue,
              )
            }
            NavigationBar(
              containerColor = MaterialTheme.colorScheme.surfaceContainer,
            ) {
              navItems.forEach { item ->
                val selected =
                  when (item.route) {
                    is RouteHome -> currentDestination?.hasRoute<RouteHome>() == true
                    is RouteQueue -> currentDestination?.hasRoute<RouteQueue>() == true
                    is RouteLibrary -> currentDestination?.hasRoute<RouteLibrary>() == true
                    is RouteSettings -> currentDestination?.hasRoute<RouteSettings>() == true
                    else -> false
                  }
                NavigationBarItem(
                  selected = selected,
                  onClick = { navigateToTab(item.route) },
                  icon = {
                    if (item.route is RouteQueue && playerState.queue.isNotEmpty()) {
                      BadgedBox(
                        badge = {
                          Badge { Text("${playerState.queue.size}") }
                        }
                      ) {
                        Icon(
                          imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                          contentDescription = item.label,
                        )
                      }
                    } else {
                      Icon(
                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                        contentDescription = item.label,
                      )
                    }
                  },
                  label = { Text(item.label) },
                  modifier = Modifier.testTag(item.testTag),
                )
              }
            }
          }
        }
      },
    ) { innerPadding ->
      Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
        if (useRail && !isPlayerExpanded) {
          NavigationRail(
            modifier = Modifier.fillMaxHeight(),
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
          ) {
            navItems.forEach { item ->
              val selected =
                when (item.route) {
                  is RouteHome -> currentDestination?.hasRoute<RouteHome>() == true
                  is RouteQueue -> currentDestination?.hasRoute<RouteQueue>() == true
                  is RouteLibrary -> currentDestination?.hasRoute<RouteLibrary>() == true
                  is RouteSettings -> currentDestination?.hasRoute<RouteSettings>() == true
                  else -> false
                }
              NavigationRailItem(
                selected = selected,
                onClick = { navigateToTab(item.route) },
                icon = {
                  Icon(
                    imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                    contentDescription = item.label,
                  )
                },
                label = { Text(item.label) },
                modifier = Modifier.testTag(item.testTag),
              )
            }
          }
        }

        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
          Box(modifier = Modifier.weight(1f)) {
            NavHost(
              navController = navController,
              startDestination = RouteHome,
              modifier = Modifier.fillMaxSize(),
            ) {
              composable<RouteHome> {
                HomeScreen(
                  homeState = homeState,
                  backendUrl = settings.backendUrl,
                  favoriteUrls = favoriteUrls,
                  onSearchQueryChange = vm::onSearchQueryChange,
                  onSubmitSearch = vm::submitSearch,
                  onClearSearch = vm::clearSearch,
                  onRefresh = {
                    if (homeState.activeSearchTerm != null) vm.submitSearch() else vm.loadTrending()
                  },
                  onOpenSettings = { navigateToTab(RouteSettings) },
                  onVideoClick = { vm.playVideo(it, expandPlayer = true) },
                  onPlayNext = vm::playNextInQueue,
                  onAddToQueue = vm::addToQueue,
                  onToggleFavorite = vm::toggleFavorite,
                  onAddToPlaylist = vm::openPlaylistPicker,
                )
              }
              composable<RouteQueue> {
                QueueScreen(
                  playerState = playerState,
                  onPlayIndex = { idx ->
                    vm.playQueueIndex(idx)
                    vm.setPlayerExpanded(true)
                  },
                  onRemoveIndex = vm::removeFromQueue,
                  onClearQueue = vm::clearQueue,
                  onToggleAutoplay = vm::toggleAutoplay,
                  onPlayPrevious = vm::playPrevious,
                  onPlayNext = vm::playNext,
                )
              }
              composable<RouteLibrary> {
                LibraryScreen(
                  playlists = playlists,
                  favorites = favorites,
                  history = history,
                  observePlaylistTracks = vm::observePlaylistTracks,
                  onPlayVideo = { vm.playVideo(it, expandPlayer = true) },
                  onPlayAll = { list, idx -> vm.playAll(list, idx, expandPlayer = true) },
                  onCreatePlaylist = { name -> vm.createPlaylist(name) },
                  onDeletePlaylist = vm::deletePlaylist,
                  onRemoveFromPlaylist = vm::removeFromPlaylist,
                  onToggleFavorite = vm::toggleFavorite,
                  onRemoveHistoryItem = vm::removeHistoryItem,
                  onClearHistory = vm::clearHistory,
                )
              }
              composable<RouteSettings> {
                SettingsScreen(
                  settings = settings,
                  connectionTestState = connectionTestState,
                  onSaveBackendUrl = vm::saveBackendUrl,
                  onTestConnection = vm::testBackendConnection,
                  onThemeModeChange = vm::setThemeMode,
                  onPreferredQualityChange = vm::setPreferredQuality,
                  onAutoplayChange = vm::setAutoplayEnabled,
                  onClearHistory = vm::clearHistory,
                )
              }
            }
          }

          if (useRail && !isPlayerExpanded && playerState.activeVideo != null) {
            MiniPlayerBar(
              playerState = playerState,
              onExpand = { vm.setPlayerExpanded(true) },
              onTogglePlayPause = vm::togglePlayPause,
              onNext = vm::playNext,
              onClose = vm::clearQueue,
            )
          }
        }
      }
    }

    // Expandable Full Player Overlay
    AnimatedVisibility(
      visible = isPlayerExpanded && playerState.activeVideo != null,
      enter = slideInVertically { it },
      exit = slideOutVertically { it },
      modifier = Modifier.fillMaxSize(),
    ) {
      val activeUrl = playerState.activeVideo?.url.orEmpty()
      PlayerScreen(
        playerState = playerState,
        mediaController = mediaController,
        isFullscreen = isFullscreen,
        isFavorite = activeUrl in favoriteUrls,
        onCollapse = { vm.setPlayerExpanded(false) },
        onToggleFullscreen = vm::setFullscreen,
        onTogglePlayPause = vm::togglePlayPause,
        onSeekTo = vm::seekTo,
        onSeekBy = vm::seekBy,
        onNext = vm::playNext,
        onPrevious = vm::playPrevious,
        onToggleAudioOnly = vm::toggleAudioOnly,
        onSelectQuality = vm::selectQuality,
        onSelectSpeed = vm::setPlaybackSpeed,
        onSelectSleepTimer = vm::setSleepTimer,
        onToggleAutoplay = vm::toggleAutoplay,
        onToggleFavorite = vm::toggleFavorite,
        onAddToPlaylist = vm::openPlaylistPicker,
        onOpenQueue = {
          vm.setPlayerExpanded(false)
          navigateToTab(RouteQueue)
        },
        onRetry = vm::retryStream,
      )
    }

    // Playlist Picker Modal Sheet
    playlistPickerVideo?.let { video ->
      PlaylistPickerSheet(
        video = video,
        playlists = playlists,
        onDismiss = vm::dismissPlaylistPicker,
        onSelectPlaylist = { playlist ->
          vm.addVideoToPlaylist(playlist.id, playlist.name, video)
        },
        onCreatePlaylist = { name -> vm.createPlaylist(name, alsoAddVideo = video) },
      )
    }
  }
}
