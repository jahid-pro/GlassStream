package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.EpisodeWatchEntity
import com.example.data.remote.TrailerStreamResult
import com.example.data.model.CastMember
import com.example.data.model.Episode
import com.example.data.model.MediaDetails
import com.example.data.model.StreamItem
import com.example.data.model.TmdbImages
import com.example.ui.components.PosterCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SourcePickerSheet
import com.example.ui.glass.Glass
import com.example.ui.glass.GlassButton
import com.example.ui.glass.GlassButtonStyle
import com.example.ui.glass.GlassCard
import com.example.ui.glass.GlassChip
import com.example.ui.glass.GlassIconButton
import com.example.ui.glass.GlassRadius
import com.example.ui.glass.GlassVariant
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalGlassConfig
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.DetailsViewModel
import java.util.Locale

@Composable
fun DetailsScreen(
    tmdbId: Int,
    mediaType: String,
    viewModel: DetailsViewModel,
    onBack: () -> Unit,
    onOpenDetails: (Int, String) -> Unit,
    onOpenPerson: (Int) -> Unit,
    onInstantPlay: (
        details: MediaDetails,
        season: Int?,
        episode: Episode?,
        seasonEpisodes: List<Episode>,
        resumeMs: Long
    ) -> Unit,
    onStartPlayback: (
        details: MediaDetails,
        streams: List<StreamItem>,
        streamIndex: Int,
        season: Int?,
        episode: Episode?,
        seasonEpisodes: List<Episode>,
        resumeMs: Long
    ) -> Unit,
    onPauseBackgroundAudio: () -> Unit = {},
    onArtworkFocus: (String?) -> Unit,
    onShowToast: (String) -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val config = LocalGlassConfig.current
    val context = LocalContext.current

    var showSourceSheet by remember { mutableStateOf(false) }
    var showTrailerModal by remember { mutableStateOf(false) }

    LaunchedEffect(tmdbId, mediaType) {
        viewModel.load(tmdbId, mediaType)
    }

    LaunchedEffect(state.details?.backdropPath) {
        onArtworkFocus(TmdbImages.backdrop(state.details?.backdropPath, "w780"))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (state.isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = config.accentPrimary)
            }
        } else if (state.details == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = state.errorMessage ?: "Unable to load details.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(14.dp))
                GlassButton(text = "Go Back", onClick = onBack)
            }
        } else {
            val details = state.details!!
            val backdropUrl = TmdbImages.backdrop(details.backdropPath) ?: TmdbImages.poster(details.posterPath)
            val savedPos = state.showProgress?.positionMs ?: 0L

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 120.dp)
            ) {
                // Hero Backdrop Header
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(410.dp)
                    ) {
                        AsyncImage(
                            model = backdropUrl,
                            contentDescription = details.displayTitle,
                            placeholder = painterResource(R.drawable.img_hero_fallback),
                            error = painterResource(R.drawable.img_hero_fallback),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(
                                            ObsidianVoid.copy(alpha = 0.25f),
                                            ObsidianVoid.copy(alpha = 0.65f),
                                            ObsidianVoid
                                        )
                                    )
                                )
                        )
                        GlassIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            onClick = onBack,
                            modifier = Modifier
                                .windowInsetsPadding(WindowInsets.statusBars)
                                .padding(16.dp)
                                .align(Alignment.TopStart)
                                .testTag("details_back_button")
                        )

                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(horizontal = 20.dp, vertical = 16.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                details.certification?.let { cert ->
                                    Glass(
                                        variant = GlassVariant.Thin,
                                        radius = GlassRadius.Pill,
                                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 3.dp)
                                    ) {
                                        Text(cert, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                                    }
                                }
                                if (details.releaseYear.isNotBlank()) {
                                    Text(details.releaseYear, style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                                }
                                val runtimeMin = details.runtime ?: details.episodeRunTime.firstOrNull()
                                if (runtimeMin != null && runtimeMin > 0) {
                                    Text("· ${runtimeMin}m", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                                }
                                if (details.voteAverage > 0.0) {
                                    Icon(Icons.Rounded.Star, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(15.dp))
                                    Text(
                                        text = String.format(Locale.US, "%.1f", details.voteAverage),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TextPrimary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = details.displayTitle,
                                style = MaterialTheme.typography.displaySmall,
                                color = TextPrimary
                            )
                            if (!details.tagline.isNullOrBlank()) {
                                Text(
                                    text = details.tagline,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = config.accentPrimary,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                    }
                }

                // Genres + Actions
                item {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        if (details.genres.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(details.genres, key = { it.id }) { g ->
                                    Glass(
                                        variant = GlassVariant.Thin,
                                        radius = GlassRadius.Pill,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                    ) {
                                        Text(g.name, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                    }
                                }
                            }
                        }

                        // Primary Play / Resume + Sources row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val defaultSeason = if (mediaType == "tv") state.selectedSeasonNumber else null
                            val seasonEpisodes = state.seasonDetails?.episodes.orEmpty()
                            val defaultEp = if (mediaType == "tv") {
                                val targetNum = state.showProgress?.episodeNumber
                                seasonEpisodes.firstOrNull { it.episodeNumber == targetNum }
                                    ?: seasonEpisodes.firstOrNull()
                            } else null

                            GlassButton(
                                text = if (savedPos > 10_000L) strings.resume else strings.playNow,
                                onClick = {
                                    val epResume = if (mediaType == "tv" && defaultEp != null) {
                                        state.episodeProgressMap["S${defaultEp.seasonNumber}_E${defaultEp.episodeNumber}"]?.positionMs ?: 0L
                                    } else savedPos
                                    onInstantPlay(details, defaultSeason, defaultEp, seasonEpisodes, epResume)
                                },
                                style = GlassButtonStyle.Primary,
                                icon = Icons.Rounded.PlayArrow,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("details_play_button")
                            )

                            GlassButton(
                                text = strings.sources,
                                onClick = {
                                    viewModel.fetchStreamsFor(defaultSeason, defaultEp)
                                    showSourceSheet = true
                                },
                                style = GlassButtonStyle.Secondary,
                                icon = Icons.Rounded.CloudQueue,
                                modifier = Modifier.testTag("details_sources_button")
                            )
                        }

                        // Secondary actions: Trailer, Download, My List, Like, Share
                        val dlSeason = if (mediaType == "tv") state.selectedSeasonNumber else null
                        val dlEpisodes = state.seasonDetails?.episodes.orEmpty()
                        val dlEpisode = if (mediaType == "tv") {
                            val targetNum = state.showProgress?.episodeNumber
                            dlEpisodes.firstOrNull { it.episodeNumber == targetNum } ?: dlEpisodes.firstOrNull()
                        } else null

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            GlassButton(
                                text = strings.trailer,
                                onClick = {
                                    onPauseBackgroundAudio()
                                    viewModel.loadTrailer()
                                    showTrailerModal = true
                                },
                                style = GlassButtonStyle.Secondary,
                                icon = Icons.Rounded.Movie,
                                modifier = Modifier.testTag("details_trailer_button")
                            )
                            GlassIconButton(
                                icon = Icons.Rounded.Download,
                                contentDescription = "Download",
                                onClick = {
                                    viewModel.fetchStreamsFor(dlSeason, dlEpisode)
                                    showSourceSheet = true
                                },
                                tint = config.accentPrimary,
                                modifier = Modifier.testTag("details_download_button")
                            )
                            val inList = state.libraryEntry != null
                            GlassIconButton(
                                icon = if (inList) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                contentDescription = strings.myList,
                                onClick = {
                                    viewModel.toggleMyList()
                                    onShowToast(if (inList) "Removed from My List" else "Saved to My List")
                                },
                                tint = if (inList) config.accentPrimary else TextPrimary
                            )
                            val isLiked = state.libraryEntry?.liked == true
                            GlassIconButton(
                                icon = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                contentDescription = strings.liked,
                                onClick = { viewModel.toggleLike() },
                                tint = if (isLiked) com.example.ui.theme.StatusError else TextPrimary
                            )
                            GlassIconButton(
                                icon = Icons.Rounded.Share,
                                contentDescription = "Share",
                                onClick = {
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(
                                            Intent.EXTRA_TEXT,
                                            "Watch ${details.displayTitle} (${details.releaseYear}) — https://www.themoviedb.org/$mediaType/${details.id}"
                                        )
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, "Share via"))
                                }
                            )
                        }

                        if (details.overview.isNotBlank()) {
                            Text(
                                text = details.overview,
                                style = MaterialTheme.typography.bodyLarge,
                                color = TextSecondary
                            )
                        }

                        details.belongsToCollection?.let { col ->
                            GlassCard(variant = GlassVariant.Thin, radius = GlassRadius.Small) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(Icons.Rounded.Movie, contentDescription = null, tint = config.accentPrimary)
                                    Column {
                                        Text("Collection", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                                        Text(col.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                                    }
                                }
                            }
                        }
                    }
                }

                // TV Seasons & Episodes
                if (mediaType == "tv" && details.validSeasons.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(24.dp))
                        SectionHeader(title = strings.seasonsAndEpisodes)
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(details.validSeasons, key = { it.seasonNumber }) { season ->
                                GlassChip(
                                    label = season.name.ifBlank { "Season ${season.seasonNumber}" },
                                    selected = season.seasonNumber == state.selectedSeasonNumber,
                                    onClick = { viewModel.selectSeason(season.seasonNumber) },
                                    modifier = Modifier.testTag("season_chip_${season.seasonNumber}")
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    if (state.isSeasonLoading) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator(color = config.accentPrimary)
                            }
                        }
                    } else {
                        val episodes = state.seasonDetails?.episodes.orEmpty()
                        items(episodes, key = { "ep_${it.seasonNumber}_${it.episodeNumber}" }) { ep ->
                            val epProgress = state.episodeProgressMap["S${ep.seasonNumber}_E${ep.episodeNumber}"]
                            EpisodeCard(
                                episode = ep,
                                watchEntity = epProgress,
                                onPlay = {
                                    val epResume = epProgress?.positionMs ?: 0L
                                    onInstantPlay(details, ep.seasonNumber, ep, episodes, epResume)
                                },
                                onToggleWatched = {
                                    viewModel.toggleEpisodeWatched(ep.seasonNumber, ep.episodeNumber)
                                },
                                onDownload = {
                                    viewModel.fetchStreamsFor(ep.seasonNumber, ep)
                                    showSourceSheet = true
                                }
                            )
                        }
                    }
                }

                // Cast (Top 20)
                if (details.topCast.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(26.dp))
                        SectionHeader(title = strings.cast)
                        Spacer(modifier = Modifier.height(12.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(details.topCast, key = { it.id }) { member ->
                                CastCard(member = member, onClick = { onOpenPerson(member.id) })
                            }
                        }
                    }
                }

                // More Like This
                val similar = details.similar?.results.orEmpty()
                if (similar.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(26.dp))
                        SectionHeader(title = strings.moreLikeThis)
                        Spacer(modifier = Modifier.height(12.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(similar, key = { "sim_${it.id}" }) { sim ->
                                PosterCard(
                                    item = sim.copy(mediaType = mediaType),
                                    onClick = { onOpenDetails(sim.id, mediaType) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSourceSheet && state.details != null) {
        val details = state.details!!
        val ep = state.pendingEpisode
        val sheetTitle = if (ep != null) {
            "S${ep.seasonNumber} E${ep.episodeNumber} · ${ep.name}"
        } else {
            details.displayTitle
        }
        SourcePickerSheet(
            title = sheetTitle,
            streams = state.fetchedStreams,
            isLoading = state.isFetchingStreams,
            errorMessage = state.streamError,
            onSelectStream = { idx ->
                showSourceSheet = false
                val resumeMs = if (mediaType == "tv" && ep != null) {
                    state.episodeProgressMap["S${ep.seasonNumber}_E${ep.episodeNumber}"]?.positionMs ?: 0L
                } else {
                    state.showProgress?.positionMs ?: 0L
                }
                onStartPlayback(
                    details,
                    state.fetchedStreams,
                    idx,
                    state.pendingSeason,
                    ep,
                    state.seasonDetails?.episodes.orEmpty(),
                    resumeMs
                )
            },
            onDownloadStream = { stream ->
                viewModel.enqueueDownload(stream, state.pendingSeason, ep)
                onShowToast("Queued download: $sheetTitle")
                showSourceSheet = false
            },
            onRetry = {
                viewModel.fetchStreamsFor(state.pendingSeason, ep)
            },
            onDismiss = { showSourceSheet = false }
        )
    }

    if (showTrailerModal && state.details != null) {
        TrailerModalDialog(
            title = state.details!!.displayTitle,
            isLoading = state.isLoadingTrailer,
            trailerResult = state.trailerResult,
            errorMessage = state.trailerError,
            onRetry = { viewModel.loadTrailer() },
            onDismiss = {
                viewModel.clearTrailerState()
                showTrailerModal = false
            }
        )
    }
}

@Composable
private fun EpisodeCard(
    episode: Episode,
    watchEntity: EpisodeWatchEntity?,
    onPlay: () -> Unit,
    onToggleWatched: () -> Unit,
    onDownload: () -> Unit
) {
    val config = LocalGlassConfig.current
    val isWatched = watchEntity?.watched == true
    val progress = if (watchEntity != null && watchEntity.durationMs > 0L) {
        (watchEntity.positionMs.toFloat() / watchEntity.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    GlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp)
            .testTag("episode_card_S${episode.seasonNumber}_E${episode.episodeNumber}"),
        variant = GlassVariant.Interactive,
        radius = GlassRadius.Small,
        contentPadding = PaddingValues(12.dp),
        onClick = onPlay
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .width(126.dp)
                        .height(74.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                ) {
                    AsyncImage(
                        model = TmdbImages.still(episode.stillPath),
                        contentDescription = episode.name,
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
                            text = "E${episode.episodeNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    }
                    if (progress > 0.02f) {
                        LinearProgressIndicator(
                            progress = { progress },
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
                        text = episode.name.ifBlank { "Episode ${episode.episodeNumber}" },
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildList {
                        episode.runtime?.let { add("${it}m") }
                        episode.airDate?.takeIf { it.isNotBlank() }?.let { add(it) }
                        if (episode.voteAverage > 0.0) {
                            add("★ ${String.format(Locale.US, "%.1f", episode.voteAverage)}")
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
                IconButton(
                    onClick = onToggleWatched,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (isWatched) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = if (isWatched) "Watched" else "Mark watched",
                        tint = if (isWatched) StatusSuccess else TextSecondary
                    )
                }
                IconButton(
                    onClick = onDownload,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = "Download episode",
                        tint = config.accentPrimary
                    )
                }
            }
            if (episode.overview.isNotBlank()) {
                Text(
                    text = episode.overview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CastCard(
    member: CastMember,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(96.dp)
            .testTag("cast_card_${member.id}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Glass(
            variant = GlassVariant.Interactive,
            radius = GlassRadius.Pill,
            onClick = onClick,
            modifier = Modifier.size(82.dp)
        ) {
            if (member.profilePath.isNullOrBlank()) {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = member.name,
                    tint = TextSecondary,
                    modifier = Modifier
                        .size(34.dp)
                        .align(Alignment.Center)
                )
            } else {
                AsyncImage(
                    model = TmdbImages.profile(member.profilePath),
                    contentDescription = member.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = member.name,
            style = MaterialTheme.typography.labelLarge,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (!member.character.isNullOrBlank()) {
            Text(
                text = member.character,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun TrailerModalDialog(
    title: String,
    isLoading: Boolean,
    trailerResult: TrailerStreamResult?,
    errorMessage: String?,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val config = LocalGlassConfig.current

    var isPlaying by remember { mutableStateOf(false) }
    var isBuffering by remember { mutableStateOf(true) }
    var isMuted by remember { mutableStateOf(false) }
    var playerError by remember(trailerResult?.url) { mutableStateOf<String?>(null) }
    var positionMs by remember(trailerResult?.url) { mutableLongStateOf(0L) }
    var durationMs by remember(trailerResult?.url) { mutableLongStateOf(0L) }

    BackHandler {
        onDismiss()
    }

    val trailerPlayer = remember {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setUserAgent(
                "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
            )
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
            .build()
    }

    DisposableEffect(Unit) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                durationMs = trailerPlayer.duration.coerceAtLeast(0L)
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                playerError = "Trailer playback failed (${error.errorCodeName})."
            }
        }
        trailerPlayer.addListener(listener)
        onDispose {
            trailerPlayer.removeListener(listener)
            trailerPlayer.stop()
            trailerPlayer.clearMediaItems()
            trailerPlayer.release()
        }
    }

    LaunchedEffect(trailerResult?.url) {
        val res = trailerResult ?: return@LaunchedEffect
        playerError = null
        isBuffering = true
        val mediaItemBuilder = MediaItem.Builder().setUri(Uri.parse(res.url))
        if (res.isHls) {
            mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }
        trailerPlayer.setMediaItem(mediaItemBuilder.build())
        trailerPlayer.volume = if (isMuted) 0f else 1f
        trailerPlayer.prepare()
        trailerPlayer.play()
    }

    LaunchedEffect(trailerResult?.url) {
        if (trailerResult == null) return@LaunchedEffect
        while (true) {
            positionMs = trailerPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = trailerPlayer.duration.coerceAtLeast(0L)
            kotlinx.coroutines.delay(300L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.94f))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            )
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 16.dp, vertical = 16.dp)
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$title — Trailer",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    trailerResult?.matchedTitle?.takeIf { it.isNotBlank() }?.let { matched ->
                        Text(
                            text = matched,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("trailer_close_button")
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close trailer", tint = TextPrimary)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                if (trailerResult != null) {
                    AndroidView(
                        factory = { ctx ->
                            (LayoutInflater.from(ctx).inflate(R.layout.player_texture_view, null, false) as PlayerView).apply {
                                useController = false
                                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                player = trailerPlayer
                            }
                        },
                        update = { pv ->
                            if (pv.player !== trailerPlayer) {
                                pv.player = trailerPlayer
                            }
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("trailer_video_view")
                    )
                }

                when {
                    isLoading -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(color = config.accentPrimary)
                            Text(
                                text = "Resolving direct trailer stream...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }
                    errorMessage != null || playerError != null -> {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = playerError ?: errorMessage ?: "Trailer stream unavailable.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = com.example.ui.theme.StatusError
                            )
                            GlassButton(
                                text = "Retry Trailer",
                                icon = Icons.Rounded.Refresh,
                                style = GlassButtonStyle.Primary,
                                onClick = onRetry,
                                modifier = Modifier.testTag("trailer_retry_button")
                            )
                        }
                    }
                    isBuffering && !isPlaying -> {
                        CircularProgressIndicator(color = config.accentPrimary)
                    }
                }
            }

            if (trailerResult != null && playerError == null) {
                val fraction = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
                GlassCard(
                    variant = GlassVariant.Thin,
                    radius = GlassRadius.Small,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Slider(
                            value = fraction,
                            onValueChange = { frac ->
                                if (durationMs > 0L) {
                                    val target = (frac * durationMs).toLong()
                                    trailerPlayer.seekTo(target)
                                    positionMs = target
                                }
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                IconButton(
                                    onClick = {
                                        if (trailerPlayer.isPlaying) trailerPlayer.pause() else trailerPlayer.play()
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("trailer_play_pause_button")
                                ) {
                                    Icon(
                                        imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (isPlaying) "Pause trailer" else "Play trailer",
                                        tint = TextPrimary
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        isMuted = !isMuted
                                        trailerPlayer.volume = if (isMuted) 0f else 1f
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("trailer_mute_button")
                                ) {
                                    Icon(
                                        imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = if (isMuted) "Unmute trailer" else "Mute trailer",
                                        tint = TextPrimary
                                    )
                                }
                            }
                            Text(
                                text = "${formatTrailerMs(positionMs)} / ${formatTrailerMs(durationMs)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatTrailerMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
}
