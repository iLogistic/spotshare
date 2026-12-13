package com.spotshare.app

import android.app.Application
import com.spotshare.app.notifications.NotificationWorker

class SpotShareApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notificationHelper.createChannel()
        NotificationWorker.schedule(this)
    }
}
