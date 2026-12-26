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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.MediaSummary
import com.example.data.model.PersonDetails
import com.example.data.model.TmdbImages
import com.example.ui.components.PosterCard
import com.example.ui.glass.GlassIconButton
import com.example.ui.theme.LocalGlassConfig
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.DetailsViewModel

@Composable
fun PersonScreen(
    personId: Int,
    viewModel: DetailsViewModel,
    onBack: () -> Unit,
    onOpenDetails: (Int, String) -> Unit
) {
    val config = LocalGlassConfig.current
    var person by remember { mutableStateOf<PersonDetails?>(null) }
    var isLoading by remember { mutableStateOf(true) }

    LaunchedEffect(personId) {
        isLoading = true
        person = viewModel.loadPerson(personId).getOrNull()
        isLoading = false
    }

    if (isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = config.accentPrimary)
        }
    } else {
        val data = person
        val credits = data?.combinedCredits?.cast
            .orEmpty()
            .distinctBy { "${it.mediaType}_${it.id}" }
            .sortedByDescending { it.voteAverage }
            .map {
                MediaSummary(
                    id = it.id,
                    mediaType = it.mediaType,
                    title = it.title,
                    name = it.name,
                    posterPath = it.posterPath,
                    voteAverage = it.voteAverage,
                    releaseDate = it.releaseDate,
                    firstAirDate = it.firstAirDate
                )
            }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 112.dp),
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.statusBars),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 110.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GlassIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            onClick = onBack
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = data?.name ?: "Filmography",
                            style = MaterialTheme.typography.headlineMedium,
                            color = TextPrimary
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        AsyncImage(
                            model = TmdbImages.profile(data?.profilePath),
                            contentDescription = data?.name,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(92.dp)
                                .clip(CircleShape)
                        )
                        Column {
                            data?.knownForDepartment?.let {
                                Text(it, style = MaterialTheme.typography.titleMedium, color = config.accentPrimary)
                            }
                            data?.birthday?.let {
                                Text("Born $it", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            }
                            data?.placeOfBirth?.let {
                                Text(it, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            }
                        }
                    }
                    if (!data?.biography.isNullOrBlank()) {
                        Text(
                            text = data!!.biography,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            maxLines = 5
                        )
                    }
                    Text(
                        text = "Filmography (${credits.size})",
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary
                    )
                }
            }

            items(credits, key = { "${it.resolvedMediaType}_${it.id}" }) { item ->
                PosterCard(
                    item = item,
                    onClick = { onOpenDetails(item.id, item.resolvedMediaType) }
                )
            }
        }
    }
}
