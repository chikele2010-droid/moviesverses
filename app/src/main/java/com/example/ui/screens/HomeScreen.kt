package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MovieFilter
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.R
import com.example.data.model.Genre
import com.example.data.model.HomeFeed
import com.example.data.model.MovieSummary
import com.example.data.model.TrendingWindow
import com.example.ui.HomeContentState
import com.example.ui.HomeUiState
import com.example.ui.HomeViewModel
import com.example.ui.components.ApiKeyMissingState
import com.example.ui.components.CinePulseSearchBar
import com.example.ui.components.ErrorStateView
import com.example.ui.components.HeroTrendingSpotlight
import com.example.ui.components.MoviePosterCard
import com.example.ui.components.MovieRailSection
import com.example.ui.components.YouTubeTrailerPlayerDialog
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaCrimson
import com.example.ui.theme.CinemaOutline
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceHigh
import com.example.ui.theme.CinemaSurfaceVariant
import com.example.ui.theme.CinemaTextMuted
import com.example.ui.theme.CinemaTextSecondary
import com.example.ui.util.ShareHelper

@Composable
fun HomeScreen(
    onMovieClick: (Int) -> Unit,
    savedMovieIds: Set<Int> = emptySet(),
    onToggleSave: ((MovieSummary) -> Unit)? = null,
    viewModel: HomeViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearSnackbar()
        }
    }

    val activeTrailer = uiState.activeTrailer
    if (activeTrailer != null) {
        val heroTitle = (uiState.contentState as? HomeContentState.Success)
            ?.feed?.trending?.firstOrNull()?.title
            ?: stringResource(R.string.app_name)
        YouTubeTrailerPlayerDialog(
            trailer = activeTrailer,
            movieTitle = heroTitle,
            onDismiss = viewModel::dismissTrailer,
            onOpenExternal = { ShareHelper.openYouTubeExternal(context, activeTrailer) },
            onShareTrailer = { ShareHelper.shareTrailer(context, heroTitle, activeTrailer) }
        )
    }

    val isSearchMode = uiState.searchQuery.isNotBlank()
    BackHandler(enabled = isSearchMode || uiState.selectedGenre != null) {
        if (isSearchMode) {
            viewModel.clearSearch()
        } else {
            viewModel.selectGenre(null)
        }
    }

    Scaffold(
        containerColor = CinemaBlack,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
        ) {
            HomeTopHeader(
                trendingWindow = uiState.trendingWindow,
                onWindowSelected = viewModel::setTrendingWindow,
                featuredMovie = (uiState.contentState as? HomeContentState.Success)
                    ?.feed?.trending?.firstOrNull(),
                onShareFeatured = { movie ->
                    ShareHelper.shareMovieSummary(context, movie)
                }
            )

            CinePulseSearchBar(
                query = uiState.searchQuery,
                onQueryChange = viewModel::onSearchQueryChanged,
                onSearch = viewModel::submitSearch,
                onClear = viewModel::clearSearch,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )

            val content = uiState.contentState
            when {
                content is HomeContentState.MissingApiKey -> {
                    ApiKeyMissingState(onRetry = viewModel::loadHomeFeed)
                }

                isSearchMode -> {
                    SearchResultsContent(
                        uiState = uiState,
                        savedMovieIds = savedMovieIds,
                        onToggleSave = onToggleSave,
                        onMovieClick = onMovieClick,
                        onShareMovie = { ShareHelper.shareMovieSummary(context, it) }
                    )
                }

                content is HomeContentState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = CinemaCrimson)
                    }
                }

                content is HomeContentState.Error -> {
                    ErrorStateView(
                        message = content.message,
                        onRetry = viewModel::loadHomeFeed
                    )
                }

                content is HomeContentState.Success -> {
                    if (content.feed.genres.isNotEmpty()) {
                        GenreFilterBar(
                            genres = content.feed.genres,
                            selectedGenre = uiState.selectedGenre,
                            onSelectGenre = viewModel::selectGenre
                        )
                    }

                    if (uiState.selectedGenre != null) {
                        GenreResultsContent(
                            genre = uiState.selectedGenre!!,
                            isLoading = uiState.isLoadingGenre,
                            movies = uiState.genreResults,
                            savedMovieIds = savedMovieIds,
                            onToggleSave = onToggleSave,
                            onMovieClick = onMovieClick,
                            onShareMovie = { ShareHelper.shareMovieSummary(context, it) }
                        )
                    } else {
                        DiscoveryFeedContent(
                            feed = content.feed,
                            isLoadingHeroTrailer = uiState.isLoadingHeroTrailer,
                            savedMovieIds = savedMovieIds,
                            onToggleSave = onToggleSave,
                            onWatchHeroTrailer = { hero ->
                                viewModel.playHeroTrailer(hero.id)
                            },
                            onMovieClick = onMovieClick,
                            onShareMovie = { ShareHelper.shareMovieSummary(context, it) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeTopHeader(
    trendingWindow: TrendingWindow,
    onWindowSelected: (TrendingWindow) -> Unit,
    featuredMovie: MovieSummary?,
    onShareFeatured: (MovieSummary) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(
                        Brush.linearGradient(listOf(CinemaCrimson, Color(0xFFFF6B35)))
                    )
            )
            Column {
                Text(
                    text = stringResource(R.string.brand_wordmark),
                    style = MaterialTheme.typography.headlineLarge.copy(
                        letterSpacing = 1.6.sp
                    ),
                    color = CinemaCrimson,
                    maxLines = 1
                )
                Text(
                    text = stringResource(R.string.brand_slogan),
                    style = MaterialTheme.typography.labelSmall,
                    color = CinemaTextSecondary,
                    maxLines = 1
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TrendingWindowSegmentedToggle(
                selectedWindow = trendingWindow,
                onSelect = onWindowSelected
            )

            if (featuredMovie != null) {
                IconButton(
                    onClick = { onShareFeatured(featuredMovie) },
                    modifier = Modifier.testTag("top_bar_share_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.share_movie),
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TrendingWindowSegmentedToggle(
    selectedWindow: TrendingWindow,
    onSelect: (TrendingWindow) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = CinemaSurfaceVariant,
        border = BorderStroke(1.dp, CinemaOutline)
    ) {
        Row(
            modifier = Modifier.padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            TrendingWindowPill(
                label = stringResource(R.string.trending_today),
                selected = selectedWindow == TrendingWindow.TODAY,
                onClick = { onSelect(TrendingWindow.TODAY) },
                testTag = "trending_today_tab"
            )
            TrendingWindowPill(
                label = stringResource(R.string.trending_week),
                selected = selectedWindow == TrendingWindow.THIS_WEEK,
                onClick = { onSelect(TrendingWindow.THIS_WEEK) },
                testTag = "trending_week_tab"
            )
        }
    }
}

@Composable
private fun TrendingWindowPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) CinemaCrimson else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) Color.White else CinemaTextSecondary
        )
    }
}

@Composable
private fun GenreFilterBar(
    genres: List<Genre>,
    selectedGenre: Genre?,
    onSelectGenre: (Genre?) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "genre_all") {
            FilterChip(
                selected = selectedGenre == null,
                onClick = { onSelectGenre(null) },
                label = { Text("All Trending") },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = CinemaSurfaceVariant,
                    labelColor = CinemaTextSecondary,
                    selectedContainerColor = CinemaCrimson,
                    selectedLabelColor = Color.White
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selectedGenre == null,
                    borderColor = CinemaOutline,
                    selectedBorderColor = CinemaCrimson
                ),
                modifier = Modifier.testTag("genre_chip_all")
            )
        }

        items(genres, key = { it.id }) { genre ->
            val isSelected = selectedGenre?.id == genre.id
            FilterChip(
                selected = isSelected,
                onClick = { onSelectGenre(genre) },
                label = { Text(genre.name) },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = CinemaSurfaceVariant,
                    labelColor = CinemaTextSecondary,
                    selectedContainerColor = CinemaCrimson,
                    selectedLabelColor = Color.White
                ),
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = isSelected,
                    borderColor = CinemaOutline,
                    selectedBorderColor = CinemaCrimson
                ),
                modifier = Modifier.testTag("genre_chip_${genre.id}")
            )
        }
    }
}

