package com.pulseaudio.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.pulseaudio.app.AppContainer
import com.pulseaudio.app.R
import com.pulseaudio.app.domain.model.SmartPlaylist
import com.pulseaudio.app.domain.model.Track
import com.pulseaudio.app.domain.repository.AppSettings
import com.pulseaudio.app.ui.components.ConfirmDialog
import com.pulseaudio.app.ui.components.DeviceAudioSheet
import com.pulseaudio.app.ui.components.LocalCreatePlaylist
import com.pulseaudio.app.ui.components.LocalDynamicAccentEnabled
import com.pulseaudio.app.ui.components.LocalSnackbar
import com.pulseaudio.app.ui.components.LocalTrackActions
import com.pulseaudio.app.ui.components.MiniPlayer
import com.pulseaudio.app.ui.components.PlaylistPickerSheet
import com.pulseaudio.app.ui.components.TextInputDialog
import com.pulseaudio.app.ui.components.TrackActions
import com.pulseaudio.app.ui.components.TrackMenuSheet
import com.pulseaudio.app.ui.navigation.PulseBottomBar
import com.pulseaudio.app.ui.screens.home.HomeScreen
import com.pulseaudio.app.ui.screens.home.HomeViewModel
import com.pulseaudio.app.ui.screens.library.LibraryScreen
import com.pulseaudio.app.ui.screens.library.LibraryTab
import com.pulseaudio.app.ui.screens.library.LibraryViewModel
import com.pulseaudio.app.ui.screens.player.PlayerScreen
import com.pulseaudio.app.ui.screens.player.PlayerViewModel
import com.pulseaudio.app.ui.screens.playlist.PlaylistDetailScreen
import com.pulseaudio.app.ui.screens.playlist.PlaylistDetailViewModel
import com.pulseaudio.app.ui.screens.search.SearchScreen
import com.pulseaudio.app.ui.screens.search.SearchViewModel
import com.pulseaudio.app.ui.screens.settings.SettingsScreen
import com.pulseaudio.app.ui.screens.settings.SettingsViewModel
import com.pulseaudio.app.ui.screens.shared.GroupScreen
import com.pulseaudio.app.ui.screens.shared.GroupType
import com.pulseaudio.app.ui.screens.shared.GroupViewModel
import com.pulseaudio.app.ui.screens.shared.ImportDialogs
import com.pulseaudio.app.ui.screens.shared.ImportViewModel
import com.pulseaudio.app.ui.screens.shared.SmartBucketScreen
import com.pulseaudio.app.ui.screens.shared.SmartBucketViewModel
import com.pulseaudio.app.ui.theme.PulseBlack
import com.pulseaudio.app.ui.theme.PulseTheme
import com.pulseaudio.app.ui.theme.rememberArtworkColors
import kotlinx.coroutines.launch

private const val ROUTE_HOME = "home"
private const val ROUTE_LIBRARY = "library?tab={tab}"
private const val ROUTE_SEARCH = "search"
private const val ROUTE_PLAYER = "player"
private const val ROUTE_SETTINGS = "settings"
private const val ROUTE_PLAYLIST = "playlist/{playlistId}"
private const val ROUTE_SMART = "smart/{bucketKey}"
private const val ROUTE_GROUP = "group/{groupType}/{groupName}"

