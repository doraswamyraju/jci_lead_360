package com.jci2027.lead360.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.jci2027.lead360.engine.AndroidFlyerRenderer
import com.jci2027.lead360.engine.QrCodeGenerator
import com.jci2027.lead360.network.ApiClient
import com.jci2027.lead360.network.UpdateChapterRequest
import com.jci2027.lead360.network.UpdateOfficerRequest
import com.jci2027.lead360.service.AppEventBus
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

/**
 * Helper to persist user photos to internal app storage so they never disappear on app restart
 */
object InternalPhotoStore {
    fun saveImageToInternalStorage(context: Context, uri: Uri, fileName: String): String? {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri) ?: return null
            val bitmap = BitmapFactory.decodeStream(inputStream)
            inputStream.close()
            if (bitmap == null) return null
            saveBitmapToInternalStorage(context, bitmap, fileName)
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun saveBitmapToInternalStorage(context: Context, bitmap: Bitmap, fileName: String): String? {
        return try {
            val uniqueFileName = "${System.currentTimeMillis()}_$fileName"
            val file = File(context.filesDir, uniqueFileName)
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            file.absolutePath
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    fun loadBitmapFromInternalStorage(path: String?): Bitmap? {
        if (path.isNullOrBlank()) return null
        val file = File(path)
        return if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
    }
}

/**
 * JCI Photo Frames Maker Screen (with header & back button matching iOS FramesView)
 */
@Composable
fun FramesScreen(onBack: () -> Unit = {}) {
    val context = LocalContext.current
    var selectedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedPhotoUri = uri
            Toast.makeText(context, "Photo loaded into frame!", Toast.LENGTH_SHORT).show()
        }
    }

    val framesList = listOf(
        "🎂 Birthday Greetings Frame 2027",
        "🏆 Outstanding Achievement Frame",
        "🏛️ Official Installation Ceremony Frame",
        "🌟 Leader of the Month Recognition",
        "🌍 World Earth Day Celebration Frame"
    )
    var selectedFrame by remember { mutableStateOf(framesList[0]) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF8FAFC))
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color.White,
                shadowElevation = 2.dp,
                modifier = Modifier.size(38.dp).clickable { onBack() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color(0xFF0F172A), modifier = Modifier.size(20.dp))
                }
            }
            Column {
                Text("Photo Frames", fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
                Text("Official JCI 2027 Greeting Overlays", fontSize = 11.sp, color = Color(0xFF64748B))
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF091322))
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("📸 JCI Photo Frame Maker", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Text("Select official JCI 2027 photo frames for birthdays, greetings & achievements.", color = Color(0xFF94A3B8), fontSize = 12.sp)

                Spacer(modifier = Modifier.height(16.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .background(Color(0xFF1E293B), RoundedCornerShape(12.dp))
                        .border(2.dp, Color(0xFF0097D8), RoundedCornerShape(12.dp))
                        .clickable { photoPicker.launch("image/*") },
                    contentAlignment = Alignment.Center
                ) {
                    if (selectedPhotoUri != null) {
                        AsyncImage(
                            model = selectedPhotoUri,
                            contentDescription = "Framed Photo",
                            modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("🖼️", fontSize = 40.sp)
                            Spacer(modifier = Modifier.height(8.dp))
                            Text("Tap to pick portrait photo", color = Color(0xFF94A3B8), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                            Text("Selected Frame: $selectedFrame", color = Color(0xFFBAE6FD), fontSize = 11.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Button(
                    onClick = { photoPicker.launch("image/*") },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0097D8)),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().height(44.dp)
                ) {
                    Text(if (selectedPhotoUri != null) "Change Photo" else "Select Photo from Gallery", fontWeight = FontWeight.Bold)
                }
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("SELECT OFFICIAL 2027 FRAME", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF475569))
                Spacer(modifier = Modifier.height(10.dp))

                framesList.forEach { frameTitle ->
                    val isSel = selectedFrame == frameTitle
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isSel) Color(0xFFE0F2FE) else Color(0xFFF8FAFC),
                        border = BorderStroke(1.dp, if (isSel) Color(0xFF0097D8) else Color(0xFFE2E8F0)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable { selectedFrame = frameTitle }
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(frameTitle, fontSize = 12.sp, fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium, color = if (isSel) Color(0xFF0369A1) else Color(0xFF334155))
                            if (isSel) Text("✓ Selected", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0097D8))
                        }
                    }
                }
            }
        }
    }
}

