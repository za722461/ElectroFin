package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.data.repository.InstallmentPlanInput
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.SyncBadge
import com.example.ui.theme.*
import com.example.util.FormatUtils

@Composable
fun InstallmentsScreen(
    contracts: List<InstallmentContractEntity>,
    schedules: List<InstallmentScheduleEntity>,
    payments: List<InstallmentPaymentEntity>,
    products: List<ProductEntity>,
    customers: List<CustomerEntity>,
    preselectedProductId: Long?,
    installmentLaunchKey: Int,
    currencySymbol: String,
    onCreateInstallmentPlan: (InstallmentPlanInput, () -> Unit) -> Unit,
    onCollectPayment: (InstallmentContractEntity, Double, Double, PaymentMethod, String) -> Unit,
    onViewAgreement: (InstallmentContractEntity) -> Unit
) {
    var selectedTab by remember {
        mutableIntStateOf(if (preselectedProductId != null) 1 else 0)
    }

    LaunchedEffect(preselectedProductId, installmentLaunchKey) {
        if (preselectedProductId != null) {
            selectedTab = 1
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Collection Desk (${contracts.size})") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("New Installment Sale") })
        }

        if (selectedTab == 0) {
            InstallmentCollectionDesk(
                contracts = contracts,
                schedules = schedules,
                payments = payments,
                currencySymbol = currencySymbol,
                onCollectPayment = onCollectPayment,
                onViewAgreement = onViewAgreement
            )
        } else {
            NewInstallmentPlanForm(
                products = products.filter { it.stockQty > 0 },
                customers = customers,
                preselectedProductId = preselectedProductId,
                currencySymbol = currencySymbol,
                onSubmit = { input ->
                    onCreateInstallmentPlan(input) { selectedTab = 0 }
                }
            )
        }
    }
}

