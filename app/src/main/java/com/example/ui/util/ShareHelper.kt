package com.example.ui.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.data.model.MovieDetail
import com.example.data.model.MovieSummary
import com.example.data.model.MovieTrailer

object ShareHelper {

    fun shareMovieSummary(context: Context, movie: MovieSummary) {
        val shareText = buildString {
            append("🎬 ${movie.title} (${movie.releaseYear})")
            if (movie.voteAverage > 0.0) {
                append(" • ★ ${movie.formattedRating}/10")
            }
            if (movie.overview.isNotBlank()) {
                append("\n\n")
                append(movie.overview.take(180))
                if (movie.overview.length > 180) append("…")
            }
            append("\n\nDiscover on TMDB: ${movie.tmdbWebUrl}")
        }
        launchShareSheet(context, shareText, "Share ${movie.title}")
    }

    fun shareMovieDetail(context: Context, movie: MovieDetail) {
        val shareText = buildString {
            append("🎬 ${movie.title} (${movie.releaseYear})")
            if (movie.voteAverage > 0.0) {
                append(" • ★ ${movie.formattedRating}/10")
            }
            movie.formattedRuntime?.let { append(" • $it") }
            if (movie.overview.isNotBlank()) {
                append("\n\n")
                append(movie.overview.take(200))
                if (movie.overview.length > 200) append("…")
            }
            movie.primaryTrailer?.let { trailer ->
                append("\n\nWatch Trailer: ${trailer.watchUrl}")
            }
            append("\nMore info: ${movie.tmdbWebUrl}")
        }
        launchShareSheet(context, shareText, "Share ${movie.title}")
    }

    fun shareTrailer(context: Context, movieTitle: String, trailer: MovieTrailer) {
        val shareText = "🎬 Watch \"${trailer.name}\" for $movieTitle on YouTube:\n${trailer.watchUrl}"
        launchShareSheet(context, shareText, "Share Trailer")
    }

    fun openYouTubeExternal(context: Context, trailer: MovieTrailer) {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(trailer.watchUrl)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No browser or YouTube app available", Toast.LENGTH_SHORT).show()
        }
    }

    private fun launchShareSheet(context: Context, text: String, chooserTitle: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(chooser)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(context, "No sharing app found", Toast.LENGTH_SHORT).show()
        }
    }
}
