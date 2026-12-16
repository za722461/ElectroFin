package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.SyncStatus
import com.example.data.local.UserAccountEntity
import com.example.ui.ChartBarPoint
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.*
import com.example.util.FormatUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosTopBar(
    title: String,
    activeUser: UserAccountEntity?,
    isOnline: Boolean,
    pendingSyncCount: Int,
    onSyncClick: () -> Unit,
    onLogoutClick: () -> Unit,
    navigationIcon: (@Composable () -> Unit)? = null
) {
    val s = LocalAppStrings.current
    Column(modifier = Modifier.fillMaxWidth()) {
        TopAppBar(
            title = {
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (activeUser != null) {
                        Text(
                            text = s.shopOwner,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            },
            navigationIcon = {
                if (navigationIcon != null) navigationIcon()
            },
            actions = {
                val pillColor = if (isOnline) {
                    if (pendingSyncCount > 0) MaterialTheme.colorScheme.tertiaryContainer else MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.errorContainer
                }
                val pillTextColor = if (isOnline) {
                    if (pendingSyncCount > 0) MaterialTheme.colorScheme.onTertiaryContainer else MaterialTheme.colorScheme.onSecondaryContainer
                } else {
                    MaterialTheme.colorScheme.onErrorContainer
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(pillColor)
                        .clickable(onClick = onSyncClick)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("sync_status_pill"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = if (!isOnline) Icons.Filled.CloudOff else if (pendingSyncCount > 0) Icons.Filled.Sync else Icons.Filled.CloudDone,
                        contentDescription = if (isOnline) s.onlineSyncStatus else s.offlineMode,
                        tint = pillTextColor,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = when {
                            !isOnline -> "${s.offlineMode} ($pendingSyncCount)"
                            pendingSyncCount > 0 -> "${s.syncNow} ($pendingSyncCount)"
                            else -> s.synced
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = pillTextColor
                    )
                }
                IconButton(
                    onClick = onLogoutClick,
                    modifier = Modifier.testTag("logout_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = s.switchOrSignOut
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        )
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
    }
}

@Composable
fun PosSurfaceCard(
    modifier: Modifier = Modifier,
    shape: androidx.compose.ui.graphics.Shape = MaterialTheme.shapes.medium,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier,
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        content = content
    )
}

@Composable
fun KpiStatCard(
    title: String,
    value: String,
    subtitle: String? = null,
    icon: ImageVector,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Card(
        modifier = modifier
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(accentColor.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun SyncBadge(status: SyncStatus) {
    val s = LocalAppStrings.current
    val (bg, fg) = when (status) {
        SyncStatus.SYNCED -> ProfitGreenContainer to ProfitGreen
        SyncStatus.PENDING_SYNC -> WarningAmberContainer to WarningAmber
        SyncStatus.FAILED -> LossRedContainer to LossRed
        SyncStatus.CONFLICT -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(
            text = s.syncLabel(status),
            style = MaterialTheme.typography.labelSmall,
            color = fg
        )
    }
}

@Composable
fun SalesVsExpenseCanvasChart(
    bars: List<ChartBarPoint>,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    val salesColor = IndigoPrimary
    val expenseColor = AmberAccent
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)

    Column(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(s.salesVsExpenses, style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LegendDot(s.salesWord, salesColor)
                LegendDot(s.expensesWord, expenseColor)
            }
        }
        Spacer(Modifier.height(12.dp))
        val maxVal = bars.maxOfOrNull { maxOf(it.salesAmount, it.expenseAmount) }?.coerceAtLeast(1.0) ?: 1.0
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
        ) {
            val w = size.width
            val h = size.height
            // Horizontal guide lines
            for (i in 0..3) {
                val y = h * (i / 3f)
                drawLine(gridColor, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
            }
            if (bars.isNotEmpty()) {
                val groupWidth = w / bars.size
                val barW = (groupWidth * 0.28f).coerceAtLeast(8f)
                bars.forEachIndexed { idx, point ->
                    val cx = idx * groupWidth + groupWidth / 2f
                    val sHeight = ((point.salesAmount / maxVal) * (h - 12f)).toFloat().coerceAtLeast(4f)
                    val eHeight = ((point.expenseAmount / maxVal) * (h - 12f)).toFloat().coerceAtLeast(4f)
                    drawRoundRect(
                        brush = Brush.verticalGradient(listOf(salesColor, SkyBlueAccent)),
                        topLeft = Offset(cx - barW - 2f, h - sHeight),
                        size = Size(barW, sHeight),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    drawRoundRect(
                        color = expenseColor,
                        topLeft = Offset(cx + 2f, h - eHeight),
                        size = Size(barW, eHeight),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            bars.forEach { bar ->
                Text(
                    text = bar.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        val peak = bars.maxOfOrNull { it.salesAmount } ?: 0.0
        Text(
            text = "Peak bucket sales: ${FormatUtils.formatCurrency(peak, currencySymbol)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

@Composable
fun CashVsInstallmentRingChart(
    cashSales: Double,
    installmentSales: Double,
    currencySymbol: String,
    modifier: Modifier = Modifier
) {
    val total = (cashSales + installmentSales).coerceAtLeast(0.0)
    val cashFraction = if (total > 0) (cashSales / total).toFloat() else 0.5f
    val cashColor = SkyBlueAccent
    val instColor = IndigoPrimary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Box(modifier = Modifier.size(96.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = Stroke(width = 16f, cap = StrokeCap.Round)
                drawArc(trackColor, 0f, 360f, false, style = stroke)
                if (total > 0) {
                    drawArc(cashColor, -90f, 360f * cashFraction, false, style = stroke)
                    drawArc(instColor, -90f + 360f * cashFraction, 360f * (1f - cashFraction), false, style = stroke)
                }
            }
            Text(
                text = if (total > 0) "${(cashFraction * 100).toInt()}%" else "0%",
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
            val s = LocalAppStrings.current
            Text(s.todaysRevenueMix, style = MaterialTheme.typography.titleMedium)
            LegendDot("${s.cashWord}: ${FormatUtils.formatCurrency(cashSales, currencySymbol)}", cashColor)
            LegendDot("${s.installmentWord}: ${FormatUtils.formatCurrency(installmentSales, currencySymbol)}", instColor)
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun EmptyStateBanner(
    icon: ImageVector,
    title: String,
    description: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }
            Text(title, style = MaterialTheme.typography.titleLarge)
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                Button(onClick = onAction, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Text(actionLabel)
                }
            }
        }
    }
}
