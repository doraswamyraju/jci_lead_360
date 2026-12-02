package com.jci2027.lead360.screens

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.jci2027.lead360.network.ApiClient
import com.jci2027.lead360.theme.JciColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Executive Dashboard Overview — 100% Parity with iOS DashboardOverviewView.swift
 * - Live parallel fetch of 5 backend APIs (members, contacts, calendar events, leader profile, celebrations)
 * - Pull-to-refresh (PullToRefreshBox)
 * - Live Celebration Alert Banner when todayCelebrationCount > 0
 * - All 6 Leadership Modules (3x2 grid: Projects, LGB & PST, Celebrations, Flyer Studio, Vendor Store, Photo Frames)
 * - Dynamic Zone display (defaults to Zone XXVI) + safe avatar initial fallback
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardOverviewScreen(
    token: String? = null,
    userId: String = "usr_pres_01",
    chapterName: String = "JCI Tirupati Innovations",
    presidentName: String = "JC Doraswamy Raju",
    presidentPhotoBitmap: Bitmap? = null,
    serverPhotoUrl: String? = null,
    chapterLogoBitmap: Bitmap? = null,
    onPhotoUrlRefreshed: (String) -> Unit = {},
    onOpenQrExchange: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onNavigateTab: (String) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("lead360_auth_prefs", Context.MODE_PRIVATE) }
    val scrollState = rememberScrollState()

    val chapterZone = remember { prefs.getString("chapter_zone", "Zone XXVI")?.takeIf { it.isNotBlank() } ?: "Zone XXVI" }

    // Strictly live backend metrics (replacing hardcoded 48 / 2 / 15 Jan / GBM #1)
    var isRefreshing by remember { mutableStateOf(false) }
    var activeMembersCount by remember { mutableStateOf<Int?>(null) }
    var pendingMembersCount by remember { mutableStateOf(0) }
    var contactsCount by remember { mutableStateOf<Int?>(null) }
    var nextMeetingDate by remember { mutableStateOf("Upcoming") }
    var nextMeetingTitle by remember { mutableStateOf("Chapter Meet") }
    var todayCelebrationCount by remember { mutableStateOf(0) }
    var todayCelebrationText by remember { mutableStateOf("") }
    var livePhotoUrl by remember(serverPhotoUrl) { mutableStateOf(serverPhotoUrl) }
    var avatarLoadFailed by remember(livePhotoUrl) { mutableStateOf(false) }

    fun loadLiveDashboardMetrics() {
        val rawToken = token ?: return
        scope.launch {
            isRefreshing = true
            try {
                val auth = if (rawToken.startsWith("Bearer ")) rawToken else "Bearer $rawToken"
                withContext(Dispatchers.IO) {
                    val membersDef = async { runCatching { ApiClient.service.getMembers(auth) }.getOrNull() }
                    val contactsDef = async { runCatching { ApiClient.service.getContacts(auth) }.getOrNull() }
                    val eventsDef = async { runCatching { ApiClient.service.getCalendarEvents(auth) }.getOrNull() }
                    val profileDef = async { runCatching { ApiClient.service.getLeaderProfile(userId.ifBlank { "usr_pres_01" }) }.getOrNull() }
                    val celebrationsDef = async { runCatching { ApiClient.service.getCelebrations(auth) }.getOrNull() }

                    // 1. Live Members
                    val memResp = membersDef.await()
                    if (memResp?.isSuccessful == true && memResp.body()?.success == true) {
                        val list = memResp.body()?.members ?: emptyList()
                        val pending = list.count { (it.status ?: "").equals("Pending", ignoreCase = true) }
                        val active = list.size - pending
                        withContext(Dispatchers.Main) {
                            activeMembersCount = active
                            pendingMembersCount = pending
                        }
                    }

                    // 2. Live Contacts
                    val conResp = contactsDef.await()
                    if (conResp?.isSuccessful == true && conResp.body()?.success == true) {
                        val count = conResp.body()?.contacts?.size ?: 0
                        withContext(Dispatchers.Main) { contactsCount = count }
                    }

                    // 3. Live Calendar Next Meeting
                    val evResp = eventsDef.await()
                    if (evResp?.isSuccessful == true && evResp.body()?.success == true) {
                        val events = evResp.body()?.events ?: emptyList()
                        val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                        val outFmt = SimpleDateFormat("d MMM", Locale.US)
                        val todayDate = Date()
                        val upcoming = events.mapNotNull { ev ->
                            val parsed = ev.targetDate?.substringBefore("T")?.let { runCatching { isoFmt.parse(it) }.getOrNull() }
                            if (parsed != null) ev to parsed else null
                        }.sortedBy { it.second }.firstOrNull { !it.second.before(todayDate) }
                            ?: events.firstOrNull()?.let { ev ->
                                val parsed = ev.targetDate?.substringBefore("T")?.let { runCatching { isoFmt.parse(it) }.getOrNull() } ?: todayDate
                                ev to parsed
                            }

                        if (upcoming != null) {
                            val (ev, dateObj) = upcoming
                            withContext(Dispatchers.Main) {
                                nextMeetingDate = outFmt.format(dateObj)
                                nextMeetingTitle = ev.title.take(18)
                            }
                        }
                    }

                    // 4. Live Leader Profile Photo Refresh
                    val profResp = profileDef.await()
                    val remotePhoto = profResp?.body()?.leader?.photoUrl
                    if (!remotePhoto.isNullOrBlank()) {
                        prefs.edit()
                            .putString("auth_photo_url", remotePhoto)
                            .putString("president_photo_server_url", remotePhoto)
                            .apply()
                        withContext(Dispatchers.Main) {
                            livePhotoUrl = remotePhoto
                            avatarLoadFailed = false
                            onPhotoUrlRefreshed(remotePhoto)
                        }
                    }

                    // 5. Live Today's Celebrations
                    val celResp = celebrationsDef.await()
                    if (celResp?.isSuccessful == true && celResp.body()?.success == true) {
                        val data = celResp.body()!!.data
                        val bdays = data.todayBirthdays
                        val annivs = data.todayAnniversaries
                        val totalToday = bdays.size + annivs.size
                        val summary = buildList {
                            bdays.forEach { add("🎂 ${it.name}") }
                            annivs.forEach {
                                val spouse = it.spouseName?.takeIf { s -> s.isNotBlank() }
                                add(if (spouse != null) "💍 ${it.name} & $spouse" else "💍 ${it.name}")
                            }
                        }.joinToString("  •  ")
                        withContext(Dispatchers.Main) {
                            todayCelebrationCount = totalToday
                            todayCelebrationText = summary
                        }
                    }
                }
            } finally {
                isRefreshing = false
            }
        }
    }

    LaunchedEffect(token, userId) {
        loadLiveDashboardMetrics()
    }

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = { loadLiveDashboardMetrics() },
        modifier = Modifier.fillMaxSize().background(JciColors.BackgroundLight)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. EXECUTIVE HERO CARD
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = JciColors.DeepNavy),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
                border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    Color(0xFF061426),
                                    Color(0xFF0A2240),
                                    Color(0xFF003B73),
                                    Color(0xFF0072CE),
                                    Color(0xFF00A3E0)
                                )
                            )
                        )
                ) {
                    Box(
                        modifier = Modifier
                            .size(240.dp)
                            .align(Alignment.TopEnd)
                            .offset(x = 70.dp, y = (-60).dp)
                            .background(
                                Brush.sweepGradient(
                                    listOf(
                                        Color(0xFF38BDF8).copy(alpha = 0.30f),
                                        Color(0xFF59BDBD).copy(alpha = 0.20f),
                                        Color(0xFFF59E0B).copy(alpha = 0.15f),
                                        Color.Transparent
                                    )
                                ),
                                CircleShape
                            )
                    )

                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = Color.White.copy(alpha = 0.15f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text("🇮🇳", fontSize = 11.sp)
                                        Text("JCI INDIA", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                                    }
                                }

                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = Color(0xFF0284C7).copy(alpha = 0.35f),
                                    border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.6f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Box(modifier = Modifier.size(6.dp).background(Color(0xFF38BDF8), CircleShape))
                                        Text("PRESIDENT PORTAL", color = Color(0xFFBAE6FD), fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.5.sp)
                                    }
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFF59E0B).copy(alpha = 0.20f),
                                border = BorderStroke(1.dp, Color(0xFFFBBF24).copy(alpha = 0.5f))
                            ) {
                                Text("YEAR 2027", color = Color(0xFFFEF08A), fontSize = 9.sp, fontWeight = FontWeight.Black, modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp))
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(CircleShape)
                                    .background(Color(0xFF0097D8))
                                    .border(2.5.dp, Color(0xFFBAE6FD), CircleShape)
                                    .clickable { onNavigateTab("profile") },
                                contentAlignment = Alignment.Center
                            ) {
                                val resolvedUrl = ApiClient.resolveUrl(livePhotoUrl)
                                if (presidentPhotoBitmap != null) {
                                    Image(
                                        bitmap = presidentPhotoBitmap.asImageBitmap(),
                                        contentDescription = presidentName,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                } else if (resolvedUrl != null && !avatarLoadFailed) {
                                    AsyncImage(
                                        model = resolvedUrl,
                                        contentDescription = presidentName,
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop,
                                        onError = { avatarLoadFailed = true }
                                    )
                                } else {
                                    Text(
                                        presidentName.firstOrNull()?.uppercase() ?: "P",
                                        color = Color.White,
                                        fontWeight = FontWeight.Black,
                                        fontSize = 24.sp
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("Welcome Back,", color = Color(0xFFBAE6FD), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                Text(
                                    presidentName,
                                    color = Color.White,
                                    fontSize = 21.sp,
                                    fontWeight = FontWeight.Black,
                                    letterSpacing = (-0.4).sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(
                                        "🏛️ $chapterName",
                                        color = Color(0xFFE0F2FE),
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Text("•", color = Color(0xFF93C5FD), fontSize = 11.sp)
                                    Text(chapterZone, color = Color(0xFFBAE6FD), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                                }
                            }
                        }

                        HorizontalDivider(color = Color.White.copy(alpha = 0.16f), thickness = 1.dp)

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            HeroExecutiveButton("⚡", "Flyer Studio", JciColors.SkyBlue, Modifier.weight(1f)) { onNavigateTab("flyers") }
                            HeroExecutiveButton("🗂️", "JCI Resources", JciColors.ShieldTeal, Modifier.weight(1f)) { onNavigateTab("resources") }
                            HeroExecutiveButton("📇", "Scan Card", Color(0xFF38BDF8), Modifier.weight(1f)) { onNavigateTab("scan_card") }
                        }
                    }
                }
            }

            // 1.5 LIVE CELEBRATION ALERT BANNER (Matches iOS DashboardOverviewView celebrationAlertBanner)
            if (todayCelebrationCount > 0) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateTab("celebrations") },
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color(0xFFFECACA)),
                    shadowElevation = 2.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Brush.horizontalGradient(listOf(Color(0xFFFEF2F2), Color(0xFFFFF1F2))))
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFEE2E2)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("🎉", fontSize = 22.sp)
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "$todayCelebrationCount Celebration${if (todayCelebrationCount > 1) "s" else ""} Today!",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF991B1B)
                                )
                                Surface(color = Color(0xFFDC2626), shape = RoundedCornerShape(4.dp)) {
                                    Text(
                                        "AUTO FLYER READY",
                                        fontSize = 8.sp,
                                        fontWeight = FontWeight.Black,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (todayCelebrationText.isNotBlank()) {
                                Text(
                                    todayCelebrationText,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = Color(0xFF7F1D1D),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Surface(
                            color = Color(0xFFDC2626),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text(
                                "View Flyer ›",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // 2. QUICK HORIZONTAL ACTION CHIPS (Live directory count)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ActionQuickPill("🎉", "Celebrations", Color(0xFFEC4899)) { onNavigateTab("celebrations") }
                ActionQuickPill("🎨", "Logo Maker", JciColors.SkyBlue) { onNavigateTab("resources") }
                ActionQuickPill(
                    "👥",
                    if (activeMembersCount != null) "Directory (${activeMembersCount})" else "Directory",
                    JciColors.ShieldTeal
                ) { onNavigateTab("members") }
                ActionQuickPill("📅", "Events Calendar", Color(0xFFF59E0B)) { onNavigateTab("calendar") }
                ActionQuickPill("🛍️", "Vendor Store", JciColors.RoyalBlue) { onNavigateTab("store") }
                ActionQuickPill("🌐", "LO Website", Color(0xFF6366F1)) { onNavigateTab("website_portal") }
            }

            // 3. LIVE EXECUTIVE KPI METRICS
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ModernExecutiveKpiCard(
                    modifier = Modifier.weight(1f),
                    title = "Rolodex",
                    value = if (contactsCount != null) "${contactsCount} Saved" else "Syncing...",
                    badge = "QR & Cards",
                    badgeColor = JciColors.SkyBlue,
                    emoji = "📇",
                    onClick = { onNavigateTab("scan_card") }
                )
                ModernExecutiveKpiCard(
                    modifier = Modifier.weight(1f),
                    title = "Members",
                    value = if (activeMembersCount != null) "${activeMembersCount} Active" else "Syncing...",
                    badge = if (pendingMembersCount > 0) "$pendingMembersCount Pending" else "Verified",
                    badgeColor = JciColors.ShieldTeal,
                    emoji = "👥",
                    onClick = { onNavigateTab("members") }
                )
                ModernExecutiveKpiCard(
                    modifier = Modifier.weight(1f),
                    title = "Next Meet",
                    value = nextMeetingDate,
                    badge = nextMeetingTitle,
                    badgeColor = Color(0xFFD97706),
                    emoji = "📅",
                    onClick = { onNavigateTab("calendar") }
                )
            }

            // 4. JCI RESOURCES & BRAND SUITE HIGHLIGHT BANNER
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(2.dp),
                border = BorderStroke(1.dp, JciColors.SkyBlue.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigateTab("resources") }
            ) {
                Column(
                    modifier = Modifier
                        .background(Brush.horizontalGradient(listOf(Color(0xFFF0F9FF), Color(0xFFF5FBFA), Color.White)))
                        .padding(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(JciColors.OfficialShieldGradient),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("🗂️", fontSize = 22.sp)
                            }
                            Column {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("JCI Official Resources", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = JciColors.DeepNavy)
                                    Surface(shape = RoundedCornerShape(4.dp), color = JciColors.SkyBlue.copy(alpha = 0.15f)) {
                                        Text("BRAND 2026", color = JciColors.RoyalBlue, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp))
                                    }
                                }
                                Text("Logo Maker • Letterheads • Cards • Governance", fontSize = 12.sp, color = JciColors.TextMuted, fontWeight = FontWeight.Medium)
                            }
                        }
                        Text("›", fontSize = 26.sp, color = JciColors.SkyBlue, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // 5. 100% EFFICIENCY ACTION TRACKER
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(2.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("🎯", fontSize = 16.sp)
                                Text("100% Efficiency Progress", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = JciColors.DeepNavy)
                            }
                            Text("Q1 National & Zone Milestones", fontSize = 12.sp, color = JciColors.TextMuted)
                        }
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = JciColors.ShieldTealLight,
                            border = BorderStroke(1.dp, JciColors.ShieldTeal.copy(alpha = 0.4f))
                        ) {
                            Text("78% Completed", color = Color(0xFF0F766E), fontWeight = FontWeight.ExtraBold, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                    }

                    LinearProgressIndicator(
                        progress = { 0.78f },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                        color = JciColors.ShieldTeal,
                        trackColor = Color(0xFFE2E8F0)
                    )

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("✓ 7 Mandatory Goals Met", fontSize = 12.sp, color = JciColors.ShieldTeal, fontWeight = FontWeight.SemiBold)
                        Text("2 Due Next Week", fontSize = 12.sp, color = JciColors.TextMuted, fontWeight = FontWeight.Medium)
                    }
                }
            }

            // 6. ALL 6 LEADERSHIP MODULES (3x2 Grid matching iOS DashboardOverviewView)
            Text("Leadership Modules", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = JciColors.DeepNavy)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ExecutiveActionTile(Modifier.weight(1f), "🚀", "Projects Hub", "Manage chapter tasks", JciColors.RoyalBlue) { onNavigateTab("projects") }
                ExecutiveActionTile(Modifier.weight(1f), "🪪", "LGB & PST", "Officer portfolio", JciColors.ShieldTeal) { onNavigateTab("lgb") }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ExecutiveActionTile(Modifier.weight(1f), "🎉", "Celebrations", "Auto-Flyer for B'days", Color(0xFFEC4899)) { onNavigateTab("celebrations") }
                ExecutiveActionTile(Modifier.weight(1f), "⚡", "Flyer Studio", "Official JCI templates", Color(0xFF0284C7)) { onNavigateTab("flyers") }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ExecutiveActionTile(Modifier.weight(1f), "🛍️", "Vendor Store", "Order official mementos", JciColors.SkyBlue) { onNavigateTab("store") }
                ExecutiveActionTile(Modifier.weight(1f), "📸", "Photo Frames", "Greeting overlays", Color(0xFF8B5CF6)) { onNavigateTab("frames") }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun HeroExecutiveButton(
    emoji: String,
    label: String,
    accent: Color = Color.White,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clip(RoundedCornerShape(12.dp)).clickable { onClick() },
        color = Color.White.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(emoji, fontSize = 18.sp)
            Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White, textAlign = TextAlign.Center, maxLines = 1)
        }
    }
}

@Composable
private fun ActionQuickPill(
    emoji: String,
    title: String,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.3f)),
        shadowElevation = 2.dp,
        modifier = Modifier.clickable { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(emoji, fontSize = 14.sp)
            Text(title, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = JciColors.DeepNavy)
        }
    }
}

@Composable
private fun ModernExecutiveKpiCard(
    modifier: Modifier = Modifier,
    title: String,
    value: String,
    badge: String,
    badgeColor: Color,
    emoji: String,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(2.dp),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = JciColors.TextMuted)
                Text(emoji, fontSize = 14.sp)
            }
            Text(value, fontSize = 15.sp, fontWeight = FontWeight.Black, color = JciColors.DeepNavy, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Surface(shape = RoundedCornerShape(6.dp), color = badgeColor.copy(alpha = 0.14f)) {
                Text(
                    badge,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = badgeColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun ExecutiveActionTile(
    modifier: Modifier = Modifier,
    emoji: String,
    title: String,
    subtitle: String,
    accentColor: Color,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable { onClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(2.dp),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Text(emoji, fontSize = 20.sp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = JciColors.DeepNavy)
                Text(subtitle, fontSize = 11.sp, color = JciColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}
