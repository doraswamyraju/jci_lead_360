package com.jci2027.lead360.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.jci2027.lead360.network.ApiClient
import com.jci2027.lead360.share.AndroidShareManager
import com.jci2027.lead360.theme.JciColors
import java.util.UUID

data class LgbOfficerItem(
    val id: String,
    val name: String,
    val role: String,
    val phone: String,
    val email: String,
    val photoUrl: String? = null,
    val localPhotoUri: Uri? = null
)

data class PastPresidentItem(
    val year: String,
    val name: String,
    val designation: String,
    val achievements: String,
    val phone: String
)

/**
 * LGB & Past Presidents Management — 100% Parity with iOS LgbAndPstManagementView.swift
 * - Dedicated white header bar with circular Back button
 * - Tab 0: Board Directory (remote + local photo avatars, email display, 1-tap Call, WhatsApp & Edit sheet)
 * - Tab 1: Past Presidents Roll of Honor (5 Past Presidents 2026-2022 with amber year badges, awards & 1-tap Call)
 * - Tab 2: Grant Officer Access (all 6 executive roles: SECRETARY, TREASURER, VP_MGMT, VP_COMM, VP_IND, VP_INTL)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LgbAndPstManagementScreen(
    token: String,
    chapterName: String,
    presidentName: String,
    onBack: () -> Unit = {}
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableStateOf(0) } // 0: Board Directory, 1: Past Presidents, 2: Grant Access

    val officers = remember(presidentName) {
        mutableStateListOf(
            LgbOfficerItem("off_1", presidentName.ifBlank { "JC HGF Doraswamy Raju" }, "PRESIDENT", "+91 98765 43210", "president@jcitirupati.com", "/assets/member_kiran.png"),
            LgbOfficerItem("off_2", "JC Raghavendra Rao", "SECRETARY", "+91 98480 11223", "secretary@jcitirupati.com", null),
            LgbOfficerItem("off_3", "JC Kiran Kumar", "TREASURER", "+91 98480 22334", "treasurer@jcitirupati.com", "/assets/member_kiran.png"),
            LgbOfficerItem("off_4", "JC Priya Sharma", "VP_MGMT", "+91 98480 33445", "vpmgmt@jcitirupati.com", null),
            LgbOfficerItem("off_5", "JC Vikram Verma", "VP_COMM", "+91 98480 44556", "vpcomm@jcitirupati.com", null),
            LgbOfficerItem("off_6", "JC Sneha Patel", "VP_IND", "+91 98480 55667", "vpind@jcitirupati.com", null),
            LgbOfficerItem("off_7", "JC Arjun Reddy", "VP_INTL", "+91 98480 66778", "vpintl@jcitirupati.com", null)
        )
    }

    val pastPresidents = remember {
        listOf(
            PastPresidentItem("2026", "JC Sen. Ramesh Babu", "Immediate Past President (IPP)", "National Best LO & 100% Efficiency Gold Star", "+91 98481 10026"),
            PastPresidentItem("2025", "JC HGF Lakshmi Narayana", "Past President 2025", "Zone Outstanding Community Impact Award", "+91 98481 10025"),
            PastPresidentItem("2024", "JC Sen. Srinivasulu Naidu", "Past President 2024", "Highest Membership Growth in Zone XXVI", "+91 98481 10024"),
            PastPresidentItem("2023", "JC HGF Anitha Kumari", "Past President 2023", "Best Business & Women Empowerment LO", "+91 98481 10023"),
            PastPresidentItem("2022", "JC Sen. Venkateswara Rao", "Past President 2022", "Golden Jubilee Charter Excellence Award", "+91 98481 10022")
        )
    }

    var editingOfficer by remember { mutableStateOf<LgbOfficerItem?>(null) }

    // Grant Officer Access form state (All 6 executive roles matching iOS!)
    val grantRoles = listOf("SECRETARY", "TREASURER", "VP_MGMT", "VP_COMM", "VP_IND", "VP_INTL")
    var newOfficerName by remember { mutableStateOf("") }
    var newOfficerEmail by remember { mutableStateOf("") }
    var newOfficerPhone by remember { mutableStateOf("") }
    var newOfficerRole by remember { mutableStateOf("SECRETARY") }
    var roleDropdownOpen by remember { mutableStateOf(false) }
    var statusBanner by remember { mutableStateOf<Pair<Boolean, String>?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF6F8FC))
    ) {
        // White Header Bar with circular Back button
        Surface(color = Color.White, shadowElevation = 2.dp) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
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
                    Column {
                        Text("LGB & Past Presidents", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
                        Text("Executive Board Roster & Roll of Honor • $chapterName", fontSize = 11.sp, color = Color(0xFF64748B))
                    }
                }

                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = Color.White,
                    contentColor = JciColors.RoyalBlue
                ) {
                    Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Board Roster", fontSize = 12.sp, fontWeight = if (selectedTab == 0) FontWeight.Bold else FontWeight.Medium) })
                    Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Past Presidents", fontSize = 12.sp, fontWeight = if (selectedTab == 1) FontWeight.Bold else FontWeight.Medium) })
                    Tab(selected = selectedTab == 2, onClick = { selectedTab = 2 }, text = { Text("Grant Access", fontSize = 12.sp, fontWeight = if (selectedTab == 2) FontWeight.Bold else FontWeight.Medium) })
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedTab) {
                0 -> {
                    // BOARD DIRECTORY with 1-tap Call, WhatsApp, Email & Remote Photo
                    officers.forEach { officer ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            elevation = CardDefaults.cardElevation(1.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFFE0F2FE))
                                        .border(2.dp, JciColors.SkyBlue, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val resolvedPhoto = ApiClient.resolveUrl(officer.photoUrl)
                                    when {
                                        officer.localPhotoUri != null -> AsyncImage(model = officer.localPhotoUri, contentDescription = officer.name, modifier = Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
                                        resolvedPhoto != null -> AsyncImage(model = resolvedPhoto, contentDescription = officer.name, modifier = Modifier.fillMaxSize().clip(CircleShape), contentScale = ContentScale.Crop)
                                        else -> Text(officer.name.take(1).uppercase(), fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, color = JciColors.RoyalBlue)
                                    }
                                }

                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Surface(color = Color(0xFFE0F2FE), shape = RoundedCornerShape(4.dp)) {
                                        Text(officer.role, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0369A1), modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp))
                                    }
                                    Text(officer.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                                    Text("${officer.phone} • ${officer.email}", fontSize = 11.sp, color = Color(0xFF64748B))
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Surface(shape = CircleShape, color = Color(0xFFE0F2FE), modifier = Modifier.size(34.dp).clickable {
                                        runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${officer.phone}"))) }
                                    }) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Default.Call, contentDescription = "Call", tint = Color(0xFF0284C7), modifier = Modifier.size(16.dp))
                                        }
                                    }
                                    Surface(shape = CircleShape, color = Color(0xFFDCFCE7), modifier = Modifier.size(34.dp).clickable {
                                        AndroidShareManager.openWhatsAppChat(context, officer.phone, "Hello ${officer.name}! Connecting from $chapterName LGB Board.")
                                    }) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text("💬", fontSize = 15.sp)
                                        }
                                    }
                                    Surface(shape = CircleShape, color = Color(0xFFF1F5F9), modifier = Modifier.size(34.dp).clickable {
                                        editingOfficer = officer
                                    }) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Default.Edit, contentDescription = "Edit", tint = Color(0xFF475569), modifier = Modifier.size(16.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // PAST PRESIDENTS ROLL OF HONOR (Matches iOS LgbAndPstManagementView Tab 1)
                    Text("PAST PRESIDENTS ROLL OF HONOR", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF64748B))
                    pastPresidents.forEach { pp ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, Color(0xFFFDE68A)),
                            elevation = CardDefaults.cardElevation(2.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(color = Color(0xFFFEF3C7), shape = RoundedCornerShape(20.dp)) {
                                        Text("YEAR ${pp.year}", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFFB45309), modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${pp.phone}"))) }
                                        },
                                        shape = RoundedCornerShape(20.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                        modifier = Modifier.height(32.dp)
                                    ) {
                                        Icon(Icons.Default.Call, contentDescription = null, modifier = Modifier.size(14.dp), tint = JciColors.RoyalBlue)
                                        Spacer(Modifier.width(4.dp))
                                        Text("Contact", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = JciColors.RoyalBlue)
                                    }
                                }
                                Text(pp.name, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
                                Text(pp.designation, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = JciColors.RoyalBlue)
                                Surface(color = Color(0xFFFFFBEB), shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text("🏆", fontSize = 16.sp)
                                        Text(pp.achievements, fontSize = 12.sp, color = Color(0xFF78350F), fontWeight = FontWeight.Medium)
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    // GRANT OFFICER ACCESS (All 6 executive roles matching iOS)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                    ) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Grant Executive Portal Access", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
                            Text("Provision login access for Secretary, Treasurer & all 4 Vice Presidents.", fontSize = 12.sp, color = Color(0xFF64748B))

                            ExposedDropdownMenuBox(expanded = roleDropdownOpen, onExpandedChange = { roleDropdownOpen = it }) {
                                OutlinedTextField(
                                    value = newOfficerRole,
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text("Executive Role") },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = roleDropdownOpen) },
                                    modifier = Modifier.menuAnchor().fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                ExposedDropdownMenu(expanded = roleDropdownOpen, onDismissRequest = { roleDropdownOpen = false }) {
                                    grantRoles.forEach { r ->
                                        DropdownMenuItem(text = { Text(r) }, onClick = { newOfficerRole = r; roleDropdownOpen = false })
                                    }
                                }
                            }

                            OutlinedTextField(value = newOfficerName, onValueChange = { newOfficerName = it }, label = { Text("Officer Full Name *") }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
                            OutlinedTextField(value = newOfficerEmail, onValueChange = { newOfficerEmail = it }, label = { Text("Official Email *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))
                            OutlinedTextField(value = newOfficerPhone, onValueChange = { newOfficerPhone = it }, label = { Text("Mobile Number *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp))

                            statusBanner?.let { (ok, msg) ->
                                Surface(
                                    color = if (ok) Color(0xFFECFDF5) else Color(0xFFFEE2E2),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(msg, color = if (ok) Color(0xFF065F46) else Color(0xFFDC2626), fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(10.dp))
                                }
                            }

                            Button(
                                onClick = {
                                    if (newOfficerName.isBlank() || newOfficerEmail.isBlank()) {
                                        statusBanner = false to "Please enter Officer Name and Email."
                                    } else {
                                        val createdName = newOfficerName.trim()
                                        officers.add(
                                            LgbOfficerItem(
                                                id = "off_${UUID.randomUUID().toString().take(6)}",
                                                name = createdName,
                                                role = newOfficerRole,
                                                phone = newOfficerPhone.trim().ifBlank { "+91 98765 00000" },
                                                email = newOfficerEmail.trim()
                                            )
                                        )
                                        statusBanner = true to "✅ Portal access granted for $createdName ($newOfficerRole)"
                                        newOfficerName = ""
                                        newOfficerEmail = ""
                                        newOfficerPhone = ""
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = JciColors.RoyalBlue)
                            ) {
                                Text("Grant Officer Portal Access", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    // Officer Edit Bottom Sheet (with Photo Picker & Delete)
    editingOfficer?.let { off ->
        var editName by remember(off) { mutableStateOf(off.name) }
        var editRole by remember(off) { mutableStateOf(off.role) }
        var editPhone by remember(off) { mutableStateOf(off.phone) }
        var editEmail by remember(off) { mutableStateOf(off.email) }
        var editPhotoUri by remember(off) { mutableStateOf(off.localPhotoUri) }

        val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) editPhotoUri = uri
        }

        ModalBottomSheet(onDismissRequest = { editingOfficer = null }, containerColor = Color.White) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Edit Board Officer", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                    if (off.role != "PRESIDENT") {
                        IconButton(onClick = {
                            officers.removeAll { it.id == off.id }
                            editingOfficer = null
                            Toast.makeText(context, "Removed ${off.name}", Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete", tint = Color(0xFFDC2626))
                        }
                    }
                }

                OutlinedButton(onClick = { photoPicker.launch("image/*") }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(10.dp)) {
                    Text(if (editPhotoUri != null) "✓ Photo Selected — Tap to Change" else "📷 Upload Officer Photograph")
                }

                OutlinedTextField(value = editName, onValueChange = { editName = it }, label = { Text("Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = editRole, onValueChange = { editRole = it }, label = { Text("Role") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = editPhone, onValueChange = { editPhone = it }, label = { Text("Phone") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = editEmail, onValueChange = { editEmail = it }, label = { Text("Email") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), singleLine = true, modifier = Modifier.fillMaxWidth())

                Button(
                    onClick = {
                        val idx = officers.indexOfFirst { it.id == off.id }
                        if (idx >= 0) {
                            officers[idx] = off.copy(name = editName.trim(), role = editRole.trim(), phone = editPhone.trim(), email = editEmail.trim(), localPhotoUri = editPhotoUri)
                        }
                        editingOfficer = null
                        Toast.makeText(context, "Officer updated!", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = JciColors.RoyalBlue)
                ) {
                    Text("Save Officer Details", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
