package com.jci2027.lead360.auth

import android.app.Activity
import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import com.jci2027.lead360.R
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.jci2027.lead360.network.ApiClient
import com.jci2027.lead360.network.LoginRequest
import com.jci2027.lead360.theme.JciColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Executive Android Login Screen — 1:1 Visual & Functional Parity with iOS LoginView.swift
 * - Seamless dark-navy status/nav bars + JCI Hero diagonal gradient backdrop
 * - Standalone gradient-filled JCI Shield emblem (no circle container), "JCI LEAD360", and subtitle
 * - Elevated 24dp white card with "Sign In to Portal", borderless #F6F8FC 12dp input boxes,
 *   iOS-style capsule Remember Me switch, tinted red error banner, and 52dp gradient Sign In button
 */
@Composable
fun LoginScreen(
    onLoginSuccess: (token: String, role: String, name: String, chapterName: String, userId: String, photoUrl: String?) -> Unit,
    baseUrl: String = ApiClient.BASE_URL
) {
    val context = LocalContext.current
    val view = LocalView.current
    val focusManager = LocalFocusManager.current
    val passwordFocusRequester = remember { FocusRequester() }
    val coroutineScope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences("lead360_auth_prefs", Context.MODE_PRIVATE) }

    // Match system bars to the hero gradient while LoginScreen is active, then restore
    if (!view.isInEditMode) {
        DisposableEffect(view) {
            val window = (view.context as? Activity)?.window
            val insetsController = window?.let { WindowCompat.getInsetsController(it, view) }
            val previousStatusColor = window?.statusBarColor
            val previousNavColor = window?.navigationBarColor
            val previousLightStatus = insetsController?.isAppearanceLightStatusBars
            val previousLightNav = insetsController?.isAppearanceLightNavigationBars

            if (window != null && insetsController != null) {
                @Suppress("DEPRECATION")
                window.statusBarColor = JciColors.DeepNavy.toArgb()
                @Suppress("DEPRECATION")
                window.navigationBarColor = Color(0xFF0A2A5E).toArgb()
                insetsController.isAppearanceLightStatusBars = false
                insetsController.isAppearanceLightNavigationBars = false
            }

            onDispose {
                if (window != null && insetsController != null) {
                    if (previousStatusColor != null) {
                        @Suppress("DEPRECATION")
                        window.statusBarColor = previousStatusColor
                    }
                    if (previousNavColor != null) {
                        @Suppress("DEPRECATION")
                        window.navigationBarColor = previousNavColor
                    }
                    if (previousLightStatus != null) {
                        insetsController.isAppearanceLightStatusBars = previousLightStatus
                    }
                    if (previousLightNav != null) {
                        insetsController.isAppearanceLightNavigationBars = previousLightNav
                    }
                }
            }
        }
    }

    val savedEmail = remember { prefs.getString("saved_email", "") ?: "" }
    val savedPassword = remember { prefs.getString("saved_password", "") ?: "" }
    val savedRemember = remember { prefs.getBoolean("remember_credentials", true) }

    var email by remember { mutableStateOf(savedEmail) }
    var password by remember { mutableStateOf(savedPassword) }
    var isPasswordVisible by remember { mutableStateOf(false) }
    var rememberMe by remember { mutableStateOf(savedRemember) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun submitLogin() {
        focusManager.clearFocus()
        if (email.isBlank() || password.isBlank()) {
            errorMessage = "Please enter both email and password"
            return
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
                    val serverErrorMsg = runCatching {
                        val rawError = response.errorBody()?.string()
                        if (!rawError.isNullOrBlank()) {
                            org.json.JSONObject(rawError).optString("message").takeIf { it.isNotBlank() }
                        } else null
                    }.getOrNull()
                    errorMessage = body?.message ?: serverErrorMsg ?: "Authentication failed"
                }
            } catch (e: Exception) {
                isLoading = false
                errorMessage = "Network error: ${e.localizedMessage ?: "Unable to connect to lead.jcitirupatiinnovations.com"}"
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(JciColors.HeroExecutiveGradient)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterVertically)
        ) {
            // Brand Logo & Header (matches web & iOS)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .shadow(14.dp, RoundedCornerShape(18.dp))
                        .clip(RoundedCornerShape(18.dp))
                        .background(Color.White)
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.lead360_logo),
                        contentDescription = "Lead 360 Logo",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .widthIn(max = 260.dp)
                            .heightIn(max = 64.dp)
                    )
                }

                Text(
                    text = "Lead 360",
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    letterSpacing = 0.2.sp,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "Digital Support for JCI Leaders • Powered by JCI Tirupati Innovations",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    color = Color.White.copy(alpha = 0.85f),
                    textAlign = TextAlign.Center
                )
            }

            // Login Card (24dp corners, 26dp padding, soft 20dp shadow)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = 20.dp,
                        shape = RoundedCornerShape(24.dp),
                        ambientColor = Color.Black.copy(alpha = 0.25f),
                        spotColor = Color.Black.copy(alpha = 0.25f)
                    )
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.White)
                    .padding(26.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    text = "Sign In to Portal",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = JciColors.TextDark
                )

                // Email Field
                JciLoginInputField(
                    label = "Email or Username",
                    value = email,
                    onValueChange = {
                        email = it
                        errorMessage = null
                    },
                    placeholder = "Enter official email",
                    leadingIcon = Icons.Default.Email,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { passwordFocusRequester.requestFocus() }
                    )
                )

                // Password Field
                JciLoginInputField(
                    label = "Password",
                    value = password,
                    onValueChange = {
                        password = it
                        errorMessage = null
                    },
                    placeholder = "Enter password",
                    leadingIcon = Icons.Default.Lock,
                    visualTransformation = if (isPasswordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = { if (!isLoading) submitLogin() }
                    ),
                    focusRequester = passwordFocusRequester,
                    trailingContent = {
                        Icon(
                            imageVector = if (isPasswordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                            contentDescription = if (isPasswordVisible) "Hide password" else "Show password",
                            tint = JciColors.TextMuted,
                            modifier = Modifier
                                .size(20.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { isPasswordVisible = !isPasswordVisible }
                        )
                    }
                )

                // Remember Me (iOS-style Toggle)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Remember login details",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = JciColors.TextDark
                    )
                    IosStyleSwitch(
                        checked = rememberMe,
                        onCheckedChange = { rememberMe = it }
                    )
                }

                // Error Banner
                if (errorMessage != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFEF4444).copy(alpha = 0.10f))
                            .padding(10.dp)
                    ) {
                        Text(
                            text = errorMessage!!,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFEF4444)
                        )
                    }
                }

                // Submit Button
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .shadow(
                            elevation = 8.dp,
                            shape = RoundedCornerShape(14.dp),
                            ambientColor = JciColors.RoyalBlue.copy(alpha = 0.30f),
                            spotColor = JciColors.RoyalBlue.copy(alpha = 0.30f)
                        )
                        .clip(RoundedCornerShape(14.dp))
                        .background(JciColors.ButtonGradient)
                        .clickable(enabled = !isLoading) { submitLogin() },
                    contentAlignment = Alignment.Center
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Text(
                            text = "Sign In",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

/**
 * Vector shield matching SF Symbol `shield.fill` filled directly with JciColors.OfficialShieldGradient.
 */
@Composable
private fun JciGradientShieldIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            // Top center crest -> subtle concave/convex shoulders -> tapered bottom tip
            moveTo(w * 0.50f, h * 0.04f)
            cubicTo(
                w * 0.68f, h * 0.13f,
                w * 0.80f, h * 0.15f,
                w * 0.90f, h * 0.17f
            )
            cubicTo(
                w * 0.90f, h * 0.52f,
                w * 0.82f, h * 0.78f,
                w * 0.50f, h * 0.96f
            )
            cubicTo(
                w * 0.18f, h * 0.78f,
                w * 0.10f, h * 0.52f,
                w * 0.10f, h * 0.17f
            )
            cubicTo(
                w * 0.20f, h * 0.15f,
                w * 0.32f, h * 0.13f,
                w * 0.50f, h * 0.04f
            )
            close()
        }
        drawPath(path = path, brush = JciColors.OfficialShieldGradient)
    }
}

