package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.MovieDetail
import com.example.data.model.MovieSummary
import com.example.data.model.WatchlistMovie
import com.example.data.repository.WatchlistRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface WatchlistUiState {
    data object Loading : WatchlistUiState
    data class Success(val movies: List<WatchlistMovie>) : WatchlistUiState
    data class Error(val message: String) : WatchlistUiState
}

class WatchlistViewModel(
    private val repository: WatchlistRepository,
    private val currentUserId: String
) : ViewModel() {

    val watchlistState: StateFlow<WatchlistUiState> = repository.observeWatchlist(currentUserId)
        .map<List<WatchlistMovie>, WatchlistUiState> { WatchlistUiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing watchlist", rootError)
            emit(WatchlistUiState.Error(rootError.message ?: "Failed to load watchlist"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = WatchlistUiState.Loading
        )

    val savedMovieIds: StateFlow<Set<Int>> = watchlistState
        .map { state ->
            when (state) {
                is WatchlistUiState.Success -> state.movies.map { it.movieId.toInt() }.toSet()
                else -> emptySet()
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptySet()
        )

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun toggleWatchlist(movie: MovieSummary) {
        val isSaved = savedMovieIds.value.contains(movie.id)
        viewModelScope.launch {
            val result = if (isSaved) {
                repository.removeFromWatchlist(currentUserId, movie.id)
            } else {
                repository.addToWatchlist(currentUserId, movie)
            }
            result
                .onSuccess {
                    _statusMessage.value = if (isSaved) {
                        "Removed \"${movie.title}\" from My List"
                    } else {
                        "Saved \"${movie.title}\" to My List"
                    }
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to update My List"
                }
        }
    }

    fun toggleWatchlistDetail(movie: MovieDetail) {
        val isSaved = savedMovieIds.value.contains(movie.id)
        viewModelScope.launch {
            val result = if (isSaved) {
                repository.removeFromWatchlist(currentUserId, movie.id)
            } else {
                repository.addDetailToWatchlist(currentUserId, movie)
            }
            result
                .onSuccess {
                    _statusMessage.value = if (isSaved) {
                        "Removed \"${movie.title}\" from My List"
                    } else {
                        "Saved \"${movie.title}\" to My List"
                    }
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to update My List"
                }
        }
    }

    fun removeFromWatchlist(movieId: Int, title: String) {
        viewModelScope.launch {
            repository.removeFromWatchlist(currentUserId, movieId)
                .onSuccess {
                    _statusMessage.value = "Removed \"$title\" from My List"
                }
                .onFailure { err ->
                    _statusMessage.value = err.localizedMessage ?: "Failed to remove movie"
                }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    private companion object {
        const val TAG = "WatchlistVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
