package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.ExitToApp
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SportsMartialArts
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.OpenWorldHudSnapshot
import com.example.model.TeleportDestination
import com.example.ui.GameUiState
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.CoralAlert
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.CyberMint
import com.example.ui.theme.DarkInk
import com.example.ui.theme.GoldCoin
import com.example.ui.theme.SaffronFire
import com.example.ui.theme.SurfaceGlass
import com.example.ui.theme.SurfaceGlassElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

// Authentic GTA Vice City neon palette accents
private val VicePink = Color(0xFFFF52B3)
private val ViceGlass = Color(0xB80E1024)
private val ViceRing = Color(0x88FFFFFF)

@Composable
fun PlayingHudOverlay(
    state: GameUiState,
    onJoystickChange: (Float, Float) -> Unit,
    onSprintChange: (Boolean) -> Unit,
    onJump: () -> Unit,
    onActionPunch: () -> Unit,
    onDriveSteerChange: (Float) -> Unit,
    onSteerLeftChange: (Boolean) -> Unit,
    onSteerRightChange: (Boolean) -> Unit,
    onGasChange: (Boolean) -> Unit,
    onBrakeChange: (Boolean) -> Unit,
    onDriftChange: (Boolean) -> Unit,
    onNitroChange: (Boolean) -> Unit,
    onEnterExitCar: () -> Unit,
    onSpawnCar: () -> Unit,
    onHorn: () -> Unit,
    onOpenMap: () -> Unit,
    onCycleTimeOfDay: () -> Unit,
    onToggleCamera: () -> Unit,
    onToggleMute: () -> Unit,
    onPause: () -> Unit
) {
    val hud = state.hud
    var useArrowSteering by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        // TOP-LEFT: Classic GTA Radar Minimap (Tap to open 1000km Quick Teleport Map!)
        Column(
            modifier = Modifier.align(Alignment.TopStart),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            RadarMinimap(hud = hud, onClick = onOpenMap)
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ViceGlass,
                border = BorderStroke(1.dp, VicePink.copy(alpha = 0.55f))
            ) {
                Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)) {
                    Text(
                        text = hud.zoneName,
                        style = MaterialTheme.typography.labelSmall,
                        color = VicePink
                    )
                    Text(
                        text = String.format("%.1f km, %.1f km", hud.worldX / 1000.0, hud.worldZ / 1000.0),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }
            }
        }

        // TOP-RIGHT: GTA Cash Counter, Utility Buttons & Speedometer
        Column(
            modifier = Modifier.align(Alignment.TopEnd),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ViceGlass,
                border = BorderStroke(1.5.dp, CyberMint.copy(alpha = 0.7f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(Icons.Rounded.AttachMoney, contentDescription = null, tint = CyberMint, modifier = Modifier.size(18.dp))
                    Text(
                        text = "%08d".format(hud.cash),
                        style = MaterialTheme.typography.labelLarge,
                        color = CyberMint
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                HudIconBtn(Icons.Rounded.DirectionsCar, stringResource(R.string.cd_spawn_car), GoldCoin, "spawn_car_button", onSpawnCar)
                HudIconBtn(Icons.Rounded.WbSunny, "Switch Time of Day", VicePink, "time_toggle_button", onCycleTimeOfDay)
                HudIconBtn(Icons.Rounded.Videocam, stringResource(R.string.cd_camera_mode), CyberCyan, "camera_toggle_button", onToggleCamera)
                HudIconBtn(
                    if (state.isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                    stringResource(R.string.cd_mute_audio),
                    TextPrimary,
                    "hud_mute_button",
                    onToggleMute
                )
                HudIconBtn(Icons.Rounded.Pause, stringResource(R.string.cd_pause_game), TextPrimary, "pause_button", onPause)
            }

            if (hud.inVehicle) {
                NeonCarSpeedometer(hud = hud)
            }
        }

        // Animated Checkpoint / Stunt / Action banner
        AnimatedVisibility(
            visible = hud.bannerMessage != null,
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 62.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SurfaceGlassElevated,
                border = BorderStroke(1.5.dp, VicePink)
            ) {
                Text(
                    text = hud.bannerMessage ?: "",
                    style = MaterialTheme.typography.labelLarge,
                    color = GoldCoin,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }
        }

        // ==================== BOTTOM GTA VICE CITY CONTROLS ====================
        if (hud.inVehicle) {
            // ---------- PRO GTA DRIVING COCKPIT ----------
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                // LEFT: Exit + Horn + Wheel/Arrows Toggle + Rotating Steering Wheel (or Arrow Paddles)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ViceCircleTapButton(
                            icon = Icons.Rounded.ExitToApp,
                            contentDescription = stringResource(R.string.exit_car),
                            ringColor = CoralAlert,
                            sizeDp = 50,
                            tag = "exit_car_button",
                            onClick = onEnterExitCar
                        )
                        ViceCircleTapButton(
                            icon = Icons.Rounded.NotificationsActive,
                            contentDescription = stringResource(R.string.cd_horn),
                            ringColor = GoldCoin,
                            sizeDp = 50,
                            tag = "horn_button",
                            onClick = onHorn
                        )
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = ViceGlass,
                            border = BorderStroke(1.5.dp, if (useArrowSteering) VicePink else CyberCyan),
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(24.dp))
                                .clickable {
                                    onDriveSteerChange(0f)
                                    onSteerLeftChange(false)
                                    onSteerRightChange(false)
                                    useArrowSteering = !useArrowSteering
                                }
                                .testTag("steer_mode_toggle")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (useArrowSteering) "ARROWS" else "WHEEL",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (useArrowSteering) VicePink else CyberCyan
                                )
                            }
                        }
                    }

                    if (useArrowSteering) {
                        ViceSteeringPaddles(
                            onSteerLeftChange = onSteerLeftChange,
                            onSteerRightChange = onSteerRightChange
                        )
                    } else {
                        ViceSteeringWheel(
                            onSteerChange = onDriveSteerChange
                        )
                    }
                }

                // RIGHT: Handbrake Drift + Nitro Ring + Machined Car Pedals (BRAKE/REV & GAS)
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NitroRingHoldButton(
                            icon = Icons.Rounded.FlashOn,
                            label = "DRIFT",
                            accent = GoldCoin,
                            sizeDp = 58,
                            tag = "drift_button",
                            onPressChange = onDriftChange
                        )
                        NitroRingHoldButton(
                            icon = Icons.Rounded.Bolt,
                            label = "NOS",
                            accent = VicePink,
                            sizeDp = 62,
                            tag = "nitro_button",
                            ringProgress = hud.nitroCharge,
                            onPressChange = onNitroChange
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        ProSportPedal(
                            icon = Icons.Rounded.KeyboardArrowDown,
                            label = "REV",
                            accent = CoralAlert,
                            widthDp = 72,
                            heightDp = 86,
                            tag = "brake_button",
                            onPressChange = onBrakeChange
                        )
                        ProSportPedal(
                            icon = Icons.Rounded.KeyboardArrowUp,
                            label = "GAS",
                            accent = CyberMint,
                            widthDp = 84,
                            heightDp = 108,
                            tag = "gas_button",
                            onPressChange = onGasChange
                        )
                    }
                }
            }
        } else {
            // ---------- GTA VICE CITY ON-FOOT CONTROLS ----------
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                // LEFT: Iconic Round 360° GTA Vice City Analog Controller (gol controller!)
                ViceAnalogStick(
                    onMove = onJoystickChange,
                    accentColor = VicePink,
                    modifier = Modifier.testTag("virtual_joystick")
                )

                // RIGHT: Classic GTA Vice City Circular Action Cluster!
                // Car Door (Enter/Get Car) • Punch/Action • Jump • Big Sprint/Run!
                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ViceCircleTapButton(
                            icon = Icons.Rounded.SportsMartialArts,
                            contentDescription = "Action Punch",
                            ringColor = VicePink,
                            sizeDp = 58,
                            tag = "punch_action_button",
                            onClick = onActionPunch
                        )
                        ViceCircleTapButton(
                            icon = Icons.Rounded.DirectionsCar,
                            contentDescription = stringResource(R.string.enter_car),
                            ringColor = if (hud.canEnterNearbyVehicle) GoldCoin else CyberCyan,
                            fillHighlight = hud.canEnterNearbyVehicle,
                            sizeDp = 64,
                            tag = "enter_car_button",
                            onClick = onEnterExitCar
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        ViceCircleTapButton(
                            icon = Icons.Rounded.ArrowUpward,
                            contentDescription = "Jump",
                            ringColor = SaffronFire,
                            label = "JUMP",
                            sizeDp = 64,
                            tag = "jump_button",
                            onClick = onJump
                        )
                        ViceCircleHoldButton(
                            icon = Icons.Rounded.DirectionsRun,
                            label = "RUN",
                            accent = CyberMint,
                            sizeDp = 76,
                            tag = "sprint_button",
                            onPressChange = onSprintChange
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ViceAnalogStick(
    onMove: (Float, Float) -> Unit,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    var knobX by remember { mutableStateOf(0f) }
    var knobY by remember { mutableStateOf(0f) }
    var isActive by remember { mutableStateOf(false) }

    // Large unclipped touch zone so moving your thumb WAY outside the circle keeps walking/driving smoothly!
    Box(
        modifier = modifier
            .size(210.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // Center of the visual 138.dp circle positioned at bottom-start inside this 210.dp zone
                    val visualPx = 138.dp.toPx()
                    val cx = visualPx / 2f + 4.dp.toPx()
                    val cy = size.height - visualPx / 2f - 4.dp.toPx()
                    val maxRadius = (visualPx / 2f) * 0.64f

                    fun updateKnob(pos: Offset) {
                        val dx = pos.x - cx
                        val dy = pos.y - cy
                        val dist = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat()
                        if (dist > maxRadius && dist > 0f) {
                            knobX = dx / dist * maxRadius
                            knobY = dy / dist * maxRadius
                        } else {
                            knobX = dx
                            knobY = dy
                        }
                        onMove(
                            (knobX / maxRadius).coerceIn(-1f, 1f),
                            (knobY / maxRadius).coerceIn(-1f, 1f)
                        )
                    }

                    isActive = true
                    down.consume()
                    updateKnob(down.position)

                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) {
                            break
                        }
                        change.consume()
                        updateKnob(change.position)
                    }

                    isActive = false
                    knobX = 0f
                    knobY = 0f
                    onMove(0f, 0f)
                }
            },
        contentAlignment = Alignment.BottomStart
    ) {
        // Visual circular GTA Vice City dial positioned cleanly at bottom-left
        Box(
            modifier = Modifier
                .padding(start = 4.dp, bottom = 4.dp)
                .size(138.dp)
                .background(ViceGlass, CircleShape)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val outerR = size.minDimension / 2f - 4f

                drawCircle(
                    brush = Brush.sweepGradient(listOf(accentColor, CyberCyan, VicePink, accentColor)),
                    radius = outerR,
                    center = Offset(cx, cy),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = if (isActive) 6f else 4f)
                )
                drawCircle(
                    color = Color.White.copy(alpha = 0.14f),
                    radius = outerR * 0.64f,
                    center = Offset(cx, cy),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2f)
                )
                drawLine(Color.White.copy(alpha = 0.12f), Offset(cx, cy - outerR * 0.85f), Offset(cx, cy + outerR * 0.85f), 2f)
                drawLine(Color.White.copy(alpha = 0.12f), Offset(cx - outerR * 0.85f, cy), Offset(cx + outerR * 0.85f, cy), 2f)

                val arrowR = outerR * 0.82f
                val sz = 10f
                val arrowColor = Color.White.copy(alpha = if (isActive) 0.9f else 0.55f)
                drawPath(Path().apply { moveTo(cx, cy - arrowR - sz); lineTo(cx - sz, cy - arrowR + 4f); lineTo(cx + sz, cy - arrowR + 4f); close() }, arrowColor)
                drawPath(Path().apply { moveTo(cx, cy + arrowR + sz); lineTo(cx - sz, cy + arrowR - 4f); lineTo(cx + sz, cy + arrowR - 4f); close() }, arrowColor)
                drawPath(Path().apply { moveTo(cx - arrowR - sz, cy); lineTo(cx - arrowR + 4f, cy - sz); lineTo(cx - arrowR + 4f, cy + sz); close() }, arrowColor)
                drawPath(Path().apply { moveTo(cx + arrowR + sz, cy); lineTo(cx + arrowR - 4f, cy - sz); lineTo(cx + arrowR - 4f, cy + sz); close() }, arrowColor)

                val kx = cx + knobX
                val ky = cy + knobY
                drawCircle(
                    color = accentColor.copy(alpha = if (isActive) 0.36f else 0.22f),
                    radius = 40f,
                    center = Offset(kx, ky)
                )
                drawCircle(
                    color = if (isActive) accentColor else Color(0xDD22284A),
                    radius = 30f,
                    center = Offset(kx, ky)
                )
                drawCircle(
                    color = Color.White,
                    radius = 30f,
                    center = Offset(kx, ky),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.5f)
                )
            }
        }
    }
}

