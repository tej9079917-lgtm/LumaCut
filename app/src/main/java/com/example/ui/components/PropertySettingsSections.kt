package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ScreenRotation
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.EditorPropertySettings
import com.example.data.PhotoDisplayMode
import com.example.ui.theme.ActiveRail
import com.example.ui.theme.AiGradientPink
import com.example.ui.theme.AiGradientViolet
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.CoralBright
import com.example.ui.theme.CoralContainer
import com.example.ui.theme.CoralGradientEnd
import com.example.ui.theme.CoralGradientStart
import com.example.ui.theme.CoralRed
import com.example.ui.theme.InspectorCharcoal
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.StudioSlate
import java.util.Locale

/**
 * Grouped Property Settings cards modeled on the uploaded mobile video editor screenshots:
 * Common (Snap, Auto-Pin, Auto-Rotate visual selector), Project, Video Fades, and Audio.
 */
@Composable
fun PropertySettingsCommonCard(
    settings: EditorPropertySettings,
    onUpdate: ((EditorPropertySettings) -> EditorPropertySettings) -> Unit
) {
    PropertyGroupCard(title = "Common") {
        PropertySwitchRow(
            label = "Snap to screen",
            checked = settings.snapToScreen,
            onCheckedChange = { checked -> onUpdate { it.copy(snapToScreen = checked) } },
            testTag = "prop_snap_to_screen_switch"
        )
        PropertyDivider()
        PropertySwitchRow(
            label = "Snap to timeline",
            checked = settings.snapToTimeline,
            onCheckedChange = { checked -> onUpdate { it.copy(snapToTimeline = checked) } },
            testTag = "prop_snap_to_timeline_switch"
        )
        PropertyDivider()
        PropertySwitchRow(
            label = "Auto-Pin New Layers",
            checked = settings.autoPinNewLayers,
            onCheckedChange = { checked -> onUpdate { it.copy(autoPinNewLayers = checked) } },
            testTag = "prop_auto_pin_layers_switch"
        )
        PropertyDivider()

        // Orientation Header Row with Coral "New" Pill + Auto Rotate Toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Orientation",
                style = MaterialTheme.typography.bodyMedium,
                color = ChalkWhite
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.horizontalGradient(listOf(CoralGradientStart, CoralGradientEnd))
                    )
                    .padding(horizontal = 8.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "New",
                    style = MaterialTheme.typography.labelSmall,
                    color = ChalkWhite,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Icon(
                imageVector = Icons.Default.ScreenRotation,
                contentDescription = null,
                tint = if (settings.autoRotateEnabled) ChalkWhite else SilverMuted,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Auto Rotate",
                style = MaterialTheme.typography.bodySmall,
                color = if (settings.autoRotateEnabled) ChalkWhite else SilverMuted
            )
            Spacer(modifier = Modifier.width(8.dp))
            CoralSwitch(
                checked = settings.autoRotateEnabled,
                onCheckedChange = { checked -> onUpdate { it.copy(autoRotateEnabled = checked) } },
                testTag = "prop_auto_rotate_switch"
            )
        }

        // Visual Dual-Orientation Preview Card (matching uploaded screenshots)
        AutoRotateVisualCard(
            autoRotateEnabled = settings.autoRotateEnabled,
            onToggle = { onUpdate { it.copy(autoRotateEnabled = !it.autoRotateEnabled) } }
        )
    }
}

