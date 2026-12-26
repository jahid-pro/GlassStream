package com.example.ui.navigation

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.AppContainer
import com.example.data.local.AppSettings
import com.example.data.model.TmdbImages
import com.example.data.remote.PaletteExtractor
import com.example.ui.glass.AmbientGlassBackground
import com.example.ui.glass.GlassBottomSheet
import com.example.ui.glass.GlassButton
import com.example.ui.glass.GlassButtonStyle
import com.example.ui.glass.GlassFloatingTabBar
import com.example.ui.glass.GlassNavItem
import com.example.ui.glass.GlassToast
import com.example.ui.player.FloatingMiniPlayer
import com.example.ui.screens.DetailsScreen
import com.example.ui.screens.DownloadsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.PersonScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.ProfileAndSettingsScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.theme.AccentPresets
import com.example.ui.theme.GlassConfig
import com.example.ui.theme.GlassStreamTheme
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.DetailsViewModel
import com.example.ui.viewmodel.HomeViewModel
import com.example.ui.viewmodel.SearchViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable object HomeRoute
@Serializable object SearchRoute
@Serializable object DownloadsRoute
@Serializable object LibraryRoute
@Serializable object ProfileRoute
@Serializable data class DetailsRoute(val tmdbId: Int, val mediaType: String)
@Serializable data class PersonRoute(val personId: Int)
@Serializable object PlayerRoute

