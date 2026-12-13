package com.spotshare.app.ui.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spotshare.app.data.model.Post
import com.spotshare.app.data.model.User
import com.spotshare.app.data.remote.userMessage
import com.spotshare.app.data.repository.PostRepository
import com.spotshare.app.data.repository.UserRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

val SORT_OPTIONS = listOf(
    "trending" to "Trending",
    "recent" to "Newest",
    "rating" to "Top rated",
    "views" to "Most viewed",
    "interactions" to "Most active",
)

data class ExploreUiState(
    val query: String = "",
    val tab: Int = 0,
    val category: String? = null,
    val type: String? = null,
    val sort: String = "trending",
    val posts: List<Post> = emptyList(),
    val users: List<User> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
)

class ExploreViewModel(
    private val posts: PostRepository,
    private val users: UserRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExploreUiState())
    val uiState: StateFlow<ExploreUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    init {
        search()
    }

    fun onQuery(query: String) {
        _uiState.update { it.copy(query = query) }
        search(debounce = true)
    }

    fun onTab(tab: Int) = change { it.copy(tab = tab) }
    fun onCategory(category: String?) = change { it.copy(category = category) }
    fun onType(type: String?) = change { it.copy(type = type) }
    fun onSort(sort: String) = change { it.copy(sort = sort) }

    private fun change(transform: (ExploreUiState) -> ExploreUiState) {
        _uiState.update(transform)
        search()
    }

    private fun search(debounce: Boolean = false) {
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            if (debounce) delay(350)
            val s = _uiState.value
            _uiState.update { it.copy(loading = true, error = null) }
            try {
                if (s.tab == 0) {
                    val result = posts.search(s.query, s.category, s.type, s.sort)
                    _uiState.update { it.copy(posts = result, loading = false) }
                } else {
                    val result = users.search(s.query)
                    _uiState.update { it.copy(users = result, loading = false) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(loading = false, error = e.userMessage()) }
            }
        }
    }
}
