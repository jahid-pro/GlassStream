package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.media.AudioManager
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.WindowManager
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.CaptionStyleCompat
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.AppSettings
import com.example.data.model.Episode
import com.example.data.model.TmdbImages
import com.example.data.model.groupByServer
import com.example.player.AudioChoice
import com.example.player.PlayerController
import com.example.player.PlayerResizeMode
import com.example.player.SubtitleChoice
import com.example.ui.components.RichStreamSourceCard
import com.example.ui.components.ServerStreamGroupCard
import com.example.ui.glass.Glass
import com.example.ui.glass.GlassBottomSheet
import com.example.ui.glass.GlassButton
import com.example.ui.glass.GlassButtonStyle
import com.example.ui.glass.GlassCard
import com.example.ui.glass.GlassChip
import com.example.ui.glass.GlassIconButton
import com.example.ui.glass.GlassRadius
import com.example.ui.glass.GlassVariant
import com.example.ui.theme.LocalGlassConfig
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TabularStyle
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.util.Locale

private enum class PlayerSheetType { NONE, SERVERS, AUDIO_SUBS, PLAYBACK, EPISODES }

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    playerController: PlayerController,
    settings: AppSettings,
    onUpdateSubtitlePrefs: (Float, Float) -> Unit,
    onToggleAutoPlayNext: (Boolean) -> Unit,
    onSelectEpisode: ((Episode) -> Unit)?,
    onNextEpisode: (() -> Unit)?,
    onPrevEpisode: (() -> Unit)?,
    onBack: () -> Unit,
    isInPipMode: Boolean = false,
    onEnterPip: (() -> Unit)? = null
) {
    val session by playerController.session.collectAsStateWithLifecycle()
    val config = LocalGlassConfig.current
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val shouldKeepScreenOn = session.hasActiveMedia &&
        session.errorMessage == null &&
        !session.episodeEnded &&
        (session.isPlaying || session.isBuffering || session.isResolvingStreams)

    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var isLandscape by remember { mutableStateOf(true) }
    var activeSheet by remember { mutableStateOf(PlayerSheetType.NONE) }
    var gestureHudLabel by remember { mutableStateOf<String?>(null) }
    var nextEpCountdown by remember { mutableIntStateOf(5) }

    val audioManager = remember {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    var brightnessLevel by remember {
        mutableFloatStateOf(
            activity?.window?.attributes?.screenBrightness?.takeIf { it >= 0f } ?: 0.65f
        )
    }

    // Enter immersive landscape playback & restore on exit (skip orientation forcing while inside system PiP)
    DisposableEffect(isLandscape, isInPipMode) {
        val window = activity?.window
        if (activity != null && window != null && !isInPipMode) {
            activity.requestedOrientation = if (isLandscape) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose {
            if (activity != null && window != null && !isInPipMode) {
                activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // Keep display awake while playback is active (playing, buffering, or resolving); clear on pause, error, end, ON_STOP, or disposal
    DisposableEffect(activity, lifecycleOwner, shouldKeepScreenOn) {
        val window = activity?.window
        fun applyKeepScreenOn(enable: Boolean) {
            if (window == null) return
            if (enable) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        val isStarted = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        applyKeepScreenOn(shouldKeepScreenOn && isStarted)
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START, Lifecycle.Event.ON_RESUME -> applyKeepScreenOn(shouldKeepScreenOn)
                Lifecycle.Event.ON_STOP, Lifecycle.Event.ON_DESTROY -> applyKeepScreenOn(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            applyKeepScreenOn(false)
        }
    }

    LaunchedEffect(controlsVisible, session.isPlaying, activeSheet, isLocked) {
        if (controlsVisible && session.isPlaying && activeSheet == PlayerSheetType.NONE && !isLocked) {
            delay(4000L)
            controlsVisible = false
        }
    }

    LaunchedEffect(gestureHudLabel) {
        if (gestureHudLabel != null) {
            delay(1100L)
            gestureHudLabel = null
        }
    }

    LaunchedEffect(session.statusNotice) {
        if (session.statusNotice != null && !session.isResolvingStreams) {
            delay(2600L)
            playerController.clearError()
        }
    }

    LaunchedEffect(session.episodeEnded, settings.autoPlayNext, onNextEpisode) {
        if (session.episodeEnded && settings.autoPlayNext && onNextEpisode != null) {
            for (sec in 5 downTo 1) {
                nextEpCountdown = sec
                delay(1000L)
            }
            onNextEpisode()
        }
    }

    val activePlayer by playerController.playerFlow.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) {
        playerController.getOrCreatePlayer()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (activePlayer != null) {
            val player = activePlayer!!
            AndroidView(
                factory = { ctx ->
                    (LayoutInflater.from(ctx).inflate(R.layout.player_texture_view, null, false) as PlayerView).apply {
                        useController = false
                        keepScreenOn = shouldKeepScreenOn
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        this.player = player
                    }
                },
                update = { pv ->
                    if (pv.player !== player) {
                        pv.player = player
                    }
                    if (pv.keepScreenOn != shouldKeepScreenOn) {
                        pv.keepScreenOn = shouldKeepScreenOn
                    }
                    pv.resizeMode = when (session.resizeMode) {
                        PlayerResizeMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
                        PlayerResizeMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
                        PlayerResizeMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    }
                    pv.subtitleView?.apply {
                        setFixedTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, settings.subtitleFontSizeSp)
                        val bgAlpha = (settings.subtitleBgOpacity * 255).toInt().coerceIn(0, 255)
                        setStyle(
                            CaptionStyleCompat(
                                AndroidColor.WHITE,
                                AndroidColor.argb(bgAlpha, 8, 12, 24),
                                AndroidColor.TRANSPARENT,
                                CaptionStyleCompat.EDGE_TYPE_DROP_SHADOW,
                                AndroidColor.BLACK,
                                null
                            )
                        )
                    }
                },
                onRelease = { pv ->
                    pv.keepScreenOn = false
                    pv.player = null
                },
                modifier = Modifier.fillMaxSize()
            )
        }

        // Gesture capture layer (disabled inside system PiP window)
        if (!isInPipMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isLocked) {
                        detectTapGestures(
                            onTap = { controlsVisible = !controlsVisible },
                        onDoubleTap = { offset ->
                            if (isLocked) return@detectTapGestures
                            if (offset.x < size.width / 2f) {
                                playerController.seekBy(-10_000L)
                                gestureHudLabel = "-10s"
                            } else {
                                playerController.seekBy(10_000L)
                                gestureHudLabel = "+10s"
                            }
                        }
                    )
                }
                .pointerInput(isLocked) {
                    if (isLocked) return@pointerInput
                    detectVerticalDragGestures { change, dragAmount ->
                        change.consume()
                        val isLeft = change.position.x < size.width / 2f
                        val delta = -dragAmount / 480f
                        if (isLeft && activity != null) {
                            brightnessLevel = (brightnessLevel + delta).coerceIn(0.05f, 1.0f)
                            val lp = activity.window.attributes
                            lp.screenBrightness = brightnessLevel
                            activity.window.attributes = lp
                            gestureHudLabel = "Brightness ${(brightnessLevel * 100).toInt()}%"
                        } else if (!isLeft) {
                            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                            val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                            val step = if (dragAmount < 0) 1 else -1
                            if (kotlin.math.abs(dragAmount) > 14f) {
                                val nextVol = (curVol + step).coerceIn(0, maxVol)
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0)
                                val pct = if (maxVol > 0) (nextVol * 100 / maxVol) else 0
                                gestureHudLabel = "Volume $pct%"
                            }
                        }
                    }
                }
            )
        }

        // Resolving / Buffering / No-Stream Overlay
        when {
            session.isResolvingStreams -> {
                GlassCard(
                    variant = GlassVariant.Thick,
                    radius = GlassRadius.Medium,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 24.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(8.dp)
                    ) {
                        CircularProgressIndicator(color = config.accentPrimary)
                        Text(
                            text = session.title.ifBlank { "Loading..." },
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = session.statusNotice ?: "Connecting to fastest servers & trackers...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            session.hasNoStreamsAvailable -> {
                GlassCard(
                    variant = GlassVariant.Thick,
                    radius = GlassRadius.Medium,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 24.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CloudOff,
                            contentDescription = null,
                            tint = StatusWarning,
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = "No stream available right now",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = session.errorMessage ?: "Checked all active CloudStream providers.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            GlassButton(
                                text = "Retry",
                                icon = Icons.Rounded.Refresh,
                                style = GlassButtonStyle.Primary,
                                onClick = { playerController.retryResolution(null) },
                                modifier = Modifier.testTag("player_retry_button")
                            )
                            GlassButton(
                                text = "Servers & Trackers",
                                icon = Icons.Rounded.Dns,
                                style = GlassButtonStyle.Secondary,
                                onClick = { activeSheet = PlayerSheetType.SERVERS }
                            )
                        }
                    }
                }
            }
            session.isBuffering -> {
                CircularProgressIndicator(
                    color = config.accentPrimary,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }

        // Gesture / Live Server Switch Notice Pill
        val bannerText = gestureHudLabel ?: if (!session.isResolvingStreams && !session.hasNoStreamsAvailable) {
            session.statusNotice ?: session.errorMessage
        } else null
        AnimatedVisibility(
            visible = bannerText != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 74.dp)
        ) {
            Glass(
                variant = GlassVariant.Tinted,
                radius = GlassRadius.Pill,
                tintColor = if (session.errorMessage != null) StatusError else config.accentPrimary,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                onClick = { playerController.clearError() }
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (bannerText?.contains("Brightness") == true) Icons.Rounded.Brightness6 else Icons.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = TextPrimary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(bannerText.orEmpty(), style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                }
            }
        }

        if (isLocked && controlsVisible) {
            GlassButton(
                text = "Unlock Controls",
                onClick = { isLocked = false },
                icon = Icons.Rounded.LockOpen,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 32.dp)
            )
        }

        // Full Liquid Glass HUD
        AnimatedVisibility(
            visible = controlsVisible && !isLocked && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color.Black.copy(alpha = 0.72f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.80f)
                            )
                        )
                    )
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                // Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        GlassIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Exit player",
                            onClick = onBack,
                            modifier = Modifier.testTag("player_back_button")
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = session.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = session.subtitleLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = config.accentPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (session.actualQualityLabel.isNotBlank()) {
                                    Glass(
                                        variant = GlassVariant.Tinted,
                                        radius = GlassRadius.Pill,
                                        tintColor = StatusSuccess,
                                        contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp),
                                        modifier = Modifier.testTag("player_actual_resolution_badge")
                                    ) {
                                        Text(
                                            text = session.actualQualityLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = TextPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (session.mediaType == "tv") {
                            GlassIconButton(
                                icon = Icons.Rounded.List,
                                contentDescription = "Episodes & Watch Tracker",
                                onClick = { activeSheet = PlayerSheetType.EPISODES },
                                modifier = Modifier.testTag("player_episodes_button")
                            )
                        }
                        GlassIconButton(
                            icon = Icons.Rounded.Dns,
                            contentDescription = "Servers and Trackers",
                            onClick = { activeSheet = PlayerSheetType.SERVERS },
                            modifier = Modifier.testTag("player_servers_button")
                        )
                        GlassIconButton(
                            icon = Icons.Rounded.Subtitles,
                            contentDescription = "Audio and Subtitles",
                            onClick = { activeSheet = PlayerSheetType.AUDIO_SUBS },
                            modifier = Modifier.testTag("player_subtitles_button")
                        )
                        GlassIconButton(
                            icon = Icons.Rounded.Speed,
                            contentDescription = "Playback settings",
                            onClick = { activeSheet = PlayerSheetType.PLAYBACK },
                            modifier = Modifier.testTag("player_settings_button")
                        )
                        GlassIconButton(
                            icon = Icons.Rounded.PictureInPictureAlt,
                            contentDescription = "Picture in Picture / Mini Player",
                            onClick = { onEnterPip?.invoke() ?: onBack() },
                            modifier = Modifier.testTag("player_pip_button")
                        )
                        GlassIconButton(
                            icon = Icons.Rounded.ScreenRotation,
                            contentDescription = "Toggle orientation",
                            onClick = { isLandscape = !isLandscape }
                        )
                        GlassIconButton(
                            icon = Icons.Rounded.Lock,
                            contentDescription = "Lock screen",
                            onClick = { isLocked = true }
                        )
                    }
                }

                // Center Transport Controls
                if (!session.isResolvingStreams && !session.hasNoStreamsAvailable) {
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(20.dp)
                    ) {
                        if (onPrevEpisode != null) {
                            GlassIconButton(
                                icon = Icons.Rounded.SkipPrevious,
                                contentDescription = "Previous episode",
                                onClick = onPrevEpisode
                            )
                        }
                        GlassIconButton(
                            icon = Icons.Rounded.Replay10,
                            contentDescription = "Rewind 10 seconds",
                            onClick = { playerController.seekBy(-10_000L) }
                        )
                        Glass(
                            variant = GlassVariant.Tinted,
                            radius = GlassRadius.Pill,
                            tintColor = config.accentPrimary,
                            onClick = { playerController.togglePlayPause() },
                            modifier = Modifier
                                .size(68.dp)
                                .testTag("player_play_pause_button")
                        ) {
                            Icon(
                                imageVector = if (session.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (session.isPlaying) "Pause" else "Play",
                                tint = TextPrimary,
                                modifier = Modifier
                                    .size(34.dp)
                                    .align(Alignment.Center)
                            )
                        }
                        GlassIconButton(
                            icon = Icons.Rounded.Forward10,
                            contentDescription = "Forward 10 seconds",
                            onClick = { playerController.seekBy(10_000L) }
                        )
                        if (onNextEpisode != null) {
                            GlassIconButton(
                                icon = Icons.Rounded.SkipNext,
                                contentDescription = "Next episode",
                                onClick = onNextEpisode
                            )
                        }
                    }
                }

                // Bottom Seekbar + Skip Intro / Next Episode
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                ) {
                    // Instant 1-tap Quality & Language quick controls (same server, zero re-scraping)
                    if (!session.isResolvingStreams && !session.hasNoStreamsAvailable && session.activeStream != null) {
                        val quickQualities = remember(session.streams, session.activeStreamIndex, session.videoTracks) {
                            session.activeServerQualities
                        }
                        val audioChips = remember(session.streams, session.activeStreamIndex, session.audioTracks, session.failedStreamIndices) {
                            session.audioChipItems
                        }
                        if (quickQualities.size > 1 || audioChips.size > 1) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 6.dp)
                            ) {
                                if (quickQualities.size > 1) {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        item {
                                            Text(
                                                text = "Quality:",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                        }
                                        items(quickQualities, key = { "hud_q_$it" }) { q ->
                                            val isSelected = session.activeQualitySelection.equals(q, ignoreCase = true) ||
                                                (session.activeQualitySelection == "Auto" && session.actualQualityLabel.equals(q, ignoreCase = true))
                                            GlassChip(
                                                label = q,
                                                selected = isSelected,
                                                onClick = { playerController.switchQualityInstant(q) },
                                                modifier = Modifier.testTag("player_hud_quality_$q")
                                            )
                                        }
                                    }
                                }
                                if (audioChips.size > 1) {
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        item {
                                            Text(
                                                text = "Audio:",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                        }
                                        items(audioChips, key = { it.id }) { chip ->
                                            val isSelected = chip.isSelected ||
                                                (session.pinnedAudioLabel?.equals(chip.label, ignoreCase = true) == true)
                                            GlassChip(
                                                label = chip.label,
                                                selected = isSelected,
                                                onClick = { playerController.selectAudioChip(chip) },
                                                modifier = Modifier.testTag("player_hud_audio_${chip.id}")
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (session.positionMs in 5_000L..120_000L) {
                            GlassButton(
                                text = "Skip Intro +85s",
                                onClick = { playerController.seekBy(85_000L) },
                                icon = Icons.Rounded.FastForward,
                                style = GlassButtonStyle.Secondary
                            )
                        }
                        if (session.episodeEnded && onNextEpisode != null) {
                            Spacer(modifier = Modifier.width(10.dp))
                            GlassButton(
                                text = "Next Episode (${nextEpCountdown}s)",
                                onClick = onNextEpisode,
                                icon = Icons.Rounded.SkipNext,
                                style = GlassButtonStyle.Primary
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Slider(
                        value = session.progressFraction,
                        onValueChange = { frac ->
                            val target = (frac * session.durationMs).toLong()
                            playerController.seekTo(target)
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = config.accentPrimary,
                            activeTrackColor = config.accentPrimary,
                            inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatDurationMs(session.positionMs),
                            style = TabularStyle.copy(color = TextPrimary)
                        )
                        Text(
                            text = buildList {
                                add(session.activeStream?.provider?.uppercase() ?: "TRACKER")
                                val realRes = session.actualQualityLabel.ifBlank { session.activeStream?.quality ?: "Auto" }
                                add(realRes)
                                add("${session.streams.size} sources")
                                add("${session.playbackSpeed}x")
                            }.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                        Text(
                            text = formatDurationMs(session.durationMs),
                            style = TabularStyle.copy(color = TextPrimary)
                        )
                    }
                }
            }
        }
    }

    // In-Player Settings Sheets
    when (activeSheet) {
        PlayerSheetType.SERVERS -> {
            val indexedFiltered = remember(session.streams, session.qualityFilter) {
                session.streams.mapIndexed { idx, s -> idx to s }.filter { (_, s) ->
                    session.qualityFilter == "All" || s.qualityBucket == session.qualityFilter
                }
            }
            val serverGroups = remember(indexedFiltered) {
                indexedFiltered.map { it.second }.groupByServer()
            }
            val indexByUrl = remember(session.streams) {
                session.streams.mapIndexed { idx, s -> s.url to idx }.toMap()
            }
            val failedUrls = remember(session.streams, session.failedStreamIndices) {
                session.failedStreamIndices.mapNotNull { session.streams.getOrNull(it)?.url }.toSet()
            }
            GlassBottomSheet(onDismiss = { activeSheet = PlayerSheetType.NONE }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Sources & Servers", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                        Text(
                            text = if (session.isStillSearchingProviders) {
                                "${serverGroups.size} servers · ${session.streams.size} verified · searching..."
                            } else {
                                "${serverGroups.size} servers · ${indexedFiltered.size} of ${session.streams.size} verified"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    GlassButton(
                        text = "Refresh All",
                        icon = Icons.Rounded.Refresh,
                        style = GlassButtonStyle.Secondary,
                        onClick = { playerController.retryResolution(null) }
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text("Quality Filter", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Spacer(modifier = Modifier.height(6.dp))
                val qualityBuckets = listOf("All", "4K", "1080p", "720p", "480p", "360p")
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(qualityBuckets) { bucket ->
                        val count = if (bucket == "All") {
                            session.streams.size
                        } else {
                            session.streams.count { it.qualityBucket == bucket }
                        }
                        if (bucket == "All" || count > 0 || session.qualityFilter == bucket) {
                            GlassChip(
                                label = if (count > 0) "$bucket ($count)" else bucket,
                                selected = session.qualityFilter == bucket,
                                onClick = { playerController.setQualityFilter(bucket) },
                                modifier = Modifier.testTag("player_quality_filter_$bucket")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text("Servers (Pick Quality & Language Before Switching)", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Spacer(modifier = Modifier.height(8.dp))
                if (session.streams.isEmpty()) {
                    GlassCard(variant = GlassVariant.Thin, radius = GlassRadius.Small) {
                        Text(
                            text = if (session.isStillSearchingProviders || session.isResolvingStreams) {
                                "Verifying live streams across providers..."
                            } else {
                                "No verified streams returned yet. Tap Refresh All to search again."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                } else if (serverGroups.isEmpty()) {
                    GlassCard(variant = GlassVariant.Thin, radius = GlassRadius.Small) {
                        Text(
                            text = "No ${session.qualityFilter} sources found for this title. Tap All above to view every resolution.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(serverGroups, key = { it.providerId }) { group ->
                            ServerStreamGroupCard(
                                group = group,
                                activeStreamUrl = session.activeStream?.url,
                                failedUrls = failedUrls,
                                initialQuality = session.qualityFilter.takeIf { it != "All" },
                                onPlayStream = { stream, pickedLang ->
                                    val originalIndex = indexByUrl[stream.url] ?: return@ServerStreamGroupCard
                                    playerController.switchStream(
                                        index = originalIndex,
                                        preservePosition = true,
                                        userPinned = true,
                                        pinnedLanguage = pickedLang,
                                        preservePlayState = true
                                    )
                                    activeSheet = PlayerSheetType.NONE
                                },
                                modifier = Modifier.testTag("player_server_group_${group.providerId}")
                            )
                        }
                    }
                }
            }
        }
        PlayerSheetType.AUDIO_SUBS -> {
            val audioChoices = remember(session.audioTracks, session.streams, session.activeStreamIndex, session.failedStreamIndices) {
                session.audioChoices
            }
            val subtitleChoices = remember(session.subtitleTracks, session.externalSubtitles, session.selectedExternalSubUrl, session.activeStream) {
                session.subtitleChoices
            }

            var stagedAudio by remember(audioChoices) {
                mutableStateOf<AudioChoice?>(audioChoices.firstOrNull { it.isSelected } ?: audioChoices.firstOrNull())
            }
            var stagedSubtitle by remember(subtitleChoices) {
                mutableStateOf<SubtitleChoice?>(subtitleChoices.firstOrNull { it.isSelected })
            }
            var stagedSubsDisabled by remember(subtitleChoices) {
                mutableStateOf(subtitleChoices.none { it.isSelected })
            }
            var stagedFontSize by remember(settings.subtitleFontSizeSp) {
                mutableFloatStateOf(settings.subtitleFontSizeSp)
            }
            var stagedBgOpacity by remember(settings.subtitleBgOpacity) {
                mutableFloatStateOf(settings.subtitleBgOpacity)
            }

            GlassBottomSheet(onDismiss = { activeSheet = PlayerSheetType.NONE }) {
                Text("Audio & Subtitles", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                Spacer(modifier = Modifier.height(12.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text(
                            text = "Audio (${audioChoices.size.coerceAtLeast(1)})",
                            style = MaterialTheme.typography.titleMedium,
                            color = config.accentPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        if (audioChoices.isEmpty()) {
                            GlassCard(variant = GlassVariant.Thin, radius = GlassRadius.Small, contentPadding = PaddingValues(12.dp)) {
                                Text(
                                    text = "Default Stream Audio",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextPrimary
                                )
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                audioChoices.forEach { choice ->
                                    val isChosen = stagedAudio?.id == choice.id
                                    GlassCard(
                                        variant = if (isChosen) GlassVariant.Tinted else GlassVariant.Interactive,
                                        radius = GlassRadius.Small,
                                        tintColor = if (isChosen) config.accentPrimary else null,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                        onClick = { stagedAudio = choice },
                                        modifier = Modifier.testTag("audio_choice_${choice.id}")
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(choice.label, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                                choice.subLabel?.takeIf { it.isNotBlank() }?.let { sub ->
                                                    Text(sub, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                                }
                                            }
                                            if (isChosen) {
                                                Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = StatusSuccess)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Subtitles (${subtitleChoices.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = config.accentPrimary
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            GlassCard(
                                variant = if (stagedSubsDisabled) GlassVariant.Tinted else GlassVariant.Interactive,
                                radius = GlassRadius.Small,
                                tintColor = if (stagedSubsDisabled) config.accentPrimary else null,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                onClick = {
                                    stagedSubsDisabled = true
                                    stagedSubtitle = null
                                },
                                modifier = Modifier.testTag("subtitle_choice_off")
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("None / Off", style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                    if (stagedSubsDisabled) {
                                        Icon(Icons.Rounded.Check, contentDescription = "Off", tint = StatusSuccess)
                                    }
                                }
                            }
                            subtitleChoices.forEach { sub ->
                                val isChosen = !stagedSubsDisabled && stagedSubtitle?.id == sub.id
                                GlassCard(
                                    variant = if (isChosen) GlassVariant.Tinted else GlassVariant.Interactive,
                                    radius = GlassRadius.Small,
                                    tintColor = if (isChosen) config.accentPrimary else null,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                    onClick = {
                                        stagedSubsDisabled = false
                                        stagedSubtitle = sub
                                    },
                                    modifier = Modifier.testTag("subtitle_choice_${sub.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(sub.label, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                                            sub.subLabel?.takeIf { it.isNotBlank() }?.let { meta ->
                                                Text(meta, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                            }
                                        }
                                        if (isChosen) {
                                            Icon(Icons.Rounded.Check, contentDescription = "Selected", tint = StatusSuccess)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("Subtitle Size: ${stagedFontSize.toInt()}sp", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                        Slider(
                            value = stagedFontSize,
                            onValueChange = { stagedFontSize = it },
                            valueRange = 12f..30f
                        )
                        Text("Backdrop Opacity: ${(stagedBgOpacity * 100).toInt()}%", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                        Slider(
                            value = stagedBgOpacity,
                            onValueChange = { stagedBgOpacity = it },
                            valueRange = 0f..0.95f
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    GlassButton(
                        text = "Cancel",
                        style = GlassButtonStyle.Secondary,
                        onClick = { activeSheet = PlayerSheetType.NONE },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("audio_subs_cancel_button")
                    )
                    GlassButton(
                        text = "Apply",
                        style = GlassButtonStyle.Primary,
                        icon = Icons.Rounded.Check,
                        onClick = {
                            playerController.applyAudioAndSubtitleSelections(
                                audioChoice = stagedAudio,
                                subtitleChoice = stagedSubtitle,
                                disableSubtitles = stagedSubsDisabled
                            )
                            onUpdateSubtitlePrefs(stagedFontSize, stagedBgOpacity)
                            activeSheet = PlayerSheetType.NONE
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("audio_subs_apply_button")
                    )
                }
            }
        }
        PlayerSheetType.PLAYBACK -> {
            GlassBottomSheet(onDismiss = { activeSheet = PlayerSheetType.NONE }) {
                Text("Playback Settings", style = MaterialTheme.typography.titleLarge, color = TextPrimary)
                Spacer(modifier = Modifier.height(14.dp))
                Text("Playback Speed", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f)) { spd ->
                        GlassChip(
                            label = "${spd}x",
                            selected = session.playbackSpeed == spd,
                            onClick = { playerController.setPlaybackSpeed(spd) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text("Aspect Ratio", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlayerResizeMode.entries.forEach { mode ->
                        GlassChip(
                            label = mode.label,
                            selected = session.resizeMode == mode,
                            leadingIcon = Icons.Rounded.AspectRatio,
                            onClick = { playerController.setResizeMode(mode) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Auto-Play Next Episode", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                    Switch(
                        checked = settings.autoPlayNext,
                        onCheckedChange = onToggleAutoPlayNext
                    )
                }
            }
        }
        PlayerSheetType.EPISODES -> {
            GlassBottomSheet(onDismiss = { activeSheet = PlayerSheetType.NONE }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Episodes & Seasons",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "${session.title} · Season ${session.browsingSeasonNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    GlassButton(
                        text = "Mark Watched",
                        icon = Icons.Rounded.CheckCircle,
                        style = GlassButtonStyle.Secondary,
                        onClick = {
                            playerController.toggleCurrentEpisodeWatched()
                            activeSheet = PlayerSheetType.NONE
                        }
                    )
                }

                if (session.seasons.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(session.seasons, key = { it.seasonNumber }) { season ->
                            GlassChip(
                                label = season.name.ifBlank { "Season ${season.seasonNumber}" },
                                selected = season.seasonNumber == session.browsingSeasonNumber,
                                onClick = { playerController.selectPlayerSeason(season.seasonNumber) },
                                modifier = Modifier.testTag("player_season_chip_${season.seasonNumber}")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                val displayedEpisodes = if (session.browsingSeasonEpisodes.isNotEmpty()) {
                    session.browsingSeasonEpisodes
                } else {
                    session.seasonEpisodes
                }

                if (session.isLoadingEpisodes) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = config.accentPrimary)
                    }
                } else if (displayedEpisodes.isEmpty()) {
                    Text(
                        text = "No episode metadata loaded yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(displayedEpisodes, key = { "p_ep_${it.seasonNumber}_${it.episodeNumber}" }) { ep ->
                            val isCurrent = ep.seasonNumber == session.seasonNumber &&
                                ep.episodeNumber == session.episodeNumber
                            val watchEntity = session.episodeWatchMap["S${ep.seasonNumber}_E${ep.episodeNumber}"]
                            val epProgress = if (watchEntity != null && watchEntity.durationMs > 0L) {
                                (watchEntity.positionMs.toFloat() / watchEntity.durationMs.toFloat()).coerceIn(0f, 1f)
                            } else 0f

                            GlassCard(
                                variant = if (isCurrent) GlassVariant.Tinted else GlassVariant.Interactive,
                                radius = GlassRadius.Small,
                                tintColor = if (isCurrent) config.accentPrimary else null,
                                contentPadding = PaddingValues(10.dp),
                                onClick = {
                                    onSelectEpisode?.invoke(ep)
                                    activeSheet = PlayerSheetType.NONE
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("player_episode_S${ep.seasonNumber}_E${ep.episodeNumber}")
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(122.dp)
                                                .height(70.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(Color.White.copy(alpha = 0.08f))
                                        ) {
                                            AsyncImage(
                                                model = TmdbImages.still(ep.stillPath),
                                                contentDescription = ep.name,
                                                placeholder = painterResource(R.drawable.img_hero_fallback),
                                                error = painterResource(R.drawable.img_hero_fallback),
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Glass(
                                                variant = GlassVariant.Thin,
                                                radius = GlassRadius.Pill,
                                                contentPadding = PaddingValues(horizontal = 7.dp, vertical = 2.dp),
                                                modifier = Modifier
                                                    .align(Alignment.TopStart)
                                                    .padding(6.dp)
                                            ) {
                                                Text(
                                                    text = "E${ep.episodeNumber}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = TextPrimary
                                                )
                                            }
                                            if (epProgress > 0.02f) {
                                                LinearProgressIndicator(
                                                    progress = { epProgress },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(3.dp)
                                                        .align(Alignment.BottomCenter),
                                                    color = config.accentPrimary,
                                                    trackColor = Color.Black.copy(alpha = 0.45f)
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = ep.name.ifBlank { "Episode ${ep.episodeNumber}" },
                                                style = MaterialTheme.typography.titleMedium,
                                                color = TextPrimary,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val meta = buildList {
                                                ep.runtime?.let { add("${it}m") }
                                                ep.airDate?.takeIf { it.isNotBlank() }?.let { add(it) }
                                                if (ep.voteAverage > 0.0) {
                                                    add("★ ${String.format(Locale.US, "%.1f", ep.voteAverage)}")
                                                }
                                            }.joinToString(" · ")
                                            if (meta.isNotBlank()) {
                                                Text(
                                                    text = meta,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = TextSecondary,
                                                    modifier = Modifier.padding(top = 3.dp)
                                                )
                                            }
                                        }
                                        if (watchEntity?.watched == true) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "Watched",
                                                tint = StatusSuccess,
                                                modifier = Modifier.padding(end = 4.dp)
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Rounded.PlayArrow,
                                            contentDescription = "Play episode ${ep.episodeNumber}",
                                            tint = if (isCurrent) config.accentPrimary else TextSecondary
                                        )
                                    }
                                    if (ep.overview.isNotBlank()) {
                                        Text(
                                            text = ep.overview,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextSecondary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        PlayerSheetType.NONE -> Unit
    }
}

private fun formatDurationMs(ms: Long): String {
    val totalSeconds = (ms / 1000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