@Composable
private fun InstallmentCollectionDesk(
    contracts: List<InstallmentContractEntity>,
    schedules: List<InstallmentScheduleEntity>,
    payments: List<InstallmentPaymentEntity>,
    currencySymbol: String,
    onCollectPayment: (InstallmentContractEntity, Double, Double, PaymentMethod, String) -> Unit,
    onViewAgreement: (InstallmentContractEntity) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var filterOverdueOnly by remember { mutableStateOf(false) }
    var collectingContract by remember { mutableStateOf<InstallmentContractEntity?>(null) }
    var expandedContractId by remember { mutableStateOf<Long?>(null) }

    val startToday = remember { FormatUtils.startOfTodayMillis() }
    val overdueScheduleMap = remember(schedules, startToday) {
        schedules.filter { it.status != ScheduleStatus.PAID && it.dueDate < startToday }.groupBy { it.contractId }
    }

    val filtered = remember(contracts, search, filterOverdueOnly, overdueScheduleMap) {
        contracts.filter { c ->
            val matchesSearch = search.isBlank() || c.customerName.contains(search, true) ||
                c.customerPhone.contains(search, true) || c.invoiceNumber.contains(search, true) ||
                c.customerCnic.contains(search, true)
            val overdueOk = !filterOverdueOnly || overdueScheduleMap[c.id].orEmpty().isNotEmpty()
            matchesSearch && overdueOk
        }
    }

    val totalOverdueContracts = contracts.count { overdueScheduleMap[it.id].orEmpty().isNotEmpty() }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Search customer name, phone, CNIC, contract #") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (totalOverdueContracts > 0) {
            item {
                ElevatedCard(
                    colors = CardDefaults.elevatedCardColors(containerColor = LossRedContainer),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = LossRed)
                            Text(
                                "$totalOverdueContracts account(s) have overdue installments!",
                                color = LossRed,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        FilterChip(
                            selected = filterOverdueOnly,
                            onClick = { filterOverdueOnly = !filterOverdueOnly },
                            label = { Text(if (filterOverdueOnly) "All" else "Overdue") }
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateBanner(
                    icon = Icons.Filled.CalendarMonth,
                    title = "No Installment Contracts",
                    description = "Switch to New Installment Sale tab or POS Checkout -> Installment Sale to finance an electronics product."
                )
            }
        }

        items(filtered, key = { it.id }) { contract ->
            val contractSchedules = schedules.filter { it.contractId == contract.id }
            val paidCount = contractSchedules.count { it.status == ScheduleStatus.PAID }
            val overdueCount = contractSchedules.count { it.status != ScheduleStatus.PAID && it.dueDate < startToday }
            val unpaidCount = contractSchedules.count { it.status != ScheduleStatus.PAID }
            val isExpanded = expandedContractId == contract.id

            ElevatedCard(shape = MaterialTheme.shapes.medium) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(contract.customerName, style = MaterialTheme.typography.titleMedium)
                            Text("${contract.invoiceNumber} • ${contract.customerPhone}", style = MaterialTheme.typography.bodySmall)
                        }
                        SyncBadge(contract.syncStatus)
                    }
                    Text("${contract.productBrand} ${contract.productName} (${contract.productSerialOrImei.ifBlank { contract.productModel }})", style = MaterialTheme.typography.bodyMedium)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            "Remaining: ${FormatUtils.formatCurrency(contract.currentOutstanding, currencySymbol)}",
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                            color = if (contract.currentOutstanding > 0) MaterialTheme.colorScheme.primary else ProfitGreen
                        )
                        Text(
                            "Paid: $paidCount | Unpaid: $unpaidCount" + if (overdueCount > 0) " | Overdue: $overdueCount" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (overdueCount > 0) LossRed else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (contract.currentOutstanding > 0.01) {
                            Button(
                                onClick = { collectingContract = contract },
                                modifier = Modifier.weight(1f).testTag("collect_emi_${contract.id}")
                            ) {
                                Text("Receive Payment")
                            }
                        }
                        FilledTonalButton(
                            onClick = { onViewAgreement(contract) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("PDF Agreement")
                        }
                        OutlinedButton(
                            onClick = { expandedContractId = if (isExpanded) null else contract.id }
                        ) {
                            Text(if (isExpanded) "Hide" else "Schedule")
                        }
                    }

                    if (isExpanded) {
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        contractSchedules.forEach { s ->
                            val isOverdue = s.status != ScheduleStatus.PAID && s.dueDate < startToday
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "#${s.installmentNumber} • ${FormatUtils.formatDate(s.dueDate)}",
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    "${FormatUtils.formatCurrency(s.paidAmount, currencySymbol)} / ${FormatUtils.formatCurrency(s.dueAmount, currencySymbol)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily)
                                )
                                Text(
                                    text = if (isOverdue) "OVERDUE" else s.status.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when {
                                        s.status == ScheduleStatus.PAID -> ProfitGreen
                                        isOverdue -> LossRed
                                        else -> WarningAmber
                                    }
                                )
                            }
                        }
                        val contractPayments = payments.filter { it.contractId == contract.id }
                        if (contractPayments.isNotEmpty()) {
                            Spacer(Modifier.height(4.dp))
                            Text("Payment History", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                            contractPayments.forEach { pay ->
                                Text(
                                    "${pay.receiptNumber} • ${FormatUtils.formatDate(pay.paymentDate)}: ${FormatUtils.formatCurrency(pay.amountPaid, currencySymbol)} (${pay.paymentMethod.label})",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    collectingContract?.let { contract ->
        var amountStr by remember(contract) {
            mutableStateOf(minOf(contract.installmentAmount, contract.currentOutstanding).toLong().toString())
        }
        var lateFeeStr by remember { mutableStateOf("0") }
        var method by remember { mutableStateOf(PaymentMethod.CASH) }
        var notes by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { collectingContract = null },
            title = { Text("Collect Installment (${contract.customerName})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Remaining Balance: ${FormatUtils.formatCurrency(contract.currentOutstanding, currencySymbol)}", fontWeight = FontWeight.Bold)
                    Text("Standard EMI: ${FormatUtils.formatCurrency(contract.installmentAmount, currencySymbol)}", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = amountStr,
                        onValueChange = { amountStr = it },
                        label = { Text("Amount Paid (Partial, Full, or Advance)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = lateFeeStr,
                        onValueChange = { lateFeeStr = it },
                        label = { Text("Late Payment Charges ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(PaymentMethod.CASH, PaymentMethod.BANK_TRANSFER, PaymentMethod.MOBILE_WALLET).forEach { m ->
                            FilterChip(selected = method == m, onClick = { method = m }, label = { Text(m.label.split(" ").first()) })
                        }
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes / Receipt Memo") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amountStr.toDoubleOrNull() ?: 0.0
                    val late = lateFeeStr.toDoubleOrNull() ?: 0.0
                    onCollectPayment(contract, amt, late, method, notes)
                    collectingContract = null
                }) { Text("Confirm & Receipt") }
            },
            dismissButton = { TextButton(onClick = { collectingContract = null }) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewInstallmentPlanForm(
    products: List<ProductEntity>,
    customers: List<CustomerEntity>,
    preselectedProductId: Long?,
    currencySymbol: String,
    onSubmit: (InstallmentPlanInput) -> Unit
) {
    var selectedProduct by remember(products, preselectedProductId) {
        mutableStateOf(products.firstOrNull { it.id == preselectedProductId } ?: products.firstOrNull())
    }
    var selectedCustomer by remember { mutableStateOf<CustomerEntity?>(null) }

    // Compulsory Customer's Own Core Data
    var custName by remember { mutableStateOf("") }
    var fatherName by remember { mutableStateOf("") }
    var cnic by remember { mutableStateOf("") }
    var mobile by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }

    // Optional Customer Secondary Info & Photos
    var whatsapp by remember { mutableStateOf("") }
    var city by remember { mutableStateOf("") }
    var photoUri by remember { mutableStateOf("") }
    var cnicFrontUri by remember { mutableStateOf("") }
    var cnicBackUri by remember { mutableStateOf("") }

    // Optional Guarantor Details
    var guarantorName by remember { mutableStateOf("") }
    var guarantorCnic by remember { mutableStateOf("") }
    var guarantorPhone by remember { mutableStateOf("") }
    var guarantorAddress by remember { mutableStateOf("") }

    // Optional & Customizable Plan Terms
    var instPriceStr by remember(selectedProduct) {
        mutableStateOf(selectedProduct?.installmentPrice?.toLong()?.toString() ?: "")
    }
    var discountStr by remember { mutableStateOf("0") }
    var downPayStr by remember { mutableStateOf("0") }
    var advanceStr by remember { mutableStateOf("0") }
    var countStr by remember { mutableStateOf("6") }
    var customEmiStr by remember { mutableStateOf("") }
    var lateFeeStr by remember { mutableStateOf("0") }
    var frequency by remember { mutableStateOf(InstallmentFrequency.MONTHLY) }
    var useCustomDays by remember { mutableStateOf(false) }
    var customDaysStr by remember { mutableStateOf("15") }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }

    var startDateMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    var firstDueDateMillis by remember {
        mutableStateOf(FormatUtils.addPeriodMillis(System.currentTimeMillis(), 1, false))
    }
    var showStartDatePicker by remember { mutableStateOf(false) }
    var showDueDatePicker by remember { mutableStateOf(false) }

    var prodExpanded by remember { mutableStateOf(false) }
    var custExpanded by remember { mutableStateOf(false) }

    val custPhotoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) photoUri = uri.toString()
    }
    val cnicFrontPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) cnicFrontUri = uri.toString()
    }
    val cnicBackPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) cnicBackUri = uri.toString()
    }

    // Category-Specific Unit & Document Fields (Mobile IMEI vs Bike Documents vs Serial)
    var mobileImei1 by remember(selectedProduct) {
        mutableStateOf(
            if (selectedProduct?.category == ProductCategory.MOBILE_PHONES) selectedProduct?.serialOrImei ?: "" else ""
        )
    }
    var mobileImei2 by remember(selectedProduct) { mutableStateOf("") }
    var mobileBoxPhotoUri by remember(selectedProduct) { mutableStateOf("") }

    var bikeEngineNo by remember(selectedProduct) {
        mutableStateOf(
            if (selectedProduct?.category == ProductCategory.MOTORCYCLES) selectedProduct?.serialOrImei ?: "" else ""
        )
    }
    var bikeChassisNo by remember(selectedProduct) { mutableStateOf("") }
    var bikeRegNo by remember(selectedProduct) { mutableStateOf("") }
    var bikeDocChecklist by remember(selectedProduct) { mutableStateOf(setOf("Original Invoice / File")) }
    var bikeDocPhotoUri by remember(selectedProduct) { mutableStateOf("") }

    var otherSerialNo by remember(selectedProduct) {
        mutableStateOf(
            if (selectedProduct?.category != ProductCategory.MOBILE_PHONES &&
                selectedProduct?.category != ProductCategory.MOTORCYCLES
            ) selectedProduct?.serialOrImei ?: "" else ""
        )
    }

    val bikeDocPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) bikeDocPhotoUri = uri.toString()
    }
    val mobileBoxPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) mobileBoxPhotoUri = uri.toString()
    }

    val instPrice = instPriceStr.toDoubleOrNull() ?: (selectedProduct?.installmentPrice ?: 0.0)
    val discount = (discountStr.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val downPay = (downPayStr.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val advance = (advanceStr.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val count = (countStr.toIntOrNull() ?: 1).coerceAtLeast(1)
    val customDays = if (useCustomDays) (customDaysStr.toIntOrNull() ?: 15).coerceAtLeast(1) else null
    val remaining = ((instPrice - discount) - (downPay + advance)).coerceAtLeast(0.0)
    val customEmi = customEmiStr.toDoubleOrNull()?.takeIf { it > 0.0 }
    val perInstallment = customEmi ?: (remaining / count)

    val missingCustomerFields = remember(custName, fatherName, cnic, mobile, address) {
        buildList {
            if (custName.isBlank()) add("Name")
            if (fatherName.isBlank()) add("Father Name")
            if (cnic.isBlank()) add("CNIC")
            if (mobile.isBlank()) add("Mobile")
            if (address.isBlank()) add("Address")
        }
    }
    val isCustomerDataComplete = missingCustomerFields.isEmpty()
    val isMobileImeiValid = selectedProduct?.category != ProductCategory.MOBILE_PHONES || mobileImei1.isNotBlank()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (products.isEmpty()) {
            EmptyStateBanner(
                icon = Icons.Filled.Devices,
                title = "No In-Stock Products",
                description = "Add inventory products before creating an installment contract."
            )
            return
        }

        Text("1. Product Details", style = MaterialTheme.typography.titleMedium)
        ExposedDropdownMenuBox(expanded = prodExpanded, onExpandedChange = { prodExpanded = !prodExpanded }) {
            OutlinedTextField(
                value = selectedProduct?.let { "${it.brand} ${it.name} (${FormatUtils.formatCurrency(it.installmentPrice, currencySymbol)})" } ?: "",
                onValueChange = {},
                readOnly = true,
                label = { Text("Select Product*") },
                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
            )
            ExposedDropdownMenu(expanded = prodExpanded, onDismissRequest = { prodExpanded = false }) {
                products.forEach { p ->
                    DropdownMenuItem(text = { Text("${p.brand} ${p.name} • Stock: ${p.stockQty}") }, onClick = {
                        selectedProduct = p
                        instPriceStr = p.installmentPrice.toLong().toString()
                        prodExpanded = false
                    })
                }
            }
        }
        selectedProduct?.let { p ->
            Text(
                "Category: ${p.category.displayName} | Model: ${p.modelNumber} | Cash: ${FormatUtils.formatCurrency(p.retailPrice, currencySymbol)}",
                style = MaterialTheme.typography.bodySmall
            )
            when (p.category) {
                ProductCategory.MOBILE_PHONES -> {
                    ElevatedCard(shape = MaterialTheme.shapes.medium) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Mobile IMEI Verification (Required for Mobile)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            OutlinedTextField(
                                value = mobileImei1,
                                onValueChange = { mobileImei1 = it },
                                label = { Text("Mobile IMEI 1*") },
                                isError = mobileImei1.isBlank(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("inst_mobile_imei1")
                            )
                            OutlinedTextField(
                                value = mobileImei2,
                                onValueChange = { mobileImei2 = it },
                                label = { Text("Mobile IMEI 2 (Optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedButton(
                                onClick = { mobileBoxPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (mobileBoxPhotoUri.isBlank()) "Mobile Box / Warranty Photo (Optional)" else "Box / Warranty Photo ✓")
                            }
                        }
                    }
                }
                ProductCategory.MOTORCYCLES -> {
                    ElevatedCard(shape = MaterialTheme.shapes.medium) {
                        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                "Motorcycle / Bike Particulars & Documents",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = bikeEngineNo,
                                    onValueChange = { bikeEngineNo = it },
                                    label = { Text("Engine #") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("inst_bike_engine")
                                )
                                OutlinedTextField(
                                    value = bikeChassisNo,
                                    onValueChange = { bikeChassisNo = it },
                                    label = { Text("Chassis #") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f).testTag("inst_bike_chassis")
                                )
                            }
                            OutlinedTextField(
                                value = bikeRegNo,
                                onValueChange = { bikeRegNo = it },
                                label = { Text("Registration / Plate # (Optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text("Bike Documents (Check / Attach):", style = MaterialTheme.typography.labelMedium)
                            listOf(
                                "Original Invoice / File",
                                "Smart Card / Reg Book",
                                "Excise / Biometric Slip",
                                "Sale / Transfer Letter"
                            ).forEach { doc ->
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(
                                        checked = doc in bikeDocChecklist,
                                        onCheckedChange = { checked ->
                                            bikeDocChecklist = if (checked) bikeDocChecklist + doc else bikeDocChecklist - doc
                                        }
                                    )
                                    Text(doc, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                            OutlinedButton(
                                onClick = { bikeDocPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(if (bikeDocPhotoUri.isBlank()) "Attach Bike Document / File Photo (Optional)" else "Bike Document Photo ✓")
                            }
                        }
                    }
                }
                else -> {
                    OutlinedTextField(
                        value = otherSerialNo,
                        onValueChange = { otherSerialNo = it },
                        label = { Text("Unit Serial / Model # (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        HorizontalDivider()
        Text("2. Customer's Own Data (Compulsory)", style = MaterialTheme.typography.titleMedium)
        Text(
            "All 5 core personal fields marked * are required. Everything else below is optional & customizable.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (customers.isNotEmpty()) {
            ExposedDropdownMenuBox(expanded = custExpanded, onExpandedChange = { custExpanded = !custExpanded }) {
                OutlinedTextField(
                    value = selectedCustomer?.name ?: "New Customer (Fill below)",
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Quick Fill Existing Customer (Optional)") },
                    modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                )
                ExposedDropdownMenu(expanded = custExpanded, onDismissRequest = { custExpanded = false }) {
                    DropdownMenuItem(text = { Text("New Customer") }, onClick = {
                        selectedCustomer = null
                        custExpanded = false
                    })
                    customers.forEach { c ->
                        DropdownMenuItem(text = { Text("${c.name} (${c.mobile})") }, onClick = {
                            selectedCustomer = c
                            custName = c.name
                            fatherName = c.fatherName
                            cnic = c.cnic
                            mobile = c.mobile
                            whatsapp = c.whatsapp
                            address = c.address
                            city = c.city
                            guarantorName = c.guarantorName
                            guarantorCnic = c.guarantorCnic
                            guarantorPhone = c.guarantorPhone
                            guarantorAddress = c.guarantorAddress
                            custExpanded = false
                        })
                    }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = custName,
                onValueChange = { custName = it },
                label = { Text("Customer Name*") },
                isError = custName.isBlank(),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("inst_cust_name")
            )
            OutlinedTextField(
                value = fatherName,
                onValueChange = { fatherName = it },
                label = { Text("Father Name*") },
                isError = fatherName.isBlank(),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("inst_cust_father")
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = cnic,
                onValueChange = { cnic = it },
                label = { Text("CNIC Number*") },
                isError = cnic.isBlank(),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("inst_cust_cnic")
            )
            OutlinedTextField(
                value = mobile,
                onValueChange = { mobile = it },
                label = { Text("Mobile Number*") },
                isError = mobile.isBlank(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("inst_cust_mobile")
            )
        }
        OutlinedTextField(
            value = address,
            onValueChange = { address = it },
            label = { Text("Complete Address*") },
            isError = address.isBlank(),
            modifier = Modifier.fillMaxWidth().testTag("inst_cust_address")
        )
        if (!isCustomerDataComplete) {
            Text(
                "Compulsory Customer fields needed: ${missingCustomerFields.joinToString(", ")}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = whatsapp,
                onValueChange = { whatsapp = it },
                label = { Text("WhatsApp # (Optional)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = city,
                onValueChange = { city = it },
                label = { Text("City (Optional)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Text("3. KYC Photos & Documents (Optional)", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(
                onClick = { custPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.weight(1f)
            ) { Text(if (photoUri.isBlank()) "Photo (Opt)" else "Photo ✓") }
            OutlinedButton(
                onClick = { cnicFrontPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.weight(1f)
            ) { Text(if (cnicFrontUri.isBlank()) "CNIC Front" else "Front ✓") }
            OutlinedButton(
                onClick = { cnicBackPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.weight(1f)
            ) { Text(if (cnicBackUri.isBlank()) "CNIC Back" else "Back ✓") }
        }

        HorizontalDivider()
        Text("4. Guarantor Details (Optional)", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = guarantorName,
                onValueChange = { guarantorName = it },
                label = { Text("Guarantor Name (Optional)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = guarantorCnic,
                onValueChange = { guarantorCnic = it },
                label = { Text("Guarantor CNIC (Optional)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = guarantorPhone,
                onValueChange = { guarantorPhone = it },
                label = { Text("Guarantor Phone (Optional)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = guarantorAddress,
                onValueChange = { guarantorAddress = it },
                label = { Text("Guarantor Address (Opt)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        HorizontalDivider()
        Text("5. Custom Installment Plan (Optional & Customizable)", style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = instPriceStr,
                onValueChange = { instPriceStr = it },
                label = { Text("Custom Total Price") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = discountStr,
                onValueChange = { discountStr = it },
                label = { Text("Discount (Optional)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = downPayStr,
                onValueChange = { downPayStr = it },
                label = { Text("Down Payment (Opt)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = advanceStr,
                onValueChange = { advanceStr = it },
                label = { Text("Advance Pay (Opt)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        // Quick Down Payment % Presets (Optional)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(0, 10, 20, 30).forEach { pct ->
                val targetAmt = ((instPrice * pct) / 100.0).toLong().toString()
                FilterChip(
                    selected = downPayStr == targetAmt,
                    onClick = { downPayStr = targetAmt },
                    label = { Text(if (pct == 0) "No Down Pay" else "$pct%") }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = countStr,
                onValueChange = { countStr = it },
                label = { Text("# Installments (Custom)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = customEmiStr,
                onValueChange = { customEmiStr = it },
                label = { Text("Custom EMI (Optional)") },
                placeholder = { Text("Auto") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        // Quick Installment Count Presets
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(3, 6, 9, 12, 18, 24).forEach { n ->
                FilterChip(
                    selected = countStr == n.toString(),
                    onClick = { countStr = n.toString() },
                    label = { Text("${n}x") }
                )
            }
        }

        // Schedule Cycle & Custom Interval Days
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
                selected = !useCustomDays && frequency == InstallmentFrequency.MONTHLY,
                onClick = {
                    useCustomDays = false
                    frequency = InstallmentFrequency.MONTHLY
                    firstDueDateMillis = FormatUtils.addPeriodMillis(startDateMillis, 1, false)
                },
                label = { Text("Monthly") }
            )
            FilterChip(
                selected = !useCustomDays && frequency == InstallmentFrequency.WEEKLY,
                onClick = {
                    useCustomDays = false
                    frequency = InstallmentFrequency.WEEKLY
                    firstDueDateMillis = FormatUtils.addPeriodMillis(startDateMillis, 1, true)
                },
                label = { Text("Weekly") }
            )
            FilterChip(
                selected = useCustomDays,
                onClick = {
                    useCustomDays = true
                    val d = customDaysStr.toIntOrNull()?.coerceAtLeast(1) ?: 15
                    firstDueDateMillis = FormatUtils.addDaysMillis(startDateMillis, d)
                },
                label = { Text("Custom Days") }
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (useCustomDays) {
                OutlinedTextField(
                    value = customDaysStr,
                    onValueChange = { customDaysStr = it },
                    label = { Text("Interval Days*") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = lateFeeStr,
                onValueChange = { lateFeeStr = it },
                label = { Text("Late Charge/Day (Opt)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        // Custom Start Date & First Due Date Pickers
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { showStartDatePicker = true },
                modifier = Modifier.weight(1f)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Start Date (Custom)", style = MaterialTheme.typography.labelSmall)
                    Text(FormatUtils.formatDate(startDateMillis), fontWeight = FontWeight.SemiBold)
                }
            }
            OutlinedButton(
                onClick = { showDueDatePicker = true },
                modifier = Modifier.weight(1f)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("1st Due Date (Custom)", style = MaterialTheme.typography.labelSmall)
                    Text(FormatUtils.formatDate(firstDueDateMillis), fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(PaymentMethod.CASH, PaymentMethod.BANK_TRANSFER, PaymentMethod.MOBILE_WALLET).forEach { m ->
                FilterChip(
                    selected = method == m,
                    onClick = { method = m },
                    label = { Text("Pay: ${m.label.split(" ").first()}") }
                )
            }
        }

        // Live Calculation Summary Box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                .padding(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Custom Installment Plan Preview", fontWeight = FontWeight.Bold)
                Text(
                    "Remaining Financed: ${FormatUtils.formatCurrency(remaining, currencySymbol)}",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily)
                )
                val cycleLabel = if (useCustomDays) "Every ${customDays ?: 15} Days" else frequency.label
                Text(
                    "$count ($cycleLabel) × ${FormatUtils.formatCurrency(perInstallment, currencySymbol)}" +
                        if (customEmi != null) " (Custom EMI)" else "",
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    "First Due: ${FormatUtils.formatDate(firstDueDateMillis)}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Button(
            onClick = {
                val prod = selectedProduct ?: return@Button
                val serialOverride = when (prod.category) {
                    ProductCategory.MOBILE_PHONES -> buildList {
                        if (mobileImei1.isNotBlank()) add("IMEI1: ${mobileImei1.trim()}")
                        if (mobileImei2.isNotBlank()) add("IMEI2: ${mobileImei2.trim()}")
                    }.joinToString(" | ")
                    ProductCategory.MOTORCYCLES -> buildList {
                        if (bikeEngineNo.isNotBlank()) add("Eng: ${bikeEngineNo.trim()}")
                        if (bikeChassisNo.isNotBlank()) add("Chs: ${bikeChassisNo.trim()}")
                        if (bikeRegNo.isNotBlank()) add("Reg: ${bikeRegNo.trim()}")
                        if (bikeDocChecklist.isNotEmpty()) add("Docs: ${bikeDocChecklist.joinToString(", ")}")
                    }.joinToString(" | ")
                    else -> otherSerialNo.trim()
                }
                onSubmit(
                    InstallmentPlanInput(
                        customerId = selectedCustomer?.id,
                        customerName = custName.trim(),
                        fatherName = fatherName.trim(),
                        cnic = cnic.trim(),
                        mobile = mobile.trim(),
                        whatsapp = whatsapp.trim(),
                        address = address.trim(),
                        city = city.trim(),
                        customerPhotoUri = photoUri,
                        cnicFrontUri = cnicFrontUri,
                        cnicBackUri = cnicBackUri,
                        guarantorName = guarantorName.trim(),
                        guarantorCnic = guarantorCnic.trim(),
                        guarantorPhone = guarantorPhone.trim(),
                        guarantorAddress = guarantorAddress.trim(),
                        product = prod,
                        installmentSalePrice = instPrice,
                        specialDiscount = discount,
                        downPayment = downPay,
                        advancePayment = advance,
                        numberOfInstallments = count,
                        frequency = frequency,
                        customIntervalDays = customDays,
                        customInstallmentAmount = customEmi,
                        productSerialOrImeiOverride = serialOverride,
                        startDateMillis = startDateMillis,
                        firstDueDateMillis = firstDueDateMillis,
                        lateFeePerDay = lateFeeStr.toDoubleOrNull() ?: 0.0,
                        paymentMethod = method
                    )
                )
            },
            enabled = selectedProduct != null && isCustomerDataComplete && isMobileImeiValid,
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("confirm_installment_plan_btn")
        ) {
            Text(
                when {
                    !isCustomerDataComplete -> "Fill Compulsory Customer Data*"
                    !isMobileImeiValid -> "Enter Mobile IMEI Number*"
                    else -> "Confirm Sale & Generate PDF Agreement"
                }
            )
        }
    }

    if (showStartDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = startDateMillis)
        DatePickerDialog(
            onDismissRequest = { showStartDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { picked ->
                        startDateMillis = picked
                    }
                    showStartDatePicker = false
                }) { Text("Set Date") }
            },
            dismissButton = {
                TextButton(onClick = { showStartDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (showDueDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = firstDueDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDueDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { picked ->
                        firstDueDateMillis = picked
                    }
                    showDueDatePicker = false
                }) { Text("Set Date") }
            },
            dismissButton = {
                TextButton(onClick = { showDueDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}