@Composable
private fun ViceHoldArrowButton(
    icon: ImageVector,
    contentDescription: String,
    accent: Color,
    sizeDp: Int,
    tag: String,
    onPressChange: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    Surface(
        shape = CircleShape,
        color = if (pressed) accent.copy(alpha = 0.88f) else ViceGlass,
        border = BorderStroke(if (pressed) 3.dp else 2.dp, if (pressed) Color.White else accent.copy(alpha = 0.8f)),
        modifier = Modifier
            .size(sizeDp.dp)
            .scale(if (pressed) 0.92f else 1f)
            .testTag(tag)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onPressChange(true)
                    do {
                        val event = awaitPointerEvent()
                    } while (event.changes.any { it.pressed })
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
                modifier = Modifier.size((sizeDp * 0.50f).dp)
            )
        }
    }
}

@Composable
private fun ViceCircleHoldButton(
    icon: ImageVector,
    label: String,
    accent: Color,
    sizeDp: Int,
    tag: String,
    onPressChange: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    Surface(
        shape = CircleShape,
        color = if (pressed) accent.copy(alpha = 0.9f) else ViceGlass,
        border = BorderStroke(if (pressed) 3.dp else 2.dp, if (pressed) Color.White else accent),
        modifier = Modifier
            .size(sizeDp.dp)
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
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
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

@Composable
private fun ViceCircleTapButton(
    icon: ImageVector,
    contentDescription: String,
    ringColor: Color,
    sizeDp: Int,
    tag: String,
    label: String? = null,
    fillHighlight: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = if (fillHighlight) GoldCoin else ViceGlass,
        border = BorderStroke(2.2.dp, if (fillHighlight) Color.White else ringColor),
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .clickable { onClick() }
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = if (fillHighlight) DarkInk else ringColor,
                modifier = Modifier.size((if (label != null) sizeDp * 0.36f else sizeDp * 0.44f).dp)
            )
            if (label != null) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (fillHighlight) DarkInk else TextPrimary
                )
            }
        }
    }
}

