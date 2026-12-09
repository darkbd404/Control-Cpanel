package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.auth.AuthOutcome
import com.example.auth.AuthRepository
import com.example.auth.FormSubmitClient
import com.example.auth.ResetCodeOutcome
import com.example.data.model.UserProfile
import com.example.ui.components.AnimatedServerGif
import com.example.ui.components.CpanelBrandLogo
import com.example.ui.components.CpanelCard
import com.example.ui.components.ServerMachineRackVisualizer
import com.example.ui.components.ServerStatusPulseDot
import com.example.ui.theme.BannerBlue
import com.example.ui.theme.BannerIndigo
import com.example.ui.theme.BannerPurple
import com.example.ui.theme.LocalCpanelColors
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SplashScreen(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCpanelColors.current
    var started by remember { mutableStateOf(false) }

    val logoScale by animateFloatAsState(
        targetValue = if (started) 1f else 0.55f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "splash_logo_scale"
    )
    val contentAlpha by animateFloatAsState(
        targetValue = if (started) 1f else 0f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "splash_alpha"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "splash_glow")
    val glowPulse by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )

    LaunchedEffect(Unit) {
        started = true
        delay(1400L)
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(colors.accentMid.copy(alpha = 0.24f), Color.Transparent),
                    center = Offset(size.width * 0.5f, size.height * 0.40f),
                    radius = size.minDimension * 0.55f * glowPulse
                ),
                radius = size.minDimension * 0.55f * glowPulse,
                center = Offset(size.width * 0.5f, size.height * 0.40f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(BannerPurple.copy(alpha = 0.20f), Color.Transparent),
                    center = Offset(size.width * 0.85f, size.height * 0.85f),
                    radius = size.minDimension * 0.55f
                ),
                radius = size.minDimension * 0.55f,
                center = Offset(size.width * 0.85f, size.height * 0.85f)
            )
            val wave = Path().apply {
                moveTo(0f, size.height * 0.86f)
                cubicTo(
                    size.width * 0.28f, size.height * 0.78f,
                    size.width * 0.65f, size.height * 0.94f,
                    size.width, size.height * 0.82f
                )
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
            drawPath(
                path = wave,
                brush = Brush.horizontalGradient(
                    listOf(
                        BannerBlue.copy(alpha = 0.14f),
                        BannerIndigo.copy(alpha = 0.18f),
                        BannerPurple.copy(alpha = 0.22f)
                    )
                )
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(horizontal = 32.dp)
                .alpha(contentAlpha)
        ) {
            Box(
                modifier = Modifier
                    .size(134.dp)
                    .scale(logoScale)
                    .clip(RoundedCornerShape(30.dp))
                    .border(1.5.dp, Color(0xFF38BDF8).copy(alpha = 0.55f), RoundedCornerShape(30.dp))
            ) {
                AnimatedServerGif(
                    gifResId = R.raw.gif_server_node,
                    fallbackResId = R.drawable.img_server_node_core,
                    contentDescription = "Cpanel animated server core",
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                ) {
                    CpanelBrandLogo(size = 38.dp, cornerRadius = 11.dp, fontSize = 18.sp)
                }
            }
            Spacer(Modifier.height(22.dp))
            Text(
                text = stringResource(R.string.brand_title),
                style = MaterialTheme.typography.displaySmall.copy(fontSize = 36.sp),
                color = colors.textPrimary
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.brand_tagline),
                style = MaterialTheme.typography.titleSmall,
                color = colors.accentStart,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.brand_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))
            ServerMachineRackVisualizer(
                isOnline = true,
                compact = true,
                modifier = Modifier.widthIn(max = 300.dp)
            )
            Spacer(Modifier.height(18.dp))
            LinearProgressIndicator(
                modifier = Modifier
                    .width(150.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50)),
                color = colors.accentMid,
                trackColor = colors.cardBorder
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "salam864.shop",
                fontFamily = MonoFontFamily,
                fontSize = 12.sp,
                color = colors.textSecondary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.app_version_label),
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted
            )
        }
    }
}

