package com.jci2027.lead360.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import coil.compose.AsyncImage
import com.jci2027.lead360.engine.AndroidFlyerRenderer
import com.jci2027.lead360.engine.QrCodeGenerator
import com.jci2027.lead360.network.ApiClient
import com.jci2027.lead360.network.MemberDto
import com.jci2027.lead360.service.ContactManager
import com.jci2027.lead360.service.LocationTrackingService
import com.jci2027.lead360.share.AndroidShareManager
import com.jci2027.lead360.theme.JciColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.util.UUID
import kotlin.random.Random

/**
 * Members & Networking Module — 100% Parity with iOS MembersAndNetworkingView.swift
 * - Header with back button, live member count, Map pill, Member Reg QR, and + Add button
 * - 4-Segment Filter (All, LGB Board, Active, Pending) + Search bar with icon & clear button
 * - MemberRowCard with live location green dot, pending orange border/badge, quick Edit shortcut
 * - MemberDetailSheet (ModalBottomSheet): Call/WhatsApp/Email, direct Save to Contacts (with photo & birthday),
 *   Exchange Card (vCard QR), full profile including DOB/Anniversary/Spouse, Celebration Flyer trigger, Approve button
 * - ContactExchangeSheet (vCard 3.0 QR, Save to Phonebook, Send on WhatsApp, Share vCard)
 * - EditMemberSheet & AddMemberSheet with Role/Status/BloodGroup pickers, DOB/Anniversary/Spouse, loading & error banner
 * - Full-Screen Interactive MembersMapSheet (OSMDroid) with live location toggle pill, custom photo pins + green radar,
 *   and animated bottom preview card with live distance badge
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MembersAndNetworkingScreen(
    chapterName: String = "JCI Tirupati Innovations",
    token: String? = null,
    currentMemberId: String? = null,
    onBack: () -> Unit = {},
    onNavigateToScanCard: () -> Unit = {},
    onOpenCelebrationFlyer: ((MemberDto) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var members by remember { mutableStateOf<List<MemberDto>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedSegment by remember { mutableStateOf(0) } // 0: All, 1: LGB Board, 2: Active, 3: Pending

    var statusBannerText by remember { mutableStateOf<String?>(null) }

    var selectedMemberForDetail by remember { mutableStateOf<MemberDto?>(null) }
    var selectedMemberForExchange by remember { mutableStateOf<MemberDto?>(null) }
    var editingMember by remember { mutableStateOf<MemberDto?>(null) }
    var showAddMemberSheet by remember { mutableStateOf(false) }
    var showMembersMapSheet by remember { mutableStateOf(false) }
    var showRegistrationQrDialog by remember { mutableStateOf(false) }

    fun showStatusBanner(msg: String) {
        statusBannerText = msg
        scope.launch {
            delay(3000)
            if (statusBannerText == msg) statusBannerText = null
        }
    }

    fun loadMembers() {
        val rawToken = token ?: run { isLoading = false; return }
        scope.launch {
            if (members.isEmpty()) isLoading = true
            try {
                val auth = if (rawToken.startsWith("Bearer ")) rawToken else "Bearer $rawToken"
                val resp = withContext(Dispatchers.IO) { ApiClient.service.getMembers(auth) }
                if (resp.isSuccessful && resp.body()?.success == true) {
                    members = resp.body()?.members ?: emptyList()
                }
            } catch (_: Exception) {
            } finally {
                isLoading = false
            }
        }
    }

    LaunchedEffect(token) {
        loadMembers()
    }

    val segmentTitles = listOf("All", "LGB Board", "Active", "Pending")
    val lgbKeywords = listOf("president", "vp", "secretary", "treasurer", "director")

    val filteredMembers = remember(members, selectedSegment, searchQuery) {
        members.filter { m ->
            val statusLower = (m.status ?: "Active").lowercase()
            val roleLower = (m.role ?: "").lowercase()
            val matchesSegment = when (selectedSegment) {
                1 -> lgbKeywords.any { roleLower.contains(it) }
                2 -> statusLower != "pending" && statusLower != "inactive"
                3 -> statusLower == "pending"
                else -> true
            }
            val q = searchQuery.trim()
            val matchesQuery = q.isBlank() ||
                m.name.contains(q, ignoreCase = true) ||
                (m.businessName ?: "").contains(q, ignoreCase = true) ||
                (m.designation ?: "").contains(q, ignoreCase = true) ||
                (m.city ?: "").contains(q, ignoreCase = true) ||
                (m.role ?: "").contains(q, ignoreCase = true)
            matchesSegment && matchesQuery
        }
    }

    val pendingCount = remember(members) {
        members.count { (it.status ?: "").equals("Pending", ignoreCase = true) }
    }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFFF6F8FC))) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header Bar matching iOS MembersAndNetworkingView
            Surface(color = Color.White, shadowElevation = 2.dp) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFF1F5F9),
                            modifier = Modifier.size(38.dp).clickable { onBack() }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color(0xFF0F172A), modifier = Modifier.size(20.dp))
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Text("Members & Networking", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A), maxLines = 1)
                            Text("${members.size} Registered Leaders • $chapterName", fontSize = 11.sp, color = Color(0xFF64748B), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }

                        // Map Pill Button
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color.White,
                            border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                            shadowElevation = 2.dp,
                            modifier = Modifier.clickable { showMembersMapSheet = true }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.Map, contentDescription = "Map", tint = JciColors.RoyalBlue, modifier = Modifier.size(16.dp))
                                Text("Map", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = JciColors.RoyalBlue)
                            }
                        }

                        // Reg QR Icon
                        Surface(
                            shape = CircleShape,
                            color = Color(0xFFE0F2FE),
                            modifier = Modifier.size(36.dp).clickable { showRegistrationQrDialog = true }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.QrCode, contentDescription = "Reg QR", tint = JciColors.RoyalBlue, modifier = Modifier.size(18.dp))
                            }
                        }

                        // Royal Blue + Add Member Button
                        Surface(
                            shape = CircleShape,
                            color = JciColors.RoyalBlue,
                            shadowElevation = 2.dp,
                            modifier = Modifier.size(36.dp).clickable { showAddMemberSheet = true }
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Add, contentDescription = "Add Member", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Search Bar with Leading Search Icon & Trailing Clear Button
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search name, business category, city...", fontSize = 13.sp, color = Color(0xFF94A3B8)) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color(0xFF64748B)) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Default.Close, contentDescription = "Clear", tint = Color(0xFF94A3B8), modifier = Modifier.size(18.dp))
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFFF8FAFC),
                            unfocusedContainerColor = Color(0xFFF8FAFC),
                            focusedBorderColor = JciColors.SkyBlue,
                            unfocusedBorderColor = Color(0xFFE2E8F0)
                        )
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    // 4-Segment Filter Control (All, LGB Board, Active, Pending)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFF1F5F9),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.fillMaxWidth().padding(3.dp), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            segmentTitles.forEachIndexed { idx, title ->
                                val isSel = selectedSegment == idx
                                val label = if (idx == 3 && pendingCount > 0) "$title ($pendingCount)" else title
                                Surface(
                                    shape = RoundedCornerShape(9.dp),
                                    color = if (isSel) Color.White else Color.Transparent,
                                    shadowElevation = if (isSel) 2.dp else 0.dp,
                                    modifier = Modifier.weight(1f).clickable { selectedSegment = idx }
                                ) {
                                    Box(modifier = Modifier.padding(vertical = 7.dp), contentAlignment = Alignment.Center) {
                                        Text(
                                            label,
                                            fontSize = 11.sp,
                                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSel) JciColors.RoyalBlue else Color(0xFF64748B),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Animated Top Green Status Toast Banner
            AnimatedVisibility(
                visible = statusBannerText != null,
                enter = fadeIn() + slideInVertically(),
                exit = fadeOut() + slideOutVertically()
            ) {
                Surface(
                    color = Color(0xFFECFDF5),
                    border = BorderStroke(1.dp, Color(0xFFA7F3D0)),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(18.dp))
                        Text(statusBannerText ?: "", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF065F46))
                    }
                }
            }

            // Body Content
            when {
                isLoading && members.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(color = JciColors.RoyalBlue)
                            Text("Syncing Directory...", fontSize = 13.sp, color = Color(0xFF64748B))
                        }
                    }
                }
                filteredMembers.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("👥", fontSize = 40.sp)
                            Text("No members found", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                            Text("Try a different filter or tap + to register a member.", fontSize = 12.sp, color = Color(0xFF64748B))
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredMembers, key = { it.id.ifBlank { it.name + it.phone } }) { member ->
                            MemberRowCard(
                                member = member,
                                onClick = { selectedMemberForDetail = member },
                                onEditClick = { editingMember = member }
                            )
                        }
                    }
                }
            }
        }
    }

    // 1. Member Detail Bottom Sheet
    selectedMemberForDetail?.let { member ->
        MemberDetailBottomSheet(
            member = member,
            chapterName = chapterName,
            token = token,
            onDismiss = { selectedMemberForDetail = null },
            onEdit = {
                selectedMemberForDetail = null
                editingMember = member
            },
            onExchangeCard = {
                selectedMemberForDetail = null
                selectedMemberForExchange = member
            },
            onOpenCelebrationFlyer = if (onOpenCelebrationFlyer != null) {
                {
                    selectedMemberForDetail = null
                    onOpenCelebrationFlyer(member)
                }
            } else null,
            onApproved = {
                selectedMemberForDetail = null
                showStatusBanner("Member successfully approved")
                loadMembers()
            }
        )
    }

    // 2. Contact Exchange Sheet (Per-member vCard QR + Save + WhatsApp + Share)
    selectedMemberForExchange?.let { member ->
        ContactExchangeBottomSheet(
            member = member,
            chapterName = chapterName,
            onDismiss = { selectedMemberForExchange = null }
        )
    }

    // 3. Edit Member Modal Sheet
    editingMember?.let { member ->
        MemberEditorModalSheet(
            existingMember = member,
            chapterName = chapterName,
            token = token,
            onDismiss = { editingMember = null },
            onSaved = {
                editingMember = null
                showStatusBanner("Member profile updated successfully")
                loadMembers()
            }
        )
    }

    // 4. Add Member Modal Sheet
    if (showAddMemberSheet) {
        MemberEditorModalSheet(
            existingMember = null,
            chapterName = chapterName,
            token = token,
            onDismiss = { showAddMemberSheet = false },
            onSaved = {
                showAddMemberSheet = false
                showStatusBanner("New member registered successfully")
                loadMembers()
            }
        )
    }

    // 5. Full-Screen Interactive Chapter Networking Map Sheet
    if (showMembersMapSheet) {
        MembersMapFullScreenDialog(
            members = members,
            chapterName = chapterName,
            token = token,
            currentMemberId = currentMemberId,
            onDismiss = { showMembersMapSheet = false },
            onViewProfile = { member ->
                showMembersMapSheet = false
                selectedMemberForDetail = member
            },
            onExchangeCard = { member ->
                showMembersMapSheet = false
                selectedMemberForExchange = member
            },
            onLocationToggled = { loadMembers() }
        )
    }

    // 6. Chapter Registration QR Dialog
    if (showRegistrationQrDialog) {
        val regUrl = "https://lead.jcitirupatiinnovations.com/join/chap_tirupati_01"
        val regQr = remember { QrCodeGenerator.generateQrBitmap(regUrl, 480, 480) }
        AlertDialog(
            onDismissRequest = { showRegistrationQrDialog = false },
            title = { Text("Chapter Member Registration QR", fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    regQr?.let {
                        Image(bitmap = it.asImageBitmap(), contentDescription = "Reg QR", modifier = Modifier.size(210.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Share or scan to register a new member into $chapterName", fontSize = 12.sp, color = Color(0xFF64748B), textAlign = TextAlign.Center)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    AndroidShareManager.shareText(context, "Join $chapterName on JCI LEAD360: $regUrl", "Join $chapterName")
                }) { Text("Share Link", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showRegistrationQrDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun MemberRowCard(
    member: MemberDto,
    onClick: () -> Unit,
    onEditClick: () -> Unit
) {
    val isPending = (member.status ?: "").equals("Pending", ignoreCase = true)
    val isLive = member.isLocationSharingEnabled == true
    val borderColor = if (isPending) Color(0xFFF59E0B) else JciColors.RoyalBlue.copy(alpha = 0.8f)

    Card(
        modifier = Modifier.fillMaxWidth().clickable { onClick() },
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, if (isPending) Color(0xFFFDE68A) else Color(0xFFE2E8F0))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(modifier = Modifier.size(50.dp)) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFE0F2FE))
                        .border(2.dp, borderColor, CircleShape)
                        .align(Alignment.Center),
                    contentAlignment = Alignment.Center
                ) {
                    val photoUrl = ApiClient.resolveUrl(member.photoUrl)
                    if (photoUrl != null) {
                        AsyncImage(
                            model = photoUrl,
                            contentDescription = member.name,
                            modifier = Modifier.fillMaxSize().clip(CircleShape),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Text(member.name.take(1).uppercase(), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = JciColors.RoyalBlue)
                    }
                }
                if (isLive) {
                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .align(Alignment.TopEnd)
                            .clip(CircleShape)
                            .background(Color(0xFF22C55E))
                            .border(1.5.dp, Color.White, CircleShape)
                    )
                }
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        member.name,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isPending) {
                        Surface(color = Color(0xFFFEF3C7), shape = RoundedCornerShape(4.dp)) {
                            Text("PENDING", fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFD97706), modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                        }
                    }
                }
                Text(
                    member.role?.takeIf { it.isNotBlank() } ?: "Active Member",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = JciColors.RoyalBlue,
                    maxLines = 1
                )
                val sub = listOfNotNull(
                    member.businessName?.takeIf { it.isNotBlank() },
                    member.designation?.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                if (sub.isNotBlank()) {
                    Text(sub, fontSize = 11.sp, color = Color(0xFF64748B), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            IconButton(onClick = onEditClick, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.Edit, contentDescription = "Edit Member", tint = JciColors.RoyalBlue, modifier = Modifier.size(18.dp))
            }
            Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color(0xFFCBD5E1), modifier = Modifier.size(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MemberDetailBottomSheet(
    member: MemberDto,
    chapterName: String,
    token: String?,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onExchangeCard: () -> Unit,
    onOpenCelebrationFlyer: (() -> Unit)?,
    onApproved: () -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var isSavingContact by remember { mutableStateOf(false) }
    var isApproving by remember { mutableStateOf(false) }
    var contactAlertMsg by remember { mutableStateOf<String?>(null) }

    val contactsPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        scope.launch {
            isSavingContact = true
            val res = ContactManager.saveMemberToPhonebook(context, member, chapterName)
            isSavingContact = false
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            contactAlertMsg = res.message
        }
    }

    val isPending = (member.status ?: "").equals("Pending", ignoreCase = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Sheet Top Bar: Close | Member Details | Edit
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss) { Text("Close", color = Color(0xFF64748B)) }
                Text("Member Details", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
                TextButton(onClick = onEdit) { Text("Edit", fontWeight = FontWeight.Bold, color = JciColors.RoyalBlue) }
            }

            // Profile Header
            Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFE0F2FE))
                        .border(2.5.dp, JciColors.RoyalBlue, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    val photoUrl = ApiClient.resolveUrl(member.photoUrl)
                    if (photoUrl != null) {
                        AsyncImage(model = photoUrl, contentDescription = member.name, modifier = Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
                    } else {
                        Text(member.name.take(2).uppercase(), fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, color = JciColors.RoyalBlue)
                    }
                }
                Text(member.name, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
                Text(member.role?.takeIf { it.isNotBlank() } ?: "Active Member", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = JciColors.RoyalBlue)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!member.bloodGroup.isNullOrBlank()) {
                        Surface(color = Color(0xFFFEE2E2), shape = RoundedCornerShape(20.dp)) {
                            Text("🩸 ${member.bloodGroup}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFFDC2626), modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                    }
                    if (!member.joinYear.isNullOrBlank()) {
                        Surface(color = Color(0xFFF1F5F9), shape = RoundedCornerShape(20.dp)) {
                            Text("Joined ${member.joinYear}", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF475569), modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                    }
                }
            }

            // 3 Primary Actions: Call, WhatsApp, Email (Matches iOS)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${member.phone}"))) }
                    },
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                    contentPadding = PaddingValues(horizontal = 6.dp)
                ) {
                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Call", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        AndroidShareManager.openWhatsAppChat(context, member.phone, "Hello ${member.name}! Connecting from $chapterName (JCI LEAD360).")
                    },
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22C55E)),
                    contentPadding = PaddingValues(horizontal = 6.dp)
                ) {
                    Text("💬 WhatsApp", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                if (!member.email.isNullOrBlank()) {
                    Button(
                        onClick = {
                            runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${member.email}"))) }
                        },
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6366F1)),
                        contentPadding = PaddingValues(horizontal = 6.dp)
                    ) {
                        Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Email", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Secondary Row: Save to Contacts (Direct with Photo) + Exchange Card
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFE0F2FE),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(enabled = !isSavingContact) {
                            if (ContactManager.hasWriteContactsPermission(context)) {
                                scope.launch {
                                    isSavingContact = true
                                    val res = ContactManager.saveMemberToPhonebook(context, member, chapterName)
                                    isSavingContact = false
                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                    contactAlertMsg = res.message
                                }
                            } else {
                                contactsPermLauncher.launch(Manifest.permission.WRITE_CONTACTS)
                            }
                        }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        if (isSavingContact) {
                            CircularProgressIndicator(color = Color(0xFF0369A1), modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Default.PersonAdd, contentDescription = null, tint = Color(0xFF0369A1), modifier = Modifier.size(16.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text("Save to Contacts", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0369A1))
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFEF3C7),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onExchangeCard() }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
                        Icon(Icons.Default.QrCode, contentDescription = null, tint = Color(0xFFB45309), modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Exchange Card", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB45309))
                    }
                }
            }

            // MEMBER PROFILE & OCCUPATION Card (includes DOB, Anniversary & Spouse!)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFF8FAFC),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("MEMBER PROFILE & OCCUPATION", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF64748B))
                        Text("Edit", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = JciColors.RoyalBlue, modifier = Modifier.clickable { onEdit() })
                    }
                    DetailRow("Phone", member.phone)
                    if (!member.email.isNullOrBlank()) DetailRow("Email", member.email)
                    if (!member.businessName.isNullOrBlank()) DetailRow("Business Name", member.businessName)
                    if (!member.designation.isNullOrBlank()) DetailRow("Designation", member.designation)
                    if (!member.businessCategory.isNullOrBlank()) DetailRow("Category", member.businessCategory)
                    if (!member.city.isNullOrBlank()) DetailRow("City / Location", member.city)
                    if (!member.dob.isNullOrBlank()) DetailRow("Date of Birth", member.dob)
                    if (!member.anniversaryDate.isNullOrBlank()) {
                        val annivVal = if (!member.spouseName.isNullOrBlank()) "${member.anniversaryDate} (with ${member.spouseName})" else member.anniversaryDate
                        DetailRow("Wedding Anniversary", annivVal)
                    }
                }
            }

            // Generate Celebration Flyer Button (when DOB or Anniversary is set)
            if (onOpenCelebrationFlyer != null && (!member.dob.isNullOrBlank() || !member.anniversaryDate.isNullOrBlank())) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFF0FDF4),
                    border = BorderStroke(1.dp, Color(0xFFBBF7D0)),
                    modifier = Modifier.fillMaxWidth().clickable { onOpenCelebrationFlyer() }
                ) {
                    Box(modifier = Modifier.padding(vertical = 13.dp), contentAlignment = Alignment.Center) {
                        Text("🎉 Generate Celebration Flyer", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF15803D))
                    }
                }
            }

            // Approve Button for Pending Applicants
            if (isPending && !token.isNullOrBlank()) {
                Button(
                    onClick = {
                        scope.launch {
                            isApproving = true
                            try {
                                val auth = if (token.startsWith("Bearer ")) token else "Bearer $token"
                                val resp = withContext(Dispatchers.IO) { ApiClient.service.approveMember(auth, member.id) }
                                if (resp.isSuccessful) onApproved()
                            } finally {
                                isApproving = false
                            }
                        }
                    },
                    enabled = !isApproving,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A))
                ) {
                    if (isApproving) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    else Text("✅ Approve as Active Chapter Member", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (contactAlertMsg != null) {
        AlertDialog(
            onDismissRequest = { contactAlertMsg = null },
            title = { Text("Contacts Sync", fontWeight = FontWeight.Bold) },
            text = { Text(contactAlertMsg ?: "") },
            confirmButton = { TextButton(onClick = { contactAlertMsg = null }) { Text("OK", fontWeight = FontWeight.Bold) } }
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, fontSize = 12.sp, color = Color(0xFF64748B))
        Text(value, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF0F172A), textAlign = TextAlign.End, modifier = Modifier.padding(start = 12.dp))
    }
}

/**
 * Per-Member Contact Exchange Sheet (100% Parity with iOS ContactExchangeSheet)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContactExchangeBottomSheet(
    member: MemberDto,
    chapterName: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val vCard = remember(member, chapterName) { ContactManager.generateVCardString(member, chapterName) }
    val qrBitmap = remember(vCard) { QrCodeGenerator.generateQrBitmap(vCard, 480, 480) }
    var isSaving by remember { mutableStateOf(false) }

    val contactsPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        scope.launch {
            isSaving = true
            val res = ContactManager.saveMemberToPhonebook(context, member, chapterName)
            isSaving = false
            Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
            onDismiss()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Exchange Contact", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
                TextButton(onClick = onDismiss) { Text("Done", fontWeight = FontWeight.Bold, color = JciColors.RoyalBlue) }
            }

            Text(member.name, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
            Text("${member.role?.ifBlank { "Member" } ?: "Member"} • ${member.chapterName?.takeIf { it.isNotBlank() } ?: chapterName}", fontSize = 12.sp, color = Color(0xFF64748B))
            if (!member.businessName.isNullOrBlank()) {
                Text(member.businessName, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = JciColors.RoyalBlue)
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.White,
                shadowElevation = 5.dp,
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(modifier = Modifier.padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    qrBitmap?.let {
                        Image(bitmap = it.asImageBitmap(), contentDescription = "vCard QR", modifier = Modifier.size(210.dp))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Scan to instantly save ${member.name}'s vCard", fontSize = 11.sp, color = Color(0xFF64748B))
                }
            }

            Button(
                onClick = {
                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                    if (ContactManager.hasWriteContactsPermission(context)) {
                        scope.launch {
                            isSaving = true
                            val res = ContactManager.saveMemberToPhonebook(context, member, chapterName)
                            isSaving = false
                            Toast.makeText(context, res.message, Toast.LENGTH_LONG).show()
                            onDismiss()
                        }
                    } else {
                        contactsPermLauncher.launch(Manifest.permission.WRITE_CONTACTS)
                    }
                },
                enabled = !isSaving,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = JciColors.RoyalBlue)
            ) {
                if (isSaving) CircularProgressIndicator(color = Color.White, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                else Text("Save to My Phonebook", fontWeight = FontWeight.Bold)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        val msg = "Hello! Here is the verified JCI Lead360 Contact for ${member.name}:\n\nPhone: ${member.phone}\nChapter: ${member.chapterName?.takeIf { it.isNotBlank() } ?: chapterName}\nRole: ${member.role ?: "Active Member"}"
                        AndroidShareManager.openWhatsAppChat(context, null, msg)
                    },
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22C55E))
                ) {
                    Text("💬 Send on WhatsApp", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        AndroidShareManager.shareText(context, vCard, "${member.name} vCard", "Share vCard")
                    },
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE2E8F0), contentColor = Color(0xFF0F172A))
                ) {
                    Text("Share vCard", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

/**
 * Full-Height President Edit / Add Member Sheet with Structured Pickers & Milestones
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MemberEditorModalSheet(
    existingMember: MemberDto?,
    chapterName: String,
    token: String?,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val isEdit = existingMember != null

    val jciRoles = listOf(
        "President", "Immediate Past President", "Vice President", "Secretary", "Treasurer",
        "Director - Growth", "Director - Programs", "Director - Training", "Active Member"
    )
    val statuses = listOf("Active", "Pending", "Inactive")
    val bloodGroups = listOf("A+", "A-", "B+", "B-", "O+", "O-", "AB+", "AB-")

    var name by remember { mutableStateOf(existingMember?.name ?: "") }
    var phone by remember { mutableStateOf(existingMember?.phone ?: "") }
    var email by remember { mutableStateOf(existingMember?.email ?: "") }
    var role by remember { mutableStateOf(existingMember?.role?.takeIf { it.isNotBlank() } ?: "Active Member") }
    var status by remember { mutableStateOf(existingMember?.status?.takeIf { it.isNotBlank() } ?: "Active") }
    var bloodGroup by remember { mutableStateOf(existingMember?.bloodGroup?.takeIf { it.isNotBlank() } ?: "O+") }
    var businessName by remember { mutableStateOf(existingMember?.businessName ?: "") }
    var designation by remember { mutableStateOf(existingMember?.designation ?: "") }
    var businessCategory by remember { mutableStateOf(existingMember?.businessCategory ?: "") }
    var city by remember { mutableStateOf(existingMember?.city ?: "Tirupati") }
    var dob by remember { mutableStateOf(existingMember?.dob ?: "") }
    var anniversaryDate by remember { mutableStateOf(existingMember?.anniversaryDate ?: "") }
    var spouseName by remember { mutableStateOf(existingMember?.spouseName ?: "") }

    var roleMenuOpen by remember { mutableStateOf(false) }
    var statusMenuOpen by remember { mutableStateOf(false) }
    var bloodMenuOpen by remember { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Color.White,
        shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDismiss) { Text("Cancel", color = Color(0xFF64748B)) }
                Text(if (isEdit) "Edit Member" else "Add New Member", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
                TextButton(
                    enabled = !isSaving && name.isNotBlank() && phone.isNotBlank(),
                    onClick = {
                        if (token.isNullOrBlank()) {
                            errorMsg = "Authentication token missing."
                            return@TextButton
                        }
                        scope.launch {
                            isSaving = true
                            errorMsg = null
                            try {
                                val auth = if (token.startsWith("Bearer ")) token else "Bearer $token"
                                val dto = (existingMember ?: MemberDto(
                                    id = "mem_${UUID.randomUUID().toString().take(8)}",
                                    joinYear = "2027",
                                    membershipType = "Active Member",
                                    lat = 13.6288 + Random.nextDouble(-0.02, 0.02),
                                    lng = 79.4192 + Random.nextDouble(-0.02, 0.02),
                                    isLocationSharingEnabled = true
                                )).copy(
                                    name = name.trim(),
                                    phone = phone.trim(),
                                    email = email.trim(),
                                    role = role,
                                    status = status,
                                    bloodGroup = bloodGroup,
                                    chapterName = existingMember?.chapterName?.takeIf { it.isNotBlank() } ?: chapterName,
                                    businessName = businessName.trim(),
                                    designation = designation.trim(),
                                    businessCategory = businessCategory.trim(),
                                    city = city.trim(),
                                    dob = dob.trim(),
                                    anniversaryDate = anniversaryDate.trim(),
                                    spouseName = spouseName.trim()
                                )
                                val resp = withContext(Dispatchers.IO) {
                                    if (isEdit) ApiClient.service.updateMember(auth, dto.id, dto)
                                    else ApiClient.service.saveMember(auth, dto)
                                }
                                if (resp.isSuccessful) {
                                    onSaved()
                                } else {
                                    errorMsg = "Server error (${resp.code()}): unable to save member."
                                }
                            } catch (e: Exception) {
                                errorMsg = e.localizedMessage ?: "Network error while saving member."
                            } finally {
                                isSaving = false
                            }
                        }
                    }
                ) {
                    if (isSaving) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    else Text("Save", fontWeight = FontWeight.Bold, color = JciColors.RoyalBlue)
                }
            }

            if (errorMsg != null) {
                Surface(color = Color(0xFFFEE2E2), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(errorMsg!!, color = Color(0xFFDC2626), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(10.dp))
                }
            }

            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number *") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
            OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email Address") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))

            // Role Dropdown
            ExposedDropdownMenuBox(expanded = roleMenuOpen, onExpandedChange = { roleMenuOpen = it }) {
                OutlinedTextField(
                    value = role,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Chapter Role") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = roleMenuOpen) },
                    modifier = Modifier.menuAnchor().fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )
                ExposedDropdownMenu(expanded = roleMenuOpen, onDismissRequest = { roleMenuOpen = false }) {
                    jciRoles.forEach { r ->
                        DropdownMenuItem(text = { Text(r) }, onClick = { role = r; roleMenuOpen = false })
                    }
                }
            }

            // Membership Status & Blood Group Pickers Row
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ExposedDropdownMenuBox(expanded = statusMenuOpen, onExpandedChange = { statusMenuOpen = it }, modifier = Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = status,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Status") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = statusMenuOpen) },
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                    ExposedDropdownMenu(expanded = statusMenuOpen, onDismissRequest = { statusMenuOpen = false }) {
                        statuses.forEach { s ->
                            DropdownMenuItem(text = { Text(s) }, onClick = { status = s; statusMenuOpen = false })
                        }
                    }
                }

                ExposedDropdownMenuBox(expanded = bloodMenuOpen, onExpandedChange = { bloodMenuOpen = it }, modifier = Modifier.weight(1f)) {
                    OutlinedTextField(
                        value = bloodGroup,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Blood Group") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = bloodMenuOpen) },
                        modifier = Modifier.menuAnchor().fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                    ExposedDropdownMenu(expanded = bloodMenuOpen, onDismissRequest = { bloodMenuOpen = false }) {
                        bloodGroups.forEach { bg ->
                            DropdownMenuItem(text = { Text(bg) }, onClick = { bloodGroup = bg; bloodMenuOpen = false })
                        }
                    }
                }
            }

            Text("OCCUPATION & LOCATION", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF64748B))
            OutlinedTextField(value = businessName, onValueChange = { businessName = it }, label = { Text("Business / Firm Name") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
            OutlinedTextField(value = designation, onValueChange = { designation = it }, label = { Text("Designation") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
            OutlinedTextField(value = businessCategory, onValueChange = { businessCategory = it }, label = { Text("Industry Category") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
            OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City / Location") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))

            Text("CELEBRATION MILESTONES (AUTO-FLYER SYNC)", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF64748B))
            OutlinedTextField(value = dob, onValueChange = { dob = it }, label = { Text("Date of Birth (YYYY-MM-DD)") }, placeholder = { Text("e.g. 1990-05-14") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
            OutlinedTextField(value = anniversaryDate, onValueChange = { anniversaryDate = it }, label = { Text("Wedding Anniversary (YYYY-MM-DD)") }, placeholder = { Text("e.g. 2018-11-22") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
            OutlinedTextField(value = spouseName, onValueChange = { spouseName = it }, label = { Text("Spouse Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
        }
    }
}

/**
 * Full-Screen Interactive Chapter Networking Map (100% Parity with iOS MembersMapSheet)
 * Powered by OSMDroid (zero API key required) with custom profile-photo map pins,
 * live green radar rings, Live Location Sharing toggle pill, and animated bottom preview card!
 */
