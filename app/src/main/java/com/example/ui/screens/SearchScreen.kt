package com.example.ui.screens

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.ProviderCatalog
import com.example.ui.components.PosterCard
import com.example.ui.glass.GlassBottomSheet
import com.example.ui.glass.GlassButton
import com.example.ui.glass.GlassButtonStyle
import com.example.ui.glass.GlassCard
import com.example.ui.glass.GlassChip
import com.example.ui.glass.GlassSearchBar
import com.example.ui.glass.GlassSegmented
import com.example.ui.glass.GlassVariant
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalGlassConfig
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.SearchFilters
import com.example.ui.viewmodel.SearchViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel,
    onOpenDetails: (Int, String) -> Unit,
    bottomInsetPadding: Int
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val strings = LocalAppStrings.current
    val config = LocalGlassConfig.current
    var showFilterSheet by remember { mutableStateOf(false) }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                viewModel.onQueryChange(spoken)
                viewModel.submitSearch()
            }
        }
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 112.dp),
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.statusBars),
        contentPadding = PaddingValues(
            start = 18.dp,
            end = 18.dp,
            top = 12.dp,
            bottom = (bottomInsetPadding + 32).dp
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GlassSearchBar(
                        query = state.query,
                        onQueryChange = viewModel::onQueryChange,
                        placeholder = strings.searchPlaceholder,
                        onVoiceClick = {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(
                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                )
                            }
                            runCatching { voiceLauncher.launch(intent) }
                        },
                        onSubmit = viewModel::submitSearch,
                        modifier = Modifier.weight(1f)
                    )
                    GlassButton(
                        text = "",
                        onClick = { showFilterSheet = true },
                        style = GlassButtonStyle.Icon,
                        icon = Icons.Rounded.FilterList,
                        modifier = Modifier.testTag("search_filter_button")
                    )
                }

                // Active filter pills summary
                val f = state.filters
                if (f.mediaType != "all" || f.genreId != null || f.year.isNotBlank() || f.minRating > 0f || f.language.isNotBlank()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (f.mediaType != "all") {
                            item {
                                GlassChip(
                                    label = f.mediaType.uppercase(),
                                    selected = true,
                                    onClick = { viewModel.updateFilters(f.copy(mediaType = "all")) }
                                )
                            }
                        }
                        if (f.year.isNotBlank()) {
                            item {
                                GlassChip(
                                    label = "Year: ${f.year}",
                                    selected = true,
                                    onClick = { viewModel.updateFilters(f.copy(year = "")) }
                                )
                            }
                        }
                        if (f.minRating > 0f) {
                            item {
                                GlassChip(
                                    label = "${f.minRating}+ ★",
                                    selected = true,
                                    onClick = { viewModel.updateFilters(f.copy(minRating = 0f)) }
                                )
                            }
                        }
                        item {
                            GlassChip(
                                label = "Reset",
                                selected = false,
                                onClick = { viewModel.updateFilters(SearchFilters()) }
                            )
                        }
                    }
                }
            }
        }

        if (state.isSearching) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = config.accentPrimary)
                }
            }
        } else if (state.results.isNotEmpty()) {
            items(state.results, key = { "res_${it.resolvedMediaType}_${it.id}" }) { item ->
                PosterCard(
                    item = item,
                    onClick = { onOpenDetails(item.id, item.resolvedMediaType) }
                )
            }
        } else {
            // Recent searches
            if (state.recentSearches.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.recentSearches,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            TextButton(onClick = viewModel::clearRecent) {
                                Text("Clear", color = config.accentPrimary)
                            }
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            state.recentSearches.forEach { entry ->
                                GlassChip(
                                    label = entry.query,
                                    selected = false,
                                    leadingIcon = Icons.Rounded.History,
                                    onClick = {
                                        viewModel.onQueryChange(entry.query)
                                        viewModel.submitSearch()
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Trending suggestions
            if (state.trendingSuggestions.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TrendingUp,
                            contentDescription = null,
                            tint = config.accentPrimary
                        )
                        Text(
                            text = strings.trendingSearches,
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                    }
                }
                items(state.trendingSuggestions, key = { "trend_${it.id}" }) { item ->
                    PosterCard(
                        item = item,
                        onClick = { onOpenDetails(item.id, item.resolvedMediaType) }
                    )
                }
            } else if (!state.errorMessage.isNullOrBlank()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    GlassCard(variant = GlassVariant.Thin) {
                        Text(
                            text = state.errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        SearchFilterBottomSheet(
            initial = state.filters,
            genres = state.genres,
            onApply = {
                viewModel.updateFilters(it)
                showFilterSheet = false
            },
            onDismiss = { showFilterSheet = false }
        )
    }
}

@Composable
private fun SearchFilterBottomSheet(
    initial: SearchFilters,
    genres: List<com.example.data.model.Genre>,
    onApply: (SearchFilters) -> Unit,
    onDismiss: () -> Unit
) {
    var draft by remember { mutableStateOf(initial) }

    GlassBottomSheet(onDismiss = onDismiss) {
        Text(
            text = "Discovery Filters",
            style = MaterialTheme.typography.titleLarge,
            color = TextPrimary
        )
        Spacer(modifier = Modifier.height(14.dp))

        val typeOptions = listOf("All", "Movies", "TV & Cartoons")
        val typeValues = listOf("all", "movie", "tv")
        GlassSegmented(
            options = typeOptions,
            selectedIndex = typeValues.indexOf(draft.mediaType).coerceAtLeast(0),
            onSelect = { idx -> draft = draft.copy(mediaType = typeValues[idx]) }
        )

        Spacer(modifier = Modifier.height(16.dp))
        Text("Genre", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                GlassChip(
                    label = "Any",
                    selected = draft.genreId == null,
                    onClick = { draft = draft.copy(genreId = null) }
                )
            }
            items(genres, key = { it.id }) { g ->
                GlassChip(
                    label = g.name,
                    selected = draft.genreId == g.id,
                    onClick = { draft = draft.copy(genreId = g.id) }
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        OutlinedTextField(
            value = draft.year,
            onValueChange = { if (it.length <= 4) draft = draft.copy(year = it.filter { ch -> ch.isDigit() }) },
            label = { Text("Release Year (e.g. 2024)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = "Minimum Rating: ${if (draft.minRating == 0f) "Any" else "${draft.minRating}+"}",
            style = MaterialTheme.typography.labelLarge,
            color = TextSecondary
        )
        Slider(
            value = draft.minRating,
            onValueChange = { draft = draft.copy(minRating = (it * 2).toInt() / 2f) },
            valueRange = 0f..9f
        )

        Text("Language", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
        Spacer(modifier = Modifier.height(8.dp))
        val langs = listOf("" to "Any", "en" to "English", "ja" to "Japanese", "hi" to "Hindi", "bn" to "Bangla", "ko" to "Korean")
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(langs) { (code, label) ->
                GlassChip(
                    label = label,
                    selected = draft.language == code,
                    onClick = { draft = draft.copy(language = code) }
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        Text("Preferred Provider Source", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
        Spacer(modifier = Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                GlassChip(
                    label = "All Providers",
                    selected = draft.providerFilter.isBlank(),
                    onClick = { draft = draft.copy(providerFilter = "") }
                )
            }
            items(ProviderCatalog.allProviders) { p ->
                GlassChip(
                    label = p.displayName,
                    selected = draft.providerFilter == p.id,
                    onClick = { draft = draft.copy(providerFilter = p.id) }
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassButton(
                text = "Reset",
                onClick = { draft = SearchFilters() },
                style = GlassButtonStyle.Secondary,
                modifier = Modifier.weight(1f)
            )
            GlassButton(
                text = "Apply Filters",
                onClick = { onApply(draft) },
                style = GlassButtonStyle.Primary,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
