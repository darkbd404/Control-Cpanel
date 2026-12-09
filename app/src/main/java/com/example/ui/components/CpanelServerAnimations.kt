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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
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
 * Realistic Data Center 4U server rack machine visualizer with brushed-steel rack rails,
 * NVMe drive sled LEDs, bi-directional SFP+ fiber packet bus, live NOC load waveform,
 * and dual counter-rotating cooling turbines.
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
            animation = tween(durationMillis = if (isOnline) 1350 else 6500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "fan_rotation"
    )
    val counterFanRotation by transition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isOnline) 2200 else 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "counter_fan_rotation"
    )
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "telemetry_phase"
    )
    val packetFlow by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1250, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "packet_flow"
    )

    val height = if (compact) 86.dp else 142.dp
    val bladeCount = if (compact) 3 else 4

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF040916), Color(0xFF0A142B), Color(0xFF10122E))
                )
            )
            .border(1.2.dp, Color(0xFF38BDF8).copy(alpha = 0.36f), RoundedCornerShape(16.dp))
            .padding(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Left: Steel rack chassis + NVMe sled blades + NOC waveform
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    val railW = 7.dp.toPx()
                    val innerLeft = railW + 4.dp.toPx()
                    val innerRight = size.width - railW - 4.dp.toPx()
                    val innerWidth = (innerRight - innerLeft).coerceAtLeast(60f)

                    // Left & Right metallic 19-inch rack rails with mounting bolts
                    drawRoundRect(
                        color = Color(0xFF172542),
                        topLeft = Offset(0f, 0f),
                        size = Size(railW, size.height),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )
                    drawRoundRect(
                        color = Color(0xFF172542),
                        topLeft = Offset(size.width - railW, 0f),
                        size = Size(railW, size.height),
                        cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                    )

                    val bladeGap = 4.dp.toPx()
                    val bladeHeight = ((size.height - bladeGap * (bladeCount - 1)) / bladeCount).coerceAtLeast(10f)

                    for (row in 0 until bladeCount) {
                        val top = row * (bladeHeight + bladeGap)
                        val centerY = top + bladeHeight / 2f

                        // Rack bolts on left & right rails
                        drawCircle(
                            color = Color(0xFF64748B),
                            radius = 1.6.dp.toPx(),
                            center = Offset(railW / 2f, centerY)
                        )
                        drawCircle(
                            color = Color(0xFF64748B),
                            radius = 1.6.dp.toPx(),
                            center = Offset(size.width - railW / 2f, centerY)
                        )

                        // Server blade faceplate
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                listOf(Color(0xFF122344), Color(0xFF0C172E))
                            ),
                            topLeft = Offset(innerLeft, top),
                            size = Size(innerWidth, bladeHeight),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                        )
                        drawRoundRect(
                            color = Color(0xFF38BDF8).copy(alpha = 0.24f),
                            topLeft = Offset(innerLeft, top),
                            size = Size(innerWidth, bladeHeight),
                            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                            style = Stroke(width = 0.9.dp.toPx())
                        )

                        // 5 NVMe hot-swap drive bays with active I/O micro-LEDs
                        val bayStartX = innerLeft + 5.dp.toPx()
                        val bayW = 7.dp.toPx()
                        val bayGap = 2.5.dp.toPx()
                        for (bay in 0 until 5) {
                            val bx = bayStartX + bay * (bayW + bayGap)
                            drawRoundRect(
                                color = Color(0xFF060E1F),
                                topLeft = Offset(bx, top + 3.dp.toPx()),
                                size = Size(bayW, (bladeHeight - 6.dp.toPx()).coerceAtLeast(4f)),
                                cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
                            )
                            val bayActive = isOnline && sin((phase * 3.1f + row * 1.9f + bay * 2.4f).toDouble()) > 0.05
                            drawCircle(
                                color = if (bayActive) Color(0xFF38BDF8) else Color(0xFF1E3A5F),
                                radius = 1.2.dp.toPx(),
                                center = Offset(bx + bayW / 2f, top + 5.dp.toPx())
                            )
                        }

                        // Bi-directional fiber TX / RX trace across blade center
                        val busStartX = bayStartX + 5 * (bayW + bayGap) + 5.dp.toPx()
                        val ledZoneW = 36.dp.toPx()
                        val busEndX = (innerRight - ledZoneW).coerceAtLeast(busStartX + 16f)
                        val busLen = (busEndX - busStartX).coerceAtLeast(10f)

                        val txY = centerY - 2.dp.toPx()
                        val rxY = centerY + 2.dp.toPx()

                        drawLine(
                            color = Color(0xFF1E3A5F).copy(alpha = 0.7f),
                            start = Offset(busStartX, txY),
                            end = Offset(busEndX, txY),
                            strokeWidth = 1.4.dp.toPx()
                        )
                        drawLine(
                            color = Color(0xFF1E3A5F).copy(alpha = 0.7f),
                            start = Offset(busStartX, rxY),
                            end = Offset(busEndX, rxY),
                            strokeWidth = 1.4.dp.toPx()
                        )

                        if (isOnline) {
                            val txFlow = (packetFlow + row * 0.23f) % 1f
                            val rxFlow = 1f - ((packetFlow + row * 0.41f) % 1f)
                            val txX = busStartX + busLen * txFlow
                            val rxX = busStartX + busLen * rxFlow

                            val txColor = if (row % 2 == 0) colors.accentStart else Color(0xFF38BDF8)
                            val rxColor = Color(0xFF22C55E)

                            drawCircle(txColor.copy(alpha = 0.35f), 4.dp.toPx(), Offset(txX, txY))
                            drawCircle(txColor, 1.9.dp.toPx(), Offset(txX, txY))

                            drawCircle(rxColor.copy(alpha = 0.32f), 3.8.dp.toPx(), Offset(rxX, rxY))
                            drawCircle(rxColor, 1.7.dp.toPx(), Offset(rxX, rxY))
                        }

                        // Right-hand BMC / PWR / NET status LED triad
                        val ledStartX = busEndX + 8.dp.toPx()
                        for (led in 0 until 3) {
                            val wave = sin((phase * 2.4f + row * 1.2f + led * 1.9f).toDouble()).toFloat()
                            val active = if (led == 0) isOnline else (isOnline && wave > -0.2f)
                            val ledColor = when (led) {
                                0 -> if (isOnline) colors.onlineGreen else StatusOffline
                                1 -> Color(0xFF38BDF8)
                                else -> colors.accentStart
                            }
                            drawCircle(
                                color = if (active) ledColor else ledColor.copy(alpha = 0.2f),
                                radius = 2.2.dp.toPx(),
                                center = Offset(ledStartX + led * 9.dp.toPx(), centerY)
                            )
                        }
                    }
                }

                if (!compact) {
                    // Bottom live CPU/Net telemetry wave strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(22.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(Color(0xFF060E1F))
                            .border(0.8.dp, Color(0xFF1E3A5F), RoundedCornerShape(7.dp))
                            .padding(horizontal = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isOnline) "RAID-10 • IO" else "OFFLINE",
                            fontFamily = MonoFontFamily,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isOnline) Color(0xFF38BDF8) else StatusOffline
                        )
                        Canvas(modifier = Modifier.weight(1f).height(14.dp)) {
                            val path = Path()
                            val points = 24
                            for (i in 0..points) {
                                val frac = i / points.toFloat()
                                val x = frac * size.width
                                val amp = if (isOnline) {
                                    (sin((phase * 2f + frac * 11f).toDouble()) * 0.35 +
                                        cos((phase * 1.4f + frac * 6f).toDouble()) * 0.25 + 0.5).toFloat()
                                } else 0.85f
                                val y = size.height * amp.coerceIn(0.12f, 0.88f)
                                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                            }
                            drawPath(
                                path = path,
                                brush = Brush.horizontalGradient(
                                    listOf(Color(0xFF22C55E), Color(0xFF38BDF8), colors.accentStart)
                                ),
                                style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        Text(
                            text = if (isOnline) "99.98%" else "0%",
                            fontFamily = MonoFontFamily,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isOnline) colors.onlineGreen else StatusOffline
                        )
                    }
                }
            }

            // Right: Dual-ring counter-rotating turbine cooling fan + thermal telemetry
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.width(if (compact) 64.dp else 78.dp)
            ) {
                Canvas(modifier = Modifier.size(if (compact) 46.dp else 66.dp)) {
                    val radius = size.minDimension / 2f
                    val center = Offset(size.width / 2f, size.height / 2f)

                    // Outer dark shroud + mounting screws
                    drawCircle(
                        color = Color(0xFF070F22),
                        radius = radius,
                        center = center
                    )
                    drawCircle(
                        brush = Brush.sweepGradient(
                            listOf(
                                colors.accentStart.copy(alpha = 0.8f),
                                Color(0xFF38BDF8).copy(alpha = 0.8f),
                                Color(0xFFA855F7).copy(alpha = 0.8f),
                                colors.accentStart.copy(alpha = 0.8f)
                            )
                        ),
                        radius = radius - 1.5.dp.toPx(),
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )

                    // Inner shroud ring
                    drawCircle(
                        color = Color(0xFF1E3A5F),
                        radius = radius * 0.56f,
                        center = center,
                        style = Stroke(width = 1.dp.toPx())
                    )

                    // Outer fast turbine blades
                    rotate(degrees = fanRotation, pivot = center) {
                        for (b in 0 until 7) {
                            val angle = b * (360.0 / 7.0) * PI / 180.0
                            val start = Offset(
                                center.x + (radius * 0.28f) * cos(angle).toFloat(),
                                center.y + (radius * 0.28f) * sin(angle).toFloat()
                            )
                            val end = Offset(
                                center.x + (radius * 0.79f) * cos(angle).toFloat(),
                                center.y + (radius * 0.79f) * sin(angle).toFloat()
                            )
                            drawLine(
                                color = Color(0xFF7DD3FC).copy(alpha = 0.9f),
                                start = start,
                                end = end,
                                strokeWidth = 2.6.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    // Counter-rotating inner stabilizer vanes
                    rotate(degrees = counterFanRotation, pivot = center) {
                        for (b in 0 until 4) {
                            val angle = b * 90.0 * PI / 180.0
                            val end = Offset(
                                center.x + (radius * 0.50f) * cos(angle).toFloat(),
                                center.y + (radius * 0.50f) * sin(angle).toFloat()
                            )
                            drawLine(
                                color = colors.accentStart.copy(alpha = 0.78f),
                                start = center,
                                end = end,
                                strokeWidth = 2.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    drawCircle(
                        color = Color(0xFF0F1933),
                        radius = radius * 0.24f,
                        center = center
                    )
                    drawCircle(
                        color = colors.accentMid,
                        radius = radius * 0.14f,
                        center = center
                    )
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isOnline) "38°C • OK" else "STANDBY",
                    fontFamily = MonoFontFamily,
                    fontSize = 8.5.sp,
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
