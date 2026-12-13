package com.spotshare.app.ui.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spotshare.app.data.repository.NotificationRepository
import com.spotshare.app.data.session.Session
import com.spotshare.app.data.session.SessionStore
import com.spotshare.app.device.NetworkMonitor
import com.spotshare.app.device.NetworkStatus
import com.spotshare.app.notifications.NotificationHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

data class MainUiState(
    val loaded: Boolean = false,
    val session: Session? = null,
    val unread: Int = 0,
    val network: NetworkStatus = NetworkStatus(isOnline = true, isMetered = false),
)

class MainViewModel(
    private val sessionStore: SessionStore,
    private val notifications: NotificationRepository,
    private val notificationHelper: NotificationHelper,
    networkMonitor: NetworkMonitor,
) : ViewModel() {

    private val unread = MutableStateFlow(0)

    val uiState: StateFlow<MainUiState> = combine(
        sessionStore.loaded, sessionStore.session, unread, networkMonitor.status,
    ) { loaded, session, unreadCount, network ->
        MainUiState(loaded, session, unreadCount, network)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, MainUiState())

    init {
        viewModelScope.launch {
            sessionStore.session.collectLatest { session ->
                unread.value = 0
                if (session == null) return@collectLatest
                while (true) {
                    poll()
                    delay(20_000)
                }
            }
        }
    }

    private suspend fun poll() {
        try {
            notifications.fetchNew().forEach(notificationHelper::show)
            unread.value = notifications.unreadCount()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    fun refreshUnread() {
        viewModelScope.launch {
            try {
                unread.value = notifications.unreadCount()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
            }
        }
    }
}
