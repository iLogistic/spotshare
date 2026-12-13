package com.spotshare.app.ui.lists

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spotshare.app.data.model.FavoriteList
import com.spotshare.app.data.model.Post
import com.spotshare.app.data.remote.userMessage
import com.spotshare.app.data.repository.PostRepository
import com.spotshare.app.data.repository.SocialRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

data class ListsUiState(
    val loading: Boolean = true,
    val lists: List<FavoriteList> = emptyList(),
    val newName: String = "",
    val error: String? = null,
)

class ListsViewModel(private val social: SocialRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(ListsUiState())
    val uiState: StateFlow<ListsUiState> = _uiState.asStateFlow()

    fun load() = act {
        _uiState.update { it.copy(loading = true, error = null) }
        _uiState.update { it.copy(lists = social.lists(), loading = false) }
    }

    fun onNewName(name: String) = _uiState.update { it.copy(newName = name.take(40)) }

    fun create() {
        val name = _uiState.value.newName.trim()
        if (name.isEmpty()) return
        act {
            val list = social.createList(name)
            _uiState.update { it.copy(lists = (it.lists + list).sortedBy { l -> l.name.lowercase() }, newName = "") }
        }
    }

    fun delete(listId: Int) = act {
        social.deleteList(listId)
        _uiState.update { s -> s.copy(lists = s.lists.filterNot { it.id == listId }) }
    }

    private fun act(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(loading = false, error = e.userMessage()) }
            }
        }
    }
}

data class ListDetailUiState(
    val loading: Boolean = true,
    val name: String = "",
    val posts: List<Post> = emptyList(),
    val error: String? = null,
)

class ListDetailViewModel(
    private val listId: Int,
    private val social: SocialRepository,
    private val postRepository: PostRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ListDetailUiState())
    val uiState: StateFlow<ListDetailUiState> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        viewModelScope.launch {
            _uiState.update { it.copy(loading = true, error = null) }
            try {
                val list = social.list(listId)
                val posts = postRepository.byIds(list.postIds)
                val byId = posts.associateBy { it.id }
                _uiState.update {
                    it.copy(loading = false, name = list.name, posts = list.postIds.mapNotNull { id -> byId[id] })
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(loading = false, error = e.userMessage()) }
            }
        }
    }

    fun remove(postId: Int) {
        viewModelScope.launch {
            try {
                social.setInList(listId, postId, false)
                _uiState.update { s -> s.copy(posts = s.posts.filterNot { it.id == postId }) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(error = e.userMessage()) }
            }
        }
    }
}
