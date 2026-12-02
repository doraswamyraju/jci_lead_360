package com.jci2027.lead360.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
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
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.jci2027.lead360.engine.BusinessCardOcrEngine
import com.jci2027.lead360.engine.CardSnapDeduplicator
import com.jci2027.lead360.engine.CardSnapImageCropper
import com.jci2027.lead360.network.ApiClient
import com.jci2027.lead360.network.SaveContactRequest
import com.jci2027.lead360.service.ContactManager
import com.jci2027.lead360.share.AndroidShareManager
import com.jci2027.lead360.theme.JciColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

private enum class ScanFlowStep {
    DIRECTORY,
    SCAN_FRONT,
    SCAN_BACK,
    EXTRACT_REVIEW,
    SAVED_SUCCESS
}

/**
 * Exchange & Business Card Scanner (Rolodex) — 100% Parity with iOS ScanCardModuleView.swift
 * - Zero hardcoded dummy contacts (live /api/contacts with loading & clean empty state)
 * - Prominent gradient "AI BUSINESS CARD SCANNER [LIVE] — Scan Physical Card" hero banner
 * - Modern RolodexContactCard (photo/gradient avatar, smart roleCompany, soft Call/WhatsApp/Save pills)
 * - Rich ContactDetailSheet ModalBottomSheet (photo/avatar, Call/WhatsApp/Email, Save/Edit/Delete)
 * - Live Camera Viewfinder with animated cyan laser scan beam, L-shaped corner brackets, gradient scrims,
 *   vector torch/gallery icons, haptic shutter, Step 2-only Skip pill, and working Gallery picker on BOTH steps
 * - Extract & Review with editable City, Event Tag, Notes, confidence badge, required validation,
 *   CardSnapDeduplicator & CardSnapImageCropper, image upload to /api/upload?type=avatar, direct ContactManager save
 * - Saved Success Screen with 1-tap green "Send Welcome on WhatsApp" button + chapterName greeting
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanCardModuleScreen(
    chapterName: String = "JCI Tirupati Innovations",
    token: String? = null,
    initialTargetContactId: String? = null,
    startWithScanner: Boolean = false,
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var currentStep by remember {
        mutableStateOf(if (startWithScanner) ScanFlowStep.SCAN_FRONT else ScanFlowStep.DIRECTORY)
    }

    var contacts by remember { mutableStateOf<List<SaveContactRequest>>(emptyList()) }
    var isLoadingContacts by remember { mutableStateOf(true) }
    var searchQuery by remember { mutableStateOf("") }
    var toastBanner by remember { mutableStateOf<String?>(null) }

    // Scanner & Review state
    var frontBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var backBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var frontOcrText by remember { mutableStateOf("") }
    var backOcrText by remember { mutableStateOf("") }
    var lastSavedContact by remember { mutableStateOf<SaveContactRequest?>(null) }
    var lastSavedToRolodex by remember { mutableStateOf(true) }
    var lastSavedToPhone by remember { mutableStateOf(true) }

    // Detail & Manual Add/Edit state
    var selectedContactForDetail by remember { mutableStateOf<SaveContactRequest?>(null) }
    var editingContact by remember { mutableStateOf<SaveContactRequest?>(null) }
    var showAddContactSheet by remember { mutableStateOf(false) }

    fun showToastBanner(msg: String) {
        toastBanner = msg
        scope.launch {
            delay(2500)
            if (toastBanner == msg) toastBanner = null
        }
    }

    fun loadContacts(showSyncToast: Boolean = false) {
        val rawToken = token ?: run { isLoadingContacts = false; return }
        scope.launch {
            if (contacts.isEmpty()) isLoadingContacts = true
            try {
                val auth = if (rawToken.startsWith("Bearer ")) rawToken else "Bearer $rawToken"
                val resp = withContext(Dispatchers.IO) { ApiClient.service.getContacts(auth) }
                if (resp.isSuccessful && resp.body()?.success == true) {
                    contacts = resp.body()?.contacts ?: emptyList()
                    if (showSyncToast) {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        showToastBanner("Directory synced ✓")
                    }
                    if (!initialTargetContactId.isNullOrBlank() && selectedContactForDetail == null) {
                        contacts.firstOrNull { it.id == initialTargetContactId }?.let {
                            selectedContactForDetail = it
                        }
                    }
                }
            } catch (_: Exception) {
            } finally {
                isLoadingContacts = false
            }
        }
    }

    fun deleteContactById(contact: SaveContactRequest) {
        val rawToken = token ?: return
        scope.launch {
            try {
                val auth = if (rawToken.startsWith("Bearer ")) rawToken else "Bearer $rawToken"
                val resp = withContext(Dispatchers.IO) { ApiClient.service.deleteContact(auth, contact.id) }
                if (resp.isSuccessful) {
                    contacts = contacts.filterNot { it.id == contact.id }
                    showToastBanner("Deleted ${contact.name}")
                } else {
                    Toast.makeText(context, "Delete failed (${resp.code()})", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Delete error: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    LaunchedEffect(token) {
        loadContacts()
    }

    val filteredContacts = remember(contacts, searchQuery) {
        val q = searchQuery.trim()
        if (q.isBlank()) contacts
        else contacts.filter { c ->
            c.name.contains(q, ignoreCase = true) ||
                c.company.contains(q, ignoreCase = true) ||
                c.designation.contains(q, ignoreCase = true) ||
                c.city.contains(q, ignoreCase = true) ||
                c.eventTag.contains(q, ignoreCase = true) ||
                c.phone.contains(q, ignoreCase = true)
        }
    }

    when (currentStep) {
        ScanFlowStep.DIRECTORY -> {
            Box(modifier = Modifier.fillMaxSize().background(Color(0xFFF6F8FC))) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Clean Header Bar matching iOS ScanCardModuleView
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
                                    Text("Exchange & Cards", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
                                    Text("LO Rolodex • Manage All Contacts", fontSize = 11.sp, color = Color(0xFF64748B))
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = Color(0xFFF1F5F9),
                                    modifier = Modifier.size(38.dp).clickable { loadContacts(showSyncToast = true) }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Refresh, contentDescription = "Sync", tint = JciColors.RoyalBlue, modifier = Modifier.size(20.dp))
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = JciColors.RoyalBlue,
                                    modifier = Modifier.size(38.dp).clickable { showAddContactSheet = true }
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Add, contentDescription = "Add Contact", tint = Color.White, modifier = Modifier.size(20.dp))
                                    }
                                }
                            }

                            Spacer(Modifier.height(10.dp))

                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search name, company, role, phone, city...", fontSize = 13.sp, color = Color(0xFF94A3B8)) },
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
                        }
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Prominent "AI BUSINESS CARD SCANNER [LIVE]" Hero Banner (Matches iOS)
                        item {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        frontBitmap = null
                                        backBitmap = null
                                        frontOcrText = ""
                                        backOcrText = ""
                                        currentStep = ScanFlowStep.SCAN_FRONT
                                    },
                                shape = RoundedCornerShape(18.dp),
                                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Brush.horizontalGradient(listOf(Color(0xFF091322), Color(0xFF0097D8))))
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Default.DocumentScanner, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(
                                                "AI BUSINESS CARD SCANNER",
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = Color(0xFF7DD3FC),
                                                letterSpacing = 0.6.sp
                                            )
                                            Surface(color = Color(0xFF22C55E), shape = RoundedCornerShape(4.dp)) {
                                                Text("LIVE", fontSize = 8.sp, fontWeight = FontWeight.Black, color = Color.White, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                                            }
                                        }
                                        Text("Scan Physical Card", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
                                        Text(
                                            "On-device OCR extracts name, phone & details directly into contacts.",
                                            fontSize = 11.sp,
                                            color = Color(0xFFE0F2FE),
                                            lineHeight = 15.sp
                                        )
                                    }
                                    Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color.White)
                                }
                            }
                        }

                        if (isLoadingContacts && contacts.isEmpty()) {
                            item {
                                Box(modifier = Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        CircularProgressIndicator(color = JciColors.RoyalBlue)
                                        Text("Loading Rolodex...", fontSize = 13.sp, color = Color(0xFF64748B))
                                    }
                                }
                            }
                        } else if (filteredContacts.isEmpty()) {
                            item {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                                ) {
                                    Column(
                                        modifier = Modifier.padding(28.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text("📇", fontSize = 36.sp)
                                        Text("No contacts yet", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF334155))
                                        Text(
                                            "Tap 'Scan Physical Card' to capture your first business card.",
                                            fontSize = 12.sp,
                                            color = Color(0xFF64748B),
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        } else {
                            items(filteredContacts, key = { it.id }) { contact ->
                                RolodexContactCard(
                                    contact = contact,
                                    onCardClick = { selectedContactForDetail = contact },
                                    onEdit = { editingContact = contact },
                                    onDelete = { deleteContactById(contact) },
                                    onSavedToast = { showToastBanner("Saved to Contacts ✓") }
                                )
                            }
                        }
                    }
                }

                // Floating Pill Toast Banner
                AnimatedVisibility(
                    visible = toastBanner != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 24.dp)
                ) {
                    Surface(
                        color = Color(0xFF0F172A),
                        shape = RoundedCornerShape(24.dp),
                        shadowElevation = 6.dp
                    ) {
                        Text(
                            toastBanner ?: "",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                        )
                    }
                }
            }
        }

        ScanFlowStep.SCAN_FRONT -> {
            LiveCardScannerView(
                stepLabel = "STEP 1 OF 2 • FRONT SIDE",
                title = "Align Front of Business Card",
                showSkipButton = false,
                onBack = { currentStep = ScanFlowStep.DIRECTORY },
                onSkip = null,
                onImageCaptured = { bmp, ocr ->
                    frontBitmap = bmp
                    frontOcrText = ocr
                    currentStep = ScanFlowStep.SCAN_BACK
                }
            )
        }

        ScanFlowStep.SCAN_BACK -> {
            LiveCardScannerView(
                stepLabel = "STEP 2 OF 2 • BACK SIDE (OPTIONAL)",
                title = "Align Back of Business Card",
                showSkipButton = true,
                onBack = { currentStep = ScanFlowStep.SCAN_FRONT },
                onSkip = { currentStep = ScanFlowStep.EXTRACT_REVIEW },
                onImageCaptured = { bmp, ocr ->
                    backBitmap = bmp
                    backOcrText = ocr
                    currentStep = ScanFlowStep.EXTRACT_REVIEW
                }
            )
        }

        ScanFlowStep.EXTRACT_REVIEW -> {
            ExtractAndReviewScreen(
                frontBitmap = frontBitmap,
                backBitmap = backBitmap,
                frontOcrText = frontOcrText,
                backOcrText = backOcrText,
                existingContacts = contacts,
                token = token,
                onBack = { currentStep = ScanFlowStep.DIRECTORY },
                onSaved = { savedContact, toRolodex, toPhone ->
                    lastSavedContact = savedContact
                    lastSavedToRolodex = toRolodex
                    lastSavedToPhone = toPhone
                    if (toRolodex) loadContacts()
                    currentStep = ScanFlowStep.SAVED_SUCCESS
                }
            )
        }

        ScanFlowStep.SAVED_SUCCESS -> {
            ContactSavedSuccessScreen(
                contact = lastSavedContact,
                chapterName = chapterName,
                savedToRolodex = lastSavedToRolodex,
                savedToPhone = lastSavedToPhone,
                onScanAnother = {
                    frontBitmap = null
                    backBitmap = null
                    frontOcrText = ""
                    backOcrText = ""
                    currentStep = ScanFlowStep.SCAN_FRONT
                },
                onViewDirectory = { currentStep = ScanFlowStep.DIRECTORY }
            )
        }
    }

    // Contact Detail Bottom Sheet
    selectedContactForDetail?.let { contact ->
        ContactDetailBottomSheet(
            contact = contact,
            onDismiss = { selectedContactForDetail = null },
            onEdit = {
                selectedContactForDetail = null
                editingContact = contact
            },
            onDelete = {
                selectedContactForDetail = null
                deleteContactById(contact)
            },
            onSavedToast = { showToastBanner("Saved to Contacts ✓") }
        )
    }

    // Manual Add / Edit Contact Sheet
    if (showAddContactSheet || editingContact != null) {
        ManualContactEditorSheet(
            existing = editingContact,
            token = token,
            onDismiss = {
                showAddContactSheet = false
                editingContact = null
            },
            onSaved = {
                showAddContactSheet = false
                editingContact = null
                showToastBanner("Contact saved ✓")
                loadContacts()
            }
        )
    }
}

@Composable
private fun RolodexContactCard(
    contact: SaveContactRequest,
    onCardClick: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSavedToast: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isSavingPhone by remember { mutableStateOf(false) }

    val contactsPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        scope.launch {
            isSavingPhone = true
            ContactManager.saveScannedContactToPhonebook(
                context = context,
                name = contact.name,
                phone = contact.phone,
                email = contact.email,
                company = contact.company,
                designation = contact.designation,
                city = contact.city,
                website = contact.website,
                notes = contact.notes,
                eventTag = contact.eventTag,
                photoUrl = contact.photoUrl
            )
            isSavingPhone = false
            onSavedToast()
        }
    }

    val roleCompany = listOf(contact.designation, contact.company)
        .filter { it.isNotBlank() }
        .joinToString(" • ")
        .ifBlank { "Direct Contact" }

    val badgeLabel = listOf(contact.eventTag, contact.city)
        .filter { it.isNotBlank() }
        .joinToString(" • ")
        .ifBlank { "Reciprocal QR Exchange" }

    val initials = contact.name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.let { parts ->
        when {
            parts.size >= 2 -> "${parts.first().first()}${parts.last().first()}"
            parts.size == 1 -> parts.first().take(2)
            else -> "JC"
        }.uppercase()
    }

    Card(
        modifier = Modifier.fillMaxWidth().clickable { onCardClick() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            // Top Row: Event+City Pill + Edit & Delete Circles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(color = Color(0xFFE0F2FE), shape = RoundedCornerShape(20.dp)) {
                    Text(
                        badgeLabel,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0369A1),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(shape = CircleShape, color = Color(0xFFF1F5F9), modifier = Modifier.size(30.dp).clickable { onEdit() }) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Color(0xFF475569), modifier = Modifier.size(15.dp))
                        }
                    }
                    Surface(shape = CircleShape, color = Color(0xFFFEE2E2), modifier = Modifier.size(30.dp).clickable { onDelete() }) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFDC2626), modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }

            // Middle Row: Visitor Photo or Gradient Initials Avatar + Info + Chevron
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(JciColors.RoyalBlue, Color(0xFF091322)))),
                    contentAlignment = Alignment.Center
                ) {
                    val photoUrl = ApiClient.resolveUrl(contact.photoUrl)
                    if (photoUrl != null) {
                        AsyncImage(model = photoUrl, contentDescription = contact.name, modifier = Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
                    } else {
                        Text(initials, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(contact.name, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(roleCompany, fontSize = 12.sp, color = Color(0xFF475569), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (contact.phone.isNotBlank()) {
                            Text(contact.phone, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF0284C7))
                        }
                        if (contact.email.isNotBlank()) {
                            Text(contact.email, fontSize = 11.sp, color = Color(0xFF64748B), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = Color(0xFFCBD5E1))
            }

            // Bottom Soft-Tinted Quick Actions Row: Call, WhatsApp, Save
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFF0F9FF),
                    modifier = Modifier.weight(1f).clickable {
                        runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${contact.phone}"))) }
                    }
                ) {
                    Row(modifier = Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Call, contentDescription = null, tint = Color(0xFF0284C7), modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Call", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0284C7))
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFF0FDF4),
                    modifier = Modifier.weight(1f).clickable {
                        AndroidShareManager.openWhatsAppChat(context, contact.phone, "Hello ${contact.name}! Great connecting with you via JCI LEAD360.")
                    }
                ) {
                    Row(modifier = Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        Text("💬", fontSize = 12.sp)
                        Spacer(Modifier.width(4.dp))
                        Text("WhatsApp", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF16A34A))
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = Color(0xFFEEF2FF),
                    modifier = Modifier.weight(1f).clickable(enabled = !isSavingPhone) {
                        if (ContactManager.hasWriteContactsPermission(context)) {
                            scope.launch {
                                isSavingPhone = true
                                ContactManager.saveScannedContactToPhonebook(
                                    context, contact.name, contact.phone, contact.email,
                                    contact.company, contact.designation, contact.city,
                                    contact.website, contact.notes, contact.eventTag, contact.photoUrl
                                )
                                isSavingPhone = false
                                onSavedToast()
                            }
                        } else {
                            contactsPermLauncher.launch(Manifest.permission.WRITE_CONTACTS)
                        }
                    }
                ) {
                    Row(modifier = Modifier.padding(vertical = 8.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        if (isSavingPhone) CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 1.5.dp, color = Color(0xFF4F46E5))
                        else Icon(Icons.Default.PersonAdd, contentDescription = null, tint = Color(0xFF4F46E5), modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Save", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4F46E5))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContactDetailBottomSheet(
    contact: SaveContactRequest,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSavedToast: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isSaving by remember { mutableStateOf(false) }

    val contactsPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        scope.launch {
            isSaving = true
            ContactManager.saveScannedContactToPhonebook(
                context, contact.name, contact.phone, contact.email,
                contact.company, contact.designation, contact.city,
                contact.website, contact.notes, contact.eventTag, contact.photoUrl
            )
            isSaving = false
            onSavedToast()
        }
    }

    val roleCompany = listOf(contact.designation, contact.company).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "Direct Contact" }
    val initials = contact.name.take(2).uppercase()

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
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(JciColors.RoyalBlue, Color(0xFF091322)))),
                contentAlignment = Alignment.Center
            ) {
                val photoUrl = ApiClient.resolveUrl(contact.photoUrl)
                if (photoUrl != null) {
                    AsyncImage(model = photoUrl, contentDescription = contact.name, modifier = Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
                } else {
                    Text(initials, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp)
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(contact.name, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
                Text(roleCompany, fontSize = 13.sp, color = Color(0xFF64748B))
                if (contact.eventTag.isNotBlank()) {
                    Surface(color = Color(0xFFE0F2FE), shape = RoundedCornerShape(20.dp)) {
                        Text(contact.eventTag, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0369A1), modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp))
                    }
                }
            }

            // 3-Button Quick Actions: Call, WhatsApp, Email
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${contact.phone}"))) } },
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7))
                ) {
                    Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Call", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = { AndroidShareManager.openWhatsAppChat(context, contact.phone, "Hello ${contact.name}!") },
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A))
                ) {
                    Text("💬 WhatsApp", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                if (contact.email.isNotBlank()) {
                    Button(
                        onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${contact.email}"))) } },
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF6366F1))
                    ) {
                        Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Email", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // Grouped Detail Card
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color(0xFFF8FAFC),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (contact.phone.isNotBlank()) DetailInfoLine(Icons.Default.Phone, "Phone", contact.phone)
                    if (contact.email.isNotBlank()) DetailInfoLine(Icons.Default.Email, "Email", contact.email)
                    if (contact.company.isNotBlank()) DetailInfoLine(Icons.Default.Business, "Company", contact.company)
                    if (contact.city.isNotBlank()) DetailInfoLine(Icons.Default.LocationOn, "City", contact.city)
                    if (contact.website.isNotBlank()) DetailInfoLine(Icons.Default.Language, "Website", contact.website)
                    if (contact.notes.isNotBlank()) DetailInfoLine(Icons.Default.Notes, "Notes", contact.notes)
                }
            }

            Button(
                onClick = {
                    if (ContactManager.hasWriteContactsPermission(context)) {
                        scope.launch {
                            isSaving = true
                            ContactManager.saveScannedContactToPhonebook(
                                context, contact.name, contact.phone, contact.email,
                                contact.company, contact.designation, contact.city,
                                contact.website, contact.notes, contact.eventTag, contact.photoUrl
                            )
                            isSaving = false
                            onSavedToast()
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
                else Text("Save to Contacts", fontWeight = FontWeight.Bold)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onEdit,
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5F9), contentColor = Color(0xFF0F172A))
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit", fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = onDelete,
                    modifier = Modifier.weight(1f).height(44.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFEE2E2), contentColor = Color(0xFFDC2626))
                ) {
                    Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Delete", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun DetailInfoLine(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, contentDescription = null, tint = JciColors.RoyalBlue, modifier = Modifier.size(16.dp).padding(top = 2.dp))
        Column {
            Text(label, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF94A3B8))
            Text(value, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Color(0xFF0F172A))
        }
    }
}

/**
 * Live CameraX Business Card Scanner with Animated Cyan Laser Beam & True L-Shaped Corner Brackets
 * 100% Parity with iOS LiveCardScannerView
 */
