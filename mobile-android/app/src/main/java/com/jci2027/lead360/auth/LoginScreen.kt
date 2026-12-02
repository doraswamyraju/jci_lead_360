package com.jci2027.lead360.auth

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jci2027.lead360.network.ApiClient
import com.jci2027.lead360.network.LoginRequest
import com.jci2027.lead360.theme.JciColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Executive Android Login Screen — 100% iOS LoginView.swift Parity
 * - JCI Hero diagonal gradient backdrop + Shield emblem & JCI LEAD360 wordmark outside card
 * - Rounded #F6F8FC input fields with icons, native vector eye toggle, email/password keyboards
 * - Remember login details Switch defaulting to true
 * - Gradient Sign In button + tinted red error banner
 * - Persists auth_photo_url & auth_chapter_logo_url alongside session keys
 */
@Composable
fun LoginScreen(
    onLoginSuccess: (token: String, role: String, name: String, chapterName: String, userId: String, photoUrl: String?) -> Unit,
    baseUrl: String = ApiClient.BASE_URL
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("lead360_auth_prefs", Context.MODE_PRIVATE) }

    val savedEmail = remember { prefs.getString("saved_email", "") ?: "" }
    val savedPassword = remember { prefs.getString("saved_password", "") ?: "" }
    val savedRemember = remember { prefs.getBoolean("remember_credentials", true) }

    var email by remember { mutableStateOf(savedEmail) }
    var password by remember { mutableStateOf(savedPassword) }
    var isPasswordVisible by remember { mutableStateOf(false) }
    var rememberMe by remember { mutableStateOf(savedRemember) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(JciColors.HeroExecutiveGradient),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Hero Brand Header outside card (Matches iOS LoginView.swift)
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(JciColors.OfficialShieldGradient),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Default.Shield,
                    contentDescription = "JCI Shield",
                    tint = Color.White,
                    modifier = Modifier.size(36.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "JCI LEAD360",
                fontSize = 30.sp,
                fontWeight = FontWeight.Black,
                color = Color.White,
                letterSpacing = 1.sp
            )
            Text(
                text = "Official Command Suite for JCI 2027 Leaders",
                fontSize = 13.sp,
                color = Color(0xFFBAE6FD),
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 4.dp, bottom = 26.dp)
            )

            // Sign In Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 14.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Sign In to Portal",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF0F172A),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = "Access chapter leadership, flyers, members & QR networking",
                        fontSize = 12.sp,
                        color = Color(0xFF64748B),
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 20.dp)
                    )

                    // Email / Username Input
                    Text(
                        text = "Email or Username",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF334155),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = {
                            email = it
                            errorMessage = null
                        },
                        placeholder = { Text("Enter official email", color = Color(0xFF94A3B8)) },
                        leadingIcon = {
                            Icon(Icons.Default.Email, contentDescription = null, tint = JciColors.SkyBlue)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFFF6F8FC),
                            unfocusedContainerColor = Color(0xFFF6F8FC),
                            focusedBorderColor = JciColors.SkyBlue,
                            unfocusedBorderColor = Color(0xFFE2E8F0)
                        )
                    )

                    Spacer(modifier = Modifier.height(14.dp))

                    // Password Input with native vector eye toggle
                    Text(
                        text = "Password",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF334155),
                        modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp)
                    )
                    OutlinedTextField(
                        value = password,
                        onValueChange = {
                            password = it
                            errorMessage = null
                        },
                        placeholder = { Text("Enter password", color = Color(0xFF94A3B8)) },
                        leadingIcon = {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = JciColors.SkyBlue)
                        },
                        visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        trailingIcon = {
                            IconButton(onClick = { isPasswordVisible = !isPasswordVisible }) {
                                Icon(
                                    imageVector = if (isPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (isPasswordVisible) "Hide password" else "Show password",
                                    tint = Color(0xFF64748B)
                                )
                            }
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color(0xFFF6F8FC),
                            unfocusedContainerColor = Color(0xFFF6F8FC),
                            focusedBorderColor = JciColors.SkyBlue,
                            unfocusedBorderColor = Color(0xFFE2E8F0)
                        )
                    )

                    // Remember login details Switch (default true matching iOS)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Remember login details",
                            fontSize = 13.sp,
                            color = Color(0xFF334155),
                            fontWeight = FontWeight.Medium
                        )
                        Switch(
                            checked = rememberMe,
                            onCheckedChange = { rememberMe = it },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = JciColors.SkyBlue
                            )
                        )
                    }

                    // Tinted red error banner
                    if (errorMessage != null) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFFEF4444).copy(alpha = 0.1f)
                        ) {
                            Text(
                                text = errorMessage!!,
                                color = Color(0xFFDC2626),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Gradient Sign In Button matching iOS JciGradients.button
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .shadow(6.dp, RoundedCornerShape(14.dp), ambientColor = JciColors.RoyalBlue, spotColor = JciColors.RoyalBlue)
                            .clip(RoundedCornerShape(14.dp))
                            .background(JciColors.ButtonGradient)
                            .clickable(enabled = !isLoading) {
                                if (email.isBlank() || password.isBlank()) {
                                    errorMessage = "Please enter your email and password"
                                    return@clickable
                                }
                                isLoading = true
                                errorMessage = null

                                coroutineScope.launch {
                                    try {
                                        val response = withContext(Dispatchers.IO) {
                                            ApiClient.service.login(LoginRequest(email.trim(), password))
                                        }
                                        val body = response.body()
                                        if (response.isSuccessful && !body?.token.isNullOrBlank() && body?.user != null) {
                                            val token = body.token!!
                                            val user = body.user
                                            val role = user.role ?: "PRESIDENT"
                                            val name = user.name ?: "Chapter President"
                                            val chapter = user.chapterName ?: "JCI Chapter"
                                            val userId = user.id ?: "usr_pres_01"
                                            val photoUrl = user.photoUrl

                                            prefs.edit().apply {
                                                if (rememberMe) {
                                                    putString("saved_email", email.trim())
                                                    putString("saved_password", password)
                                                    putBoolean("remember_credentials", true)
                                                } else {
                                                    remove("saved_email")
                                                    remove("saved_password")
                                                    putBoolean("remember_credentials", false)
                                                }
                                                putString("auth_token", token)
                                                putString("auth_user_id", userId)
                                                putString("auth_role", role)
                                                putString("auth_name", name)
                                                putString("auth_chapter", chapter)
                                                if (!user.phone.isNullOrBlank()) {
                                                    putString("auth_phone", user.phone)
                                                }
                                                if (!photoUrl.isNullOrBlank()) {
                                                    putString("auth_photo_url", photoUrl)
                                                    putString("president_photo_server_url", photoUrl)
                                                }
                                                if (!user.logoUrl.isNullOrBlank()) {
                                                    putString("auth_chapter_logo_url", user.logoUrl)
                                                }
                                                if (!user.zone.isNullOrBlank()) {
                                                    putString("chapter_zone", user.zone)
                                                }
                                            }.apply()

                                            isLoading = false
                                            onLoginSuccess(token, role, name, chapter, userId, photoUrl)
                                        } else {
                                            isLoading = false
                                            errorMessage = body?.message ?: "Invalid email or password (Code ${response.code()})"
                                        }
                                    } catch (e: Exception) {
                                        isLoading = false
                                        errorMessage = "Network Error: ${e.localizedMessage ?: "Unable to connect to lead.sriddha.com"}"
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(24.dp), strokeWidth = 2.5.dp)
                        } else {
                            Text("Sign In", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                    }
                }
            }
        }
    }
}
