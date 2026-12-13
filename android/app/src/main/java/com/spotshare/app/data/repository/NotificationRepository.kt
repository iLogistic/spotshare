package com.spotshare.app.data.repository

import com.spotshare.app.data.model.AppNotification
import com.spotshare.app.data.remote.NotificationsApi
import com.spotshare.app.data.remote.orThrow
import com.spotshare.app.data.session.SessionStore

class NotificationRepository(
    private val api: NotificationsApi,
    private val session: SessionStore,
) {
    suspend fun list(): List<AppNotification> = api.list()

    suspend fun unreadCount(): Int = api.unreadCount().unread

    suspend fun markAllRead() = api.readAll().orThrow()

    suspend fun fetchNew(): List<AppNotification> {
        val fresh = api.list(afterId = session.lastNotificationId())
        fresh.maxOfOrNull { it.id }?.let { session.setLastNotificationId(it) }
        return fresh
    }
}
