package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.WatchProgressEntity
import com.example.data.model.MediaSummary
import com.example.data.model.ServerStreamGroup
import com.example.data.model.StreamItem
import com.example.data.model.TmdbImages
import com.example.data.model.groupByServer
import com.example.ui.glass.Glass
import com.example.ui.glass.GlassBottomSheet
import com.example.ui.glass.GlassCard
import com.example.ui.glass.GlassChip
import com.example.ui.glass.GlassRadius
import com.example.ui.glass.GlassSkeleton
import com.example.ui.glass.GlassVariant
import com.example.ui.theme.LocalGlassConfig
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = LocalGlassConfig.current.accentPrimary,
                modifier = Modifier
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
    }
}

@Composable
fun PosterCard(
    item: MediaSummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val posterUrl = TmdbImages.poster(item.posterPath)
    Column(
        modifier = modifier
            .width(136.dp)
            .testTag("poster_card_${item.id}")
    ) {
        Glass(
            variant = GlassVariant.Interactive,
            radius = GlassRadius.Small,
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = posterUrl,
                    contentDescription = item.displayTitle,
                    placeholder = painterResource(R.drawable.img_hero_fallback),
                    error = painterResource(R.drawable.img_hero_fallback),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                            )
                        )
                )
                if (item.voteAverage > 0.0) {
                    Glass(
                        variant = GlassVariant.Thin,
                        radius = GlassRadius.Pill,
                        contentPadding = PaddingValues(horizontal = 7.dp, vertical = 3.dp),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = StatusWarning,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = String.format(Locale.US, "%.1f", item.voteAverage),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextPrimary
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = item.displayTitle,
            style = MaterialTheme.typography.labelLarge,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (item.releaseYear.isNotBlank()) {
            Text(
                text = "${item.releaseYear} · ${item.resolvedMediaType.uppercase()}",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
fun ContinueWatchingCard(
    item: WatchProgressEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val config = LocalGlassConfig.current
    val imageUrl = TmdbImages.backdrop(item.backdropPath, "w780") ?: TmdbImages.poster(item.posterPath)
    val fraction = if (item.durationMs > 0L) {
        (item.positionMs.toFloat() / item.durationMs.toFloat()).coerceIn(0.02f, 1f)
    } else 0.15f

    GlassCard(
        modifier = modifier
            .width(236.dp)
            .testTag("continue_card_${item.tmdbId}"),
        variant = GlassVariant.Interactive,
        radius = GlassRadius.Medium,
        contentPadding = PaddingValues(0.dp),
        onClick = onClick
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp)
            ) {
                AsyncImage(
                    model = imageUrl,
                    contentDescription = item.title,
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
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                            )
                        )
                )
                Glass(
                    variant = GlassVariant.Tinted,
                    radius = GlassRadius.Pill,
                    tintColor = config.accentPrimary,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(44.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Resume ${item.title}",
                        tint = TextPrimary,
                        modifier = Modifier
                            .size(26.dp)
                            .align(Alignment.Center)
                    )
                }
                if (item.mediaType == "tv" && item.seasonNumber != null && item.episodeNumber != null) {
                    Glass(
                        variant = GlassVariant.Thin,
                        radius = GlassRadius.Pill,
                        contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = "S${item.seasonNumber} · E${item.episodeNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    }
                }
            }
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { fraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape),
                    color = config.accentPrimary,
                    trackColor = Color.White.copy(alpha = 0.14f)
                )
            }
        }
    }
}

@Composable
fun SkeletonPosterRow() {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(5) {
            Column(modifier = Modifier.width(136.dp)) {
                GlassSkeleton(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(2f / 3f),
                    cornerRadius = 20.dp
                )
                Spacer(modifier = Modifier.height(8.dp))
                GlassSkeleton(
                    modifier = Modifier
                        .fillMaxWidth(0.8f)
                        .height(14.dp),
                    cornerRadius = 8.dp
                )
            }
        }
    }
}

