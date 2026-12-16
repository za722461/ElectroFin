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
import com.example.data.preferences.AppLanguage
import com.example.data.repository.InstallmentPlanInput
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.PosSurfaceCard
import com.example.ui.components.SyncBadge
import com.example.ui.i18n.LocalAppStrings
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
    val s = LocalAppStrings.current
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
            Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("${s.navInstallments} (${contracts.size})") })
            Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text(s.newInstallmentSale) })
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
    val str = LocalAppStrings.current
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
                placeholder = { Text(str.searchInstallmentPlaceholder) },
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
                                "${str.overdueInstallments}: $totalOverdueContracts",
                                color = LossRed,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        FilterChip(
                            selected = filterOverdueOnly,
                            onClick = { filterOverdueOnly = !filterOverdueOnly },
                            label = { Text(if (filterOverdueOnly) str.all else str.overdueOnly) }
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateBanner(
                    icon = Icons.Filled.CalendarMonth,
                    title = str.noContractsTitle,
                    description = str.noContractsDesc
                )
            }
        }

        items(filtered, key = { it.id }) { contract ->
            val contractSchedules = schedules.filter { it.contractId == contract.id }
            val paidCount = contractSchedules.count { it.status == ScheduleStatus.PAID }
            val overdueCount = contractSchedules.count { it.status != ScheduleStatus.PAID && it.dueDate < startToday }
            val unpaidCount = contractSchedules.count { it.status != ScheduleStatus.PAID }
            val isExpanded = expandedContractId == contract.id

            PosSurfaceCard(shape = MaterialTheme.shapes.medium) {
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
                            "${str.remainingBalance}: ${FormatUtils.formatCurrency(contract.currentOutstanding, currencySymbol)}",
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                            color = if (contract.currentOutstanding > 0) MaterialTheme.colorScheme.primary else ProfitGreen
                        )
                        Text(
                            "$paidCount / ${paidCount + unpaidCount}" + if (overdueCount > 0) " • $overdueCount ${str.overdueOnly}" else "",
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
                                Text(str.receivePayment)
                            }
                        }
                        FilledTonalButton(
                            onClick = { onViewAgreement(contract) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(str.pdfAgreement)
                        }
                        OutlinedButton(
                            onClick = { expandedContractId = if (isExpanded) null else contract.id }
                        ) {
                            Text(if (isExpanded) str.hide else str.schedule)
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
                                    text = if (isOverdue) str.overdueUpper else str.scheduleStatusLabel(s.status),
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
                            Text(str.paymentHistory, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                            contractPayments.forEach { pay ->
                                Text(
                                    "${pay.receiptNumber} • ${FormatUtils.formatDate(pay.paymentDate)}: ${FormatUtils.formatCurrency(pay.amountPaid, currencySymbol)} (${str.paymentMethodLabel(pay.paymentMethod)})",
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
            title = { Text("${str.receivePayment} (${contract.customerName})") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${str.remainingBalance}: ${FormatUtils.formatCurrency(contract.currentOutstanding, currencySymbol)}", fontWeight = FontWeight.Bold)
                    Text("EMI: ${FormatUtils.formatCurrency(contract.installmentAmount, currencySymbol)}", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = amountStr,
                        onValueChange = { amountStr = it },
                        label = { Text(str.amountPaid) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = lateFeeStr,
                        onValueChange = { lateFeeStr = it },
                        label = { Text("${str.latePaymentCharges} ($currencySymbol)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(PaymentMethod.CASH, PaymentMethod.BANK_TRANSFER, PaymentMethod.MOBILE_WALLET).forEach { m ->
                            FilterChip(selected = method == m, onClick = { method = m }, label = { Text(str.shortPaymentMethod(m)) })
                        }
                    }
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text(str.notesReceiptMemo) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amountStr.toDoubleOrNull() ?: 0.0
                    val late = lateFeeStr.toDoubleOrNull() ?: 0.0
                    onCollectPayment(contract, amt, late, method, notes)
                    collectingContract = null
                }) { Text(str.confirmAndReceipt) }
            },
            dismissButton = { TextButton(onClick = { collectingContract = null }) { Text(str.cancel) } }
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
    val s = LocalAppStrings.current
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

    // Model-Specific Unit & Document Verification (Adapts dynamically to Product Category & Model)
    val docProfile = remember(selectedProduct) {
        selectedProduct?.let { ModelDocumentRequirements.profileFor(it) }
    }
    var primaryDocId by remember(selectedProduct) {
        mutableStateOf(selectedProduct?.serialOrImei ?: "")
    }
    var secondaryDocId by remember(selectedProduct) { mutableStateOf("") }
    var tertiaryDocId by remember(selectedProduct) { mutableStateOf("") }
    var checkedDocKeys by remember(selectedProduct) {
        mutableStateOf(emptySet<String>())
    }
    var modelDocPhotoUri by remember(selectedProduct) { mutableStateOf("") }

    val modelDocPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) modelDocPhotoUri = uri.toString()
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
    val isPrimaryDocIdValid = docProfile?.let { !it.isPrimaryIdRequired || primaryDocId.isNotBlank() } ?: true
    val compulsoryDocKeys = remember(docProfile) {
        docProfile?.checklist?.filter { it.isCompulsory }?.map { it.key }?.toSet().orEmpty()
    }
    val areCompulsoryDocsChecked = compulsoryDocKeys.all { it in checkedDocKeys }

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
                title = s.noInStockProducts,
                description = s.addInventoryFirst
            )
            return
        }

        Text(s.step1ProductDetails, style = MaterialTheme.typography.titleMedium)
        ExposedDropdownMenuBox(expanded = prodExpanded, onExpandedChange = { prodExpanded = !prodExpanded }) {
            OutlinedTextField(
                value = selectedProduct?.let { "${it.brand} ${it.name} (${FormatUtils.formatCurrency(it.installmentPrice, currencySymbol)})" } ?: "",
                onValueChange = {},
                readOnly = true,
                label = { Text(s.selectProductReq) },
                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
            )
            ExposedDropdownMenu(expanded = prodExpanded, onDismissRequest = { prodExpanded = false }) {
                products.forEach { p ->
                    DropdownMenuItem(text = { Text("${p.brand} ${p.name} • ${s.stockQty}: ${p.stockQty}") }, onClick = {
                        selectedProduct = p
                        instPriceStr = p.installmentPrice.toLong().toString()
                        prodExpanded = false
                    })
                }
            }
        }
        selectedProduct?.let { p ->
            val profile = docProfile ?: ModelDocumentRequirements.profileFor(p)
            val isUrdu = s.language == AppLanguage.URDU
            Text(
                "${s.categoryLabel(p.category)} | ${p.modelNumber.ifBlank { p.name }} | ${s.cashWord}: ${FormatUtils.formatCurrency(p.retailPrice, currencySymbol)}",
                style = MaterialTheme.typography.bodySmall
            )
            OutlinedCard(
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isUrdu) profile.badgeUr else profile.badgeEn,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = p.modelNumber.ifBlank { p.brand }.ifBlank { s.categoryLabel(p.category) },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        text = if (isUrdu) profile.helperUr else profile.helperEn,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = primaryDocId,
                        onValueChange = { primaryDocId = it },
                        label = { Text(if (isUrdu) profile.primaryIdLabelUr else profile.primaryIdLabelEn) },
                        isError = profile.isPrimaryIdRequired && primaryDocId.isBlank(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("inst_primary_doc_id")
                    )
                    if (profile.secondaryIdLabelEn != null) {
                        OutlinedTextField(
                            value = secondaryDocId,
                            onValueChange = { secondaryDocId = it },
                            label = { Text(if (isUrdu) (profile.secondaryIdLabelUr ?: profile.secondaryIdLabelEn) else profile.secondaryIdLabelEn) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("inst_secondary_doc_id")
                        )
                    }
                    if (profile.tertiaryIdLabelEn != null) {
                        OutlinedTextField(
                            value = tertiaryDocId,
                            onValueChange = { tertiaryDocId = it },
                            label = { Text(if (isUrdu) (profile.tertiaryIdLabelUr ?: profile.tertiaryIdLabelEn) else profile.tertiaryIdLabelEn) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("inst_tertiary_doc_id")
                        )
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                    Text(
                        text = s.modelDocsRequiredLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    profile.checklist.forEach { docItem ->
                        val isChecked = docItem.key in checkedDocKeys
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        checkedDocKeys = if (checked) checkedDocKeys + docItem.key else checkedDocKeys - docItem.key
                                    },
                                    modifier = Modifier.testTag("doc_check_${docItem.key}")
                                )
                                Text(
                                    text = if (isUrdu) docItem.titleUr else docItem.titleEn,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            if (docItem.isCompulsory) {
                                Surface(
                                    color = if (isChecked) ProfitGreenContainer else MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = s.compulsoryTag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isChecked) ProfitGreen else MaterialTheme.colorScheme.error,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { modelDocPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("inst_attach_model_doc_photo")
                    ) {
                        Icon(Icons.Filled.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (modelDocPhotoUri.isBlank()) {
                                if (isUrdu) profile.photoLabelUr else profile.photoLabelEn
                            } else {
                                if (isUrdu) profile.photoAttachedUr else profile.photoAttachedEn
                            }
                        )
                    }

                    if (!isPrimaryDocIdValid || !areCompulsoryDocsChecked) {
                        Text(
                            text = s.modelDocsCompulsoryHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        HorizontalDivider()
        Text(s.step2CustomerCompulsory, style = MaterialTheme.typography.titleMedium)
        Text(
            s.customerCompulsoryHelper,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (customers.isNotEmpty()) {
            ExposedDropdownMenuBox(expanded = custExpanded, onExpandedChange = { custExpanded = !custExpanded }) {
                OutlinedTextField(
                    value = selectedCustomer?.name ?: s.newCustomerFillBelow,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text(s.quickFillCustomerOpt) },
                    modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                )
                ExposedDropdownMenu(expanded = custExpanded, onDismissRequest = { custExpanded = false }) {
                    DropdownMenuItem(text = { Text(s.newCustomer) }, onClick = {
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
                label = { Text(s.customerNameReq) },
                isError = custName.isBlank(),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("inst_cust_name")
            )
            OutlinedTextField(
                value = fatherName,
                onValueChange = { fatherName = it },
                label = { Text(s.fatherNameReq) },
                isError = fatherName.isBlank(),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("inst_cust_father")
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = cnic,
                onValueChange = { cnic = it },
                label = { Text(s.cnicReq) },
                isError = cnic.isBlank(),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("inst_cust_cnic")
            )
            OutlinedTextField(
                value = mobile,
                onValueChange = { mobile = it },
                label = { Text(s.mobileReq) },
                isError = mobile.isBlank(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("inst_cust_mobile")
            )
        }
        OutlinedTextField(
            value = address,
            onValueChange = { address = it },
            label = { Text(s.completeAddressReq) },
            isError = address.isBlank(),
            modifier = Modifier.fillMaxWidth().testTag("inst_cust_address")
        )
        if (!isCustomerDataComplete) {
            Text(
                "${s.fillCompulsoryCustomerBtn} (${missingCustomerFields.joinToString(", ")})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = whatsapp,
                onValueChange = { whatsapp = it },
                label = { Text(s.whatsappOpt) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = city,
                onValueChange = { city = it },
                label = { Text(s.cityOpt) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Text(s.step3KycPhotosOpt, style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(
                onClick = { custPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.weight(1f)
            ) { Text(if (photoUri.isBlank()) s.photoOpt else s.photoChecked) }
            OutlinedButton(
                onClick = { cnicFrontPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.weight(1f)
            ) { Text(if (cnicFrontUri.isBlank()) s.cnicFront else s.cnicFrontChecked) }
            OutlinedButton(
                onClick = { cnicBackPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                modifier = Modifier.weight(1f)
            ) { Text(if (cnicBackUri.isBlank()) s.cnicBack else s.cnicBackChecked) }
        }

        HorizontalDivider()
        Text(s.step4GuarantorOpt, style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = guarantorName,
                onValueChange = { guarantorName = it },
                label = { Text(s.guarantorNameOpt) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = guarantorCnic,
                onValueChange = { guarantorCnic = it },
                label = { Text(s.guarantorCnicOpt) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = guarantorPhone,
                onValueChange = { guarantorPhone = it },
                label = { Text(s.guarantorPhoneOpt) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = guarantorAddress,
                onValueChange = { guarantorAddress = it },
                label = { Text(s.guarantorAddressOpt) },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        HorizontalDivider()
        Text(s.step5CustomPlan, style = MaterialTheme.typography.titleMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = instPriceStr,
                onValueChange = { instPriceStr = it },
                label = { Text(s.customTotalPrice) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = discountStr,
                onValueChange = { discountStr = it },
                label = { Text(s.discountOpt) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = downPayStr,
                onValueChange = { downPayStr = it },
                label = { Text(s.downPaymentOpt) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = advanceStr,
                onValueChange = { advanceStr = it },
                label = { Text(s.advancePayOpt) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(0, 10, 20, 30).forEach { pct ->
                val targetAmt = ((instPrice * pct) / 100.0).toLong().toString()
                FilterChip(
                    selected = downPayStr == targetAmt,
                    onClick = { downPayStr = targetAmt },
                    label = { Text(if (pct == 0) s.noDownPay else "$pct%") }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = countStr,
                onValueChange = { countStr = it },
                label = { Text(s.numInstallmentsCustom) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = customEmiStr,
                onValueChange = { customEmiStr = it },
                label = { Text(s.customEmiOpt) },
                placeholder = { Text(s.autoHint) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(3, 6, 9, 12, 18, 24).forEach { n ->
                FilterChip(
                    selected = countStr == n.toString(),
                    onClick = { countStr = n.toString() },
                    label = { Text("${n}x") }
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            FilterChip(
                selected = !useCustomDays && frequency == InstallmentFrequency.MONTHLY,
                onClick = {
                    useCustomDays = false
                    frequency = InstallmentFrequency.MONTHLY
                    firstDueDateMillis = FormatUtils.addPeriodMillis(startDateMillis, 1, false)
                },
                label = { Text(s.frequencyLabel(InstallmentFrequency.MONTHLY)) }
            )
            FilterChip(
                selected = !useCustomDays && frequency == InstallmentFrequency.WEEKLY,
                onClick = {
                    useCustomDays = false
                    frequency = InstallmentFrequency.WEEKLY
                    firstDueDateMillis = FormatUtils.addPeriodMillis(startDateMillis, 1, true)
                },
                label = { Text(s.frequencyLabel(InstallmentFrequency.WEEKLY)) }
            )
            FilterChip(
                selected = useCustomDays,
                onClick = {
                    useCustomDays = true
                    val d = customDaysStr.toIntOrNull()?.coerceAtLeast(1) ?: 15
                    firstDueDateMillis = FormatUtils.addDaysMillis(startDateMillis, d)
                },
                label = { Text(s.customDays) }
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (useCustomDays) {
                OutlinedTextField(
                    value = customDaysStr,
                    onValueChange = { customDaysStr = it },
                    label = { Text(s.intervalDaysReq) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
            OutlinedTextField(
                value = lateFeeStr,
                onValueChange = { lateFeeStr = it },
                label = { Text(s.lateChargePerDayOpt) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { showStartDatePicker = true },
                modifier = Modifier.weight(1f)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(s.startDateCustom, style = MaterialTheme.typography.labelSmall)
                    Text(FormatUtils.formatDate(startDateMillis), fontWeight = FontWeight.SemiBold)
                }
            }
            OutlinedButton(
                onClick = { showDueDatePicker = true },
                modifier = Modifier.weight(1f)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(s.firstDueDateCustom, style = MaterialTheme.typography.labelSmall)
                    Text(FormatUtils.formatDate(firstDueDateMillis), fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(PaymentMethod.CASH, PaymentMethod.BANK_TRANSFER, PaymentMethod.MOBILE_WALLET).forEach { m ->
                FilterChip(
                    selected = method == m,
                    onClick = { method = m },
                    label = { Text(s.shortPaymentMethod(m)) }
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                .padding(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(s.customPlanPreview, fontWeight = FontWeight.Bold)
                Text(
                    "${s.remainingFinanced}: ${FormatUtils.formatCurrency(remaining, currencySymbol)}",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily)
                )
                val cycleLabel = if (useCustomDays) "${customDays ?: 15}d" else s.frequencyLabel(frequency)
                Text(
                    "$count ($cycleLabel) × ${FormatUtils.formatCurrency(perInstallment, currencySymbol)}",
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    "${s.firstDueDateCustom}: ${FormatUtils.formatDate(firstDueDateMillis)}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Button(
            onClick = {
                val prod = selectedProduct ?: return@Button
                val profile = docProfile ?: ModelDocumentRequirements.profileFor(prod)
                val checkedDocNames = profile.checklist
                    .filter { it.key in checkedDocKeys }
                    .map { it.titleEn }
                val serialOverride = buildList {
                    if (primaryDocId.isNotBlank()) add("${profile.primaryIdLabelEn.removeSuffix("*")}: ${primaryDocId.trim()}")
                    if (secondaryDocId.isNotBlank() && profile.secondaryIdLabelEn != null) {
                        add("${profile.secondaryIdLabelEn.removeSuffix("*")}: ${secondaryDocId.trim()}")
                    }
                    if (tertiaryDocId.isNotBlank() && profile.tertiaryIdLabelEn != null) {
                        add("${profile.tertiaryIdLabelEn.removeSuffix("*")}: ${tertiaryDocId.trim()}")
                    }
                    if (checkedDocNames.isNotEmpty()) {
                        add("Docs: ${checkedDocNames.joinToString(", ")}")
                    }
                    if (modelDocPhotoUri.isNotBlank()) {
                        add("Doc Photo Attached")
                    }
                }.joinToString(" | ")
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
            enabled = selectedProduct != null && isCustomerDataComplete && isPrimaryDocIdValid && areCompulsoryDocsChecked,
            modifier = Modifier.fillMaxWidth().height(52.dp).testTag("confirm_installment_plan_btn")
        ) {
            Text(
                when {
                    !isCustomerDataComplete -> s.fillCompulsoryCustomerBtn
                    !isPrimaryDocIdValid || !areCompulsoryDocsChecked -> s.checkModelDocsBtn
                    else -> s.confirmAndGenerateAgreement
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
                }) { Text(s.setDate) }
            },
            dismissButton = {
                TextButton(onClick = { showStartDatePicker = false }) { Text(s.cancel) }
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
                }) { Text(s.setDate) }
            },
            dismissButton = {
                TextButton(onClick = { showDueDatePicker = false }) { Text(s.cancel) }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}
