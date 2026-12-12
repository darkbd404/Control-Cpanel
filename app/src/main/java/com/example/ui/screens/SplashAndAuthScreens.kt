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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.auth.AuthOutcome
import com.example.auth.AuthRepository
import com.example.auth.DevicePasskeyAvailability
import com.example.auth.PasskeyBiometricHelper
import com.example.auth.PasskeyBiometricHelper.findFragmentActivity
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
        delay(1200L)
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

@Composable
fun AuthScreen(
    authRepository: AuthRepository,
    onAuthenticated: (profile: UserProfile, notice: String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val colors = LocalCpanelColors.current
    val scope = rememberCoroutineScope()

    val isConfigured = remember { authRepository.isPasskeySetupComplete() }
    val hasBackupPin = remember { authRepository.hasFallbackPin() }
    val credentialId = remember { authRepository.getPasskeyCredentialId() }
    var availability by remember { mutableStateOf(PasskeyBiometricHelper.checkAvailability(context)) }

    var ownerLabel by remember {
        mutableStateOf(
            if (isConfigured) authRepository.getPasskeyOwnerName() else "Cpanel Admin"
        )
    }
    var passkeyPinInput by remember { mutableStateOf("") }
    var showPinInput by remember { mutableStateOf(false) }
    var showBackupPinSetup by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var visible by remember { mutableStateOf(false) }
    var autoPromptTriggered by remember { mutableStateOf(false) }

    val pulseTransition = rememberInfiniteTransition(label = "fp_pulse")
    val fpRingScale by pulseTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(1350, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "fp_ring_scale"
    )

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                availability = PasskeyBiometricHelper.checkAvailability(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    fun triggerBiometricPasskey(isSetupFlow: Boolean) {
        if (isLoading) return
        errorMessage = null
        infoMessage = null

        val activity = context.findFragmentActivity()
        if (activity == null) {
            errorMessage = "Unable to access biometric host window. Use Passkey PIN below."
            return
        }
        if (availability != DevicePasskeyAvailability.READY) {
            errorMessage = "Fingerprint or screen lock is not enrolled yet. Enroll in Settings or use a Passkey PIN."
            return
        }

        val title = if (isSetupFlow) {
            "Setup Cpanel Passkey"
        } else {
            "Passkey & Fingerprint Login"
        }
        val subtitle = if (isSetupFlow) {
            "Touch fingerprint sensor or verify device lock to activate your Passkey"
        } else {
            "Verify fingerprint or device Passkey to unlock ${authRepository.getPasskeyOwnerName()}"
        }

        isLoading = true
        PasskeyBiometricHelper.launchPrompt(
            activity = activity,
            title = title,
            subtitle = subtitle,
            onSuccess = {
                scope.launch {
                    val outcome = if (isSetupFlow) {
                        authRepository.completeFirstTimePasskeySetup(
                            rawOwnerName = ownerLabel,
                            biometricVerified = true,
                            fallbackPin = passkeyPinInput.takeIf { showBackupPinSetup && it.isNotBlank() }
                        )
                    } else {
                        authRepository.unlockWithBiometricPasskey()
                    }
                    isLoading = false
                    when (outcome) {
                        is AuthOutcome.Authenticated -> onAuthenticated(outcome.profile, outcome.notice)
                        is AuthOutcome.Failure -> errorMessage = outcome.message
                    }
                }
            },
            onError = { err ->
                isLoading = false
                errorMessage = err
            },
            onCancelled = {
                isLoading = false
                infoMessage = "Tap the Fingerprint button anytime to unlock."
            }
        )
    }

    fun submitPinSetupOrUnlock() {
        if (isLoading) return
        errorMessage = null
        infoMessage = null
        isLoading = true
        scope.launch {
            val outcome = if (!isConfigured) {
                authRepository.completeFirstTimePasskeySetup(
                    rawOwnerName = ownerLabel,
                    biometricVerified = false,
                    fallbackPin = passkeyPinInput
                )
            } else {
                authRepository.unlockWithFallbackPin(passkeyPinInput)
            }
            isLoading = false
            when (outcome) {
                is AuthOutcome.Authenticated -> onAuthenticated(outcome.profile, outcome.notice)
                is AuthOutcome.Failure -> errorMessage = outcome.message
            }
        }
    }

    LaunchedEffect(Unit) {
        visible = true
    }

    LaunchedEffect(isConfigured, availability) {
        if (isConfigured && availability == DevicePasskeyAvailability.READY && !autoPromptTriggered) {
            autoPromptTriggered = true
            delay(250L)
            triggerBiometricPasskey(isSetupFlow = false)
        }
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
                        .height(132.dp)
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
                                text = "PASSKEY & BIOMETRIC VAULT",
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
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Interactive Fingerprint / Passkey Ring Hero
                        Surface(
                            onClick = {
                                if (availability == DevicePasskeyAvailability.READY) {
                                    triggerBiometricPasskey(isSetupFlow = !isConfigured)
                                }
                            },
                            shape = CircleShape,
                            color = colors.accentMid.copy(alpha = 0.14f),
                            border = BorderStroke(1.8.dp, colors.accentStart.copy(alpha = 0.65f)),
                            modifier = Modifier
                                .size(84.dp)
                                .scale(fpRingScale)
                                .testTag("passkey_fingerprint_hero")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Fingerprint,
                                    contentDescription = "Passkey Fingerprint",
                                    tint = colors.accentStart,
                                    modifier = Modifier.size(46.dp)
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        Text(
                            text = stringResource(
                                if (!isConfigured) R.string.auth_setup_title else R.string.auth_login_title
                            ),
                            style = MaterialTheme.typography.headlineSmall,
                            color = colors.textPrimary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(
                                if (!isConfigured) R.string.auth_setup_desc else R.string.auth_login_desc
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            textAlign = TextAlign.Center
                        )

                        if (isConfigured && !credentialId.isNullOrBlank()) {
                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(colors.inputBg)
                                    .border(1.dp, colors.onlineGreen.copy(alpha = 0.4f), RoundedCornerShape(50))
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Key,
                                    contentDescription = null,
                                    tint = colors.onlineGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${authRepository.getPasskeyOwnerName()} • $credentialId",
                                    fontFamily = MonoFontFamily,
                                    fontSize = 11.sp,
                                    color = colors.textPrimary
                                )
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        if (!isConfigured) {
                            OutlinedTextField(
                                value = ownerLabel,
                                onValueChange = { ownerLabel = it.take(60); errorMessage = null },
                                label = { Text(stringResource(R.string.auth_owner_label)) },
                                placeholder = { Text("e.g. Cpanel Admin", color = colors.textMuted) },
                                leadingIcon = {
                                    Icon(Icons.Filled.Person, contentDescription = null, tint = colors.accentStart)
                                },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    capitalization = KeyboardCapitalization.Words,
                                    imeAction = ImeAction.Done
                                ),
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("passkey_owner_input")
                            )
                            Spacer(Modifier.height(12.dp))
                        }

                        if (availability == DevicePasskeyAvailability.READY) {
                            AuthGradientButton(
                                text = stringResource(
                                    if (!isConfigured) R.string.auth_setup_button else R.string.auth_unlock_button
                                ),
                                icon = Icons.Filled.Fingerprint,
                                isLoading = isLoading,
                                onClick = { triggerBiometricPasskey(isSetupFlow = !isConfigured) },
                                modifier = Modifier.testTag(
                                    if (!isConfigured) "passkey_setup_button" else "passkey_unlock_button"
                                )
                            )

                            if (!isConfigured) {
                                Spacer(Modifier.height(10.dp))
                                OutlinedButton(
                                    onClick = { showBackupPinSetup = !showBackupPinSetup },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, colors.cardBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Pin,
                                        contentDescription = null,
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = if (showBackupPinSetup) "Hide Optional Backup PIN" else "Add Optional Backup Passkey PIN",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                        } else {
                            AuthPasskeyNoticePill(
                                text = if (availability == DevicePasskeyAvailability.NEEDS_ENROLLMENT) {
                                    "No Fingerprint or screen lock is enrolled on this device yet. Enroll Fingerprint in Android Settings, or use a 4–8 digit Passkey PIN below."
                                } else {
                                    "Biometric hardware unavailable on this device. Set or enter a 4–8 digit Passkey PIN below."
                                }
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    if (!PasskeyBiometricHelper.openBiometricEnrollSettings(context)) {
                                        errorMessage = "Could not open Android security settings."
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, colors.accentStart.copy(alpha = 0.55f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Settings,
                                    contentDescription = null,
                                    tint = colors.accentStart,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Enroll Fingerprint in Settings",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = colors.accentStart
                                )
                            }
                        }

                        val showPinEntry = (!isConfigured && (availability != DevicePasskeyAvailability.READY || showBackupPinSetup)) ||
                            (isConfigured && (hasBackupPin || availability != DevicePasskeyAvailability.READY))

                        if (showPinEntry) {
                            Spacer(Modifier.height(12.dp))
                            OutlinedTextField(
                                value = passkeyPinInput,
                                onValueChange = { next ->
                                    passkeyPinInput = next.filter { it.isDigit() }.take(8)
                                    errorMessage = null
                                },
                                label = {
                                    Text(if (!isConfigured) "Passkey PIN (4–8 digits)" else "Unlock with Passkey PIN")
                                },
                                placeholder = { Text("Enter 4–8 digit PIN", color = colors.textMuted) },
                                leadingIcon = {
                                    Icon(Icons.Filled.Pin, contentDescription = null, tint = colors.accentStart)
                                },
                                trailingIcon = {
                                    IconButton(onClick = { showPinInput = !showPinInput }) {
                                        Icon(
                                            imageVector = if (showPinInput) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                            contentDescription = if (showPinInput) "Hide PIN" else "Show PIN",
                                            tint = colors.textSecondary
                                        )
                                    }
                                },
                                visualTransformation = if (showPinInput) VisualTransformation.None else PasswordVisualTransformation(),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.NumberPassword,
                                    imeAction = ImeAction.Done
                                ),
                                keyboardActions = KeyboardActions(
                                    onDone = { submitPinSetupOrUnlock() }
                                ),
                                shape = RoundedCornerShape(14.dp),
                                colors = fieldColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("passkey_pin_input")
                            )

                            if (availability != DevicePasskeyAvailability.READY || isConfigured) {
                                Spacer(Modifier.height(10.dp))
                                if (availability == DevicePasskeyAvailability.READY) {
                                    OutlinedButton(
                                        onClick = ::submitPinSetupOrUnlock,
                                        enabled = !isLoading,
                                        shape = RoundedCornerShape(14.dp),
                                        border = BorderStroke(1.dp, colors.accentStart.copy(alpha = 0.6f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("passkey_pin_submit_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Key,
                                            contentDescription = null,
                                            tint = colors.accentStart,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "Unlock with Passkey PIN",
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                            color = colors.accentStart
                                        )
                                    }
                                } else {
                                    AuthGradientButton(
                                        text = if (!isConfigured) "Setup Passkey PIN & Enter" else "Unlock with Passkey PIN",
                                        icon = Icons.Filled.Key,
                                        isLoading = isLoading,
                                        onClick = ::submitPinSetupOrUnlock,
                                        modifier = Modifier.testTag("passkey_pin_submit_button")
                                    )
                                }
                            }
                        }

                        if (infoMessage != null) {
                            Spacer(Modifier.height(10.dp))
                            AuthSuccessBanner(message = infoMessage.orEmpty())
                        }
                        if (errorMessage != null) {
                            Spacer(Modifier.height(10.dp))
                            AuthErrorBanner(message = errorMessage.orEmpty())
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
                        text = "Hardware Passkey Vault • BiometricProtected • salam864.shop",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthPasskeyNoticePill(text: String) {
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
            imageVector = Icons.Filled.Security,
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
