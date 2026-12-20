package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AccessoryStyle
import com.example.model.AvatarPose
import com.example.model.OutfitPreset
import com.example.model.SkinTone
import com.example.ui.GameUiState
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.DarkInk
import com.example.ui.theme.SaffronFire
import com.example.ui.theme.SurfaceGlass
import com.example.ui.theme.SurfaceGlassElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun AvatarStudioOverlay(
    state: GameUiState,
    onBack: () -> Unit,
    onOpenFaceSheet: () -> Unit,
    onSelectPose: (AvatarPose) -> Unit,
    onSelectOutfit: (OutfitPreset) -> Unit,
    onSelectAccessory: (AccessoryStyle) -> Unit,
    onSelectSkinTone: (SkinTone) -> Unit,
    onNameChanged: (String) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = SurfaceGlass,
                border = BorderStroke(1.dp, BorderGlow)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("studio_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back_home),
                        tint = TextPrimary
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(20.dp),
                color = SurfaceGlass,
                border = BorderStroke(1.dp, CyberCyan.copy(alpha = 0.65f)),
                modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onOpenFaceSheet() }
                    .testTag("studio_face_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(18.dp))
                    Text(
                        text = stringResource(R.string.my_face),
                        style = MaterialTheme.typography.labelLarge,
                        color = TextPrimary
                    )
                }
            }
        }

        // Bottom customization panel leaving the upper half completely clear for the 3D Hero!
        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = SurfaceGlassElevated,
            border = BorderStroke(1.dp, BorderGlow),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Pose chips row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AvatarPose.entries.forEach { pose ->
                        val selected = state.previewPose == pose
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) CyberCyan else SurfaceGlass,
                            border = BorderStroke(1.dp, if (selected) CyberCyan else BorderGlow),
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onSelectPose(pose) }
                                .testTag("pose_${pose.name.lowercase()}")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = pose.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) DarkInk else TextSecondary
                                )
                            }
                        }
                    }
                }

                // Outfit color swatches
                SectionLabel("OUTFIT")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutfitPreset.entries.forEach { outfit ->
                        val selected = state.avatar.outfit == outfit
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(Color(outfit.previewHex))
                                .border(
                                    width = if (selected) 3.dp else 1.5.dp,
                                    color = if (selected) Color.White else Color.White.copy(alpha = 0.25f),
                                    shape = CircleShape
                                )
                                .clickable { onSelectOutfit(outfit) }
                                .testTag("outfit_${outfit.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = outfit.displayName,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }

                // Head accessories
                SectionLabel("STYLE")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AccessoryStyle.entries.forEach { acc ->
                        val selected = state.avatar.accessory == acc
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) SaffronFire else SurfaceGlass,
                            border = BorderStroke(1.dp, if (selected) Color.White.copy(alpha = 0.5f) else BorderGlow),
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onSelectAccessory(acc) }
                                .testTag("acc_${acc.name.lowercase()}")
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = acc.displayName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = TextPrimary
                                )
                            }
                        }
                    }
                }

                // Skin Tone + Name row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SkinTone.entries.forEach { skin ->
                            val selected = state.avatar.skinTone == skin
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(Color(skin.previewHex))
                                    .border(
                                        width = if (selected) 3.dp else 1.dp,
                                        color = if (selected) CyberCyan else BorderGlow,
                                        shape = CircleShape
                                    )
                                    .clickable { onSelectSkinTone(skin) }
                                    .testTag("skin_${skin.name.lowercase()}")
                            )
                        }
                    }
                }

                // Hero name + Done row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = state.avatar.playerName,
                        onValueChange = onNameChanged,
                        singleLine = true,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.player_name_hint),
                                color = TextSecondary
                            )
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = CyberCyan,
                            unfocusedBorderColor = BorderGlow,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hero_name_input")
                    )

                    Button(
                        onClick = onBack,
                        colors = ButtonDefaults.buttonColors(containerColor = SaffronFire),
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("studio_done_button")
                    ) {
                        Text(
                            text = stringResource(R.string.done_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = TextPrimary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        color = TextSecondary
    )
}
