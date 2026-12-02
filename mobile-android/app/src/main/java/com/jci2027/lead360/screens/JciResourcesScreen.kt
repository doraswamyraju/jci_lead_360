package com.jci2027.lead360.screens

import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jci2027.lead360.engine.JciLogoGenerator
import com.jci2027.lead360.share.AndroidShareManager
import com.jci2027.lead360.theme.JciColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JciResourcesScreen(
    chapterName: String = "JCI Tirupati",
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    var selectedCategory by remember { mutableStateOf(0) }

    // 5 Official Tabs matching iOS JciResourcesView.swift
    val categories = listOf(
        ResourceCategory("logo", "🎨 Official Logo 2026", "Active"),
        ResourceCategory("letterhead", "📄 Letterhead", "Soon"),
        ResourceCategory("visiting_card", "🪪 Visiting Card", "Soon"),
        ResourceCategory("certificate", "🏆 Certificate", "Soon"),
        ResourceCategory("governance", "📚 Governance", "Active")
    )

    val logoGenerator = remember { JciLogoGenerator(context) }
    var line1 by remember { mutableStateOf(chapterName.removePrefix("JCI ").trim().ifBlank { "Tirupati" }) }
    var line2 by remember { mutableStateOf("") }
    var isSecondaryLogo by remember { mutableStateOf(false) }
    var isTransparentBg by remember { mutableStateOf(false) }
    val logoCases = remember { JciLogoGenerator.CaseStyle.values() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "JCI Resources & Identity Hub",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            "Official Brand Guidelines 2026 (v1.2) Compliant",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFF0284C7)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color(0xFF0F172A)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.White)
            )
        },
        containerColor = Color(0xFFF8FAFC)
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            ScrollableTabRow(
                selectedTabIndex = selectedCategory,
                containerColor = Color.White,
                contentColor = JciColors.RoyalBlue,
                edgePadding = 16.dp,
                divider = { HorizontalDivider(color = Color(0xFFE2E8F0)) }
            ) {
                categories.forEachIndexed { index, cat ->
                    Tab(
                        selected = selectedCategory == index,
                        onClick = { selectedCategory = index },
                        text = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    cat.title,
                                    fontSize = 13.sp,
                                    fontWeight = if (selectedCategory == index) FontWeight.Bold else FontWeight.Medium
                                )
                                if (cat.badge == "Soon") {
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = Color(0xFFF1F5F9)
                                    ) {
                                        Text(
                                            "Soon",
                                            fontSize = 9.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF64748B),
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                        }
                    )
                }
            }

            when (selectedCategory) {
                0 -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        // Configuration Card (Matches iOS 2026 Brand Guidelines v1.2)
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(18.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Official Chapter Logo Maker",
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = JciColors.BrandBlack2026
                                    )
                                    Surface(
                                        color = Color(0xFFE0F2FE),
                                        shape = RoundedCornerShape(20.dp)
                                    ) {
                                        Text(
                                            "JCI 2026 Standards",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF0284C7),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = "Generates official Plus Jakarta Sans & PMS-accurate JCI vector lockups (PNG, JPG & SVG).",
                                    fontSize = 12.sp,
                                    color = Color(0xFF64748B)
                                )

                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        "LINE 1: LOCATION / CHAPTER NAME * (Proper Case)",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF64748B)
                                    )
                                    OutlinedTextField(
                                        value = line1,
                                        onValueChange = { line1 = it },
                                        placeholder = { Text("e.g. Tirupati") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                }

                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        "LINE 2: REGION / ZONE (OPTIONAL)",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color(0xFF64748B)
                                    )
                                    OutlinedTextField(
                                        value = line2,
                                        onValueChange = { line2 = it },
                                        placeholder = { Text("e.g. Innovations or Zone XXVI") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(10.dp)
                                    )
                                }

                                HorizontalDivider(color = Color(0xFFF1F5F9))

                                // Toggle 1: Secondary Logo Format (Page 10)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                        Text(
                                            "Secondary Logo Format",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF0F172A)
                                        )
                                        Text(
                                            "Includes 'Junior Chamber International' subtitle (Page 10)",
                                            fontSize = 11.sp,
                                            color = Color(0xFF64748B)
                                        )
                                    }
                                    Switch(
                                        checked = isSecondaryLogo,
                                        onCheckedChange = { isSecondaryLogo = it },
                                        colors = SwitchDefaults.colors(checkedTrackColor = JciColors.RoyalBlue)
                                    )
                                }

                                // Toggle 2: Transparent Background Export
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                        Text(
                                            "Transparent Background",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = Color(0xFF0F172A)
                                        )
                                        Text(
                                            "Export transparent PNGs for overlays, apparel & web",
                                            fontSize = 11.sp,
                                            color = Color(0xFF64748B)
                                        )
                                    }
                                    Switch(
                                        checked = isTransparentBg,
                                        onCheckedChange = { isTransparentBg = it },
                                        colors = SwitchDefaults.colors(checkedTrackColor = JciColors.RoyalBlue)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Official 2026 Colourways & Social Icons",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF0F172A)
                            )
                            Text(
                                text = "Pages 15-16",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0284C7)
                            )
                        }

                        val safeSlug = JciLogoGenerator.toProperCase(line1).ifBlank { "Tirupati" }
                            .replace(Regex("[^A-Za-z0-9]"), "_")

                        logoCases.forEach { caseStyle ->
                            val previewBmp = remember(line1, line2, caseStyle, isSecondaryLogo, isTransparentBg) {
                                logoGenerator.renderLogoBitmap(
                                    line1 = line1,
                                    line2 = line2,
                                    caseStyle = caseStyle,
                                    isSecondaryLogo = isSecondaryLogo,
                                    isTransparentBg = isTransparentBg,
                                    width = if (caseStyle.isSocial) 800 else 1200,
                                    height = 800
                                )
                            }

                            val previewBgColor = if (isTransparentBg) {
                                if (caseStyle == JciLogoGenerator.CaseStyle.LIGHT || caseStyle == JciLogoGenerator.CaseStyle.WHITE_ON_BLUE) {
                                    Color(0xFF334155)
                                } else {
                                    Color(0xFFE2E8F0)
                                }
                            } else {
                                Color(caseStyle.bgType.hexColor)
                            }

                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White),
                                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                caseStyle.title,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF0F172A)
                                            )
                                            Text(
                                                caseStyle.description,
                                                fontSize = 11.sp,
                                                color = Color(0xFF64748B)
                                            )
                                        }
                                        if (isTransparentBg) {
                                            Surface(
                                                color = Color(0xFFFEF3C7),
                                                shape = RoundedCornerShape(4.dp)
                                            ) {
                                                Text(
                                                    "ALPHA PNG",
                                                    fontSize = 9.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color(0xFFB45309),
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(10.dp))

                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(if (caseStyle.isSocial) 160.dp else 130.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(previewBgColor)
                                            .border(1.dp, Color(0xFFE2E8F0), RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Image(
                                            bitmap = previewBmp.asImageBitmap(),
                                            contentDescription = caseStyle.title,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(8.dp),
                                            contentScale = ContentScale.Fit
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(12.dp))

                                    // 4 Export Buttons matching iOS: PNG, JPG, Vector SVG, Share
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        // 1. PNG to Gallery (Fixed bug: uses AndroidShareManager.saveBitmapToGallery)
                                        Button(
                                            onClick = {
                                                val hiRes = logoGenerator.renderLogoBitmap(
                                                    line1, line2, caseStyle, isSecondaryLogo, isTransparentBg
                                                )
                                                AndroidShareManager.saveBitmapToGallery(
                                                    context = context,
                                                    bitmap = hiRes,
                                                    filename = "JCI_${safeSlug}_${caseStyle.name}.png",
                                                    format = Bitmap.CompressFormat.PNG
                                                )
                                            },
                                            modifier = Modifier.weight(1f),
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = JciColors.RoyalBlue)
                                        ) {
                                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(3.dp))
                                            Text("PNG", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }

                                        // 2. JPG to Gallery (flattens onto opaque background color)
                                        Button(
                                            onClick = {
                                                val hiRes = logoGenerator.renderLogoBitmap(
                                                    line1, line2, caseStyle, isSecondaryLogo, isTransparentBg = false
                                                )
                                                AndroidShareManager.saveBitmapToGallery(
                                                    context = context,
                                                    bitmap = hiRes,
                                                    filename = "JCI_${safeSlug}_${caseStyle.name}.jpg",
                                                    format = Bitmap.CompressFormat.JPEG,
                                                    jpegBackgroundColor = caseStyle.bgType.hexColor
                                                )
                                            },
                                            modifier = Modifier.weight(1f),
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF334155))
                                        ) {
                                            Text("JPG", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }

                                        // 3. Vector SVG Save + Share
                                        Button(
                                            onClick = {
                                                val svg = logoGenerator.generateSvgString(
                                                    line1, line2, isSecondaryLogo, caseStyle, isTransparentBg
                                                )
                                                val filename = "JCI_${safeSlug}_${caseStyle.name}.svg"
                                                val file = AndroidShareManager.saveSvgToDownloads(context, svg, filename)
                                                if (file != null) {
                                                    AndroidShareManager.shareFile(
                                                        context,
                                                        file,
                                                        "Official JCI 2026 Vector SVG (${caseStyle.title}) for $line1",
                                                        "image/svg+xml",
                                                        "Share JCI Vector SVG"
                                                    )
                                                }
                                            },
                                            modifier = Modifier.weight(1.1f),
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF091322))
                                        ) {
                                            Text("SVG", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }

                                        // 4. Share Image (System Share Sheet / WhatsApp)
                                        Button(
                                            onClick = {
                                                val hiRes = logoGenerator.renderLogoBitmap(
                                                    line1, line2, caseStyle, isSecondaryLogo, isTransparentBg
                                                )
                                                val file = logoGenerator.saveBitmap(hiRes, "JCI_${safeSlug}_${caseStyle.name}.png")
                                                val caption = "Official JCI 2026 Logo (${caseStyle.title}) for ${JciLogoGenerator.toProperCase(line1)}"
                                                AndroidShareManager.shareFile(context, file, caption, "image/png", "Share Official JCI Logo")
                                            },
                                            modifier = Modifier.weight(1f),
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF22C55E))
                                        ) {
                                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(3.dp))
                                            Text("Share", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    ComingSoonResourceCard(
                        emoji = "📄",
                        title = "Official Chapter Letterhead Generator",
                        description = "Automated high-resolution PDF & DOCX executive chapter letterhead with official JCI crest, President signature line, secretary contact footer, and tax ID fields.",
                        expectedDate = "Phase 2 Rollout • December 2026",
                        features = listOf(
                            "Formal Presidential Communication Template",
                            "Official Chapter Crest & Zone Lockup",
                            "Digital Signature & Stamp Placement",
                            "One-Click Export to PDF & Word Format"
                        )
                    )
                }
                2 -> {
                    ComingSoonResourceCard(
                        emoji = "🪪",
                        title = "JCI Visiting Card & Business Badge Generator",
                        description = "Standard 3.5\" x 2\" print-ready corporate identity business card generator with dynamic reciprocal QR code, LO officer titles, and dual-sided layout.",
                        expectedDate = "Phase 2 Rollout • December 2026",
                        features = listOf(
                            "Front & Back Print-Ready PDF (300 DPI with Bleed)",
                            "Embedded Dynamic Reciprocal Exchange QR Code",
                            "Official JCI India & World Corporate Branding",
                            "Officer Role-specific color codes & crests"
                        )
                    )
                }
                3 -> {
                    ComingSoonResourceCard(
                        emoji = "🏆",
                        title = "JCI Official Certificate & Award Generator",
                        description = "Generate batch certificates for Outstanding Project Recognition, Guest Speaker Felicitations, Member of the Month, and Conference Participation with 1 click.",
                        expectedDate = "Phase 2 Rollout • January 2027",
                        features = listOf(
                            "Award & Recognition Official Guilloche Borders",
                            "Automated Name & Citation Merge from Directory",
                            "President & Secretary Dual Signature Blocks",
                            "Print-Ready Landscape Vector PDF Export"
                        )
                    )
                }
                4 -> {
                    GovernanceDocumentsView()
                }
            }
        }
    }
}

