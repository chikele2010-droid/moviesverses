package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.CastMember
import com.example.data.model.MovieDetail
import com.example.data.model.MovieTrailer
import com.example.ui.MovieDetailContentState
import com.example.ui.MovieDetailViewModel
import com.example.ui.components.ApiKeyMissingState
import com.example.ui.components.ErrorStateView
import com.example.ui.components.MovieRailSection
import com.example.ui.components.YouTubeTrailerPlayerDialog
import com.example.ui.theme.CinemaBlack
import com.example.ui.theme.CinemaCrimson
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.CinemaOutline
import com.example.ui.theme.CinemaSurface
import com.example.ui.theme.CinemaSurfaceHigh
import com.example.ui.theme.CinemaSurfaceVariant
import com.example.ui.theme.CinemaTextMuted
import com.example.ui.theme.CinemaTextSecondary
import com.example.ui.util.ShareHelper

@Composable
fun MovieDetailScreen(
    movieId: Int,
    savedMovieIds: Set<Int> = emptySet(),
    onToggleSaveDetail: ((MovieDetail) -> Unit)? = null,
    onToggleSaveSummary: ((com.example.data.model.MovieSummary) -> Unit)? = null,
    onBack: () -> Unit,
    onMovieClick: (Int) -> Unit
) {
    val viewModel: MovieDetailViewModel = viewModel(
        key = "detail_$movieId",
        factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MovieDetailViewModel(movieId = movieId) as T
            }
        }
    )
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val activeTrailer = uiState.activeTrailer
    if (activeTrailer != null) {
        val movieTitle = (uiState.contentState as? MovieDetailContentState.Success)?.movie?.title
            ?: stringResource(R.string.app_name)
        YouTubeTrailerPlayerDialog(
            trailer = activeTrailer,
            movieTitle = movieTitle,
            onDismiss = viewModel::dismissTrailer,
            onOpenExternal = { ShareHelper.openYouTubeExternal(context, activeTrailer) },
            onShareTrailer = { ShareHelper.shareTrailer(context, movieTitle, activeTrailer) }
        )
    }

    Scaffold(
        containerColor = CinemaBlack,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (val content = uiState.contentState) {
                MovieDetailContentState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = CinemaCrimson)
                    }
                    FloatingDetailTopBar(
                        onBack = onBack,
                        onShare = null
                    )
                }

                MovieDetailContentState.MissingApiKey -> {
                    ApiKeyMissingState(onRetry = viewModel::loadMovieDetail)
                    FloatingDetailTopBar(onBack = onBack, onShare = null)
                }

                is MovieDetailContentState.Error -> {
                    ErrorStateView(
                        message = content.message,
                        onRetry = viewModel::loadMovieDetail
                    )
                    FloatingDetailTopBar(onBack = onBack, onShare = null)
                }

                is MovieDetailContentState.Success -> {
                    val movie = content.movie
                    val isSaved = savedMovieIds.contains(movie.id)
                    MovieDetailBody(
                        movie = movie,
                        isSaved = isSaved,
                        savedMovieIds = savedMovieIds,
                        onToggleSave = onToggleSaveDetail?.let { handler -> { handler(movie) } },
                        onToggleSaveSimilar = onToggleSaveSummary,
                        onPlayTrailer = { trailer -> viewModel.openTrailer(trailer) },
                        onShareMovie = { ShareHelper.shareMovieDetail(context, movie) },
                        onShareTrailer = { trailer ->
                            ShareHelper.shareTrailer(context, movie.title, trailer)
                        },
                        onSimilarMovieClick = onMovieClick,
                        onShareSimilarMovie = { similar ->
                            ShareHelper.shareMovieSummary(context, similar)
                        }
                    )
                    FloatingDetailTopBar(
                        onBack = onBack,
                        onShare = { ShareHelper.shareMovieDetail(context, movie) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FloatingDetailTopBar(
    onBack: () -> Unit,
    onShare: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("detail_back_button")
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(CinemaBlack.copy(alpha = 0.68f))
                    .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.navigate_back),
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        if (onShare != null) {
            IconButton(
                onClick = onShare,
                modifier = Modifier.testTag("detail_top_share_button")
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(CinemaBlack.copy(alpha = 0.68f))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.share_movie),
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MovieDetailBody(
    movie: MovieDetail,
    isSaved: Boolean,
    savedMovieIds: Set<Int>,
    onToggleSave: (() -> Unit)?,
    onToggleSaveSimilar: ((com.example.data.model.MovieSummary) -> Unit)?,
    onPlayTrailer: (MovieTrailer) -> Unit,
    onShareMovie: () -> Unit,
    onShareTrailer: (MovieTrailer) -> Unit,
    onSimilarMovieClick: (Int) -> Unit,
    onShareSimilarMovie: (com.example.data.model.MovieSummary) -> Unit
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("movie_detail_list"),
        contentPadding = PaddingValues(bottom = 36.dp)
    ) {
        // Backdrop + Overlapping Poster Hero
        item(key = "detail_hero") {
            Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(290.dp)
                        .background(CinemaSurfaceVariant)
                ) {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(movie.backdropUrl ?: movie.posterUrl)
                            .crossfade(true)
                            .build(),
                        contentDescription = "${movie.title} backdrop",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colorStops = arrayOf(
                                        0.0f to CinemaBlack.copy(alpha = 0.50f),
                                        0.45f to CinemaBlack.copy(alpha = 0.25f),
                                        1.0f to CinemaBlack
                                    )
                                )
                            )
                    )
                }

                // Poster + Primary Metadata row overlapping bottom of backdrop
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .align(Alignment.BottomCenter)
                        .padding(start = 16.dp, end = 16.dp, top = 168.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Surface(
                        modifier = Modifier
                            .width(120.dp)
                            .aspectRatio(2f / 3f),
                        shape = RoundedCornerShape(14.dp),
                        color = CinemaSurfaceVariant,
                        border = BorderStroke(1.dp, CinemaOutline),
                        shadowElevation = 12.dp
                    ) {
                        if (movie.posterUrl != null) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(movie.posterUrl)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = "${movie.title} poster",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Movie,
                                    contentDescription = null,
                                    tint = CinemaTextMuted,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(bottom = 4.dp)
                    ) {
                        Text(
                            text = movie.title.uppercase(),
                            style = MaterialTheme.typography.displayMedium,
                            color = Color.White,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (!movie.tagline.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "“${movie.tagline}”",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontStyle = FontStyle.Italic
                                ),
                                color = CinemaTextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Rating + Vote Count Pill
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = CinemaGold.copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, CinemaGold.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = CinemaGold,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "${movie.formattedRating} / 10",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = Color.White
                                    )
                                }
                            }

                            if (movie.voteCount > 0) {
                                Text(
                                    text = "${formatVoteCount(movie.voteCount)} votes",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = CinemaTextMuted
                                )
                            }
                        }
                    }
                }
            }
        }

        // Release Date, Runtime & Genres
        item(key = "detail_meta") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = CinemaCrimson,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = movie.formattedReleaseDate,
                            style = MaterialTheme.typography.bodyMedium,
                            color = CinemaTextSecondary
                        )
                    }

                    movie.formattedRuntime?.let { runtime ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = CinemaTextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = runtime,
                                style = MaterialTheme.typography.bodyMedium,
                                color = CinemaTextSecondary
                            )
                        }
                    }
                }

                if (movie.genres.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        movie.genres.forEach { genre ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = CinemaSurfaceVariant,
                                border = BorderStroke(1.dp, CinemaOutline)
                            ) {
                                Text(
                                    text = genre.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CinemaTextSecondary,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Primary Action Bar (Watch Trailer + My List + Share)
        item(key = "detail_actions") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val primaryTrailer = movie.primaryTrailer
                if (primaryTrailer != null) {
                    Button(
                        onClick = { onPlayTrailer(primaryTrailer) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CinemaCrimson,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("detail_watch_trailer_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.watch_trailer),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1
                        )
                    }
                }

                if (onToggleSave != null) {
                    FilledTonalButton(
                        onClick = onToggleSave,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (isSaved) CinemaCrimson.copy(alpha = 0.24f) else CinemaSurfaceHigh,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("detail_watchlist_button")
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = null,
                            tint = if (isSaved) CinemaCrimson else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(
                                if (isSaved) R.string.in_watchlist else R.string.add_to_watchlist
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CinemaSurfaceHigh,
                    border = BorderStroke(1.dp, CinemaOutline)
                ) {
                    IconButton(
                        onClick = onShareMovie,
                        modifier = Modifier.testTag("detail_share_button")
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

        // Storyline / Description
        item(key = "detail_overview") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 20.dp)
            ) {
                Text(
                    text = stringResource(R.string.section_storyline),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = movie.overview,
                    style = MaterialTheme.typography.bodyLarge,
                    color = CinemaTextSecondary
                )
            }
        }

        // YouTube Trailers Section
        item(key = "detail_trailers") {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.section_trailers),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))

                if (movie.trailers.isEmpty()) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = CinemaSurfaceVariant,
                        border = BorderStroke(1.dp, CinemaOutline)
                    ) {
                        Text(
                            text = stringResource(R.string.no_trailers_available),
                            style = MaterialTheme.typography.bodyMedium,
                            color = CinemaTextMuted,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(movie.trailers, key = { it.id }) { trailer ->
                            YouTubeTrailerCard(
                                trailer = trailer,
                                onPlay = { onPlayTrailer(trailer) },
                                onShare = { onShareTrailer(trailer) }
                            )
                        }
                    }
                }
            }
        }

        // Cast Carousel
        if (movie.cast.isNotEmpty()) {
            item(key = "detail_cast") {
                Spacer(modifier = Modifier.height(24.dp))
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = stringResource(R.string.section_cast),
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(movie.cast, key = { it.id }) { member ->
                            CastCard(member = member)
                        }
                    }
                }
            }
        }

        // Similar Movies Rail
        if (movie.similarMovies.isNotEmpty()) {
            item(key = "detail_similar") {
                Spacer(modifier = Modifier.height(24.dp))
                MovieRailSection(
                    title = stringResource(R.string.section_similar),
                    movies = movie.similarMovies,
                    savedMovieIds = savedMovieIds,
                    onToggleSave = onToggleSaveSimilar,
                    onMovieClick = onSimilarMovieClick,
                    onShareMovie = onShareSimilarMovie,
                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                )
            }
        } else {
            item(key = "nav_inset_spacer") {
                Spacer(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars))
            }
        }
    }
}

