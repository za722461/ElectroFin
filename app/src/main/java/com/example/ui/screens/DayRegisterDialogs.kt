package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.preferences.BusinessDaySession
import com.example.ui.DashboardMetrics
import com.example.ui.theme.LossRed
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ProfitGreen
import com.example.util.FormatUtils
import kotlin.math.abs

@Composable
fun OpenDayDialog(
    dateKey: String,
    currencySymbol: String,
    allowDismiss: Boolean = false,
    onDismiss: () -> Unit = {},
    onOpenDay: (Double) -> Unit
) {
    var openingText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = { if (allowDismiss) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = allowDismiss,
            dismissOnClickOutside = allowDismiss,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 460.dp)
                .testTag("open_day_dialog"),
            shape = MaterialTheme.shapes.large,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.LockOpen,
                                contentDescription = "Open Day",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Column {
                        Text(
                            text = "Open Day — Cash Register",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = BusinessDaySession.formatDisplayDate(dateKey),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = "Enter today's actual cash in the drawer to start daily sales, installment collections, and expense tracking.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = openingText,
                    onValueChange = { input ->
                        if (input.isEmpty() || input.matches(Regex("^\\d*(\\.\\d{0,2})?$"))) {
                            openingText = input
                            errorText = null
                        }
                    },
                    label = { Text("Opening Cash ($currencySymbol)") },
                    placeholder = { Text("0") },
                    singleLine = true,
                    isError = errorText != null,
                    supportingText = {
                        if (errorText != null) {
                            Text(errorText ?: "")
                        } else {
                            Text("Enter 0 if starting with an empty drawer today.")
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_day_cash_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (allowDismiss) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Cancel")
                        }
                    }
                    Button(
                        onClick = {
                            val trimmed = openingText.trim()
                            val parsed = if (trimmed.isEmpty()) 0.0 else trimmed.toDoubleOrNull()
                            if (parsed == null || parsed < 0.0) {
                                errorText = "Please enter a valid cash amount (0 or higher)."
                            } else {
                                onOpenDay(parsed)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("open_day_confirm_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PointOfSale,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Start Day")
                    }
                }
            }
        }
    }
}