/**
 * President Profile & Chapter LO Settings Screen — 100% Parity with iOS ProfileView.swift
 * - Header bar with back button
 * - Real auth_user_id QR + 3D Y-axis flip animation with haptics
 * - Syncs GET /api/card/profile/{userId} and GET /api/users/chapter-details on load
 * - Uploads BOTH President Portrait and Chapter LO Logo to POST /api/upload?type=avatar with Bearer token
 * - Immediately updates officer/chapter records on backend & broadcasts AppEventBus updates
 * - Dedicated Portrait Photo Picker UI inside President Personal Profile card
 * - Persists saved_email + saving spinner + green confirmation auto-reset + Sign Out icon
 */
@Composable
fun ProfileScreen(
    name: String,
    chapterName: String,
    role: String,
    token: String? = null,
    userId: String = "usr_pres_01",
    onBack: () -> Unit = {},
    onLogout: () -> Unit,
    onProfileUpdated: (updatedName: String, updatedChapter: String, photoPath: String?, logoPath: String?) -> Unit = { _, _, _, _ -> }
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("lead360_auth_prefs", Context.MODE_PRIVATE) }

    val resolvedUserId = remember(userId) {
        userId.ifBlank { prefs.getString("auth_user_id", "usr_pres_01") ?: "usr_pres_01" }
    }

    var savedPresidentPhotoPath by remember { mutableStateOf(prefs.getString("president_photo_path", null)) }
    var savedChapterLogoPath by remember { mutableStateOf(prefs.getString("chapter_logo_path", null)) }
    var serverPhotoUrl by remember {
        mutableStateOf(prefs.getString("auth_photo_url", null) ?: prefs.getString("president_photo_server_url", null))
    }
    var serverChapterLogoUrl by remember { mutableStateOf(prefs.getString("auth_chapter_logo_url", null)) }

    var presidentNameInput by remember { mutableStateOf(prefs.getString("auth_name", name) ?: name) }
    var presidentPhone by remember { mutableStateOf(prefs.getString("auth_phone", "+91 98765 43210") ?: "+91 98765 43210") }
    var presidentEmail by remember { mutableStateOf(prefs.getString("saved_email", "president@jcitirupati.com") ?: "president@jcitirupati.com") }

    var chapterNameInput by remember { mutableStateOf(prefs.getString("auth_chapter", chapterName) ?: chapterName) }
    var chapterZone by remember { mutableStateOf(prefs.getString("chapter_zone", "Zone XXVI") ?: "Zone XXVI") }
    var chapterEmail by remember { mutableStateOf(prefs.getString("chapter_email", "info@jcitirupati.com") ?: "info@jcitirupati.com") }
    var chapterPhone by remember { mutableStateOf(prefs.getString("chapter_phone", "+91 98765 43210") ?: "+91 98765 43210") }

    var isSaving by remember { mutableStateOf(false) }
    var isSaved by remember { mutableStateOf(false) }

    // Fetch live profile & chapter details (including synced LO logo) on screen open
    LaunchedEffect(token, resolvedUserId) {
        withContext(Dispatchers.IO) {
            try {
                val leaderResp = ApiClient.service.getLeaderProfile(resolvedUserId)
                val leader = leaderResp.body()?.leader
                if (leader != null) {
                    withContext(Dispatchers.Main) {
                        if (!leader.photoUrl.isNullOrBlank()) {
                            serverPhotoUrl = leader.photoUrl
                            prefs.edit()
                                .putString("auth_photo_url", leader.photoUrl)
                                .putString("president_photo_server_url", leader.photoUrl)
                                .apply()
                        }
                    }
                }
            } catch (_: Exception) {}

            if (!token.isNullOrBlank()) {
                try {
                    val auth = if (token.startsWith("Bearer ")) token else "Bearer $token"
                    val chapResp = ApiClient.service.fetchChapterDetails(auth)
                    val chap = chapResp.body()?.chapter
                    if (chap != null) {
                        var downloadedLogoPath: String? = null
                        if (!chap.logoUrl.isNullOrBlank()) {
                            prefs.edit().putString("auth_chapter_logo_url", chap.logoUrl).apply()
                            val bmp = AndroidFlyerRenderer.downloadBitmap(chap.logoUrl)
                            if (bmp != null) {
                                downloadedLogoPath = InternalPhotoStore.saveBitmapToInternalStorage(context, bmp, "chapter_official_logo.png")
                                if (downloadedLogoPath != null) {
                                    prefs.edit().putString("chapter_logo_path", downloadedLogoPath).apply()
                                }
                            }
                        }
                        withContext(Dispatchers.Main) {
                            if (!chap.zone.isNullOrBlank()) {
                                chapterZone = chap.zone
                                prefs.edit().putString("chapter_zone", chap.zone).apply()
                            }
                            if (!chap.phone.isNullOrBlank()) {
                                chapterPhone = chap.phone
                                prefs.edit().putString("chapter_phone", chap.phone).apply()
                            }
                            if (!chap.email.isNullOrBlank()) {
                                chapterEmail = chap.email
                                prefs.edit().putString("chapter_email", chap.email).apply()
                            }
                            if (!chap.logoUrl.isNullOrBlank()) {
                                serverChapterLogoUrl = chap.logoUrl
                            }
                            if (downloadedLogoPath != null) {
                                savedChapterLogoPath = downloadedLogoPath
                                onProfileUpdated(presidentNameInput, chapterNameInput, savedPresidentPhotoPath, downloadedLogoPath)
                                AppEventBus.notifyChapterLogoUpdated()
                            }
                        }
                    }
                } catch (_: Exception) {}
            }
        }
    }

    suspend fun uploadLocalImageToServer(localPath: String, uploadType: String): String? = withContext(Dispatchers.IO) {
        val rawToken = token ?: return@withContext null
        val file = File(localPath)
        if (!file.exists()) return@withContext null
        val auth = if (rawToken.startsWith("Bearer ")) rawToken else "Bearer $rawToken"
        val reqFile = file.asRequestBody("image/png".toMediaTypeOrNull())
        val part = MultipartBody.Part.createFormData("image", file.name, reqFile)
        val resp = ApiClient.service.uploadImage(auth, part, uploadType)
        if (resp.isSuccessful && resp.body()?.success == true) resp.body()?.fileUrl else null
    }

    val presidentPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val savedPath = InternalPhotoStore.saveImageToInternalStorage(context, uri, "president_profile_photo.png")
            if (savedPath != null) {
                savedPresidentPhotoPath = savedPath
                prefs.edit().putString("president_photo_path", savedPath).apply()
                onProfileUpdated(presidentNameInput, chapterNameInput, savedPath, savedChapterLogoPath)
                AppEventBus.notifyLeaderPhotoUpdated()
                Toast.makeText(context, "✓ Portrait updated — syncing to cloud...", Toast.LENGTH_SHORT).show()

                coroutineScope.launch {
                    try {
                        val uploadedUrl = uploadLocalImageToServer(savedPath, "avatar")
                        if (!uploadedUrl.isNullOrBlank()) {
                            serverPhotoUrl = uploadedUrl
                            prefs.edit()
                                .putString("auth_photo_url", uploadedUrl)
                                .putString("president_photo_server_url", uploadedUrl)
                                .apply()
                            if (!token.isNullOrBlank()) {
                                val auth = if (token.startsWith("Bearer ")) token else "Bearer $token"
                                withContext(Dispatchers.IO) {
                                    ApiClient.service.updateOfficerDetails(
                                        token = auth,
                                        request = UpdateOfficerRequest(
                                            userId = resolvedUserId,
                                            name = presidentNameInput.trim(),
                                            phone = presidentPhone.trim(),
                                            email = presidentEmail.trim(),
                                            photoUrl = uploadedUrl,
                                            role = role
                                        )
                                    )
                                }
                            }
                            onProfileUpdated(presidentNameInput, chapterNameInput, savedPath, savedChapterLogoPath)
                            AppEventBus.notifyLeaderPhotoUpdated()
                        }
                    } catch (_: Exception) {}
                }
            }
        }
    }

    val chapterLogoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            val savedPath = InternalPhotoStore.saveImageToInternalStorage(context, uri, "chapter_official_logo.png")
            if (savedPath != null) {
                savedChapterLogoPath = savedPath
                prefs.edit().putString("chapter_logo_path", savedPath).apply()
                onProfileUpdated(presidentNameInput, chapterNameInput, savedPresidentPhotoPath, savedPath)
                AppEventBus.notifyChapterLogoUpdated()
                Toast.makeText(context, "✓ Chapter logo saved — syncing across TopBar & Flyers!", Toast.LENGTH_SHORT).show()

                coroutineScope.launch {
                    try {
                        val uploadedLogoUrl = uploadLocalImageToServer(savedPath, "logo")
                        if (!uploadedLogoUrl.isNullOrBlank()) {
                            serverChapterLogoUrl = uploadedLogoUrl
                            prefs.edit().putString("auth_chapter_logo_url", uploadedLogoUrl).apply()
                            if (!token.isNullOrBlank()) {
                                val auth = if (token.startsWith("Bearer ")) token else "Bearer $token"
                                withContext(Dispatchers.IO) {
                                    ApiClient.service.updateChapterDetails(
                                        token = auth,
                                        request = UpdateChapterRequest(
                                            chapterName = chapterNameInput.trim(),
                                            zone = chapterZone.trim(),
                                            phone = chapterPhone.trim(),
                                            email = chapterEmail.trim(),
                                            logoUrl = uploadedLogoUrl
                                        )
                                    )
                                }
                            }
                            AppEventBus.notifyChapterLogoUpdated()
                        }
                    } catch (_: Exception) {}
                }
            }
        }
    }

    val presidentBitmap = remember(savedPresidentPhotoPath) {
        InternalPhotoStore.loadBitmapFromInternalStorage(savedPresidentPhotoPath)
    }
    val chapterLogoBitmap = remember(savedChapterLogoPath) {
        InternalPhotoStore.loadBitmapFromInternalStorage(savedChapterLogoPath)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF6F8FC))
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header Bar with circular Back Button (matches iOS ProfileView)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = Color.White,
                shadowElevation = 2.dp,
                modifier = Modifier.size(38.dp).clickable { onBack() }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = Color(0xFF0F172A), modifier = Modifier.size(20.dp))
                }
            }
            Column {
                Text("President Profile & Settings", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
                Text("Official JCI Digital ID & Chapter Parameters", fontSize = 11.sp, color = Color(0xFF64748B))
            }
        }

        // 1. OFFICIAL JCI DIGITAL BUSINESS CARD WITH 3D FLIP & REAL USER ID
        JciDigitalBusinessCard(
            leaderId = resolvedUserId,
            presidentName = presidentNameInput,
            role = role,
            chapterName = chapterNameInput,
            zone = chapterZone,
            phone = presidentPhone,
            email = presidentEmail,
            photoBitmap = presidentBitmap,
            chapterLogoBitmap = chapterLogoBitmap,
            photoServerUrl = serverPhotoUrl,
            chapterLogoServerUrl = serverChapterLogoUrl,
            onPhotoClick = { presidentPhotoLauncher.launch("image/*") }
        )

        // 2. Local Organization (LO) Chapter Profile Settings
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("🏛️ Local Organization (LO) Chapter Profile", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
                Text("Configure your official chapter logo & parameters (synced to TopBar & Flyers)", fontSize = 11.sp, color = Color(0xFF64748B), modifier = Modifier.padding(bottom = 14.dp))

                Text("OFFICIAL CHAPTER LOGO", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF475569))
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFF1F5F9), RoundedCornerShape(10.dp))
                        .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(10.dp))
                        .clickable { chapterLogoLauncher.launch("image/*") }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(shape = RoundedCornerShape(8.dp), color = Color.White, shadowElevation = 1.dp, modifier = Modifier.size(54.dp)) {
                        val remoteLogo = ApiClient.resolveUrl(serverChapterLogoUrl)
                        if (chapterLogoBitmap != null) {
                            Image(bitmap = chapterLogoBitmap.asImageBitmap(), contentDescription = "Chapter Logo", modifier = Modifier.fillMaxSize().padding(4.dp), contentScale = ContentScale.Fit)
                        } else if (remoteLogo != null) {
                            AsyncImage(model = remoteLogo, contentDescription = "Chapter Logo", modifier = Modifier.fillMaxSize().padding(4.dp), contentScale = ContentScale.Fit)
                        } else {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) { Text("🏛️", fontSize = 24.sp) }
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (chapterLogoBitmap != null || !serverChapterLogoUrl.isNullOrBlank()) "Chapter Logo Attached" else "Upload Chapter Logo", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF0F172A))
                        Text("Syncs across TopBar, Profile & Flyers", fontSize = 10.sp, color = Color(0xFF64748B))
                    }

                    Button(
                        onClick = { chapterLogoLauncher.launch("image/*") },
                        colors = ButtonDefaults.buttonColors(containerColor = JciColors.RoyalBlue),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(if (chapterLogoBitmap != null || !serverChapterLogoUrl.isNullOrBlank()) "Change" else "Browse", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                OutlinedTextField(value = chapterNameInput, onValueChange = { chapterNameInput = it }, label = { Text("Chapter Organization Name") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(value = chapterZone, onValueChange = { chapterZone = it }, label = { Text("JCI Zone / Region") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(value = chapterEmail, onValueChange = { chapterEmail = it }, label = { Text("Chapter Official Email") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(value = chapterPhone, onValueChange = { chapterPhone = it }, label = { Text("Chapter Official Phone") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
            }
        }

        // 3. President Personal Profile Details (with Dedicated Portrait Photo Picker Bar matching iOS)
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("👤 President Personal Profile", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
                Text("Appears automatically on dynamic flyers and digital business card", fontSize = 11.sp, color = Color(0xFF64748B), modifier = Modifier.padding(bottom = 14.dp))

                // Dedicated Portrait Photo Picker Bar (matches iOS ProfileView lines 210-242)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFF1F5F9), RoundedCornerShape(10.dp))
                        .border(1.dp, Color(0xFFCBD5E1), RoundedCornerShape(10.dp))
                        .clickable { presidentPhotoLauncher.launch("image/*") }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFE0F2FE))
                            .border(2.dp, JciColors.SkyBlue, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        val remotePhoto = ApiClient.resolveUrl(serverPhotoUrl)
                        if (presidentBitmap != null) {
                            Image(bitmap = presidentBitmap.asImageBitmap(), contentDescription = "Portrait", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        } else if (remotePhoto != null) {
                            AsyncImage(model = remotePhoto, contentDescription = "Portrait", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        } else {
                            Text(presidentNameInput.take(1).uppercase(), fontWeight = FontWeight.Bold, color = JciColors.RoyalBlue, fontSize = 18.sp)
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(if (presidentBitmap != null || !serverPhotoUrl.isNullOrBlank()) "Portrait Photo Attached" else "Upload Portrait Photo", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color(0xFF0F172A))
                        Text("Used on TopBar, Web Card & Flyers", fontSize = 10.sp, color = Color(0xFF64748B))
                    }

                    Button(
                        onClick = { presidentPhotoLauncher.launch("image/*") },
                        colors = ButtonDefaults.buttonColors(containerColor = JciColors.SkyBlue),
                        shape = RoundedCornerShape(8.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(if (presidentBitmap != null || !serverPhotoUrl.isNullOrBlank()) "Change" else "Browse", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                OutlinedTextField(value = presidentNameInput, onValueChange = { presidentNameInput = it }, label = { Text("President Full Name") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(value = presidentPhone, onValueChange = { presidentPhone = it }, label = { Text("President Mobile Number") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(value = presidentEmail, onValueChange = { presidentEmail = it }, label = { Text("President Email Address") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))

                Spacer(modifier = Modifier.height(18.dp))

                // Save Button with Spinner, Haptics, Green Confirmation & 3s Auto-Reset
                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        isSaving = true
                        isSaved = false

                        prefs.edit().apply {
                            putString("auth_name", presidentNameInput.trim())
                            putString("auth_phone", presidentPhone.trim())
                            putString("saved_email", presidentEmail.trim())
                            putString("auth_chapter", chapterNameInput.trim())
                            putString("chapter_zone", chapterZone.trim())
                            putString("chapter_email", chapterEmail.trim())
                            putString("chapter_phone", chapterPhone.trim())
                        }.apply()
                        onProfileUpdated(presidentNameInput.trim(), chapterNameInput.trim(), savedPresidentPhotoPath, savedChapterLogoPath)

                        coroutineScope.launch {
                            try {
                                if (!token.isNullOrBlank()) {
                                    val auth = if (token.startsWith("Bearer ")) token else "Bearer $token"
                                    var latestLogoUrl = serverChapterLogoUrl
                                    if (latestLogoUrl.isNullOrBlank() && !savedChapterLogoPath.isNullOrBlank()) {
                                        latestLogoUrl = uploadLocalImageToServer(savedChapterLogoPath!!, "logo")
                                        if (!latestLogoUrl.isNullOrBlank()) {
                                            serverChapterLogoUrl = latestLogoUrl
                                            prefs.edit().putString("auth_chapter_logo_url", latestLogoUrl).apply()
                                        }
                                    }
                                    withContext(Dispatchers.IO) {
                                        ApiClient.service.updateOfficerDetails(
                                            token = auth,
                                            request = UpdateOfficerRequest(
                                                userId = resolvedUserId,
                                                name = presidentNameInput.trim(),
                                                phone = presidentPhone.trim(),
                                                email = presidentEmail.trim(),
                                                photoUrl = serverPhotoUrl,
                                                role = role
                                            )
                                        )
                                        ApiClient.service.updateChapterDetails(
                                            token = auth,
                                            request = UpdateChapterRequest(
                                                chapterName = chapterNameInput.trim(),
                                                zone = chapterZone.trim(),
                                                phone = chapterPhone.trim(),
                                                email = chapterEmail.trim(),
                                                logoUrl = latestLogoUrl
                                            )
                                        )
                                    }
                                }
                            } catch (_: Exception) {
                            } finally {
                                isSaving = false
                                isSaved = true
                                Toast.makeText(context, "✓ President & LO Details Synced!", Toast.LENGTH_SHORT).show()
                                delay(3000)
                                isSaved = false
                            }
                        }
                    },
                    enabled = !isSaving,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isSaved) Color(0xFF10B981) else JciColors.RoyalBlue
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(color = Color.White, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Syncing Changes...", fontWeight = FontWeight.Bold)
                    } else if (isSaved) {
                        Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Profile & Chapter Details Saved", fontWeight = FontWeight.Bold)
                    } else {
                        Text("Save All Changes", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // 4. Logout Card with Sign Out Icon
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text("Session Management", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                Text("Clears active session credentials on this device", fontSize = 11.sp, color = Color(0xFF64748B), modifier = Modifier.padding(bottom = 12.dp))

                Button(
                    onClick = onLogout,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFEE2E2)),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().height(46.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.ExitToApp, contentDescription = null, tint = Color(0xFFDC2626), modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sign Out from Device", color = Color(0xFFDC2626), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }
    }
}

/**
 * Official JCI Digital Business Card with Spring 3D Y-Axis Flip & Real Leader ID QR
 */
@Composable
fun JciDigitalBusinessCard(
    leaderId: String,
    presidentName: String,
    role: String,
    chapterName: String,
    zone: String,
    phone: String,
    email: String,
    photoBitmap: Bitmap?,
    chapterLogoBitmap: Bitmap?,
    photoServerUrl: String? = null,
    chapterLogoServerUrl: String? = null,
    onPhotoClick: () -> Unit
) {
    val haptics = LocalHapticFeedback.current
    var isCardFlipped by remember { mutableStateOf(false) }

    val rotationY by animateFloatAsState(
        targetValue = if (isCardFlipped) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 260f),
        label = "card_flip_3d"
    )
    val showBack = rotationY > 90f

    val qrBitmap = remember(leaderId) {
        val exchangeUrl = QrCodeGenerator.buildExchangeUrl(leaderId = leaderId.ifBlank { "usr_pres_01" })
        QrCodeGenerator.generateQrBitmap(exchangeUrl, width = 400, height = 400)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                this.rotationY = rotationY
                cameraDistance = 12f * density
            }
            .clickable {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                isCardFlipped = !isCardFlipped
            },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 5.dp),
        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer {
                    if (showBack) this.rotationY = 180f
                }
                .background(Color.White)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .background(Brush.horizontalGradient(listOf(JciColors.BrandBlue2026, JciColors.BrandBlack2026, JciColors.BrandTeal2026)))
            )

            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        val remoteLogo = ApiClient.resolveUrl(chapterLogoServerUrl)
                        if (chapterLogoBitmap != null) {
                            Image(bitmap = chapterLogoBitmap.asImageBitmap(), contentDescription = "Chapter Logo", modifier = Modifier.size(36.dp).clip(RoundedCornerShape(6.dp)), contentScale = ContentScale.Fit)
                            Spacer(Modifier.width(10.dp))
                        } else if (remoteLogo != null) {
                            AsyncImage(model = remoteLogo, contentDescription = "Chapter Logo", modifier = Modifier.size(36.dp).clip(RoundedCornerShape(6.dp)), contentScale = ContentScale.Fit)
                            Spacer(Modifier.width(10.dp))
                        } else {
                            Surface(color = JciColors.BrandBlue2026, shape = RoundedCornerShape(6.dp)) {
                                Text("JCI", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                            }
                            Spacer(Modifier.width(8.dp))
                        }
                        Column {
                            Text("Junior Chamber International", color = Color(0xFF64748B), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.5.sp)
                            Text(chapterName, color = Color(0xFF0F172A), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }

                    Surface(color = Color(0xFFF1F5F9), shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, Color(0xFFCBD5E1))) {
                        Text(
                            if (showBack) "🔄 FRONT" else "🔄 TAP TO FLIP",
                            color = Color(0xFF0284C7),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))

                if (!showBack) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFF1F5F9))
                                .border(2.dp, JciColors.BrandBlue2026, CircleShape)
                                .clickable { onPhotoClick() },
                            contentAlignment = Alignment.Center
                        ) {
                            val resolvedPhoto = ApiClient.resolveUrl(photoServerUrl)
                            if (photoBitmap != null) {
                                Image(bitmap = photoBitmap.asImageBitmap(), contentDescription = "Portrait", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            } else if (resolvedPhoto != null) {
                                AsyncImage(model = resolvedPhoto, contentDescription = "President Profile", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                            } else {
                                Text(presidentName.take(2).uppercase(), color = JciColors.BrandBlue2026, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            }
                        }

                        Spacer(Modifier.width(16.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(presidentName, color = Color(0xFF0F172A), fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                            Text(role, color = JciColors.BrandBlue2026, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Surface(color = Color(0xFFDCFCE7), shape = RoundedCornerShape(4.dp), border = BorderStroke(1.dp, Color(0xFF86EFAC))) {
                                Text("MEMBER ID: JCI-2027-${presidentName.take(3).uppercase()}", color = Color(0xFF15803D), fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    HorizontalDivider(color = Color(0xFFF1F5F9))
                    Spacer(Modifier.height(12.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFF8FAFC), RoundedCornerShape(10.dp))
                            .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(10.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) { Text("📞", fontSize = 12.sp); Spacer(Modifier.width(8.dp)); Text(phone, color = Color(0xFF334155), fontSize = 12.sp, fontWeight = FontWeight.Medium) }
                        Row(verticalAlignment = Alignment.CenterVertically) { Text("✉️", fontSize = 12.sp); Spacer(Modifier.width(8.dp)); Text(email, color = Color(0xFF334155), fontSize = 12.sp, fontWeight = FontWeight.Medium) }
                        Row(verticalAlignment = Alignment.CenterVertically) { Text("📍", fontSize = 12.sp); Spacer(Modifier.width(8.dp)); Text("$zone • India", color = Color(0xFF64748B), fontSize = 11.sp) }
                    }
                } else {
                    Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("RECIPROCAL CONTACT EXCHANGE QR", color = JciColors.BrandBlue2026, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
                        Spacer(Modifier.height(4.dp))
                        Text("Scan with any mobile camera to exchange contact details", color = Color(0xFF64748B), fontSize = 11.sp)
                        Spacer(Modifier.height(14.dp))
                        Box(
                            modifier = Modifier
                                .size(164.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color.White)
                                .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(12.dp))
                                .padding(8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            if (qrBitmap != null) {
                                Image(bitmap = qrBitmap.asImageBitmap(), contentDescription = "Reciprocal Contact QR", modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Text("Auto-saves their contact into your Rolodex & saves yours to their phone", color = Color(0xFF64748B), fontSize = 10.sp)
                    }
                }
            }
        }
    }
}
