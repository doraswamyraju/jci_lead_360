package com.jci2027.lead360.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jci2027.lead360.theme.JciColors

data class CalendarEventItem(
    val day: Int,
    val title: String,
    val category: String,
    val fullDate: String,
    val hasFlyer: Boolean = true,
    val hasInvitation: Boolean = false,
    val description: String
)

/**
 * Interactive Chapter & National Calendar — 100% Parity with iOS InteractiveCalendarView.swift
 * - Dedicated white header bar with circular Back button
 * - Fixed January 2027 calendar alignment: Monday-first headers (M..S) + 4 leading empty cells so Jan 1 = Friday & Jan 15 = Friday
 * - Gradient month banner, animated selection cells with stroke rings & amber dots
 */
@Composable
fun InteractiveCalendarScreen(
    onNavigateToFlyer: (title: String, date: String) -> Unit,
    onBack: () -> Unit = {}
) {
    val currentMonthName = "January 2027"
    var selectedDay by remember { mutableStateOf(15) }

    val monthEvents = remember {
        mapOf(
            15 to listOf(
                CalendarEventItem(
                    day = 15,
                    title = "1st LOM General Body Meeting & Board Meeting",
                    category = "⭐ 100% Efficiency",
                    fullDate = "Friday, 15th January 2027 • 6:30 PM",
                    hasFlyer = true,
                    hasInvitation = true,
                    description = "Mandatory adoption of Chapter Plan of Action, Budget 2027, and committee appointments."
                )
            ),
            26 to listOf(
                CalendarEventItem(
                    day = 26,
                    title = "Republic Day Flag Hoisting & Community Outreach",
                    category = "🌍 Special National Day",
                    fullDate = "Tuesday, 26th January 2027 • 8:30 AM",
                    hasFlyer = true,
                    hasInvitation = false,
                    description = "Flag salutation, fellowship breakfast, and community service project."
                )
            ),
            31 to listOf(
                CalendarEventItem(
                    day = 31,
                    title = "Submission of 1st Month Efficiency Report",
                    category = "🏛️ Compliance Deadline",
                    fullDate = "Sunday, 31st January 2027 • 11:59 PM",
                    hasFlyer = false,
                    hasInvitation = false,
                    description = "Official reporting on JCI India national portal for 100% Efficiency points."
                )
            )
        )
    }

    val selectedDayEvents = monthEvents[selectedDay] ?: emptyList()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF6F8FC))
    ) {
        // White Header Bar matching iOS InteractiveCalendarView
        Surface(color = Color.White, shadowElevation = 2.dp) {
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
                    Text("Chapter & National Calendar", fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
                    Text("Official JCI 2027 Milestones & 100% Efficiency", fontSize = 11.sp, color = Color(0xFF64748B))
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Gradient Month Banner Card (#091322 -> #132742)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(listOf(Color(0xFF091322), Color(0xFF132742))))
                        .padding(18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("📅 Interactive Year Calendar", color = Color(0xFF94A3B8), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(currentMonthName, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Surface(shape = RoundedCornerShape(8.dp), color = Color(0x330097D8)) {
                        Text("JCI 2027", color = Color(0xFF38BDF8), fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
            }

            // Monthly Interactive Grid (Monday-first with 4 leading empty cells so Jan 1, 2027 = Friday!)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    val weekDays = listOf("M", "T", "W", "T", "F", "S", "S")
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        weekDays.forEach { d ->
                            Text(
                                text = d,
                                color = Color(0xFF64748B),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    HorizontalDivider(color = Color(0xFFF1F5F9))
                    Spacer(modifier = Modifier.height(8.dp))

                    // 4 leading nulls (Mon-Thu) + days 1..31 -> Jan 1 = Fri, Jan 15 = Fri, Jan 26 = Tue, Jan 31 = Sun
                    val calendarCells: List<Int?> = List(4) { null } + (1..31).toList()
                    calendarCells.chunked(7).forEach { week ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            week.forEach { dayNumber ->
                                if (dayNumber == null) {
                                    Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                                } else {
                                    val isSelected = dayNumber == selectedDay
                                    val hasEvent = monthEvents.containsKey(dayNumber)
                                    val bgColor by animateColorAsState(
                                        targetValue = when {
                                            isSelected -> JciColors.RoyalBlue
                                            hasEvent -> Color(0xFFE0F2FE)
                                            else -> Color.Transparent
                                        },
                                        animationSpec = spring(),
                                        label = "day_bg"
                                    )
                                    val strokeColor = when {
                                        isSelected -> JciColors.SkyBlue
                                        hasEvent -> Color(0xFFBAE6FD)
                                        else -> Color.Transparent
                                    }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(1f)
                                            .padding(2.dp)
                                            .clip(CircleShape)
                                            .background(bgColor)
                                            .border(1.5.dp, strokeColor, CircleShape)
                                            .clickable { selectedDay = dayNumber },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(
                                                text = "$dayNumber",
                                                fontSize = 13.sp,
                                                fontWeight = if (isSelected || hasEvent) FontWeight.ExtraBold else FontWeight.Medium,
                                                color = when {
                                                    isSelected -> Color.White
                                                    hasEvent -> Color(0xFF0284C7)
                                                    else -> Color(0xFF1E293B)
                                                }
                                            )
                                            if (hasEvent && !isSelected) {
                                                Box(modifier = Modifier.size(4.5.dp).background(Color(0xFFF59E0B), CircleShape))
                                            }
                                        }
                                    }
                                }
                            }
                            repeat(7 - week.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Details for Selected Date
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Day $selectedDay Milestone & Details",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0F172A)
                )

                if (selectedDayEvents.isEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, Color(0xFFE2E8F0))
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("🍃", fontSize = 24.sp)
                            Column {
                                Text("No scheduled mandatory events for Day $selectedDay", color = Color(0xFF475569), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text("Tap Day 15, 26, or 31 to inspect official milestones", color = Color(0xFF94A3B8), fontSize = 11.sp)
                            }
                        }
                    }
                } else {
                    selectedDayEvents.forEach { event ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(shape = RoundedCornerShape(6.dp), color = Color(0xFFFEF3C7)) {
                                        Text(event.category, color = Color(0xFF92400E), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp))
                                    }
                                    Text("Day $selectedDay", color = Color(0xFF64748B), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                Text(event.title, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
                                Text(event.fullDate, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF0284C7))

                                Spacer(modifier = Modifier.height(6.dp))
                                Text(event.description, fontSize = 12.sp, color = Color(0xFF475569))

                                if (event.hasFlyer || event.hasInvitation) {
                                    Spacer(modifier = Modifier.height(12.dp))
                                    HorizontalDivider(color = Color(0xFFF1F5F9))
                                    Spacer(modifier = Modifier.height(12.dp))

                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        if (event.hasFlyer) {
                                            Button(
                                                onClick = { onNavigateToFlyer(event.title, event.fullDate) },
                                                colors = ButtonDefaults.buttonColors(containerColor = JciColors.RoyalBlue),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("⚡ Open 1-Tap Flyer", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                            }
                                        }
                                        if (event.hasInvitation) {
                                            Button(
                                                onClick = { onNavigateToFlyer("Official Invitation: ${event.title}", event.fullDate) },
                                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Text("💌 Invitation", fontWeight = FontWeight.Bold, fontSize = 12.sp)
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
    }
}
