package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.OpenWorldHudSnapshot
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberMint
import com.example.ui.theme.DarkInk
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.TextPrimary
import kotlin.math.abs

private val CockpitGlass = Color(0xC20B0E22)
private val CockpitPink = Color(0xFFFF52B3)

/**
 * Interactive rotating sports steering wheel for smooth proportional driving.
 * Uses a wide unclipped touch capture zone and per-pointer ID tracking so dragging outside
 * the wheel or pressing GAS + NOS simultaneously never drops steering input.
 */
@Composable
fun ViceSteeringWheel(
    onSteerChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    var targetSteer by remember { mutableFloatStateOf(0f) }
    var isHolding by remember { mutableStateOf(false) }

    val animatedSteer by animateFloatAsState(
        targetValue = targetSteer,
        animationSpec = if (isHolding) spring(stiffness = 1400f, dampingRatio = 0.9f)
        else spring(stiffness = 420f, dampingRatio = 0.65f),
        label = "wheel_angle"
    )

    // Wide unclipped touch capture area anchored bottom-left so thumb never runs out of room
    Box(
        modifier = modifier
            .width(196.dp)
            .height(168.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val dragSpanPx = 68.dp.toPx()
                    val anchorX = down.position.x
                    isHolding = true
                    down.consume()

                    fun applySteer(rawX: Float) {
                        val delta = ((rawX - anchorX) / dragSpanPx).coerceIn(-1f, 1f)
                        val clean = if (abs(delta) < 0.06f) 0f else delta
                        targetSteer = clean
                        onSteerChange(clean)
                    }

                    // If user taps near the left/right edge immediately, start gentle steer too
                    val centerX = 76.dp.toPx()
                    val edgeOffset = ((down.position.x - centerX) / (dragSpanPx * 1.35f)).coerceIn(-0.45f, 0.45f)
                    if (abs(edgeOffset) > 0.14f) {
                        targetSteer = edgeOffset
                        onSteerChange(edgeOffset)
                    }

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) break
                        change.consume()
                        applySteer(change.position.x)
                    }

                    isHolding = false
                    targetSteer = 0f
                    onSteerChange(0f)
                }
            }
            .testTag("driving_steering_wheel"),
        contentAlignment = Alignment.BottomStart
    ) {
        Box(
            modifier = Modifier
                .padding(start = 2.dp, bottom = 2.dp)
                .size(146.dp)
                .background(CockpitGlass, CircleShape)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val outerR = size.minDimension / 2f - 10f
                val rimR = outerR - 10f

                // Outer subtle telemetry ring
                drawCircle(
                    color = Color.White.copy(alpha = 0.14f),
                    radius = outerR,
                    center = Offset(cx, cy),
                    style = Stroke(width = 4f)
                )

                // Live illuminated steering sweep arc showing left/right angle!
                val sweep = animatedSteer * 115f
                if (abs(sweep) > 1.5f) {
                    val arcColor = if (animatedSteer < 0f) CyberCyan else CockpitPink
                    drawArc(
                        color = arcColor,
                        startAngle = -90f,
                        sweepAngle = sweep,
                        useCenter = false,
                        topLeft = Offset(cx - outerR, cy - outerR),
                        size = Size(outerR * 2f, outerR * 2f),
                        style = Stroke(width = 9f, cap = StrokeCap.Round)
                    )
                }

                // Rotating sports steering wheel assembly
                val wheelDeg = animatedSteer * 125f
                rotate(degrees = wheelDeg, pivot = Offset(cx, cy)) {
                    // 3 metallic sports spokes
                    val spokeBrush = Brush.linearGradient(listOf(Color(0xFF3E4566), Color(0xFF1F233A)))
                    // Left & Right horizontal spokes
                    drawLine(
                        brush = spokeBrush,
                        start = Offset(cx - rimR + 6f, cy + 4f),
                        end = Offset(cx + rimR - 6f, cy + 4f),
                        strokeWidth = 22f,
                        cap = StrokeCap.Round
                    )
                    // Bottom sport spoke
                    drawLine(
                        brush = spokeBrush,
                        start = Offset(cx, cy + 6f),
                        end = Offset(cx, cy + rimR - 6f),
                        strokeWidth = 20f,
                        cap = StrokeCap.Round
                    )

                    // Thick dark leather/carbon wheel rim
                    drawCircle(
                        color = Color(0xFF121526),
                        radius = rimR,
                        center = Offset(cx, cy),
                        style = Stroke(width = 24f)
                    )
                    drawCircle(
                        color = if (isHolding) CyberCyan.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.28f),
                        radius = rimR + 10f,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.6f)
                    )
                    // Subtle ergonomic thumb grip highlights at 9 & 3 o'clock
                    drawArc(
                        color = Color(0xFF2D3558),
                        startAngle = 152f,
                        sweepAngle = 56f,
                        useCenter = false,
                        topLeft = Offset(cx - rimR, cy - rimR),
                        size = Size(rimR * 2f, rimR * 2f),
                        style = Stroke(width = 26f, cap = StrokeCap.Round)
                    )
                    drawArc(
                        color = Color(0xFF2D3558),
                        startAngle = -28f,
                        sweepAngle = 56f,
                        useCenter = false,
                        topLeft = Offset(cx - rimR, cy - rimR),
                        size = Size(rimR * 2f, rimR * 2f),
                        style = Stroke(width = 26f, cap = StrokeCap.Round)
                    )

                    // Racing top-center stripe marker so angle reads instantly!
                    drawLine(
                        color = if (isHolding) CyberMint else GoldCoin,
                        start = Offset(cx, cy - rimR - 11f),
                        end = Offset(cx, cy - rimR + 11f),
                        strokeWidth = 10f,
                        cap = StrokeCap.Round
                    )

                    // Center horn boss cap
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(Color(0xFF2E355A), Color(0xFF101325)),
                            center = Offset(cx - 6f, cy - 6f),
                            radius = 38f
                        ),
                        radius = 34f,
                        center = Offset(cx, cy)
                    )
                    drawCircle(
                        color = if (isHolding) CyberCyan else CockpitPink,
                        radius = 34f,
                        center = Offset(cx, cy),
                        style = Stroke(width = 3.5f)
                    )
                    // Minimal sporty center chevron emblem
                    drawCircle(
                        color = if (isHolding) CyberCyan else GoldCoin,
                        radius = 9f,
                        center = Offset(cx, cy)
                    )
                }
            }
        }
    }
}

