package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.admin.ShopSubscriptionInfo
import com.example.admin.SubscriptionAlertState
import com.example.data.local.UserAccountEntity
import com.example.ui.DashboardMetrics
import com.example.ui.DashboardPeriod
import com.example.ui.components.CashVsInstallmentRingChart
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.KpiStatCard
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
    onLoadSampleCatalog: () -> Unit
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
                tonalElevation = 2.dp
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF0F2537), Color(0xFF1A365D))
                            )
                        )
                        .padding(18.dp)
                ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                s.availableCashBalance,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                            Text(
                                text = if (canSeeFinancials) {
                                    FormatUtils.formatCurrency(metrics.availableCashBalance, currencySymbol)
                                } else s.restricted,
                                style = MaterialTheme.typography.displaySmall.copy(fontFamily = MonoFontFamily),
                                color = Color.White
                            )
                        }
                        FilledTonalButton(
                            onClick = { onNavigateRoute("pos") },
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = Color.White,
                                contentColor = CobaltPrimary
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
                        Column {
                            Text(s.todaysSales, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.75f))
                            Text(
                                FormatUtils.formatCurrency(metrics.todayTotalSales, currencySymbol),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                color = Color.White
                            )
                        }
                        Column {
                            Text(s.cashSales, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.75f))
                            Text(
                                FormatUtils.formatCurrency(metrics.todayCashSales, currencySymbol),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                color = TealBright
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(s.installments, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.75f))
                            Text(
                                FormatUtils.formatCurrency(metrics.todayInstallmentSales, currencySymbol),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                color = AmberBright
                            )
                        }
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

        // Period Filter Chips (Daily / Weekly / Monthly / Yearly)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DashboardPeriod.entries.forEach { item ->
                    FilterChip(
                        selected = period == item,
                        onClick = { onSelectPeriod(item) },
                        label = { Text(s.periodLabel(item)) },
                        modifier = Modifier.weight(1f).testTag("period_${item.name.lowercase()}")
                    )
                }
            }
        }

        // KPI Cards in clean 2-column rows
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiStatCard(
                    title = s.totalProducts,
                    value = "${metrics.totalProducts}",
                    subtitle = "${metrics.lowStockCount} !",
                    icon = Icons.Filled.Devices,
                    accentColor = CobaltPrimary,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateRoute("products") }
                )
                KpiStatCard(
                    title = s.stockQuantity,
                    value = "${metrics.totalStockQty}",
                    subtitle = s.unitsOnHand,
                    icon = Icons.Filled.Inventory,
                    accentColor = TealSecondary,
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
                        accentColor = CobaltBright,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateRoute("purchases") }
                    )
                    KpiStatCard(
                        title = "${s.periodLabel(period)} ${s.expensesWord}",
                        value = FormatUtils.formatCurrency(metrics.periodExpenses, currencySymbol),
                        icon = Icons.AutoMirrored.Filled.ReceiptLong,
                        accentColor = AmberTertiary,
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
                    accentColor = CobaltPrimary,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateRoute("customers") }
                )
                KpiStatCard(
                    title = s.supplierPayables,
                    value = FormatUtils.formatCurrency(metrics.totalSupplierPayables, currencySymbol),
                    subtitle = s.payablesSubtitle,
                    icon = Icons.Filled.Store,
                    accentColor = AmberTertiary,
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
                    accentColor = TealSecondary,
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
            ElevatedCard(shape = MaterialTheme.shapes.large) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    SalesVsExpenseCanvasChart(
                        bars = metrics.chartBars,
                        currencySymbol = currencySymbol
                    )
                    HorizontalDivider()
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
            Text(s.quickBusinessActions, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(
                        onClick = { onNavigateRoute("ai_assistant") },
                        modifier = Modifier.weight(1f).testTag("dashboard_ai_btn")
                    ) {
                        Icon(Icons.Filled.SupportAgent, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.aiAssistantBtn)
                    }
                    OutlinedButton(
                        onClick = { onNavigateRoute("installments") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(s.collectEmi)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { onNavigateRoute("expenses") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(s.addExpense)
                    }
                    OutlinedButton(
                        onClick = { onNavigateRoute("reports") },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(s.pnlReport)
                    }
                }
            }
        }
    }
}
