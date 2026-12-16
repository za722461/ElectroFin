package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.data.preferences.BusinessSettings
import com.example.export.PdfAndCsvExporter
import com.example.ui.PosMainState
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.PosSurfaceCard
import com.example.ui.components.SyncBadge
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.LossRed
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ProfitGreen
import com.example.util.FormatUtils

@Composable
fun ExpensesScreen(
    expenses: List<ExpenseEntity>,
    currencySymbol: String,
    onAddExpense: (ExpenseCategory, Double, String, PaymentMethod) -> Unit
) {
    val s = LocalAppStrings.current
    var showAdd by remember { mutableStateOf(false) }
    val totalExpenses = expenses.sumOf { it.amount }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(s.addExpense) }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                PosSurfaceCard(shape = MaterialTheme.shapes.medium) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text(s.totalRecordedExpenses, style = MaterialTheme.typography.labelMedium)
                            Text(FormatUtils.formatCurrency(totalExpenses, currencySymbol), style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily), color = LossRed)
                        }
                        Text("${expenses.size}", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            if (expenses.isEmpty()) {
                item {
                    EmptyStateBanner(
                        icon = Icons.Filled.ReceiptLong,
                        title = s.noExpensesTitle,
                        description = s.noExpensesDesc
                    )
                }
            }
            items(expenses, key = { it.id }) { exp ->
                PosSurfaceCard(shape = MaterialTheme.shapes.medium) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(s.expenseCategoryLabel(exp.category), fontWeight = FontWeight.SemiBold)
                                SyncBadge(exp.syncStatus)
                            }
                            Text(exp.description, style = MaterialTheme.typography.bodySmall)
                            Text("${s.paymentMethodLabel(exp.paymentMethod)} • ${FormatUtils.formatDateTime(exp.expenseDate)}", style = MaterialTheme.typography.labelSmall)
                        }
                        Text(
                            FormatUtils.formatCurrency(exp.amount, currencySymbol),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                            color = LossRed
                        )
                    }
                }
            }
        }
    }

    if (showAdd) {
        var category by remember { mutableStateOf(ExpenseCategory.SHOP_RENT) }
        var amountStr by remember { mutableStateOf("") }
        var desc by remember { mutableStateOf("") }
        var method by remember { mutableStateOf(PaymentMethod.CASH) }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(s.recordBusinessExpense) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ExpenseCategory.entries) { c ->
                            FilterChip(selected = category == c, onClick = { category = c }, label = { Text(s.expenseCategoryLabel(c)) })
                        }
                    }
                    OutlinedTextField(value = amountStr, onValueChange = { amountStr = it }, label = { Text("Amount ($currencySymbol)*") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text(s.description) })
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(PaymentMethod.CASH, PaymentMethod.BANK_TRANSFER).forEach { m ->
                            FilterChip(selected = method == m, onClick = { method = m }, label = { Text(s.shortPaymentMethod(m)) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amountStr.toDoubleOrNull() ?: 0.0
                    if (amt > 0) onAddExpense(category, amt, desc, method)
                    showAdd = false
                }) { Text(s.saveExpense) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(s.cancel) } }
        )
    }
}