@Composable
fun SourcePickerSheet(
    title: String,
    streams: List<StreamItem>,
    isLoading: Boolean,
    errorMessage: String?,
    onSelectStream: (Int) -> Unit,
    onDownloadStream: ((StreamItem) -> Unit)? = null,
    onRetry: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val config = LocalGlassConfig.current
    var selectedQuality by remember { mutableStateOf("All") }
    val indexedFilteredStreams = remember(streams, selectedQuality) {
        streams.mapIndexed { idx, s -> idx to s }.filter { (_, s) ->
            selectedQuality == "All" || s.qualityBucket == selectedQuality
        }
    }

    val serverGroups = remember(indexedFilteredStreams) {
        indexedFilteredStreams.map { it.second }.groupByServer()
    }
    val originalIndexMap = remember(streams) {
        streams.mapIndexed { idx, s -> s.url to idx }.toMap()
    }

    GlassBottomSheet(onDismiss = onDismiss) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (isLoading && streams.isNotEmpty()) {
                        "${serverGroups.size} servers · ${streams.size} verified streams · searching..."
                    } else if (isLoading) {
                        "Verifying live streams across providers..."
                    } else {
                        "${serverGroups.size} servers · ${indexedFilteredStreams.size} of ${streams.size} streams"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(top = 4.dp, bottom = 8.dp)
                )
            }
            if (isLoading && streams.isNotEmpty()) {
                CircularProgressIndicator(
                    color = config.accentPrimary,
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp
                )
            }
        }

        if (streams.isNotEmpty()) {
            val qualityBuckets = listOf("All", "4K", "1080p", "720p", "480p", "360p")
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(bottom = 12.dp)
            ) {
                items(qualityBuckets) { bucket ->
                    val count = if (bucket == "All") streams.size else streams.count { it.qualityBucket == bucket }
                    if (bucket == "All" || count > 0) {
                        GlassChip(
                            label = if (bucket == "All") "All ($count)" else "$bucket ($count)",
                            selected = selectedQuality == bucket,
                            onClick = { selectedQuality = bucket },
                            modifier = Modifier.testTag("source_quality_filter_$bucket")
                        )
                    }
                }
            }
        }

        if (isLoading && streams.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 36.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = config.accentPrimary)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Resolving & verifying streams across providers...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            }
        } else if (!errorMessage.isNullOrBlank() && streams.isEmpty()) {
            GlassCard(variant = GlassVariant.Thin, radius = GlassRadius.Small) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = com.example.ui.theme.StatusError
                    )
                    if (onRetry != null) {
                        com.example.ui.glass.GlassButton(
                            text = "Retry",
                            onClick = onRetry,
                            style = com.example.ui.glass.GlassButtonStyle.Primary
                        )
                    }
                }
            }
        } else if (streams.isEmpty()) {
            GlassCard(variant = GlassVariant.Thin, radius = GlassRadius.Small) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "No verified streams returned for this title yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    if (onRetry != null) {
                        com.example.ui.glass.GlassButton(
                            text = "Retry",
                            onClick = onRetry,
                            style = com.example.ui.glass.GlassButtonStyle.Primary
                        )
                    }
                }
            }
        } else if (indexedFilteredStreams.isEmpty()) {
            GlassCard(variant = GlassVariant.Thin, radius = GlassRadius.Small) {
                Text(
                    text = "No $selectedQuality sources found. Select another resolution above.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(serverGroups, key = { it.providerId }) { group ->
                    ServerStreamGroupCard(
                        group = group,
                        activeStreamUrl = null,
                        failedUrls = emptySet(),
                        initialQuality = selectedQuality.takeIf { it != "All" },
                        onPlayStream = { stream, _ ->
                            val idx = originalIndexMap[stream.url] ?: 0
                            onSelectStream(idx)
                        },
                        onDownloadStream = if (onDownloadStream != null) {
                            { stream -> if (stream.isDownloadable) onDownloadStream(stream) }
                        } else null,
                        modifier = Modifier.testTag("server_group_${group.providerId}")
                    )
                }
            }
        }
    }
}

