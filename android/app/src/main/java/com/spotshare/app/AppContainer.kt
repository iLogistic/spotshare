package com.spotshare.app

import android.content.Context
import com.spotshare.app.data.local.AppDatabase
import com.spotshare.app.data.remote.NetworkModule
import com.spotshare.app.data.repository.InteractionRepository
import com.spotshare.app.data.repository.NotificationRepository
import com.spotshare.app.data.repository.PostRepository
import com.spotshare.app.data.repository.SocialRepository
import com.spotshare.app.data.repository.UserRepository
import com.spotshare.app.data.session.SessionStore
import com.spotshare.app.device.LocationProvider
import com.spotshare.app.device.NetworkMonitor
import com.spotshare.app.device.TiltSensor
import com.spotshare.app.notifications.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(context: Context) {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val session = SessionStore(context, appScope)
    val network: NetworkModule = NetworkModule(
        baseUrl = BuildConfig.API_BASE_URL,
        tokenProvider = { session.session.value?.token },
        onTokenRejected = { token ->
            appScope.launch {
                if (session.session.value?.token == token) userRepository.logout()
            }
        },
    )
    private val database = AppDatabase.create(context)

    val networkMonitor = NetworkMonitor(context)
    val locationProvider = LocationProvider(context)
    val tiltSensor = TiltSensor(context)
    val notificationHelper = NotificationHelper(context)

    val userRepository: UserRepository = UserRepository(network.users, network.notifications, session, database.postDao())
    val postRepository = PostRepository(network.content, database.postDao(), context.contentResolver)
    val interactionRepository = InteractionRepository(network.interactions)
    val socialRepository = SocialRepository(network.social)
    val notificationRepository = NotificationRepository(network.notifications, session)
}