@Composable
private fun GovernanceDocumentsView() {
    val context = LocalContext.current
    val docs = remember {
        listOf(
            GovernanceDoc(
                title = "JCI Brand Guidelines 2026 (v1.2)",
                subtitle = "Official PMS colors, Plus Jakarta Sans typography, clear space & logo usage rules",
                tag = "BRANDING",
                color = Color(0xFF0097D7)
            ),
            GovernanceDoc(
                title = "JCI Constitution & Policy 2027",
                subtitle = "Global & JCI India governing articles, Local Organization charter & membership bylaws",
                tag = "CONSTITUTION",
                color = Color(0xFF005BAA)
            ),
            GovernanceDoc(
                title = "Chapter Installation Protocol",
                subtitle = "Step-by-step induction script, Presidential oath, collar handover & dignitary seating",
                tag = "PROTOCOL",
                color = Color(0xFF7C3AED)
            ),
            GovernanceDoc(
                title = "Parliamentary Procedures (Robert's Rules)",
                subtitle = "Official GBM motions, quorum rules, voting protocol & minutes formatting",
                tag = "GOVERNANCE",
                color = Color(0xFF059669)
            ),
            GovernanceDoc(
                title = "Award Bidding Templates",
                subtitle = "100% Efficiency, Zonecon & Natcon project report formats and scoring rubrics",
                tag = "AWARDS",
                color = Color(0xFFD97706)
            )
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "OFFICIAL JCI GOVERNANCE & MANUALS",
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color(0xFF64748B)
        )

        docs.forEach { doc ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(doc.color.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Description,
                            contentDescription = null,
                            tint = doc.color,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Surface(
                            color = doc.color.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                doc.tag,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = doc.color,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            doc.title,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0F172A)
                        )
                        Text(
                            doc.subtitle,
                            fontSize = 11.sp,
                            color = Color(0xFF64748B),
                            lineHeight = 15.sp
                        )
                    }
                    IconButton(
                        onClick = {
                            Toast.makeText(context, "Opening ${doc.title}...", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Icon(
                            Icons.Default.Download,
                            contentDescription = "Download",
                            tint = doc.color
                        )
                    }
                }
            }
        }
    }
}

