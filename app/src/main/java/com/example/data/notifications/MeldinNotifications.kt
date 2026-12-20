package com.example.data.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.model.NotificationType

/**
 * Manages Android notification channels and permission-safe local notification display.
 * Server-side FCM push delivery requires deploying /functions/index.js with Firebase Cloud Messaging.
 */
object MeldinNotifications {
    const val CHANNEL_NEW_POSTS = "meldin_new_posts"
    const val CHANNEL_FOLLOWERS = "meldin_followers"
    const val CHANNEL_VERIFICATION = "meldin_verification"
    const val CHANNEL_INTERACTIONS = "meldin_interactions"
    const val CHANNEL_ACCOUNT = "meldin_account"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val channels = listOf(
            NotificationChannel(CHANNEL_NEW_POSTS, "New Publications", NotificationManager.IMPORTANCE_DEFAULT),
            NotificationChannel(CHANNEL_FOLLOWERS, "Followers", NotificationManager.IMPORTANCE_DEFAULT),
            NotificationChannel(CHANNEL_VERIFICATION, "Verification Updates", NotificationManager.IMPORTANCE_HIGH),
            NotificationChannel(CHANNEL_INTERACTIONS, "Comments & Likes", NotificationManager.IMPORTANCE_LOW),
            NotificationChannel(CHANNEL_ACCOUNT, "Account & Moderation", NotificationManager.IMPORTANCE_HIGH)
        )
        channels.forEach { manager.createNotificationChannel(it) }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun channelFor(type: NotificationType): String = when (type) {
        NotificationType.NEW_POST -> CHANNEL_NEW_POSTS
        NotificationType.NEW_FOLLOWER -> CHANNEL_FOLLOWERS
        NotificationType.VERIFICATION -> CHANNEL_VERIFICATION
        NotificationType.INTERACTION -> CHANNEL_INTERACTIONS
        NotificationType.ACCOUNT, NotificationType.BROADCAST -> CHANNEL_ACCOUNT
    }

    fun showLocalNotification(
        context: Context,
        id: Int,
        type: NotificationType,
        title: String,
        body: String
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannels(context)
        val notification = NotificationCompat.Builder(context, channelFor(type))
            .setSmallIcon(R.drawable.meldin_logo)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(id, notification)
        }
    }
}