@Composable
private fun DiscoveryFeedContent(
    feed: HomeFeed,
    isLoadingHeroTrailer: Boolean,
    savedMovieIds: Set<Int>,
    onToggleSave: ((MovieSummary) -> Unit)?,
    onWatchHeroTrailer: (MovieSummary) -> Unit,
    onMovieClick: (Int) -> Unit,
    onShareMovie: (MovieSummary) -> Unit
) {
    val heroMovie = feed.trending.firstOrNull()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        if (heroMovie != null) {
            item(key = "hero_spotlight") {
                HeroTrendingSpotlight(
                    movie = heroMovie,
                    isLoadingTrailer = isLoadingHeroTrailer,
                    isSaved = savedMovieIds.contains(heroMovie.id),
                    onToggleSave = onToggleSave?.let { handler -> { handler(heroMovie) } },
                    onWatchTrailer = { onWatchHeroTrailer(heroMovie) },
                    onOpenDetails = { onMovieClick(heroMovie.id) },
                    onShare = { onShareMovie(heroMovie) }
                )
            }
        }

        item(key = "rail_trending") {
            MovieRailSection(
                title = stringResource(R.string.section_trending_now),
                movies = feed.trending,
                showRankNumbers = true,
                savedMovieIds = savedMovieIds,
                onToggleSave = onToggleSave,
                onMovieClick = onMovieClick,
                onShareMovie = onShareMovie
            )
        }

        item(key = "rail_now_playing") {
            MovieRailSection(
                title = stringResource(R.string.section_now_playing),
                movies = feed.nowPlaying,
                savedMovieIds = savedMovieIds,
                onToggleSave = onToggleSave,
                onMovieClick = onMovieClick,
                onShareMovie = onShareMovie
            )
        }

        item(key = "rail_top_rated") {
            MovieRailSection(
                title = stringResource(R.string.section_top_rated),
                movies = feed.topRated,
                savedMovieIds = savedMovieIds,
                onToggleSave = onToggleSave,
                onMovieClick = onMovieClick,
                onShareMovie = onShareMovie
            )
        }

        item(key = "rail_upcoming") {
            MovieRailSection(
                title = stringResource(R.string.section_upcoming),
                movies = feed.upcoming,
                savedMovieIds = savedMovieIds,
                onToggleSave = onToggleSave,
                onMovieClick = onMovieClick,
                onShareMovie = onShareMovie
            )
        }

        item(key = "tmdb_footer") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.LocalFireDepartment,
                    contentDescription = null,
                    tint = CinemaTextMuted,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.tmdb_attribution),
                    style = MaterialTheme.typography.labelSmall,
                    color = CinemaTextMuted
                )
            }
        }
    }
}

