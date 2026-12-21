package com.chikachi.stagelog.core.designsystem

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
    val activeIcon: ImageVector = icon,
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
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (innerSheen != null) Modifier.background(innerSheen) else Modifier,
                    )
                    .padding(horizontal = 6.dp, vertical = 5.dp),
            ) {
                val itemCount = items.size.coerceAtLeast(1)
                val slotWidth = maxWidth / itemCount
                val slotWidthPx = with(LocalDensity.current) { slotWidth.toPx() }
                val selectedIndex = items.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
                val activePillColor = if (colors.isDark) Color(0xFF2C2C32) else Color.White

                // 1:1 free-hand drag tracking across the bottom pill bar (HasuTabi pattern)
                var isDragging by remember { mutableStateOf(false) }
                var dragOffsetPx by remember { mutableStateOf(0f) }
                var lastDragIndex by remember { mutableStateOf(selectedIndex) }

                val animatedIndicatorPx by animateFloatAsState(
                    targetValue = slotWidthPx * selectedIndex,
                    animationSpec = spring(
                        dampingRatio = 0.78f,
                        stiffness = 460f,
                    ),
                    label = "nav-pill-slide",
                )
                val currentIndicatorPx = if (isDragging) dragOffsetPx else animatedIndicatorPx
                val visualActiveIndex = if (isDragging && slotWidthPx > 0f) {
                    (dragOffsetPx / slotWidthPx).roundToInt().coerceIn(0, itemCount - 1)
                } else {
                    selectedIndex
                }

                // Single continuous sliding active capsule (100% GPU translationX, zero layout reflow)
                Surface(
                    modifier = Modifier
                        .width(slotWidth)
                        .fillMaxHeight()
                        .graphicsLayer {
                            translationX = currentIndicatorPx
                            val dragScale = if (isDragging) 1.03f else 1f
                            scaleX = dragScale
                            scaleY = dragScale
                        },
                    shape = pillShape,
                    color = activePillColor,
                    shadowElevation = if (colors.isDark) 0.dp else 2.dp,
                    border = BorderStroke(
                        width = 0.5.dp,
                        color = if (colors.isDark) {
                            Color.White.copy(alpha = 0.10f)
                        } else {
                            Color(0x14000000)
                        },
                    ),
                ) {}

                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(items, slotWidthPx, selectedIndex) {
                            detectHorizontalDragGestures(
                                onDragStart = { startOffset ->
                                    isDragging = true
                                    val maxOffset = slotWidthPx * (itemCount - 1)
                                    val initial = (startOffset.x - slotWidthPx / 2f).coerceIn(0f, maxOffset)
                                    dragOffsetPx = initial
                                    lastDragIndex = (initial / slotWidthPx).roundToInt().coerceIn(0, itemCount - 1)
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    val maxOffset = slotWidthPx * (itemCount - 1)
                                    dragOffsetPx = (dragOffsetPx + dragAmount).coerceIn(0f, maxOffset)
                                    val hoveredIndex = (dragOffsetPx / slotWidthPx).roundToInt().coerceIn(0, itemCount - 1)
                                    if (hoveredIndex != lastDragIndex) {
                                        lastDragIndex = hoveredIndex
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                },
                                onDragEnd = {
                                    val targetIdx = (dragOffsetPx / slotWidthPx).roundToInt().coerceIn(0, itemCount - 1)
                                    isDragging = false
                                    val targetItem = items.getOrNull(targetIdx)
                                    if (targetItem != null && targetItem.id != selectedId) {
                                        onSelect(targetItem.id)
                                    }
                                },
                                onDragCancel = {
                                    isDragging = false
                                },
                            )
                        },
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items.forEachIndexed { index, item ->
                        val isSelected = index == visualActiveIndex
                        val interactionSource = remember { MutableInteractionSource() }
                        val isPressed by interactionSource.collectIsPressedAsState()

                        val contentColor by animateColorAsState(
                            targetValue = if (isSelected) colors.accent else colors.muted,
                            animationSpec = tween(220, easing = FastOutSlowInEasing),
                            label = "tab-fg",
                        )
                        val pressScale by animateFloatAsState(
                            targetValue = if (isPressed) 0.92f else 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessHigh,
                            ),
                            label = "tab-press-scale",
                        )
                        val iconLift by animateDpAsState(
                            targetValue = if (isSelected) (-1.2).dp else 0.dp,
                            animationSpec = spring(
                                dampingRatio = 0.7f,
                                stiffness = 520f,
                            ),
                            label = "tab-icon-lift",
                        )
                        val iconPopScale = remember { Animatable(if (isSelected) 1.06f else 1f) }
                        var hasComposed by remember { mutableStateOf(false) }

                        LaunchedEffect(isSelected) {
                            if (!hasComposed) {
                                hasComposed = true
                                return@LaunchedEffect
                            }
                            if (isSelected) {
                                iconPopScale.snapTo(0.84f)
                                iconPopScale.animateTo(
                                    targetValue = 1.08f,
                                    animationSpec = spring(
                                        dampingRatio = 0.46f,
                                        stiffness = 620f,
                                    ),
                                )
                            } else {
                                iconPopScale.animateTo(
                                    targetValue = 0.96f,
                                    animationSpec = tween(180, easing = FastOutSlowInEasing),
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(pillShape)
                                .graphicsLayer {
                                    scaleX = pressScale
                                    scaleY = pressScale
                                }
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    enabled = visible,
                                ) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(item.id)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center,
                            ) {
                                Box(
                                    modifier = Modifier.graphicsLayer {
                                        val s = iconPopScale.value
                                        scaleX = s
                                        scaleY = s
                                        translationY = iconLift.toPx()
                                    },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Crossfade(
                                        targetState = isSelected,
                                        animationSpec = tween(180, easing = FastOutSlowInEasing),
                                        label = "tab-icon-crossfade",
                                    ) { active ->
                                        Icon(
                                            imageVector = if (active) item.activeIcon else item.icon,
                                            contentDescription = item.label,
                                            tint = contentColor,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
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
}