@Composable
fun CashbookScreen(
    entries: List<CashbookEntryEntity>,
    currencySymbol: String,
    onManualEntry: (CashbookType, CashbookCategory, Double, PaymentMethod, String) -> Unit
) {
    val s = LocalAppStrings.current
    var showAdd by remember { mutableStateOf(false) }
    val cashIn = entries.filter { it.type == CashbookType.CASH_IN }.sumOf { it.amount }
    val cashOut = entries.filter { it.type == CashbookType.CASH_OUT }.sumOf { it.amount }
    val closing = cashIn - cashOut
    val opening = entries.filter { it.category == CashbookCategory.OPENING_BALANCE }.sumOf { it.amount }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                icon = { Icon(Icons.Filled.AccountBalanceWallet, contentDescription = null) },
                text = { Text(s.cashBankEntry) }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                PosSurfaceCard(shape = MaterialTheme.shapes.large) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(s.cashbookSummary, style = MaterialTheme.typography.titleMedium)
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Opening: ${FormatUtils.formatCurrency(opening, currencySymbol)}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily))
                            Text("Closing: ${FormatUtils.formatCurrency(closing, currencySymbol)}", style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.primary)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Cash In: ${FormatUtils.formatCurrency(cashIn, currencySymbol)}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily), color = ProfitGreen)
                            Text("Cash Out: ${FormatUtils.formatCurrency(cashOut, currencySymbol)}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily), color = LossRed)
                        }
                    }
                }
            }

            if (entries.isEmpty()) {
                item {
                    EmptyStateBanner(
                        icon = Icons.Filled.MenuBook,
                        title = s.cashbookEmptyTitle,
                        description = s.cashbookEmptyDesc
                    )
                }
            }

            items(entries, key = { it.id }) { e ->
                val isIn = e.type == CashbookType.CASH_IN
                PosSurfaceCard(shape = MaterialTheme.shapes.medium) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("${s.cashbookCategoryLabel(e.category)} (${s.paymentMethodLabel(e.paymentMethod)})", fontWeight = FontWeight.SemiBold)
                            Text(e.description, style = MaterialTheme.typography.bodySmall)
                            Text("Dr: ${e.debitAccount} | Cr: ${e.creditAccount}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("${FormatUtils.formatDateTime(e.entryDate)} • Ref: ${e.referenceId.ifBlank { "-" }}", style = MaterialTheme.typography.labelSmall)
                        }
                        Text(
                            text = (if (isIn) "+" else "-") + FormatUtils.formatCurrency(e.amount, currencySymbol),
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                            color = if (isIn) ProfitGreen else LossRed
                        )
                    }
                }
            }
        }
    }

    if (showAdd) {
        var type by remember { mutableStateOf(CashbookType.CASH_IN) }
        var category by remember { mutableStateOf(CashbookCategory.OPENING_BALANCE) }
        var amountStr by remember { mutableStateOf("") }
        var method by remember { mutableStateOf(PaymentMethod.CASH) }
        var desc by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(s.manualCashbookEntry) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CashbookType.entries.forEach { t ->
                            FilterChip(selected = type == t, onClick = { type = t }, label = { Text(s.cashbookTypeLabel(t)) })
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(CashbookCategory.OPENING_BALANCE, CashbookCategory.BANK_DEPOSIT, CashbookCategory.BANK_WITHDRAWAL, CashbookCategory.CASH_ADJUSTMENT)) { c ->
                            FilterChip(selected = category == c, onClick = { category = c }, label = { Text(s.cashbookCategoryLabel(c)) })
                        }
                    }
                    OutlinedTextField(value = amountStr, onValueChange = { amountStr = it }, label = { Text("Amount ($currencySymbol)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(PaymentMethod.CASH, PaymentMethod.BANK_TRANSFER).forEach { m ->
                            FilterChip(selected = method == m, onClick = { method = m }, label = { Text(s.shortPaymentMethod(m)) })
                        }
                    }
                    OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text(s.narrationReference) })
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amountStr.toDoubleOrNull() ?: 0.0
                    if (amt > 0) onManualEntry(type, category, amt, method, desc)
                    showAdd = false
                }) { Text(s.postEntry) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(s.cancel) } }
        )
    }
}

enum class ReportType(val title: String) {
    DAILY_SALES("Daily Sales Report"),
    MONTHLY_SALES("Monthly Sales Report"),
    YEARLY_SALES("Yearly Sales Report"),
    PRODUCT_STOCK("Product Stock Report"),
    PURCHASE_REPORT("Purchase Report"),
    PROFIT_LOSS("Profit & Loss Report"),
    CUSTOMER_LEDGER("Customer Ledger"),
    SUPPLIER_LEDGER("Supplier Ledger"),
    INSTALLMENT_REPORT("Installment Report"),
    OVERDUE_INSTALLMENTS("Overdue Installment Report"),
    EXPENSE_REPORT("Expense Report"),
    CASHBOOK_REPORT("Cashbook Report"),
    PRODUCT_PROFIT("Product-wise Profit Report")
}

