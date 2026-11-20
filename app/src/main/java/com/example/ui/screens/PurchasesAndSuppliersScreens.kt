package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.data.repository.PurchaseCartItem
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.SyncBadge
import com.example.ui.theme.LossRed
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ProfitGreen
import com.example.util.FormatUtils

@Composable
fun PurchasesScreen(
    suppliers: List<SupplierEntity>,
    products: List<ProductEntity>,
    purchases: List<PurchaseEntity>,
    currencySymbol: String,
    onRecordPurchase: (SupplierEntity, String, List<PurchaseCartItem>, Double, PaymentMethod, String, () -> Unit) -> Unit
) {
    var showNewPurchase by remember { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showNewPurchase = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("New Purchase") }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (purchases.isEmpty()) {
                item {
                    EmptyStateBanner(
                        icon = Icons.Filled.LocalShipping,
                        title = "No Stock Purchases Yet",
                        description = "Record supplier invoices to automatically increase inventory stock and post supplier payables."
                    )
                }
            }
            items(purchases, key = { it.id }) { pur ->
                val due = (pur.totalAmount - pur.paidAmount).coerceAtLeast(0.0)
                ElevatedCard(shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(pur.invoiceNumber, style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily))
                            SyncBadge(pur.syncStatus)
                        }
                        Text("Supplier: ${pur.supplierName}", fontWeight = FontWeight.Medium)
                        Text(
                            "Total: ${FormatUtils.formatCurrency(pur.totalAmount, currencySymbol)} | Paid: ${FormatUtils.formatCurrency(pur.paidAmount, currencySymbol)} | Due: ${FormatUtils.formatCurrency(due, currencySymbol)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                            color = if (due > 0) LossRed else ProfitGreen
                        )
                        Text(FormatUtils.formatDateTime(pur.purchaseDate), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }

    if (showNewPurchase) {
        NewPurchaseDialog(
            suppliers = suppliers,
            products = products,
            currencySymbol = currencySymbol,
            onDismiss = { showNewPurchase = false },
            onSave = { sup, inv, items, paid, method, notes ->
                onRecordPurchase(sup, inv, items, paid, method, notes) { showNewPurchase = false }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewPurchaseDialog(
    suppliers: List<SupplierEntity>,
    products: List<ProductEntity>,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (SupplierEntity, String, List<PurchaseCartItem>, Double, PaymentMethod, String) -> Unit
) {
    var selectedSupplier by remember { mutableStateOf(suppliers.firstOrNull()) }
    var selectedProduct by remember { mutableStateOf(products.firstOrNull()) }
    var invoiceNo by remember { mutableStateOf(FormatUtils.generateInvoiceNumber("PUR")) }
    var qtyStr by remember { mutableStateOf("5") }
    var costStr by remember { mutableStateOf(selectedProduct?.purchasePrice?.toLong()?.toString() ?: "") }
    val items = remember { mutableStateListOf<PurchaseCartItem>() }
    var paidStr by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    var supExpanded by remember { mutableStateOf(false) }
    var prodExpanded by remember { mutableStateOf(false) }

    val total = items.sumOf { it.lineTotal }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Record Stock Purchase") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (suppliers.isEmpty() || products.isEmpty()) {
                    Text("Please add at least one Supplier and one Product first.", color = LossRed)
                } else {
                    ExposedDropdownMenuBox(expanded = supExpanded, onExpandedChange = { supExpanded = !supExpanded }) {
                        OutlinedTextField(
                            value = selectedSupplier?.name ?: "Select Supplier",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Supplier") },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = supExpanded, onDismissRequest = { supExpanded = false }) {
                            suppliers.forEach { s ->
                                DropdownMenuItem(text = { Text(s.name) }, onClick = { selectedSupplier = s; supExpanded = false })
                            }
                        }
                    }
                    OutlinedTextField(value = invoiceNo, onValueChange = { invoiceNo = it }, label = { Text("Supplier Invoice #") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    ExposedDropdownMenuBox(expanded = prodExpanded, onExpandedChange = { prodExpanded = !prodExpanded }) {
                        OutlinedTextField(
                            value = selectedProduct?.name ?: "Select Product",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text("Product") },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = prodExpanded, onDismissRequest = { prodExpanded = false }) {
                            products.forEach { p ->
                                DropdownMenuItem(text = { Text("${p.brand} ${p.name}") }, onClick = {
                                    selectedProduct = p
                                    costStr = p.purchasePrice.toLong().toString()
                                    prodExpanded = false
                                })
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(value = qtyStr, onValueChange = { qtyStr = it }, label = { Text("Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = costStr, onValueChange = { costStr = it }, label = { Text("Unit Cost") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        FilledTonalButton(onClick = {
                            val prod = selectedProduct ?: return@FilledTonalButton
                            val q = qtyStr.toIntOrNull() ?: 1
                            val c = costStr.toDoubleOrNull() ?: prod.purchasePrice
                            if (q > 0) items.add(PurchaseCartItem(prod, q, c))
                        }) { Text("Add") }
                    }
                    items.forEach { item ->
                        Text("• ${item.product.name} x${item.quantity} = ${FormatUtils.formatCurrency(item.lineTotal, currencySymbol)}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text("Total Purchase: ${FormatUtils.formatCurrency(total, currencySymbol)}", fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = paidStr,
                        onValueChange = { paidStr = it },
                        label = { Text("Amount Paid Now ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(PaymentMethod.CASH, PaymentMethod.BANK_TRANSFER).forEach { m ->
                            FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m.label) })
                        }
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val sup = selectedSupplier ?: return@Button
                    val paid = paidStr.toDoubleOrNull() ?: 0.0
                    onSave(sup, invoiceNo, items.toList(), paid, method, notes)
                },
                enabled = selectedSupplier != null && items.isNotEmpty()
            ) { Text("Save Purchase") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun SuppliersScreen(
    suppliers: List<SupplierEntity>,
    supplierPayments: List<SupplierPaymentEntity>,
    currencySymbol: String,
    onSaveSupplier: (SupplierEntity, () -> Unit) -> Unit,
    onRecordPayment: (SupplierEntity, Double, PaymentMethod, String) -> Unit
) {
    var showAddSupplier by remember { mutableStateOf(false) }
    var payingSupplier by remember { mutableStateOf<SupplierEntity?>(null) }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddSupplier = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text("Add Supplier") }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (suppliers.isEmpty()) {
                item {
                    EmptyStateBanner(
                        icon = Icons.Filled.Store,
                        title = "No Suppliers Added",
                        description = "Add electronics wholesalers and distributors to track purchases, ledger balances, and vendor payments."
                    )
                }
            }
            items(suppliers, key = { it.id }) { sup ->
                ElevatedCard(shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(sup.name, style = MaterialTheme.typography.titleMedium)
                            SyncBadge(sup.syncStatus)
                        }
                        Text("Contact: ${sup.contactPerson} • ${sup.phone}", style = MaterialTheme.typography.bodySmall)
                        Text(sup.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("Purchased: ${FormatUtils.formatCurrency(sup.totalPurchased, currencySymbol)}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily))
                                Text(
                                    "Payable: ${FormatUtils.formatCurrency(sup.outstandingBalance, currencySymbol)}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                    color = if (sup.outstandingBalance > 0) LossRed else ProfitGreen
                                )
                            }
                            if (sup.outstandingBalance > 0) {
                                FilledTonalButton(onClick = { payingSupplier = sup }) { Text("Pay Vendor") }
                            }
                        }
                    }
                }
            }

            if (supplierPayments.isNotEmpty()) {
                item { Text("Recent Supplier Payments", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
                items(supplierPayments.take(15), key = { it.id }) { pay ->
                    ElevatedCard(shape = MaterialTheme.shapes.small) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text(pay.supplierName, fontWeight = FontWeight.Medium)
                                Text("${pay.paymentMethod.label} • ${FormatUtils.formatDate(pay.paymentDate)}", style = MaterialTheme.typography.bodySmall)
                            }
                            Text(FormatUtils.formatCurrency(pay.amount, currencySymbol), style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily))
                        }
                    }
                }
            }
        }
    }

    if (showAddSupplier) {
        var name by remember { mutableStateOf("") }
        var contact by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var address by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddSupplier = false },
            title = { Text("Add Electronics Supplier") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Company / Supplier Name*") }, singleLine = true)
                    OutlinedTextField(value = contact, onValueChange = { contact = it }, label = { Text("Contact Person") }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number*") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true)
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Address") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveSupplier(SupplierEntity(name = name.trim(), contactPerson = contact.trim(), phone = phone.trim(), email = email.trim(), address = address.trim())) {
                            showAddSupplier = false
                        }
                    },
                    enabled = name.isNotBlank() && phone.isNotBlank()
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddSupplier = false }) { Text("Cancel") } }
        )
    }

    payingSupplier?.let { sup ->
        var amtStr by remember { mutableStateOf(sup.outstandingBalance.toLong().toString()) }
        var ref by remember { mutableStateOf("") }
        var method by remember { mutableStateOf(PaymentMethod.CASH) }
        AlertDialog(
            onDismissRequest = { payingSupplier = null },
            title = { Text("Pay ${sup.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Outstanding Balance: ${FormatUtils.formatCurrency(sup.outstandingBalance, currencySymbol)}")
                    OutlinedTextField(value = amtStr, onValueChange = { amtStr = it }, label = { Text("Payment Amount ($currencySymbol)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(PaymentMethod.CASH, PaymentMethod.BANK_TRANSFER).forEach { m ->
                            FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m.label) })
                        }
                    }
                    OutlinedTextField(value = ref, onValueChange = { ref = it }, label = { Text("Invoice / Cheque Ref") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amtStr.toDoubleOrNull() ?: 0.0
                    if (amt > 0) onRecordPayment(sup, amt, method, ref)
                    payingSupplier = null
                }) { Text("Record Payment") }
            },
            dismissButton = { TextButton(onClick = { payingSupplier = null }) { Text("Cancel") } }
        )
    }
}
