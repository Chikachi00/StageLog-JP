package com.chikachi.stagelog.core.designsystem

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeChild

data class FloatingNavItem<T>(
    val id: T,
    val label: String,
    val icon: ImageVector,
)

@Composable
fun <T> FloatingPillNavBar(
    items: List<FloatingNavItem<T>>,
    selectedId: T,
    visible: Boolean,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    advancedMaterialEnabled: Boolean = true,
) {
    val colors = LocalStageLogColors.current
    val haptic = LocalHapticFeedback.current

    val offsetY by animateDpAsState(
        targetValue = if (visible) 0.dp else 112.dp,
        animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing),
        label = "floating-nav-offset",
    )
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing),
        label = "floating-nav-alpha",
    )

    val useGlass = advancedMaterialEnabled && hazeState != null && alpha > 0.01f
    val pillShape = RoundedCornerShape(999.dp)

    val navOuterBase = if (colors.isDark) Color(0xFF1E1E22) else Color(0xFFF2F3F5)
    val glassStyle = remember(navOuterBase, colors.isDark) {
        HazeStyle(
            backgroundColor = navOuterBase,
            tint = HazeTint(
                color = navOuterBase.copy(alpha = if (colors.isDark) 0.56f else 0.72f),
            ),
            fallbackTint = HazeTint(
                color = navOuterBase.copy(alpha = if (colors.isDark) 0.84f else 0.90f),
            ),
            blurRadius = 14.dp,
            noiseFactor = 0f,
        )
    }

    // Minimalist iOS-style frosted capsule border
    val borderStroke = if (useGlass) {
        BorderStroke(
            width = 0.85.dp,
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = if (colors.isDark) 0.24f else 0.92f),
                    Color.White.copy(alpha = if (colors.isDark) 0.08f else 0.45f),
                    colors.line.copy(alpha = if (colors.isDark) 0.35f else 0.75f),
                ),
            ),
        )
    } else {
        BorderStroke(0.85.dp, colors.line)
    }

    val innerSheen = if (useGlass) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = if (colors.isDark) 0.08f else 0.36f),
                Color.Transparent,
            ),
        )
    } else {
        null
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .graphicsLayer {
                translationY = offsetY.toPx()
                this.alpha = alpha
            },
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(pillShape)
                .then(
                    if (useGlass && hazeState != null) {
                        Modifier.hazeChild(state = hazeState, style = glassStyle)
                    } else {
                        Modifier
                    },
                ),
            shape = pillShape,
            color = if (useGlass) Color.Transparent else colors.surface.copy(alpha = 0.98f),
            border = borderStroke,
            shadowElevation = if (useGlass) 0.dp else 8.dp,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (innerSheen != null) Modifier.background(innerSheen) else Modifier,
                    )
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEach { item ->
                    val isSelected = item.id == selectedId
                    val activePillColor = if (colors.isDark) Color(0xFF2C2C32) else Color.White
                    val pillBg by animateColorAsState(
                        targetValue = if (isSelected) activePillColor else Color.Transparent,
                        animationSpec = tween(200),
                        label = "tab-bg",
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (isSelected) colors.accent else colors.muted,
                        animationSpec = tween(200),
                        label = "tab-fg",
                    )
                    val itemScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.02f else 0.98f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                        label = "tab-scale",
                    )

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .graphicsLayer {
                                scaleX = itemScale
                                scaleY = itemScale
                            }
                            .clip(pillShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                enabled = visible,
                            ) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(item.id)
                            },
                        shape = pillShape,
                        color = pillBg,
                        shadowElevation = if (isSelected && !colors.isDark) 2.dp else 0.dp,
                        border = if (isSelected) {
                            BorderStroke(
                                width = 0.5.dp,
                                color = if (colors.isDark) {
                                    Color.White.copy(alpha = 0.10f)
                                } else {
                                    Color(0x14000000)
                                },
                            )
                        } else {
                            null
                        },
                    ) {
                        Column(
                            modifier = Modifier.padding(vertical = 6.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = contentColor,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontSize = 10.sp,
                                    lineHeight = 13.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                ),
                                color = contentColor,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}
