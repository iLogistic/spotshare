package com.spotshare.app.data.repository

import com.spotshare.app.data.local.PostDao
import com.spotshare.app.data.model.AuthResponse
import com.spotshare.app.data.model.LoginRequest
import com.spotshare.app.data.model.RegisterRequest
import com.spotshare.app.data.model.UpdateProfileRequest
import com.spotshare.app.data.model.User
import com.spotshare.app.data.remote.NotificationsApi
import com.spotshare.app.data.remote.UsersApi
import com.spotshare.app.data.session.SessionStore

class UserRepository(
    private val api: UsersApi,
    private val notificationsApi: NotificationsApi,
    private val session: SessionStore,
    private val postDao: PostDao,
) {
    suspend fun login(username: String, password: String) {
        onLoggedIn(api.login(LoginRequest(username.trim(), password)))
    }

    suspend fun register(username: String, password: String, description: String, interests: List<String>) {
        onLoggedIn(api.register(RegisterRequest(username.trim(), password, description.trim(), interests)))
    }

    private suspend fun onLoggedIn(response: AuthResponse) {
        session.save(response.token, response.user.id, response.user.username)
        postDao.clearAll()
        runCatching { notificationsApi.unreadCount().latestId }
            .onSuccess { session.setLastNotificationId(it) }
    }

    suspend fun logout() {
        session.clear()
        postDao.clearAll()
    }

    suspend fun user(id: Int): User = api.user(id)

    suspend fun updateProfile(description: String, interests: List<String>): User =
        api.updateMe(UpdateProfileRequest(description.trim(), interests))

    suspend fun search(query: String): List<User> = api.search(query.trim())
}