@Composable
private fun VicePedalButton(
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
        shape = RoundedCornerShape(20.dp),
        color = if (pressed) accent.copy(alpha = 0.9f) else ViceGlass,
        border = BorderStroke(if (pressed) 3.dp else 2.dp, if (pressed) Color.White else accent),
        modifier = Modifier
            .width(widthDp.dp)
            .height(heightDp.dp)
            .scale(if (pressed) 0.94f else 1f)
            .testTag(tag)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onPressChange(true)
                    do {
                        val event = awaitPointerEvent()
                    } while (event.changes.any { it.pressed })
                    pressed = false
                    onPressChange(false)
                }
            }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            accent.copy(alpha = if (pressed) 0.3f else 0.16f),
                            Color.Transparent
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (pressed) DarkInk else Color.White,
                    modifier = Modifier.size(30.dp)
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

@Composable
private fun RadarMinimap(
    hud: OpenWorldHudSnapshot,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = Color(0xCC0D1024),
        border = BorderStroke(2.5.dp, VicePink),
        modifier = Modifier
            .size(100.dp)
            .clip(CircleShape)
            .clickable { onClick() }
            .testTag("radar_minimap")
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            val r = minOf(w, h) / 2f

            drawCircle(
                ViceRing.copy(alpha = 0.2f),
                r * 0.65f,
                Offset(cx, cy),
                style = androidx.compose.ui.graphics.drawscope.Stroke(1.5f)
            )
            drawLine(Color.White.copy(alpha = 0.14f), Offset(cx, 0f), Offset(cx, h), 1.5f)
            drawLine(Color.White.copy(alpha = 0.14f), Offset(0f, cy), Offset(w, cy), 1.5f)

            hud.minimapCars.forEach { dot ->
                val dx = cx + dot.relX * r * 0.9f
                val dy = cy + dot.relZ * r * 0.9f
                drawCircle(
                    color = if (dot.isPlayerVehicle) CyberMint else Color(0xFFFF8A65),
                    radius = if (dot.isPlayerVehicle) 6f else 4.5f,
                    center = Offset(dx, dy)
                )
            }

            val cpX = hud.checkpointRelX
            val cpZ = hud.checkpointRelZ
            if (cpX != null && cpZ != null) {
                drawCircle(
                    color = GoldCoin,
                    radius = 7.5f,
                    center = Offset(cx + cpX * r * 0.9f, cy + cpZ * r * 0.9f)
                )
            }

            val tri = Path().apply {
                moveTo(cx, cy - 8f)
                lineTo(cx - 6f, cy + 6f)
                lineTo(cx + 6f, cy + 6f)
                close()
            }
            drawPath(tri, Color.White)
        }
    }
}

