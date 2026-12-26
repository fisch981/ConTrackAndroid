package de.fisch981.contrack.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import de.fisch981.contrack.ui.theme.ConTrackColors
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Ensures custom app micro-interactions remain visible even when Android Developer Options
 * disable system animations (ANIMATOR_DURATION_SCALE == 0f).
 */
object ForceMotionDurationScale : MotionDurationScale {
    override val scaleFactor: Float = 1f
}

/**
 * Segmented control with a GPU-accelerated sliding indicator pill (`graphicsLayer` translationX)
 * and subtle haptic feedback on selection change. Uses `BoxWithConstraints` so the pill is
 * positioned accurately on frame 1 (including in Paparazzi snapshots).
 */
@Composable
fun <T> TabPillSelector(
    items: List<T>,
    selectedItem: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val selectedIndex = items.indexOf(selectedItem).coerceAtLeast(0)
    val animIndex = remember { Animatable(selectedIndex.toFloat()) }

    LaunchedEffect(selectedIndex) {
        withContext(ForceMotionDurationScale) {
            animIndex.animateTo(
                targetValue = selectedIndex.toFloat(),
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            )
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ConTrackColors.Card)
            .border(1.dp, ConTrackColors.Border, RoundedCornerShape(10.dp))
            .padding(3.dp),
    ) {
        val segmentWidth = maxWidth / items.size
        val segmentWidthPx = with(density) { segmentWidth.toPx() }

        // Sliding indicator pill
        Box(
            modifier = Modifier
                .width(segmentWidth)
                .height(32.dp)
                .graphicsLayer {
                    translationX = animIndex.value * segmentWidthPx
                }
                .clip(RoundedCornerShape(8.dp))
                .background(accentColor.copy(alpha = 0.22f))
                .border(1.dp, accentColor.copy(alpha = 0.55f), RoundedCornerShape(8.dp)),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEach { item ->
                val isSelected = item == selectedItem
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(32.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            if (!isSelected) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelect(item)
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label(item),
                        fontSize = 12.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) accentColor else ConTrackColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 4.dp),
                    )
                }
            }
        }
    }
}

/**
 * Material 3 Switch wrapper adding a subtle GPU-accelerated squash/stretch pulse
 * and haptic feedback whenever toggled.
 */
@Composable
fun SquashSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    colors: SwitchColors = SwitchDefaults.colors(
        checkedThumbColor = ConTrackColors.CanvasBg,
        checkedTrackColor = ConTrackColors.CyanInternal,
    ),
) {
    val haptic = LocalHapticFeedback.current
    val scaleX = remember { Animatable(1f) }
    val scaleY = remember { Animatable(1f) }
    var isFirstComposition by remember { mutableStateOf(true) }

    LaunchedEffect(checked) {
        if (isFirstComposition) {
            isFirstComposition = false
            return@LaunchedEffect
        }
        withContext(ForceMotionDurationScale) {
            coroutineScope {
                launch {
                    scaleX.snapTo(1f)
                    scaleX.animateTo(1.14f, tween(durationMillis = 70, easing = FastOutSlowInEasing))
                    scaleX.animateTo(
                        1f,
                        spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMedium),
                    )
                }
                launch {
                    scaleY.snapTo(1f)
                    scaleY.animateTo(0.86f, tween(durationMillis = 70, easing = FastOutSlowInEasing))
                    scaleY.animateTo(
                        1f,
                        spring(dampingRatio = 0.52f, stiffness = Spring.StiffnessMedium),
                    )
                }
            }
        }
    }

    Switch(
        checked = checked,
        onCheckedChange = { next ->
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onCheckedChange(next)
        },
        colors = colors,
        modifier = modifier.graphicsLayer {
            this.scaleX = scaleX.value
            this.scaleY = scaleY.value
        },
    )
}

/**
 * Material 3 Button that smoothly transitions between its idle label/icon and an inline
 * circular progress indicator when `loading` is true.
 */
