package com.example.ui.components

import android.os.Build
import androidx.annotation.DrawableRes
import androidx.annotation.RawRes
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.SubcomposeAsyncImage
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.request.ImageRequest
import com.example.ui.theme.LocalCpanelColors
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.StatusOffline
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun rememberGifImageLoader(): ImageLoader {
    val context = LocalContext.current
    return remember(context) {
        ImageLoader.Builder(context)
            .components {
                if (Build.VERSION.SDK_INT >= 28) {
                    add(ImageDecoderDecoder.Factory())
                } else {
                    add(GifDecoder.Factory())
                }
            }
            .build()
    }
}

/**
 * Displays a bundled animated GIF resource using Coil's GifDecoder/ImageDecoderDecoder
 * with an instant static drawable placeholder/fallback.
 */
@Composable
fun AnimatedServerGif(
    @RawRes gifResId: Int,
    @DrawableRes fallbackResId: Int,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val context = LocalContext.current
    val gifLoader = rememberGifImageLoader()

    SubcomposeAsyncImage(
        model = ImageRequest.Builder(context)
            .data(gifResId)
            .crossfade(true)
            .build(),
        imageLoader = gifLoader,
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier,
        loading = {
            Image(
                painter = painterResource(id = fallbackResId),
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize()
            )
        },
        error = {
            Image(
                painter = painterResource(id = fallbackResId),
                contentDescription = contentDescription,
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize()
            )
        }
    )
}

/**
 * Live animated server-machine rack visualizer featuring blinking blade LEDs,
 * rotating dual cooling turbines, network packet flow, and activity bars.
 */
