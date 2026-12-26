package com.example.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.DownloadEntity
import com.example.data.model.TmdbImages
import com.example.data.repository.DownloadRepository
import com.example.data.repository.DownloadStatus
import com.example.ui.glass.GlassCard
import com.example.ui.glass.GlassRadius
import com.example.ui.glass.GlassVariant
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalGlassConfig
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.util.Locale

@Composable
fun DownloadsScreen(
    profileId: String,
    wifiOnly: Boolean,
    onToggleWifiOnly: (Boolean) -> Unit,
    downloadRepository: DownloadRepository,
    onPlayOffline: (DownloadEntity) -> Unit,
    bottomInsetPadding: Int
) {
    val strings = LocalAppStrings.current
    val config = LocalGlassConfig.current
    val downloads by downloadRepository.observeDownloads(profileId).collectAsStateWithLifecycle(initialValue = emptyList())
    val totalMb = downloads.sumOf { it.downloadedBytes } / (1024f * 1024f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 20.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(strings.navDownloads, style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                Text(
                    text = String.format(Locale.US, "%.1f MB stored offline", totalMb),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Wi-Fi", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Spacer(modifier = Modifier.width(6.dp))
                Switch(checked = wifiOnly, onCheckedChange = onToggleWifiOnly)
            }
        }
        Spacer(modifier = Modifier.height(16.dp))

        if (downloads.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = bottomInsetPadding.dp),
                contentAlignment = Alignment.Center
            ) {
                GlassCard(variant = GlassVariant.Thin, radius = GlassRadius.Medium) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DownloadDone,
                            contentDescription = null,
                            tint = config.accentPrimary,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = strings.emptyDownloadsTip,
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = (bottomInsetPadding + 32).dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(downloads, key = { it.id }) { item ->
                    val progress = if (item.totalBytes > 0L) {
                        (item.downloadedBytes.toFloat() / item.totalBytes.toFloat()).coerceIn(0f, 1f)
                    } else 0f

                    GlassCard(
                        variant = GlassVariant.Interactive,
                        radius = GlassRadius.Small,
                        contentPadding = PaddingValues(12.dp),
                        onClick = {
                            if (item.status == DownloadStatus.COMPLETED) {
                                onPlayOffline(item)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("download_item_${item.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = TmdbImages.poster(item.posterPath),
                                contentDescription = item.title,
                                placeholder = painterResource(R.drawable.img_hero_fallback),
                                error = painterResource(R.drawable.img_hero_fallback),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp, 80.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.subtitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val statusColor = when (item.status) {
                                    DownloadStatus.COMPLETED -> StatusSuccess
                                    DownloadStatus.FAILED -> StatusError
                                    else -> config.accentPrimary
                                }
                                Text(
                                    text = "${item.status} · ${item.quality}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = statusColor,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }

                            when (item.status) {
                                DownloadStatus.DOWNLOADING -> {
                                    Box(contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(
                                            progress = { progress },
                                            color = config.accentPrimary,
                                            modifier = Modifier.size(40.dp)
                                        )
                                        IconButton(
                                            onClick = { downloadRepository.pauseDownload(item.id) },
                                            modifier = Modifier.size(40.dp)
                                        ) {
                                            Icon(Icons.Rounded.Pause, contentDescription = "Pause", tint = TextPrimary)
                                        }
                                    }
                                }
                                DownloadStatus.PAUSED, DownloadStatus.FAILED, DownloadStatus.QUEUED -> {
                                    IconButton(
                                        onClick = { downloadRepository.resumeDownload(item.id) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume download", tint = config.accentPrimary)
                                    }
                                }
                                DownloadStatus.COMPLETED -> {
                                    IconButton(
                                        onClick = { onPlayOffline(item) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = "Play offline", tint = StatusSuccess)
                                    }
                                }
                            }

                            IconButton(
                                onClick = { downloadRepository.deleteDownload(item.id) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete download", tint = TextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}