@Composable
fun ProgressActionButton(
    loading: Boolean,
    idleLabel: String,
    loadingLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    idleIcon: ImageVector? = null,
    colors: ButtonColors = ButtonDefaults.buttonColors(
        containerColor = ConTrackColors.Card,
        contentColor = ConTrackColors.CyanInternal,
    ),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
) {
    val progressAlpha = remember { Animatable(if (loading) 1f else 0f) }

    LaunchedEffect(loading) {
        withContext(ForceMotionDurationScale) {
            progressAlpha.animateTo(
                targetValue = if (loading) 1f else 0f,
                animationSpec = tween(durationMillis = 150, easing = FastOutSlowInEasing),
            )
        }
    }

    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        colors = colors,
        contentPadding = contentPadding,
        modifier = modifier,
    ) {
        Box(contentAlignment = Alignment.Center) {
            // Idle content
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.graphicsLayer {
                    val v = 1f - progressAlpha.value
                    alpha = v
                    scaleX = 0.92f + 0.08f * v
                    scaleY = 0.92f + 0.08f * v
                },
            ) {
                if (idleIcon != null) {
                    Icon(idleIcon, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.size(6.dp))
                }
                Text(idleLabel, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            // Loading content
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.graphicsLayer {
                    val v = progressAlpha.value
                    alpha = v
                    scaleX = 0.92f + 0.08f * v
                    scaleY = 0.92f + 0.08f * v
                },
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(15.dp),
                    strokeWidth = 2.dp,
                    color = colors.contentColor,
                )
                Spacer(Modifier.size(8.dp))
                Text(loadingLabel, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/**
 * Pulsing skeleton placeholder cards for initial async loading states,
 * driven by `ForceMotionDurationScale` and GPU `graphicsLayer` alpha.
 */
@Composable
fun SkeletonListPlaceholder(
    count: Int = 4,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val pulse = remember { Animatable(0.4f) }

    LaunchedEffect(Unit) {
        withContext(ForceMotionDurationScale) {
            while (true) {
                pulse.animateTo(0.78f, tween(durationMillis = 650, easing = FastOutSlowInEasing))
                pulse.animateTo(0.36f, tween(durationMillis = 650, easing = FastOutSlowInEasing))
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(if (compact) 0.dp else 12.dp),
        verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 10.dp),
    ) {
        repeat(count) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(if (compact) 8.dp else 12.dp))
                    .background(if (compact) ConTrackColors.CanvasBg else ConTrackColors.Card)
                    .border(1.dp, ConTrackColors.Border, RoundedCornerShape(if (compact) 8.dp else 12.dp))
                    .padding(horizontal = 12.dp, vertical = if (compact) 10.dp else 12.dp)
                    .graphicsLayer { alpha = pulse.value },
                verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .height(if (compact) 11.dp else 14.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(ConTrackColors.Border),
                    )
                    if (!compact) {
                        Box(
                            modifier = Modifier
                                .width(48.dp)
                                .height(16.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(ConTrackColors.Border),
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth(if (compact) 0.38f else 0.78f)
                        .height(if (compact) 9.dp else 10.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(ConTrackColors.Border.copy(alpha = 0.75f)),
                )
                if (!compact) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(ConTrackColors.Border.copy(alpha = 0.75f)),
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(4.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(ConTrackColors.Border.copy(alpha = 0.75f)),
                        )
                    }
                }
            }
        }
    }
}

/**
 * Wraps dropdown menu contents so they visibly expand from the specified trigger origin.
 */
@Composable
fun OriginAwareMenuContent(
    origin: TransformOrigin = TransformOrigin(1f, 0f),
    content: @Composable () -> Unit,
) {
    val progress = remember { Animatable(0.86f) }

    LaunchedEffect(Unit) {
        withContext(ForceMotionDurationScale) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = 0.82f,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
        }
    }

    Column(
        modifier = Modifier.graphicsLayer {
            transformOrigin = origin
            scaleX = progress.value
            scaleY = progress.value
            alpha = ((progress.value - 0.86f) / 0.14f).coerceIn(0f, 1f)
        },
    ) {
        content()
    }
}

/**
 * ScaleHub-style sliding pill segmented control for stacked icon+label bottom navigation tabs.
 * Uses GPU-accelerated `graphicsLayer` translation and `ForceMotionDurationScale` so the gliding
 * indicator stays smooth even when Android Developer Options disable system animations.
 */
@Composable
fun SlidingPillSegmentedControl(
    itemCount: Int,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color,
    borderColor: Color,
    pillColor: Color,
    shape: RoundedCornerShape = RoundedCornerShape(50),
    innerPadding: Dp = 4.dp,
    itemSpacing: Dp = 2.dp,
    itemVerticalPadding: Dp = 6.dp,
    itemHorizontalPadding: Dp = 2.dp,
    itemContent: @Composable ColumnScope.(index: Int, isSelected: Boolean) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val safeCount = itemCount.coerceAtLeast(1)
    val clampedIndex = selectedIndex.coerceIn(0, safeCount - 1)
    val animatedIndex = remember { Animatable(clampedIndex.toFloat()) }
    var rowHeightPx by remember { mutableIntStateOf(0) }

    LaunchedEffect(clampedIndex) {
        withContext(ForceMotionDurationScale) {
            animatedIndex.animateTo(
                targetValue = clampedIndex.toFloat(),
                animationSpec = spring(
                    dampingRatio = 0.78f,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(innerPadding),
        ) {
            val spacingPx = with(density) { itemSpacing.toPx() }
            val maxWidthPx = with(density) { maxWidth.toPx() }
            val slotWidthPx = ((maxWidthPx - spacingPx * (safeCount - 1)) / safeCount)
                .coerceAtLeast(0f)
            val slotWidthDp = with(density) { slotWidthPx.toDp() }

            if (rowHeightPx > 0 && slotWidthPx > 0f) {
                val pillHeightDp = with(density) { rowHeightPx.toDp() }
                Box(
                    modifier = Modifier
                        .width(slotWidthDp)
                        .height(pillHeightDp)
                        .graphicsLayer {
                            translationX = animatedIndex.value * (slotWidthPx + spacingPx)
                        }
                        .clip(shape)
                        .background(pillColor),
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { rowHeightPx = it.height },
                horizontalArrangement = Arrangement.spacedBy(itemSpacing),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (index in 0 until safeCount) {
                    val isSelected = index == clampedIndex
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(shape)
                            .clickable {
                                if (index != clampedIndex) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelect(index)
                                }
                            }
                            .padding(
                                vertical = itemVerticalPadding,
                                horizontal = itemHorizontalPadding,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            itemContent(index, isSelected)
                        }
                    }
                }
            }
        }
    }
}
