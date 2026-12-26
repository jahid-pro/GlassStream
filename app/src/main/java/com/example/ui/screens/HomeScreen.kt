package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.WatchProgressEntity
import com.example.data.model.MediaSummary
import com.example.data.model.TmdbImages
import com.example.ui.components.ContinueWatchingCard
import com.example.ui.components.PosterCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.SkeletonPosterRow
import com.example.ui.glass.Glass
import com.example.ui.glass.GlassButton
import com.example.ui.glass.GlassButtonStyle
import com.example.ui.glass.GlassCard
import com.example.ui.glass.GlassChip
import com.example.ui.glass.GlassRadius
import com.example.ui.glass.GlassVariant
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalGlassConfig
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.HomeViewModel

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    viewModel: HomeViewModel,
    onOpenDetails: (Int, String) -> Unit,
    onInstantPlaySummary: (MediaSummary) -> Unit,
    onResumeItem: (WatchProgressEntity) -> Unit,
    onArtworkFocus: (String?) -> Unit,
    onScrollDirectionChanged: (Boolean) -> Unit, // true = scrolling down
    bottomInsetPadding: Int
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val config = LocalGlassConfig.current
    val listState = rememberLazyListState()

    var lastIndex by remember { mutableIntStateOf(0) }
    var lastOffset by remember { mutableIntStateOf(0) }
    val scrollSnapshot by remember {
        derivedStateOf { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
    }
    LaunchedEffect(scrollSnapshot) {
        val (idx, off) = scrollSnapshot
        val goingDown = idx > lastIndex || (idx == lastIndex && off > lastOffset + 18)
        val goingUp = idx < lastIndex || (idx == lastIndex && off < lastOffset - 18)
        if (goingDown) onScrollDirectionChanged(true)
        else if (goingUp) onScrollDirectionChanged(false)
        lastIndex = idx
        lastOffset = off
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = (bottomInsetPadding + 32).dp)
    ) {
        // Top header bar
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.statusBars)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "GlassStream",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "Liquid Glass Cinema",
                        style = MaterialTheme.typography.labelSmall,
                        color = config.accentPrimary
                    )
                }
                GlassButton(
                    text = "",
                    onClick = { viewModel.refresh() },
                    style = GlassButtonStyle.Icon,
                    icon = Icons.Rounded.Refresh,
                    modifier = Modifier.testTag("home_refresh_button")
                )
            }
        }

        if (state.tmdbKeyMissing) {
            item {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    variant = GlassVariant.Tinted,
                    tintColor = config.accentPrimary
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = null,
                                tint = config.accentPrimary
                            )
                            Text(
                                text = strings.tmdbKeyMissingTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                        }
                        Text(
                            text = "Add TMDB_API_KEY in the AI Studio Secrets panel, then tap Refresh.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        GlassButton(
                            text = "Refresh Catalog",
                            onClick = { viewModel.refresh() },
                            modifier = Modifier.testTag("refresh_from_banner")
                        )
                    }
                }
            }
        } else if (!state.errorMessage.isNullOrBlank() && state.heroItems.isEmpty()) {
            item {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    variant = GlassVariant.Thin
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = state.errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = com.example.ui.theme.StatusError
                        )
                        GlassButton(text = "Retry", onClick = { viewModel.refresh() })
                    }
                }
            }
        }

        // Hero Carousel
        if (state.heroItems.isNotEmpty()) {
            item {
                val pagerState = rememberPagerState(pageCount = { state.heroItems.size })
                LaunchedEffect(pagerState.currentPage, state.heroItems) {
                    val item = state.heroItems.getOrNull(pagerState.currentPage)
                    onArtworkFocus(TmdbImages.backdrop(item?.backdropPath, "w780"))
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalPager(
                        state = pagerState,
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        pageSpacing = 14.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(380.dp)
                    ) { page ->
                        val item = state.heroItems[page]
                        HeroBannerCard(
                            item = item,
                            playLabel = strings.playNow,
                            myListLabel = strings.myList,
                            onPlay = { onInstantPlaySummary(item) },
                            onDetails = { onOpenDetails(item.id, item.resolvedMediaType) },
                            parallaxOffset = (pagerState.currentPage - page) + pagerState.currentPageOffsetFraction
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        repeat(state.heroItems.size) { index ->
                            val active = index == pagerState.currentPage
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 3.dp)
                                    .height(5.dp)
                                    .width(if (active) 20.dp else 6.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (active) config.accentPrimary else Color.White.copy(alpha = 0.25f)
                                    )
                            )
                        }
                    }
                }
            }
        } else if (state.isLoading) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                    com.example.ui.glass.GlassSkeleton(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .height(340.dp),
                        cornerRadius = 28.dp
                    )
                    SkeletonPosterRow()
                    SkeletonPosterRow()
                }
            }
        }

        // Continue Watching
        if (state.continueWatching.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(22.dp))
                SectionHeader(title = strings.continueWatching)
                Spacer(modifier = Modifier.height(12.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(state.continueWatching, key = { it.key }) { progress ->
                        ContinueWatchingCard(
                            item = progress,
                            onClick = { onResumeItem(progress) }
                        )
                    }
                }
            }
        }

        // Trending
        if (state.trending.isNotEmpty()) {
            item {
                MediaSectionRow(
                    title = strings.trendingNow,
                    items = state.trending,
                    onItemClick = onOpenDetails
                )
            }
        }

        // Popular Movies
        if (state.popularMovies.isNotEmpty()) {
            item {
                MediaSectionRow(
                    title = strings.popularMovies,
                    items = state.popularMovies,
                    onItemClick = onOpenDetails
                )
            }
        }

        // Popular TV & Cartoons
        if (state.popularTvAndCartoons.isNotEmpty()) {
            item {
                MediaSectionRow(
                    title = strings.popularTvCartoons,
                    items = state.popularTvAndCartoons,
                    onItemClick = onOpenDetails
                )
            }
        }

        // Because You Watched
        if (state.becauseYouWatched.isNotEmpty() && !state.becauseYouWatchedTitle.isNullOrBlank()) {
            item {
                MediaSectionRow(
                    title = "${strings.becauseYouWatched} ${state.becauseYouWatchedTitle}",
                    items = state.becauseYouWatched,
                    onItemClick = onOpenDetails
                )
            }
        }

        // Top Rated
        if (state.topRated.isNotEmpty()) {
            item {
                MediaSectionRow(
                    title = strings.topRated,
                    items = state.topRated,
                    onItemClick = onOpenDetails
                )
            }
        }

        // By Genre
        if (state.genres.isNotEmpty()) {
            item {
                Spacer(modifier = Modifier.height(24.dp))
                SectionHeader(title = strings.browseByGenre)
                Spacer(modifier = Modifier.height(10.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.genres.take(15), key = { it.id }) { genre ->
                        GlassChip(
                            label = genre.name,
                            selected = genre.id == state.selectedGenreId,
                            onClick = { viewModel.selectGenre(genre.id) }
                        )
                    }
                }
                if (state.genreItems.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(state.genreItems, key = { "genre_${it.id}" }) { item ->
                            PosterCard(
                                item = item,
                                onClick = { onOpenDetails(item.id, item.resolvedMediaType) }
                            )
                        }
                    }
                }
            }
        }

        // New & Upcoming
        if (state.upcoming.isNotEmpty()) {
            item {
                MediaSectionRow(
                    title = strings.newAndUpcoming,
                    items = state.upcoming,
                    onItemClick = onOpenDetails
                )
            }
        }
    }
}

