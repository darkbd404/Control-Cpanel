package com.example.ui.screens

import android.util.Patterns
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.PhoneFormatResult
import com.example.auth.PhoneNumberFormatter
import com.example.auth.attemptAutoSignIn
import com.example.auth.onGoogleSignInClicked
import com.example.auth.sendPhoneOtp
import com.example.auth.supportedCountryDialCodes
import com.example.auth.verifyOtpCode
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
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.delay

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
        delay(1500L)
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

private enum class AuthMethodTab { GMAIL, MOBILE }
private enum class AuthFlowMode { SIGN_UP, LOG_IN }

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCpanelColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var activeMethod by remember { mutableStateOf(AuthMethodTab.GMAIL) }
    var flowMode by remember { mutableStateOf(AuthFlowMode.SIGN_UP) }

    // Gmail fields
    var gmailNameInput by remember { mutableStateOf("") }
    var gmailInput by remember { mutableStateOf("") }

    // Mobile OTP fields
    var selectedDialCode by remember { mutableStateOf("+880") }
    var phoneNameInput by remember { mutableStateOf("") }
    var phoneInput by remember { mutableStateOf("") }
    var otpInput by remember { mutableStateOf("") }

    var sentPhoneE164 by remember { mutableStateOf<String?>(null) }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var resendSecondsLeft by remember { mutableIntStateOf(0) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var visible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        visible = true
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope
        )
    }

    LaunchedEffect(resendSecondsLeft) {
        if (resendSecondsLeft > 0) {
            delay(1000L)
            resendSecondsLeft -= 1
        }
    }

    val previewFormatted = remember(selectedDialCode, phoneInput) {
        PhoneNumberFormatter.normalizeAndValidate(selectedDialCode, phoneInput)
    }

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

    fun triggerGmailSignUp() {
        val cleanName = gmailNameInput.trim()
        val cleanEmail = gmailInput.trim()
        if (cleanName.isEmpty()) {
            errorMessage = "Please enter your name for Gmail sign-up."
            return
        }
        if (cleanEmail.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(cleanEmail).matches()) {
            errorMessage = "Please enter a valid Gmail address (e.g. name@gmail.com)."
            return
        }
        errorMessage = null
        isLoading = true
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            preferredDisplayName = cleanName,
            expectedEmailHint = cleanEmail,
            onAuthSuccess = {
                isLoading = false
                onAuthSuccess()
            },
            onAuthError = { msg ->
                isLoading = false
                errorMessage = msg
            },
            scope = scope,
            onAuthCancelled = {
                isLoading = false
            }
        )
    }

    fun triggerGmailLogin() {
        errorMessage = null
        isLoading = true
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            preferredDisplayName = null,
            expectedEmailHint = null,
            onAuthSuccess = {
                isLoading = false
                onAuthSuccess()
            },
            onAuthError = { msg ->
                isLoading = false
                errorMessage = msg
            },
            scope = scope,
            onAuthCancelled = {
                isLoading = false
            }
        )
    }

    fun triggerSendOtp(useResendToken: Boolean) {
        if (!useResendToken && flowMode == AuthFlowMode.SIGN_UP && phoneNameInput.trim().isEmpty()) {
            errorMessage = "Please enter your name to sign up with your mobile number."
            return
        }
        val targetE164 = if (useResendToken && sentPhoneE164 != null) {
            sentPhoneE164!!
        } else {
            when (val res = PhoneNumberFormatter.normalizeAndValidate(selectedDialCode, phoneInput)) {
                is PhoneFormatResult.Invalid -> {
                    errorMessage = res.reason
                    return
                }
                is PhoneFormatResult.Valid -> res.e164Phone
            }
        }

        errorMessage = null
        isLoading = true
        sendPhoneOtp(
            context = context,
            e164Phone = targetE164,
            displayName = if (flowMode == AuthFlowMode.SIGN_UP) phoneNameInput else null,
            resendToken = if (useResendToken) resendToken else null,
            scope = scope,
            onCodeSent = { vId, token ->
                isLoading = false
                sentPhoneE164 = targetE164
                verificationId = vId
                resendToken = token
                resendSecondsLeft = 60
                otpInput = ""
            },
            onAutoSignedIn = {
                isLoading = false
                onAuthSuccess()
            },
            onError = { msg ->
                isLoading = false
                errorMessage = msg
            }
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.backgroundBrush)
            .statusBarsPadding()
            .navigationBarsPadding()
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
                    .padding(horizontal = 22.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    CpanelBrandLogo(size = 50.dp, cornerRadius = 14.dp, fontSize = 23.sp)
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
                        .height(142.dp)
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
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            ServerStatusPulseDot(isOnline = true, dotSize = 8.dp)
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "CLOUD CONTROL NODE",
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
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = stringResource(R.string.auth_welcome_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )

                        Spacer(Modifier.height(14.dp))

                        // 2 Sign-up / Login Method Selector Tabs: Gmail vs Mobile
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(colors.inputBg)
                                .border(1.dp, colors.cardBorder, RoundedCornerShape(14.dp))
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AuthMethodTabButton(
                                label = stringResource(R.string.auth_tab_gmail),
                                icon = Icons.Filled.Email,
                                selected = activeMethod == AuthMethodTab.GMAIL,
                                onClick = {
                                    if (!isLoading) {
                                        activeMethod = AuthMethodTab.GMAIL
                                        verificationId = null
                                        errorMessage = null
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("auth_tab_gmail")
                            )
                            AuthMethodTabButton(
                                label = stringResource(R.string.auth_tab_mobile),
                                icon = Icons.Filled.Phone,
                                selected = activeMethod == AuthMethodTab.MOBILE,
                                onClick = {
                                    if (!isLoading) {
                                        activeMethod = AuthMethodTab.MOBILE
                                        errorMessage = null
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("auth_tab_mobile")
                            )
                        }

                        Spacer(Modifier.height(10.dp))

                        // Sign Up vs Log In Mode Pills
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AuthModePill(
                                label = stringResource(R.string.auth_mode_signup),
                                icon = Icons.Filled.PersonAdd,
                                selected = flowMode == AuthFlowMode.SIGN_UP,
                                onClick = {
                                    if (!isLoading) {
                                        flowMode = AuthFlowMode.SIGN_UP
                                        verificationId = null
                                        errorMessage = null
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("auth_mode_signup")
                            )
                            AuthModePill(
                                label = stringResource(R.string.auth_mode_login),
                                icon = Icons.Filled.Login,
                                selected = flowMode == AuthFlowMode.LOG_IN,
                                onClick = {
                                    if (!isLoading) {
                                        flowMode = AuthFlowMode.LOG_IN
                                        verificationId = null
                                        errorMessage = null
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("auth_mode_login")
                            )
                        }

                        Spacer(Modifier.height(14.dp))

                        if (activeMethod == AuthMethodTab.GMAIL) {
                            // OPTION 1: GMAIL SIGN-UP (Name + Gmail -> Verified) / LOGIN (Gmail Only)
                            if (flowMode == AuthFlowMode.SIGN_UP) {
                                OutlinedTextField(
                                    value = gmailNameInput,
                                    onValueChange = {
                                        gmailNameInput = it
                                        errorMessage = null
                                    },
                                    label = { Text(stringResource(R.string.auth_name_label)) },
                                    placeholder = { Text("e.g. Abdus Salam", color = colors.textMuted) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Person, contentDescription = null, tint = colors.accentStart)
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("gmail_name_input")
                                )

                                Spacer(Modifier.height(10.dp))

                                OutlinedTextField(
                                    value = gmailInput,
                                    onValueChange = {
                                        gmailInput = it
                                        errorMessage = null
                                    },
                                    label = { Text(stringResource(R.string.auth_gmail_label)) },
                                    placeholder = { Text("name@gmail.com", color = colors.textMuted) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Email, contentDescription = null, tint = colors.accentStart)
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Email,
                                        imeAction = ImeAction.Done
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("gmail_email_input")
                                )

                                Spacer(Modifier.height(8.dp))

                                Text(
                                    text = "After Google verification, you can log in anytime using only your verified Gmail.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )

                                if (errorMessage != null) {
                                    Spacer(Modifier.height(10.dp))
                                    AuthErrorBanner(errorMessage.orEmpty())
                                }

                                Spacer(Modifier.height(14.dp))

                                AuthGradientButton(
                                    text = stringResource(R.string.auth_gmail_signup_button),
                                    icon = Icons.Filled.VerifiedUser,
                                    isLoading = isLoading,
                                    onClick = { triggerGmailSignUp() },
                                    modifier = Modifier.testTag("gmail_signup_button")
                                )
                            } else {
                                // GMAIL LOG IN (Gmail only)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.inputBg)
                                        .border(1.dp, colors.cardBorder, RoundedCornerShape(14.dp))
                                        .padding(14.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Filled.VerifiedUser,
                                            contentDescription = null,
                                            tint = colors.onlineGreen,
                                            modifier = Modifier.size(22.dp)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = "Verified Gmail Login",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = colors.textPrimary
                                            )
                                            Text(
                                                text = "Already signed up? Tap below to log in instantly with your Gmail account only.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.textSecondary
                                            )
                                        }
                                    }
                                }

                                if (errorMessage != null) {
                                    Spacer(Modifier.height(12.dp))
                                    AuthErrorBanner(errorMessage.orEmpty())
                                }

                                Spacer(Modifier.height(16.dp))

                                AuthGradientButton(
                                    text = stringResource(R.string.auth_gmail_login_button),
                                    icon = Icons.Filled.Email,
                                    isLoading = isLoading,
                                    onClick = { triggerGmailLogin() },
                                    modifier = Modifier.testTag("gmail_login_button")
                                )
                            }
                        } else {
                            // OPTION 2: MOBILE SIGN-UP (Name + Number -> OTP) / LOGIN (Number Only -> OTP)
                            val activeVerificationId = verificationId
                            if (activeVerificationId == null) {
                                if (flowMode == AuthFlowMode.SIGN_UP) {
                                    OutlinedTextField(
                                        value = phoneNameInput,
                                        onValueChange = {
                                            phoneNameInput = it
                                            errorMessage = null
                                        },
                                        label = { Text(stringResource(R.string.auth_name_label)) },
                                        placeholder = { Text("e.g. Abdus Salam", color = colors.textMuted) },
                                        leadingIcon = {
                                            Icon(Icons.Filled.Person, contentDescription = null, tint = colors.accentStart)
                                        },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                        shape = RoundedCornerShape(14.dp),
                                        colors = fieldColors,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("phone_name_input")
                                    )

                                    Spacer(Modifier.height(12.dp))
                                } else {
                                    Text(
                                        text = "Already verified? Enter your mobile number only to receive a login OTP.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary
                                    )
                                    Spacer(Modifier.height(10.dp))
                                }

                                Text(
                                    text = "Country Code",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textSecondary
                                )
                                Spacer(Modifier.height(6.dp))

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    supportedCountryDialCodes.forEach { option ->
                                        val selected = selectedDialCode == option.code
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(
                                                    if (selected) colors.accentMid.copy(alpha = 0.22f)
                                                    else colors.inputBg
                                                )
                                                .border(
                                                    width = if (selected) 1.4.dp else 1.dp,
                                                    color = if (selected) colors.accentStart else colors.cardBorder,
                                                    shape = RoundedCornerShape(12.dp)
                                                )
                                                .clickable {
                                                    selectedDialCode = option.code
                                                    errorMessage = null
                                                }
                                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                text = option.label,
                                                fontFamily = MonoFontFamily,
                                                fontSize = 12.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                color = if (selected) colors.accentStart else colors.textPrimary
                                            )
                                        }
                                    }
                                }

                                Spacer(Modifier.height(12.dp))

                                OutlinedTextField(
                                    value = phoneInput,
                                    onValueChange = { next ->
                                        phoneInput = next.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }
                                        errorMessage = null
                                    },
                                    label = { Text(stringResource(R.string.auth_phone_label)) },
                                    placeholder = {
                                        Text(
                                            text = if (selectedDialCode == "+880") "017XXXXXXXX" else "Enter mobile number",
                                            color = colors.textMuted
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Phone, contentDescription = null, tint = colors.accentStart)
                                    },
                                    prefix = {
                                        if (!phoneInput.trim().startsWith("+")) {
                                            Text(
                                                text = "$selectedDialCode ",
                                                fontFamily = MonoFontFamily,
                                                color = colors.accentStart,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Phone,
                                        imeAction = ImeAction.Done
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("phone_number_input")
                                )

                                if (previewFormatted is PhoneFormatResult.Valid) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "SMS OTP target: ${previewFormatted.e164Phone}",
                                        fontFamily = MonoFontFamily,
                                        fontSize = 11.5.sp,
                                        color = colors.onlineGreen
                                    )
                                }

                                if (errorMessage != null) {
                                    Spacer(Modifier.height(12.dp))
                                    AuthErrorBanner(errorMessage.orEmpty())
                                }

                                Spacer(Modifier.height(16.dp))

                                AuthGradientButton(
                                    text = stringResource(R.string.auth_send_otp_button),
                                    icon = Icons.Filled.Sms,
                                    isLoading = isLoading,
                                    onClick = { triggerSendOtp(useResendToken = false) },
                                    modifier = Modifier.testTag("phone_send_otp_button")
                                )
                            } else {
                                // STEP 2: Verify 6-Digit SMS OTP
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Verify OTP Code",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = colors.textPrimary
                                    )
                                    TextButton(
                                        onClick = {
                                            if (!isLoading) {
                                                verificationId = null
                                                otpInput = ""
                                                errorMessage = null
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = "Change number",
                                            tint = colors.accentStart,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text("Change", color = colors.accentStart, fontWeight = FontWeight.SemiBold)
                                    }
                                }

                                Text(
                                    text = "Sent via SMS to ${sentPhoneE164.orEmpty()}",
                                    fontFamily = MonoFontFamily,
                                    fontSize = 12.sp,
                                    color = Color(0xFF7DD3FC)
                                )

                                Spacer(Modifier.height(14.dp))

                                OutlinedTextField(
                                    value = otpInput,
                                    onValueChange = { next ->
                                        otpInput = next.filter { it.isDigit() }.take(6)
                                        errorMessage = null
                                    },
                                    label = { Text(stringResource(R.string.auth_otp_label)) },
                                    placeholder = { Text("123456", color = colors.textMuted) },
                                    leadingIcon = {
                                        Icon(Icons.Filled.Sms, contentDescription = null, tint = colors.accentStart)
                                    },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number,
                                        imeAction = ImeAction.Done
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("phone_otp_input")
                                )

                                if (errorMessage != null) {
                                    Spacer(Modifier.height(12.dp))
                                    AuthErrorBanner(errorMessage.orEmpty())
                                }

                                Spacer(Modifier.height(16.dp))

                                AuthGradientButton(
                                    text = stringResource(R.string.auth_verify_otp_button),
                                    icon = Icons.Filled.VerifiedUser,
                                    isLoading = isLoading,
                                    onClick = {
                                        errorMessage = null
                                        isLoading = true
                                        verifyOtpCode(
                                            verificationId = activeVerificationId,
                                            otpCode = otpInput,
                                            displayName = if (flowMode == AuthFlowMode.SIGN_UP) phoneNameInput else null,
                                            scope = scope,
                                            onSuccess = {
                                                isLoading = false
                                                onAuthSuccess()
                                            },
                                            onError = { msg ->
                                                isLoading = false
                                                errorMessage = msg
                                            }
                                        )
                                    },
                                    modifier = Modifier.testTag("phone_verify_otp_button")
                                )

                                Spacer(Modifier.height(8.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (resendSecondsLeft > 0) {
                                        Text(
                                            text = "Resend OTP available in ${resendSecondsLeft}s",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.textMuted
                                        )
                                    } else {
                                        TextButton(
                                            onClick = { if (!isLoading) triggerSendOtp(useResendToken = true) },
                                            modifier = Modifier.testTag("phone_resend_otp_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Refresh,
                                                contentDescription = null,
                                                tint = colors.accentStart,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                text = stringResource(R.string.auth_resend_otp),
                                                color = colors.accentStart,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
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
                        text = "One App. All Websites. One Control Panel.",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthMethodTabButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalCpanelColors.current
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .background(
                if (selected) colors.primaryButtonBrush
                else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 8.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) Color.White else colors.textSecondary,
            modifier = Modifier.size(17.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) Color.White else colors.textSecondary
        )
    }
}

@Composable
private fun AuthModePill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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
            .padding(vertical = 8.dp, horizontal = 10.dp),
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
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected) colors.accentStart else colors.textSecondary
        )
    }
}

@Composable
private fun AuthGradientButton(
    text: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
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

