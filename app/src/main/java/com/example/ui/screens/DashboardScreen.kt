package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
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
import com.example.data.local.UserAccountEntity
import com.example.ui.DashboardMetrics
import com.example.ui.DashboardPeriod
import com.example.ui.components.CashVsInstallmentRingChart
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.KpiStatCard
import com.example.ui.components.SalesVsExpenseCanvasChart
import com.example.ui.theme.*
import com.example.util.FormatUtils

@Composable
fun DashboardScreen(
    metrics: DashboardMetrics,
    period: DashboardPeriod,
    currencySymbol: String,
    activeUser: UserAccountEntity?,
    onSelectPeriod: (DashboardPeriod) -> Unit,
    onNavigateRoute: (String) -> Unit,
    onLoadSampleCatalog: () -> Unit
) {
    val canSeeFinancials = activeUser?.role?.canViewFinancials != false

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Cash & Profit Summary Banner
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .background(
                        Brush.linearGradient(
                            listOf(Color(0xFF0F172A), CobaltPrimary, TealSecondary)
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
                                "Available Cash Balance",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                            Text(
                                text = if (canSeeFinancials) {
                                    FormatUtils.formatCurrency(metrics.availableCashBalance, currencySymbol)
                                } else "Restricted",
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
                            Text("New Sale", fontWeight = FontWeight.Bold)
                        }
                    }

                    HorizontalDivider(color = Color.White.copy(alpha = 0.2f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("Today's Sales", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.75f))
                            Text(
                                FormatUtils.formatCurrency(metrics.todayTotalSales, currencySymbol),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                color = Color.White
                            )
                        }
                        Column {
                            Text("Cash Sales", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.75f))
                            Text(
                                FormatUtils.formatCurrency(metrics.todayCashSales, currencySymbol),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                color = TealBright
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Installments", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.75f))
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

        // Quick Empty State Helper if catalog is empty
        if (metrics.totalProducts == 0) {
            item {
                EmptyStateBanner(
                    icon = Icons.Filled.Inventory2,
                    title = "No Electronics Products Yet",
                    description = "Add your inventory manually in Products or load a starter catalog of mobiles, bikes, TVs, ACs, and solar inverters.",
                    actionLabel = "Load Starter Catalog",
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
                        label = { Text(item.label) },
                        modifier = Modifier.weight(1f).testTag("period_${item.name.lowercase()}")
                    )
                }
            }
        }

        // 14 KPI Cards in clean 2-column rows
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KpiStatCard(
                    title = "Total Products",
                    value = "${metrics.totalProducts}",
                    subtitle = "${metrics.lowStockCount} low-stock alerts",
                    icon = Icons.Filled.Devices,
                    accentColor = CobaltPrimary,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateRoute("products") }
                )
                KpiStatCard(
                    title = "Stock Quantity",
                    value = "${metrics.totalStockQty}",
                    subtitle = "Units on hand",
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
                        title = "${period.label} Profit",
                        value = FormatUtils.formatCurrency(metrics.periodNetProfit, currencySymbol),
                        subtitle = "Gross: ${FormatUtils.formatCurrency(metrics.periodGrossProfit, currencySymbol)}",
                        icon = Icons.AutoMirrored.Filled.TrendingUp,
                        accentColor = ProfitGreen,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateRoute("reports") }
                    )
                    KpiStatCard(
                        title = "${period.label} Loss",
                        value = FormatUtils.formatCurrency(metrics.periodNetLoss, currencySymbol),
                        subtitle = "Net deficit if any",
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
                        title = "${period.label} Purchases",
                        value = FormatUtils.formatCurrency(metrics.periodPurchases, currencySymbol),
                        icon = Icons.Filled.LocalShipping,
                        accentColor = CobaltBright,
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateRoute("purchases") }
                    )
                    KpiStatCard(
                        title = "${period.label} Expenses",
                        value = FormatUtils.formatCurrency(metrics.periodExpenses, currencySymbol),
                        icon = Icons.Filled.ReceiptLong,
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
                    title = "Customer Receivables",
                    value = FormatUtils.formatCurrency(metrics.totalCustomerReceivables, currencySymbol),
                    subtitle = "Installment & credit due",
                    icon = Icons.Filled.People,
                    accentColor = CobaltPrimary,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateRoute("customers") }
                )
                KpiStatCard(
                    title = "Supplier Payables",
                    value = FormatUtils.formatCurrency(metrics.totalSupplierPayables, currencySymbol),
                    subtitle = "Outstanding vendor bills",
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
                    title = "Pending Installments",
                    value = "${metrics.pendingInstallmentsCount}",
                    subtitle = FormatUtils.formatCurrency(metrics.pendingInstallmentsAmount, currencySymbol),
                    icon = Icons.Filled.Schedule,
                    accentColor = TealSecondary,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateRoute("installments") }
                )
                KpiStatCard(
                    title = "Overdue Installments",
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
            Text("Quick Business Actions", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onNavigateRoute("installments") },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Collect EMI")
                }
                OutlinedButton(
                    onClick = { onNavigateRoute("expenses") },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Add Expense")
                }
                OutlinedButton(
                    onClick = { onNavigateRoute("reports") },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("P&L Report")
                }
            }
        }
    }
}
