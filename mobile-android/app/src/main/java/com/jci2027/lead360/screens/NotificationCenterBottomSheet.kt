package com.jci2027.lead360.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jci2027.lead360.network.ApiClient
import com.jci2027.lead360.network.NotificationItem
import com.jci2027.lead360.service.PushNotificationManager
import com.jci2027.lead360.theme.JciColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Notification Center Bottom Sheet — 100% Parity with iOS NotificationCenterSheet.swift
 * - Live notifications + reciprocal QR exchange contacts (including notes filter)
 * - Working Mark All as Read API call + unread count reset
 * - Overflow menu with "Send Test Push Alert" and "Mark All Read"
 * - Clean empty state (removed hardcoded fake server notices)
 * - Displays createdAt timestamp, EXCHANGE badge, and routes any item with contactId
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationCenterBottomSheet(
    token: String? = null,
    onDismiss: () -> Unit,
    onNavigateToContact: ((contactId: String?) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var notifications by remember { mutableStateOf<List<NotificationItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var isMarkingRead by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }

    fun loadNotifications() {
        scope.launch {
            isLoading = true
            if (!token.isNullOrBlank()) {
                try {
                    val loaded = withContext(Dispatchers.IO) {
                        val auth = if (token.startsWith("Bearer ")) token else "Bearer $token"
                        val res = ApiClient.service.getNotifications(auth)
                        var list = if (res.isSuccessful && res.body()?.success == true) {
                            res.body()?.notifications.orEmpty()
                        } else emptyList()

                        val contactsRes = ApiClient.service.getContacts(auth)
                        if (contactsRes.isSuccessful && contactsRes.body()?.success == true) {
                            val backendContacts = contactsRes.body()?.contacts.orEmpty()
                            val exchangeContacts = backendContacts.filter {
                                it.eventTag.contains("Exchange", ignoreCase = true) ||
                                    it.id.startsWith("c_recip_") ||
                                    it.notes.contains("Exchange", ignoreCase = true)
                            }
                            val syntheticNotifs = exchangeContacts.map { c ->
                                NotificationItem(
                                    id = "notif_contact_${c.id}",
                                    title = "📇 Exchanged: ${c.name}",
                                    message = "${c.name} (${c.designation.ifBlank { "Visitor" }} at ${c.company.ifBlank { c.city.ifBlank { "JCI Event" } }}) scanned your QR code and exchanged contacts.",
                                    type = "contact_exchange",
                                    contactId = c.id,
                                    createdAt = c.followUpDate.ifBlank { "Recent" }
                                )
                            }
                            val existingIds = list.map { it.id }.toSet()
                            val combined = list.toMutableList()
                            syntheticNotifs.forEach { syn ->
                                if (!existingIds.contains(syn.id) && !combined.any { it.contactId == syn.contactId }) {
                                    combined.add(0, syn)
                                }
                            }
                            list = combined
                        }
                        list
                    }
                    notifications = loaded
                } catch (_: Exception) {
                }
            }
            isLoading = false
        }
    }

    fun markAllRead() {
        if (token.isNullOrBlank()) {
            PushNotificationManager.clearUnreadCount()
            onDismiss()
            return
        }
        scope.launch {
            isMarkingRead = true
            try {
                val auth = if (token.startsWith("Bearer ")) token else "Bearer $token"
                withContext(Dispatchers.IO) {
                    ApiClient.service.markAllNotificationsRead(auth)
                }
                PushNotificationManager.clearUnreadCount()
                notifications = notifications.map { it.copy(read = true) }
                Toast.makeText(context, "All notifications marked as read", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
            } finally {
                isMarkingRead = false
            }
        }
    }

    LaunchedEffect(token) {
        loadNotifications()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("🔔", fontSize = 20.sp)
                    Column {
                        Text(
                            text = "Notification Center",
                            fontSize = 17.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            text = "Real-time alerts, orders & contact exchanges",
                            fontSize = 11.sp,
                            color = Color(0xFF64748B)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFE0F2FE)
                    ) {
                        val count = notifications.count { !it.read }
                        Text(
                            text = if (count > 0) "$count NEW" else "UPDATED",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0369A1),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    Box {
                        IconButton(onClick = { showOverflowMenu = true }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.MoreVert, contentDescription = "Options", tint = Color(0xFF475569))
                        }
                        DropdownMenu(
                            expanded = showOverflowMenu,
                            onDismissRequest = { showOverflowMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("🔔 Send Test Push Alert") },
                                onClick = {
                                    showOverflowMenu = false
                                    PushNotificationManager.triggerTestAlert(context)
                                    Toast.makeText(context, "Test push alert fired!", Toast.LENGTH_SHORT).show()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("✓ Mark All Read") },
                                onClick = {
                                    showOverflowMenu = false
                                    markAllRead()
                                }
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = Color(0xFFF1F5F9))

            if (isLoading) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(color = JciColors.RoyalBlue)
                    Text("Loading alerts & exchanges...", fontSize = 12.sp, color = Color(0xFF64748B))
                }
            } else if (notifications.isEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 36.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFF1F5F9)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.NotificationsOff,
                            contentDescription = null,
                            tint = Color(0xFF94A3B8),
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Text(
                        "No Recent Notifications",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF334155)
                    )
                    Text(
                        "When visitors exchange digital business cards or chapter orders arrive, alerts will appear here in real time.",
                        fontSize = 12.sp,
                        color = Color(0xFF64748B),
                        lineHeight = 17.sp
                    )
                }
            } else {
                notifications.forEach { notif ->
                    val targetContactId = notif.contactId ?: notif.data?.get("contactId")?.toString()
                    val isExchange = notif.type == "contact_exchange" ||
                        notif.title.contains("Contact", ignoreCase = true) ||
                        notif.title.contains("Exchanged", ignoreCase = true)
                    val timeLabel = notif.createdAt ?: notif.timestamp ?: ""

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = targetContactId != null && onNavigateToContact != null) {
                                onDismiss()
                                onNavigateToContact?.invoke(targetContactId)
                            },
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isExchange) Color(0xFFF0FDF4) else Color(0xFFF8FAFC)
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (isExchange) Color(0xFF86EFAC) else Color(0xFFE2E8F0)
                        ),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (isExchange) {
                                        Surface(color = Color(0xFFDCFCE7), shape = RoundedCornerShape(4.dp)) {
                                            Text(
                                                "EXCHANGE",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFF15803D),
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = notif.title,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isExchange) Color(0xFF15803D) else JciColors.RoyalBlue
                                    )
                                }
                                if (!notif.read) {
                                    Text(
                                        text = "● NEW",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFFDC2626)
                                    )
                                }
                            }
                            Text(
                                text = notif.message,
                                fontSize = 12.sp,
                                color = Color(0xFF475569),
                                lineHeight = 16.sp
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (timeLabel.isNotBlank()) {
                                    Text(
                                        text = timeLabel.take(16).replace("T", " "),
                                        fontSize = 10.sp,
                                        color = Color(0xFF94A3B8)
                                    )
                                } else {
                                    Spacer(Modifier.width(1.dp))
                                }
                                if (targetContactId != null) {
                                    Text(
                                        text = "View Contact →",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF16A34A)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = { markAllRead() },
                enabled = !isMarkingRead,
                colors = ButtonDefaults.buttonColors(containerColor = JciColors.RoyalBlue),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp)
                    .padding(top = 4.dp)
            ) {
                if (isMarkingRead) {
                    CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text("Mark All as Read", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