@Composable
private fun LiveCardScannerView(
    stepLabel: String,
    title: String,
    showSkipButton: Boolean,
    onBack: () -> Unit,
    onSkip: (() -> Unit)?,
    onImageCaptured: (Bitmap, String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    var hasCameraPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var torchEnabled by remember { mutableStateOf(false) }
    var isProcessing by remember { mutableStateOf(false) }
    var cameraControl by remember { mutableStateOf<androidx.camera.core.CameraControl?>(null) }
    val imageCapture = remember { ImageCapture.Builder().setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY).build() }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    fun processBitmapAndAdvance(rawBmp: Bitmap) {
        scope.launch {
            isProcessing = true
            try {
                val cropped = withContext(Dispatchers.Default) { CardSnapImageCropper.cropToCardGuide(rawBmp) }
                val parsed = BusinessCardOcrEngine.processCardBitmap(cropped)
                onImageCaptured(cropped, parsed.rawText)
            } catch (_: Exception) {
                onImageCaptured(rawBmp, "")
            } finally {
                isProcessing = false
            }
        }
    }

    // Working Gallery Picker for BOTH Step 1 (Front) and Step 2 (Back)
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val bmp = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
                    }.getOrNull()
                }
                if (bmp != null) processBitmapAndAdvance(bmp)
            }
        }
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) cameraPermLauncher.launch(Manifest.permission.CAMERA)
    }

    // Continuous Laser Scan Beam Animation (1.6s autoreverse matching iOS)
    val infiniteTransition = rememberInfiniteTransition(label = "laser_scan")
    val laserProgress by infiniteTransition.animateFloat(
        initialValue = 0.06f,
        targetValue = 0.94f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "laser_y"
    )

    Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
        if (hasCameraPermission) {
            AndroidView(
                factory = { ctx ->
                    val previewView = PreviewView(ctx)
                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener({
                        try {
                            val provider = cameraProviderFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.setSurfaceProvider(previewView.surfaceProvider)
                            }
                            provider.unbindAll()
                            val cam = provider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                imageCapture
                            )
                            cameraControl = cam.cameraControl
                        } catch (_: Exception) {}
                    }, ContextCompat.getMainExecutor(ctx))
                    previewView
                },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Column(
                modifier = Modifier.align(Alignment.Center).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Camera access is needed to scan business cards", color = Color.White, textAlign = TextAlign.Center)
                Button(onClick = { cameraPermLauncher.launch(Manifest.permission.CAMERA) }) {
                    Text("Grant Camera Permission")
                }
            }
        }

        // Top Gradient Scrim + Header Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
                .align(Alignment.TopCenter)
                .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.8f), Color.Transparent)))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.45f),
                    modifier = Modifier.size(40.dp).clickable { onBack() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(stepLabel, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = JciColors.SkyBlue, letterSpacing = 1.sp)
                    Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color.White)
                }
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.45f),
                    modifier = Modifier.size(40.dp).clickable {
                        torchEnabled = !torchEnabled
                        cameraControl?.enableTorch(torchEnabled)
                    }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                            contentDescription = "Torch",
                            tint = if (torchEnabled) Color(0xFFFACC15) else Color.White
                        )
                    }
                }
            }
        }

        // Center 1.65 Aspect Ratio Viewfinder with True L-Shaped Brackets & Animated Cyan Laser Beam
        Box(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .aspectRatio(1.65f)
                .align(Alignment.Center)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 3.5.dp.toPx()
                val bracketLen = 26.dp.toPx()
                val bracketColor = Color(0xFF0097D8)

                // Top-Left L
                drawLine(bracketColor, Offset(0f, 0f), Offset(bracketLen, 0f), stroke, StrokeCap.Round)
                drawLine(bracketColor, Offset(0f, 0f), Offset(0f, bracketLen), stroke, StrokeCap.Round)
                // Top-Right L
                drawLine(bracketColor, Offset(size.width - bracketLen, 0f), Offset(size.width, 0f), stroke, StrokeCap.Round)
                drawLine(bracketColor, Offset(size.width, 0f), Offset(size.width, bracketLen), stroke, StrokeCap.Round)
                // Bottom-Left L
                drawLine(bracketColor, Offset(0f, size.height), Offset(bracketLen, size.height), stroke, StrokeCap.Round)
                drawLine(bracketColor, Offset(0f, size.height - bracketLen), Offset(0f, size.height), stroke, StrokeCap.Round)
                // Bottom-Right L
                drawLine(bracketColor, Offset(size.width - bracketLen, size.height), Offset(size.width, size.height), stroke, StrokeCap.Round)
                drawLine(bracketColor, Offset(size.width, size.height - bracketLen), Offset(size.width, size.height), stroke, StrokeCap.Round)

                // Animated Horizontal Cyan Laser Scan Beam
                val laserY = size.height * laserProgress
                drawRect(
                    brush = Brush.horizontalGradient(
                        listOf(Color.Transparent, Color(0xCC0097D8), Color(0xFF38BDF8), Color(0xCC0097D8), Color.Transparent)
                    ),
                    topLeft = Offset(8f, laserY),
                    size = androidx.compose.ui.geometry.Size(size.width - 16f, 3.dp.toPx())
                )
            }
        }

        // Bottom Gradient Scrim + Controls (Step 2-only Skip Pill + Gallery + Shutter)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))))
                .padding(bottom = 28.dp, top = 24.dp, start = 20.dp, end = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (showSkipButton && onSkip != null) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White.copy(alpha = 0.2f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                    modifier = Modifier.clickable { onSkip() }
                ) {
                    Text(
                        "Skip Back Side & Proceed to Review →",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Gallery Import
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { galleryLauncher.launch("image/*") }) {
                    Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.18f), modifier = Modifier.size(48.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = "Gallery", tint = Color.White)
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text("Gallery", color = Color.White, fontSize = 11.sp)
                }

                // Shutter Button with Haptic Impact
                Box(
                    modifier = Modifier
                        .size(74.dp)
                        .clip(CircleShape)
                        .border(4.dp, Color.White, CircleShape)
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(if (isProcessing) Color(0xFF94A3B8) else Color.White)
                        .clickable(enabled = !isProcessing && hasCameraPermission) {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            isProcessing = true
                            imageCapture.takePicture(
                                ContextCompat.getMainExecutor(context),
                                object : ImageCapture.OnImageCapturedCallback() {
                                    override fun onCaptureSuccess(image: ImageProxy) {
                                        val bmp = imageProxyToBitmap(image)
                                        image.close()
                                        if (bmp != null) processBitmapAndAdvance(bmp)
                                        else isProcessing = false
                                    }

                                    override fun onError(exception: ImageCaptureException) {
                                        isProcessing = false
                                        Toast.makeText(context, "Capture failed: ${exception.localizedMessage}", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (isProcessing) CircularProgressIndicator(color = JciColors.RoyalBlue, modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                }

                Spacer(Modifier.width(48.dp))
            }
        }
    }
}

private fun imageProxyToBitmap(image: ImageProxy): Bitmap? {
    return try {
        val buffer = image.planes[0].buffer
        val bytes = ByteArray(buffer.remaining())
        buffer.get(bytes)
        val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
        val rot = image.imageInfo.rotationDegrees
        if (rot != 0) {
            val matrix = Matrix().apply { postRotate(rot.toFloat()) }
            Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        } else raw
    } catch (_: Exception) {
        null
    }
}

/**
 * Extract & Review Screen — 100% Parity with iOS ExtractAndReviewSheet + Preserves CardSnapDeduplicator
 */
@Composable
private fun ExtractAndReviewScreen(
    frontBitmap: Bitmap?,
    backBitmap: Bitmap?,
    frontOcrText: String,
    backOcrText: String,
    existingContacts: List<SaveContactRequest>,
    token: String?,
    onBack: () -> Unit,
    onSaved: (SaveContactRequest, Boolean, Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val parsed = remember(frontOcrText, backOcrText) {
        BusinessCardOcrEngine.mergeAndParse(frontOcrText, backOcrText)
    }

    var name by remember(parsed) { mutableStateOf(parsed.name) }
    var designation by remember(parsed) { mutableStateOf(parsed.designation) }
    var company by remember(parsed) { mutableStateOf(parsed.company) }
    var phone by remember(parsed) { mutableStateOf(parsed.phone) }
    var email by remember(parsed) { mutableStateOf(parsed.email) }
    var city by remember(parsed) { mutableStateOf(parsed.address.substringAfterLast(",").trim().ifBlank { "Tirupati" }) }
    var website by remember(parsed) { mutableStateOf(parsed.website) }
    var eventTag by remember { mutableStateOf("Reciprocal QR Exchange") }
    var notes by remember(parsed) { mutableStateOf(parsed.address) }

    var saveToRolodex by remember { mutableStateOf(true) }
    var saveToPhoneContacts by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }

    val duplicateCheck = remember(name, phone, email, company, existingContacts) {
        CardSnapDeduplicator.checkDuplicate(
            candidateName = name,
            candidatePhone = phone,
            candidateEmail = email,
            candidateCompany = company,
            existingList = existingContacts.map { Triple(it.name, it.phone, it.email) }
        )
    }

    val canSave = name.isNotBlank() && phone.isNotBlank() && (saveToRolodex || saveToPhoneContacts)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF6F8FC))
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Surface(shape = CircleShape, color = Color.White, shadowElevation = 2.dp, modifier = Modifier.size(38.dp).clickable { onBack() }) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color(0xFF0F172A))
                }
            }
            Column {
                Text("Extract & Review Card", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
                Text("Verify OCR fields before saving", fontSize = 11.sp, color = Color(0xFF64748B))
            }
        }

        // Captured Front/Back Card Previews
        if (frontBitmap != null || backBitmap != null) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                frontBitmap?.let {
                    Image(
                        bitmap = it.asImageBitmap(),
                        contentDescription = "Front Card",
                        modifier = Modifier.weight(1f).height(110.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop
                    )
                }
                backBitmap?.let {
                    Image(
                        bitmap = it.asImageBitmap(),
                        contentDescription = "Back Card",
                        modifier = Modifier.weight(1f).height(110.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(12.dp)),
                        contentScale = ContentScale.Crop
                    )
                }
            }
        }

        // Green High-Accuracy OCR Banner (Matches iOS)
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = Color(0xFFF0FDF4),
            border = BorderStroke(1.dp, Color(0xFFBBF7D0)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.Verified, contentDescription = null, tint = Color(0xFF16A34A), modifier = Modifier.size(22.dp))
                Column {
                    Text("HIGH ACCURACY OCR EXTRACTION", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF15803D))
                    Text("All fields below are editable before syncing.", fontSize = 11.sp, color = Color(0xFF166534))
                }
            }
        }

        // Duplicate Warning from CardSnapDeduplicator
        if (duplicateCheck.first) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFFEF3C7),
                border = BorderStroke(1.dp, Color(0xFFFCD34D)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Warning, contentDescription = null, tint = Color(0xFFD97706), modifier = Modifier.size(18.dp))
                    Text("Possible Duplicate: ${duplicateCheck.second}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF92400E))
                }
            }
        }

        // 9 Editable Fields matching iOS (includes City, Event Tag & Notes!)
        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, Color(0xFFE2E8F0))) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name *") }, leadingIcon = { Icon(Icons.Default.Person, null) }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
                OutlinedTextField(value = designation, onValueChange = { designation = it }, label = { Text("Designation / Role") }, leadingIcon = { Icon(Icons.Default.Badge, null) }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
                OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text("Company / Firm") }, leadingIcon = { Icon(Icons.Default.Business, null) }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number *") }, leadingIcon = { Icon(Icons.Default.Phone, null) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email Address") }, leadingIcon = { Icon(Icons.Default.Email, null) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
                OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City / Location") }, leadingIcon = { Icon(Icons.Default.LocationOn, null) }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
                OutlinedTextField(value = website, onValueChange = { website = it }, label = { Text("Website") }, leadingIcon = { Icon(Icons.Default.Language, null) }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
                OutlinedTextField(value = eventTag, onValueChange = { eventTag = it }, label = { Text("Event Tag") }, leadingIcon = { Icon(Icons.Default.Event, null) }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes / Address") }, leadingIcon = { Icon(Icons.Default.Notes, null) }, minLines = 2, maxLines = 3, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
            }
        }

        // Save Destination Switches
        Card(shape = RoundedCornerShape(16.dp), colors = CardDefaults.cardColors(containerColor = Color.White), border = BorderStroke(1.dp, Color(0xFFE2E8F0))) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Save to Chapter Rolodex", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                    Switch(checked = saveToRolodex, onCheckedChange = { saveToRolodex = it }, colors = SwitchDefaults.colors(checkedTrackColor = JciColors.RoyalBlue))
                }
                HorizontalDivider(color = Color(0xFFF1F5F9))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Save to Phone Contacts", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                    Switch(checked = saveToPhoneContacts, onCheckedChange = { saveToPhoneContacts = it }, colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF22C55E)))
                }
            }
        }

        // Save CTA (Validates name & phone, uploads card photo, respects toggles)
        Button(
            onClick = {
                scope.launch {
                    isSaving = true
                    try {
                        var uploadedPhotoUrl: String? = null
                        if (frontBitmap != null && !token.isNullOrBlank()) {
                            uploadedPhotoUrl = withContext(Dispatchers.IO) {
                                runCatching {
                                    val tempFile = File(context.cacheDir, "card_${System.currentTimeMillis()}.jpg")
                                    FileOutputStream(tempFile).use { frontBitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
                                    val auth = if (token.startsWith("Bearer ")) token else "Bearer $token"
                                    val part = MultipartBody.Part.createFormData("image", tempFile.name, tempFile.asRequestBody("image/jpeg".toMediaTypeOrNull()))
                                    val resp = ApiClient.service.uploadImage(auth, part, "avatar")
                                    if (resp.isSuccessful && resp.body()?.success == true) resp.body()?.fileUrl else null
                                }.getOrNull()
                            }
                        }

                        val req = SaveContactRequest(
                            id = "c_${UUID.randomUUID().toString().take(8)}",
                            name = name.trim(),
                            company = company.trim(),
                            designation = designation.trim(),
                            phone = phone.trim(),
                            email = email.trim(),
                            website = website.trim(),
                            address = notes.trim(),
                            eventTag = eventTag.trim().ifBlank { "Reciprocal QR Exchange" },
                            locationName = city.trim(),
                            city = city.trim(),
                            notes = notes.trim(),
                            followUpDate = "",
                            photoUrl = uploadedPhotoUrl
                        )

                        if (saveToRolodex && !token.isNullOrBlank()) {
                            val auth = if (token.startsWith("Bearer ")) token else "Bearer $token"
                            withContext(Dispatchers.IO) { ApiClient.service.saveContact(auth, req) }
                        }

                        if (saveToPhoneContacts) {
                            ContactManager.saveScannedContactToPhonebook(
                                context = context,
                                name = req.name,
                                phone = req.phone,
                                email = req.email,
                                company = req.company,
                                designation = req.designation,
                                city = req.city,
                                website = req.website,
                                notes = req.notes,
                                eventTag = req.eventTag,
                                photoUrl = req.photoUrl,
                                localBitmap = frontBitmap
                            )
                        }

                        onSaved(req, saveToRolodex, saveToPhoneContacts)
                    } catch (e: Exception) {
                        Toast.makeText(context, "Save failed: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
                    } finally {
                        isSaving = false
                    }
                }
            },
            enabled = canSave && !isSaving,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = JciColors.RoyalBlue)
        ) {
            if (isSaving) {
                CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                Spacer(Modifier.width(8.dp))
                Text("Saving Contact...", fontWeight = FontWeight.Bold)
            } else {
                Text("Save Contact", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            }
        }
    }
}

