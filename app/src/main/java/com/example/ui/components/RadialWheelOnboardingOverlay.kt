package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.SwipeRight
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ActiveRail
import com.example.ui.theme.AiGradientCyan
import com.example.ui.theme.AiGradientPink
import com.example.ui.theme.AiGradientViolet
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ChalkWhite
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.CoralBright
import com.example.ui.theme.CoralRed
import com.example.ui.theme.InspectorCharcoal
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OnCoral
import com.example.ui.theme.SilverMuted
import com.example.ui.theme.StudioSlate
import com.example.ui.theme.TrackOverlayEmerald
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private data class WheelOnboardingStep(
    val badge: String,
    val title: String,
    val description: String,
    val gestureHint: String,
    val icon: ImageVector,
    val accent: Color
)

private val wheelOnboardingSteps = listOf(
    WheelOnboardingStep(
        badge = "STEP 1 OF 4 · RADIAL WHEEL",
        title = "Drag to Spin the Tool Wheel",
        description = "Drag your thumb anywhere along the radial ring to spin smoothly between Media, Layer, Audio, and REC with tactile spring detents.",
        gestureHint = "Circular thumb drag • Release for haptic spring snap",
        icon = Icons.Default.TouchApp,
        accent = CoralBright
    ),
    WheelOnboardingStep(
        badge = "STEP 2 OF 4 · WHEEL MODES",
        title = "Switch Layer & AI Rings",
        description = "Tap Layer to flip to the white Overlay ring (Video PiP, Effects, Text, Handwriting), or tap the glowing AI center hub for Auto-Captions, TTS, and Cutout.",
        gestureHint = "Tap Layer or Center AI • Tap × to return to Main ring",
        icon = Icons.Default.AutoAwesome,
        accent = AiGradientCyan
    ),
    WheelOnboardingStep(
        badge = "STEP 3 OF 4 · TIMELINE NAVIGATION",
        title = "Scrub & Pinch to Zoom",
        description = "Slide horizontally across the bottom timeline to scrub frame-by-frame under the coral playhead, or pinch with two fingers to zoom in for surgical cuts.",
        gestureHint = "1-finger scrub • 2-finger pinch zoom • Tap Jump Start",
        icon = Icons.Default.SwipeRight,
        accent = CinemaAmber
    ),
    WheelOnboardingStep(
        badge = "STEP 4 OF 4 · CLIP CUTTING",
        title = "Split & Trim at the Playhead",
        description = "Position the coral playhead over any clip and tap the Scissor Split button on the left utility rail to slice immediately, or drag clip handles to trim.",
        gestureHint = "Left Rail Scissors = Instant Split • Tap clip for Trim & FX",
        icon = Icons.Default.ContentCut,
        accent = TrackOverlayEmerald
    )
)

/**
 * Interactive 4-step spotlight onboarding overlay for the Android KineMaster-style
 * landscape radial wheel editor. Auto-shows once on first entry and can be replayed
 * anytime via the '?' Help icon beside the radial wheel.
 */