@Composable
fun CloseDayDialog(
    metrics: DashboardMetrics,
    currencySymbol: String,
    isLogoutFlow: Boolean,
    onDismiss: () -> Unit,
    onCloseDay: (Double, (String) -> Unit) -> Unit
) {
    var countedText by remember { mutableStateOf("") }
    var submitError by remember { mutableStateOf<String?>(null) }

    val expected = metrics.todayExpectedDrawerCash
    val parsedCounted = countedText.trim().toDoubleOrNull()
    val hasInput = countedText.trim().isNotEmpty() && parsedCounted != null && parsedCounted >= 0.0
    val difference = if (hasInput) (parsedCounted ?: 0.0) - expected else null
    val isExactMatch = difference != null && abs(difference) < 0.01

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .widthIn(max = 500.dp)
                .testTag("close_day_dialog"),
            shape = MaterialTheme.shapes.large,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isLogoutFlow) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isLogoutFlow) Icons.AutoMirrored.Filled.Logout else Icons.Filled.PointOfSale,
                                contentDescription = "Close Day",
                                tint = if (isLogoutFlow) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isLogoutFlow) "Close Day & Logout" else "Close Day Reconciliation",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = BusinessDaySession.formatDisplayDate(metrics.todayDateKey),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Separate Daily Breakdown Card
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Today's Cash Breakdown",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        ReconcileRow("Opening Cash", metrics.todayOpeningCash, currencySymbol)
                        ReconcileRow("+ Cash Sales", metrics.todayCashSalesReceived, currencySymbol, ProfitGreen)
                        ReconcileRow("+ Installment Down Cash", metrics.todayInstallmentDownCash, currencySymbol, ProfitGreen)
                        ReconcileRow("+ EMI Collected (Cash)", metrics.todayInstallmentPaymentsCash, currencySymbol, ProfitGreen)
                        ReconcileRow("− Expenses (Cash)", metrics.todayExpensesCash, currencySymbol, LossRed)
                        if (metrics.todaySupplierPayCash > 0.0) {
                            ReconcileRow("− Supplier Payments (Cash)", metrics.todaySupplierPayCash, currencySymbol, LossRed)
                        }
                        if (metrics.todayPurchasePaidCash > 0.0) {
                            ReconcileRow("− Purchases Paid (Cash)", metrics.todayPurchasePaidCash, currencySymbol, LossRed)
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Expected Drawer Cash",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = FormatUtils.formatCurrency(expected, currencySymbol),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                // Separate Summary (Sales / Total Expenses / Digital)
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ReconcileRow("Total Sales Today (All)", metrics.todayTotalSales, currencySymbol)
                        ReconcileRow("Total Expenses Today (All)", metrics.todayExpensesTotal, currencySymbol)
                        if (metrics.todayDigitalReceived > 0.0) {
                            ReconcileRow("Bank / JazzCash / Digital", metrics.todayDigitalReceived, currencySymbol)
                        }
                    }
                }

                OutlinedTextField(
                    value = countedText,
                    onValueChange = { input ->
                        if (input.isEmpty() || input.matches(Regex("^\\d*(\\.\\d{0,2})?$"))) {
                            countedText = input
                            submitError = null
                        }
                    },
                    label = { Text("Actual Counted Cash ($currencySymbol)") },
                    placeholder = { Text(FormatUtils.formatCurrency(expected, currencySymbol)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("close_day_cash_input")
                )

                // Live Strict Difference Badge
                if (difference != null) {
                    val badgeColor = if (isExactMatch) ProfitGreen else LossRed
                    val badgeBg = badgeColor.copy(alpha = 0.12f)
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = badgeBg,
                        border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("close_day_diff_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (isExactMatch) Icons.Filled.CheckCircle else Icons.Filled.ErrorOutline,
                                contentDescription = null,
                                tint = badgeColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = when {
                                    isExactMatch -> "Matched — $currencySymbol 0 difference. Ready to close!"
                                    difference < 0 -> "Short by ${FormatUtils.formatCurrency(abs(difference), currencySymbol)} — Cannot close or logout until exact!"
                                    else -> "Extra by ${FormatUtils.formatCurrency(difference, currencySymbol)} — Cannot close or logout until exact!"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = badgeColor
                            )
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WarningAmber,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Even $currencySymbol 1 short or extra will block closing and logout.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (submitError != null) {
                    Text(
                        text = submitError ?: "",
                        style = MaterialTheme.typography.bodySmall,
                        color = LossRed,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            val amount = countedText.trim().toDoubleOrNull() ?: return@Button
                            onCloseDay(amount) { err -> submitError = err }
                        },
                        enabled = isExactMatch,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isLogoutFlow) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp)
                            .testTag("close_day_confirm_btn")
                    ) {
                        Text(
                            text = if (isLogoutFlow) "Close Day & Logout" else "Close Day",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun DayHistoryDialog(
    history: List<BusinessDaySession>,
    currencySymbol: String,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .widthIn(max = 520.dp)
                .heightIn(max = 600.dp)
                .testTag("day_history_dialog"),
            shape = MaterialTheme.shapes.large,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.History,
                        contentDescription = "Day History",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Daily Register History",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (history.isEmpty()) {
                    Text(
                        text = "No closed business days yet. Closed daily reconciliations will appear here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(history, key = { "${it.dateKey}_${it.openedAt}" }) { session ->
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = BusinessDaySession.formatDisplayDate(session.dateKey),
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Closed",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = ProfitGreen,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    ReconcileRow("Opening Cash", session.openingCash, currencySymbol)
                                    ReconcileRow("Total Sales", session.totalSales, currencySymbol)
                                    ReconcileRow("EMI Collected (Cash)", session.installmentPaymentsCash, currencySymbol)
                                    ReconcileRow("Expenses", session.totalExpenses, currencySymbol)
                                    if (session.digitalReceived > 0.0) {
                                        ReconcileRow("Digital Received", session.digitalReceived, currencySymbol)
                                    }
                                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                                    ReconcileRow(
                                        label = "Closing Cash (Matched)",
                                        amount = session.closingCash,
                                        currencySymbol = currencySymbol,
                                        valueColor = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Close")
                }
            }
        }
    }
}

@Composable
private fun ReconcileRow(
    label: String,
    amount: Double,
    currencySymbol: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = FormatUtils.formatCurrency(amount, currencySymbol),
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
            fontWeight = FontWeight.SemiBold,
            color = valueColor
        )
    }
}