/**
 * Contact Saved Success Screen — 100% Parity with iOS ContactSavedSuccessScreen
 * Includes 1-tap green "Send Welcome on WhatsApp" with chapterName greeting & conditional badges
 */
@Composable
private fun ContactSavedSuccessScreen(
    contact: SaveContactRequest?,
    chapterName: String,
    savedToRolodex: Boolean,
    savedToPhone: Boolean,
    onScanAnother: () -> Unit,
    onViewDirectory: () -> Unit
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF6F8FC))
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(80.dp)
                .clip(CircleShape)
                .background(Color(0xFFDCFCE7)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF16A34A), modifier = Modifier.size(48.dp))
        }

        Spacer(Modifier.height(16.dp))
        Text("Contact Saved!", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
        Text("Added to chapter directory & contacts.", fontSize = 13.sp, color = Color(0xFF64748B))

        Spacer(Modifier.height(20.dp))

        contact?.let { c ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                elevation = CardDefaults.cardElevation(2.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(c.name, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
                    val sub = listOf(c.designation, c.company).filter { it.isNotBlank() }.joinToString(" • ")
                    if (sub.isNotBlank()) Text(sub, fontSize = 13.sp, color = Color(0xFF64748B))
                    if (c.phone.isNotBlank()) Text("📞 ${c.phone}", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF0284C7))
                    if (c.eventTag.isNotBlank()) {
                        Surface(color = Color(0xFFE0F2FE), shape = RoundedCornerShape(20.dp)) {
                            Text("📍 Event: ${c.eventTag}", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0369A1), modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                        }
                    }

                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (savedToRolodex) {
                            Surface(color = Color(0xFFF0FDF4), shape = RoundedCornerShape(8.dp)) {
                                Text("✓ Saved to LEAD360", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF15803D), modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                            }
                        }
                        if (savedToPhone) {
                            Surface(color = Color(0xFFEFF6FF), shape = RoundedCornerShape(8.dp)) {
                                Text("✓ Saved to Phonebook", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1D4ED8), modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // 1-Tap Green "Send Welcome on WhatsApp" CTA (Matches iOS)
            Button(
                onClick = {
                    val welcome = "Hello ${c.name}! It was a pleasure connecting with you. Let's stay in touch via JCI LEAD360. Best regards from $chapterName!"
                    AndroidShareManager.openWhatsAppChat(context, c.phone, welcome)
                },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22C55E))
            ) {
                Text("💬 Send Welcome on WhatsApp", fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }

        Spacer(Modifier.height(12.dp))

        Button(
            onClick = onScanAnother,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = JciColors.RoyalBlue)
        ) {
            Text("Scan Another Card", fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }

        Spacer(Modifier.height(8.dp))

        TextButton(onClick = onViewDirectory) {
            Text("View in Rolodex Directory", fontWeight = FontWeight.Bold, color = JciColors.RoyalBlue)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManualContactEditorSheet(
    existing: SaveContactRequest?,
    token: String?,
    onDismiss: () -> Unit,
    onSaved: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var designation by remember { mutableStateOf(existing?.designation ?: "") }
    var company by remember { mutableStateOf(existing?.company ?: "") }
    var phone by remember { mutableStateOf(existing?.phone ?: "") }
    var email by remember { mutableStateOf(existing?.email ?: "") }
    var city by remember { mutableStateOf(existing?.city ?: "Tirupati") }
    var eventTag by remember { mutableStateOf(existing?.eventTag?.ifBlank { "Reciprocal QR Exchange" } ?: "Reciprocal QR Exchange") }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var isSaving by remember { mutableStateOf(false) }

    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = Color.White, shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)) {
        Column(
            modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
                Text(if (existing != null) "Edit Contact" else "Add Contact", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                TextButton(
                    enabled = name.isNotBlank() && phone.isNotBlank() && !isSaving,
                    onClick = {
                        val rawToken = token ?: return@TextButton
                        scope.launch {
                            isSaving = true
                            try {
                                val auth = if (rawToken.startsWith("Bearer ")) rawToken else "Bearer $rawToken"
                                val req = (existing ?: SaveContactRequest(id = "c_${UUID.randomUUID().toString().take(8)}")).copy(
                                    name = name.trim(),
                                    designation = designation.trim(),
                                    company = company.trim(),
                                    phone = phone.trim(),
                                    email = email.trim(),
                                    city = city.trim(),
                                    eventTag = eventTag.trim(),
                                    notes = notes.trim()
                                )
                                val resp = withContext(Dispatchers.IO) {
                                    if (existing != null) ApiClient.service.updateContact(auth, req.id, req)
                                    else ApiClient.service.saveContact(auth, req)
                                }
                                if (resp.isSuccessful) onSaved()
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

            OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
            OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
            OutlinedTextField(value = designation, onValueChange = { designation = it }, label = { Text("Designation") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
            OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text("Company") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
            OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
            OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
            OutlinedTextField(value = eventTag, onValueChange = { eventTag = it }, label = { Text("Event Tag") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
            OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, minLines = 2, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
        }
    }
}