@Composable
private fun YouTubeTrailerCard(
    trailer: MovieTrailer,
    onPlay: () -> Unit,
    onShare: () -> Unit
) {
    val context = LocalContext.current

    Surface(
        modifier = Modifier
            .width(248.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onPlay)
            .testTag("trailer_card_${trailer.key}"),
        shape = RoundedCornerShape(14.dp),
        color = CinemaSurfaceVariant,
        border = BorderStroke(1.dp, CinemaOutline)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black)
            ) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(trailer.thumbnailUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = "${trailer.name} YouTube thumbnail",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(CinemaBlack.copy(alpha = 0.3f))
                )

                // Centered YouTube-style play circle
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .align(Alignment.Center)
                        .clip(CircleShape)
                        .background(CinemaCrimson.copy(alpha = 0.92f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.watch_trailer),
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }

                // Type badge
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = CinemaBlack.copy(alpha = 0.78f),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = trailer.type.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }

                // Share button (48dp touch target)
                IconButton(
                    onClick = onShare,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .testTag("share_trailer_${trailer.key}")
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(CinemaBlack.copy(alpha = 0.7f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.share_trailer),
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = trailer.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = if (trailer.official) "Official YouTube" else "YouTube",
                    style = MaterialTheme.typography.bodySmall,
                    color = CinemaTextMuted
                )
            }
        }
    }
}

@Composable
private fun CastCard(member: CastMember) {
    val context = LocalContext.current

    Column(
        modifier = Modifier.width(100.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(CinemaSurfaceVariant)
                .border(1.dp, CinemaOutline, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (member.profileUrl != null) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(member.profileUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = member.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.Person,
                    contentDescription = null,
                    tint = CinemaTextMuted,
                    modifier = Modifier.size(32.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = member.name,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (member.character.isNotBlank()) {
            Text(
                text = member.character,
                style = MaterialTheme.typography.bodySmall,
                color = CinemaTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatVoteCount(count: Int): String {
    return when {
        count >= 1_000_000 -> String.format(java.util.Locale.US, "%.1fM", count / 1_000_000.0)
        count >= 1_000 -> String.format(java.util.Locale.US, "%.1fK", count / 1_000.0)
        else -> count.toString()
    }
}
