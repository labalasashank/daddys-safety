package com.daddyssafety.core.designsystem.components

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.daddyssafety.core.designsystem.theme.SafetyTheme
import kotlin.math.abs

enum class BannerTone {
    INFO,
    WARNING,
    ERROR,
    SUCCESS
}

enum class AlertPriority(val label: String) {
    CRITICAL("Critical"),
    HIGH("High"),
    NORMAL("Normal")
}

@Immutable
data class DonutSlice(
    val label: String,
    val value: Float,
    val color: Color
)

private val AvatarPalette = listOf(
    Color(0xFF2F80FF) to Color(0xFF22D3EE),
    Color(0xFF8B5CF6) to Color(0xFFEC4899),
    Color(0xFF10B981) to Color(0xFF06B6D4),
    Color(0xFFF59E0B) to Color(0xFFEF4444),
    Color(0xFF6366F1) to Color(0xFF38BDF8)
)

/**
 * Observes real Android network connectivity via [ConnectivityManager].
 * Both Parent and Kids apps hold `ACCESS_NETWORK_STATE`.
 */
@Composable
fun rememberIsOnline(): Boolean {
    val context = LocalContext.current
    var isOnline by remember(context) { mutableStateOf(checkOnlineNow(context)) }

    DisposableEffect(context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return@DisposableEffect onDispose {}

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                isOnline = true
            }

            override fun onLost(network: Network) {
                isOnline = checkOnlineNow(context)
            }

            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                isOnline = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            }
        }

        val registered = runCatching {
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            cm.registerNetworkCallback(request, callback)
            true
        }.getOrDefault(false)

        onDispose {
            if (registered) {
                runCatching { cm.unregisterNetworkCallback(callback) }
            }
        }
    }
    return isOnline
}

private fun checkOnlineNow(context: Context): Boolean = runCatching {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        ?: return true
    val active = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(active) ?: return false
    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}.getOrDefault(true)

/**
 * Deterministic child avatar with initials, gradient ring, online dot, and optional battery badge.
 */
@Composable
fun ChildAvatar(
    name: String,
    isOnline: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 48.dp,
    batteryPercent: Int? = null
) {
    val c = SafetyTheme.colors
    val cleanName = name.trim().ifBlank { "Child" }
    val initials = cleanName
        .split(Regex("\\s+"))
        .take(2)
        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
        .joinToString("")
        .ifBlank { "C" }
    val (gStart, gEnd) = AvatarPalette[abs(cleanName.hashCode()) % AvatarPalette.size]

    Box(modifier = modifier.size(size + 6.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(gStart, gEnd)))
                .border(2.dp, c.surface, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initials,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                maxLines = 1
            )
        }
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(14.dp)
                .clip(CircleShape)
                .background(c.surface)
                .padding(2.dp)
                .clip(CircleShape)
                .background(if (isOnline) c.safe else c.textMuted)
        )
        if (batteryPercent != null && batteryPercent in 0..100) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (batteryPercent <= 15) c.alert else c.surfaceElevated)
                    .border(1.dp, c.border, RoundedCornerShape(8.dp))
                    .padding(horizontal = 4.dp, vertical = 1.dp)
            ) {
                Text(
                    text = "$batteryPercent%",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = if (batteryPercent <= 15) Color.White else c.textPrimary
                )
            }
        }
    }
}

/**
 * Animated screen-time arc gauge with tabular center value.
 */