@Composable
fun ServerMachineRackVisualizer(
    isOnline: Boolean,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    val colors = LocalCpanelColors.current
    val transition = rememberInfiniteTransition(label = "server_machine_rack")
    val fanRotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isOnline) 1600 else 6500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "fan_rotation"
    )
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "telemetry_phase"
    )
    val packetFlow by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "packet_flow"
    )

    val height = if (compact) 74.dp else 112.dp
    val bladeCount = if (compact) 3 else 4

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF070E1F), Color(0xFF0D1B36), Color(0xFF141132))
                )
            )
            .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.30f), RoundedCornerShape(16.dp))
            .padding(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Left: Server rack chassis with blinking blade LEDs & packet lines
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
            ) {
                val bladeGap = 5.dp.toPx()
                val bladeHeight = ((size.height - bladeGap * (bladeCount - 1)) / bladeCount).coerceAtLeast(8f)

                for (row in 0 until bladeCount) {
                    val top = row * (bladeHeight + bladeGap)
                    // Blade frame
                    drawRoundRect(
                        color = Color(0xFF10203D),
                        topLeft = Offset(0f, top),
                        size = Size(size.width, bladeHeight),
                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx())
                    )
                    drawRoundRect(
                        color = Color(0xFF38BDF8).copy(alpha = 0.22f),
                        topLeft = Offset(0f, top),
                        size = Size(size.width, bladeHeight),
                        cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                        style = Stroke(width = 1.dp.toPx())
                    )

                    val centerY = top + bladeHeight / 2f
                    // Left drive bay ventilation slots
                    for (slot in 0 until 4) {
                        val slotX = 8.dp.toPx() + slot * 7.dp.toPx()
                        drawLine(
                            color = Color(0xFF475569).copy(alpha = 0.65f),
                            start = Offset(slotX, top + 4.dp.toPx()),
                            end = Offset(slotX, top + bladeHeight - 4.dp.toPx()),
                            strokeWidth = 2.dp.toPx()
                        )
                    }

                    // Animated TX/RX data bar along blade
                    val trackStartX = 42.dp.toPx()
                    val trackWidth = (size.width - trackStartX - 54.dp.toPx()).coerceAtLeast(24f)
                    drawLine(
                        color = Color(0xFF1E3A5F),
                        start = Offset(trackStartX, centerY),
                        end = Offset(trackStartX + trackWidth, centerY),
                        strokeWidth = 2.dp.toPx()
                    )
                    if (isOnline) {
                        val localFlow = (packetFlow + row * 0.27f) % 1f
                        val packetX = trackStartX + trackWidth * localFlow
                        val pulseColor = when (row % 3) {
                            0 -> Color(0xFFFF6C2C)
                            1 -> Color(0xFF38BDF8)
                            else -> Color(0xFFA855F7)
                        }
                        drawCircle(
                            color = pulseColor.copy(alpha = 0.35f),
                            radius = 5.dp.toPx(),
                            center = Offset(packetX, centerY)
                        )
                        drawCircle(
                            color = pulseColor,
                            radius = 2.4.dp.toPx(),
                            center = Offset(packetX, centerY)
                        )
                    }

                    // Blinking status LEDs on right side of blade
                    val ledStartX = size.width - 42.dp.toPx()
                    for (led in 0 until 3) {
                        val wave = sin((phase * 2.2f + row * 1.1f + led * 1.7f).toDouble()).toFloat()
                        val active = isOnline && wave > -0.15f
                        val ledColor = when (led) {
                            0 -> if (isOnline) colors.onlineGreen else StatusOffline
                            1 -> Color(0xFF38BDF8)
                            else -> colors.accentStart
                        }
                        drawCircle(
                            color = if (active) ledColor else ledColor.copy(alpha = 0.22f),
                            radius = 2.6.dp.toPx(),
                            center = Offset(ledStartX + led * 11.dp.toPx(), centerY)
                        )
                    }
                }
            }

            // Right: Rotating turbine cooling fan + live load bars
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.width(if (compact) 58.dp else 72.dp)
            ) {
                Canvas(modifier = Modifier.size(if (compact) 42.dp else 54.dp)) {
                    val radius = size.minDimension / 2f
                    val center = Offset(size.width / 2f, size.height / 2f)

                    drawCircle(
                        color = Color(0xFF0A1428),
                        radius = radius,
                        center = center
                    )
                    drawCircle(
                        brush = Brush.sweepGradient(
                            listOf(
                                colors.accentStart.copy(alpha = 0.7f),
                                Color(0xFF38BDF8).copy(alpha = 0.7f),
                                Color(0xFFA855F7).copy(alpha = 0.7f),
                                colors.accentStart.copy(alpha = 0.7f)
                            )
                        ),
                        radius = radius - 1.5.dp.toPx(),
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )

                    // Spinning turbine blades
                    rotate(degrees = fanRotation, pivot = center) {
                        for (b in 0 until 6) {
                            val angle = b * 60.0 * PI / 180.0
                            val end = Offset(
                                center.x + (radius * 0.74f) * cos(angle).toFloat(),
                                center.y + (radius * 0.74f) * sin(angle).toFloat()
                            )
                            drawLine(
                                color = Color(0xFF7DD3FC).copy(alpha = 0.85f),
                                start = center,
                                end = end,
                                strokeWidth = 3.dp.toPx()
                            )
                        }
                    }

                    drawCircle(
                        color = colors.accentMid,
                        radius = radius * 0.22f,
                        center = center
                    )
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isOnline) "NODE OK" else "STANDBY",
                    fontFamily = MonoFontFamily,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (isOnline) colors.onlineGreen else StatusOffline
                )
            }
        }
    }
}

/**
 * Animated concentric beacon dot for active server status pills.
 */
@Composable
fun ServerStatusPulseDot(
    isOnline: Boolean,
    dotSize: Dp = 10.dp,
    modifier: Modifier = Modifier
) {
    val colors = LocalCpanelColors.current
    val baseColor = if (isOnline) colors.onlineGreen else StatusOffline
    val infinite = rememberInfiniteTransition(label = "status_beacon")
    val pulse by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 2.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "beacon_scale"
    )
    val alpha by infinite.animateFloat(
        initialValue = 0.55f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "beacon_alpha"
    )

    Box(
        modifier = modifier.size(dotSize * 2.2f),
        contentAlignment = Alignment.Center
    ) {
        if (isOnline) {
            Box(
                modifier = Modifier
                    .size(dotSize * pulse)
                    .clip(CircleShape)
                    .background(baseColor.copy(alpha = alpha))
            )
        }
        Box(
            modifier = Modifier
                .size(dotSize)
                .clip(CircleShape)
                .background(baseColor)
        )
    }
}