@Composable
private fun HeroBannerCard(
    item: MediaSummary,
    playLabel: String,
    myListLabel: String,
    onPlay: () -> Unit,
    onDetails: () -> Unit,
    parallaxOffset: Float
) {
    val backdropUrl = TmdbImages.backdrop(item.backdropPath) ?: TmdbImages.poster(item.posterPath)
    Glass(
        variant = GlassVariant.Interactive,
        radius = GlassRadius.Large,
        onClick = onDetails,
        modifier = Modifier
            .fillMaxSize()
            .testTag("hero_card_${item.id}")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = backdropUrl,
                contentDescription = item.displayTitle,
                placeholder = painterResource(R.drawable.img_hero_fallback),
                error = painterResource(R.drawable.img_hero_fallback),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        translationX = parallaxOffset * -45f
                        scaleX = 1.08f
                        scaleY = 1.08f
                    }
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                ObsidianVoid.copy(alpha = 0.35f),
                                ObsidianVoid.copy(alpha = 0.92f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Glass(
                        variant = GlassVariant.Thin,
                        radius = GlassRadius.Pill,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = item.resolvedMediaType.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    }
                    if (item.voteAverage > 0.0) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = StatusWarning,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = String.format(java.util.Locale.US, "%.1f", item.voteAverage),
                                style = MaterialTheme.typography.labelLarge,
                                color = TextPrimary
                            )
                        }
                    }
                    if (item.releaseYear.isNotBlank()) {
                        Text(
                            text = item.releaseYear,
                            style = MaterialTheme.typography.labelLarge,
                            color = TextSecondary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = item.displayTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (item.overview.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = item.overview,
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassButton(
                        text = playLabel,
                        onClick = onPlay,
                        style = GlassButtonStyle.Primary,
                        icon = Icons.Rounded.PlayArrow,
                        modifier = Modifier.testTag("hero_play_${item.id}")
                    )
                    GlassButton(
                        text = myListLabel,
                        onClick = onDetails,
                        style = GlassButtonStyle.Secondary,
                        icon = Icons.Rounded.Add
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaSectionRow(
    title: String,
    items: List<MediaSummary>,
    onItemClick: (Int, String) -> Unit
) {
    Spacer(modifier = Modifier.height(24.dp))
    SectionHeader(title = title)
    Spacer(modifier = Modifier.height(12.dp))
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(items, key = { "${title}_${it.resolvedMediaType}_${it.id}" }) { item ->
            PosterCard(
                item = item,
                onClick = { onItemClick(item.id, item.resolvedMediaType) }
            )
        }
    }
}
