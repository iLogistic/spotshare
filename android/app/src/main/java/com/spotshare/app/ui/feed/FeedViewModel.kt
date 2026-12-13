package com.spotshare.app.ui.feed

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spotshare.app.data.model.Post
import com.spotshare.app.data.remote.userMessage
import com.spotshare.app.data.repository.PostRepository
import com.spotshare.app.data.session.SessionStore
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

data class FeedUiState(
    val posts: List<Post> = emptyList(),
    val category: String? = null,
    val mode: String = "",
    val degraded: Boolean = false,
    val fromCache: Boolean = false,
    val loading: Boolean = true,
    val error: String? = null,
)

class FeedViewModel(
    private val repository: PostRepository,
    session: SessionStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(FeedUiState())
    val uiState: StateFlow<FeedUiState> = _uiState.asStateFlow()

    private var loadJob: Job? = null

    init {
        viewModelScope.launch {
            session.session.map { it?.userId }.distinctUntilChanged().collect { load() }
        }
    }

    fun selectCategory(category: String?) {
        _uiState.update { it.copy(category = category) }
        load()
    }

    fun refresh() = load()

    private fun load() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            try {
                val result = repository.feed(_uiState.value.category)
                _uiState.update {
                    it.copy(
                        posts = result.posts,
                        mode = result.mode,
                        degraded = result.degraded,
                        fromCache = result.fromCache,
                        loading = false,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(loading = false, error = e.userMessage()) }
            }
        }
    }
}