private data class GovernanceDoc(
    val title: String,
    val subtitle: String,
    val tag: String,
    val color: Color
)

@Composable
fun ComingSoonResourceCard(
    emoji: String,
    title: String,
    description: String,
    expectedDate: String,
    features: List<String>
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(2.dp),
            border = BorderStroke(1.dp, Color(0xFFBAE6FD))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(Color(0xFFE0F2FE)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(emoji, fontSize = 36.sp)
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    title,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF0F172A),
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(6.dp))

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color(0xFFFEF3C7)
                ) {
                    Text(
                        "🚧 COMING SOON",
                        color = Color(0xFFD97706),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    description,
                    fontSize = 13.sp,
                    color = Color(0xFF475569),
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp
                )

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = Color(0xFFF1F5F9))
                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    "CORE CAPABILITIES BEING CONFIGURED",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF64748B),
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Start
                )

                Spacer(modifier = Modifier.height(8.dp))

                features.forEach { feat ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("✨", fontSize = 13.sp)
                        Text(feat, fontSize = 12.sp, color = Color(0xFF334155), fontWeight = FontWeight.Medium)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = Color(0xFFF8FAFC),
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("🗓️", fontSize = 14.sp)
                        Text("Release Timeline: $expectedDate", fontSize = 11.sp, color = Color(0xFF64748B), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

data class ResourceCategory(
    val id: String,
    val title: String,
    val badge: String
)
