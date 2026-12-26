package com.example.ui.player

import android.content.res.Configuration
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.TmdbImages
import com.example.player.PlayerController
import com.example.player.PlaybackSession
import com.example.ui.theme.LocalGlassConfig
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Draggable floating Nuvio-style video Mini Player backed by the single shared ExoPlayer instance
 * inside [PlayerController], preserving exact playback position across full-screen transitions
 * and adapting cleanly across portrait and landscape orientations.
 */
@OptIn(UnstableApi::class)
@Composable
fun FloatingMiniPlayer(
    playerController: PlayerController,
    session: PlaybackSession,
    bottomReservedDp: Float,
    onExpand: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activePlayer by playerController.playerFlow.collectAsStateWithLifecycle()
    val glassConfig = LocalGlassConfig.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val aspectRatio = remember(session.actualVideoWidth, session.actualVideoHeight) {
        if (session.actualVideoWidth > 0 && session.actualVideoHeight > 0) {
            (session.actualVideoWidth.toFloat() / session.actualVideoHeight.toFloat())
                .coerceIn(1.33f, 2.2f)
        } else {
            16f / 9f
        }
    }

    val statusTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BoxWithConstraints(
        modifier = modifier.fillMaxSize()
    ) {
        val marginPx = with(density) { 12.dp.toPx() }
        val maxMiniWidth = if (isLandscape || maxWidth >= 720.dp) 256.dp else 212.dp
        val miniWidth = minOf(maxMiniWidth, (maxWidth - 24.dp).coerceAtLeast(160.dp))
        val miniVideoHeight = miniWidth / aspectRatio
        val miniBarHeight = 40.dp
        val totalMiniHeight = miniVideoHeight + miniBarHeight

        val maxWidthPx = with(density) { maxWidth.toPx() }
        val maxHeightPx = with(density) { maxHeight.toPx() }
        val miniWidthPx = with(density) { miniWidth.toPx() }
        val miniHeightPx = with(density) { totalMiniHeight.toPx() }
        val topBoundPx = with(density) { statusTopDp.toPx() } + marginPx
        val bottomInsetPx = with(density) {
            maxOf(navBottomDp.toPx(), bottomReservedDp.dp.toPx())
        } + marginPx

        val minX = marginPx
        val maxX = (maxWidthPx - miniWidthPx - marginPx).coerceAtLeast(minX)
        val minY = topBoundPx
        val maxY = (maxHeightPx - miniHeightPx - bottomInsetPx).coerceAtLeast(minY)

        val offsetX = remember { Animatable(maxX) }
        val offsetY = remember { Animatable(maxY) }
        var hasUserDragged by remember { mutableStateOf(false) }

        // Keep Mini Player strictly inside bounds on rotation / window resize
        LaunchedEffect(minX, maxX, minY, maxY, hasUserDragged) {
            if (!hasUserDragged) {
                offsetX.snapTo(maxX)
                offsetY.snapTo(maxY)
            } else {
                offsetX.snapTo(offsetX.value.coerceIn(minX, maxX))
                offsetY.snapTo(offsetY.value.coerceIn(minY, maxY))
            }
        }

        val shape = RoundedCornerShape(16.dp)
        val backdropUrl = remember(session.backdropPath, session.posterPath) {
            TmdbImages.backdrop(session.backdropPath) ?: TmdbImages.poster(session.posterPath)
        }

        Column(
            modifier = Modifier
                .offset { IntOffset(offsetX.value.roundToInt(), offsetY.value.roundToInt()) }
                .width(miniWidth)
                .shadow(elevation = 16.dp, shape = shape, clip = false)
                .clip(shape)
                .background(Color(0xF00B1020))
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.28f),
                            glassConfig.accentPrimary.copy(alpha = 0.32f),
                            Color.White.copy(alpha = 0.10f)
                        )
                    ),
                    shape = shape
                )
                .pointerInput(minX, maxX, minY, maxY) {
                    detectDragGestures(
                        onDrag = { change, dragAmount ->
                            change.consume()
                            hasUserDragged = true
                            scope.launch {
                                offsetX.snapTo((offsetX.value + dragAmount.x).coerceIn(minX, maxX))
                                offsetY.snapTo((offsetY.value + dragAmount.y).coerceIn(minY, maxY))
                            }
                        },
                        onDragEnd = {
                            val snapTargetX = if (offsetX.value + miniWidthPx / 2f < maxWidthPx / 2f) {
                                minX
                            } else {
                                maxX
                            }
                            scope.launch {
                                offsetX.animateTo(
                                    targetValue = snapTargetX,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                )
                            }
                        }
                    )
                }
                .clickable(onClick = onExpand)
                .testTag("mini_player_container")
        ) {
            // Live video viewport
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(miniVideoHeight)
                    .background(Color.Black)
            ) {
                if (!backdropUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = backdropUrl,
                        contentDescription = session.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (activePlayer != null) {
                    val livePlayer = activePlayer!!
                    val shouldKeepScreenOn = session.hasActiveMedia &&
                        session.errorMessage == null &&
                        !session.episodeEnded &&
                        (session.isPlaying || session.isBuffering)
                    AndroidView(
                        factory = { ctx ->
                            (LayoutInflater.from(ctx).inflate(R.layout.player_texture_view, null, false) as PlayerView).apply {
                                useController = false
                                keepScreenOn = shouldKeepScreenOn
                                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                this.player = livePlayer
                            }
                        },
                        update = { pv ->
                            if (pv.player !== livePlayer) {
                                pv.player = livePlayer
                            }
                            if (pv.keepScreenOn != shouldKeepScreenOn) {
                                pv.keepScreenOn = shouldKeepScreenOn
                            }
                        },
                        onRelease = { pv ->
                            pv.keepScreenOn = false
                            pv.player = null
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                if (session.isBuffering || session.isResolvingStreams) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.35f)),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = glassConfig.accentPrimary,
                            strokeWidth = 2.5.dp
                        )
                    }
                }

                // Subtle top scrim for close + expand buttons
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)
                            )
                        )
                )

                // Top corner controls: Expand & Close
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                            .clickable(onClick = onExpand)
                            .testTag("mini_player_expand"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = "Expand to full screen",
                            tint = TextPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                            .clickable(onClick = onClose)
                            .testTag("mini_player_close"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close mini player",
                            tint = TextPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // Progress hairline
                LinearProgressIndicator(
                    progress = { session.progressFraction },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(2.5.dp),
                    color = glassConfig.accentPrimary,
                    trackColor = Color.White.copy(alpha = 0.22f)
                )
            }

            // Compact bottom info & Play/Pause bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(miniBarHeight)
                    .padding(start = 10.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = session.title.ifBlank { "Now Playing" },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = session.subtitleLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(glassConfig.accentPrimary.copy(alpha = 0.20f))
                        .clickable { playerController.togglePlayPause() }
                        .testTag("mini_player_toggle"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (session.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (session.isPlaying) "Pause" else "Play",
                        tint = TextPrimary,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}
