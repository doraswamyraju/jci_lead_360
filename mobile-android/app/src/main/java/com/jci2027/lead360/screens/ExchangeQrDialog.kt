package com.jci2027.lead360.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.jci2027.lead360.R
import com.jci2027.lead360.engine.QrCodeGenerator
import com.jci2027.lead360.service.PushNotificationManager
import com.jci2027.lead360.share.AndroidShareManager
import com.jci2027.lead360.theme.JciColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Full-Featured Contact Exchange QR Modal — 100% Parity with iOS ExchangeQrDialogView.swift
 * - Dynamic Chapter Name subtitle & top-right Close button
 * - Live Push Status Pill + live exchanged count badge
 * - Copy Link, Native Share, Save QR to Gallery (600x600)
 * - Preview Web Card in browser & Test Push Alert trigger
 * - Primary CTA: Open Full Scanner + Close
 */
@Composable
fun ExchangeQrDialog(
    userId: String,
    userName: String,
    chapterName: String,
    totalExchangesCount: Int,
    onDismiss: () -> Unit,
    onOpenScanner: () -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val exchangeUrl = remember(userId) {
        QrCodeGenerator.buildExchangeUrl(leaderId = userId.ifBlank { "usr_pres_01" })
    }
    val qrBitmap = remember(exchangeUrl) {
        QrCodeGenerator.generateQrBitmap(exchangeUrl, width = 600, height = 600)
    }

    var copiedLink by remember { mutableStateOf(false) }
    var savedQr by remember { mutableStateOf(false) }
    var testAlertFired by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .verticalScroll(rememberScrollState()),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header Row with Chapter Subtitle & Close Button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(
                                    Brush.linearGradient(listOf(JciColors.SkyBlue, JciColors.RoyalBlue)),
                                    CircleShape
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                painter = painterResource(id = R.drawable.ic_qr_code),
                                contentDescription = "QR",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text("Exchange Contacts", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp, color = Color(0xFF0F172A))
                            Text("President • $chapterName", fontSize = 11.sp, color = Color(0xFF64748B))
                        }
                    }
                    IconButton(onClick = onDismiss, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF94A3B8))
                    }
                }

                // Live Push Status Pill & Exchanged Counter
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xFFF0FDF4),
                    border = BorderStroke(1.dp, Color(0xFFBBF7D0))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF16A34A)))
                        Text(
                            "LIVE PUSH EXCHANGE ACTIVE",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color(0xFF15803D)
                        )
                        if (totalExchangesCount > 0) {
                            Text(
                                "• $totalExchangesCount EXCHANGED",
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF047857)
                            )
                        }
                    }
                }

                // High-Res QR Code Card
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White,
                    border = BorderStroke(2.dp, Color(0xFFE2E8F0)),
                    shadowElevation = 4.dp
                ) {
                    if (qrBitmap != null) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = "President Contact Exchange QR",
                            modifier = Modifier.size(210.dp).padding(14.dp)
                        )
                    } else {
                        Box(modifier = Modifier.size(210.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = JciColors.RoyalBlue)
                        }
                    }
                }

                Text(
                    text = "Scan with any smartphone camera to instantly exchange contacts with $userName",
                    textAlign = TextAlign.Center,
                    fontSize = 12.sp,
                    color = Color(0xFF475569),
                    lineHeight = 16.sp
                )

                // 3-Action Utility Bar: Copy Link, Share, Save QR
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("JCI Digital Card", exchangeUrl))
                                copiedLink = true
                                scope.launch { delay(2200); copiedLink = false }
                            },
                        color = if (copiedLink) Color(0xFFDCFCE7) else Color(0xFFF1F5F9),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (copiedLink) Icons.Default.Check else Icons.Default.ContentCopy,
                                contentDescription = null,
                                tint = if (copiedLink) Color(0xFF15803D) else Color(0xFF334155),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (copiedLink) "Copied!" else "Copy Link",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (copiedLink) Color(0xFF15803D) else Color(0xFF334155)
                            )
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                AndroidShareManager.shareText(
                                    context = context,
                                    text = "Connect with $userName ($chapterName) on JCI LEAD360 & exchange digital business cards:\n$exchangeUrl",
                                    subject = "JCI Digital Business Card",
                                    chooserTitle = "Share JCI Digital Card"
                                )
                            },
                        color = Color(0xFFE0F2FE),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, tint = Color(0xFF0369A1), modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Share", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0369A1))
                        }
                    }

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                qrBitmap?.let { bmp ->
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    val ok = AndroidShareManager.saveBitmapToGallery(
                                        context = context,
                                        bitmap = bmp,
                                        filename = "JCI_Exchange_QR_${userId}.png",
                                        showToast = false
                                    )
                                    if (ok) {
                                        savedQr = true
                                        scope.launch { delay(2200); savedQr = false }
                                    }
                                }
                            },
                        color = if (savedQr) Color(0xFFDCFCE7) else Color(0xFFEEF2FF),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (savedQr) Icons.Default.Check else Icons.Default.Download,
                                contentDescription = null,
                                tint = if (savedQr) Color(0xFF15803D) else Color(0xFF4338CA),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (savedQr) "Saved!" else "Save QR",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (savedQr) Color(0xFF15803D) else Color(0xFF4338CA)
                            )
                        }
                    }
                }

                // Secondary Links: Preview Web Card & Test Push Alert
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(exchangeUrl)))
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Preview Web Card", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }

                    OutlinedButton(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            PushNotificationManager.triggerTestAlert(context)
                            testAlertFired = true
                            scope.launch { delay(2200); testAlertFired = false }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(15.dp), tint = Color(0xFFD97706))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (testAlertFired) "Alert Fired! 🔔" else "Test Push Alert",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (testAlertFired) Color(0xFF15803D) else Color(0xFF334155)
                        )
                    }
                }

                // Primary Footer Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(0.8f).height(46.dp),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Close", fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = {
                            onDismiss()
                            onOpenScanner()
                        },
                        modifier = Modifier.weight(1.4f).height(46.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = JciColors.RoyalBlue)
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Full Scanner", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }
    }
}