@Composable
fun ScreenTimeRingChart(
    usedMinutes: Int,
    limitMinutes: Int,
    centerTitle: String,
    centerSubtitle: String,
    modifier: Modifier = Modifier,
    size: Dp = 148.dp,
    strokeWidth: Dp = 13.dp
) {
    val c = SafetyTheme.colors
    val safeLimit = limitMinutes.coerceAtLeast(1)
    val rawFraction = (usedMinutes.toFloat() / safeLimit.toFloat()).coerceIn(0f, 1f)
    val isOverLimit = usedMinutes > safeLimit
    val animatedFraction by animateFloatAsState(
        targetValue = rawFraction,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "screenTimeRing"
    )
    val arcStart = if (isOverLimit) c.alert else c.primaryBlue
    val arcEnd = if (isOverLimit) c.warn else c.cyan

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            drawArc(
                color = c.border.copy(alpha = if (c.isDark) 0.55f else 0.75f),
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            if (animatedFraction > 0.005f) {
                drawArc(
                    brush = Brush.sweepGradient(listOf(arcStart, arcEnd, arcStart)),
                    startAngle = 140f,
                    sweepAngle = 260f * animatedFraction,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerTitle,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (isOverLimit) c.alert else c.textPrimary,
                maxLines = 1
            )
            Text(
                text = centerSubtitle,
                style = MaterialTheme.typography.labelSmall,
                color = c.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Animated rounded bar chart for daily / weekly screen-time trends.
 */
@Composable
fun WeeklyTrendChart(
    values: List<Float>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    chartHeight: Dp = 128.dp
) {
    val c = SafetyTheme.colors
    val maxVal = (values.maxOrNull() ?: 0f).coerceAtLeast(1f)
    val barBrush = Brush.verticalGradient(listOf(c.cyan, c.primaryBlue))

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(chartHeight),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            values.forEachIndexed { idx, value ->
                val targetRatio = (value / maxVal).coerceIn(0f, 1f)
                val animatedRatio by animateFloatAsState(
                    targetValue = targetRatio,
                    animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
                    label = "bar_$idx"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(animatedRatio.coerceAtLeast(if (value > 0f) 0.06f else 0.02f))
                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                            .background(if (value > 0f) barBrush else Brush.verticalGradient(listOf(c.border, c.border)))
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            labels.forEach { label ->
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = c.textMuted,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Animated multi-segment donut ring for app/category usage distribution.
 */
@Composable
fun AppUsageDonutChart(
    slices: List<DonutSlice>,
    centerValue: String,
    centerLabel: String,
    modifier: Modifier = Modifier,
    size: Dp = 132.dp,
    strokeWidth: Dp = 14.dp
) {
    val c = SafetyTheme.colors
    val total = slices.sumOf { it.value.toDouble() }.toFloat().coerceAtLeast(0.001f)
    val sweepProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
        label = "donutSweep"
    )

    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val strokePx = strokeWidth.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(this.size.width - strokePx, this.size.height - strokePx)
            if (slices.isEmpty() || slices.all { it.value <= 0f }) {
                drawArc(
                    color = c.border,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx)
                )
            } else {
                var startAngle = -90f
                slices.filter { it.value > 0f }.forEach { slice ->
                    val sweep = (slice.value / total) * 360f * sweepProgress
                    val gap = if (slices.size > 1) 3f else 0f
                    drawArc(
                        color = slice.color,
                        startAngle = startAngle,
                        sweepAngle = (sweep - gap).coerceAtLeast(1f),
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                    )
                    startAngle += sweep
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = centerValue,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = c.textPrimary,
                maxLines = 1
            )
            Text(
                text = centerLabel,
                style = MaterialTheme.typography.labelSmall,
                color = c.textMuted,
                maxLines = 1
            )
        }
    }
}

/**
 * Compact banner for Offline, Permission Required, Error, Syncing, or Success feedback.
 */
@Composable
fun StatusBanner(
    icon: ImageVector,
    message: String,
    tone: BannerTone = BannerTone.INFO,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val c = SafetyTheme.colors
    val (accent, bg) = when (tone) {
        BannerTone.INFO -> c.info to c.infoSoft
        BannerTone.WARNING -> c.warn to c.warnSoft
        BannerTone.ERROR -> c.alert to c.alertSoft
        BannerTone.SUCCESS -> c.safe to c.safeSoft
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = c.textPrimary,
            modifier = Modifier.weight(1f)
        )
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            TextButton(onClick = onAction) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = accent
                )
            }
        }
    }
}

/**
 * Shimmering loading placeholder card.
 */
@Composable
fun SkeletonCard(
    modifier: Modifier = Modifier,
    height: Dp = 92.dp,
    cornerRadius: Dp = 18.dp
) {
    val c = SafetyTheme.colors
    val transition = rememberInfiniteTransition(label = "skeleton")
    val shift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skeletonShift"
    )
    val base = c.surfaceElevated
    val highlight = c.border.copy(alpha = if (c.isDark) 0.55f else 0.7f)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(cornerRadius))
            .background(base)
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(height)) {
            val shimmerX = size.width * shift
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(base, highlight, base),
                    startX = shimmerX - size.width * 0.4f,
                    endX = shimmerX + size.width * 0.4f
                ),
                cornerRadius = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
            )
        }
    }
}

@Composable
fun SettingToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    val c = SafetyTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.surfaceElevated.copy(alpha = if (c.isDark) 0.55f else 0.75f))
            .border(1.dp, c.border, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(c.primaryBlue.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = c.cyan,
                modifier = Modifier.size(18.dp)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = c.textPrimary)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = c.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

@Composable
fun PriorityBadge(
    priority: AlertPriority,
    modifier: Modifier = Modifier
) {
    val c = SafetyTheme.colors
    val (accent, bg) = when (priority) {
        AlertPriority.CRITICAL -> c.alert to c.alertSoft
        AlertPriority.HIGH -> c.warn to c.warnSoft
        AlertPriority.NORMAL -> c.info to c.infoSoft
    }
    StatusBadge(
        text = priority.label,
        accentColor = accent,
        backgroundColor = bg,
        modifier = modifier,
        pulse = priority == AlertPriority.CRITICAL
    )
}
