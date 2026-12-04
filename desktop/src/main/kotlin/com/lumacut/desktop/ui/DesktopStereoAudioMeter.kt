package com.lumacut.desktop.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lumacut.desktop.state.DesktopEditorUiState
import com.lumacut.desktop.theme.ActiveRail
import com.lumacut.desktop.theme.BorderHairline
import com.lumacut.desktop.theme.MeterAmber
import com.lumacut.desktop.theme.MeterGreen
import com.lumacut.desktop.theme.MeterRed
import com.lumacut.desktop.theme.ObsidianBg
import com.lumacut.desktop.theme.SilverMuted
import com.lumacut.desktop.theme.SlateDim
import kotlin.math.abs
import kotlin.math.sin

/**
 * Vertical Stereo L/R Audio Level Meter (0 dB to -60 dB) docked on the right edge
 * of the Windows Timeline 1 card — directly modeled on the uploaded desktop screenshots.
 * Reacts smoothly to playback position, active clip/audio track gain, and global mute state.
 */
@Composable
fun DesktopStereoAudioMeter(
    state: DesktopEditorUiState,
    modifier: Modifier = Modifier
) {
    // Compute live stereo RMS approximation from active tracks & global mute state
    val activeVideo = state.timeline.videoClipAt(state.playheadMs)?.clip
    val activeAudios = state.timeline.audioClips.filter {
        state.playheadMs >= it.startTimeMs && state.playheadMs <= it.endTimeMs
    }
    val videoGain = if (activeVideo != null && !state.timeline.muteAllImportedVideos && !activeVideo.isMuted) {
        activeVideo.volume
    } else 0f
    val audioGain = activeAudios.maxOfOrNull { if (it.isMuted) 0f else it.volume } ?: 0f
    val combinedGain = maxOf(videoGain, audioGain).coerceIn(0f, 1.5f)

    val phase = state.playheadMs / 95.0
    val leftLevel = if (state.isPlaying && combinedGain > 0.01f) {
        val mod = 0.56f + 0.32f * abs(sin(phase)).toFloat() + 0.12f * abs(sin(phase * 2.7)).toFloat()
        (mod * combinedGain).coerceIn(0.05f, 0.96f)
    } else 0f
    val rightLevel = if (state.isPlaying && combinedGain > 0.01f) {
        val mod = 0.52f + 0.34f * abs(sin(phase * 1.13 + 0.6)).toFloat() + 0.12f * abs(sin(phase * 3.1)).toFloat()
        (mod * combinedGain).coerceIn(0.05f, 0.96f)
    } else 0f

    Column(
        modifier = modifier
            .width(56.dp)
            .fillMaxHeight()
            .background(ObsidianBg.copy(alpha = 0.6f))
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .testTag("desktop_stereo_audio_meter"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = if (state.timeline.muteAllImportedVideos && audioGain == 0f) "MUTE" else "dB",
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            color = if (state.timeline.muteAllImportedVideos && audioGain == 0f) MeterRed else SilverMuted,
            fontSize = 9.sp
        )

        Row(
            modifier = Modifier.weight(1f).fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            // dB Scale Labels
            Column(
                modifier = Modifier.fillMaxHeight(),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                listOf("0", "-6", "-12", "-24", "-48", "-60").forEach { mark ->
                    Text(
                        text = mark,
                        fontSize = 8.sp,
                        fontFamily = FontFamily.Monospace,
                        color = SlateDim
                    )
                }
            }

            // Paired L / R Meter Bars
            Canvas(modifier = Modifier.weight(1f).fillMaxHeight()) {
                val barGap = 3.dp.toPx()
                val barWidth = ((size.width - barGap) / 2f).coerceAtLeast(4f)
                val fullHeight = size.height

                val meterBrush = Brush.verticalGradient(
                    0.0f to MeterRed,
                    0.18f to MeterAmber,
                    0.45f to MeterGreen,
                    1.0f to MeterGreen.copy(alpha = 0.7f)
                )

                listOf(leftLevel, rightLevel).forEachIndexed { idx, level ->
                    val x = idx * (barWidth + barGap)
                    // Background track
                    drawRoundRect(
                        color = ActiveRail,
                        topLeft = Offset(x, 0f),
                        size = Size(barWidth, fullHeight),
                        cornerRadius = CornerRadius(2.dp.toPx())
                    )
                    // Active level bar rising from bottom
                    if (level > 0.01f) {
                        val barH = fullHeight * level
                        drawRoundRect(
                            brush = meterBrush,
                            topLeft = Offset(x, fullHeight - barH),
                            size = Size(barWidth, barH),
                            cornerRadius = CornerRadius(2.dp.toPx())
                        )
                    }
                    // Subtle segmentation ticks
                    val segments = 16
                    for (s in 1 until segments) {
                        val y = (fullHeight / segments) * s
                        drawLine(
                            color = ObsidianBg.copy(alpha = 0.65f),
                            start = Offset(x, y),
                            end = Offset(x + barWidth, y),
                            strokeWidth = 1.dp.toPx()
                        )
                    }
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("L", fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = SilverMuted)
            Text("R", fontSize = 9.sp, fontFamily = FontFamily.Monospace, color = SilverMuted)
        }
    }
}