@Composable
fun RadialWheelOnboardingOverlay(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    var stepIndex by remember { mutableIntStateOf(0) }
    val step = wheelOnboardingSteps[stepIndex]

    val infiniteTransition = rememberInfiniteTransition(label = "wheel_onboarding_cue")
    val animPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "gesture_phase"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .clickable(enabled = true, onClick = {})
            .padding(horizontal = 24.dp, vertical = 14.dp)
            .testTag("radial_onboarding_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 660.dp)
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(InspectorCharcoal)
                .border(1.5.dp, step.accent.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                .padding(18.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Live Animated Gesture Illustration Canvas
            Box(
                modifier = Modifier
                    .size(144.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(ObsidianBg)
                    .border(1.dp, BorderHairline, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                GestureAnimationCanvas(
                    stepIndex = stepIndex,
                    phase = animPhase,
                    accent = step.accent,
                    modifier = Modifier.fillMaxSize().padding(12.dp)
                )
                Icon(
                    imageVector = if (stepIndex == 1) Icons.Default.Layers else step.icon,
                    contentDescription = step.title,
                    tint = step.accent,
                    modifier = Modifier.size(28.dp)
                )
            }

            // Right: Step Copy, Dots & Action Controls
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = step.badge,
                        style = MaterialTheme.typography.labelSmall,
                        color = step.accent,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("radial_onboarding_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close gesture guide",
                            tint = SilverMuted,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                AnimatedContent(targetState = step, label = "onboarding_copy") { current ->
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = current.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = ChalkWhite,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = current.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = SilverMuted
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(StudioSlate)
                                .border(1.dp, current.accent.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = current.gestureHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = ChalkWhite
                            )
                        }
                    }
                }

                // Interactive Step Dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    wheelOnboardingSteps.indices.forEach { idx ->
                        val active = idx == stepIndex
                        Box(
                            modifier = Modifier
                                .height(7.dp)
                                .width(if (active) 22.dp else 7.dp)
                                .clip(CircleShape)
                                .background(if (active) step.accent else ActiveRail)
                                .clickable { stepIndex = idx }
                        )
                    }
                }

                // Bottom Controls (all >= 48dp accessible height)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (stepIndex > 0) {
                        OutlinedButton(
                            onClick = { stepIndex-- },
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("radial_onboarding_back_btn")
                        ) {
                            Text("Back", color = ChalkWhite)
                        }
                    } else {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("radial_onboarding_skip_btn")
                        ) {
                            Text("Skip", color = SilverMuted)
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Button(
                        onClick = {
                            if (stepIndex < wheelOnboardingSteps.lastIndex) {
                                stepIndex++
                            } else {
                                onDismiss()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CoralRed,
                            contentColor = OnCoral
                        ),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag("radial_onboarding_next_btn")
                    ) {
                        Text(
                            text = if (stepIndex < wheelOnboardingSteps.lastIndex) "Next Tip" else "Start Editing",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GestureAnimationCanvas(
    stepIndex: Int,
    phase: Float,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val radius = size.minDimension * 0.42f

        when (stepIndex) {
            0 -> {
                // Animated rotating arc & orbiting thumb dot for drag-to-spin wheel
                drawCircle(
                    color = BorderHairline,
                    radius = radius,
                    center = Offset(cx, cy),
                    style = Stroke(width = 8.dp.toPx())
                )
                val sweepStart = -90f + phase * 360f
                drawArc(
                    color = accent,
                    startAngle = sweepStart,
                    sweepAngle = 110f,
                    useCenter = false,
                    topLeft = Offset(cx - radius, cy - radius),
                    size = Size(radius * 2f, radius * 2f),
                    style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
                )
                val rad = ((sweepStart + 110f) * PI / 180.0)
                val tx = cx + (radius * cos(rad)).toFloat()
                val ty = cy + (radius * sin(rad)).toFloat()
                drawCircle(color = ChalkWhite, radius = 6.dp.toPx(), center = Offset(tx, ty))
            }
            1 -> {
                // Pulsing gradient AI / Layer concentric rings
                val pulse = 0.85f + 0.25f * sin(phase * 2f * PI.toFloat())
                drawCircle(
                    brush = Brush.sweepGradient(listOf(AiGradientPink, AiGradientViolet, AiGradientCyan, AiGradientPink)),
                    radius = radius * pulse.coerceIn(0.75f, 1.05f),
                    center = Offset(cx, cy),
                    style = Stroke(width = 5.dp.toPx())
                )
                drawCircle(
                    color = ChalkWhite.copy(alpha = 0.22f),
                    radius = radius * 0.56f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
            2 -> {
                // Animated timeline scrub bar + moving playhead needle
                val trackTop = cy - 12.dp.toPx()
                val trackH = 24.dp.toPx()
                drawRect(
                    color = ActiveRail,
                    topLeft = Offset(8.dp.toPx(), trackTop),
                    size = Size(size.width - 16.dp.toPx(), trackH)
                )
                val playheadX = 14.dp.toPx() + (size.width - 28.dp.toPx()) * phase
                drawLine(
                    color = accent,
                    start = Offset(playheadX, 10.dp.toPx()),
                    end = Offset(playheadX, size.height - 10.dp.toPx()),
                    strokeWidth = 3.dp.toPx(),
                    cap = StrokeCap.Round
                )
                drawCircle(color = accent, radius = 5.dp.toPx(), center = Offset(playheadX, 10.dp.toPx()))
            }
            else -> {
                // Animated split clip separating into two halves at playhead
                val gap = (phase * 14.dp.toPx()).coerceAtMost(12.dp.toPx())
                val halfW = (size.width / 2f) - 10.dp.toPx() - gap / 2f
                val clipH = 26.dp.toPx()
                val clipY = cy - clipH / 2f
                drawRect(
                    color = accent.copy(alpha = 0.4f),
                    topLeft = Offset(8.dp.toPx(), clipY),
                    size = Size(halfW.coerceAtLeast(10f), clipH)
                )
                drawRect(
                    color = accent.copy(alpha = 0.4f),
                    topLeft = Offset(cx + gap / 2f, clipY),
                    size = Size(halfW.coerceAtLeast(10f), clipH)
                )
                drawLine(
                    color = CoralBright,
                    start = Offset(cx, 8.dp.toPx()),
                    end = Offset(cx, size.height - 8.dp.toPx()),
                    strokeWidth = 2.5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
        }
    }
}