/**
 * Classic GTA Vice City arcade left/right steering paddles with independent multi-touch tracking.
 */
@Composable
fun ViceSteeringPaddles(
    onSteerLeftChange: (Boolean) -> Unit,
    onSteerRightChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.padding(bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        SteerPaddleButton(
            icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
            contentDescription = "Steer Left",
            accent = CyberCyan,
            tag = "steer_left_button",
            onPressChange = onSteerLeftChange
        )
        SteerPaddleButton(
            icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = "Steer Right",
            accent = CockpitPink,
            tag = "steer_right_button",
            onPressChange = onSteerRightChange
        )
    }
}

@Composable
private fun SteerPaddleButton(
    icon: ImageVector,
    contentDescription: String,
    accent: Color,
    tag: String,
    onPressChange: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = if (pressed) accent.copy(alpha = 0.88f) else CockpitGlass,
        border = BorderStroke(if (pressed) 3.dp else 2.dp, if (pressed) Color.White else accent),
        modifier = Modifier
            .size(78.dp)
            .scale(if (pressed) 0.92f else 1f)
            .testTag(tag)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    pressed = true
                    onPressChange(true)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) break
                        change.consume()
                    }
                    pressed = false
                    onPressChange(false)
                }
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (pressed) DarkInk else Color.White,
                modifier = Modifier.size(46.dp)
            )
        }
    }
}

/**
 * Brushed carbon/metal racing car pedal (GAS / BRAKE+REV) with grip grooves & independent multi-touch!
 */
