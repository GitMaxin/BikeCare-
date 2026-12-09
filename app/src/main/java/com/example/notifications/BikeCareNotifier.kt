package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object BikeCareNotifier {

    private const val TAG = "BikeCareNotifier"

    const val CHANNEL_WEAR_ALERTS = "bikecare_wear_alerts"
    const val CHANNEL_STRAVA_SYNC = "bikecare_strava_sync"
    const val CHANNEL_SEALANT_REMINDER = "bikecare_sealant_reminder"
    const val CHANNEL_LUBE_CARE = "bikecare_lube_care"

    const val EXTRA_TARGET_BIKE_ID = "extra_target_bike_id"

    private const val STRAVA_SYNC_NOTIFICATION_ID = 2001
    private const val TEST_NOTIFICATION_ID = 9001

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val appContext = context.applicationContext
        val manager = appContext.getSystemService(NotificationManager::class.java) ?: return

        val wearChannel = NotificationChannel(
            CHANNEL_WEAR_ALERTS,
            appContext.getString(R.string.channel_wear_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = appContext.getString(R.string.channel_wear_desc)
        }

        val stravaChannel = NotificationChannel(
            CHANNEL_STRAVA_SYNC,
            appContext.getString(R.string.channel_strava_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = appContext.getString(R.string.channel_strava_desc)
        }

        val sealantChannel = NotificationChannel(
            CHANNEL_SEALANT_REMINDER,
            appContext.getString(R.string.channel_sealant_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = appContext.getString(R.string.channel_sealant_desc)
        }

        val lubeChannel = NotificationChannel(
            CHANNEL_LUBE_CARE,
            appContext.getString(R.string.channel_lube_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = appContext.getString(R.string.channel_lube_desc)
        }

        manager.createNotificationChannels(
            listOf(wearChannel, stravaChannel, sealantChannel, lubeChannel)
        )
    }

    fun hasSystemPermission(context: Context): Boolean {
        val runtimeGranted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        return runtimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun notifyWearAlert(
        context: Context,
        componentId: String,
        bikeId: String,
        title: String,
        body: String,
        isCritical: Boolean
    ) {
        val notificationId = 10_000 + (componentId.hashCode() and 0x7FFF)
        postNotification(
            context = context,
            channelId = CHANNEL_WEAR_ALERTS,
            notificationId = notificationId,
            title = title,
            body = body,
            priority = if (isCritical) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT,
            targetBikeId = bikeId
        )
    }

    fun notifyStravaSync(
        context: Context,
        title: String,
        body: String,
        targetBikeId: String? = null
    ) {
        postNotification(
            context = context,
            channelId = CHANNEL_STRAVA_SYNC,
            notificationId = STRAVA_SYNC_NOTIFICATION_ID,
            title = title,
            body = body,
            priority = NotificationCompat.PRIORITY_DEFAULT,
            targetBikeId = targetBikeId
        )
    }

    fun notifySealantReminder(
        context: Context,
        componentId: String,
        bikeId: String,
        title: String,
        body: String
    ) {
        val notificationId = 50_000 + (componentId.hashCode() and 0x7FFF)
        postNotification(
            context = context,
            channelId = CHANNEL_SEALANT_REMINDER,
            notificationId = notificationId,
            title = title,
            body = body,
            priority = NotificationCompat.PRIORITY_DEFAULT,
            targetBikeId = bikeId
        )
    }

    fun notifyLubeCare(
        context: Context,
        bikeId: String,
        isPostRain: Boolean,
        title: String,
        body: String
    ) {
        val base = if (isPostRain) 70_000 else 60_000
        val notificationId = base + (bikeId.hashCode() and 0x3FFF)
        postNotification(
            context = context,
            channelId = CHANNEL_LUBE_CARE,
            notificationId = notificationId,
            title = title,
            body = body,
            priority = NotificationCompat.PRIORITY_DEFAULT,
            targetBikeId = bikeId
        )
    }

    fun notifyTestAlert(context: Context) {
        postNotification(
            context = context,
            channelId = CHANNEL_WEAR_ALERTS,
            notificationId = TEST_NOTIFICATION_ID,
            title = "Notificações do BikeCare ativas!",
            body = "Você receberá avisos quando alguma peça chegar a 20% ou 10%, lembretes de lubrificação da corrente, ao sincronizar com o Strava e para selante se cadastrado.",
            priority = NotificationCompat.PRIORITY_HIGH,
            targetBikeId = null
        )
    }

    private fun postNotification(
        context: Context,
        channelId: String,
        notificationId: Int,
        title: String,
        body: String,
        priority: Int,
        targetBikeId: String?
    ) {
        val appContext = context.applicationContext
        ensureChannels(appContext)
        if (!hasSystemPermission(appContext)) return

        val tapIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!targetBikeId.isNullOrBlank()) {
                putExtra(EXTRA_TARGET_BIKE_ID, targetBikeId)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            notificationId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(appContext, channelId)
            .setSmallIcon(R.drawable.ic_stat_bikecare)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(priority)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(appContext).notify(notificationId, notification)
        } catch (e: SecurityException) {
            Log.w(TAG, "Notification permission not granted", e)
        }
    }
}
