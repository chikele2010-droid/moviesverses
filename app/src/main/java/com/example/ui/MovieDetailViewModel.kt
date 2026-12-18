package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.MovieDetail
import com.example.data.model.MovieTrailer
import com.example.data.repository.MissingTmdbApiKeyException
import com.example.data.repository.MovieRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface MovieDetailContentState {
    data object Loading : MovieDetailContentState
    data object MissingApiKey : MovieDetailContentState
    data class Error(val message: String) : MovieDetailContentState
    data class Success(val movie: MovieDetail) : MovieDetailContentState
}

data class MovieDetailUiState(
    val contentState: MovieDetailContentState = MovieDetailContentState.Loading,
    val activeTrailer: MovieTrailer? = null
)

class MovieDetailViewModel(
    private val movieId: Int,
    private val repository: MovieRepository = MovieRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(MovieDetailUiState())
    val uiState: StateFlow<MovieDetailUiState> = _uiState.asStateFlow()

    init {
        loadMovieDetail()
    }

    fun loadMovieDetail() {
        _uiState.update { it.copy(contentState = MovieDetailContentState.Loading) }
        viewModelScope.launch {
            repository.getMovieDetail(movieId)
                .onSuccess { detail ->
                    _uiState.update {
                        it.copy(contentState = MovieDetailContentState.Success(detail))
                    }
                }
                .onFailure { error ->
                    val nextState = if (error is MissingTmdbApiKeyException) {
                        MovieDetailContentState.MissingApiKey
                    } else {
                        MovieDetailContentState.Error(error.message ?: "Unable to load movie details.")
                    }
                    _uiState.update { it.copy(contentState = nextState) }
                }
        }
    }

    fun openTrailer(trailer: MovieTrailer) {
        _uiState.update { it.copy(activeTrailer = trailer) }
    }

    fun dismissTrailer() {
        _uiState.update { it.copy(activeTrailer = null) }
    }
}
