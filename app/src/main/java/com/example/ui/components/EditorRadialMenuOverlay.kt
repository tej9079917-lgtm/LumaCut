package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FilterVintage
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.FeatureHelpTopic
import com.example.ui.theme.CinemaAmber
import com.example.ui.theme.OnAmber
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioCard
import com.example.ui.theme.StudioInk
import com.example.ui.theme.StudioMuted
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.StudioRose
import com.example.ui.theme.StudioTeal
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

enum class RadialToolAction(
    val label: String,
    val icon: ImageVector,
    val accentColor: Color
) {
    SPLIT("Split", Icons.Rounded.ContentCut, CinemaAmber),
    DUPLICATE("Duplicate", Icons.Rounded.ContentCopy, StudioTeal),
    DELETE("Delete", Icons.Rounded.Delete, StudioRose),
    TRANSITION("Transition", Icons.Rounded.AutoAwesome, Color(0xFFA855F7)),
    TRIM("Trim", Icons.Rounded.Tune, Color(0xFF38BDF8)),
    AUDIO("Audio FX", Icons.Rounded.Equalizer, Color(0xFF34D399)),
    FILTERS("Filters", Icons.Rounded.FilterVintage, Color(0xFFFB923C)),
    SPEED("Speed", Icons.Rounded.Speed, Color(0xFFFACC15))
}

/**
 * Floating trigger pill shown on the main editor stage whenever a clip or layer is selected.
 */
@Composable
fun RadialMenuTriggerButton(
    selectedClipName: String,
    isOpen: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .shadow(10.dp, RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp))
            .background(if (isOpen) CinemaAmber else StudioCard.copy(alpha = 0.94f))
            .border(
                width = 1.2.dp,
                color = if (isOpen) CinemaAmber else CinemaAmber.copy(alpha = 0.65f),
                shape = RoundedCornerShape(24.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp)
            .testTag("radial_menu_trigger_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = if (isOpen) Icons.Rounded.Close else Icons.Rounded.Widgets,
            contentDescription = if (isOpen) "Close Radial Tool Wheel" else "Open Radial Tool Wheel",
            tint = if (isOpen) OnAmber else CinemaAmber,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = if (isOpen) "Close Wheel" else "Quick Tools",
            style = MaterialTheme.typography.labelMedium,
            color = if (isOpen) OnAmber else StudioInk,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Spring-animated Radial Menu Overlay displayed over the main editor screen when a clip
 * is selected, giving 1-tap circular access to Split, Duplicate, Delete, Transition, Trim,
 * Audio FX, Filters, and Speed.
 */
@Composable
fun EditorRadialMenuOverlay(
    visible: Boolean,
    selectedClipTitle: String,
    selectedClipSubtitle: String,
    canSplit: Boolean,
    canDelete: Boolean,
    canTransition: Boolean,
    onAction: (RadialToolAction) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val expandProgress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "radial_menu_expand"
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Box(
            modifier = Modifier
                .background(Color.Black.copy(alpha = 0.68f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
                .testTag("editor_radial_menu_overlay"),
            contentAlignment = Alignment.Center
        ) {
            // Top-right help button inside overlay
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FeatureHelpButton(
                    topic = FeatureHelpTopic.RADIAL_MENU,
                    compact = false
                )
            }

            // Radial Wheel Container
            Box(
                modifier = Modifier.size(320.dp),
                contentAlignment = Alignment.Center
            ) {
                // Outer subtle guide ring
                Box(
                    modifier = Modifier
                        .size((246f * expandProgress).coerceAtLeast(1f).dp)
                        .clip(CircleShape)
                        .border(1.5.dp, CinemaAmber.copy(alpha = 0.28f), CircleShape)
                )

                val actions = RadialToolAction.entries
                val radiusPx = 118.dp
                actions.forEachIndexed { index, action ->
                    val enabled = when (action) {
                        RadialToolAction.SPLIT -> canSplit
                        RadialToolAction.DELETE -> canDelete
                        RadialToolAction.TRANSITION -> canTransition
                        else -> true
                    }
                    val angleRad = (-90.0 + (360.0 / actions.size) * index) * (PI / 180.0)
                    Box(
                        modifier = Modifier
                            .offset {
                                val r = radiusPx.toPx() * expandProgress
                                IntOffset(
                                    x = (cos(angleRad) * r).roundToInt(),
                                    y = (sin(angleRad) * r).roundToInt()
                                )
                            }
                            .graphicsLayer {
                                scaleX = (0.35f + 0.65f * expandProgress).coerceIn(0f, 1.15f)
                                scaleY = (0.35f + 0.65f * expandProgress).coerceIn(0f, 1.15f)
                                alpha = (if (enabled) 1f else 0.42f) * expandProgress.coerceIn(0f, 1f)
                            }
                    ) {
                        RadialActionNode(
                            action = action,
                            enabled = enabled,
                            onClick = {
                                if (enabled) {
                                    onAction(action)
                                    onDismiss()
                                }
                            }
                        )
                    }
                }

                // Central Hub with selected clip info & close trigger
                Column(
                    modifier = Modifier
                        .size(106.dp)
                        .shadow(12.dp, CircleShape)
                        .clip(CircleShape)
                        .background(StudioObsidian)
                        .border(2.dp, CinemaAmber, CircleShape)
                        .clickable(onClick = onDismiss)
                        .padding(10.dp)
                        .testTag("radial_menu_center_hub"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = selectedClipTitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = StudioInk,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = selectedClipSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = CinemaAmber,
                        fontSize = 10.sp,
                        maxLines = 1
                    )
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close radial menu",
                        tint = StudioMuted,
                        modifier = Modifier
                            .padding(top = 4.dp)
                            .size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun RadialActionNode(
    action: RadialToolAction,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp),
        modifier = Modifier
            .clickable(enabled = enabled, onClick = onClick)
            .testTag("radial_action_${action.name.lowercase()}")
    ) {
        Box(
            modifier = Modifier
                .size(50.dp)
                .shadow(8.dp, CircleShape)
                .clip(CircleShape)
                .background(StudioCard)
                .border(
                    width = 1.5.dp,
                    color = if (enabled) action.accentColor else StudioBorder,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = action.icon,
                contentDescription = action.label,
                tint = if (enabled) action.accentColor else StudioMuted,
                modifier = Modifier.size(22.dp)
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(StudioObsidian.copy(alpha = 0.88f))
                .padding(horizontal = 6.dp, vertical = 1.dp)
        ) {
            Text(
                text = action.label,
                fontSize = 10.sp,
                color = if (enabled) StudioInk else StudioMuted,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