@Composable
fun ProSportPedal(
    icon: ImageVector,
    label: String,
    accent: Color,
    widthDp: Int,
    heightDp: Int,
    tag: String,
    onPressChange: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (pressed) accent.copy(alpha = 0.90f) else CockpitGlass,
        border = BorderStroke(if (pressed) 3.dp else 2.dp, if (pressed) Color.White else accent),
        modifier = Modifier
            .width(widthDp.dp)
            .height(heightDp.dp)
            .scale(if (pressed) 0.93f else 1f)
            .testTag(tag)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    pressed = true
                    onPressChange(true)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) break
                        change.consume()
                    }
                    pressed = false
                    onPressChange(false)
                }
            }
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // Machined metal pedal tread slots
            Canvas(modifier = Modifier.fillMaxSize()) {
                val padX = size.width * 0.18f
                val grooveColor = if (pressed) DarkInk.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.12f)
                val barW = size.width - padX * 2f
                val rows = 4
                for (i in 0 until rows) {
                    val y = size.height * (0.20f + i * 0.14f)
                    drawRoundRect(
                        color = grooveColor,
                        topLeft = Offset(padX, y),
                        size = Size(barW, 7f),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                }
                // Glowing top lip indicator
                drawRoundRect(
                    color = if (pressed) Color.White else accent,
                    topLeft = Offset(size.width * 0.22f, 8f),
                    size = Size(size.width * 0.56f, 6f),
                    cornerRadius = CornerRadius(4f, 4f)
                )
            }

            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (pressed) DarkInk else Color.White,
                    modifier = Modifier.size(26.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (pressed) DarkInk else TextPrimary
                )
            }
        }
    }
}

/**
 * Circular neon hold button with optional live progress ring (used for DRIFT & NOS while driving).
 */
@Composable
fun NitroRingHoldButton(
    icon: ImageVector,
    label: String,
    accent: Color,
    sizeDp: Int,
    tag: String,
    ringProgress: Float? = null,
    onPressChange: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(sizeDp.dp)
            .scale(if (pressed) 0.91f else 1f)
            .testTag(tag)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    pressed = true
                    onPressChange(true)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) break
                        change.consume()
                    }
                    pressed = false
                    onPressChange(false)
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = if (pressed) accent.copy(alpha = 0.9f) else CockpitGlass,
            border = BorderStroke(if (pressed) 3.dp else 2.dp, if (pressed) Color.White else accent.copy(alpha = 0.72f)),
            modifier = Modifier.fillMaxSize()
        ) {}

        if (ringProgress != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 6f
                drawArc(
                    color = accent,
                    startAngle = -90f,
                    sweepAngle = 360f * ringProgress.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = Offset(stroke, stroke),
                    size = Size(size.width - stroke * 2f, size.height - stroke * 2f),
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (pressed) DarkInk else accent,
                modifier = Modifier.size((sizeDp * 0.36f).dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = if (pressed) DarkInk else TextPrimary
            )
        }
    }
}

/**
 * Sleek racing speedometer with live gear badge (R / N / 1..5), arc gauge, and nitro bar.
 */
@Composable
fun NeonCarSpeedometer(hud: OpenWorldHudSnapshot) {
    val gear = when {
        hud.speedKmh < 2 -> "N"
        hud.speedKmh < 38 -> "1"
        hud.speedKmh < 78 -> "2"
        hud.speedKmh < 122 -> "3"
        hud.speedKmh < 168 -> "4"
        else -> "5"
    }
    val rpmFraction = (hud.speedKmh / 220f).coerceIn(0.05f, 1f)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CockpitGlass,
        border = BorderStroke(1.5.dp, CockpitPink.copy(alpha = 0.78f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Circular mini gear badge
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(Color(0xFF1A1E3B), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawArc(
                        color = if (rpmFraction > 0.8f) CoralAlert else CyberMint,
                        startAngle = 135f,
                        sweepAngle = 270f * rpmFraction,
                        useCenter = false,
                        topLeft = Offset(3f, 3f),
                        size = Size(size.width - 6f, size.height - 6f),
                        style = Stroke(width = 4.5f, cap = StrokeCap.Round)
                    )
                }
                Text(
                    text = gear,
                    style = MaterialTheme.typography.labelLarge,
                    color = GoldCoin
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(hud.speedKmh.toString(), style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
                    Text("KM/H", style = MaterialTheme.typography.labelSmall, color = CockpitPink)
                }
                Text(hud.vehicleKind.displayName, style = MaterialTheme.typography.labelSmall, color = GoldCoin)
                Spacer(modifier = Modifier.height(3.dp))
                LinearProgressIndicator(
                    progress = { hud.nitroCharge },
                    modifier = Modifier
                        .width(78.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = CyberCyan,
                    trackColor = Color.White.copy(alpha = 0.16f)
                )
            }
        }
    }
}
