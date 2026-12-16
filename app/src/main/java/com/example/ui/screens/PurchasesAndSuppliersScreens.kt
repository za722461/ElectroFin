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
import com.example.ui.components.PosSurfaceCard
import com.example.ui.components.SyncBadge
import com.example.ui.i18n.LocalAppStrings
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
    val s = LocalAppStrings.current
    var showNewPurchase by remember { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showNewPurchase = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(s.newPurchase) }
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
                        title = s.noPurchasesTitle,
                        description = s.noPurchasesDesc
                    )
                }
            }
            items(purchases, key = { it.id }) { pur ->
                val due = (pur.totalAmount - pur.paidAmount).coerceAtLeast(0.0)
                PosSurfaceCard(shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(pur.invoiceNumber, style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily))
                            SyncBadge(pur.syncStatus)
                        }
                        Text("${s.supplierLabel}: ${pur.supplierName}", fontWeight = FontWeight.Medium)
                        Text(
                            "${s.grandTotal}: ${FormatUtils.formatCurrency(pur.totalAmount, currencySymbol)} | ${s.amountPaid}: ${FormatUtils.formatCurrency(pur.paidAmount, currencySymbol)} | ${s.remainingBalance}: ${FormatUtils.formatCurrency(due, currencySymbol)}",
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
    val s = LocalAppStrings.current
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
        title = { Text(s.recordStockPurchase) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (suppliers.isEmpty() || products.isEmpty()) {
                    Text(s.addSupplierProductFirst, color = LossRed)
                } else {
                    ExposedDropdownMenuBox(expanded = supExpanded, onExpandedChange = { supExpanded = !supExpanded }) {
                        OutlinedTextField(
                            value = selectedSupplier?.name ?: s.selectSupplier,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(s.supplierLabel) },
                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                        )
                        ExposedDropdownMenu(expanded = supExpanded, onDismissRequest = { supExpanded = false }) {
                            suppliers.forEach { sup ->
                                DropdownMenuItem(text = { Text(sup.name) }, onClick = { selectedSupplier = sup; supExpanded = false })
                            }
                        }
                    }
                    OutlinedTextField(value = invoiceNo, onValueChange = { invoiceNo = it }, label = { Text(s.supplierInvoiceNo) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    ExposedDropdownMenuBox(expanded = prodExpanded, onExpandedChange = { prodExpanded = !prodExpanded }) {
                        OutlinedTextField(
                            value = selectedProduct?.name ?: s.selectProduct,
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(s.productLabel) },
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
                        OutlinedTextField(value = qtyStr, onValueChange = { qtyStr = it }, label = { Text(s.qtyLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        OutlinedTextField(value = costStr, onValueChange = { costStr = it }, label = { Text(s.unitCost) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        FilledTonalButton(onClick = {
                            val prod = selectedProduct ?: return@FilledTonalButton
                            val q = qtyStr.toIntOrNull() ?: 1
                            val c = costStr.toDoubleOrNull() ?: prod.purchasePrice
                            if (q > 0) items.add(PurchaseCartItem(prod, q, c))
                        }) { Text(s.add) }
                    }
                    items.forEach { item ->
                        Text("• ${item.product.name} x${item.quantity} = ${FormatUtils.formatCurrency(item.lineTotal, currencySymbol)}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text("${s.grandTotal}: ${FormatUtils.formatCurrency(total, currencySymbol)}", fontWeight = FontWeight.Bold)
                    OutlinedTextField(
                        value = paidStr,
                        onValueChange = { paidStr = it },
                        label = { Text("${s.amountPaid} ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(PaymentMethod.CASH, PaymentMethod.BANK_TRANSFER).forEach { m ->
                            FilterChip(selected = method == m, onClick = { method = m }, label = { Text(s.shortPaymentMethod(m)) })
                        }
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(s.notesReceiptMemo) }, singleLine = true, modifier = Modifier.fillMaxWidth())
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
            ) { Text(s.savePurchase) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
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
    val s = LocalAppStrings.current
    var showAddSupplier by remember { mutableStateOf(false) }
    var payingSupplier by remember { mutableStateOf<SupplierEntity?>(null) }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAddSupplier = true },
                icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                text = { Text(s.addSupplier) }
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
                        title = s.noSuppliersTitle,
                        description = s.noSuppliersDesc
                    )
                }
            }
            items(suppliers, key = { it.id }) { sup ->
                PosSurfaceCard(shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(sup.name, style = MaterialTheme.typography.titleMedium)
                            SyncBadge(sup.syncStatus)
                        }
                        Text("${sup.contactPerson} • ${sup.phone}", style = MaterialTheme.typography.bodySmall)
                        Text(sup.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column {
                                Text("${s.purchasesWord}: ${FormatUtils.formatCurrency(sup.totalPurchased, currencySymbol)}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily))
                                Text(
                                    "${s.remainingBalance}: ${FormatUtils.formatCurrency(sup.outstandingBalance, currencySymbol)}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                                    color = if (sup.outstandingBalance > 0) LossRed else ProfitGreen
                                )
                            }
                            if (sup.outstandingBalance > 0) {
                                FilledTonalButton(onClick = { payingSupplier = sup }) { Text(s.payVendor) }
                            }
                        }
                    }
                }
            }

            if (supplierPayments.isNotEmpty()) {
                item { Text(s.recentSupplierPayments, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 8.dp)) }
                items(supplierPayments.take(15), key = { it.id }) { pay ->
                    PosSurfaceCard(shape = MaterialTheme.shapes.small) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text(pay.supplierName, fontWeight = FontWeight.Medium)
                                Text("${s.paymentMethodLabel(pay.paymentMethod)} • ${FormatUtils.formatDate(pay.paymentDate)}", style = MaterialTheme.typography.bodySmall)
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
            title = { Text(s.addElectronicsSupplier) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(s.companySupplierNameReq) }, singleLine = true)
                    OutlinedTextField(value = contact, onValueChange = { contact = it }, label = { Text(s.contactPerson) }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(s.phoneNumberReq) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text(s.emailLabel) }, singleLine = true)
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text(s.addressLabel) })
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
                ) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showAddSupplier = false }) { Text(s.cancel) } }
        )
    }

    payingSupplier?.let { sup ->
        var amtStr by remember { mutableStateOf(sup.outstandingBalance.toLong().toString()) }
        var ref by remember { mutableStateOf("") }
        var method by remember { mutableStateOf(PaymentMethod.CASH) }
        AlertDialog(
            onDismissRequest = { payingSupplier = null },
            title = { Text("${s.payVendor}: ${sup.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${s.remainingBalance}: ${FormatUtils.formatCurrency(sup.outstandingBalance, currencySymbol)}")
                    OutlinedTextField(value = amtStr, onValueChange = { amtStr = it }, label = { Text("${s.amountPaid} ($currencySymbol)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(PaymentMethod.CASH, PaymentMethod.BANK_TRANSFER).forEach { m ->
                            FilterChip(selected = method == m, onClick = { method = m }, label = { Text(s.shortPaymentMethod(m)) })
                        }
                    }
                    OutlinedTextField(value = ref, onValueChange = { ref = it }, label = { Text(s.invoiceChequeRef) }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amtStr.toDoubleOrNull() ?: 0.0
                    if (amt > 0) onRecordPayment(sup, amt, method, ref)
                    payingSupplier = null
                }) { Text(s.recordPayment) }
            },
            dismissButton = { TextButton(onClick = { payingSupplier = null }) { Text(s.cancel) } }
        )
    }
}