@Composable
private fun AutoRotateVisualCard(
    autoRotateEnabled: Boolean,
    onToggle: () -> Unit
) {
    val borderColor = if (autoRotateEnabled) ChalkWhite.copy(alpha = 0.85f) else BorderHairline
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(ObsidianBg.copy(alpha = 0.7f))
            .border(
                width = if (autoRotateEnabled) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable { onToggle() }
            .padding(vertical = 18.dp, horizontal = 16.dp)
            .testTag("prop_auto_rotate_visual_card")
    ) {
        // Checkmark circle top-right when enabled
        if (autoRotateEnabled) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(ChalkWhite),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Auto Rotate Active",
                    tint = ObsidianBg,
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .width(204.dp)
                    .height(92.dp)
            ) {
                // Portrait phone wireframe (CapCut-style portrait layout)
                val pLeft = 10.dp.toPx()
                val pTop = 6.dp.toPx()
                val pWidth = 52.dp.toPx()
                val pHeight = 82.dp.toPx()
                drawRoundRect(
                    color = Color(0xFF23242C),
                    topLeft = Offset(pLeft, pTop),
                    size = Size(pWidth, pHeight),
                    cornerRadius = CornerRadius(8.dp.toPx())
                )
                drawRoundRect(
                    color = Color(0xFF565A68),
                    topLeft = Offset(pLeft, pTop),
                    size = Size(pWidth, pHeight),
                    cornerRadius = CornerRadius(8.dp.toPx()),
                    style = Stroke(width = 1.5.dp.toPx())
                )
                // Portrait preview box
                drawRoundRect(
                    color = Color(0xFF8C909E),
                    topLeft = Offset(pLeft + 5.dp.toPx(), pTop + 10.dp.toPx()),
                    size = Size(pWidth - 10.dp.toPx(), 34.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx())
                )
                // Portrait timeline bars
                drawRoundRect(
                    color = Color(0xFFCECFD6),
                    topLeft = Offset(pLeft + 6.dp.toPx(), pTop + 50.dp.toPx()),
                    size = Size(pWidth - 14.dp.toPx(), 8.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx())
                )
                drawRoundRect(
                    color = Color(0xFF6B6F7E),
                    topLeft = Offset(pLeft + 6.dp.toPx(), pTop + 62.dp.toPx()),
                    size = Size(pWidth - 20.dp.toPx(), 5.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx())
                )

                // Curved rotation arrow between portrait and landscape phones
                val arrowPath = Path().apply {
                    moveTo(76.dp.toPx(), 16.dp.toPx())
                    quadraticTo(96.dp.toPx(), 10.dp.toPx(), 102.dp.toPx(), 30.dp.toPx())
                }
                drawPath(
                    path = arrowPath,
                    color = ChalkWhite,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
                // Arrowheads
                drawLine(ChalkWhite, Offset(76.dp.toPx(), 16.dp.toPx()), Offset(82.dp.toPx(), 12.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
                drawLine(ChalkWhite, Offset(76.dp.toPx(), 16.dp.toPx()), Offset(80.dp.toPx(), 22.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
                drawLine(ChalkWhite, Offset(102.dp.toPx(), 30.dp.toPx()), Offset(96.dp.toPx(), 26.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
                drawLine(ChalkWhite, Offset(102.dp.toPx(), 30.dp.toPx()), Offset(106.dp.toPx(), 24.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)

                // Landscape phone wireframe (KineMaster-style radial wheel + wide timeline)
                val lLeft = 104.dp.toPx()
                val lTop = 36.dp.toPx()
                val lWidth = 92.dp.toPx()
                val lHeight = 52.dp.toPx()
                drawRoundRect(
                    color = Color(0xFF23242C),
                    topLeft = Offset(lLeft, lTop),
                    size = Size(lWidth, lHeight),
                    cornerRadius = CornerRadius(8.dp.toPx())
                )
                drawRoundRect(
                    color = Color(0xFF565A68),
                    topLeft = Offset(lLeft, lTop),
                    size = Size(lWidth, lHeight),
                    cornerRadius = CornerRadius(8.dp.toPx()),
                    style = Stroke(width = 1.5.dp.toPx())
                )
                // Landscape preview box
                drawRoundRect(
                    color = Color(0xFF8C909E),
                    topLeft = Offset(lLeft + 8.dp.toPx(), lTop + 6.dp.toPx()),
                    size = Size(44.dp.toPx(), 24.dp.toPx()),
                    cornerRadius = CornerRadius(3.dp.toPx())
                )
                // Landscape signature radial wheel circle
                val wheelCenter = Offset(lLeft + 70.dp.toPx(), lTop + 18.dp.toPx())
                drawCircle(
                    color = Color(0xFF333642),
                    radius = 11.dp.toPx(),
                    center = wheelCenter
                )
                drawCircle(
                    brush = Brush.linearGradient(listOf(AiGradientPink, AiGradientViolet)),
                    radius = 5.dp.toPx(),
                    center = wheelCenter
                )
                // Landscape wide timeline strip
                drawRoundRect(
                    color = Color(0xFFCECFD6),
                    topLeft = Offset(lLeft + 8.dp.toPx(), lTop + 34.dp.toPx()),
                    size = Size(lWidth - 16.dp.toPx(), 7.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx())
                )
                drawRoundRect(
                    color = Color(0xFF6B6F7E),
                    topLeft = Offset(lLeft + 8.dp.toPx(), lTop + 43.dp.toPx()),
                    size = Size(lWidth - 28.dp.toPx(), 4.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx())
                )
            }

            Text(
                text = if (autoRotateEnabled) "Auto Rotate" else "Portrait Lock (Tap to enable Auto Rotate)",
                style = MaterialTheme.typography.titleSmall,
                color = if (autoRotateEnabled) ChalkWhite else SilverMuted,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Automatically switches between CapCut-style Portrait and KineMaster Radial Landscape when rotating.",
                style = MaterialTheme.typography.labelSmall,
                color = SilverMuted
            )
        }
    }
}

@Composable
fun PropertySettingsProjectCard(
    settings: EditorPropertySettings,
    onUpdate: ((EditorPropertySettings) -> EditorPropertySettings) -> Unit
) {
    PropertyGroupCard(title = "Project") {
        // Photo display mode
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Photo display mode",
                style = MaterialTheme.typography.bodyMedium,
                color = ChalkWhite
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PhotoDisplayMode.entries.forEach { mode ->
                    val active = settings.photoDisplayMode == mode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) CoralContainer else ActiveRail)
                            .border(
                                1.dp,
                                if (active) CoralRed else BorderHairline,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { onUpdate { it.copy(photoDisplayMode = mode) } }
                            .padding(vertical = 10.dp)
                            .testTag("prop_photo_mode_${mode.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (active) CoralBright else ChalkWhite
                        )
                    }
                }
            }
        }
        PropertyDivider()
        PropertyDurationSliderRow(
            label = "Default photo duration",
            valueSec = settings.defaultPhotoDurationSec,
            range = 1.0f..10.0f,
            onChange = { sec -> onUpdate { it.copy(defaultPhotoDurationSec = sec) } },
            testTag = "prop_photo_duration_slider"
        )
        PropertyDivider()
        PropertyDurationSliderRow(
            label = "Default transition duration",
            valueSec = settings.defaultTransitionDurationSec,
            range = 0.3f..3.0f,
            onChange = { sec -> onUpdate { it.copy(defaultTransitionDurationSec = sec) } },
            testTag = "prop_transition_duration_slider"
        )
    }
}

@Composable
fun PropertySettingsVideoCard(
    settings: EditorPropertySettings,
    onUpdate: ((EditorPropertySettings) -> EditorPropertySettings) -> Unit
) {
    PropertyGroupCard(title = "Video") {
        PropertySwitchRow(
            label = "Video Fade-in",
            checked = settings.videoFadeInEnabled,
            onCheckedChange = { checked -> onUpdate { it.copy(videoFadeInEnabled = checked) } },
            testTag = "prop_video_fade_in_switch"
        )
        AnimatedVisibility(visible = settings.videoFadeInEnabled) {
            PropertyDurationSliderRow(
                label = "Fade-in duration",
                valueSec = settings.videoFadeInSec,
                range = 0.25f..4.0f,
                onChange = { sec -> onUpdate { it.copy(videoFadeInSec = sec) } },
                testTag = "prop_video_fade_in_slider"
            )
        }
        PropertyDivider()
        PropertySwitchRow(
            label = "Video Fade-out",
            checked = settings.videoFadeOutEnabled,
            onCheckedChange = { checked -> onUpdate { it.copy(videoFadeOutEnabled = checked) } },
            testTag = "prop_video_fade_out_switch"
        )
        AnimatedVisibility(visible = settings.videoFadeOutEnabled) {
            PropertyDurationSliderRow(
                label = "Fade-out duration",
                valueSec = settings.videoFadeOutSec,
                range = 0.25f..4.0f,
                onChange = { sec -> onUpdate { it.copy(videoFadeOutSec = sec) } },
                testTag = "prop_video_fade_out_slider"
            )
        }
    }
}

@Composable
fun PropertySettingsAudioCard(
    settings: EditorPropertySettings,
    onUpdate: ((EditorPropertySettings) -> EditorPropertySettings) -> Unit
) {
    PropertyGroupCard(title = "Audio") {
        PropertySwitchRow(
            label = "Auto Master Volume",
            checked = settings.autoMasterVolume,
            onCheckedChange = { checked -> onUpdate { it.copy(autoMasterVolume = checked) } },
            testTag = "prop_auto_master_volume_switch"
        )
        PropertyDivider()
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Master Volume",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ChalkWhite
                )
                Text(
                    text = "${settings.masterVolumePercent}%",
                    style = MaterialTheme.typography.labelLarge,
                    color = CoralBright
                )
            }
            Slider(
                value = settings.masterVolumePercent.toFloat(),
                onValueChange = { v -> onUpdate { it.copy(masterVolumePercent = v.toInt().coerceIn(0, 200)) } },
                valueRange = 0f..200f,
                colors = SliderDefaults.colors(
                    thumbColor = ChalkWhite,
                    activeTrackColor = CoralRed,
                    inactiveTrackColor = ActiveRail
                ),
                modifier = Modifier.testTag("prop_master_volume_slider")
            )
        }
        PropertyDivider()
        PropertySwitchRow(
            label = "Audio Fade-in",
            checked = settings.audioFadeInEnabled,
            onCheckedChange = { checked -> onUpdate { it.copy(audioFadeInEnabled = checked) } },
            testTag = "prop_audio_fade_in_switch"
        )
        AnimatedVisibility(visible = settings.audioFadeInEnabled) {
            PropertyDurationSliderRow(
                label = "Audio fade-in duration",
                valueSec = settings.audioFadeInSec,
                range = 0.25f..4.0f,
                onChange = { sec -> onUpdate { it.copy(audioFadeInSec = sec) } },
                testTag = "prop_audio_fade_in_slider"
            )
        }
        PropertyDivider()
        PropertySwitchRow(
            label = "Audio Fade-out",
            checked = settings.audioFadeOutEnabled,
            onCheckedChange = { checked -> onUpdate { it.copy(audioFadeOutEnabled = checked) } },
            testTag = "prop_audio_fade_out_switch"
        )
        AnimatedVisibility(visible = settings.audioFadeOutEnabled) {
            PropertyDurationSliderRow(
                label = "Audio fade-out duration",
                valueSec = settings.audioFadeOutSec,
                range = 0.25f..4.0f,
                onChange = { sec -> onUpdate { it.copy(audioFadeOutSec = sec) } },
                testTag = "prop_audio_fade_out_slider"
            )
        }
    }
}

