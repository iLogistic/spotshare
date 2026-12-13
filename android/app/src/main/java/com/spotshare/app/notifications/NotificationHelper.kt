package com.spotshare.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.spotshare.app.MainActivity
import com.spotshare.app.R
import com.spotshare.app.data.model.AppNotification

const val CHANNEL_ID = "activity"
const val EXTRA_POST_ID = "post_id"

class NotificationHelper(private val context: Context) {

    fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID, "Activity", NotificationManager.IMPORTANCE_DEFAULT,
        ).apply { description = "New posts, comments, likes, followers and messages" }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun canPost(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    fun show(notification: AppNotification) {
        if (!canPost()) return

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            notification.postId?.let { putExtra(EXTRA_POST_ID, it) }
        }
        val pending = PendingIntent.getActivity(
            context, notification.id, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val built = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(titleFor(notification.type))
            .setContentText(notification.text)
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notification.id, built)
        } catch (_: SecurityException) {
        }
    }

    private fun titleFor(type: String) = when (type) {
        "new_post" -> "New spot"
        "comment" -> "New comment"
        "rating" -> "New rating"
        "like" -> "New like"
        "follow" -> "New follower"
        "message" -> "New message"
        "share" -> "Someone shared a spot"
        else -> "SpotShare"
    }
}