@Composable
fun GlassStreamRoot(
    container: AppContainer,
    isInPipMode: Boolean = false,
    onRequestPip: (() -> Boolean)? = null
) {
    val settings by container.settingsStore.settingsFlow.collectAsStateWithLifecycle(initialValue = AppSettings())
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val preset = AccentPresets.getOrElse(settings.accentIndex) { AccentPresets[0] }
    var orbColors by remember(preset) { mutableStateOf(preset.primary to preset.secondary) }
    var focusedArtworkUrl by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(focusedArtworkUrl, preset) {
        orbColors = if (focusedArtworkUrl.isNullOrBlank()) {
            preset.primary to preset.secondary
        } else {
            PaletteExtractor.extractColors(
                context = context,
                imageUrl = focusedArtworkUrl,
                fallbackPrimary = preset.primary,
                fallbackSecondary = preset.secondary
            )
        }
    }

    val glassConfig = GlassConfig(
        accentPrimary = preset.primary,
        accentSecondary = preset.secondary,
        accentTertiary = preset.tertiary,
        dynamicOrbPrimary = orbColors.first,
        dynamicOrbSecondary = orbColors.second,
        glassIntensity = settings.glassIntensity,
        reduceTransparency = settings.reduceTransparency,
        reduceMotion = settings.reduceMotion
    )

    GlassStreamTheme(glassConfig = glassConfig, languageCode = settings.languageCode) {
        val navController = rememberNavController()
        val backStackEntry by navController.currentBackStackEntryAsState()
        val currentDest = backStackEntry?.destination
        val strings = LocalAppStrings.current

        val playbackSession by container.playerController.session.collectAsStateWithLifecycle()
        var isTabBarMinimized by remember { mutableStateOf(false) }
        var toastMessage by remember { mutableStateOf<String?>(null) }
        var showNotifExplainer by remember { mutableStateOf(false) }

        val notifLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { _ ->
            scope.launch { container.settingsStore.markNotificationExplained() }
        }

        LaunchedEffect(toastMessage) {
            if (toastMessage != null) {
                delay(2800L)
                toastMessage = null
            }
        }

        fun checkNotificationPermissionIfNeeded() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !settings.notificationExplainerShown) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
                if (!granted) {
                    showNotifExplainer = true
                }
            }
        }

        val homeViewModel: HomeViewModel = viewModel(
            factory = simpleFactory {
                HomeViewModel(container.tmdbClient, container.watchTrackerRepository, container.settingsStore)
            }
        )
        val searchViewModel: SearchViewModel = viewModel(
            factory = simpleFactory {
                SearchViewModel(container.tmdbClient, container.watchTrackerRepository, container.settingsStore)
            }
        )
        val detailsViewModel: DetailsViewModel = viewModel(
            factory = simpleFactory {
                DetailsViewModel(
                    container.tmdbClient,
                    container.streamRepository,
                    container.trailerResolver,
                    container.watchTrackerRepository,
                    container.downloadRepository,
                    container.settingsStore
                )
            }
        )

        val isPlayerScreen = currentDest?.hasRoute<PlayerRoute>() == true
        val isTopLevelTab = currentDest == null ||
            currentDest.hasRoute<HomeRoute>() ||
            currentDest.hasRoute<SearchRoute>() ||
            currentDest.hasRoute<DownloadsRoute>() ||
            currentDest.hasRoute<LibraryRoute>() ||
            currentDest.hasRoute<ProfileRoute>()

        val selectedTabKey = when {
            currentDest?.hasRoute<SearchRoute>() == true -> "search"
            currentDest?.hasRoute<DownloadsRoute>() == true -> "downloads"
            currentDest?.hasRoute<LibraryRoute>() == true -> "library"
            currentDest?.hasRoute<ProfileRoute>() == true -> "profile"
            else -> "home"
        }

        val navItems = listOf(
            GlassNavItem("home", strings.navHome, Icons.Rounded.Home),
            GlassNavItem("search", strings.navSearch, Icons.Rounded.Search),
            GlassNavItem("downloads", strings.navDownloads, Icons.Rounded.Download),
            GlassNavItem("library", strings.navLibrary, Icons.Rounded.Bookmark),
            GlassNavItem("profile", strings.navProfile, Icons.Rounded.Person)
        )

        fun navigateTab(key: String) {
            isTabBarMinimized = false
            val target: Any = when (key) {
                "search" -> SearchRoute
                "downloads" -> DownloadsRoute
                "library" -> LibraryRoute
                "profile" -> ProfileRoute
                else -> HomeRoute
            }
            navController.navigate(target) {
                popUpTo<HomeRoute> { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }

        AmbientGlassBackground {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isWideScreen = maxWidth >= 720.dp && !isPlayerScreen && !isInPipMode
                val bottomPaddingForContent = when {
                    isWideScreen -> 24
                    isTopLevelTab -> 104
                    else -> 24
                }

                Row(modifier = Modifier.fillMaxSize()) {
                    if (isWideScreen && isTopLevelTab && !isInPipMode) {
                        NavigationRail(
                            containerColor = Color.Black.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets.statusBars)
                        ) {
                            Spacer(modifier = Modifier.height(16.dp))
                            navItems.forEach { item ->
                                val selected = item.routeKey == selectedTabKey
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTab(item.routeKey) },
                                    icon = { Icon(item.icon, contentDescription = item.label) },
                                    label = { Text(item.label) }
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        NavHost(
                            navController = navController,
                            startDestination = HomeRoute,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            composable<HomeRoute> {
                                HomeScreen(
                                    viewModel = homeViewModel,
                                    onOpenDetails = { id, type ->
                                        navController.navigate(DetailsRoute(id, type))
                                    },
                                    onInstantPlaySummary = { summary ->
                                        val type = summary.resolvedMediaType
                                        container.playerController.resolveAndPlay(
                                            tmdbId = summary.id,
                                            mediaType = type,
                                            title = summary.displayTitle,
                                            posterPath = summary.posterPath,
                                            backdropPath = summary.backdropPath,
                                            seasonNumber = if (type == "tv") 1 else null,
                                            episodeNumber = if (type == "tv") 1 else null,
                                            expectedYear = summary.releaseYear.takeIf { it.isNotBlank() },
                                            isAnime = summary.isAnimationOrAnime
                                        )
                                        navController.navigate(PlayerRoute)
                                    },
                                    onResumeItem = { progress ->
                                        container.playerController.resolveAndPlay(
                                            tmdbId = progress.tmdbId,
                                            mediaType = progress.mediaType,
                                            title = progress.title,
                                            posterPath = progress.posterPath,
                                            backdropPath = progress.backdropPath,
                                            seasonNumber = progress.seasonNumber,
                                            episodeNumber = progress.episodeNumber,
                                            episodeTitle = progress.episodeTitle,
                                            startPositionMs = progress.positionMs
                                        )
                                        navController.navigate(PlayerRoute)
                                    },
                                    onArtworkFocus = { url -> focusedArtworkUrl = url },
                                    onScrollDirectionChanged = { goingDown -> isTabBarMinimized = goingDown },
                                    bottomInsetPadding = bottomPaddingForContent
                                )
                            }

                            composable<SearchRoute> {
                                SearchScreen(
                                    viewModel = searchViewModel,
                                    onOpenDetails = { id, type ->
                                        navController.navigate(DetailsRoute(id, type))
                                    },
                                    bottomInsetPadding = bottomPaddingForContent
                                )
                            }

                            composable<DownloadsRoute> {
                                DownloadsScreen(
                                    profileId = settings.activeProfileId,
                                    wifiOnly = settings.wifiOnlyDownloads,
                                    onToggleWifiOnly = { enabled ->
                                        scope.launch {
                                            container.settingsStore.updatePlaybackDefaults(
                                                settings.defaultPlaybackSpeed,
                                                settings.autoPlayNext,
                                                enabled,
                                                settings.subtitleFontSizeSp,
                                                settings.subtitleBgOpacity
                                            )
                                        }
                                    },
                                    downloadRepository = container.downloadRepository,
                                    onPlayOffline = { dl ->
                                        container.playerController.playLocalFile(
                                            tmdbId = dl.tmdbId,
                                            mediaType = dl.mediaType,
                                            title = dl.title,
                                            subtitle = dl.subtitle,
                                            posterPath = dl.posterPath,
                                            localFilePath = dl.localFilePath,
                                            seasonNumber = dl.seasonNumber,
                                            episodeNumber = dl.episodeNumber
                                        )
                                        navController.navigate(PlayerRoute)
                                    },
                                    bottomInsetPadding = bottomPaddingForContent
                                )
                            }

                            composable<LibraryRoute> {
                                LibraryScreen(
                                    profileId = settings.activeProfileId,
                                    watchTracker = container.watchTrackerRepository,
                                    onOpenDetails = { id, type ->
                                        navController.navigate(DetailsRoute(id, type))
                                    },
                                    bottomInsetPadding = bottomPaddingForContent
                                )
                            }

                            composable<ProfileRoute> {
                                ProfileAndSettingsScreen(
                                    settings = settings,
                                    settingsStore = container.settingsStore,
                                    watchTracker = container.watchTrackerRepository,
                                    tmdbClient = container.tmdbClient,
                                    onShowToast = { msg -> toastMessage = msg },
                                    bottomInsetPadding = bottomPaddingForContent,
                                    onClearProviderCache = { container.remoteProviderClient.clearCaches() }
                                )
                            }

                            composable<DetailsRoute> { entry ->
                                val route = entry.toRoute<DetailsRoute>()
                                DetailsScreen(
                                    tmdbId = route.tmdbId,
                                    mediaType = route.mediaType,
                                    viewModel = detailsViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenDetails = { id, type ->
                                        navController.navigate(DetailsRoute(id, type))
                                    },
                                    onOpenPerson = { personId ->
                                        navController.navigate(PersonRoute(personId))
                                    },
                                    onInstantPlay = { details, season, ep, seasonEps, resumeMs ->
                                        checkNotificationPermissionIfNeeded()
                                        container.playerController.resolveAndPlay(
                                            tmdbId = details.id,
                                            mediaType = route.mediaType,
                                            title = details.displayTitle,
                                            posterPath = details.posterPath,
                                            backdropPath = details.backdropPath,
                                            seasonNumber = season,
                                            episodeNumber = ep?.episodeNumber ?: if (route.mediaType == "tv") 1 else null,
                                            episodeTitle = ep?.name,
                                            seasonEpisodes = seasonEps,
                                            seasons = details.validSeasons,
                                            startPositionMs = resumeMs,
                                            expectedYear = details.releaseYear.takeIf { it.isNotBlank() },
                                            imdbId = details.externalIds?.imdbId,
                                            isAnime = details.isAnimationOrAnime
                                        )
                                        navController.navigate(PlayerRoute)
                                    },
                                    onStartPlayback = { details, streams, idx, season, ep, seasonEps, resumeMs ->
                                        checkNotificationPermissionIfNeeded()
                                        container.playerController.playRemote(
                                            tmdbId = details.id,
                                            mediaType = route.mediaType,
                                            title = details.displayTitle,
                                            posterPath = details.posterPath,
                                            backdropPath = details.backdropPath,
                                            streams = streams,
                                            initialStreamIndex = idx,
                                            seasonNumber = season,
                                            episodeNumber = ep?.episodeNumber,
                                            episodeTitle = ep?.name,
                                            seasonEpisodes = seasonEps,
                                            seasons = details.validSeasons,
                                            startPositionMs = resumeMs,
                                            expectedYear = details.releaseYear.takeIf { it.isNotBlank() },
                                            imdbId = details.externalIds?.imdbId,
                                            isAnime = details.isAnimationOrAnime
                                        )
                                        navController.navigate(PlayerRoute)
                                    },
                                    onPauseBackgroundAudio = {
                                        if (playbackSession.isPlaying) {
                                            container.playerController.togglePlayPause()
                                        }
                                    },
                                    onArtworkFocus = { url -> focusedArtworkUrl = url },
                                    onShowToast = { msg ->
                                        if (msg.contains("download", ignoreCase = true)) {
                                            checkNotificationPermissionIfNeeded()
                                        }
                                        toastMessage = msg
                                    }
                                )
                            }

                            composable<PersonRoute> { entry ->
                                val route = entry.toRoute<PersonRoute>()
                                PersonScreen(
                                    personId = route.personId,
                                    viewModel = detailsViewModel,
                                    onBack = { navController.popBackStack() },
                                    onOpenDetails = { id, type ->
                                        navController.navigate(DetailsRoute(id, type))
                                    }
                                )
                            }

                            composable<PlayerRoute> {
                                val nextEpCallback: (() -> Unit)? = if (
                                    playbackSession.mediaType == "tv" &&
                                    playbackSession.seasonNumber != null &&
                                    playbackSession.episodeNumber != null
                                ) {
                                    {
                                        val nextEpNum = playbackSession.episodeNumber!! + 1
                                        val seasonNum = playbackSession.seasonNumber!!
                                        val nextEpObj = playbackSession.seasonEpisodes
                                            .firstOrNull { it.episodeNumber == nextEpNum }
                                        container.playerController.resolveAndPlay(
                                            tmdbId = playbackSession.tmdbId,
                                            mediaType = "tv",
                                            title = playbackSession.title,
                                            posterPath = playbackSession.posterPath,
                                            backdropPath = playbackSession.backdropPath,
                                            seasonNumber = seasonNum,
                                            episodeNumber = nextEpNum,
                                            episodeTitle = nextEpObj?.name ?: "Episode $nextEpNum",
                                            seasonEpisodes = playbackSession.seasonEpisodes,
                                            seasons = playbackSession.seasons,
                                            expectedYear = playbackSession.releaseYear,
                                            imdbId = playbackSession.imdbId,
                                            isAnime = playbackSession.isAnime
                                        )
                                    }
                                } else null

                                val prevEpCallback: (() -> Unit)? = if (
                                    playbackSession.mediaType == "tv" &&
                                    playbackSession.seasonNumber != null &&
                                    (playbackSession.episodeNumber ?: 1) > 1
                                ) {
                                    {
                                        val prevEpNum = playbackSession.episodeNumber!! - 1
                                        val seasonNum = playbackSession.seasonNumber!!
                                        val prevEpObj = playbackSession.seasonEpisodes
                                            .firstOrNull { it.episodeNumber == prevEpNum }
                                        container.playerController.resolveAndPlay(
                                            tmdbId = playbackSession.tmdbId,
                                            mediaType = "tv",
                                            title = playbackSession.title,
                                            posterPath = playbackSession.posterPath,
                                            backdropPath = playbackSession.backdropPath,
                                            seasonNumber = seasonNum,
                                            episodeNumber = prevEpNum,
                                            episodeTitle = prevEpObj?.name ?: "Episode $prevEpNum",
                                            seasonEpisodes = playbackSession.seasonEpisodes,
                                            seasons = playbackSession.seasons,
                                            expectedYear = playbackSession.releaseYear,
                                            imdbId = playbackSession.imdbId,
                                            isAnime = playbackSession.isAnime
                                        )
                                    }
                                } else null

                                val selectEpCallback: ((com.example.data.model.Episode) -> Unit)? = if (
                                    playbackSession.mediaType == "tv"
                                ) {
                                    { ep ->
                                        val activeSeasonEps = if (playbackSession.browsingSeasonEpisodes.isNotEmpty()) {
                                            playbackSession.browsingSeasonEpisodes
                                        } else {
                                            playbackSession.seasonEpisodes
                                        }
                                        container.playerController.resolveAndPlay(
                                            tmdbId = playbackSession.tmdbId,
                                            mediaType = "tv",
                                            title = playbackSession.title,
                                            posterPath = playbackSession.posterPath,
                                            backdropPath = playbackSession.backdropPath,
                                            seasonNumber = ep.seasonNumber,
                                            episodeNumber = ep.episodeNumber,
                                            episodeTitle = ep.name,
                                            seasonEpisodes = activeSeasonEps,
                                            seasons = playbackSession.seasons,
                                            expectedYear = playbackSession.releaseYear,
                                            imdbId = playbackSession.imdbId,
                                            isAnime = playbackSession.isAnime
                                        )
                                    }
                                } else null

                                PlayerScreen(
                                    playerController = container.playerController,
                                    settings = settings,
                                    onUpdateSubtitlePrefs = { sizeSp, bgOpacity ->
                                        scope.launch {
                                            container.settingsStore.updatePlaybackDefaults(
                                                settings.defaultPlaybackSpeed,
                                                settings.autoPlayNext,
                                                settings.wifiOnlyDownloads,
                                                sizeSp,
                                                bgOpacity
                                            )
                                        }
                                    },
                                    onToggleAutoPlayNext = { auto ->
                                        scope.launch {
                                            container.settingsStore.updatePlaybackDefaults(
                                                settings.defaultPlaybackSpeed,
                                                auto,
                                                settings.wifiOnlyDownloads,
                                                settings.subtitleFontSizeSp,
                                                settings.subtitleBgOpacity
                                            )
                                        }
                                    },
                                    onSelectEpisode = selectEpCallback,
                                    onNextEpisode = nextEpCallback,
                                    onPrevEpisode = prevEpCallback,
                                    onBack = { navController.popBackStack() },
                                    isInPipMode = isInPipMode,
                                    onEnterPip = {
                                        val enteredSystemPip = onRequestPip?.invoke() == true
                                        if (!enteredSystemPip) {
                                            navController.popBackStack()
                                        }
                                    }
                                )
                            }
                        }

                        // Floating Liquid Glass Pill TabBar (hidden inside player and system PiP)
                        if (!isPlayerScreen && !isInPipMode && isTopLevelTab && !isWideScreen) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                            ) {
                                GlassFloatingTabBar(
                                    items = navItems,
                                    selectedKey = selectedTabKey,
                                    isMinimized = isTabBarMinimized,
                                    onSelect = ::navigateTab
                                )
                            }
                        }

                        // Draggable Nuvio-style Floating Video Mini Player (keeps exact ExoPlayer position)
                        if (!isPlayerScreen && !isInPipMode && playbackSession.hasActiveMedia) {
                            val bottomReserveDp = when {
                                isTopLevelTab && !isWideScreen -> if (isTabBarMinimized) 64f else 92f
                                else -> 16f
                            }
                            FloatingMiniPlayer(
                                playerController = container.playerController,
                                session = playbackSession,
                                bottomReservedDp = bottomReserveDp,
                                onExpand = {
                                    navController.navigate(PlayerRoute) {
                                        launchSingleTop = true
                                    }
                                },
                                onClose = { container.playerController.stopAndDismiss() },
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        // Glass Toast Overlay
                        if (!isInPipMode) {
                            GlassToast(
                                message = toastMessage,
                                modifier = Modifier
                                    .align(Alignment.TopCenter)
                                    .windowInsetsPadding(WindowInsets.statusBars)
                                    .padding(top = 12.dp, start = 20.dp, end = 20.dp)
                            )
                        }
                    }
                }
            }
        }

        if (showNotifExplainer && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            GlassBottomSheet(onDismiss = {
                showNotifExplainer = false
                scope.launch { container.settingsStore.markNotificationExplained() }
            }) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = glassConfig.accentPrimary
                    )
                    Text(
                        text = "Download & Episode Alerts",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Allow notifications so GlassStream can notify you when offline downloads finish or new episodes arrive.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    GlassButton(
                        text = "Not Now",
                        onClick = {
                            showNotifExplainer = false
                            scope.launch { container.settingsStore.markNotificationExplained() }
                        },
                        style = GlassButtonStyle.Secondary,
                        modifier = Modifier.weight(1f)
                    )
                    GlassButton(
                        text = "Allow",
                        onClick = {
                            showNotifExplainer = false
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        },
                        style = GlassButtonStyle.Primary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

private inline fun <reified VM : ViewModel> simpleFactory(crossinline create: () -> VM): ViewModelProvider.Factory =
    object : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = create() as T
    }
