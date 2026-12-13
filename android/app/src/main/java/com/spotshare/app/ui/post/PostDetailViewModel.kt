package com.spotshare.app.ui.post

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spotshare.app.data.model.Comment
import com.spotshare.app.data.model.FavoriteList
import com.spotshare.app.data.model.Post
import com.spotshare.app.data.model.PostSummary
import com.spotshare.app.data.model.UserRef
import com.spotshare.app.data.remote.userMessage
import com.spotshare.app.data.repository.InteractionRepository
import com.spotshare.app.data.repository.PostRepository
import com.spotshare.app.data.repository.SocialRepository
import com.spotshare.app.data.session.SessionStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

data class PostDetailUiState(
    val post: Post? = null,
    val fromCache: Boolean = false,
    val loading: Boolean = true,
    val error: String? = null,
    val myUserId: Int? = null,
    val summary: PostSummary? = null,
    val comments: List<Comment> = emptyList(),
    val interactionsUnavailable: Boolean = false,
    val interactionsLoaded: Boolean = false,
    val commentText: String = "",
    val sending: Boolean = false,
    val lists: List<FavoriteList> = emptyList(),
    val listsContaining: Set<Int> = emptySet(),
    val following: List<UserRef> = emptyList(),
    val message: String? = null,
    val deleted: Boolean = false,
)

class PostDetailViewModel(
    private val postId: Int,
    private val posts: PostRepository,
    private val interactions: InteractionRepository,
    private val social: SocialRepository,
    session: SessionStore,
) : ViewModel() {

    private val me = session.session.value

    private val _uiState = MutableStateFlow(PostDetailUiState(myUserId = me?.userId))
    val uiState: StateFlow<PostDetailUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            try {
                val (post, fromCache) = posts.post(postId)
                _uiState.update { it.copy(post = post, fromCache = fromCache, loading = false) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(loading = false, error = e.userMessage()) }
                return@launch
            }
            try {
                interactions.registerView(postId)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
            loadInteractions()
        }
    }

    private suspend fun loadInteractions() {
        try {
            val summary = interactions.summary(postId)
            val comments = interactions.comments(postId)
            _uiState.update { it.copy(summary = summary, comments = comments, interactionsUnavailable = false, interactionsLoaded = true) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            _uiState.update { it.copy(interactionsUnavailable = true, interactionsLoaded = true) }
        }
    }

    fun rate(stars: Int) = act {
        val current = _uiState.value.summary?.myRating
        val summary = if (current == stars) interactions.removeRating(postId) else interactions.rate(postId, stars)
        _uiState.update { it.copy(summary = summary) }
    }

    fun react(value: Int) = act {
        val current = _uiState.value.summary?.myReaction
        val summary = interactions.react(postId, if (current == value) null else value)
        _uiState.update { it.copy(summary = summary) }
    }

    fun onCommentText(text: String) = _uiState.update { it.copy(commentText = text.take(500)) }

    fun sendComment() {
        val text = _uiState.value.commentText.trim()
        if (text.isEmpty() || _uiState.value.sending) return
        act {
            _uiState.update { it.copy(sending = true) }
            try {
                val comment = interactions.addComment(postId, text)
                _uiState.update { s ->
                    s.copy(
                        comments = s.comments + comment,
                        commentText = "",
                        summary = s.summary?.let { it.copy(comments = it.comments + 1) },
                    )
                }
            } finally {
                _uiState.update { it.copy(sending = false) }
            }
        }
    }

    fun deleteComment(commentId: Int) = act {
        interactions.deleteComment(commentId)
        _uiState.update { s -> s.copy(comments = s.comments.filterNot { it.id == commentId }) }
    }

    fun deletePost() = act {
        posts.delete(postId)
        _uiState.update { it.copy(deleted = true) }
    }

    fun loadLists() = act {
        val lists = social.lists()
        val containing = social.listsContaining(postId).toSet()
        _uiState.update { it.copy(lists = lists, listsContaining = containing) }
    }

    fun setInList(listId: Int, inList: Boolean) = act {
        social.setInList(listId, postId, inList)
        _uiState.update {
            it.copy(listsContaining = if (inList) it.listsContaining + listId else it.listsContaining - listId)
        }
    }

    fun createListAndSave(name: String) = act {
        if (name.isBlank()) return@act
        val list = social.createList(name)
        social.setInList(list.id, postId, true)
        _uiState.update {
            it.copy(lists = it.lists + list, listsContaining = it.listsContaining + list.id)
        }
    }

    fun loadFollowing() = act {
        val userId = me?.userId ?: return@act
        _uiState.update { it.copy(following = social.following(userId)) }
    }

    fun share(userIds: List<Int>, text: String) = act {
        social.share(postId, userIds, text)
        val who = if (userIds.size == 1) "1 person" else "${userIds.size} people"
        _uiState.update { it.copy(message = "Shared with $who") }
    }

    fun messageShown() = _uiState.update { it.copy(message = null) }

    private fun act(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(message = e.userMessage()) }
            }
        }
    }
}
