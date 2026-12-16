package com.jci2027.lead360.president

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.jci2027.lead360.engine.AndroidFlyerRenderer
import com.jci2027.lead360.model.TemplateModel
import com.jci2027.lead360.network.ApiClient
import com.jci2027.lead360.service.AppEventBus
import com.jci2027.lead360.share.AndroidShareManager
import com.jci2027.lead360.theme.JciColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * President Flyer Studio — 100% iOS Parity (PresidentFlyerStudioView.swift)
 * - Defaults to Catalogue Grid (0) & Live Studio (1)
 * - Dynamic category chips from live backend templates + Retry on error
 * - True 1:1 Square (1080x1080) & 4:5 Story (1080x1350) background-thread compositing
 * - Auto-downloads remote LO Chapter Logo & President Portrait when local files are absent
 * - Full 6-field Smart Event Details form + 5 venue presets + Auto-Compositing badge
 * - 3 Export Actions: Save to Photos, WhatsApp, and System Share Sheet
 */
@Composable
fun PresidentFlyerStudioScreen(
    token: String,
    presidentName: String,
    chapterName: String,
    userId: String = "",
    serverPhotoUrl: String? = null,
    chapterLogoBitmap: Bitmap? = null,
    presidentPhotoBitmap: Bitmap? = null,
    baseUrl: String = ApiClient.BASE_URL
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val flyerRenderer = remember { AndroidFlyerRenderer(context) }
    val logoVersion by AppEventBus.chapterLogoVersion.collectAsState()
    val photoVersion by AppEventBus.leaderPhotoVersion.collectAsState()

    var templates by remember { mutableStateOf<List<TemplateModel>>(emptyList()) }
    var selectedTemplate by remember { mutableStateOf<TemplateModel?>(null) }
    var isLoadingTemplates by remember { mutableStateOf(true) }
    var fetchErrorMessage by remember { mutableStateOf<String?>(null) }

    // 0: Catalogue Grid (default matching iOS), 1: Live Studio
    var studioMode by remember { mutableStateOf(0) }
    var selectedCategory by remember { mutableStateOf("All") }

    // Aspect Ratio: "1:1" vs "4:5"
    var selectedAspectRatio by remember { mutableStateOf("1:1") }

    // Resolved bitmaps (supports local + remote fallback)
    var resolvedChapterLogo by remember(chapterLogoBitmap) { mutableStateOf(chapterLogoBitmap) }
    var resolvedPresidentPhoto by remember(presidentPhotoBitmap) { mutableStateOf(presidentPhotoBitmap) }

    // Structured Event Form Fields (matches iOS 6 fields + all alias keys)
    var eventTitle by remember { mutableStateOf("1st LOM General Body Meeting 2027") }
    val now = remember { Date() }
    var selectedDateString by remember {
        mutableStateOf(SimpleDateFormat("EEEE, d MMM yyyy", Locale.US).format(now))
    }
    var selectedTimeString by remember { mutableStateOf("6:30 PM") }
    var venueText by remember { mutableStateOf("Chapter Secretariat Hall") }
    var chiefGuestText by remember { mutableStateOf("Chief Guest Name & Designation") }
    var editablePresidentName by remember(presidentName) { mutableStateOf(presidentName) }
    var editableChapterName by remember(chapterName) { mutableStateOf(chapterName) }

    val venuePresets = remember {
        listOf(
            "Chapter Secretariat Hall",
            "Hotel Fortune Select Grand Ridge",
            "Convention Ballroom",
            "Chamber Auditorium",
            "Virtual / Zoom Meeting"
        )
    }

    var cachedBaseBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var compositeBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isRendering by remember { mutableStateOf(false) }
    val catalogueComposites = remember { mutableStateMapOf<String, Bitmap>() }

    // Zoom modal & Save confirmation alert
    var showFullScreenZoom by remember { mutableStateOf(false) }
    var saveAlertMessage by remember { mutableStateOf<String?>(null) }

    fun buildFieldMap(): Map<String, String> {
        val dateTimeCombined = "$selectedDateString • $selectedTimeString"
        return mapOf(
            "event_title" to eventTitle,
            "title" to eventTitle,
            "event_date_time" to dateTimeCombined,
            "date_time" to dateTimeCombined,
            "date" to selectedDateString,
            "time" to selectedTimeString,
            "venue" to venueText,
            "location" to venueText,
            "chief_guest" to chiefGuestText,
            "speaker" to chiefGuestText,
            "president_name" to editablePresidentName,
            "chapter_name" to editableChapterName
        )
    }

    fun triggerLiveComposite(
        tpl: TemplateModel? = selectedTemplate,
        baseBmp: Bitmap? = cachedBaseBitmap,
        aspect: String = selectedAspectRatio
    ) {
        if (tpl == null || baseBmp == null) return
        val fieldsSnapshot = buildFieldMap()
        val logoSnap = resolvedChapterLogo
        val photoSnap = resolvedPresidentPhoto
        scope.launch {
            isRendering = true
            val rendered = withContext(Dispatchers.Default) {
                flyerRenderer.compositeDynamicFlyer(
                    template = tpl,
                    baseBitmap = baseBmp,
                    chapterLogoBitmap = logoSnap,
                    presidentPhotoBitmap = photoSnap,
                    fieldValues = fieldsSnapshot,
                    targetAspectRatio = aspect
                )
            }
            compositeBitmap = rendered
            catalogueComposites[tpl.id] = rendered
            isRendering = false
        }
    }

    // Resolve remote Chapter Logo & President Photo fallbacks if local files are missing
    LaunchedEffect(logoVersion, photoVersion, chapterLogoBitmap, presidentPhotoBitmap, serverPhotoUrl) {
        val prefs = context.getSharedPreferences("lead360_auth_prefs", Context.MODE_PRIVATE)
        withContext(Dispatchers.IO) {
            // Chapter Logo resolution
            val localLogoPath = prefs.getString("chapter_logo_path", null)
            val diskLogo = localLogoPath?.let { File(it) }?.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath) }
            val remoteLogoUrl = prefs.getString("auth_chapter_logo_url", null)
            val finalLogo = chapterLogoBitmap ?: diskLogo ?: AndroidFlyerRenderer.downloadBitmap(remoteLogoUrl)
            if (finalLogo != null) resolvedChapterLogo = finalLogo

            // President Photo resolution
            val localPhotoPath = prefs.getString("president_photo_path", null)
            val diskPhoto = localPhotoPath?.let { File(it) }?.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath) }
            val remotePhoto = serverPhotoUrl
                ?: prefs.getString("auth_photo_url", null)
                ?: prefs.getString("president_photo_server_url", null)
            val finalPhoto = presidentPhotoBitmap ?: diskPhoto ?: AndroidFlyerRenderer.downloadBitmap(remotePhoto)
            if (finalPhoto != null) resolvedPresidentPhoto = finalPhoto
        }
        if (selectedTemplate != null && cachedBaseBitmap != null) {
            triggerLiveComposite()
        }
    }

    fun fetchLiveTemplates() {
        scope.launch {
            isLoadingTemplates = true
            fetchErrorMessage = null
            try {
                val auth = if (token.startsWith("Bearer ")) token else "Bearer $token"
                val resp = withContext(Dispatchers.IO) { ApiClient.service.getTemplates(auth) }
                if (resp.isSuccessful && resp.body()?.success == true) {
                    val list = resp.body()?.templates ?: emptyList()
                    templates = list
                    if (list.isNotEmpty() && selectedTemplate == null) {
                        selectedTemplate = list.first()
                    }
                    if (list.isEmpty()) {
                        fetchErrorMessage = "No templates found on server"
                    }
                } else {
                    fetchErrorMessage = "Server response: ${resp.code()}"
                }
            } catch (e: Exception) {
                fetchErrorMessage = "Connection error: ${e.localizedMessage ?: "Failed to reach server"}"
            } finally {
                isLoadingTemplates = false
            }
        }
    }

    LaunchedEffect(token) {
        fetchLiveTemplates()
    }

    // Download template base image whenever selectedTemplate changes
    LaunchedEffect(selectedTemplate) {
        val tpl = selectedTemplate ?: return@LaunchedEffect
        isRendering = true
        val bmp = AndroidFlyerRenderer.downloadBitmap(tpl.baseImageUrl)
        cachedBaseBitmap = bmp
        if (bmp != null) {
            triggerLiveComposite(tpl, bmp, selectedAspectRatio)
        } else {
            isRendering = false
        }
    }

    // Dynamic categories from live backend templates (matches iOS)
    val categories = remember(templates) {
        listOf("All") + templates.mapNotNull { it.category?.takeIf { c -> c.isNotBlank() } }.distinct().sorted()
    }

    val filteredTemplates = remember(templates, selectedCategory) {
        if (selectedCategory == "All") templates
        else templates.filter { it.category.equals(selectedCategory, ignoreCase = true) }
    }

    val cal = remember { Calendar.getInstance() }
    val datePickerDialog = DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            val pickedCal = Calendar.getInstance().apply { set(year, month, dayOfMonth) }
            selectedDateString = SimpleDateFormat("EEEE, d MMM yyyy", Locale.US).format(pickedCal.time)
            triggerLiveComposite()
        },
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH),
        cal.get(Calendar.DAY_OF_MONTH)
    )

    val timePickerDialog = TimePickerDialog(
        context,
        { _, hourOfDay, minute ->
            val amPm = if (hourOfDay < 12) "AM" else "PM"
            val displayHour = if (hourOfDay % 12 == 0) 12 else hourOfDay % 12
            selectedTimeString = String.format(Locale.US, "%d:%02d %s", displayHour, minute, amPm)
            triggerLiveComposite()
        },
        18, 30, false
    )

    if (isLoadingTemplates) {
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFFF6F8FC)), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                CircularProgressIndicator(color = JciColors.RoyalBlue)
                Text("Loading official 2027 templates...", color = Color(0xFF64748B), fontSize = 13.sp)
            }
        }
        return
    }

    if (fetchErrorMessage != null && templates.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().background(Color(0xFFF6F8FC)).padding(24.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text("📭", fontSize = 42.sp)
                Text(fetchErrorMessage ?: "No templates found on server", color = Color(0xFF334155), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Button(
                    onClick = { fetchLiveTemplates() },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = JciColors.RoyalBlue)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Retry Connection", fontWeight = FontWeight.Bold)
                }
            }
        }
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF6F8FC))
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Mode Switcher matching iOS: 0 = Catalogue (Royal Blue), 1 = Live Studio (Sky Blue)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = Color.White,
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, Color(0xFFE2E8F0))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(5.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (studioMode == 0) JciColors.RoyalBlue else Color.Transparent,
                    modifier = Modifier.weight(1f).clickable { studioMode = 0 }
                ) {
                    Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                        Text(
                            "🗂️ Catalogue (${templates.size})",
                            color = if (studioMode == 0) Color.White else Color(0xFF475569),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (studioMode == 1) JciColors.SkyBlue else Color.Transparent,
                    modifier = Modifier.weight(1f).clickable { studioMode = 1 }
                ) {
                    Box(modifier = Modifier.padding(vertical = 10.dp), contentAlignment = Alignment.Center) {
                        Text(
                            "⚡ Live Studio",
                            color = if (studioMode == 1) Color.White else Color(0xFF475569),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        if (studioMode == 0) {
            // CATALOGUE GRID VIEW
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(categories) { cat ->
                        val isSel = selectedCategory == cat
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (isSel) JciColors.RoyalBlue else Color.White,
                            border = BorderStroke(1.dp, if (isSel) JciColors.RoyalBlue else Color(0xFFE2E8F0)),
                            modifier = Modifier.clickable { selectedCategory = cat }
                        ) {
                            Text(
                                text = cat,
                                fontSize = 12.sp,
                                fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                color = if (isSel) Color.White else Color(0xFF475569),
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }

                filteredTemplates.chunked(2).forEach { rowTemplates ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowTemplates.forEach { tpl ->
                            val imageUrl = ApiClient.resolveUrl(tpl.baseImageUrl) ?: tpl.baseImageUrl
                            val isActive = tpl.id == selectedTemplate?.id
                            val customBmp = catalogueComposites[tpl.id]
                            val dimText = "${tpl.dimensions?.width ?: 1080}×${tpl.dimensions?.height ?: 1080}"

                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        selectedTemplate = tpl
                                        studioMode = 1
                                    },
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                border = BorderStroke(
                                    width = if (isActive) 2.dp else 1.dp,
                                    color = if (isActive) JciColors.SkyBlue else Color(0xFFE2E8F0)
                                ),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                            ) {
                                Column {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1f)
                                            .background(Color(0xFF0F172A))
                                    ) {
                                        if (customBmp != null) {
                                            Image(
                                                bitmap = customBmp.asImageBitmap(),
                                                contentDescription = tpl.title,
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Crop
                                            )
                                        } else {
                                            AsyncImage(
                                                model = imageUrl,
                                                contentDescription = tpl.title,
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Crop
                                            )
                                        }
                                        Surface(
                                            color = Color.Black.copy(alpha = 0.65f),
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                                        ) {
                                            Text(
                                                dimText,
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (!tpl.category.isNullOrBlank()) {
                                            Surface(color = Color(0xFFE0F2FE), shape = RoundedCornerShape(4.dp)) {
                                                Text(
                                                    tpl.category,
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color(0xFF0284C7),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            tpl.title,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF0F172A),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Surface(
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (isActive) JciColors.ShieldTeal else JciColors.SkyBlue
                                        ) {
                                            Box(modifier = Modifier.padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                                                Text(
                                                    if (isActive) "Active" else "Personalize",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (rowTemplates.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        } else {
            // LIVE STUDIO & COMPOSITOR VIEW
            val activeTpl = selectedTemplate ?: templates.firstOrNull()

            // Aspect Ratio Toggle (1:1 Square vs 4:5 Story) — wired to actual renderer!
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        activeTpl?.title ?: "Live Studio",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF0F172A),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        if (selectedAspectRatio == "4:5") "1080 × 1350 px (4:5 Story)" else "1080 × 1080 px (1:1 Square)",
                        fontSize = 11.sp,
                        color = Color(0xFF64748B)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("1:1" to "1:1 Square", "4:5" to "4:5 Story").forEach { (ratio, label) ->
                        val isSel = selectedAspectRatio == ratio
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isSel) JciColors.RoyalBlue else Color.White,
                            border = BorderStroke(1.dp, if (isSel) JciColors.RoyalBlue else Color(0xFFCBD5E1)),
                            modifier = Modifier.clickable {
                                if (selectedAspectRatio != ratio) {
                                    selectedAspectRatio = ratio
                                    triggerLiveComposite(aspect = ratio)
                                }
                            }
                        ) {
                            Text(
                                label,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSel) Color.White else Color(0xFF475569),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Live Flyer Canvas Preview
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(if (selectedAspectRatio == "4:5") 0.8f else 1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color(0xFF0F172A))
                    .clickable(enabled = compositeBitmap != null) { showFullScreenZoom = true },
                contentAlignment = Alignment.Center
            ) {
                if (compositeBitmap != null) {
                    Image(
                        bitmap = compositeBitmap!!.asImageBitmap(),
                        contentDescription = "Live Composited Flyer",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Fit
                    )
                    Surface(
                        color = Color.Black.copy(alpha = 0.55f),
                        shape = CircleShape,
                        modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp)
                    ) {
                        Icon(Icons.Default.ZoomIn, contentDescription = "Zoom", tint = Color.White, modifier = Modifier.padding(8.dp).size(18.dp))
                    }
                }
                if (isRendering) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            CircularProgressIndicator(color = Color.White)
                            Text("Compositing 300 DPI Flyer...", fontSize = 12.sp, color = Color.White)
                        }
                    }
                }
            }

            // 3 Export Action Buttons matching iOS: Save to Photos, WhatsApp, Share
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        compositeBitmap?.let { bmp ->
                            val ok = AndroidShareManager.saveBitmapToGallery(
                                context = context,
                                bitmap = bmp,
                                filename = "Lead360_Flyer_${System.currentTimeMillis()}.png",
                                showToast = false
                            )
                            if (ok) {
                                saveAlertMessage = "High-resolution 300 DPI flyer (${selectedAspectRatio}) saved to Pictures/Lead360."
                            }
                        }
                    },
                    enabled = compositeBitmap != null,
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, Color(0xFFCBD5E1)),
                    contentPadding = PaddingValues(horizontal = 6.dp)
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFF0F172A))
                    Spacer(Modifier.width(4.dp))
                    Text("Save", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                }

                Button(
                    onClick = {
                        compositeBitmap?.let { bmp ->
                            val file = flyerRenderer.saveBitmapToCache(bmp, "Lead360_Official_Flyer.png")
                            val caption = "📢 $eventTitle\n📅 $selectedDateString • $selectedTimeString\n📍 $venueText\n— $editableChapterName"
                            AndroidShareManager.shareToWhatsApp(context, file, caption, "image/png")
                        }
                    },
                    enabled = compositeBitmap != null,
                    modifier = Modifier.weight(1.15f).height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                    contentPadding = PaddingValues(horizontal = 6.dp)
                ) {
                    Text("💬 WhatsApp", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        compositeBitmap?.let { bmp ->
                            val file = flyerRenderer.saveBitmapToCache(bmp, "Lead360_Official_Flyer.png")
                            val caption = "📢 $eventTitle • $selectedDateString at $venueText — $editableChapterName"
                            AndroidShareManager.shareFile(context, file, caption, "image/png", "Share Chapter Event Flyer")
                        }
                    },
                    enabled = compositeBitmap != null,
                    modifier = Modifier.weight(1f).height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = JciColors.RoyalBlue),
                    contentPadding = PaddingValues(horizontal = 6.dp)
                ) {
                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }

            // More in Category Horizontal Carousel
            val sameCategoryTemplates = remember(templates, activeTpl) {
                val cat = activeTpl?.category
                if (cat.isNullOrBlank()) templates
                else templates.filter { it.category.equals(cat, ignoreCase = true) }.ifEmpty { templates }
            }
            if (sameCategoryTemplates.size > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "More in ${activeTpl?.category ?: "Catalogue"}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF0F172A)
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(sameCategoryTemplates) { tpl ->
                            val isSel = tpl.id == activeTpl?.id
                            Box(
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(
                                        width = if (isSel) 2.5.dp else 1.dp,
                                        color = if (isSel) JciColors.RoyalBlue else Color(0xFFE2E8F0),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    .clickable { selectedTemplate = tpl }
                            ) {
                                AsyncImage(
                                    model = ApiClient.resolveUrl(tpl.baseImageUrl) ?: tpl.baseImageUrl,
                                    contentDescription = tpl.title,
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            }
                        }
                    }
                }
            }

            // Smart Event Details Form Card (6 structured fields + 5 highlighted venue presets)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Smart Event Details", fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
                        Surface(color = Color(0xFFF0F9FF), shape = RoundedCornerShape(20.dp)) {
                            Text(
                                "Auto-Compositing",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0284C7),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    OutlinedTextField(
                        value = eventTitle,
                        onValueChange = {
                            eventTitle = it
                            triggerLiveComposite()
                        },
                        label = { Text("Event Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { datePickerDialog.show() },
                            modifier = Modifier.weight(1.3f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("📅 $selectedDateString", fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = { timePickerDialog.show() },
                            modifier = Modifier.weight(0.9f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("🕒 $selectedTimeString", fontSize = 11.sp, maxLines = 1)
                        }
                    }

                    OutlinedTextField(
                        value = venueText,
                        onValueChange = {
                            venueText = it
                            triggerLiveComposite()
                        },
                        label = { Text("Venue / Meeting Hall") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(venuePresets) { preset ->
                            val isActivePreset = venueText.equals(preset, ignoreCase = true)
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isActivePreset) JciColors.RoyalBlue else Color(0xFFF1F5F9),
                                modifier = Modifier.clickable {
                                    venueText = preset
                                    triggerLiveComposite()
                                }
                            ) {
                                Text(
                                    preset,
                                    fontSize = 11.sp,
                                    fontWeight = if (isActivePreset) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isActivePreset) Color.White else Color(0xFF334155),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = chiefGuestText,
                        onValueChange = {
                            chiefGuestText = it
                            triggerLiveComposite()
                        },
                        label = { Text("Chief Guest / Keynote Speaker") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )

                    OutlinedTextField(
                        value = editablePresidentName,
                        onValueChange = {
                            editablePresidentName = it
                            triggerLiveComposite()
                        },
                        label = { Text("President Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )

                    OutlinedTextField(
                        value = editableChapterName,
                        onValueChange = {
                            editableChapterName = it
                            triggerLiveComposite()
                        },
                        label = { Text("Chapter Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            }
        }
    }

    // Pinch-to-Zoom Fullscreen Preview Modal
    if (showFullScreenZoom && compositeBitmap != null) {
        Dialog(
            onDismissRequest = { showFullScreenZoom = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            var scale by remember { mutableStateOf(1f) }
            var offset by remember { mutableStateOf(Offset.Zero) }
            val state = rememberTransformableState { zoomChange, panChange, _ ->
                scale = (scale * zoomChange).coerceIn(1f, 4f)
                offset += panChange
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.95f)),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    bitmap = compositeBitmap!!.asImageBitmap(),
                    contentDescription = "Zoomed Flyer",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y
                        )
                        .transformable(state = state),
                    contentScale = ContentScale.Fit
                )
                IconButton(
                    onClick = { showFullScreenZoom = false },
                    modifier = Modifier.align(Alignment.TopEnd).padding(20.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(28.dp))
                }
            }
        }
    }

    if (saveAlertMessage != null) {
        AlertDialog(
            onDismissRequest = { saveAlertMessage = null },
            title = { Text("Saved to Photos", fontWeight = FontWeight.Bold) },
            text = { Text(saveAlertMessage ?: "") },
            confirmButton = {
                TextButton(onClick = { saveAlertMessage = null }) {
                    Text("OK", fontWeight = FontWeight.Bold, color = JciColors.RoyalBlue)
                }
            }
        )
    }
}
