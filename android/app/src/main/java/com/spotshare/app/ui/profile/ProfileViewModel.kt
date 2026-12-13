package com.spotshare.app.ui.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spotshare.app.data.model.FollowSummary
import com.spotshare.app.data.model.Post
import com.spotshare.app.data.model.User
import com.spotshare.app.data.remote.userMessage
import com.spotshare.app.data.repository.PostRepository
import com.spotshare.app.data.repository.SocialRepository
import com.spotshare.app.data.repository.UserRepository
import com.spotshare.app.data.session.SessionStore
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

data class ProfileUiState(
    val isMe: Boolean = false,
    val loggedIn: Boolean = false,
    val loading: Boolean = true,
    val user: User? = null,
    val userUnavailable: Boolean = false,
    val posts: List<Post> = emptyList(),
    val postsFromCache: Boolean = false,
    val postsError: String? = null,
    val follow: FollowSummary? = null,
    val message: String? = null,
)

class ProfileViewModel(
    private val userId: Int,
    private val users: UserRepository,
    private val posts: PostRepository,
    private val social: SocialRepository,
    session: SessionStore,
) : ViewModel() {

    private val me = session.session.value

    private val _uiState = MutableStateFlow(
        ProfileUiState(isMe = me?.userId == userId, loggedIn = me != null),
    )
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true) }
            val user = async { runCatching { users.user(userId) } }
            val postList = async { runCatching { posts.byAuthor(userId) } }
            val follow = async { runCatching { social.followSummary(userId) } }

            val userResult = user.await()
            val postsResult = postList.await()
            val followResult = follow.await()
            _uiState.update { s ->
                s.copy(
                    loading = false,
                    user = userResult.getOrNull() ?: s.user,
                    userUnavailable = userResult.isFailure,
                    posts = postsResult.getOrNull()?.posts ?: s.posts,
                    postsFromCache = postsResult.getOrNull()?.fromCache ?: false,
                    postsError = postsResult.exceptionOrNull()?.userMessage(),
                    follow = followResult.getOrNull() ?: s.follow,
                )
            }
        }
    }

    fun toggleFollow() {
        val current = _uiState.value.follow ?: return
        viewModelScope.launch {
            try {
                val updated = social.setFollowing(userId, current.isFollowing != true)
                _uiState.update { it.copy(follow = updated) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(message = e.userMessage()) }
            }
        }
    }

    fun logout() {
        viewModelScope.launch { users.logout() }
    }

    fun messageShown() = _uiState.update { it.copy(message = null) }
}