@Composable
fun QuickMapSheet(
    hud: OpenWorldHudSnapshot,
    onTeleport: (TeleportDestination) -> Unit,
    onTeleportCoords: (Double, Double) -> Unit,
    onDismiss: () -> Unit
) {
    val worldSpan = 500_000.0 // -500 km to +500 km (1000 km total!)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .clickable(onClick = onDismiss)
            .padding(horizontal = 16.dp, vertical = 20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = SurfaceGlassElevated,
            border = BorderStroke(2.dp, VicePink),
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .clickable(enabled = false, onClick = {})
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "1000 KM MEGA WORLD MAP",
                            style = MaterialTheme.typography.titleLarge,
                            color = TextPrimary
                        )
                        Text(
                            text = "Tap anywhere on map to teleport • ${String.format("%.1f km, %.1f km", hud.worldX / 1000.0, hud.worldZ / 1000.0)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = CyberCyan
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close map", tint = TextSecondary)
                    }
                }

                // Giant Interactive 1000 km World Map Canvas!
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF15201B))
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val nx = ((down.position.x / size.width) * 2f - 1f).coerceIn(-0.98f, 0.98f)
                                val nz = ((down.position.y / size.height) * 2f - 1f).coerceIn(-0.98f, 0.98f)
                                onTeleportCoords(nx * worldSpan, nz * worldSpan)
                            }
                        }
                        .testTag("mega_world_map_canvas")
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val w = size.width
                        val h = size.height
                        val cx = w / 2f
                        val cy = h / 2f

                        // Off-road hills & desert shading quadrants
                        drawRect(color = Color(0xFF2B281B), size = size)

                        // 100 km grid lines
                        for (i in 1..9) {
                            val gx = w * i / 10f
                            val gy = h * i / 10f
                            drawLine(Color.White.copy(alpha = 0.08f), Offset(gx, 0f), Offset(gx, h), 1.5f)
                            drawLine(Color.White.copy(alpha = 0.08f), Offset(0f, gy), Offset(w, gy), 1.5f)
                        }

                        // Repeating Rajnish Joshi satellite cities across the entire 1000km span!
                        val satStep = 5
                        for (ix in -satStep..satStep) {
                            for (iz in -satStep..satStep) {
                                val sx = cx + (ix * 90_000.0 / worldSpan).toFloat() * cx
                                val sy = cy + (iz * 90_000.0 / worldSpan).toFloat() * cy
                                drawCircle(
                                    color = if (ix == 0 && iz == 0) CyberCyan.copy(alpha = 0.45f) else VicePink.copy(alpha = 0.25f),
                                    radius = if (ix == 0 && iz == 0) 22f else 9f,
                                    center = Offset(sx, sy)
                                )
                            }
                        }

                        // 1000 km North-South & East-West Expressways!
                        drawLine(GoldCoin.copy(alpha = 0.85f), Offset(cx, 0f), Offset(cx, h), 5f)
                        drawLine(GoldCoin.copy(alpha = 0.85f), Offset(0f, cy), Offset(w, cy), 5f)

                        // Central RAJNISH JOSHI CITY HQ marker
                        drawCircle(CyberCyan, radius = 11f, center = Offset(cx, cy))
                        drawCircle(Color.White, radius = 5f, center = Offset(cx, cy))

                        // Off-road hills zone marker
                        val ox = cx + (2200.0 / worldSpan).toFloat() * cx + 44f
                        val oy = cy - 28f
                        drawCircle(Color(0xFFFF9800).copy(alpha = 0.7f), radius = 8f, center = Offset(ox, oy))

                        // Far 250 km Sector City marker
                        val fx = cx + (250_000.0 / worldSpan).toFloat() * cx
                        val fy = cy + (-250_000.0 / worldSpan).toFloat() * cy
                        drawCircle(VicePink, radius = 9f, center = Offset(fx, fy))

                        // Live pulsing Player Pin
                        val px = (cx + (hud.worldX / worldSpan).toFloat() * cx).coerceIn(10f, w - 10f)
                        val py = (cy + (hud.worldZ / worldSpan).toFloat() * cy).coerceIn(10f, h - 10f)
                        drawCircle(CyberMint.copy(alpha = 0.35f), radius = 18f, center = Offset(px, py))
                        drawCircle(CyberMint, radius = 8f, center = Offset(px, py))
                        drawCircle(Color.White, radius = 8f, center = Offset(px, py), style = androidx.compose.ui.graphics.drawscope.Stroke(2.5f))
                    }

                    // Legend overlay pills
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        MapLegendDot(CyberMint, "YOU")
                        MapLegendDot(CyberCyan, "CITY")
                        MapLegendDot(GoldCoin, "HIGHWAY")
                        MapLegendDot(VicePink, "CITIES")
                    }
                }

                // 2x2 Quick Teleport Zone Grid
                val destinations = TeleportDestination.entries
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        destinations.take(2).forEach { dest ->
                            QuickJumpTile(dest, Modifier.weight(1f)) { onTeleport(dest) }
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        destinations.drop(2).forEach { dest ->
                            QuickJumpTile(dest, Modifier.weight(1f)) { onTeleport(dest) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MapLegendDot(color: Color, label: String) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xCC0D1024)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(color))
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White)
        }
    }
}