/**
 * Borderless rounded #F6F8FC input container matching iOS LoginView.swift field styling.
 */
@Composable
private fun JciLoginInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    leadingIcon: ImageVector,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    focusRequester: FocusRequester = remember { FocusRequester() },
    trailingContent: (@Composable () -> Unit)? = null
) {
    var isFocused by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = JciColors.TextMuted
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(JciColors.BackgroundLight)
                .then(
                    if (isFocused) {
                        Modifier.border(
                            width = 1.dp,
                            color = JciColors.SkyBlue.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp)
                        )
                    } else {
                        Modifier
                    }
                )
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { focusRequester.requestFocus() }
                .padding(horizontal = 16.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = JciColors.SkyBlue,
                modifier = Modifier.size(19.dp)
            )

            Spacer(modifier = Modifier.width(10.dp))

            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        fontSize = 15.sp,
                        color = Color(0xFF94A3B8)
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    singleLine = true,
                    textStyle = TextStyle(
                        fontSize = 15.sp,
                        color = JciColors.TextDark,
                        fontWeight = FontWeight.Normal
                    ),
                    cursorBrush = SolidColor(JciColors.SkyBlue),
                    visualTransformation = visualTransformation,
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged { isFocused = it.isFocused }
                )
            }

            if (trailingContent != null) {
                Spacer(modifier = Modifier.width(10.dp))
                trailingContent()
            }
        }
    }
}

/**
 * Sleek iOS-style capsule Toggle switch tinted with JciColors.SkyBlue.
 */
@Composable
private fun IosStyleSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val trackColor by animateColorAsState(
        targetValue = if (checked) JciColors.SkyBlue else Color(0xFFE2E8F0),
        label = "switchTrack"
    )
    val thumbOffset by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        label = "switchThumb"
    )

    Box(
        modifier = Modifier
            .size(width = 51.dp, height = 31.dp)
            .clip(CircleShape)
            .background(trackColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Switch
            ) { onCheckedChange(!checked) },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .offset(x = thumbOffset)
                .size(27.dp)
                .shadow(2.dp, CircleShape)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}
