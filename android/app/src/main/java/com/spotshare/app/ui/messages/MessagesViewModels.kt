package com.spotshare.app.ui.messages

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spotshare.app.data.model.Conversation
import com.spotshare.app.data.model.Message
import com.spotshare.app.data.model.Post
import com.spotshare.app.data.remote.userMessage
import com.spotshare.app.data.repository.PostRepository
import com.spotshare.app.data.repository.SocialRepository
import com.spotshare.app.data.session.SessionStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

data class ConversationsUiState(
    val loading: Boolean = true,
    val conversations: List<Conversation> = emptyList(),
    val error: String? = null,
)

class ConversationsViewModel(private val social: SocialRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(ConversationsUiState())
    val uiState: StateFlow<ConversationsUiState> = _uiState.asStateFlow()

    fun refresh() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            try {
                _uiState.update { it.copy(loading = false, conversations = social.conversations()) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(loading = false, error = e.userMessage()) }
            }
        }
    }
}

data class ChatUiState(
    val myId: Int? = null,
    val messages: List<Message> = emptyList(),
    val sharedPosts: Map<Int, Post> = emptyMap(),
    val text: String = "",
    val sending: Boolean = false,
    val error: String? = null,
)

class ChatViewModel(
    private val otherUserId: Int,
    private val social: SocialRepository,
    private val posts: PostRepository,
    session: SessionStore,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatUiState(myId = session.session.value?.userId))
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            while (true) {
                poll()
                delay(4_000)
            }
        }
    }

    private suspend fun poll() {
        try {
            val afterId = _uiState.value.messages.lastOrNull()?.id ?: 0
            val fresh = social.messages(otherUserId, afterId)
            if (fresh.isNotEmpty()) addMessages(fresh)
            _uiState.update { it.copy(error = null) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            _uiState.update { it.copy(error = e.userMessage()) }
        }
    }

    private suspend fun addMessages(new: List<Message>) {
        _uiState.update { s -> s.copy(messages = (s.messages + new).distinctBy { it.id }.sortedBy { it.id }) }
        val missing = new.mapNotNull { it.postId }.filter { it !in _uiState.value.sharedPosts }.distinct()
        if (missing.isNotEmpty()) {
            try {
                val found = posts.byIds(missing).associateBy { it.id }
                _uiState.update { it.copy(sharedPosts = it.sharedPosts + found) }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }

    fun onText(text: String) = _uiState.update { it.copy(text = text.take(1000)) }

    fun send() {
        val text = _uiState.value.text.trim()
        if (text.isEmpty() || _uiState.value.sending) return
        viewModelScope.launch {
            _uiState.update { it.copy(sending = true) }
            try {
                val message = social.send(otherUserId, text)
                _uiState.update { it.copy(text = "") }
                addMessages(listOf(message))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(error = e.userMessage()) }
            } finally {
                _uiState.update { it.copy(sending = false) }
            }
        }
    }
}
