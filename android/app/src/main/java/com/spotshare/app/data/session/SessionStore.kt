package com.spotshare.app.data.session

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val Context.dataStore by preferencesDataStore(name = "session")

data class Session(val token: String, val userId: Int, val username: String)

class SessionStore(private val context: Context, scope: CoroutineScope) {

    private object Keys {
        val TOKEN = stringPreferencesKey("token")
        val USER_ID = intPreferencesKey("user_id")
        val USERNAME = stringPreferencesKey("username")
        val LAST_NOTIFICATION = intPreferencesKey("last_notification_id")
    }

    private val _session = MutableStateFlow<Session?>(null)
    val session: StateFlow<Session?> = _session.asStateFlow()

    private val _loaded = MutableStateFlow(false)
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    init {
        scope.launch {
            _session.value = read(context.dataStore.data.first())
            _loaded.value = true
        }
    }

    private fun read(prefs: Preferences): Session? {
        val token = prefs[Keys.TOKEN] ?: return null
        val id = prefs[Keys.USER_ID] ?: return null
        val name = prefs[Keys.USERNAME] ?: return null
        return Session(token, id, name)
    }

    suspend fun current(): Session? = read(context.dataStore.data.first())

    suspend fun save(token: String, userId: Int, username: String) {
        context.dataStore.edit {
            it[Keys.TOKEN] = token
            it[Keys.USER_ID] = userId
            it[Keys.USERNAME] = username
        }
        _session.value = Session(token, userId, username)
    }

    suspend fun clear() {
        context.dataStore.edit { it.clear() }
        _session.value = null
    }

    suspend fun lastNotificationId(): Int = context.dataStore.data.first()[Keys.LAST_NOTIFICATION] ?: 0

    suspend fun setLastNotificationId(id: Int) {
        context.dataStore.edit { it[Keys.LAST_NOTIFICATION] = id }
    }
}
