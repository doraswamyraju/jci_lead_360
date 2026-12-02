package com.jci2027.lead360.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.jci2027.lead360.MainActivity
import com.jci2027.lead360.R
import com.jci2027.lead360.network.ApiClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Live Push Notification & Reciprocal Exchange Polling Manager
 * Mirrors iOS PushNotificationManager.swift:
 * - Polls /api/vendor/notifications and /api/contacts every 5 seconds
 * - Exposes live unreadCount and totalExchangesCount StateFlows
 * - Posts local Android notification banners with sound and deep-link intent on new alerts/exchanges
 * - Provides triggerTestAlert() for instant live-push verification
 */
object PushNotificationManager {
    private const val CHANNEL_ID = "jci_lead360_exchange_channel"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _unreadCount = MutableStateFlow(0)
    val unreadCount: StateFlow<Int> = _unreadCount.asStateFlow()

    private val _totalExchangesCount = MutableStateFlow(0)
    val totalExchangesCount: StateFlow<Int> = _totalExchangesCount.asStateFlow()

    private var pollingJob: Job? = null
    private val seenNotificationIds = mutableSetOf<String>()
    private val seenContactIds = mutableSetOf<String>()
    private var hasCompletedInitialSync = false

    fun startNotificationSync(context: Context, token: String) {
        if (token.isBlank()) return
        stopNotificationSync()
        val appCtx = context.applicationContext
        val auth = if (token.startsWith("Bearer ")) token else "Bearer $token"

        pollingJob = scope.launch {
            while (isActive) {
                try {
                    // 1. Poll notifications
                    val notifResp = ApiClient.service.getNotifications(auth)
                    if (notifResp.isSuccessful && notifResp.body()?.success == true) {
                        val list = notifResp.body()?.notifications ?: emptyList()
                        val unread = list.filter { !it.read }
                        _unreadCount.value = unread.size

                        if (hasCompletedInitialSync) {
                            unread.filter { it.id !in seenNotificationIds }.forEach { item ->
                                showLocalNotification(
                                    context = appCtx,
                                    title = item.title,
                                    body = item.message,
                                    contactId = item.contactId
                                )
                            }
                        }
                        list.forEach { seenNotificationIds.add(it.id) }
                    }

                    // 2. Poll contacts for new reciprocal exchanges
                    val contactResp = ApiClient.service.getContacts(auth)
                    if (contactResp.isSuccessful && contactResp.body()?.success == true) {
                        val contacts = contactResp.body()?.contacts ?: emptyList()
                        val exchanges = contacts.filter {
                            it.eventTag.contains("Exchange", ignoreCase = true) ||
                                it.id.startsWith("c_recip_") ||
                                it.notes.contains("Exchange", ignoreCase = true)
                        }
                        _totalExchangesCount.value = exchanges.size

                        if (hasCompletedInitialSync) {
                            exchanges.filter { it.id !in seenContactIds }.forEach { contact ->
                                _unreadCount.value = _unreadCount.value + 1
                                showLocalNotification(
                                    context = appCtx,
                                    title = "📇 New Contact Exchange!",
                                    body = "${contact.name}${if (contact.company.isNotBlank()) " (${contact.company})" else ""} exchanged their contact card with you.",
                                    contactId = contact.id
                                )
                            }
                        }
                        contacts.forEach { seenContactIds.add(it.id) }
                    }

                    hasCompletedInitialSync = true
                } catch (_: Exception) {
                    // Silently retry next cycle
                }
                delay(5_000L)
            }
        }
    }

    fun stopNotificationSync() {
        pollingJob?.cancel()
        pollingJob = null
        seenNotificationIds.clear()
        seenContactIds.clear()
        hasCompletedInitialSync = false
        _unreadCount.value = 0
        _totalExchangesCount.value = 0
    }

    fun clearUnreadCount() {
        _unreadCount.value = 0
    }

    fun syncFcmTokenToBackend(token: String, fcmToken: String) {
        if (token.isBlank() || fcmToken.isBlank()) return
        val auth = if (token.startsWith("Bearer ")) token else "Bearer $token"
        scope.launch {
            try {
                ApiClient.service.updateFcmToken(auth, mapOf("fcmToken" to fcmToken))
            } catch (_: Exception) {
            }
        }
    }

    fun triggerTestAlert(context: Context) {
        _unreadCount.value = _unreadCount.value + 1
        showLocalNotification(
            context = context.applicationContext,
            title = "📇 Live Contact Exchange Verified!",
            body = "JC Test Visitor (JCI Tirupati) just scanned your Digital ID QR and exchanged their contact card.",
            contactId = "test_contact"
        )
    }

    fun showLocalNotification(
        context: Context,
        title: String,
        body: String,
        contactId: String? = null
    ) {
        try {
            val intent = Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                if (!contactId.isNullOrBlank()) {
                    putExtra("target_contact_id", contactId)
                    putExtra("open_screen", "scan_card")
                }
            }
            val pendingIntent = PendingIntent.getActivity(
                context,
                System.currentTimeMillis().toInt(),
                intent,
                PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_IMMUTABLE
            )

            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val builder = NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.app_icon)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .setSound(soundUri)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(pendingIntent)

            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "JCI LEAD360 Contact Exchange",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Notifies President when visitors or members scan reciprocal QR codes and exchange contacts"
                    enableVibration(true)
                }
                nm.createNotificationChannel(channel)
            }
            nm.notify(System.currentTimeMillis().toInt(), builder.build())
        } catch (_: Exception) {
        }
    }
}
