package com.jci2027.lead360

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.google.firebase.messaging.FirebaseMessaging
import com.jci2027.lead360.auth.LoginScreen
import com.jci2027.lead360.engine.AndroidFlyerRenderer
import com.jci2027.lead360.navigation.Screen
import com.jci2027.lead360.network.ApiClient
import com.jci2027.lead360.network.MemberDto
import com.jci2027.lead360.president.PresidentFlyerStudioScreen
import com.jci2027.lead360.screens.*
import com.jci2027.lead360.service.AppEventBus
import com.jci2027.lead360.service.LocationTrackingService
import com.jci2027.lead360.service.PushNotificationManager
import com.jci2027.lead360.theme.JciColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    // Reactive deep-link trigger so tapping notifications while app is open navigates immediately
    private val deepLinkContactId = MutableStateFlow<String?>(null)
    private val deepLinkOpenScreen = MutableStateFlow<String?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val cId = intent?.getStringExtra("target_contact_id")
        val openScr = intent?.getStringExtra("open_screen")
        if (!cId.isNullOrBlank()) deepLinkContactId.value = cId
        if (!openScr.isNullOrBlank()) deepLinkOpenScreen.value = openScr
    }

    private fun clearSessionOnly(prefs: android.content.SharedPreferences) {
        // Selective sign-out matching iOS: preserves remembered credentials & chapter settings
        prefs.edit()
            .remove("auth_token")
            .remove("auth_role")
            .remove("auth_name")
            .remove("auth_chapter")
            .remove("auth_user_id")
            .remove("auth_photo_url")
            .remove("president_photo_server_url")
            .apply()
        PushNotificationManager.stopNotificationSync()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        LocationTrackingService.init(this)
        handleIncomingIntent(intent)

        setContent {
            MaterialTheme {
                val context = LocalContext.current
                val prefs = remember { context.getSharedPreferences("lead360_auth_prefs", Context.MODE_PRIVATE) }

                var token by remember { mutableStateOf<String?>(prefs.getString("auth_token", null)) }
                var userRole by remember { mutableStateOf(prefs.getString("auth_role", "PRESIDENT") ?: "PRESIDENT") }
                var userName by remember { mutableStateOf(prefs.getString("auth_name", "JC Doraswamy Raju") ?: "JC Doraswamy Raju") }
                var userChapter by remember { mutableStateOf(prefs.getString("auth_chapter", "JCI Tirupati Innovations") ?: "JCI Tirupati Innovations") }
                var currentUserId by remember { mutableStateOf(prefs.getString("auth_user_id", "usr_pres_01") ?: "usr_pres_01") }

                var userPhotoPath by remember { mutableStateOf(prefs.getString("president_photo_path", null)) }
                var serverPhotoUrl by remember {
                    mutableStateOf(prefs.getString("auth_photo_url", null) ?: prefs.getString("president_photo_server_url", null))
                }
                var chapterLogoPath by remember { mutableStateOf(prefs.getString("chapter_logo_path", null)) }
                var chapterLogoUrl by remember { mutableStateOf(prefs.getString("auth_chapter_logo_url", null)) }

                val logoVersion by AppEventBus.chapterLogoVersion.collectAsState()
                val unreadCount by PushNotificationManager.unreadCount.collectAsState()
                val totalExchangesCount by PushNotificationManager.totalExchangesCount.collectAsState()

                val userProfileBitmap = remember(userPhotoPath) {
                    InternalPhotoStore.loadBitmapFromInternalStorage(userPhotoPath)
                }
                val chapterLogoBitmap = remember(chapterLogoPath, logoVersion) {
                    InternalPhotoStore.loadBitmapFromInternalStorage(prefs.getString("chapter_logo_path", chapterLogoPath))
                }

                // Request notification permission & register FCM for ALL authenticated roles
                val notificationPermissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission(),
                    onResult = { }
                )

                LaunchedEffect(token) {
                    val activeToken = token ?: return@LaunchedEffect
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    }
                    runCatching { FirebaseMessaging.getInstance().subscribeToTopic("presidents") }
                    runCatching {
                        FirebaseMessaging.getInstance().token.addOnCompleteListener { task ->
                            if (task.isSuccessful) {
                                val fcmToken = task.result
                                prefs.edit().putString("fcm_device_token", fcmToken).apply()
                                PushNotificationManager.syncFcmTokenToBackend(activeToken, fcmToken)
                            }
                        }
                    }

                    // Start live 5-second notification & exchange polling
                    PushNotificationManager.startNotificationSync(context, activeToken)

                    // Sync live leader portrait & remote chapter logo on launch (matches iOS JCI2027App.swift)
                    withContext(Dispatchers.IO) {
                        try {
                            val leaderResp = ApiClient.service.getLeaderProfile(currentUserId.ifBlank { "usr_pres_01" })
                            val remotePhoto = leaderResp.body()?.leader?.photoUrl
                            if (!remotePhoto.isNullOrBlank()) {
                                prefs.edit()
                                    .putString("auth_photo_url", remotePhoto)
                                    .putString("president_photo_server_url", remotePhoto)
                                    .apply()
                                withContext(Dispatchers.Main) { serverPhotoUrl = remotePhoto }
                            }
                        } catch (_: Exception) {}

                        try {
                            val auth = if (activeToken.startsWith("Bearer ")) activeToken else "Bearer $activeToken"
                            val chapResp = ApiClient.service.fetchChapterDetails(auth)
                            val remoteLogo = chapResp.body()?.chapter?.logoUrl
                            if (!remoteLogo.isNullOrBlank()) {
                                prefs.edit().putString("auth_chapter_logo_url", remoteLogo).apply()
                                withContext(Dispatchers.Main) { chapterLogoUrl = remoteLogo }
                                if (chapterLogoBitmap == null) {
                                    val bmp = AndroidFlyerRenderer.downloadBitmap(remoteLogo)
                                    if (bmp != null) {
                                        val savedPath = InternalPhotoStore.saveBitmapToInternalStorage(context, bmp, "chapter_official_logo.png")
                                        if (savedPath != null) {
                                            prefs.edit().putString("chapter_logo_path", savedPath).apply()
                                            withContext(Dispatchers.Main) {
                                                chapterLogoPath = savedPath
                                                AppEventBus.notifyChapterLogoUpdated()
                                            }
                                        }
                                    }
                                }
                            }
                        } catch (_: Exception) {}
                    }
                }

                if (token == null) {
                    LoginScreen(
                        onLoginSuccess = { t, role, name, chapter, uId, pUrl ->
                            token = t
                            userRole = role
                            userName = name
                            userChapter = chapter
                            currentUserId = uId
                            userPhotoPath = prefs.getString("president_photo_path", null)
                            serverPhotoUrl = pUrl ?: prefs.getString("auth_photo_url", null)
                            chapterLogoPath = prefs.getString("chapter_logo_path", null)
                            chapterLogoUrl = prefs.getString("auth_chapter_logo_url", null)
                        }
                    )
                } else if (userRole.equals("SUPER_ADMIN", ignoreCase = true) || userRole.equals("ADMIN", ignoreCase = true)) {
                    com.jci2027.lead360.admin.AdminAppContainer(
                        token = token!!,
                        onSignOut = {
                            clearSessionOnly(prefs)
                            token = null
                        }
                    )
                } else if (userRole.equals("VENDOR", ignoreCase = true)) {
                    com.jci2027.lead360.vendor.VendorAppContainer(
                        onExitVendorMode = {
                            clearSessionOnly(prefs)
                            token = null
                        }
                    )
                } else {
                    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
                    val coroutineScope = rememberCoroutineScope()
                    var currentScreen by remember { mutableStateOf<Screen>(Screen.Dashboard) }
                    var showNotificationBottomSheet by remember { mutableStateOf(false) }
                    var showExchangeQrModal by remember { mutableStateOf(false) }
                    var startWithScanner by remember { mutableStateOf(false) }
                    var celebrationPreselectedMember by remember { mutableStateOf<MemberDto?>(null) }

                    val incomingContactId by deepLinkContactId.collectAsState()
                    val incomingOpenScreen by deepLinkOpenScreen.collectAsState()
                    var targetContactId by remember { mutableStateOf<String?>(null) }

                    LaunchedEffect(incomingContactId, incomingOpenScreen) {
                        if (incomingOpenScreen == "scan_card" || !incomingContactId.isNullOrBlank()) {
                            targetContactId = incomingContactId
                            startWithScanner = false
                            currentScreen = Screen.ScanCard
                            deepLinkContactId.value = null
                            deepLinkOpenScreen.value = null
                        }
                    }

                    val bottomNavItems = listOf(
                        Screen.Dashboard,
                        Screen.Projects,
                        Screen.Members,
                        Screen.Flyers,
                        Screen.Store
                    )

                    if (showNotificationBottomSheet) {
                        NotificationCenterBottomSheet(
                            token = token,
                            onDismiss = { showNotificationBottomSheet = false },
                            onNavigateToContact = { contactId ->
                                targetContactId = contactId
                                startWithScanner = false
                                currentScreen = Screen.ScanCard
                            }
                        )
                    }

                    if (showExchangeQrModal) {
                        ExchangeQrDialog(
                            userId = currentUserId,
                            userName = userName,
                            chapterName = userChapter,
                            totalExchangesCount = totalExchangesCount,
                            onDismiss = { showExchangeQrModal = false },
                            onOpenScanner = {
                                startWithScanner = true
                                currentScreen = Screen.ScanCard
                            }
                        )
                    }

                    ModalNavigationDrawer(
                        drawerState = drawerState,
                        drawerContent = {
                            ModalDrawerSheet(
                                drawerContainerColor = JciColors.DeepNavy,
                                drawerContentColor = Color.White,
                                modifier = Modifier.width(300.dp).fillMaxHeight()
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(bottom = 24.dp)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 20.dp, vertical = 16.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = Color.White,
                                            modifier = Modifier.padding(bottom = 12.dp)
                                        ) {
                                            val resolvedLogoUrl = ApiClient.resolveUrl(chapterLogoUrl)
                                            if (chapterLogoBitmap != null) {
                                                Image(
                                                    bitmap = chapterLogoBitmap.asImageBitmap(),
                                                    contentDescription = "Chapter Logo",
                                                    modifier = Modifier.fillMaxWidth().height(48.dp).padding(6.dp),
                                                    contentScale = ContentScale.Fit
                                                )
                                            } else if (resolvedLogoUrl != null) {
                                                AsyncImage(
                                                    model = resolvedLogoUrl,
                                                    contentDescription = "Chapter Logo",
                                                    modifier = Modifier.fillMaxWidth().height(48.dp).padding(6.dp),
                                                    contentScale = ContentScale.Fit
                                                )
                                            } else {
                                                Image(
                                                    painter = painterResource(id = R.drawable.lead360_logo),
                                                    contentDescription = "JCI LEAD360 Official Logo",
                                                    modifier = Modifier.fillMaxWidth().height(44.dp).padding(6.dp)
                                                )
                                            }
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            TopAvatarCircle(
                                                sizeDp = 42,
                                                userName = userName,
                                                localBitmap = userProfileBitmap,
                                                serverPhotoUrl = serverPhotoUrl
                                            )
                                            Column {
                                                Text(userName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                                Text(userChapter, color = Color(0xFFBAE6FD), fontSize = 11.sp, maxLines = 1)
                                            }
                                        }
                                    }

                                    HorizontalDivider(color = Color(0xFF1E293B))

                                    // All 14 Drawer Items matching iOS AppScreen.drawerItems (includes Celebrations after Flyers)
                                    val drawerItems = listOf(
                                        Screen.Dashboard,
                                        Screen.Projects,
                                        Screen.Members,
                                        Screen.Resources,
                                        Screen.ScanCard,
                                        Screen.Store,
                                        Screen.Flyers,
                                        Screen.Celebrations,
                                        Screen.WebsitePortal,
                                        Screen.Calendar,
                                        Screen.Lgb,
                                        Screen.Frames,
                                        Screen.Vendor,
                                        Screen.Profile
                                    )

                                    drawerItems.forEach { screen ->
                                        val isSelected = currentScreen == screen
                                        NavigationDrawerItem(
                                            label = {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                ) {
                                                    Text(screen.icon, fontSize = 16.sp)
                                                    Text(
                                                        screen.title,
                                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                        color = if (isSelected) Color(0xFFBAE6FD) else Color(0xFFCBD5E1)
                                                    )
                                                }
                                            },
                                            selected = isSelected,
                                            onClick = {
                                                if (screen == Screen.Celebrations) celebrationPreselectedMember = null
                                                currentScreen = screen
                                                coroutineScope.launch { drawerState.close() }
                                            },
                                            colors = NavigationDrawerItemDefaults.colors(
                                                selectedContainerColor = Color(0xFF0097D8).copy(alpha = 0.2f),
                                                unselectedContainerColor = Color.Transparent
                                            ),
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(16.dp))
                                    HorizontalDivider(color = Color(0xFF1E293B))

                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                clearSessionOnly(prefs)
                                                token = null
                                                coroutineScope.launch { drawerState.close() }
                                            }
                                            .padding(20.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Icon(
                                            painter = painterResource(id = R.drawable.ic_logout),
                                            contentDescription = "Sign Out",
                                            tint = Color(0xFFEF4444),
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text("Sign Out", color = Color(0xFFEF4444), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                    }
                                }
                            }
                        }
                    ) {
                        Scaffold(
                            topBar = {
                                TopAppBar(
                                    title = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.clickable { currentScreen = Screen.Dashboard }
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = Color.White,
                                                shadowElevation = 2.dp
                                            ) {
                                                val resolvedLogoUrl = ApiClient.resolveUrl(chapterLogoUrl)
                                                if (chapterLogoBitmap != null) {
                                                    Image(
                                                        bitmap = chapterLogoBitmap.asImageBitmap(),
                                                        contentDescription = userChapter,
                                                        modifier = Modifier.height(36.dp).padding(horizontal = 8.dp, vertical = 3.dp),
                                                        contentScale = ContentScale.Fit
                                                    )
                                                } else if (resolvedLogoUrl != null) {
                                                    AsyncImage(
                                                        model = resolvedLogoUrl,
                                                        contentDescription = userChapter,
                                                        modifier = Modifier.height(36.dp).padding(horizontal = 8.dp, vertical = 3.dp),
                                                        contentScale = ContentScale.Fit
                                                    )
                                                } else {
                                                    Image(
                                                        painter = painterResource(id = R.drawable.lead360_logo),
                                                        contentDescription = "LEAD360 Home",
                                                        modifier = Modifier.height(30.dp).padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    navigationIcon = {
                                        IconButton(onClick = { coroutineScope.launch { drawerState.open() } }) {
                                            Text("☰", color = Color.White, fontSize = 22.sp)
                                        }
                                    },
                                    actions = {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = Color(0xFF0097D8).copy(alpha = 0.25f),
                                            border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.6f)),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { showExchangeQrModal = true }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    painter = painterResource(id = R.drawable.ic_qr_code),
                                                    contentDescription = "Contact Exchange QR",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Text("QR", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(4.dp))

                                        // Notification Bell with Live Red Unread Badge Dot (matches iOS TopBarView)
                                        IconButton(onClick = { showNotificationBottomSheet = true }) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text("🔔", fontSize = 18.sp)
                                                if (unreadCount > 0) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(10.dp)
                                                            .align(Alignment.TopEnd)
                                                            .offset(x = 2.dp, y = (-2).dp)
                                                            .clip(CircleShape)
                                                            .background(Color(0xFFEF4444))
                                                            .border(1.5.dp, JciColors.DeepNavyDark, CircleShape)
                                                    )
                                                }
                                            }
                                        }

                                        IconButton(onClick = { currentScreen = Screen.Profile }) {
                                            TopAvatarCircle(
                                                sizeDp = 36,
                                                userName = userName,
                                                localBitmap = userProfileBitmap,
                                                serverPhotoUrl = serverPhotoUrl
                                            )
                                        }

                                        IconButton(
                                            onClick = {
                                                clearSessionOnly(prefs)
                                                token = null
                                            }
                                        ) {
                                            Icon(
                                                painter = painterResource(id = R.drawable.ic_logout),
                                                contentDescription = "Log Out",
                                                tint = Color.White,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }
                                    },
                                    colors = TopAppBarDefaults.topAppBarColors(containerColor = JciColors.DeepNavyDark)
                                )
                            },
                            bottomBar = {
                                NavigationBar(containerColor = Color.White, tonalElevation = 8.dp) {
                                    bottomNavItems.forEach { screen ->
                                        val isSelected = currentScreen == screen
                                        NavigationBarItem(
                                            selected = isSelected,
                                            onClick = { currentScreen = screen },
                                            icon = { Text(text = screen.icon, fontSize = 18.sp) },
                                            label = {
                                                Text(
                                                    text = screen.title,
                                                    fontSize = 10.sp,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (isSelected) JciColors.RoyalBlue else Color(0xFF64748B)
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = JciColors.RoyalBlue,
                                                indicatorColor = Color(0xFFE0F2FE)
                                            )
                                        )
                                    }
                                }
                            }
                        ) { innerPadding ->
                            Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                                when (currentScreen) {
                                    Screen.Dashboard -> DashboardOverviewScreen(
                                        token = token,
                                        userId = currentUserId,
                                        presidentName = userName,
                                        chapterName = userChapter,
                                        presidentPhotoBitmap = userProfileBitmap,
                                        serverPhotoUrl = serverPhotoUrl,
                                        chapterLogoBitmap = chapterLogoBitmap,
                                        onPhotoUrlRefreshed = { newUrl -> serverPhotoUrl = newUrl },
                                        onOpenQrExchange = { showExchangeQrModal = true },
                                        onOpenNotifications = { showNotificationBottomSheet = true },
                                        onNavigateTab = { tabId ->
                                            if (tabId == "scan_card") startWithScanner = true
                                            if (tabId == "celebrations") celebrationPreselectedMember = null
                                            currentScreen = when (tabId) {
                                                "projects" -> Screen.Projects
                                                "members" -> Screen.Members
                                                "scan_card" -> Screen.ScanCard
                                                "store" -> Screen.Store
                                                "vendor" -> Screen.Vendor
                                                "flyers" -> Screen.Flyers
                                                "celebrations" -> Screen.Celebrations
                                                "website_builder", "website_portal" -> Screen.WebsitePortal
                                                "resources" -> Screen.Resources
                                                "calendar" -> Screen.Calendar
                                                "lgb" -> Screen.Lgb
                                                "frames" -> Screen.Frames
                                                "profile" -> Screen.Profile
                                                else -> Screen.Dashboard
                                            }
                                        }
                                    )
                                    Screen.Projects -> ProjectsAndTasksScreen(
                                        chapterName = userChapter,
                                        onBack = { currentScreen = Screen.Dashboard }
                                    )
                                    Screen.Members -> MembersAndNetworkingScreen(
                                        chapterName = userChapter,
                                        token = token,
                                        currentMemberId = currentUserId,
                                        onBack = { currentScreen = Screen.Dashboard },
                                        onNavigateToScanCard = {
                                            startWithScanner = false
                                            currentScreen = Screen.ScanCard
                                        },
                                        onOpenCelebrationFlyer = { member ->
                                            celebrationPreselectedMember = member
                                            currentScreen = Screen.Celebrations
                                        }
                                    )
                                    Screen.ScanCard -> ScanCardModuleScreen(
                                        chapterName = userChapter,
                                        token = token,
                                        initialTargetContactId = targetContactId,
                                        startWithScanner = startWithScanner,
                                        onBack = {
                                            startWithScanner = false
                                            targetContactId = null
                                            currentScreen = Screen.Dashboard
                                        }
                                    )
                                    Screen.Store -> VendorStoreScreen(
                                        chapterName = userChapter,
                                        token = token,
                                        onBack = { currentScreen = Screen.Dashboard }
                                    )
                                    Screen.Flyers -> PresidentFlyerStudioScreen(
                                        token = token!!,
                                        presidentName = userName,
                                        chapterName = userChapter,
                                        userId = currentUserId,
                                        serverPhotoUrl = serverPhotoUrl,
                                        chapterLogoBitmap = chapterLogoBitmap,
                                        presidentPhotoBitmap = userProfileBitmap
                                    )
                                    Screen.Celebrations -> CelebrationFlyersScreen(
                                        token = token!!,
                                        presidentName = userName,
                                        chapterName = userChapter,
                                        preselectedMember = celebrationPreselectedMember,
                                        onBack = { currentScreen = Screen.Dashboard }
                                    )
                                    Screen.WebsitePortal -> ChapterWebsiteBuilderScreen(
                                        chapterName = userChapter,
                                        presidentName = userName,
                                        onBackToHome = { currentScreen = Screen.Dashboard }
                                    )
                                    Screen.Resources -> JciResourcesScreen(
                                        chapterName = userChapter,
                                        onBack = { currentScreen = Screen.Dashboard }
                                    )
                                    Screen.Calendar -> InteractiveCalendarScreen(
                                        onNavigateToFlyer = { _, _ -> currentScreen = Screen.Flyers },
                                        onBack = { currentScreen = Screen.Dashboard }
                                    )
                                    Screen.Lgb -> LgbAndPstManagementScreen(
                                        token = token!!,
                                        chapterName = userChapter,
                                        presidentName = userName,
                                        onBack = { currentScreen = Screen.Dashboard }
                                    )
                                    Screen.Frames -> FramesScreen(
                                        onBack = { currentScreen = Screen.Dashboard }
                                    )
                                    Screen.Vendor -> com.jci2027.lead360.vendor.VendorAppContainer(
                                        onExitVendorMode = { currentScreen = Screen.Dashboard }
                                    )
                                    Screen.Profile -> ProfileScreen(
                                        name = userName,
                                        chapterName = userChapter,
                                        role = userRole,
                                        token = token,
                                        userId = currentUserId,
                                        onBack = { currentScreen = Screen.Dashboard },
                                        onLogout = {
                                            clearSessionOnly(prefs)
                                            token = null
                                        },
                                        onProfileUpdated = { updatedName, updatedChapter, photoPath, logoPath ->
                                            userName = updatedName
                                            userChapter = updatedChapter
                                            userPhotoPath = photoPath
                                            chapterLogoPath = logoPath
                                            serverPhotoUrl = prefs.getString("auth_photo_url", null) ?: prefs.getString("president_photo_server_url", null)
                                            chapterLogoUrl = prefs.getString("auth_chapter_logo_url", null)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopAvatarCircle(
    sizeDp: Int,
    userName: String,
    localBitmap: android.graphics.Bitmap?,
    serverPhotoUrl: String?
) {
    var loadFailed by remember(serverPhotoUrl) { mutableStateOf(false) }
    val resolvedUrl = ApiClient.resolveUrl(serverPhotoUrl)
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(Color(0xFF0097D8))
            .border(1.5.dp, Color(0xFFBAE6FD), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (localBitmap != null) {
            Image(
                bitmap = localBitmap.asImageBitmap(),
                contentDescription = userName,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        } else if (resolvedUrl != null && !loadFailed) {
            AsyncImage(
                model = resolvedUrl,
                contentDescription = userName,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                onError = { loadFailed = true }
            )
        } else {
            Text(
                userName.firstOrNull()?.uppercase() ?: "P",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = (sizeDp * 0.4f).sp
            )
        }
    }
}
