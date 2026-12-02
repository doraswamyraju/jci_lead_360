package com.jci2027.lead360.fcm

import android.content.Context
import android.util.Log
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.jci2027.lead360.service.PushNotificationManager

class Lead360FirebaseMessagingService : FirebaseMessagingService() {

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d("FCM", "New FCM registration token: $token")
        val prefs = getSharedPreferences("lead360_auth_prefs", Context.MODE_PRIVATE)
        prefs.edit().putString("fcm_device_token", token).apply()

        // Immediately sync refreshed token to backend if user is logged in (matches iOS PushNotificationManager)
        val authToken = prefs.getString("auth_token", null)
        if (!authToken.isNullOrBlank()) {
            PushNotificationManager.syncFcmTokenToBackend(authToken, token)
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)

        val title = remoteMessage.notification?.title
            ?: remoteMessage.data["title"]
            ?: "📇 JCI LEAD360"
        val body = remoteMessage.notification?.body
            ?: remoteMessage.data["message"]
            ?: "You have received a new contact exchange!"
        val contactId = remoteMessage.data["contactId"]
            ?: remoteMessage.data["target_contact_id"]

        PushNotificationManager.showLocalNotification(this, title, body, contactId)
    }
}