@Composable
private fun QuickJumpTile(
    dest: TeleportDestination,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = SurfaceGlass,
        border = BorderStroke(1.dp, BorderGlow),
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .testTag("teleport_${dest.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = GoldCoin, modifier = Modifier.size(20.dp))
            Column {
                Text(dest.title, style = MaterialTheme.typography.labelSmall, color = TextPrimary, maxLines = 1)
                Text(dest.subtitle, style = MaterialTheme.typography.labelSmall, color = TextSecondary, maxLines = 1)
            }
        }
    }
}

@Composable
fun PauseOverlay(
    isMuted: Boolean,
    onResume: () -> Unit,
    onToggleMute: () -> Unit,
    onHome: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = SurfaceGlassElevated,
            border = BorderStroke(1.5.dp, VicePink),
            modifier = Modifier.fillMaxWidth(0.86f)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    text = stringResource(R.string.paused_label),
                    style = MaterialTheme.typography.displayMedium,
                    color = TextPrimary
                )
                Button(
                    onClick = onResume,
                    colors = ButtonDefaults.buttonColors(containerColor = SaffronFire),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("resume_button")
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = TextPrimary)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.resume_label), style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onToggleMute,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, BorderGlow),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                ) {
                    Icon(
                        imageVector = if (isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = TextPrimary
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isMuted) "SOUND OFF" else "SOUND ON", style = MaterialTheme.typography.labelLarge, color = TextPrimary)
                }
                OutlinedButton(
                    onClick = onHome,
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.dp, BorderGlow),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("pause_home_button")
                ) {
                    Text(stringResource(R.string.home_label), style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun HudIconBtn(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    tag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = ViceGlass,
        border = BorderStroke(1.dp, BorderGlow)
    ) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.testTag(tag)
        ) {
            Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(22.dp))
        }
    }
}
