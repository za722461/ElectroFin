package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.data.repository.CartItem
import com.example.ui.components.EmptyStateBanner
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ProfitGreen
import com.example.util.FormatUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosSaleScreen(
    products: List<ProductEntity>,
    customers: List<CustomerEntity>,
    cart: List<CartItem>,
    currencySymbol: String,
    activeUser: UserAccountEntity?,
    onAddToCart: (ProductEntity) -> Unit,
    onQuickCodeAdd: (String) -> Unit,
    onUpdateQty: (Long, Int) -> Unit,
    onUpdateUnitPrice: (Long, Double) -> Unit,
    onClearCart: () -> Unit,
    onCompleteCashSale: (CustomerEntity?, String, String, String, String, String, Double, Double, PaymentMethod, Map<Long, String>) -> Unit,
    onLaunchInstallmentSale: (ProductEntity) -> Unit,
    onLoadSampleCatalog: () -> Unit
) {
    val s = LocalAppStrings.current
    var searchQuery by remember { mutableStateOf("") }
    var barcodeInput by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<ProductCategory?>(null) }

    // Triggered immediately when tapping any product card or "Sell"
    var pickedProductForSale by remember { mutableStateOf<ProductEntity?>(null) }
    var showCheckoutChoice by remember { mutableStateOf(false) }
    var showCashCheckoutDialog by remember { mutableStateOf(false) }
    var editingPriceItem by remember { mutableStateOf<CartItem?>(null) }

    val canSeeProfit = activeUser?.role?.canViewFinancials != false
    val canDiscount = activeUser?.role?.canApplyDiscounts != false

    val filteredProducts = remember(products, searchQuery, selectedCategory) {
        products.filter { p ->
            val catOk = selectedCategory == null || p.category == selectedCategory
            val q = searchQuery.trim()
            val textOk = q.isEmpty() || p.name.contains(q, true) || p.brand.contains(q, true) ||
                p.modelNumber.contains(q, true) || p.barcode.contains(q, true) || p.serialOrImei.contains(q, true)
            catOk && textOk
        }
    }

    val subtotal = cart.sumOf { it.lineTotal }
    val totalCost = cart.sumOf { it.lineCost }
    val estProfit = subtotal - totalCost

    Column(modifier = Modifier.fillMaxSize()) {
        // Fast Search & Barcode/IMEI Quick Scan Bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(s.searchPosPlaceholder) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("pos_search_input")
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = barcodeInput,
                    onValueChange = { barcodeInput = it },
                    placeholder = { Text(s.barcodeImeiPlaceholder) },
                    leadingIcon = { Icon(Icons.Filled.QrCodeScanner, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("pos_barcode_input")
                )
                FilledTonalButton(
                    onClick = {
                        val clean = barcodeInput.trim()
                        val match = products.firstOrNull {
                            it.barcode.equals(clean, true) || it.serialOrImei.equals(clean, true) || it.modelNumber.equals(clean, true)
                        }
                        if (match != null && match.stockQty > 0) {
                            pickedProductForSale = match
                        } else {
                            onQuickCodeAdd(barcodeInput)
                        }
                        barcodeInput = ""
                    },
                    modifier = Modifier.height(52.dp).testTag("pos_barcode_add_btn")
                ) {
                    Text(s.scan)
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text(s.all) }
                    )
                }
                items(ProductCategory.entries) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                        label = { Text(s.categoryLabel(cat)) }
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)

        // Product List
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (products.isEmpty()) {
                item {
                    EmptyStateBanner(
                        icon = Icons.Filled.Devices,
                        title = s.noProductsYetTitle,
                        description = s.noPosProductsDesc,
                        actionLabel = s.loadStarterCatalog,
                        onAction = onLoadSampleCatalog
                    )
                }
            } else {
                item {
                    Text(
                        "${s.tapProductInstruction} (${filteredProducts.size})",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (cart.isNotEmpty()) {
                item {
                    ElevatedCard(
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                        ),
                        shape = MaterialTheme.shapes.large
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("${cart.sumOf { it.quantity }} • ${FormatUtils.formatCurrency(subtotal, currencySymbol)}", style = MaterialTheme.typography.titleMedium)
                                TextButton(onClick = onClearCart) { Text(s.clearCart) }
                            }
                            cart.forEach { item ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Text(item.product.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            text = buildString {
                                                append(FormatUtils.formatCurrency(item.customUnitPrice, currencySymbol))
                                                if (canSeeProfit) append(" | ${s.profitWord}: ${FormatUtils.formatCurrency(item.lineProfit, currencySymbol)}")
                                            },
                                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                            color = if (item.lineProfit >= 0) ProfitGreen else MaterialTheme.colorScheme.error
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { editingPriceItem = item }) {
                                            Icon(Icons.Filled.Edit, contentDescription = s.editUnitPrice, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { onUpdateQty(item.product.id, item.quantity - 1) }) {
                                            Icon(Icons.Filled.RemoveCircleOutline, contentDescription = "-")
                                        }
                                        Text("${item.quantity}", style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily))
                                        IconButton(onClick = { onUpdateQty(item.product.id, item.quantity + 1) }) {
                                            Icon(Icons.Filled.AddCircleOutline, contentDescription = "+")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            items(filteredProducts, key = { it.id }) { product ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = product.stockQty > 0) { pickedProductForSale = product }
                        .testTag("pos_product_${product.id}"),
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("${product.brand} ${product.name}", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${s.categoryLabel(product.category)} • ${product.modelNumber}" +
                                    if (product.variations.isNotBlank()) " • ${product.variations}" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (product.serialOrImei.isNotBlank()) {
                                Text("IMEI/SN: ${product.serialOrImei}", style = MaterialTheme.typography.labelSmall)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    "${s.cashWord}: ${FormatUtils.formatCurrency(product.retailPrice, currencySymbol)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily, fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    "EMI: ${FormatUtils.formatCurrency(product.installmentPrice, currencySymbol)}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (product.stockQty <= 0) MaterialTheme.colorScheme.errorContainer
                                        else if (product.stockQty <= product.minStockAlert) MaterialTheme.colorScheme.tertiaryContainer
                                        else MaterialTheme.colorScheme.secondaryContainer
                                    )
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = if (product.stockQty <= 0) s.outOfStock else "${product.stockQty}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                            Button(
                                onClick = { pickedProductForSale = product },
                                enabled = product.stockQty > 0,
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("sell_product_btn_${product.id}")
                            ) {
                                Text(s.sell)
                            }
                        }
                    }
                }
            }
        }

        // Sticky Bottom Checkout Bar whenever Cart has items
        if (cart.isNotEmpty()) {
            Surface(
                tonalElevation = 0.dp,
                shadowElevation = 6.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Column {
                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                "${FormatUtils.formatCurrency(subtotal, currencySymbol)} (${cart.sumOf { it.quantity }})",
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily)
                            )
                            if (canSeeProfit) {
                                Text(
                                    "${s.profitWord}: ${FormatUtils.formatCurrency(estProfit, currencySymbol)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = ProfitGreen
                                )
                            }
                        }
                        Button(
                            onClick = { showCheckoutChoice = true },
                            modifier = Modifier.height(48.dp).testTag("checkout_button")
                        ) {
                            Text(s.checkout)
                        }
                    }
                }
            }
        }
    }

    // Immediate Product Selection Prompt: Ask Cash Sale vs Installment Sale + Documents!
    pickedProductForSale?.let { product ->
        val cashProfit = product.retailPrice - product.purchasePrice
        val instProfit = product.installmentPrice - product.purchasePrice
        AlertDialog(
            onDismissRequest = { pickedProductForSale = null },
            title = {
                Column {
                    Text("${s.sell}: ${product.brand} ${product.name}", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${product.modelNumber} • ${s.stockQty}: ${product.stockQty}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ElevatedCard(shape = MaterialTheme.shapes.small) {
                        Column(Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "${s.cashWord}: ${FormatUtils.formatCurrency(product.retailPrice, currencySymbol)}" +
                                    if (canSeeProfit) " (${s.profitWord}: ${FormatUtils.formatCurrency(cashProfit, currencySymbol)})" else "",
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                "${s.installmentWord}: ${FormatUtils.formatCurrency(product.installmentPrice, currencySymbol)}" +
                                    if (canSeeProfit) " (${s.profitWord}: ${FormatUtils.formatCurrency(instProfit, currencySymbol)})" else "",
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.secondary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Text(s.chooseHowToSell, style = MaterialTheme.typography.labelLarge)

                    Button(
                        onClick = {
                            if (cart.none { it.product.id == product.id }) {
                                onAddToCart(product)
                            }
                            pickedProductForSale = null
                            showCashCheckoutDialog = true
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("dialog_cash_sale_btn")
                    ) {
                        Icon(Icons.Filled.Payments, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(s.cashSaleOption)
                    }

                    FilledTonalButton(
                        onClick = {
                            pickedProductForSale = null
                            onLaunchInstallmentSale(product)
                        },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("dialog_installment_sale_btn")
                    ) {
                        Icon(Icons.Filled.Badge, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(s.installmentSaleOption)
                    }

                    OutlinedButton(
                        onClick = {
                            onAddToCart(product)
                            pickedProductForSale = null
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("dialog_add_to_cart_btn")
                    ) {
                        Icon(Icons.Filled.AddShoppingCart, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(s.addToMultiItemCart)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { pickedProductForSale = null }) { Text(s.cancel) }
            }
        )
    }

    // Checkout Mode Choice for Multi-Item Cart: A. CASH SALE vs B. INSTALLMENT SALE
    if (showCheckoutChoice) {
        AlertDialog(
            onDismissRequest = { showCheckoutChoice = false },
            title = { Text(s.selectSaleType) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${s.grandTotal}: ${FormatUtils.formatCurrency(subtotal, currencySymbol)}", fontWeight = FontWeight.Bold)
                    Button(
                        onClick = {
                            showCheckoutChoice = false
                            showCashCheckoutDialog = true
                        },
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("checkout_cash_sale_btn")
                    ) {
                        Icon(Icons.Filled.Payments, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(s.cashSaleUpper)
                    }
                    FilledTonalButton(
                        onClick = {
                            showCheckoutChoice = false
                            val firstItem = cart.firstOrNull()?.product
                            if (firstItem != null) {
                                onLaunchInstallmentSale(firstItem)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(52.dp).testTag("checkout_installment_sale_btn")
                    ) {
                        Icon(Icons.Filled.CalendarMonth, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(s.installmentSaleUpper)
                    }
                    if (cart.size > 1) {
                        Text(
                            "${s.multiItemInstNote} (${cart.first().product.name})",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showCheckoutChoice = false }) { Text(s.cancel) }
            }
        )
    }

    if (showCashCheckoutDialog) {
        var selectedCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
        var customerName by remember { mutableStateOf("") }
        var customerPhone by remember { mutableStateOf("") }
        var customerFatherName by remember { mutableStateOf("") }
        var customerCnic by remember { mutableStateOf("") }
        var customerAddress by remember { mutableStateOf("") }
        var discountStr by remember { mutableStateOf("0") }
        var paymentMethod by remember { mutableStateOf(PaymentMethod.CASH) }
        val discount = if (canDiscount) (discountStr.toDoubleOrNull() ?: 0.0).coerceIn(0.0, subtotal) else 0.0
        val grandTotal = (subtotal - discount).coerceAtLeast(0.0)
        var paidStr by remember(grandTotal) { mutableStateOf(grandTotal.toLong().toString()) }

        val mobileItems = remember(cart) { cart.filter { it.product.category == ProductCategory.MOBILE_PHONES } }
        val bikeItems = remember(cart) { cart.filter { it.product.category == ProductCategory.MOTORCYCLES } }
        val applianceItems = remember(cart) {
            cart.filter {
                it.product.category in setOf(
                    ProductCategory.SOLAR_SYSTEMS,
                    ProductCategory.AIR_CONDITIONERS,
                    ProductCategory.REFRIGERATORS,
                    ProductCategory.DEEP_FREEZERS,
                    ProductCategory.COMPUTERS_LAPTOPS,
                    ProductCategory.LED_TVS
                )
            }
        }

        val mobileImeis = remember(cart) {
            mutableStateMapOf<Long, String>().apply {
                mobileItems.forEach { put(it.product.id, it.product.serialOrImei) }
            }
        }
        val bikeEngines = remember(cart) {
            mutableStateMapOf<Long, String>().apply {
                bikeItems.forEach { put(it.product.id, it.product.serialOrImei) }
            }
        }
        val bikeChassis = remember(cart) { mutableStateMapOf<Long, String>() }
        val bikeRegs = remember(cart) { mutableStateMapOf<Long, String>() }
        val applianceSerials = remember(cart) {
            mutableStateMapOf<Long, String>().apply {
                applianceItems.forEach { put(it.product.id, it.product.serialOrImei) }
            }
        }
        val applianceWarrantyNos = remember(cart) { mutableStateMapOf<Long, String>() }
        var bikeDocChecklist by remember { mutableStateOf(setOf("Original Invoice / File")) }
        var bikeDocPhotoUri by remember { mutableStateOf("") }
        val bikeDocPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) bikeDocPhotoUri = uri.toString()
        }

        val isCashCustomerValid = selectedCustomer != null || (customerName.isNotBlank() && customerPhone.isNotBlank())
        val isMobileImeiValid = mobileItems.all { mobileImeis[it.product.id].orEmpty().isNotBlank() }

        AlertDialog(
            onDismissRequest = { showCashCheckoutDialog = false },
            title = { Text(s.completeCashSale) },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (customers.isNotEmpty()) {
                        var expanded by remember { mutableStateOf(false) }
                        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = !expanded }) {
                            OutlinedTextField(
                                value = selectedCustomer?.name ?: s.newCustomerFillBelow,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text(s.selectExistingCustomerOpt) },
                                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                            )
                            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                DropdownMenuItem(text = { Text(s.newCustomer) }, onClick = {
                                    selectedCustomer = null
                                    expanded = false
                                })
                                customers.forEach { c ->
                                    DropdownMenuItem(text = { Text("${c.name} (${c.mobile})") }, onClick = {
                                        selectedCustomer = c
                                        customerName = c.name
                                        customerPhone = c.mobile
                                        customerFatherName = c.fatherName
                                        customerCnic = c.cnic
                                        customerAddress = c.address
                                        expanded = false
                                    })
                                }
                            }
                        }
                    }
                    Text(
                        s.customerDataCompulsory,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    OutlinedTextField(
                        value = customerName,
                        onValueChange = {
                            selectedCustomer = null
                            customerName = it
                        },
                        label = { Text(s.customerNameReq) },
                        isError = customerName.isBlank(),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("cash_cust_name")
                    )
                    OutlinedTextField(
                        value = customerPhone,
                        onValueChange = {
                            selectedCustomer = null
                            customerPhone = it
                        },
                        label = { Text(s.customerMobileReq) },
                        isError = customerPhone.isBlank(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("cash_cust_phone")
                    )
                    if (!isCashCustomerValid) {
                        Text(
                            s.customerNameMobileCompulsoryErr,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    if (mobileItems.isNotEmpty()) {
                        HorizontalDivider()
                        Text(
                            s.mobileImeiRequiredTitle,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        mobileItems.forEach { item ->
                            val currentImei = mobileImeis[item.product.id].orEmpty()
                            OutlinedTextField(
                                value = currentImei,
                                onValueChange = { mobileImeis[item.product.id] = it },
                                label = { Text("${item.product.name} IMEI#*") },
                                isError = currentImei.isBlank(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("cash_mobile_imei_${item.product.id}")
                            )
                        }
                    }

                    if (bikeItems.isNotEmpty()) {
                        HorizontalDivider()
                        Text(
                            s.bikeDocsTitle,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        bikeItems.forEach { item ->
                            OutlinedTextField(
                                value = bikeEngines[item.product.id].orEmpty(),
                                onValueChange = { bikeEngines[item.product.id] = it },
                                label = { Text("${item.product.name} ${s.engineNumber}") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = bikeChassis[item.product.id].orEmpty(),
                                onValueChange = { bikeChassis[item.product.id] = it },
                                label = { Text(s.chassisNumber) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = bikeRegs[item.product.id].orEmpty(),
                                onValueChange = { bikeRegs[item.product.id] = it },
                                label = { Text(s.regPlateOpt) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Text(s.bikeDocsVerifiedLabel, style = MaterialTheme.typography.labelMedium)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            listOf(
                                "Original Invoice / File",
                                "Smart Card / Reg Book",
                                "Excise Slip / Biometric",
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
                        }
                        OutlinedButton(
                            onClick = { bikeDocPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (bikeDocPhotoUri.isBlank()) s.attachBikeDocOpt else s.bikeDocAttached)
                        }
                    }

                    if (applianceItems.isNotEmpty()) {
                        val isUrdu = s.language == com.example.data.preferences.AppLanguage.URDU
                        HorizontalDivider()
                        Text(
                            s.modelDocsRequiredLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        applianceItems.forEach { item ->
                            val profile = remember(item.product) { ModelDocumentRequirements.profileFor(item.product) }
                            val primaryLabel = if (isUrdu) profile.primaryIdLabelUr else profile.primaryIdLabelEn
                            val secondaryLabel = if (isUrdu) profile.secondaryIdLabelUr else profile.secondaryIdLabelEn
                            Text(
                                "${item.product.name} (${if (isUrdu) profile.badgeUr else profile.badgeEn})",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            OutlinedTextField(
                                value = applianceSerials[item.product.id].orEmpty(),
                                onValueChange = { applianceSerials[item.product.id] = it },
                                label = { Text(primaryLabel.replace("*", "")) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (!secondaryLabel.isNullOrBlank()) {
                                OutlinedTextField(
                                    value = applianceWarrantyNos[item.product.id].orEmpty(),
                                    onValueChange = { applianceWarrantyNos[item.product.id] = it },
                                    label = { Text(secondaryLabel) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    HorizontalDivider()
                    Text(
                        s.extraCustomerPaymentOpt,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = customerFatherName,
                        onValueChange = { customerFatherName = it },
                        label = { Text(s.fatherNameOpt) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = customerCnic,
                        onValueChange = { customerCnic = it },
                        label = { Text(s.cnicOpt) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = customerAddress,
                        onValueChange = { customerAddress = it },
                        label = { Text(s.addressOpt) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (canDiscount) {
                        OutlinedTextField(
                            value = discountStr,
                            onValueChange = { discountStr = it },
                            label = { Text("${s.discount} ($currencySymbol)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(
                        value = paidStr,
                        onValueChange = { paidStr = it },
                        label = { Text("${s.amountPaid} (${FormatUtils.formatCurrency(grandTotal, currencySymbol)})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        PaymentMethod.entries.forEach { method ->
                            FilterChip(
                                selected = paymentMethod == method,
                                onClick = { paymentMethod = method },
                                label = { Text(s.shortPaymentMethod(method)) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val paid = paidStr.toDoubleOrNull() ?: grandTotal
                        val serialOverrides = mutableMapOf<Long, String>()
                        mobileItems.forEach { item ->
                            val imeiVal = mobileImeis[item.product.id]?.trim().orEmpty()
                            if (imeiVal.isNotBlank()) serialOverrides[item.product.id] = "IMEI: $imeiVal"
                        }
                        bikeItems.forEach { item ->
                            val parts = buildList {
                                bikeEngines[item.product.id]?.trim()?.takeIf { it.isNotBlank() }?.let { add("Eng: $it") }
                                bikeChassis[item.product.id]?.trim()?.takeIf { it.isNotBlank() }?.let { add("Chs: $it") }
                                bikeRegs[item.product.id]?.trim()?.takeIf { it.isNotBlank() }?.let { add("Reg: $it") }
                                if (bikeDocChecklist.isNotEmpty()) add("Docs: ${bikeDocChecklist.joinToString(", ")}")
                            }
                            if (parts.isNotEmpty()) serialOverrides[item.product.id] = parts.joinToString(" | ")
                        }
                        applianceItems.forEach { item ->
                            val parts = buildList {
                                applianceSerials[item.product.id]?.trim()?.takeIf { it.isNotBlank() }?.let { add("Serial: $it") }
                                applianceWarrantyNos[item.product.id]?.trim()?.takeIf { it.isNotBlank() }?.let { add("Warranty/Ref: $it") }
                            }
                            if (parts.isNotEmpty()) serialOverrides[item.product.id] = parts.joinToString(" | ")
                        }
                        onCompleteCashSale(
                            selectedCustomer,
                            customerName.trim(),
                            customerPhone.trim(),
                            customerFatherName.trim(),
                            customerCnic.trim(),
                            customerAddress.trim(),
                            discount,
                            paid,
                            paymentMethod,
                            serialOverrides
                        )
                        showCashCheckoutDialog = false
                    },
                    enabled = isCashCustomerValid && isMobileImeiValid,
                    modifier = Modifier.testTag("confirm_cash_sale_btn")
                ) {
                    Text(
                        when {
                            !isCashCustomerValid -> s.enterCustomerNameMobileBtn
                            !isMobileImeiValid -> s.enterMobileImeiBtn
                            else -> s.confirmAndReceipt
                        }
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showCashCheckoutDialog = false }) { Text(s.cancel) }
            }
        )
    }

    editingPriceItem?.let { item ->
        var priceText by remember(item) { mutableStateOf(item.customUnitPrice.toLong().toString()) }
        AlertDialog(
            onDismissRequest = { editingPriceItem = null },
            title = { Text("${s.editUnitPrice} (${item.product.name})") },
            text = {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("${s.unitSalePrice} ($currencySymbol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    priceText.toDoubleOrNull()?.let { onUpdateUnitPrice(item.product.id, it) }
                    editingPriceItem = null
                }) { Text(s.update) }
            },
            dismissButton = {
                TextButton(onClick = { editingPriceItem = null }) { Text(s.cancel) }
            }
        )
    }
}
