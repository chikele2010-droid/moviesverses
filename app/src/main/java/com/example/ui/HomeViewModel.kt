package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.Genre
import com.example.data.model.HomeFeed
import com.example.data.model.MovieSummary
import com.example.data.model.MovieTrailer
import com.example.data.model.TrendingWindow
import com.example.data.repository.MissingTmdbApiKeyException
import com.example.data.repository.MovieRepository
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface HomeContentState {
    data object Loading : HomeContentState
    data object MissingApiKey : HomeContentState
    data class Error(val message: String) : HomeContentState
    data class Success(val feed: HomeFeed) : HomeContentState
}

data class HomeUiState(
    val contentState: HomeContentState = HomeContentState.Loading,
    val trendingWindow: TrendingWindow = TrendingWindow.TODAY,
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val searchResults: List<MovieSummary> = emptyList(),
    val searchError: String? = null,
    val selectedGenre: Genre? = null,
    val isLoadingGenre: Boolean = false,
    val genreResults: List<MovieSummary> = emptyList(),
    val activeTrailer: MovieTrailer? = null,
    val isLoadingHeroTrailer: Boolean = false,
    val snackbarMessage: String? = null
)

@OptIn(FlowPreview::class)
class HomeViewModel(
    private val repository: MovieRepository = MovieRepository()
) : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    private val queryFlow = MutableStateFlow("")
    private var immediateSearchJob: Job? = null

    init {
        loadHomeFeed()
        observeSearchQueries()
    }

    private fun observeSearchQueries() {
        viewModelScope.launch {
            queryFlow
                .debounce(350L)
                .distinctUntilChanged()
                .collectLatest { query ->
                    executeSearch(query.trim())
                }
        }
    }

    private suspend fun executeSearch(trimmed: String) {
        if (trimmed.isEmpty()) {
            _uiState.update {
                it.copy(isSearching = false, searchResults = emptyList(), searchError = null)
            }
            return
        }
        _uiState.update { it.copy(isSearching = true, searchError = null) }
        repository.searchMovies(trimmed)
            .onSuccess { movies ->
                if (_uiState.value.searchQuery.trim() == trimmed) {
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            searchResults = movies,
                            searchError = null
                        )
                    }
                }
            }
            .onFailure { error ->
                if (_uiState.value.searchQuery.trim() == trimmed) {
                    val msg = if (error is MissingTmdbApiKeyException) {
                        "Add TMDB_API_KEY in AI Studio Secrets to search movies."
                    } else {
                        error.message ?: "Search failed"
                    }
                    _uiState.update {
                        it.copy(
                            isSearching = false,
                            searchError = msg
                        )
                    }
                }
            }
    }

    fun loadHomeFeed() {
        val window = _uiState.value.trendingWindow
        _uiState.update { it.copy(contentState = HomeContentState.Loading) }
        viewModelScope.launch {
            repository.getHomeFeed(window)
                .onSuccess { feed ->
                    _uiState.update { it.copy(contentState = HomeContentState.Success(feed)) }
                }
                .onFailure { error ->
                    val nextState = if (error is MissingTmdbApiKeyException) {
                        HomeContentState.MissingApiKey
                    } else {
                        HomeContentState.Error(error.message ?: "Unable to load movies.")
                    }
                    _uiState.update { it.copy(contentState = nextState) }
                }
        }
    }

    fun setTrendingWindow(window: TrendingWindow) {
        if (_uiState.value.trendingWindow == window) return
        _uiState.update { it.copy(trendingWindow = window) }
        val currentContent = _uiState.value.contentState
        if (currentContent is HomeContentState.Success) {
            viewModelScope.launch {
                repository.getTrendingOnly(window)
                    .onSuccess { updatedTrending ->
                        _uiState.update { state ->
                            val latest = state.contentState
                            if (latest is HomeContentState.Success) {
                                state.copy(
                                    contentState = HomeContentState.Success(
                                        latest.feed.copy(trending = updatedTrending)
                                    )
                                )
                            } else {
                                state
                            }
                        }
                    }
            }
        } else {
            loadHomeFeed()
        }
    }

    fun onSearchQueryChanged(query: String) {
        immediateSearchJob?.cancel()
        val hasQuery = query.trim().isNotEmpty()
        _uiState.update {
            it.copy(
                searchQuery = query,
                isSearching = hasQuery,
                searchError = null
            )
        }
        queryFlow.value = query
    }

    fun submitSearch() {
        val trimmed = _uiState.value.searchQuery.trim()
        immediateSearchJob?.cancel()
        immediateSearchJob = viewModelScope.launch {
            executeSearch(trimmed)
        }
    }

    fun clearSearch() {
        immediateSearchJob?.cancel()
        _uiState.update {
            it.copy(
                searchQuery = "",
                isSearching = false,
                searchResults = emptyList(),
                searchError = null
            )
        }
        queryFlow.value = ""
    }

    fun selectGenre(genre: Genre?) {
        val current = _uiState.value.selectedGenre
        val nextGenre = if (current?.id == genre?.id) null else genre
        _uiState.update {
            it.copy(
                selectedGenre = nextGenre,
                isLoadingGenre = nextGenre != null,
                genreResults = if (nextGenre == null) emptyList() else it.genreResults
            )
        }
        if (nextGenre == null) return

        viewModelScope.launch {
            repository.discoverByGenre(nextGenre.id)
                .onSuccess { movies ->
                    _uiState.update {
                        it.copy(isLoadingGenre = false, genreResults = movies)
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLoadingGenre = false,
                            snackbarMessage = error.message ?: "Could not load ${nextGenre.name} movies."
                        )
                    }
                }
        }
    }

    fun playHeroTrailer(movieId: Int) {
        if (_uiState.value.isLoadingHeroTrailer) return
        _uiState.update { it.copy(isLoadingHeroTrailer = true) }
        viewModelScope.launch {
            repository.getMovieDetail(movieId)
                .onSuccess { detail ->
                    val trailer = detail.primaryTrailer
                    _uiState.update {
                        it.copy(
                            isLoadingHeroTrailer = false,
                            activeTrailer = trailer,
                            snackbarMessage = if (trailer == null) {
                                "No YouTube trailer available for ${detail.title}."
                            } else null
                        )
                    }
                }
                .onFailure { error ->
                    _uiState.update {
                        it.copy(
                            isLoadingHeroTrailer = false,
                            snackbarMessage = error.message ?: "Could not load trailer."
                        )
                    }
                }
        }
    }

    fun dismissTrailer() {
        _uiState.update { it.copy(activeTrailer = null) }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }
}