@Composable
private fun MembersMapFullScreenDialog(
    members: List<MemberDto>,
    chapterName: String,
    token: String?,
    currentMemberId: String?,
    onDismiss: () -> Unit,
    onViewProfile: (MemberDto) -> Unit,
    onExchangeCard: (MemberDto) -> Unit,
    onLocationToggled: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val isSharingActive by LocationTrackingService.isLocationSharingActive.collectAsState()
    val userLocation by LocationTrackingService.currentUserLocation.collectAsState()

    val mappedMembers = remember(members) {
        members.filter { m ->
            val la = m.lat
            val ln = m.lng
            la != null && ln != null && (la != 0.0 || ln != 0.0)
        }
    }

    var selectedPinMember by remember { mutableStateOf<MemberDto?>(null) }
    val memberPhotos = remember { mutableStateMapOf<String, Bitmap?>() }

    val locPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            LocationTrackingService.startTracking(context, token, currentMemberId)
        }
    }

    // Request permission & load avatars for map pins
    LaunchedEffect(mappedMembers) {
        Configuration.getInstance().userAgentValue = context.packageName
        if (LocationTrackingService.checkPermission(context)) {
            LocationTrackingService.startTracking(context, token, currentMemberId)
        } else {
            locPermLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
        mappedMembers.forEach { m ->
            if (!memberPhotos.containsKey(m.id) && !m.photoUrl.isNullOrBlank()) {
                val bmp = AndroidFlyerRenderer.downloadBitmap(m.photoUrl)
                memberPhotos[m.id] = bmp
            }
        }
    }

    val mapView = remember {
        Configuration.getInstance().userAgentValue = context.packageName
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(13.0)
            val startLat = mappedMembers.firstOrNull()?.lat ?: 13.6288
            val startLng = mappedMembers.firstOrNull()?.lng ?: 79.4192
            controller.setCenter(GeoPoint(startLat, startLng))
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(obs)
            mapView.onDetach()
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0F172A))) {
            // Interactive OSM Map Canvas
            AndroidView(
                factory = { mapView },
                update = { view ->
                    view.overlays.clear()
                    mappedMembers.forEach { member ->
                        val lat = member.lat ?: return@forEach
                        val lng = member.lng ?: return@forEach
                        val isSelected = selectedPinMember?.id == member.id
                        val isLive = member.isLocationSharingEnabled == true
                        val pinBitmap = createMemberMapPinBitmap(
                            context = context,
                            memberName = member.name,
                            photo = memberPhotos[member.id],
                            isSelected = isSelected,
                            isLive = isLive
                        )
                        val marker = Marker(view).apply {
                            position = GeoPoint(lat, lng)
                            icon = BitmapDrawable(context.resources, pinBitmap)
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                            title = member.name
                            setOnMarkerClickListener { _, _ ->
                                selectedPinMember = member
                                view.controller.animateTo(GeoPoint(lat, lng))
                                true
                            }
                        }
                        view.overlays.add(marker)
                    }
                    view.invalidate()
                },
                modifier = Modifier.fillMaxSize()
            )

            // Top Overlay: Back/Close + Floating Live Location Sharing Toggle Pill
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = Color.White,
                        shadowElevation = 4.dp,
                        modifier = Modifier.size(40.dp).clickable { onDismiss() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Close, contentDescription = "Close Map", tint = Color(0xFF0F172A))
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White.copy(alpha = 0.95f),
                        shadowElevation = 4.dp
                    ) {
                        Text(
                            "${mappedMembers.size} Mapped",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = JciColors.RoyalBlue,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }

                // Floating Live Location Sharing Status Pill (Matches iOS MembersMapSheet)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.95f),
                    shadowElevation = 5.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(if (isSharingActive) Color(0xFF22C55E) else Color(0xFF94A3B8))
                            )
                            Text(
                                if (isSharingActive) "Live Location Active" else "Share My Location",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A)
                            )
                        }
                        Switch(
                            checked = isSharingActive,
                            onCheckedChange = { enabled ->
                                if (enabled && !LocationTrackingService.checkPermission(context)) {
                                    locPermLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                                }
                                if (!token.isNullOrBlank()) {
                                    LocationTrackingService.toggleLocationSharing(
                                        context = context,
                                        token = token,
                                        currentMemberId = currentMemberId,
                                        enabled = enabled
                                    ) { onLocationToggled() }
                                }
                            },
                            colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF22C55E))
                        )
                    }
                }
            }

            // Animated Bottom Preview Card when a Pin is Tapped
            AnimatedVisibility(
                visible = selectedPinMember != null,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter).padding(16.dp)
            ) {
                selectedPinMember?.let { member ->
                    val distanceText = remember(member, userLocation) {
                        LocationTrackingService.distanceFormatted(member.lat, member.lng)
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Box(
                                    modifier = Modifier
                                        .size(50.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFE0F2FE))
                                        .border(2.dp, JciColors.SkyBlue, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val url = ApiClient.resolveUrl(member.photoUrl)
                                    if (url != null) {
                                        AsyncImage(model = url, contentDescription = member.name, modifier = Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
                                    } else {
                                        Text(member.name.take(1).uppercase(), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = JciColors.RoyalBlue)
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(member.name, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
                                    Text(member.role?.ifBlank { "Member" } ?: "Member", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = JciColors.RoyalBlue)
                                    if (!member.businessName.isNullOrBlank()) {
                                        Text(member.businessName, fontSize = 11.sp, color = Color(0xFF64748B), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    if (!distanceText.isNullOrBlank()) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Icon(Icons.Default.LocationOn, contentDescription = null, tint = Color(0xFF0284C7), modifier = Modifier.size(13.dp))
                                            Text(distanceText, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0284C7))
                                        }
                                    }
                                }
                                IconButton(onClick = { selectedPinMember = null }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color(0xFF94A3B8))
                                }
                            }

                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Button(
                                    onClick = { onViewProfile(member) },
                                    modifier = Modifier.weight(1f).height(42.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF091322))
                                ) {
                                    Text("View Profile", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                Button(
                                    onClick = { onExchangeCard(member) },
                                    modifier = Modifier.weight(1f).height(42.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = JciColors.RoyalBlue)
                                ) {
                                    Text("Exchange", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFF22C55E),
                                    modifier = Modifier.size(42.dp).clickable {
                                        AndroidShareManager.openWhatsAppChat(context, member.phone, "Hello ${member.name}! Spotted you on the $chapterName live networking map.")
                                    }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("💬", fontSize = 18.sp)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Renders custom profile-photo map pin matching iOS MemberMapPinAnnotationView:
 * - Translucent green radar glow if live
 * - White circle avatar + member photo or initial + selected/blue border + live green dot
 * - Inverted triangle pointer + compact white first-name label pill
 */
private fun createMemberMapPinBitmap(
    context: Context,
    memberName: String,
    photo: Bitmap?,
    isSelected: Boolean,
    isLive: Boolean
): Bitmap {
    val density = context.resources.displayMetrics.density
    val w = (92 * density).toInt()
    val h = (90 * density).toInt()
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val cx = w / 2f
    val avatarCy = 30f * density
    val avatarRadius = 21f * density

    // Live radar glow circle
    if (isLive) {
        val radarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.argb(76, 34, 197, 94)
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, avatarCy, 26f * density, radarPaint)
    }

    // White circular container
    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.FILL
    }
    canvas.drawCircle(cx, avatarCy, avatarRadius, bgPaint)

    // Photo or initial inside clipped circle
    val innerR = 19f * density
    val clipPath = Path().apply { addCircle(cx, avatarCy, innerR, Path.Direction.CW) }
    canvas.save()
    canvas.clipPath(clipPath)
    if (photo != null) {
        val srcSize = minOf(photo.width, photo.height)
        val sx = (photo.width - srcSize) / 2
        val sy = (photo.height - srcSize) / 2
        canvas.drawBitmap(
            photo,
            Rect(sx, sy, sx + srcSize, sy + srcSize),
            RectF(cx - innerR, avatarCy - innerR, cx + innerR, avatarCy + innerR),
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        )
    } else {
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.parseColor("#E0F2FE") }
        canvas.drawCircle(cx, avatarCy, innerR, fillPaint)
        val txtPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#005BAA")
            textSize = 15f * density
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val fm = txtPaint.fontMetrics
        canvas.drawText(memberName.take(1).uppercase(), cx, avatarCy - (fm.ascent + fm.descent) / 2f, txtPaint)
    }
    canvas.restore()

    // Border ring
    val borderColor = if (isSelected) android.graphics.Color.parseColor("#091322") else android.graphics.Color.parseColor("#0097D8")
    val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = borderColor
        style = Paint.Style.STROKE
        strokeWidth = (if (isSelected) 3f else 2f) * density
    }
    canvas.drawCircle(cx, avatarCy, avatarRadius, ringPaint)

    // Live green dot badge
    if (isLive) {
        val dotX = cx + 14f * density
        val dotY = avatarCy - 14f * density
        canvas.drawCircle(dotX, dotY, 5.5f * density, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE })
        canvas.drawCircle(dotX, dotY, 4f * density, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.parseColor("#22C55E") })
    }

    // Inverted triangle pointer
    val triTop = avatarCy + avatarRadius - 1f * density
    val triPath = Path().apply {
        moveTo(cx - 5f * density, triTop)
        lineTo(cx + 5f * density, triTop)
        lineTo(cx, triTop + 7f * density)
        close()
    }
    canvas.drawPath(triPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = borderColor })

    // Compact first-name pill below pointer
    val firstName = memberName.trim().substringBefore(" ").take(10)
    val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.parseColor("#0F172A")
        textSize = 10f * density
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val textW = labelPaint.measureText(firstName)
    val pillW = (textW + 12f * density).coerceAtMost(w - 4f * density)
    val pillTop = triTop + 8f * density
    val pillH = 16f * density
    val pillRect = RectF(cx - pillW / 2f, pillTop, cx + pillW / 2f, pillTop + pillH)
    canvas.drawRoundRect(pillRect, 6f * density, 6f * density, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.argb(235, 255, 255, 255) })
    val fm = labelPaint.fontMetrics
    canvas.drawText(firstName, cx, pillRect.centerY() - (fm.ascent + fm.descent) / 2f, labelPaint)

    return bmp
}
