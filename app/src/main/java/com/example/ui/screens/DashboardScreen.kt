package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.filled.TrendingDown
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.admin.ShopSubscriptionInfo
import com.example.admin.SubscriptionAlertState
import com.example.data.local.UserAccountEntity
import com.example.ui.DashboardMetrics
import com.example.ui.DashboardPeriod
import com.example.ui.components.CashVsInstallmentRingChart
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.KpiStatCard
import com.example.ui.components.PosSurfaceCard
import com.example.ui.components.SalesVsExpenseCanvasChart
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.*
import com.example.util.FormatUtils

@Composable
fun DashboardScreen(
    metrics: DashboardMetrics,
    period: DashboardPeriod,
    currencySymbol: String,
    activeUser: UserAccountEntity?,
    subscriptionInfo: ShopSubscriptionInfo? = null,
    onSelectPeriod: (DashboardPeriod) -> Unit,
    onNavigateRoute: (String) -> Unit,
    onLoadSampleCatalog: () -> Unit,
    onOpenDayClick: () -> Unit = {},
    onCloseDayClick: () -> Unit = {},
    onOpenDayHistory: () -> Unit = {}
) {
    val s = LocalAppStrings.current
    val canSeeFinancials = activeUser?.role?.canViewFinancials != false

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Cash & Profit Summary Banner
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                shadowElevation = 2.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(MidnightSlate, MidnightSlateDeep)
                            )
                        )
                        .drawBehind {
                            drawCircle(
                                color = IndigoPrimary.copy(alpha = 0.22f),
                                radius = size.height * 0.85f,
                                center = Offset(size.width * 0.92f, size.height * 0.12f)
                            )
                            drawCircle(
                                color = SkyBlueAccent.copy(alpha = 0.12f),
                                radius = size.height * 0.55f,
                                center = Offset(size.width * 0.12f, size.height * 0.95f)
                            )
                        }
                        .padding(18.dp)
                ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Today's Drawer Cash",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White.copy(alpha = 0.82f)
                            )
                            Text(
                                text = if (canSeeFinancials) {
                                    FormatUtils.formatCurrency(metrics.todayExpectedDrawerCash, currencySymbol)
                                } else s.restricted,
                                style = MaterialTheme.typography.displaySmall.copy(fontFamily = MonoFontFamily),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (canSeeFinancials && metrics.todayDigitalReceived > 0.0) {
                                Text(
                                    text = "Digital / Bank: ${FormatUtils.formatCurrency(metrics.todayDigitalReceived, currencySymbol)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = SkyBlueBright
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = { onNavigateRoute("pos") },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color.White,
                                contentColor = IndigoPrimary
                            ),
                            modifier = Modifier.testTag("quick_new_sale_btn")
                        ) {
                            Icon(Icons.Filled.PointOfSale, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(s.newSale, fontWeight = FontWeight.Bold)
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.2f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Opening", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.72f))
                            Text(
                                text = if (canSeeFinancials) FormatUtils.formatCurrency(metrics.todayOpeningCash, currencySymbol) else "-",
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.todaysSales, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.72f))
                            Text(
                                text = FormatUtils.formatCurrency(metrics.todayTotalSales, currencySymbol),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                color = SkyBlueBright,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("EMI Collected", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.72f))
                            Text(
                                text = FormatUtils.formatCurrency(metrics.todayInstallmentPaymentsTotal, currencySymbol),
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                color = AmberAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Expenses", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.72f))
                            Text(
                                text = if (canSeeFinancials) FormatUtils.formatCurrency(metrics.todayExpensesTotal, currencySymbol) else "-",
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                color = Color(0xFFFFB4AB),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            }
        }

        // Daily Cash Register Strip (Open Day / Close Day / History)
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = if (metrics.isDayOpen) ProfitGreen.copy(alpha = 0.10f) else WarningAmberContainer,
                border = BorderStroke(
                    1.dp,
                    if (metrics.isDayOpen) ProfitGreen.copy(alpha = 0.35f) else WarningAmber.copy(alpha = 0.4f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_day_register_bar")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (metrics.isDayOpen) Icons.Filled.LockOpen else Icons.Filled.LockClock,
                        contentDescription = if (metrics.isDayOpen) "Day Open" else "Day Not Open",
                        tint = if (metrics.isDayOpen) ProfitGreen else WarningAmber,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (metrics.isDayOpen) "Day Open" else "Day Not Opened",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (metrics.isDayOpen) ProfitGreen else WarningAmber
                        )
                        Text(
                            text = com.example.data.preferences.BusinessDaySession.formatDisplayDate(metrics.todayDateKey),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onOpenDayHistory,
                        modifier = Modifier.testTag("day_history_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.History,
                            contentDescription = "Daily History",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (metrics.isDayOpen) {
                        OutlinedButton(
                            onClick = onCloseDayClick,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("dashboard_close_day_btn")
                        ) {
                            Text("Close Day")
                        }
                    } else {
                        Button(
                            onClick = onOpenDayClick,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("dashboard_open_day_btn")
                        ) {
                            Text("Open Day")
                        }
                    }
                }
            }
        }

        if (subscriptionInfo != null) {
            item {
                val isWarn = subscriptionInfo.state == SubscriptionAlertState.EXPIRING_SOON
                val cardBg = if (isWarn) WarningAmberContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                val accent = if (isWarn) WarningAmber else MaterialTheme.colorScheme.primary
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = cardBg,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dashboard_package_status_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (isWarn) Icons.Filled.WarningAmber else Icons.Filled.Verified,
                            contentDescription = s.adminPackageLabel,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isWarn) {
                                    "${s.pkgExpiringSoonBannerTitle} • ${subscriptionInfo.daysRemaining ?: 1} ${s.pkgDaysLeftSuffix}"
                                } else {
                                    s.subscriptionPlanLabel(subscriptionInfo.plan)
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (isWarn) WarningAmber else MaterialTheme.colorScheme.onSurface
                            )
                            val detail = when (subscriptionInfo.state) {
                                SubscriptionAlertState.LIFETIME -> s.pkgStatusLifetime
                                SubscriptionAlertState.EXPIRED -> s.pkgStatusExpired
                                SubscriptionAlertState.EXPIRING_SOON -> "${s.subscriptionPlanLabel(subscriptionInfo.plan)} • ${s.pkgExpiresOnLabel}: ${FormatUtils.formatDate(subscriptionInfo.expiresAt)}"
                                SubscriptionAlertState.ACTIVE -> "${subscriptionInfo.daysRemaining ?: 0} ${s.pkgDaysLeftSuffix} • ${s.pkgExpiresOnLabel}: ${FormatUtils.formatDate(subscriptionInfo.expiresAt)}"
                            }
                            Text(
                                text = detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (isWarn) WarningAmber else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Quick Empty State Helper if catalog is empty
        if (metrics.totalProducts == 0) {
            item {
                EmptyStateBanner(
                    icon = Icons.Filled.Inventory2,
                    title = s.noProductsYetTitle,
                    description = s.noProductsYetDesc,
                    actionLabel = s.loadStarterCatalog,
                    onAction = onLoadSampleCatalog
                )
            }
        }

        // Segmented Period Selector (Daily / Weekly / Monthly / Yearly)
        item {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    DashboardPeriod.entries.forEach { item ->
                        val isSelected = period == item
                        Surface(
                            onClick = { onSelectPeriod(item) },
                            shape = MaterialTheme.shapes.small,
                            color = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent,
                            shadowElevation = if (isSelected) 1.dp else 0.dp,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 42.dp)
                                .testTag("period_${item.name.lowercase()}")
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp)) {
                                Text(
                                    text = s.periodLabel(item),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // KPI Cards in clean 2-column rows
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiStatCard(
                    title = s.totalProducts,
                    value = "${metrics.totalProducts}",
                    subtitle = "${metrics.lowStockCount} ${s.lowStockSuffix}",
                    icon = Icons.Filled.Devices,
                    accentColor = IndigoPrimary,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateRoute("products") }
                )
                KpiStatCard(
                    title = s.stockQuantity,
                    value = "${metrics.totalStockQty}",
                    subtitle = s.unitsOnHand,
                    icon = Icons.Filled.Inventory,
                    accentColor = SkyBlueAccent,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateRoute("inventory") }
                )
            }
        }

        if (canSeeFinancials) {
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiStatCard(
                        title = "${s.periodLabel(period)} ${s.profitWord}",
                        value = FormatUtils.formatCurrency(metrics.periodNetProfit, currencySymbol),
                        subtitle = FormatUtils.formatCurrency(metrics.periodGrossProfit, currencySymbol),
                        icon = Icons.AutoMirrored.Filled.TrendingUp,
                        accentColor = ProfitGreen,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateRoute("reports") }
                    )
                    KpiStatCard(
                        title = "${s.periodLabel(period)} ${s.lossWord}",
                        value = FormatUtils.formatCurrency(metrics.periodNetLoss, currencySymbol),
                        subtitle = s.netDeficitIfAny,
                        icon = Icons.AutoMirrored.Filled.TrendingDown,
                        accentColor = LossRed,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateRoute("reports") }
                    )
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    KpiStatCard(
                        title = "${s.periodLabel(period)} ${s.purchasesWord}",
                        value = FormatUtils.formatCurrency(metrics.periodPurchases, currencySymbol),
                        icon = Icons.Filled.LocalShipping,
                        accentColor = SkyBlueAccent,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateRoute("purchases") }
                    )
                    KpiStatCard(
                        title = "${s.periodLabel(period)} ${s.expensesWord}",
                        value = FormatUtils.formatCurrency(metrics.periodExpenses, currencySymbol),
                        icon = Icons.AutoMirrored.Filled.ReceiptLong,
                        accentColor = AmberAccent,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateRoute("expenses") }
                    )
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiStatCard(
                    title = s.customerReceivables,
                    value = FormatUtils.formatCurrency(metrics.totalCustomerReceivables, currencySymbol),
                    subtitle = s.receivablesSubtitle,
                    icon = Icons.Filled.People,
                    accentColor = IndigoPrimary,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateRoute("customers") }
                )
                KpiStatCard(
                    title = s.supplierPayables,
                    value = FormatUtils.formatCurrency(metrics.totalSupplierPayables, currencySymbol),
                    subtitle = s.payablesSubtitle,
                    icon = Icons.Filled.Store,
                    accentColor = AmberAccent,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateRoute("suppliers") }
                )
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiStatCard(
                    title = s.pendingInstallments,
                    value = "${metrics.pendingInstallmentsCount}",
                    subtitle = FormatUtils.formatCurrency(metrics.pendingInstallmentsAmount, currencySymbol),
                    icon = Icons.Filled.Schedule,
                    accentColor = SkyBlueAccent,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateRoute("installments") }
                )
                KpiStatCard(
                    title = s.overdueInstallments,
                    value = "${metrics.overdueInstallmentsCount}",
                    subtitle = FormatUtils.formatCurrency(metrics.overdueInstallmentsAmount, currencySymbol),
                    icon = Icons.Filled.WarningAmber,
                    accentColor = LossRed,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateRoute("installments") }
                )
            }
        }

        // Charts Card
        item {
            PosSurfaceCard(shape = MaterialTheme.shapes.large) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    SalesVsExpenseCanvasChart(
                        bars = metrics.chartBars,
                        currencySymbol = currencySymbol
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    CashVsInstallmentRingChart(
                        cashSales = metrics.todayCashSales,
                        installmentSales = metrics.todayInstallmentSales,
                        currencySymbol = currencySymbol
                    )
                }
            }
        }

        // Quick Module Shortcuts
        item {
            Text(
                text = s.quickBusinessActions,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
            Spacer(Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickActionTile(
                        title = s.collectEmi,
                        icon = Icons.Filled.CalendarMonth,
                        accent = IndigoPrimary,
                        onClick = { onNavigateRoute("installments") },
                        modifier = Modifier.weight(1f).testTag("dashboard_collect_emi_btn")
                    )
                    QuickActionTile(
                        title = s.titleCashbook,
                        icon = Icons.Filled.AccountBalanceWallet,
                        accent = SkyBlueAccent,
                        onClick = { onNavigateRoute("cashbook") },
                        modifier = Modifier.weight(1f).testTag("dashboard_cashbook_btn")
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickActionTile(
                        title = s.addExpense,
                        icon = Icons.AutoMirrored.Filled.ReceiptLong,
                        accent = AmberAccent,
                        onClick = { onNavigateRoute("expenses") },
                        modifier = Modifier.weight(1f).testTag("dashboard_expense_btn")
                    )
                    QuickActionTile(
                        title = s.pnlReport,
                        icon = Icons.Filled.Assessment,
                        accent = ProfitGreen,
                        onClick = { onNavigateRoute("reports") },
                        modifier = Modifier.weight(1f).testTag("dashboard_reports_btn")
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    PosSurfaceCard(
        modifier = modifier.clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