@Composable
private fun SearchResultsContent(
    uiState: HomeUiState,
    savedMovieIds: Set<Int>,
    onToggleSave: ((MovieSummary) -> Unit)?,
    onMovieClick: (Int) -> Unit,
    onShareMovie: (MovieSummary) -> Unit
) {
    when {
        uiState.isSearching -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = CinemaCrimson)
            }
        }

        uiState.searchError != null -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = uiState.searchError,
                    style = MaterialTheme.typography.bodyLarge,
                    color = CinemaTextSecondary,
                    textAlign = TextAlign.Center
                )
            }
        }

        uiState.searchResults.isEmpty() -> {
            EmptyResultsPlaceholder()
        }

        else -> {
            MovieGridContent(
                headerTitle = "Results for \"${uiState.searchQuery.trim()}\"",
                movies = uiState.searchResults,
                savedMovieIds = savedMovieIds,
                onToggleSave = onToggleSave,
                onMovieClick = onMovieClick,
                onShareMovie = onShareMovie
            )
        }
    }
}

@Composable
private fun GenreResultsContent(
    genre: Genre,
    isLoading: Boolean,
    movies: List<MovieSummary>,
    savedMovieIds: Set<Int>,
    onToggleSave: ((MovieSummary) -> Unit)?,
    onMovieClick: (Int) -> Unit,
    onShareMovie: (MovieSummary) -> Unit
) {
    when {
        isLoading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = CinemaCrimson)
            }
        }

        movies.isEmpty() -> {
            EmptyResultsPlaceholder()
        }

        else -> {
            MovieGridContent(
                headerTitle = "${genre.name} Movies",
                movies = movies,
                savedMovieIds = savedMovieIds,
                onToggleSave = onToggleSave,
                onMovieClick = onMovieClick,
                onShareMovie = onShareMovie
            )
        }
    }
}

@Composable
private fun MovieGridContent(
    headerTitle: String,
    movies: List<MovieSummary>,
    savedMovieIds: Set<Int>,
    onToggleSave: ((MovieSummary) -> Unit)?,
    onMovieClick: (Int) -> Unit,
    onShareMovie: (MovieSummary) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = headerTitle,
            style = MaterialTheme.typography.titleMedium,
            color = CinemaTextSecondary,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 148.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(movies, key = { it.id }) { movie ->
                MoviePosterCard(
                    movie = movie,
                    isSaved = savedMovieIds.contains(movie.id),
                    onToggleSave = onToggleSave?.let { handler -> { handler(movie) } },
                    onClick = { onMovieClick(movie.id) },
                    onShareClick = { onShareMovie(movie) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun EmptyResultsPlaceholder() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.MovieFilter,
                contentDescription = null,
                tint = CinemaTextMuted,
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.no_search_results_title),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.no_search_results_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = CinemaTextSecondary,
                textAlign = TextAlign.Center
            )
        }
    }
}