enum class DateRangeFilter(val label: String, val days: Int) {
    TODAY("Today", 1),
    WEEK("7 Days", 7),
    MONTH("30 Days", 30),
    YEAR("365 Days", 365),
    ALL("All Time", 3650)
}

@Composable
fun ReportsScreen(
    state: PosMainState,
    settings: BusinessSettings,
    onNotify: (String) -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    var selectedReport by remember { mutableStateOf(ReportType.PROFIT_LOSS) }
    var selectedRange by remember { mutableStateOf(DateRangeFilter.MONTH) }
    val cur = settings.currencySymbol

    val minDate = remember(selectedRange) {
        if (selectedRange == DateRangeFilter.TODAY) FormatUtils.startOfTodayMillis()
        else FormatUtils.daysAgoMillis(selectedRange.days)
    }

    val reportData = remember(state, selectedReport, minDate, cur, s.language) {
        buildReportTable(state, selectedReport, minDate, cur, s)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(ReportType.entries) { r ->
                    FilterChip(
                        selected = selectedReport == r,
                        onClick = { selectedReport = r },
                        label = { Text(s.reportTitle(r)) }
                    )
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(DateRangeFilter.entries) { d ->
                    FilterChip(
                        selected = selectedRange == d,
                        onClick = { selectedRange = d },
                        label = { Text(s.dateRangeLabel(d)) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        val file = PdfAndCsvExporter.generateReportPdf(context, settings, selectedReport.title, selectedRange.label, reportData.headers, reportData.rows)
                        PdfAndCsvExporter.shareFile(context, file, "application/pdf", preferWhatsApp = false)
                        onNotify("PDF generated: ${file.name}")
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.pdf)
                }
                FilledTonalButton(
                    onClick = {
                        val file = PdfAndCsvExporter.generateCsvReport(context, selectedReport.title, reportData.headers, reportData.rows)
                        PdfAndCsvExporter.shareFile(context, file, "text/csv", preferWhatsApp = false)
                        onNotify("Excel CSV generated: ${file.name}")
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(s.excelCsv)
                }
                OutlinedButton(
                    onClick = {
                        val file = PdfAndCsvExporter.generateReportPdf(context, settings, selectedReport.title, selectedRange.label, reportData.headers, reportData.rows)
                        PdfAndCsvExporter.printPdf(context, file, selectedReport.title)
                    }
                ) {
                    Icon(Icons.Filled.Print, contentDescription = s.printReportDesc, modifier = Modifier.size(18.dp))
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                PosSurfaceCard(shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(s.reportTitle(selectedReport), style = MaterialTheme.typography.titleMedium)
                        Text(reportData.summaryLine, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            items(reportData.rows) { row ->
                PosSurfaceCard(shape = MaterialTheme.shapes.small) {
                    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        row.forEachIndexed { idx, value ->
                            val header = reportData.headers.getOrElse(idx) { "" }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(header, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(value, style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily), fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class ReportTable(
    val summaryLine: String,
    val headers: List<String>,
    val rows: List<List<String>>
)

private fun buildReportTable(state: PosMainState, type: ReportType, minDate: Long, cur: String, str: AppStrings): ReportTable {
    val sales = state.sales.filter { it.saleDate >= minDate }
    val purchases = state.purchases.filter { it.purchaseDate >= minDate }
    val expenses = state.expenses.filter { it.expenseDate >= minDate }
    val payments = state.installmentPayments.filter { it.paymentDate >= minDate }
    val startToday = FormatUtils.startOfTodayMillis()

    return when (type) {
        ReportType.DAILY_SALES, ReportType.MONTHLY_SALES, ReportType.YEARLY_SALES -> {
            val total = sales.sumOf { it.grandTotal }
            val cash = sales.filter { it.saleType == SaleType.CASH }.sumOf { it.grandTotal }
            val inst = sales.filter { it.saleType == SaleType.INSTALLMENT }.sumOf { it.grandTotal }
            ReportTable(
                summaryLine = "Total: ${FormatUtils.formatCurrency(total, cur)} (${str.cashWord} ${FormatUtils.formatCurrency(cash, cur)} | ${str.installmentWord} ${FormatUtils.formatCurrency(inst, cur)})",
                headers = listOf("Invoice", "Type", "Customer", "Total", "Paid"),
                rows = sales.map {
                    listOf(it.invoiceNumber, str.saleTypeLabel(it.saleType), it.customerName, FormatUtils.formatCurrency(it.grandTotal, cur), FormatUtils.formatCurrency(it.paidAmount, cur))
                }
            )
        }
        ReportType.PROFIT_LOSS -> {
            val cashSalesTotal = sales.filter { it.saleType == SaleType.CASH }.sumOf { it.paidAmount }
            val instDownPayments = sales.filter { it.saleType == SaleType.INSTALLMENT }.sumOf { it.paidAmount }
            val instCollected = payments.sumOf { it.amountPaid + it.lateFeePaid }
            val totalCashReceived = cashSalesTotal + instDownPayments + instCollected
            val totalAccruedSales = sales.sumOf { it.grandTotal }
            val cogs = sales.sumOf { it.totalCost }
            val grossProfit = totalAccruedSales - cogs
            val opExp = expenses.sumOf { it.amount }
            val netProfit = grossProfit - opExp
            val receivables = state.contracts.sumOf { it.currentOutstanding }
            val payables = state.suppliers.sumOf { it.outstandingBalance }

            ReportTable(
                summaryLine = "Net Profit/Loss: ${FormatUtils.formatCurrency(netProfit, cur)} | Cash Received: ${FormatUtils.formatCurrency(totalCashReceived, cur)} | Receivables: ${FormatUtils.formatCurrency(receivables, cur)}",
                headers = listOf("Line Item", "Amount"),
                rows = listOf(
                    listOf("Total Purchases (Period)", FormatUtils.formatCurrency(purchases.sumOf { it.totalAmount }, cur)),
                    listOf("Total Accrued Sales", FormatUtils.formatCurrency(totalAccruedSales, cur)),
                    listOf("Recognized Cash Received (Cash Sales + Down + EMIs)", FormatUtils.formatCurrency(totalCashReceived, cur)),
                    listOf("Cost of Goods Sold (COGS)", FormatUtils.formatCurrency(cogs, cur)),
                    listOf("Gross Profit", FormatUtils.formatCurrency(grossProfit, cur)),
                    listOf("Operating Expenses", FormatUtils.formatCurrency(opExp, cur)),
                    listOf("Net Profit / (Loss)", FormatUtils.formatCurrency(netProfit, cur)),
                    listOf("Outstanding Installment Receivables (Separate)", FormatUtils.formatCurrency(receivables, cur)),
                    listOf("Outstanding Supplier Payables", FormatUtils.formatCurrency(payables, cur))
                )
            )
        }
        ReportType.PRODUCT_STOCK -> ReportTable(
            summaryLine = "${state.products.size} products • ${state.products.sumOf { it.stockQty }} units",
            headers = listOf("Product", "Brand", "Qty", "Buy Price", "Retail Price"),
            rows = state.products.map {
                listOf(it.name, it.brand, "${it.stockQty}", FormatUtils.formatCurrency(it.purchasePrice, cur), FormatUtils.formatCurrency(it.retailPrice, cur))
            }
        )
        ReportType.PURCHASE_REPORT -> ReportTable(
            summaryLine = "Total Purchased: ${FormatUtils.formatCurrency(purchases.sumOf { it.totalAmount }, cur)}",
            headers = listOf("Invoice", "Supplier", "Total", "Paid", "Date"),
            rows = purchases.map {
                listOf(it.invoiceNumber, it.supplierName, FormatUtils.formatCurrency(it.totalAmount, cur), FormatUtils.formatCurrency(it.paidAmount, cur), FormatUtils.formatDate(it.purchaseDate))
            }
        )
        ReportType.CUSTOMER_LEDGER -> ReportTable(
            summaryLine = "${state.customers.size} customers registered",
            headers = listOf("Customer", "Mobile", "Contracts", "Remaining Due"),
            rows = state.customers.map { c ->
                val cons = state.contracts.filter { it.customerId == c.id }
                listOf(c.name, c.mobile, "${cons.size}", FormatUtils.formatCurrency(cons.sumOf { it.currentOutstanding }, cur))
            }
        )
        ReportType.SUPPLIER_LEDGER -> ReportTable(
            summaryLine = "Total Payables: ${FormatUtils.formatCurrency(state.suppliers.sumOf { it.outstandingBalance }, cur)}",
            headers = listOf("Supplier", "Phone", "Purchased", "Paid", "Payable"),
            rows = state.suppliers.map { s ->
                listOf(s.name, s.phone, FormatUtils.formatCurrency(s.totalPurchased, cur), FormatUtils.formatCurrency(s.totalPaid, cur), FormatUtils.formatCurrency(s.outstandingBalance, cur))
            }
        )
        ReportType.INSTALLMENT_REPORT -> ReportTable(
            summaryLine = "${state.contracts.size} contracts • Outstanding: ${FormatUtils.formatCurrency(state.contracts.sumOf { it.currentOutstanding }, cur)}",
            headers = listOf("Contract", "Customer", "Product", "Paid", "Remaining"),
            rows = state.contracts.map { c ->
                listOf(c.invoiceNumber, c.customerName, c.productName, FormatUtils.formatCurrency(c.totalPaidTowardInstallments, cur), FormatUtils.formatCurrency(c.currentOutstanding, cur))
            }
        )
        ReportType.OVERDUE_INSTALLMENTS -> {
            val overdue = state.schedules.filter { it.status != ScheduleStatus.PAID && it.dueDate < startToday }
            ReportTable(
                summaryLine = "${overdue.size} overdue installments • ${FormatUtils.formatCurrency(overdue.sumOf { it.balanceDue }, cur)}",
                headers = listOf("Contract ID", "EMI #", "Due Date", "Balance Due"),
                rows = overdue.map { s ->
                    val contract = state.contracts.firstOrNull { it.id == s.contractId }
                    listOf(contract?.customerName ?: "#${s.contractId}", "#${s.installmentNumber}", FormatUtils.formatDate(s.dueDate), FormatUtils.formatCurrency(s.balanceDue, cur))
                }
            )
        }
        ReportType.EXPENSE_REPORT -> ReportTable(
            summaryLine = "${str.expensesWord}: ${FormatUtils.formatCurrency(expenses.sumOf { it.amount }, cur)}",
            headers = listOf("Category", "Description", "Method", "Amount", "Date"),
            rows = expenses.map { e ->
                listOf(str.expenseCategoryLabel(e.category), e.description, str.paymentMethodLabel(e.paymentMethod), FormatUtils.formatCurrency(e.amount, cur), FormatUtils.formatDate(e.expenseDate))
            }
        )
        ReportType.CASHBOOK_REPORT -> {
            val entries = state.cashbook.filter { it.entryDate >= minDate }
            ReportTable(
                summaryLine = "In: ${FormatUtils.formatCurrency(entries.filter { it.type == CashbookType.CASH_IN }.sumOf { it.amount }, cur)} | Out: ${FormatUtils.formatCurrency(entries.filter { it.type == CashbookType.CASH_OUT }.sumOf { it.amount }, cur)}",
                headers = listOf("Type", "Category", "Debit / Credit", "Amount", "Date"),
                rows = entries.map { e ->
                    listOf(str.cashbookTypeLabel(e.type), str.cashbookCategoryLabel(e.category), "${e.debitAccount} / ${e.creditAccount}", FormatUtils.formatCurrency(e.amount, cur), FormatUtils.formatDate(e.entryDate))
                }
            )
        }
        ReportType.PRODUCT_PROFIT -> {
            val grouped = state.saleItems.groupBy { it.productName }
            ReportTable(
                summaryLine = "Product-wise gross profit breakdown",
                headers = listOf("Product", "Units Sold", "Revenue", "Profit"),
                rows = grouped.map { (name, list) ->
                    listOf(name, "${list.sumOf { it.quantity }}", FormatUtils.formatCurrency(list.sumOf { it.lineTotal }, cur), FormatUtils.formatCurrency(list.sumOf { it.lineProfit }, cur))
                }
            )
        }
    }
}
