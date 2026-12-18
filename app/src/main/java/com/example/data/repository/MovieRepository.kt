package com.example.data.repository

import com.example.data.model.CastMember
import com.example.data.model.Genre
import com.example.data.model.HomeFeed
import com.example.data.model.MovieDetail
import com.example.data.model.MovieSummary
import com.example.data.model.MovieTrailer
import com.example.data.model.TrendingWindow
import com.example.data.remote.NetworkModule
import com.example.data.remote.TmdbApiService
import com.example.data.remote.TmdbMovieDto
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import retrofit2.HttpException
import java.io.IOException

class MissingTmdbApiKeyException : IllegalStateException("TMDB API key is not configured.")

class MovieRepository(
    private val api: TmdbApiService = NetworkModule.tmdbApiService
) {
    private var cachedGenres: Map<Int, String> = emptyMap()

    suspend fun getHomeFeed(window: TrendingWindow): Result<HomeFeed> = runSafely {
        if (!NetworkModule.hasConfiguredApiKey()) {
            throw MissingTmdbApiKeyException()
        }
        coroutineScope {
            val genresDeferred = async { api.getMovieGenres().genres }
            val trendingDeferred = async { api.getTrendingMovies(window.apiValue).results }
            val nowPlayingDeferred = async { api.getNowPlayingMovies().results }
            val topRatedDeferred = async { api.getTopRatedMovies().results }
            val upcomingDeferred = async { api.getUpcomingMovies().results }

            val genres = genresDeferred.await().map { Genre(it.id, it.name) }
            val genreMap = genres.associate { it.id to it.name }
            cachedGenres = genreMap

            HomeFeed(
                trending = trendingDeferred.await().distinctBy { it.id }.map { it.toSummary(genreMap) },
                nowPlaying = nowPlayingDeferred.await().distinctBy { it.id }.map { it.toSummary(genreMap) },
                topRated = topRatedDeferred.await().distinctBy { it.id }.map { it.toSummary(genreMap) },
                upcoming = upcomingDeferred.await().distinctBy { it.id }.map { it.toSummary(genreMap) },
                genres = genres
            )
        }
    }

    suspend fun getTrendingOnly(window: TrendingWindow): Result<List<MovieSummary>> = runSafely {
        if (!NetworkModule.hasConfiguredApiKey()) {
            throw MissingTmdbApiKeyException()
        }
        val genreMap = ensureGenresSafely()
        api.getTrendingMovies(window.apiValue).results
            .distinctBy { it.id }
            .map { it.toSummary(genreMap) }
    }

    suspend fun searchMovies(query: String): Result<List<MovieSummary>> = runSafely {
        if (!NetworkModule.hasConfiguredApiKey()) {
            throw MissingTmdbApiKeyException()
        }
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@runSafely emptyList()
        val genreMap = ensureGenresSafely()
        api.searchMovies(trimmed).results
            .distinctBy { it.id }
            .map { it.toSummary(genreMap) }
    }

    suspend fun discoverByGenre(genreId: Int): Result<List<MovieSummary>> = runSafely {
        if (!NetworkModule.hasConfiguredApiKey()) {
            throw MissingTmdbApiKeyException()
        }
        val genreMap = ensureGenresSafely()
        api.discoverMoviesByGenre(genreId).results
            .distinctBy { it.id }
            .map { it.toSummary(genreMap) }
    }

    suspend fun getMovieDetail(movieId: Int): Result<MovieDetail> = runSafely {
        if (!NetworkModule.hasConfiguredApiKey()) {
            throw MissingTmdbApiKeyException()
        }
        val genreMap = ensureGenresSafely()
        val dto = api.getMovieDetail(movieId)

        val youtubeTrailers = dto.videos?.results.orEmpty()
            .filter { it.site.equals("YouTube", ignoreCase = true) && !it.key.isNullOrBlank() }
            .sortedWith(
                compareByDescending<com.example.data.remote.TmdbVideoDto> {
                    it.type.equals("Trailer", ignoreCase = true)
                }.thenByDescending { it.official }
            )
            .map { video ->
                MovieTrailer(
                    id = video.id.ifBlank { video.key.orEmpty() },
                    key = video.key.orEmpty(),
                    name = video.name?.takeIf { it.isNotBlank() } ?: "Official Trailer",
                    type = video.type?.takeIf { it.isNotBlank() } ?: "Trailer",
                    official = video.official
                )
            }

        val castMembers = dto.credits?.cast.orEmpty()
            .sortedBy { it.order }
            .take(15)
            .map { member ->
                CastMember(
                    id = member.id,
                    name = member.name.orEmpty().ifBlank { "Unknown" },
                    character = member.character.orEmpty(),
                    profileUrl = member.profilePath?.let { "$TMDB_IMAGE_BASE/w185$it" }
                )
            }

        val similar = dto.similar?.results.orEmpty()
            .filter { it.posterPath != null }
            .distinctBy { it.id }
            .take(12)
            .map { it.toSummary(genreMap) }

        MovieDetail(
            id = dto.id,
            title = dto.title.orEmpty().ifBlank { "Untitled" },
            tagline = dto.tagline?.takeIf { it.isNotBlank() },
            overview = dto.overview.orEmpty().ifBlank { "No overview is available for this movie yet." },
            posterUrl = dto.posterPath?.let { "$TMDB_IMAGE_BASE/w500$it" },
            backdropUrl = dto.backdropPath?.let { "$TMDB_IMAGE_BASE/w1280$it" }
                ?: dto.posterPath?.let { "$TMDB_IMAGE_BASE/w780$it" },
            releaseDate = dto.releaseDate,
            runtimeMinutes = dto.runtime,
            voteAverage = dto.voteAverage ?: 0.0,
            voteCount = dto.voteCount ?: 0,
            status = dto.status,
            genres = dto.genres.map { Genre(it.id, it.name) },
            trailers = youtubeTrailers,
            cast = castMembers,
            similarMovies = similar
        )
    }

    private suspend fun ensureGenresSafely(): Map<Int, String> {
        if (cachedGenres.isNotEmpty()) return cachedGenres
        return try {
            val fetched = api.getMovieGenres().genres.associate { it.id to it.name }
            cachedGenres = fetched
            fetched
        } catch (_: Exception) {
            cachedGenres
        }
    }

    private fun TmdbMovieDto.toSummary(genreMap: Map<Int, String>): MovieSummary {
        return MovieSummary(
            id = id,
            title = title?.takeIf { it.isNotBlank() }
                ?: originalTitle?.takeIf { it.isNotBlank() }
                ?: "Untitled",
            overview = overview.orEmpty(),
            posterUrl = posterPath?.let { "$TMDB_IMAGE_BASE/w500$it" },
            backdropUrl = backdropPath?.let { "$TMDB_IMAGE_BASE/w1280$it" }
                ?: posterPath?.let { "$TMDB_IMAGE_BASE/w780$it" },
            releaseDate = releaseDate,
            voteAverage = voteAverage ?: 0.0,
            voteCount = voteCount ?: 0,
            genreNames = genreIds.orEmpty().mapNotNull { genreMap[it] }.take(3)
        )
    }

    private suspend fun <T> runSafely(block: suspend () -> T): Result<T> {
        return try {
            Result.success(block())
        } catch (e: MissingTmdbApiKeyException) {
            Result.failure(e)
        } catch (e: HttpException) {
            val message = when (e.code()) {
                401 -> "Invalid TMDB API key. Please check TMDB_API_KEY in AI Studio Secrets."
                404 -> "Requested movie data was not found."
                429 -> "TMDB rate limit reached. Please try again in a moment."
                else -> "TMDB service error (${e.code()})."
            }
            Result.failure(IllegalStateException(message, e))
        } catch (e: IOException) {
            Result.failure(IllegalStateException("Network connection unavailable. Check your internet and retry.", e))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    companion object {
        private const val TMDB_IMAGE_BASE = "https://image.tmdb.org/t/p"
    }
}