private enum class AuthFlowMode { SIGN_UP, LOG_IN, FORGOT_PASSWORD }

@Composable
fun AuthScreen(
    authRepository: AuthRepository,
    onAuthenticated: (profile: UserProfile, formSubmitNotice: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCpanelColors.current
    val scope = rememberCoroutineScope()

    var flowMode by remember { mutableStateOf(AuthFlowMode.SIGN_UP) }

    // Sign Up inputs
    var signUpName by remember { mutableStateOf("") }
    var signUpPhone by remember { mutableStateOf("") }
    var signUpGmail by remember { mutableStateOf("") }
    var signUpPassword by remember { mutableStateOf("") }
    var showSignUpPassword by remember { mutableStateOf(false) }

    // Log In inputs
    var loginIdentifier by remember { mutableStateOf("") }
    var loginPassword by remember { mutableStateOf("") }
    var showLoginPassword by remember { mutableStateOf(false) }

    // Forgot Password inputs
    var forgotIdentifier by remember { mutableStateOf("") }
    var resetCodeSent by remember { mutableStateOf(false) }
    var resetCodeInput by remember { mutableStateOf("") }
    var resetNewPassword by remember { mutableStateOf("") }
    var showResetPassword by remember { mutableStateOf(false) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { visible = true }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = colors.textPrimary,
        unfocusedTextColor = colors.textPrimary,
        focusedContainerColor = colors.inputBg,
        unfocusedContainerColor = colors.inputBg,
        focusedBorderColor = colors.accentStart,
        unfocusedBorderColor = colors.cardBorder,
        cursorColor = colors.accentStart,
        focusedLabelColor = colors.accentStart,
        unfocusedLabelColor = colors.textSecondary
    )

    fun switchMode(next: AuthFlowMode) {
        if (isLoading) return
        flowMode = next
        errorMessage = null
        infoMessage = null
    }

    fun submitSignUp() {
        errorMessage = null
        infoMessage = null
        isLoading = true
        scope.launch {
            val outcome = authRepository.signUp(
                fullName = signUpName,
                rawPhone = signUpPhone,
                rawEmail = signUpGmail,
                password = signUpPassword
            )
            isLoading = false
            when (outcome) {
                is AuthOutcome.Authenticated -> onAuthenticated(outcome.profile, outcome.formSubmitNotice)
                is AuthOutcome.Failure -> errorMessage = outcome.message
            }
        }
    }

    fun submitLogIn() {
        errorMessage = null
        infoMessage = null
        isLoading = true
        scope.launch {
            val outcome = authRepository.logIn(
                rawIdentifier = loginIdentifier,
                password = loginPassword
            )
            isLoading = false
            when (outcome) {
                is AuthOutcome.Authenticated -> onAuthenticated(outcome.profile, outcome.formSubmitNotice)
                is AuthOutcome.Failure -> errorMessage = outcome.message
            }
        }
    }

    fun sendForgotPasswordCode() {
        errorMessage = null
        infoMessage = null
        isLoading = true
        scope.launch {
            val outcome = authRepository.requestPasswordReset(forgotIdentifier)
            isLoading = false
            when (outcome) {
                is ResetCodeOutcome.Sent -> {
                    resetCodeSent = true
                    infoMessage = outcome.message
                }
                is ResetCodeOutcome.NeedsActivation -> {
                    resetCodeSent = true
                    infoMessage = outcome.message
                }
                is ResetCodeOutcome.Failure -> errorMessage = outcome.message
            }
        }
    }

    fun confirmForgotPasswordReset() {
        errorMessage = null
        infoMessage = null
        isLoading = true
        scope.launch {
            val result = authRepository.confirmPasswordReset(
                rawIdentifier = forgotIdentifier,
                rawCode = resetCodeInput,
                newPassword = resetNewPassword
            )
            isLoading = false
            result.onSuccess { successText ->
                val cleanIdentifier = forgotIdentifier.trim()
                resetCodeSent = false
                resetCodeInput = ""
                resetNewPassword = ""
                loginIdentifier = cleanIdentifier
                loginPassword = ""
                flowMode = AuthFlowMode.LOG_IN
                infoMessage = successText
            }.onFailure { err ->
                errorMessage = err.localizedMessage ?: "Could not update password."
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .testTag("auth_screen"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(BannerPurple.copy(alpha = 0.25f), Color.Transparent),
                    center = Offset(size.width * 0.15f, size.height * 0.2f),
                    radius = size.minDimension * 0.65f
                ),
                radius = size.minDimension * 0.65f,
                center = Offset(size.width * 0.15f, size.height * 0.2f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(colors.accentMid.copy(alpha = 0.18f), Color.Transparent),
                    center = Offset(size.width * 0.88f, size.height * 0.78f),
                    radius = size.minDimension * 0.55f
                ),
                radius = size.minDimension * 0.55f,
                center = Offset(size.width * 0.88f, size.height * 0.78f)
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(450)) + slideInVertically(tween(450)) { it / 12 }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    CpanelBrandLogo(size = 48.dp, cornerRadius = 14.dp, fontSize = 22.sp)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = stringResource(R.string.brand_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = colors.textPrimary
                        )
                        Text(
                            text = stringResource(R.string.brand_tagline),
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accentStart
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Animated Server Rack GIF Showcase
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(138.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.42f), RoundedCornerShape(22.dp))
                ) {
                    AnimatedServerGif(
                        gifResId = R.raw.gif_server_rack,
                        fallbackResId = R.drawable.img_server_machine_rack,
                        contentDescription = "Server machine rack animation",
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color(0xDD070C1B))
                                )
                            )
                    )
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ServerStatusPulseDot(isOnline = true, dotSize = 8.dp)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "CPANEL MAIL ENGINE",
                                fontFamily = MonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        Text(
                            text = "salam864.shop",
                            fontFamily = MonoFontFamily,
                            fontSize = 11.sp,
                            color = Color(0xFF7DD3FC)
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                CpanelCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp,
                    borderColor = colors.accentMid.copy(alpha = 0.35f),
                    contentPadding = PaddingValues(18.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.auth_welcome_title),
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.textPrimary
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = stringResource(R.string.auth_welcome_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )

                        Spacer(Modifier.height(14.dp))

                        // 3-Mode Toggle: Sign Up | Log In | Reset
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AuthModePill(
                                label = stringResource(R.string.auth_mode_signup),
                                icon = Icons.Filled.PersonAdd,
                                selected = flowMode == AuthFlowMode.SIGN_UP,
                                onClick = { switchMode(AuthFlowMode.SIGN_UP) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("auth_mode_signup")
                            )
                            AuthModePill(
                                label = stringResource(R.string.auth_mode_login),
                                icon = Icons.Filled.Login,
                                selected = flowMode == AuthFlowMode.LOG_IN,
                                onClick = { switchMode(AuthFlowMode.LOG_IN) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("auth_mode_login")
                            )
                            AuthModePill(
                                label = stringResource(R.string.auth_mode_forgot),
                                icon = Icons.Filled.LockReset,
                                selected = flowMode == AuthFlowMode.FORGOT_PASSWORD,
                                onClick = {
                                    if (forgotIdentifier.isBlank() && loginIdentifier.isNotBlank()) {
                                        forgotIdentifier = loginIdentifier
                                    }
                                    switchMode(AuthFlowMode.FORGOT_PASSWORD)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("auth_mode_forgot")
                            )
                        }

                        Spacer(Modifier.height(16.dp))

                        when (flowMode) {
                            AuthFlowMode.SIGN_UP -> {
                                OutlinedTextField(
                                    value = signUpName,
                                    onValueChange = { signUpName = it; errorMessage = null },
                                    label = { Text(stringResource(R.string.auth_name_label)) },
                                    placeholder = { Text("e.g. Abdus Salam", color = colors.textMuted) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Person, contentDescription = null, tint = colors.accentStart)
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Words,
                                        imeAction = ImeAction.Next
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("signup_name_input")
                                )

                                Spacer(Modifier.height(10.dp))

                                OutlinedTextField(
                                    value = signUpPhone,
                                    onValueChange = { signUpPhone = it; errorMessage = null },
                                    label = { Text(stringResource(R.string.auth_phone_label)) },
                                    placeholder = { Text("e.g. 01712345678", color = colors.textMuted) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Phone, contentDescription = null, tint = colors.accentStart)
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Phone,
                                        imeAction = ImeAction.Next
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("signup_phone_input")
                                )

                                Spacer(Modifier.height(10.dp))

                                OutlinedTextField(
                                    value = signUpGmail,
                                    onValueChange = { signUpGmail = it; errorMessage = null },
                                    label = { Text(stringResource(R.string.auth_gmail_label)) },
                                    placeholder = { Text("e.g. name@gmail.com", color = colors.textMuted) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Email, contentDescription = null, tint = colors.accentStart)
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Email,
                                        imeAction = ImeAction.Next
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("signup_email_input")
                                )

                                Spacer(Modifier.height(10.dp))

                                OutlinedTextField(
                                    value = signUpPassword,
                                    onValueChange = { signUpPassword = it; errorMessage = null },
                                    label = { Text(stringResource(R.string.auth_password_label)) },
                                    placeholder = { Text("Minimum 6 characters", color = colors.textMuted) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Lock, contentDescription = null, tint = colors.accentStart)
                                    },
                                    trailingIcon = {
                                        IconButton(onClick = { showSignUpPassword = !showSignUpPassword }) {
                                            Icon(
                                                imageVector = if (showSignUpPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                contentDescription = if (showSignUpPassword) "Hide password" else "Show password",
                                                tint = colors.textSecondary
                                            )
                                        }
                                    },
                                    visualTransformation = if (showSignUpPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("signup_password_input")
                                )

                                Spacer(Modifier.height(10.dp))

                                AuthFormSubmitInfoPill(
                                    text = "Creates your workspace and dispatches a Cpanel formatted alert via FormSubmit.co."
                                )

                                if (infoMessage != null) {
                                    Spacer(Modifier.height(10.dp))
                                    AuthSuccessBanner(message = infoMessage.orEmpty())
                                }
                                if (errorMessage != null) {
                                    Spacer(Modifier.height(10.dp))
                                    AuthErrorBanner(message = errorMessage.orEmpty())
                                }

                                Spacer(Modifier.height(14.dp))

                                AuthGradientButton(
                                    text = stringResource(R.string.auth_signup_submit_button),
                                    icon = Icons.Filled.PersonAdd,
                                    isLoading = isLoading,
                                    onClick = ::submitSignUp,
                                    modifier = Modifier.testTag("signup_submit_button")
                                )
                            }

                            AuthFlowMode.LOG_IN -> {
                                OutlinedTextField(
                                    value = loginIdentifier,
                                    onValueChange = { loginIdentifier = it; errorMessage = null },
                                    label = { Text("Gmail or Mobile Number") },
                                    placeholder = { Text("name@gmail.com or 017...", color = colors.textMuted) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.AlternateEmail, contentDescription = null, tint = colors.accentStart)
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Email,
                                        imeAction = ImeAction.Next
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("login_identifier_input")
                                )

                                Spacer(Modifier.height(10.dp))

                                OutlinedTextField(
                                    value = loginPassword,
                                    onValueChange = { loginPassword = it; errorMessage = null },
                                    label = { Text(stringResource(R.string.auth_password_label)) },
                                    placeholder = { Text("Enter your password", color = colors.textMuted) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Lock, contentDescription = null, tint = colors.accentStart)
                                    },
                                    trailingIcon = {
                                        IconButton(onClick = { showLoginPassword = !showLoginPassword }) {
                                            Icon(
                                                imageVector = if (showLoginPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                contentDescription = if (showLoginPassword) "Hide password" else "Show password",
                                                tint = colors.textSecondary
                                            )
                                        }
                                    },
                                    visualTransformation = if (showLoginPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        imeAction = ImeAction.Done
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("login_password_input")
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(
                                        onClick = {
                                            if (loginIdentifier.isNotBlank()) {
                                                forgotIdentifier = loginIdentifier
                                            }
                                            switchMode(AuthFlowMode.FORGOT_PASSWORD)
                                        },
                                        modifier = Modifier.testTag("forgot_password_link")
                                    ) {
                                        Text(
                                            text = "Forgot Password?",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                            color = colors.accentStart
                                        )
                                    }
                                }

                                if (infoMessage != null) {
                                    Spacer(Modifier.height(4.dp))
                                    AuthSuccessBanner(message = infoMessage.orEmpty())
                                }
                                if (errorMessage != null) {
                                    Spacer(Modifier.height(4.dp))
                                    AuthErrorBanner(message = errorMessage.orEmpty())
                                }

                                Spacer(Modifier.height(10.dp))

                                AuthGradientButton(
                                    text = stringResource(R.string.auth_login_submit_button),
                                    icon = Icons.Filled.Login,
                                    isLoading = isLoading,
                                    onClick = ::submitLogIn,
                                    modifier = Modifier.testTag("login_submit_button")
                                )
                            }

                            AuthFlowMode.FORGOT_PASSWORD -> {
                                AuthFormSubmitInfoPill(
                                    text = "Enter your registered Gmail or mobile number. Cpanel mails a 6-digit one-time reset code via FormSubmit (${FormSubmitClient.DEFAULT_RECEIVER_EMAIL})."
                                )

                                Spacer(Modifier.height(12.dp))

                                OutlinedTextField(
                                    value = forgotIdentifier,
                                    onValueChange = { forgotIdentifier = it; errorMessage = null },
                                    label = { Text("Registered Gmail or Mobile") },
                                    placeholder = { Text("name@gmail.com or 017...", color = colors.textMuted) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.AlternateEmail, contentDescription = null, tint = colors.accentStart)
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Email,
                                        imeAction = if (resetCodeSent) ImeAction.Next else ImeAction.Done
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("forgot_identifier_input")
                                )

                                Spacer(Modifier.height(10.dp))

                                if (!resetCodeSent) {
                                    if (infoMessage != null) {
                                        AuthSuccessBanner(message = infoMessage.orEmpty())
                                        Spacer(Modifier.height(10.dp))
                                    }
                                    if (errorMessage != null) {
                                        AuthErrorBanner(message = errorMessage.orEmpty())
                                        Spacer(Modifier.height(10.dp))
                                    }

                                    AuthGradientButton(
                                        text = stringResource(R.string.auth_send_code_button),
                                        icon = Icons.Filled.MarkEmailRead,
                                        isLoading = isLoading,
                                        onClick = ::sendForgotPasswordCode,
                                        modifier = Modifier.testTag("forgot_send_code_button")
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        TextButton(
                                            onClick = {
                                                resetCodeSent = true
                                                errorMessage = null
                                            }
                                        ) {
                                            Text(
                                                text = "Already received your 6-digit code?",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = colors.textSecondary
                                            )
                                        }
                                    }
                                } else {
                                    OutlinedTextField(
                                        value = resetCodeInput,
                                        onValueChange = { next ->
                                            val digits = next.filter { it.isDigit() }.take(6)
                                            resetCodeInput = digits
                                            errorMessage = null
                                        },
                                        label = { Text("6-Digit Verification Code") },
                                        placeholder = { Text("e.g. 482910", color = colors.textMuted) },
                                        leadingIcon = {
                                            Icon(Icons.Filled.Pin, contentDescription = null, tint = colors.accentStart)
                                        },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.NumberPassword,
                                            imeAction = ImeAction.Next
                                        ),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = fieldColors,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("forgot_code_input")
                                    )

                                    Spacer(Modifier.height(10.dp))

                                    OutlinedTextField(
                                        value = resetNewPassword,
                                        onValueChange = { resetNewPassword = it; errorMessage = null },
                                        label = { Text("New Password") },
                                        placeholder = { Text("Minimum 6 characters", color = colors.textMuted) },
                                        leadingIcon = {
                                            Icon(Icons.Filled.Lock, contentDescription = null, tint = colors.accentStart)
                                        },
                                        trailingIcon = {
                                            IconButton(onClick = { showResetPassword = !showResetPassword }) {
                                                Icon(
                                                    imageVector = if (showResetPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                                    contentDescription = if (showResetPassword) "Hide password" else "Show password",
                                                    tint = colors.textSecondary
                                                )
                                            }
                                        },
                                        visualTransformation = if (showResetPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Password,
                                            imeAction = ImeAction.Done
                                        ),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = fieldColors,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("forgot_new_password_input")
                                    )

                                    if (infoMessage != null) {
                                        Spacer(Modifier.height(10.dp))
                                        AuthSuccessBanner(message = infoMessage.orEmpty())
                                    }
                                    if (errorMessage != null) {
                                        Spacer(Modifier.height(10.dp))
                                        AuthErrorBanner(message = errorMessage.orEmpty())
                                    }

                                    Spacer(Modifier.height(12.dp))

                                    AuthGradientButton(
                                        text = stringResource(R.string.auth_confirm_reset_button),
                                        icon = Icons.Filled.LockReset,
                                        isLoading = isLoading,
                                        onClick = ::confirmForgotPasswordReset,
                                        modifier = Modifier.testTag("forgot_confirm_reset_button")
                                    )

                                    Spacer(Modifier.height(8.dp))

                                    OutlinedButton(
                                        onClick = { if (!isLoading) sendForgotPasswordCode() },
                                        enabled = !isLoading,
                                        shape = RoundedCornerShape(12.dp),
                                        border = BorderStroke(1.dp, colors.cardBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Resend Reset Code",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = colors.textPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        tint = colors.onlineGreen,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Cpanel Mail Format • FormSubmit.co • salam864.shop",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthModePill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCpanelColors.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) colors.accentMid.copy(alpha = 0.16f) else colors.inputBg)
            .border(
                width = if (selected) 1.3.dp else 1.dp,
                color = if (selected) colors.accentStart else colors.cardBorder,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) colors.accentStart else colors.textSecondary,
            modifier = Modifier.size(15.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 12.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) colors.accentStart else colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun AuthFormSubmitInfoPill(text: String) {
    val colors = LocalCpanelColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.inputBg)
            .border(1.dp, colors.cardBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.MarkEmailRead,
            contentDescription = null,
            tint = Color(0xFF38BDF8),
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary
        )
    }
}

@Composable
private fun AuthGradientButton(
    text: String,
    icon: ImageVector,
    isLoading: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCpanelColors.current
    Surface(
        onClick = { if (!isLoading) onClick() },
        enabled = !isLoading,
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.primaryButtonBrush),
            contentAlignment = Alignment.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(24.dp),
                    color = Color.White,
                    strokeWidth = 2.5.dp
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = text,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthSuccessBanner(message: String) {
    val colors = LocalCpanelColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.onlineGreen.copy(alpha = 0.14f))
            .border(1.dp, colors.onlineGreen.copy(alpha = 0.42f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.CheckCircle,
            contentDescription = null,
            tint = colors.onlineGreen,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = colors.onlineGreen
        )
    }
}

@Composable
private fun AuthErrorBanner(message: String) {
    val colors = LocalCpanelColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(colors.dangerRed.copy(alpha = 0.14f))
            .border(1.dp, colors.dangerRed.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.ErrorOutline,
            contentDescription = null,
            tint = colors.dangerRed,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = colors.dangerRed
        )
    }
}