@Composable
fun PulseApp(container: AppContainer) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by container.settingsRepository.settings.collectAsStateWithLifecycle(initialValue = AppSettings())
    val tracks by container.musicRepository.tracks.collectAsStateWithLifecycle(initialValue = emptyList())
    val playlists by container.playlistRepository.playlists.collectAsStateWithLifecycle(initialValue = emptyList())
    val playerState by container.playbackConnection.playerState.collectAsStateWithLifecycle()

    val importViewModel: ImportViewModel = viewModel(
        factory = viewModelFactory { initializer { ImportViewModel(container.musicRepository) } },
    )
    val importState by importViewModel.state.collectAsStateWithLifecycle()

    val currentTrack = remember(playerState.currentTrackId, tracks) {
        tracks.firstOrNull { it.id == playerState.currentTrackId }
    }
    val currentColors = rememberArtworkColors(
        artworkFileName = currentTrack?.artworkFileName,
        dynamicEnabled = settings.dynamicAccentEnabled,
        fallbackSeed = currentTrack?.title ?: "pulse",
        visualTheme = settings.visualTheme,
    )

    // Global sheet / dialog state
    var menuTrack by remember { mutableStateOf<Track?>(null) }
    var menuPlaylistContextId by remember { mutableStateOf<Long?>(null) }
    var pickerTrack by remember { mutableStateOf<Track?>(null) }
    var createPlaylistDialogOpen by remember { mutableStateOf(false) }
    var pendingAddTrack by remember { mutableStateOf<Track?>(null) }
    var deleteTrack by remember { mutableStateOf<Track?>(null) }
    var showDeviceAudioSheet by remember { mutableStateOf(false) }

    val showMessage: (String) -> Unit = { message ->
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message = message)
        }
    }

    // Snackbar strings are resolved here so callbacks can run after recomposition.
    val playNextMessage = androidx.compose.ui.res.stringResource(R.string.track_play_next_done)
    val addedToQueueMessage = androidx.compose.ui.res.stringResource(R.string.track_added_to_queue)
    val favoriteAddedMessage = androidx.compose.ui.res.stringResource(R.string.track_favorite_added)
    val favoriteRemovedMessage = androidx.compose.ui.res.stringResource(R.string.track_favorite_removed)
    val removedFromPlaylistMessage = androidx.compose.ui.res.stringResource(R.string.track_removed_from_playlist)
    val trackDeletedMessage = androidx.compose.ui.res.stringResource(R.string.track_deleted)
    val playlistCreatedMessage = androidx.compose.ui.res.stringResource(R.string.playlist_created)
    val playbackErrorText = androidx.compose.ui.res.stringResource(R.string.player_playback_error)

    // Media notification permission (Android 13+). Denial never blocks playback.
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { /* Playback works either way; the notification simply stays hidden if denied. */ }
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Playback errors from the Media3 session surface as a snackbar.
    val currentShowMessage by rememberUpdatedState(showMessage)
    LaunchedEffect(container.playbackConnection) {
        container.playbackConnection.playbackErrors.collect {
            currentShowMessage(playbackErrorText)
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val topLevelBase = currentRoute?.substringBefore("?")
    val isTopLevel = topLevelBase == "home" || topLevelBase == "library" || topLevelBase == "search"
    val showBottomBar = isTopLevel
    val showMiniPlayer = currentRoute != ROUTE_PLAYER

    CompositionLocalProvider(
        LocalSnackbar provides showMessage,
        LocalTrackActions provides TrackActions { track, playlistId ->
            menuTrack = track
            menuPlaylistContextId = playlistId
        },
        LocalCreatePlaylist provides {
            pendingAddTrack = null
            createPlaylistDialogOpen = true
        },
        LocalDynamicAccentEnabled provides settings.dynamicAccentEnabled,
    ) {
        PulseTheme(
            visualTheme = settings.visualTheme,
            accent = if (settings.dynamicAccentEnabled) currentColors.accent else null,
        ) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = PulseBlack,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    // One shared inset: the mini-player and the bottom navigation never sit under
                    // the Android 3-button or gesture navigation bar.
                    Column(modifier = Modifier.navigationBarsPadding()) {
                        val miniTrack = currentTrack
                        if (showMiniPlayer && miniTrack != null) {
                            val miniColors = rememberArtworkColors(
                                artworkFileName = miniTrack.artworkFileName,
                                dynamicEnabled = settings.dynamicAccentEnabled,
                                fallbackSeed = miniTrack.title,
                            )
                            MiniPlayer(
                                track = miniTrack,
                                playerState = playerState,
                                colors = miniColors,
                                onExpand = {
                                    navController.navigate(ROUTE_PLAYER) { launchSingleTop = true }
                                },
                                onTogglePlay = container.playbackConnection::togglePlayPause,
                                onNext = container.playbackConnection::next,
                                onOpenDeviceAudio = { showDeviceAudioSheet = true },
                            )
                        }
                        if (showBottomBar) {
                            PulseBottomBar(
                                currentRoute = currentRoute,
                                onNavigate = { route ->
                                    navController.navigate(route) {
                                        popUpTo(ROUTE_HOME) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                            )
                        }
                    }
                },
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = ROUTE_HOME,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    composable(ROUTE_HOME) {
                        val viewModel: HomeViewModel = viewModel(
                            factory = viewModelFactory {
                                initializer {
                                    HomeViewModel(container.musicRepository, container.playlistRepository)
                                }
                            },
                        )
                        HomeScreen(
                            viewModel = viewModel,
                            isImporting = importState.isImporting,
                            onImportFiles = importViewModel::importFiles,
                            onImportFolder = importViewModel::importFolder,
                            onOpenPlaylist = { playlistId -> navController.navigate("playlist/$playlistId") },
                            onOpenSmart = { bucket -> navController.navigate("smart/${bucket.key}") },
                            onOpenPlaylistsTab = { navController.navigate("library?tab=${LibraryTab.PLAYLISTS.key}") },
                            onOpenSettings = { navController.navigate(ROUTE_SETTINGS) },
                        )
                    }

                    composable(
                        route = ROUTE_LIBRARY,
                        arguments = listOf(
                            navArgument("tab") {
                                type = NavType.StringType
                                defaultValue = LibraryTab.SONGS.key
                            },
                        ),
                    ) { entry ->
                        val initialTab = LibraryTab.fromKey(entry.arguments?.getString("tab"))
                        val viewModel: LibraryViewModel = viewModel(
                            factory = viewModelFactory {
                                initializer {
                                    LibraryViewModel(container.musicRepository, container.playlistRepository)
                                }
                            },
                        )
                        LibraryScreen(
                            viewModel = viewModel,
                            initialTab = initialTab,
                            isImporting = importState.isImporting,
                            onImportFiles = importViewModel::importFiles,
                            onImportFolder = importViewModel::importFolder,
                            onOpenPlaylist = { playlistId -> navController.navigate("playlist/$playlistId") },
                            onOpenAlbum = { album -> navController.navigate("group/${GroupType.ALBUM.key}/${Uri.encode(album)}") },
                            onOpenArtist = { artist -> navController.navigate("group/${GroupType.ARTIST.key}/${Uri.encode(artist)}") },
                            onOpenFolder = { folder -> navController.navigate("group/${GroupType.FOLDER.key}/${Uri.encode(folder)}") },
                        )
                    }

                    composable(ROUTE_SEARCH) {
                        val viewModel: SearchViewModel = viewModel(
                            factory = viewModelFactory {
                                initializer {
                                    SearchViewModel(container.musicRepository, container.playlistRepository)
                                }
                            },
                        )
                        SearchScreen(
                            viewModel = viewModel,
                            onOpenPlaylist = { playlistId -> navController.navigate("playlist/$playlistId") },
                        )
                    }

                    composable(
                        route = ROUTE_PLAYLIST,
                        arguments = listOf(navArgument("playlistId") { type = NavType.LongType }),
                    ) { entry ->
                        val playlistId = entry.arguments?.getLong("playlistId") ?: return@composable
                        val viewModel: PlaylistDetailViewModel = viewModel(
                            factory = viewModelFactory {
                                initializer {
                                    PlaylistDetailViewModel(playlistId, container.playlistRepository)
                                }
                            },
                        )
                        PlaylistDetailScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            onDeleted = { navController.popBackStack() },
                        )
                    }

                    composable(
                        route = ROUTE_SMART,
                        arguments = listOf(navArgument("bucketKey") { type = NavType.StringType }),
                    ) { entry ->
                        val bucket = SmartPlaylist.fromKey(entry.arguments?.getString("bucketKey")) ?: return@composable
                        val viewModel: SmartBucketViewModel = viewModel(
                            factory = viewModelFactory {
                                initializer {
                                    SmartBucketViewModel(bucket, container.musicRepository)
                                }
                            },
                        )
                        SmartBucketScreen(
                            bucket = bucket,
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable(
                        route = ROUTE_GROUP,
                        arguments = listOf(
                            navArgument("groupType") { type = NavType.StringType },
                            navArgument("groupName") { type = NavType.StringType },
                        ),
                    ) { entry ->
                        val groupType = GroupType.fromKey(entry.arguments?.getString("groupType"))
                        val groupName = entry.arguments?.getString("groupName") ?: return@composable
                        val viewModel: GroupViewModel = viewModel(
                            factory = viewModelFactory {
                                initializer {
                                    GroupViewModel(groupType, groupName, container.musicRepository)
                                }
                            },
                        )
                        GroupScreen(
                            type = groupType,
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                        )
                    }

                    composable(ROUTE_PLAYER) {
                        val viewModel: PlayerViewModel = viewModel(
                            factory = viewModelFactory {
                                initializer {
                                    PlayerViewModel(container.playbackConnection, container.musicRepository)
                                }
                            },
                        )
                        PlayerScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                            onOpenListeningSections = {
                                navController.navigate("library?tab=${LibraryTab.PLAYLISTS.key}") {
                                    launchSingleTop = true
                                }
                            },
                        )
                    }

                    composable(ROUTE_SETTINGS) {
                        val viewModel: SettingsViewModel = viewModel(
                            factory = viewModelFactory {
                                initializer {
                                    SettingsViewModel(
                                        settingsRepository = container.settingsRepository,
                                        musicRepository = container.musicRepository,
                                        cloudSyncRepository = container.cloudSyncRepository,
                                        audioSafetyController = container.audioSafetyController,
                                        languageManager = container.languageManager,
                                        storageManager = container.storageManager,
                                    )
                                }
                            },
                        )
                        SettingsScreen(
                            viewModel = viewModel,
                            onBack = { navController.popBackStack() },
                        )
                    }
                }
            }

            // ---------------------------------------------------------------------------------
            // Global sheets & dialogs
            // ---------------------------------------------------------------------------------

            menuTrack?.let { track ->
                TrackMenuSheet(
                    track = track,
                    onDismiss = {
                        menuTrack = null
                        menuPlaylistContextId = null
                    },
                    onPlayNext = {
                        menuTrack = null
                        menuPlaylistContextId = null
                        container.playbackConnection.playNext(track)
                        showMessage(playNextMessage)
                    },
                    onAddToQueue = {
                        menuTrack = null
                        menuPlaylistContextId = null
                        container.playbackConnection.addToQueue(track)
                        showMessage(addedToQueueMessage)
                    },
                    onAddToPlaylist = {
                        menuTrack = null
                        menuPlaylistContextId = null
                        pickerTrack = track
                    },
                    onToggleFavorite = {
                        menuTrack = null
                        menuPlaylistContextId = null
                        scope.launch {
                            val nowFavorite = runCatching { container.musicRepository.toggleFavorite(track.id) }.getOrNull()
                            showMessage(if (nowFavorite == true) favoriteAddedMessage else favoriteRemovedMessage)
                        }
                    },
                    onRemoveFromPlaylist = menuPlaylistContextId?.let { playlistId ->
                        {
                            menuTrack = null
                            menuPlaylistContextId = null
                            scope.launch {
                                runCatching {
                                    container.playlistRepository.removeTrackFromPlaylist(playlistId, track.id)
                                }
                                showMessage(removedFromPlaylistMessage)
                            }
                        }
                    },
                    onDelete = {
                        menuTrack = null
                        menuPlaylistContextId = null
                        deleteTrack = track
                    },
                )
            }

            pickerTrack?.let { track ->
                PlaylistPickerSheet(
                    track = track,
                    playlists = playlists,
                    onDismiss = { pickerTrack = null },
                    onSelectPlaylist = { playlist ->
                        pickerTrack = null
                        scope.launch {
                            val added = runCatching {
                                container.playlistRepository.addTrackToPlaylist(playlist.id, track.id)
                            }.getOrDefault(false)
                            showMessage(
                                context.getString(
                                    if (added) R.string.playlist_added_to else R.string.playlist_already_added,
                                    playlist.name,
                                ),
                            )
                        }
                    },
                    onCreateNew = {
                        pickerTrack = null
                        pendingAddTrack = track
                        createPlaylistDialogOpen = true
                    },
                )
            }

            if (createPlaylistDialogOpen) {
                TextInputDialog(
                    title = androidx.compose.ui.res.stringResource(R.string.playlist_new_title),
                    initialValue = "",
                    placeholder = androidx.compose.ui.res.stringResource(R.string.playlist_name_hint),
                    confirmLabel = androidx.compose.ui.res.stringResource(R.string.action_create),
                    requiredMessage = androidx.compose.ui.res.stringResource(R.string.playlist_name_required),
                    onConfirm = { name ->
                        createPlaylistDialogOpen = false
                        val addTrack = pendingAddTrack
                        pendingAddTrack = null
                        scope.launch {
                            runCatching {
                                val newId = container.playlistRepository.createPlaylist(name)
                                if (addTrack != null) {
                                    container.playlistRepository.addTrackToPlaylist(newId, addTrack.id)
                                    showMessage(context.getString(R.string.playlist_added_to, name))
                                } else {
                                    showMessage(playlistCreatedMessage)
                                }
                            }
                        }
                    },
                    onDismiss = {
                        createPlaylistDialogOpen = false
                        pendingAddTrack = null
                    },
                )
            }

            deleteTrack?.let { track ->
                ConfirmDialog(
                    title = androidx.compose.ui.res.stringResource(R.string.track_delete_title),
                    message = androidx.compose.ui.res.stringResource(R.string.track_delete_message, track.title),
                    confirmLabel = androidx.compose.ui.res.stringResource(R.string.action_delete),
                    destructive = true,
                    onConfirm = {
                        deleteTrack = null
                        scope.launch {
                            val deleted = runCatching { container.musicRepository.deleteTrack(track.id) }.getOrDefault(false)
                            if (deleted) showMessage(trackDeletedMessage)
                        }
                    },
                    onDismiss = { deleteTrack = null },
                )
            }

            if (showDeviceAudioSheet) {
                DeviceAudioSheet(onDismiss = { showDeviceAudioSheet = false })
            }

            ImportDialogs(
                state = importState,
                onSkipDuplicates = importViewModel::skipDuplicates,
                onKeepDuplicates = importViewModel::keepDuplicates,
                onDismissReport = importViewModel::dismissReport,
            )
        }
    }
}
