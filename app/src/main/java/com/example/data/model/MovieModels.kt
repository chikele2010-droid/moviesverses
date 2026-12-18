package com.example.data.model

import java.text.SimpleDateFormat
import java.util.Locale

enum class TrendingWindow(val apiValue: String) {
    TODAY("day"),
    THIS_WEEK("week")
}

data class Genre(
    val id: Int,
    val name: String
)

data class MovieSummary(
    val id: Int,
    val title: String,
    val overview: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val releaseDate: String?,
    val voteAverage: Double,
    val voteCount: Int,
    val genreNames: List<String>
) {
    val releaseYear: String
        get() = releaseDate?.take(4)?.takeIf { it.length == 4 } ?: "TBA"

    val formattedRating: String
        get() = if (voteAverage > 0.0) String.format(Locale.US, "%.1f", voteAverage) else "NR"

    val formattedReleaseDate: String
        get() = formatReleaseDate(releaseDate)

    val tmdbWebUrl: String
        get() = "https://www.themoviedb.org/movie/$id"
}

data class MovieTrailer(
    val id: String,
    val key: String,
    val name: String,
    val type: String,
    val official: Boolean
) {
    val thumbnailUrl: String
        get() = "https://img.youtube.com/vi/$key/hqdefault.jpg"

    val watchUrl: String
        get() = "https://www.youtube.com/watch?v=$key"

    val embedUrl: String
        get() = "https://www.youtube.com/embed/$key?autoplay=1&rel=0&playsinline=1"
}

data class CastMember(
    val id: Int,
    val name: String,
    val character: String,
    val profileUrl: String?
)

data class MovieDetail(
    val id: Int,
    val title: String,
    val tagline: String?,
    val overview: String,
    val posterUrl: String?,
    val backdropUrl: String?,
    val releaseDate: String?,
    val runtimeMinutes: Int?,
    val voteAverage: Double,
    val voteCount: Int,
    val status: String?,
    val genres: List<Genre>,
    val trailers: List<MovieTrailer>,
    val cast: List<CastMember>,
    val similarMovies: List<MovieSummary>
) {
    val releaseYear: String
        get() = releaseDate?.take(4)?.takeIf { it.length == 4 } ?: "TBA"

    val formattedReleaseDate: String
        get() = formatReleaseDate(releaseDate)

    val formattedRating: String
        get() = if (voteAverage > 0.0) String.format(Locale.US, "%.1f", voteAverage) else "NR"

    val formattedRuntime: String?
        get() = runtimeMinutes?.takeIf { it > 0 }?.let { mins ->
            val hours = mins / 60
            val rem = mins % 60
            if (hours > 0) "${hours}h ${rem}m" else "${rem}m"
        }

    val primaryTrailer: MovieTrailer?
        get() = trailers.firstOrNull()

    val tmdbWebUrl: String
        get() = "https://www.themoviedb.org/movie/$id"
}

data class HomeFeed(
    val trending: List<MovieSummary>,
    val nowPlaying: List<MovieSummary>,
    val topRated: List<MovieSummary>,
    val upcoming: List<MovieSummary>,
    val genres: List<Genre>
)

private fun formatReleaseDate(raw: String?): String {
    if (raw.isNullOrBlank()) return "Release TBA"
    return try {
        val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val formatter = SimpleDateFormat("MMM d, yyyy", Locale.US)
        val parsed = parser.parse(raw)
        if (parsed != null) formatter.format(parsed) else raw
    } catch (_: Exception) {
        raw
    }
}
