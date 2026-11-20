package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.*
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.SyncBadge
import com.example.ui.theme.LossRed
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ProfitGreen
import com.example.util.FormatUtils

@Composable
fun CustomersScreen(
    customers: List<CustomerEntity>,
    sales: List<SaleEntity>,
    contracts: List<InstallmentContractEntity>,
    schedules: List<InstallmentScheduleEntity>,
    currencySymbol: String,
    onSaveCustomer: (CustomerEntity, () -> Unit) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var showAdd by remember { mutableStateOf(false) }
    var selectedCustomer by remember { mutableStateOf<CustomerEntity?>(null) }

    val startToday = remember { FormatUtils.startOfTodayMillis() }
    val filtered = remember(customers, search) {
        customers.filter {
            search.isBlank() || it.name.contains(search, true) || it.mobile.contains(search, true) || it.cnic.contains(search, true)
        }
    }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                icon = { Icon(Icons.Filled.PersonAdd, contentDescription = null) },
                text = { Text("Add Customer") }
            )
        }
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding)) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search customer name, CNIC, or mobile") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filtered.isEmpty()) {
                    item {
                        EmptyStateBanner(
                            icon = Icons.Filled.People,
                            title = "No Customers Registered",
                            description = "Customers added manually or during POS Cash/Installment sales appear here with full ledgers."
                        )
                    }
                }
                items(filtered, key = { it.id }) { cust ->
                    val custContracts = contracts.filter { it.customerId == cust.id }
                    val custSales = sales.filter { it.customerId == cust.id }
                    val totalPaid = custSales.sumOf { it.paidAmount } + custContracts.sumOf { it.totalPaidTowardInstallments }
                    val remaining = custContracts.sumOf { it.currentOutstanding } +
                        custSales.filter { it.saleType == SaleType.CASH }.sumOf { it.remainingAmount }
                    val overdueCount = custContracts.sumOf { c ->
                        schedules.count { it.contractId == c.id && it.status != ScheduleStatus.PAID && it.dueDate < startToday }
                    }

                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth().clickable { selectedCustomer = cust },
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (cust.photoUri.isNotBlank()) {
                                AsyncImage(
                                    model = cust.photoUri,
                                    contentDescription = cust.name,
                                    modifier = Modifier.size(52.dp).clip(MaterialTheme.shapes.small),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Icon(Icons.Filled.AccountCircle, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(cust.name, style = MaterialTheme.typography.titleMedium)
                                    SyncBadge(cust.syncStatus)
                                }
                                Text("${cust.mobile} • CNIC: ${cust.cnic.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "Paid: ${FormatUtils.formatCurrency(totalPaid, currencySymbol)} | Due: ${FormatUtils.formatCurrency(remaining, currencySymbol)}" +
                                        if (overdueCount > 0) " • $overdueCount overdue" else "",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                    color = if (overdueCount > 0) LossRed else ProfitGreen
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        var name by remember { mutableStateOf("") }
        var father by remember { mutableStateOf("") }
        var cnic by remember { mutableStateOf("") }
        var mobile by remember { mutableStateOf("") }
        var address by remember { mutableStateOf("") }
        var whatsapp by remember { mutableStateOf("") }
        var city by remember { mutableStateOf("") }
        var photoUri by remember { mutableStateOf("") }
        var cnicFrontUri by remember { mutableStateOf("") }
        var cnicBackUri by remember { mutableStateOf("") }
        var guarantorName by remember { mutableStateOf("") }
        var guarantorPhone by remember { mutableStateOf("") }
        var guarantorCnic by remember { mutableStateOf("") }
        var guarantorAddress by remember { mutableStateOf("") }

        val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) photoUri = uri.toString()
        }
        val frontPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) cnicFrontUri = uri.toString()
        }
        val backPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) cnicBackUri = uri.toString()
        }

        val isCoreValid = name.isNotBlank() && father.isNotBlank() && cnic.isNotBlank() && mobile.isNotBlank() && address.isNotBlank()

        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Add Customer") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 430.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Customer's Own Data (Compulsory)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name*") }, isError = name.isBlank(), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = father, onValueChange = { father = it }, label = { Text("Father Name*") }, isError = father.isBlank(), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = cnic, onValueChange = { cnic = it }, label = { Text("CNIC Number*") }, isError = cnic.isBlank(), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text("Mobile Number*") }, isError = mobile.isBlank(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Complete Address*") }, isError = address.isBlank(), modifier = Modifier.fillMaxWidth())

                    HorizontalDivider()
                    Text("Extra Details & Guarantor (Optional)", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(value = whatsapp, onValueChange = { whatsapp = it }, label = { Text("WhatsApp # (Optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.weight(1f)) {
                            Text(if (photoUri.isBlank()) "Photo" else "Photo ✓")
                        }
                        OutlinedButton(onClick = { frontPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.weight(1f)) {
                            Text(if (cnicFrontUri.isBlank()) "CNIC F" else "Front ✓")
                        }
                        OutlinedButton(onClick = { backPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.weight(1f)) {
                            Text(if (cnicBackUri.isBlank()) "CNIC B" else "Back ✓")
                        }
                    }
                    OutlinedTextField(value = guarantorName, onValueChange = { guarantorName = it }, label = { Text("Guarantor Name (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = guarantorPhone, onValueChange = { guarantorPhone = it }, label = { Text("Guarantor Phone (Optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = guarantorCnic, onValueChange = { guarantorCnic = it }, label = { Text("Guarantor CNIC (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = guarantorAddress, onValueChange = { guarantorAddress = it }, label = { Text("Guarantor Address (Optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveCustomer(
                            CustomerEntity(
                                name = name.trim(),
                                fatherName = father.trim(),
                                cnic = cnic.trim(),
                                mobile = mobile.trim(),
                                whatsapp = whatsapp.trim(),
                                city = city.trim(),
                                address = address.trim(),
                                photoUri = photoUri,
                                cnicFrontUri = cnicFrontUri,
                                cnicBackUri = cnicBackUri,
                                guarantorName = guarantorName.trim(),
                                guarantorPhone = guarantorPhone.trim(),
                                guarantorCnic = guarantorCnic.trim(),
                                guarantorAddress = guarantorAddress.trim()
                            )
                        ) {
                            showAdd = false
                        }
                    },
                    enabled = isCoreValid
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }

    selectedCustomer?.let { cust ->
        val custSales = sales.filter { it.customerId == cust.id }
        val custContracts = contracts.filter { it.customerId == cust.id }
        AlertDialog(
            onDismissRequest = { selectedCustomer = null },
            title = { Text("${cust.name} — Ledger") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Mobile: ${cust.mobile} | WhatsApp: ${cust.whatsapp.ifBlank { cust.mobile }}")
                    Text("CNIC: ${cust.cnic.ifBlank { "-" }} | Address: ${cust.address}, ${cust.city}", style = MaterialTheme.typography.bodySmall)
                    if (cust.guarantorName.isNotBlank()) {
                        Text("Guarantor: ${cust.guarantorName} (${cust.guarantorPhone})", style = MaterialTheme.typography.bodySmall)
                    }
                    HorizontalDivider()
                    Text("Cash Sales (${custSales.count { it.saleType == SaleType.CASH }})", fontWeight = FontWeight.SemiBold)
                    custSales.filter { it.saleType == SaleType.CASH }.take(5).forEach { s ->
                        Text("${s.invoiceNumber}: ${FormatUtils.formatCurrency(s.grandTotal, currencySymbol)}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text("Installment Contracts (${custContracts.size})", fontWeight = FontWeight.SemiBold)
                    custContracts.forEach { c ->
                        Text("${c.invoiceNumber} (${c.productName}): Due ${FormatUtils.formatCurrency(c.currentOutstanding, currencySymbol)}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selectedCustomer = null }) { Text("Close") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReturnsWarrantyScreen(
    products: List<ProductEntity>,
    claims: List<ReturnWarrantyEntity>,
    currencySymbol: String,
    onCreateClaim: (ProductEntity, String, String, ReturnClaimType, ReturnCondition, Int, Double, String) -> Unit,
    onUpdateStatus: (ReturnWarrantyEntity, ClaimStatus) -> Unit
) {
    var showCreate by remember { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreate = true },
                icon = { Icon(Icons.Filled.AssignmentReturn, contentDescription = null) },
                text = { Text("New Claim / Return") }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (claims.isEmpty()) {
                item {
                    EmptyStateBanner(
                        icon = Icons.Filled.BuildCircle,
                        title = "No Returns or Warranty Claims",
                        description = "Process cash/installment returns, product exchanges, warranty repairs, and refunds with automatic stock & cashbook adjustments."
                    )
                }
            }
            items(claims, key = { it.id }) { claim ->
                ElevatedCard(shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${claim.claimType.label} • ${claim.productName}", fontWeight = FontWeight.SemiBold)
                            Text(claim.status.label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Text("Customer: ${claim.customerName} • Invoice: ${claim.invoiceNumber.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall)
                        Text("Condition: ${claim.condition.label} | Qty: ${claim.quantity} | Refund: ${FormatUtils.formatCurrency(claim.refundAmount, currencySymbol)}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily))
                        if (claim.repairNotes.isNotBlank()) Text(claim.repairNotes, style = MaterialTheme.typography.bodySmall)
                        if (claim.status == ClaimStatus.OPEN || claim.status == ClaimStatus.IN_REPAIR) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { onUpdateStatus(claim, ClaimStatus.RESOLVED) }) {
                                    Text("Mark Resolved")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        var selectedProd by remember { mutableStateOf(products.firstOrNull()) }
        var prodExpanded by remember { mutableStateOf(false) }
        var invoiceNo by remember { mutableStateOf("") }
        var customerName by remember { mutableStateOf("") }
        var claimType by remember { mutableStateOf(ReturnClaimType.CASH_RETURN) }
        var condition by remember { mutableStateOf(ReturnCondition.RESELLABLE) }
        var qtyStr by remember { mutableStateOf("1") }
        var refundStr by remember { mutableStateOf("0") }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showCreate = false },
            title = { Text("Return / Warranty / Repair") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (products.isEmpty()) {
                        Text("Add products first.")
                    } else {
                        ExposedDropdownMenuBox(expanded = prodExpanded, onExpandedChange = { prodExpanded = !prodExpanded }) {
                            OutlinedTextField(
                                value = selectedProd?.name ?: "",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Product") },
                                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                            )
                            ExposedDropdownMenu(expanded = prodExpanded, onDismissRequest = { prodExpanded = false }) {
                                products.forEach { p ->
                                    DropdownMenuItem(text = { Text(p.name) }, onClick = { selectedProd = p; prodExpanded = false })
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ReturnClaimType.entries.take(3).forEach { t ->
                                FilterChip(selected = claimType == t, onClick = { claimType = t }, label = { Text(t.label.split(" ").first()) })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(ReturnClaimType.WARRANTY_CLAIM, ReturnClaimType.REPAIR).forEach { t ->
                                FilterChip(selected = claimType == t, onClick = { claimType = t }, label = { Text(t.label.split(" ").first()) })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ReturnCondition.entries.forEach { c ->
                                FilterChip(selected = condition == c, onClick = { condition = c }, label = { Text(c.label) })
                            }
                        }
                        OutlinedTextField(value = invoiceNo, onValueChange = { invoiceNo = it }, label = { Text("Invoice #") }, singleLine = true)
                        OutlinedTextField(value = customerName, onValueChange = { customerName = it }, label = { Text("Customer Name") }, singleLine = true)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = qtyStr, onValueChange = { qtyStr = it }, label = { Text("Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            OutlinedTextField(value = refundStr, onValueChange = { refundStr = it }, label = { Text("Refund ($currencySymbol)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Repair / Return Notes") })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val p = selectedProd ?: return@Button
                        onCreateClaim(
                            p, invoiceNo, customerName.ifBlank { "Walk-in" }, claimType, condition,
                            qtyStr.toIntOrNull() ?: 1, refundStr.toDoubleOrNull() ?: 0.0, notes
                        )
                        showCreate = false
                    },
                    enabled = selectedProd != null
                ) { Text("Submit") }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text("Cancel") } }
        )
    }
}
