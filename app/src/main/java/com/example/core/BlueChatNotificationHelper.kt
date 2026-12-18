package com.example.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

object BlueChatNotificationHelper {
    const val CHANNEL_MESSAGES = "bluechat_messages"
    const val CHANNEL_CALLS = "bluechat_calls"
    const val CHANNEL_MISSED_CALLS = "bluechat_missed_calls"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val msgSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val callSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .build()
        val callAudioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
            .build()

        val msgChannel = NotificationChannel(
            CHANNEL_MESSAGES,
            "Blue Chat Messages",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Real-time message alerts with sound and vibration"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 180, 100, 180)
            setSound(msgSound, audioAttrs)
        }

        val callsChannel = NotificationChannel(
            CHANNEL_CALLS,
            "Incoming Voice & Video Calls",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Incoming encrypted WebRTC voice and video call alerts"
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 450, 250, 450)
            setSound(callSound, callAudioAttrs)
        }

        val missedChannel = NotificationChannel(
            CHANNEL_MISSED_CALLS,
            "Missed Calls",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Missed voice and video call alerts"
            enableVibration(true)
            setSound(msgSound, audioAttrs)
        }

        nm.createNotificationChannels(listOf(msgChannel, callsChannel, missedChannel))
    }

    private fun canNotify(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        } else true
    }

    private fun launchIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun showMessageNotification(context: Context, title: String, body: String, notificationId: Int = 1001) {
        ensureChannels(context)
        if (!canNotify(context)) return
        val notif = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(launchIntent(context))
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(notificationId, notif) }
    }

    fun showIncomingCallNotification(context: Context, callerName: String, isVideo: Boolean, notificationId: Int = 2002) {
        ensureChannels(context)
        if (!canNotify(context)) return
        val typeLabel = if (isVideo) "Incoming Blue Chat Video Call" else "Incoming Blue Chat Voice Call"
        val notif = NotificationCompat.Builder(context, CHANNEL_CALLS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(callerName)
            .setContentText(typeLabel)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(launchIntent(context))
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(notificationId, notif) }
    }

    fun showMissedCallNotification(context: Context, callerName: String, isVideo: Boolean, notificationId: Int = 3003) {
        ensureChannels(context)
        if (!canNotify(context)) return
        val label = if (isVideo) "Missed video call" else "Missed voice call"
        val notif = NotificationCompat.Builder(context, CHANNEL_MISSED_CALLS)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(callerName)
            .setContentText(label)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(launchIntent(context))
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(notificationId, notif) }
    }

    fun cancelCallNotification(context: Context, notificationId: Int = 2002) {
        runCatching { NotificationManagerCompat.from(context).cancel(notificationId) }
    }
}
