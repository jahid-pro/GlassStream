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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.LibraryEntryEntity
import com.example.data.model.MediaSummary
import com.example.data.repository.LibraryStatus
import com.example.data.repository.WatchTrackerRepository
import com.example.ui.components.PosterCard
import com.example.ui.glass.GlassCard
import com.example.ui.glass.GlassIconButton
import com.example.ui.glass.GlassRadius
import com.example.ui.glass.GlassSegmented
import com.example.ui.glass.GlassVariant
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalGlassConfig
import com.example.ui.theme.StatusError
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.launch

@Composable
fun LibraryScreen(
    profileId: String,
    watchTracker: WatchTrackerRepository,
    onOpenDetails: (Int, String) -> Unit,
    bottomInsetPadding: Int
) {
    val strings = LocalAppStrings.current
    val config = LocalGlassConfig.current
    val scope = rememberCoroutineScope()
    val entries by watchTracker.observeLibrary(profileId).collectAsStateWithLifecycle(initialValue = emptyList())
    var selectedTab by remember { mutableIntStateOf(0) }
    var editMode by remember { mutableStateOf(false) }

    val filtered: List<LibraryEntryEntity> = when (selectedTab) {
        0 -> entries.filter { it.status == LibraryStatus.WATCHING }
        1 -> entries.filter { it.status == LibraryStatus.PLAN_TO_WATCH }
        2 -> entries.filter { it.status == LibraryStatus.COMPLETED }
        else -> entries.filter { it.liked }
    }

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
            Text(
                text = strings.navLibrary,
                style = MaterialTheme.typography.headlineMedium,
                color = TextPrimary
            )
            GlassIconButton(
                icon = Icons.Rounded.Edit,
                contentDescription = "Edit library",
                onClick = { editMode = !editMode },
                containerTint = if (editMode) config.accentPrimary else null,
                modifier = Modifier.testTag("library_edit_button")
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        GlassSegmented(
            options = listOf(strings.watching, strings.planToWatch, strings.completed, strings.liked),
            selectedIndex = selectedTab,
            onSelect = { selectedTab = it }
        )
        Spacer(modifier = Modifier.height(16.dp))

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = bottomInsetPadding.dp),
                contentAlignment = Alignment.Center
            ) {
                GlassCard(
                    variant = GlassVariant.Thin,
                    radius = GlassRadius.Medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bookmark,
                            contentDescription = null,
                            tint = config.accentPrimary,
                            modifier = Modifier.size(44.dp)
                        )
                        Text(
                            text = strings.emptyLibraryTip,
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 112.dp),
                contentPadding = PaddingValues(bottom = (bottomInsetPadding + 32).dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(filtered, key = { it.key }) { entry ->
                    Box {
                        PosterCard(
                            item = MediaSummary(
                                id = entry.tmdbId,
                                mediaType = entry.mediaType,
                                title = entry.title,
                                posterPath = entry.posterPath,
                                voteAverage = entry.voteAverage,
                                releaseDate = entry.releaseYear
                            ),
                            onClick = { onOpenDetails(entry.tmdbId, entry.mediaType) }
                        )
                        if (editMode) {
                            IconButton(
                                onClick = { scope.launch { watchTracker.removeFromLibrary(entry.key) } },
                                modifier = Modifier.align(Alignment.TopStart)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = "Remove ${entry.title}",
                                    tint = StatusError
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
