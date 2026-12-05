package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalLockInColors
import com.example.ui.theme.rememberReducedMotion
import com.example.ui.theme.tabular
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class PrimaryDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME("home", "Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    FOCUS("focus", "Focus", Icons.Rounded.Timer, Icons.Outlined.Timer, "nav_focus"),
    BLOCK("block", "Block", Icons.Rounded.Shield, Icons.Outlined.Shield, "nav_block"),
    STATS("stats", "Stats", Icons.Rounded.BarChart, Icons.Outlined.BarChart, "nav_stats"),
    PROFILE("profile", "Profile", Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile")
}

@Composable
fun LockInCard(
    modifier: Modifier = Modifier,
    containerColor: Color = LocalLockInColors.current.card,
    borderColor: Color = LocalLockInColors.current.divider,
    cornerRadius: Dp = 22.dp,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val clickMod = if (onClick != null) {
        Modifier
            .clip(shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(),
                role = Role.Button,
                onClick = onClick
            )
    } else Modifier

    Surface(
        modifier = modifier.then(clickMod),
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.padding(contentPadding), content = content)
    }
}

/**
 * Architectural circular focus timer ring with subtle precision dial ticks
 * and smooth spring-animated progress arc. Respects Android reduced-motion settings.
 */
@Composable
fun FocusTimerRing(
    progress: Float,
    isRunning: Boolean,
    isBreak: Boolean = false,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 12.dp,
    showTicks: Boolean = true,
    centerContent: @Composable () -> Unit
) {
    val ext = LocalLockInColors.current
    val reducedMotion = rememberReducedMotion()

    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = if (reducedMotion) tween(0) else spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "timer_ring_progress"
    )

    val activeColor = if (isBreak) ext.info else MaterialTheme.colorScheme.primary
    val trackColor = ext.elevated
    val tickColor = ext.divider

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f + if (showTicks) 14.dp.toPx() else 2.dp.toPx()
            val arcSize = Size(
                width = (size.width - inset * 2f).coerceAtLeast(1f),
                height = (size.height - inset * 2f).coerceAtLeast(1f)
            )
            val topLeft = Offset(inset, inset)
            val center = Offset(size.width / 2f, size.height / 2f)

            if (showTicks) {
                val outerRadius = (size.minDimension / 2f) - 2.dp.toPx()
                val tickCount = 60
                for (i in 0 until tickCount) {
                    val isMajor = i % 5 == 0
                    val angleRad = (i * 6.0 - 90.0) * (PI / 180.0)
                    val len = if (isMajor) 7.dp.toPx() else 3.5.dp.toPx()
                    val rStart = outerRadius - len
                    val start = Offset(
                        x = center.x + (rStart * cos(angleRad)).toFloat(),
                        y = center.y + (rStart * sin(angleRad)).toFloat()
                    )
                    val end = Offset(
                        x = center.x + (outerRadius * cos(angleRad)).toFloat(),
                        y = center.y + (outerRadius * sin(angleRad)).toFloat()
                    )
                    val isLit = (i.toFloat() / tickCount.toFloat()) <= animatedProgress && animatedProgress > 0f
                    drawLine(
                        color = if (isLit) activeColor.copy(alpha = if (isMajor) 0.7f else 0.4f)
                        else tickColor.copy(alpha = if (isMajor) 0.9f else 0.45f),
                        start = start,
                        end = end,
                        strokeWidth = if (isMajor) 1.6.dp.toPx() else 1.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
            }

            // Base circular track
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )

            // Active progress arc
            val sweep = (animatedProgress * 360f).coerceIn(0f, 360f)
            if (sweep > 0.4f) {
                drawArc(
                    color = activeColor,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            } else if (isRunning) {
                // Subtle leading anchor dot when starting at 0%
                drawArc(
                    color = activeColor,
                    startAngle = -90f,
                    sweepAngle = 3f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }

        Box(
            modifier = Modifier.padding(strokeWidth + 24.dp),
            contentAlignment = Alignment.Center
        ) {
            centerContent()
        }
    }
}

/**
 * Floating bottom navigation pill respecting WindowInsets.navigationBars.
 */
@Composable
fun FloatingBottomNavigationBar(
    currentRoute: String?,
    isTimerRunning: Boolean,
    isShieldActive: Boolean,
    onNavigate: (PrimaryDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalLockInColors.current
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp),
            shape = RoundedCornerShape(28.dp),
            color = if (ext.isDark) Color(0xF2171D17) else Color(0xF5FFFFFF),
            border = BorderStroke(1.dp, ext.divider),
            shadowElevation = if (ext.isDark) 8.dp else 6.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PrimaryDestination.entries.forEach { dest ->
                    val selected = currentRoute == dest.route
                    val showDot = (dest == PrimaryDestination.FOCUS && isTimerRunning) ||
                        (dest == PrimaryDestination.BLOCK && isShieldActive)

                    val pillBg by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                        animationSpec = tween(200),
                        label = "nav_pill_bg"
                    )
                    val contentTint by animateColorAsState(
                        targetValue = if (selected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        animationSpec = tween(200),
                        label = "nav_pill_tint"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minWidth = 48.dp, minHeight = 52.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(pillBg)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = true),
                                role = Role.Tab,
                                onClick = { onNavigate(dest) }
                            )
                            .testTag(dest.testTag)
                            .padding(vertical = 6.dp, horizontal = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Box {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = dest.label,
                                    tint = contentTint,
                                    modifier = Modifier.size(21.dp)
                                )
                                if (showDot && !selected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                }
                            }
                            Text(
                                text = dest.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = contentTint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdaptiveSideNavigationRail(
    currentRoute: String?,
    onNavigate: (PrimaryDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = LocalLockInColors.current
    NavigationRail(
        modifier = modifier,
        containerColor = ext.secondaryBackground,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Spacer(Modifier.height(16.dp))
        PrimaryDestination.entries.forEach { dest ->
            val selected = currentRoute == dest.route
            NavigationRailItem(
                selected = selected,
                onClick = { onNavigate(dest) },
                icon = {
                    Icon(
                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                        contentDescription = dest.label
                    )
                },
                label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag(dest.testTag),
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}

@Composable
fun AnimatedStreakPill(
    streakDays: Int,
    modifier: Modifier = Modifier
) {
    val ext = LocalLockInColors.current
    val reducedMotion = rememberReducedMotion()
    val scale = if (streakDays > 0 && !reducedMotion) {
        val transition = rememberInfiniteTransition(label = "streak_pulse")
        transition.animateFloat(
            initialValue = 1f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(1400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "streak_icon_scale"
        ).value
    } else 1f

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(100.dp),
        color = if (streakDays > 0) ext.accentMuted else ext.elevated,
        border = BorderStroke(
            1.dp,
            if (streakDays > 0) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else ext.divider
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.LocalFireDepartment,
                contentDescription = "Focus streak",
                tint = if (streakDays > 0) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .size(16.dp)
                    .scale(scale)
            )
            Text(
                text = if (streakDays == 1) "1 day" else "$streakDays days",
                style = MaterialTheme.typography.labelMedium.tabular(),
                color = if (streakDays > 0) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

data class BarChartEntry(
    val label: String,
    val value: Float,
    val valueText: String = "",
    val isHighlighted: Boolean = false
)

@Composable
fun MinimalBarChart(
    entries: List<BarChartEntry>,
    modifier: Modifier = Modifier,
    barColor: Color = MaterialTheme.colorScheme.primary,
    mutedBarColor: Color = LocalLockInColors.current.elevated,
    height: Dp = 132.dp,
    showAllLabels: Boolean = true
) {
    val maxVal = (entries.maxOfOrNull { it.value } ?: 0f).coerceAtLeast(1f)
    val labelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val reducedMotion = rememberReducedMotion()

    val animFraction by animateFloatAsState(
        targetValue = 1f,
        animationSpec = if (reducedMotion) tween(0) else tween(500, easing = FastOutSlowInEasing),
        label = "bar_chart_reveal"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(height)
        ) {
            if (entries.isEmpty()) return@Canvas
            val count = entries.size
            val slotWidth = size.width / count.toFloat()
            val barWidth = (slotWidth * if (count <= 7) 0.48f else 0.62f).coerceIn(4.dp.toPx(), 28.dp.toPx())
            val maxBarH = size.height - 6.dp.toPx()

            // Subtle baseline
            drawLine(
                color = mutedBarColor,
                start = Offset(0f, size.height - 1.dp.toPx()),
                end = Offset(size.width, size.height - 1.dp.toPx()),
                strokeWidth = 1.dp.toPx()
            )

            entries.forEachIndexed { idx, entry ->
                val x = slotWidth * idx + (slotWidth - barWidth) / 2f
                val ratio = (entry.value / maxVal).coerceIn(0f, 1f) * animFraction
                val h = if (entry.value > 0f) (ratio * maxBarH).coerceAtLeast(5.dp.toPx()) else 3.dp.toPx()
                val y = size.height - h
                val color = when {
                    entry.value <= 0f -> mutedBarColor
                    entry.isHighlighted -> barColor
                    else -> barColor.copy(alpha = 0.55f)
                }
                drawRoundRect(
                    color = color,
                    topLeft = Offset(x, y),
                    size = Size(barWidth, h),
                    cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                )
            }
        }

        if (entries.isNotEmpty()) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                val step = if (showAllLabels || entries.size <= 7) 1 else (entries.size / 5).coerceAtLeast(2)
                entries.forEachIndexed { index, entry ->
                    val visible = index % step == 0 || index == entries.lastIndex
                    Text(
                        text = if (visible) entry.label else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (entry.isHighlighted) MaterialTheme.colorScheme.onSurface else labelColor,
                        fontWeight = if (entry.isHighlighted) FontWeight.SemiBold else FontWeight.Normal,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
fun FocusVsDistractionMeter(
    focusMinutes: Int,
    distractionMinutes: Int,
    modifier: Modifier = Modifier
) {
    val ext = LocalLockInColors.current
    val total = (focusMinutes + distractionMinutes).coerceAtLeast(1)
    val focusWeight = (focusMinutes.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    val distractionWeight = (distractionMinutes.toFloat() / total.toFloat()).coerceIn(0f, 1f)

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
                .clip(RoundedCornerShape(100.dp))
                .background(ext.elevated)
        ) {
            if (focusMinutes > 0 || distractionMinutes > 0) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (focusWeight > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(focusWeight.coerceAtLeast(0.02f))
                                .fillMaxHeight()
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                    if (distractionWeight > 0f) {
                        Box(
                            modifier = Modifier
                                .weight(distractionWeight.coerceAtLeast(0.02f))
                                .fillMaxHeight()
                                .background(ext.warning)
                        )
                    }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary))
                Text(
                    text = "Focus ${com.example.domain.DateUtils.formatDurationMinutes(focusMinutes)}",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(Modifier.size(8.dp).clip(CircleShape).background(ext.warning))
                Text(
                    text = "Distracting ${com.example.domain.DateUtils.formatDurationMinutes(distractionMinutes)}",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun PermissionBannerCard(
    title: String,
    description: String,
    isGranted: Boolean,
    icon: ImageVector,
    actionLabel: String = "Open Settings",
    onAction: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val ext = LocalLockInColors.current
    LockInCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = if (isGranted) ext.card else ext.secondaryBackground,
        borderColor = if (isGranted) MaterialTheme.colorScheme.primary.copy(alpha = 0.3f) else ext.divider,
        contentPadding = PaddingValues(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (isGranted) ext.accentMuted else ext.elevated,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isGranted) Icons.Rounded.CheckCircle else icon,
                        contentDescription = null,
                        tint = if (isGranted) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        shape = RoundedCornerShape(100.dp),
                        color = if (isGranted) ext.accentMuted else ext.warningContainer
                    ) {
                        Text(
                            text = if (isGranted) "Active" else "Needed",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isGranted) MaterialTheme.colorScheme.primary else ext.warning,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!isGranted) {
                    Spacer(Modifier.height(6.dp))
                    FilledTonalButton(
                        onClick = onAction,
                        modifier = Modifier
                            .defaultMinSize(minHeight = 48.dp)
                            .testTag(testTag),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = ext.accentMuted,
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Text(actionLabel, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyStatePanel(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val ext = LocalLockInColors.current
    LockInCard(
        modifier = modifier.fillMaxWidth(),
        containerColor = ext.secondaryBackground,
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 28.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = ext.elevated,
                modifier = Modifier.size(52.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(4.dp))
                FilledTonalButton(
                    onClick = onAction,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun AppIconView(
    bitmap: Bitmap?,
    appName: String,
    size: Dp = 40.dp,
    modifier: Modifier = Modifier
) {
    val ext = LocalLockInColors.current
    val shape = RoundedCornerShape(12.dp)
    if (bitmap != null && !bitmap.isRecycled) {
        val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
        Image(
            bitmap = imageBitmap,
            contentDescription = "$appName icon",
            modifier = modifier
                .size(size)
                .clip(shape)
        )
    } else {
        Surface(
            modifier = modifier.size(size),
            shape = shape,
            color = ext.elevated
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = appName.firstOrNull()?.uppercase() ?: "?",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    actionText: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground
        )
        if (actionText != null && onAction != null) {
            Text(
                text = actionText,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
    }
}
