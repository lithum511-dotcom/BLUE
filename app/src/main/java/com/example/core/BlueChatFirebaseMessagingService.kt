package com.example.core

import android.util.Log
import com.example.R
import com.example.data.repository.UserAccountRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class BlueChatFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "Refreshed FCM token")
        val uid = Firebase.auth.currentUser?.uid ?: return
        serviceScope.launch {
            runCatching {
                val db = FirebaseFirestore.getInstance(applicationContext.getString(R.string.firestore_database_id))
                UserAccountRepository(db).saveFcmToken(token)
            }.onFailure {
                Log.w(TAG, "Unable to store FCM token for $uid", it)
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val data = remoteMessage.data
        val type = data["type"] ?: "MESSAGE"
        val title = remoteMessage.notification?.title ?: data["title"] ?: "Blue Chat"
        val body = remoteMessage.notification?.body ?: data["body"] ?: "New activity"

        when (type) {
            "INCOMING_CALL" -> BlueChatNotificationHelper.showIncomingCallNotification(
                context = applicationContext,
                callerName = title,
                isVideo = data["callType"] != "VOICE"
            )
            "MISSED_CALL" -> BlueChatNotificationHelper.showMissedCallNotification(
                context = applicationContext,
                callerName = title,
                isVideo = data["callType"] != "VOICE"
            )
            else -> BlueChatNotificationHelper.showMessageNotification(
                context = applicationContext,
                title = title,
                body = body,
                notificationId = System.currentTimeMillis().toInt()
            )
        }
    }

    private companion object {
        const val TAG = "BlueChatFcmService"
    }
}