@Composable
fun ServerStreamGroupCard(
    group: ServerStreamGroup,
    activeStreamUrl: String?,
    failedUrls: Set<String>,
    initialQuality: String? = null,
    onPlayStream: (StreamItem, String?) -> Unit,
    onDownloadStream: ((StreamItem) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val config = LocalGlassConfig.current
    var chosenQuality by remember(group.providerId, group.qualities, initialQuality) {
        mutableStateOf(
            initialQuality?.takeIf { q -> group.qualities.any { it.equals(q, ignoreCase = true) } }
                ?: group.qualities.firstOrNull()
        )
    }
    var chosenLanguage by remember(group.providerId, group.languages) {
        mutableStateOf(group.languages.firstOrNull())
    }
    val matchedItem = remember(group, chosenQuality, chosenLanguage) {
        group.findBestMatch(chosenQuality, chosenLanguage)
    }
    val selectedStream = matchedItem?.stream ?: group.items.first().stream
    val isActive = activeStreamUrl != null && group.items.any { it.stream.url == activeStreamUrl }
    val allFailed = group.items.isNotEmpty() && group.items.all { it.stream.url in failedUrls }

    GlassCard(
        variant = if (isActive) GlassVariant.Tinted else GlassVariant.Interactive,
        radius = GlassRadius.Small,
        tintColor = when {
            isActive -> config.accentPrimary
            allFailed -> com.example.ui.theme.StatusError
            else -> null
        },
        contentPadding = PaddingValues(14.dp),
        onClick = { onPlayStream(selectedStream, chosenLanguage) },
        modifier = modifier.fillMaxWidth()
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            // Header row: server name + format/count + play/download actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Glass(
                        variant = GlassVariant.Tinted,
                        radius = GlassRadius.Pill,
                        tintColor = config.accentPrimary,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = group.displayName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = buildList {
                            add(selectedStream.type?.takeIf { it.isNotBlank() } ?: selectedStream.resolvedType.uppercase())
                            if (group.hasAdaptiveMultiTrack) add("Adaptive")
                            selectedStream.compactSizeBadge?.let { add(it) }
                            if (group.items.size > 1) add("${group.items.size} links")
                        }.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onDownloadStream != null && selectedStream.isDownloadable) {
                        IconButton(
                            onClick = { onDownloadStream(selectedStream) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = "Download ${group.displayName}",
                                tint = config.accentPrimary
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = if (isActive) "Playing" else "Play ${group.displayName}",
                        tint = if (isActive) StatusSuccess else config.accentPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            // Preserve original source header text verbatim (CloudStream style)
            Text(
                text = selectedStream.originalHeaderText,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            // Separate Quality chip row with aggregated summary badge
            if (group.qualities.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Qualities: ${group.qualities.joinToString(" • ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(group.qualities, key = { "${group.providerId}_q_$it" }) { q ->
                            GlassChip(
                                label = q,
                                selected = chosenQuality.equals(q, ignoreCase = true),
                                onClick = { chosenQuality = q },
                                modifier = Modifier.testTag("server_${group.providerId}_quality_$q")
                            )
                        }
                    }
                }
            }

            // Separate Language / Audio chip row with aggregated summary badge (preserving original casing like HINDI)
            if (group.languages.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Audio: ${group.languages.joinToString(" • ")}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(group.languages, key = { "${group.providerId}_l_$it" }) { lang ->
                            GlassChip(
                                label = lang,
                                selected = chosenLanguage.equals(lang, ignoreCase = true),
                                onClick = { chosenLanguage = lang },
                                modifier = Modifier.testTag("server_${group.providerId}_lang_$lang")
                            )
                        }
                    }
                }
            }

            val metaParts = buildList {
                selectedStream.codec?.takeIf { it.isNotBlank() }?.let { add(it) }
                if (!selectedStream.subtitles.isNullOrEmpty()) add("${selectedStream.subtitles.size} Subs")
                if (allFailed) add("Failed")
            }
            if (metaParts.isNotEmpty()) {
                Text(
                    text = metaParts.joinToString(" · "),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (allFailed) com.example.ui.theme.StatusError else TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun RichStreamSourceCard(
    stream: StreamItem,
    isActive: Boolean,
    isFailed: Boolean,
    onSelect: () -> Unit,
    onDownload: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val config = LocalGlassConfig.current
    GlassCard(
        variant = if (isActive) GlassVariant.Tinted else GlassVariant.Interactive,
        radius = GlassRadius.Small,
        tintColor = when {
            isActive -> config.accentPrimary
            isFailed -> com.example.ui.theme.StatusError
            else -> null
        },
        contentPadding = PaddingValues(14.dp),
        onClick = onSelect,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Glass(
                        variant = GlassVariant.Tinted,
                        radius = GlassRadius.Pill,
                        tintColor = config.accentPrimary,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = stream.resolvedProviderDisplay,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                    }
                    Glass(
                        variant = GlassVariant.Thin,
                        radius = GlassRadius.Pill,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.HighQuality,
                                contentDescription = null,
                                tint = StatusSuccess,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = stream.quality,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = TextPrimary
                            )
                        }
                    }
                    Glass(
                        variant = GlassVariant.Thin,
                        radius = GlassRadius.Pill,
                        contentPadding = PaddingValues(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = stream.type?.takeIf { it.isNotBlank() } ?: stream.resolvedType.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    stream.compactSizeBadge?.let { sz ->
                        Text(
                            text = sz,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            color = config.accentPrimary
                        )
                    }
                }

                Text(
                    text = stream.originalHeaderText,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                val headerText = stream.originalHeaderText
                val metaParts = buildList {
                    val srv = stream.serverName?.takeIf { it.isNotBlank() && it != headerText }
                    if (srv != null) add(srv)
                    stream.codec?.takeIf { it.isNotBlank() }?.let { add(it) }
                    stream.audioInfo?.takeIf { it.isNotBlank() }?.let { add(it) }
                    if (stream.languages.isNotEmpty()) {
                        add(stream.languages.joinToString(" · "))
                    }
                    if (!stream.subtitles.isNullOrEmpty()) {
                        add("${stream.subtitles.size} Subs")
                    }
                    if (isFailed) add("Failed")
                }
                if (metaParts.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (!stream.subtitles.isNullOrEmpty()) {
                            Icon(
                                imageVector = Icons.Rounded.Subtitles,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                        Text(
                            text = metaParts.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isFailed) com.example.ui.theme.StatusError else TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (onDownload != null) {
                IconButton(
                    onClick = onDownload,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = "Download ${stream.resolvedServerLabel}",
                        tint = config.accentPrimary
                    )
                }
            }
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = if (isActive) "Playing" else "Play source",
                tint = if (isActive) StatusSuccess else config.accentPrimary,
                modifier = Modifier.size(28.dp)
            )
        }
    }
}
