package com.spotshare.app.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spotshare.app.data.model.Post
import com.spotshare.app.data.model.Stats
import com.spotshare.app.data.remote.userMessage
import com.spotshare.app.data.repository.InteractionRepository
import com.spotshare.app.data.repository.PostRepository
import com.spotshare.app.data.session.SessionStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

data class DashboardUiState(
    val loading: Boolean = true,
    val posts: List<Post> = emptyList(),
    val stats: Stats? = null,
    val statsUnavailable: Boolean = false,
    val error: String? = null,
)

class DashboardViewModel(
    private val posts: PostRepository,
    private val interactions: InteractionRepository,
    session: SessionStore,
) : ViewModel() {

    private val myId = session.session.value?.userId

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        val id = myId ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            val myPosts = try {
                posts.byAuthor(id).posts
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(loading = false, error = e.userMessage()) }
                return@launch
            }
            if (myPosts.isEmpty()) {
                _uiState.update { it.copy(loading = false, posts = emptyList(), stats = null) }
                return@launch
            }
            try {
                val stats = interactions.stats(myPosts.map { it.id })
                _uiState.update { it.copy(loading = false, posts = myPosts, stats = stats, statsUnavailable = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _uiState.update { it.copy(loading = false, posts = myPosts, statsUnavailable = true) }
            }
        }
    }
}
