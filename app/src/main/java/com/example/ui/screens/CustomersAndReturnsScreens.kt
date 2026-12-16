package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import com.example.ui.components.PosSurfaceCard
import com.example.ui.components.SyncBadge
import com.example.ui.i18n.LocalAppStrings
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
    val s = LocalAppStrings.current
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
                text = { Text(s.addCustomer) }
            )
        }
    ) { innerPadding ->
        Column(Modifier.fillMaxSize().padding(innerPadding)) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text(s.searchCustomerPlaceholder) },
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
                            title = s.noCustomersTitle,
                            description = s.noCustomersDesc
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

                    Card(
                        modifier = Modifier.fillMaxWidth().clickable { selectedCustomer = cust },
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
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
                                Text("${cust.mobile} • ${cust.cnic.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "${s.amountPaid}: ${FormatUtils.formatCurrency(totalPaid, currencySymbol)} | ${s.remainingBalance}: ${FormatUtils.formatCurrency(remaining, currencySymbol)}" +
                                        if (overdueCount > 0) " • $overdueCount ${s.overdueOnly}" else "",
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
            title = { Text(s.addCustomer) },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 430.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(s.customerDataCompulsory, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(s.fullNameReq) }, isError = name.isBlank(), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = father, onValueChange = { father = it }, label = { Text(s.fatherNameReq) }, isError = father.isBlank(), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = cnic, onValueChange = { cnic = it }, label = { Text(s.cnicReq) }, isError = cnic.isBlank(), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = mobile, onValueChange = { mobile = it }, label = { Text(s.mobileReq) }, isError = mobile.isBlank(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text(s.completeAddressReq) }, isError = address.isBlank(), modifier = Modifier.fillMaxWidth())

                    HorizontalDivider()
                    Text(s.extraDetailsGuarantorOpt, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(value = whatsapp, onValueChange = { whatsapp = it }, label = { Text(s.whatsappOpt) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text(s.cityOpt) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedButton(onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.weight(1f)) {
                            Text(if (photoUri.isBlank()) s.photoOpt else s.photoChecked)
                        }
                        OutlinedButton(onClick = { frontPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.weight(1f)) {
                            Text(if (cnicFrontUri.isBlank()) s.cnicFront else s.cnicFrontChecked)
                        }
                        OutlinedButton(onClick = { backPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, modifier = Modifier.weight(1f)) {
                            Text(if (cnicBackUri.isBlank()) s.cnicBack else s.cnicBackChecked)
                        }
                    }
                    OutlinedTextField(value = guarantorName, onValueChange = { guarantorName = it }, label = { Text(s.guarantorNameOpt) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = guarantorPhone, onValueChange = { guarantorPhone = it }, label = { Text(s.guarantorPhoneOpt) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = guarantorCnic, onValueChange = { guarantorCnic = it }, label = { Text(s.guarantorCnicOpt) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = guarantorAddress, onValueChange = { guarantorAddress = it }, label = { Text(s.guarantorAddressOpt) }, singleLine = true, modifier = Modifier.fillMaxWidth())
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
                ) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(s.cancel) } }
        )
    }

    selectedCustomer?.let { cust ->
        val custSales = sales.filter { it.customerId == cust.id }
        val custContracts = contracts.filter { it.customerId == cust.id }
        AlertDialog(
            onDismissRequest = { selectedCustomer = null },
            title = { Text(cust.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${cust.mobile} | ${cust.whatsapp.ifBlank { cust.mobile }}")
                    Text("${cust.cnic.ifBlank { "-" }} | ${cust.address}, ${cust.city}", style = MaterialTheme.typography.bodySmall)
                    if (cust.guarantorName.isNotBlank()) {
                        Text("${cust.guarantorName} (${cust.guarantorPhone})", style = MaterialTheme.typography.bodySmall)
                    }
                    HorizontalDivider()
                    Text("${s.cashSales} (${custSales.count { it.saleType == SaleType.CASH }})", fontWeight = FontWeight.SemiBold)
                    custSales.filter { it.saleType == SaleType.CASH }.take(5).forEach { sale ->
                        Text("${sale.invoiceNumber}: ${FormatUtils.formatCurrency(sale.grandTotal, currencySymbol)}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text("${s.installments} (${custContracts.size})", fontWeight = FontWeight.SemiBold)
                    custContracts.forEach { c ->
                        Text("${c.invoiceNumber} (${c.productName}): ${FormatUtils.formatCurrency(c.currentOutstanding, currencySymbol)}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { selectedCustomer = null }) { Text(s.close) } }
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
    val s = LocalAppStrings.current
    var showCreate by remember { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showCreate = true },
                icon = { Icon(Icons.Filled.AssignmentReturn, contentDescription = null) },
                text = { Text(s.newClaimReturn) }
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
                        title = s.noReturnsTitle,
                        description = s.noReturnsDesc
                    )
                }
            }
            items(claims, key = { it.id }) { claim ->
                PosSurfaceCard(shape = MaterialTheme.shapes.medium) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("${s.returnTypeLabel(claim.claimType)} • ${claim.productName}", fontWeight = FontWeight.SemiBold)
                            Text(s.claimStatusLabel(claim.status), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        Text("${claim.customerName} • ${claim.invoiceNumber.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall)
                        Text("${s.returnConditionLabel(claim.condition)} | ${s.qtyLabel}: ${claim.quantity} | ${FormatUtils.formatCurrency(claim.refundAmount, currencySymbol)}", style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily))
                        if (claim.repairNotes.isNotBlank()) Text(claim.repairNotes, style = MaterialTheme.typography.bodySmall)
                        if (claim.status == ClaimStatus.OPEN || claim.status == ClaimStatus.IN_REPAIR) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { onUpdateStatus(claim, ClaimStatus.RESOLVED) }) {
                                    Text(s.markResolved)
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
            title = { Text(s.returnWarrantyRepair) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (products.isEmpty()) {
                        Text(s.addProductsFirst)
                    } else {
                        ExposedDropdownMenuBox(expanded = prodExpanded, onExpandedChange = { prodExpanded = !prodExpanded }) {
                            OutlinedTextField(
                                value = selectedProd?.name ?: "",
                                onValueChange = {},
                                readOnly = true,
                                label = { Text(s.productLabel) },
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
                                FilterChip(selected = claimType == t, onClick = { claimType = t }, label = { Text(s.returnTypeLabel(t)) })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(ReturnClaimType.WARRANTY_CLAIM, ReturnClaimType.REPAIR).forEach { t ->
                                FilterChip(selected = claimType == t, onClick = { claimType = t }, label = { Text(s.returnTypeLabel(t)) })
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ReturnCondition.entries.forEach { c ->
                                FilterChip(selected = condition == c, onClick = { condition = c }, label = { Text(s.returnConditionLabel(c)) })
                            }
                        }
                        OutlinedTextField(value = invoiceNo, onValueChange = { invoiceNo = it }, label = { Text(s.invoiceNo) }, singleLine = true)
                        OutlinedTextField(value = customerName, onValueChange = { customerName = it }, label = { Text(s.customerNameReq.removeSuffix("*")) }, singleLine = true)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = qtyStr, onValueChange = { qtyStr = it }, label = { Text(s.qtyLabel) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            OutlinedTextField(value = refundStr, onValueChange = { refundStr = it }, label = { Text("$currencySymbol") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(s.repairReturnNotes) })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val p = selectedProd ?: return@Button
                        onCreateClaim(
                            p, invoiceNo, customerName.ifBlank { s.walkIn }, claimType, condition,
                            qtyStr.toIntOrNull() ?: 1, refundStr.toDoubleOrNull() ?: 0.0, notes
                        )
                        showCreate = false
                    },
                    enabled = selectedProd != null
                ) { Text(s.submit) }
            },
            dismissButton = { TextButton(onClick = { showCreate = false }) { Text(s.cancel) } }
        )
    }
}