@Composable
private fun PropertyGroupCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(StudioSlate)
            .border(1.dp, BorderHairline, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = ChalkWhite,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )
        content()
    }
}

@Composable
private fun PropertySwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = ChalkWhite
        )
        CoralSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            testTag = testTag
        )
    }
}

@Composable
private fun CoralSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        colors = SwitchDefaults.colors(
            checkedThumbColor = ChalkWhite,
            checkedTrackColor = CoralRed,
            uncheckedThumbColor = SilverMuted,
            uncheckedTrackColor = ActiveRail,
            uncheckedBorderColor = BorderHairline
        ),
        modifier = Modifier.testTag(testTag)
    )
}

@Composable
private fun PropertyDurationSliderRow(
    label: String,
    valueSec: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    testTag: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                color = ChalkWhite
            )
            Text(
                text = String.format(Locale.US, "%.2fs", valueSec),
                style = MaterialTheme.typography.labelLarge,
                color = CoralBright
            )
        }
        Slider(
            value = valueSec.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = ChalkWhite,
                activeTrackColor = CoralRed,
                inactiveTrackColor = ActiveRail
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun PropertyDivider() {
    HorizontalDivider(
        color = BorderHairline.copy(alpha = 0.55f),
        thickness = 0.75.dp,
        modifier = Modifier.padding(vertical = 2.dp)
    )
}
