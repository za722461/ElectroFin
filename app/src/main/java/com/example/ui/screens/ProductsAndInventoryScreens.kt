package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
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
fun ProductsScreen(
    products: List<ProductEntity>,
    currencySymbol: String,
    activeUser: UserAccountEntity?,
    onSaveProduct: (ProductEntity, () -> Unit) -> Unit,
    onDeleteProduct: (ProductEntity) -> Unit,
    onSellOnCash: (ProductEntity) -> Unit,
    onSellOnInstallment: (ProductEntity) -> Unit,
    onLoadSampleCatalog: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var selectedCat by remember { mutableStateOf<ProductCategory?>(null) }
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var sellingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showForm by remember { mutableStateOf(false) }

    val canEdit = activeUser?.role?.canManageProductsAndPrices != false
    val filtered = remember(products, search, selectedCat) {
        products.filter { p ->
            (selectedCat == null || p.category == selectedCat) &&
                (search.isBlank() || p.name.contains(search, true) || p.brand.contains(search, true) ||
                    p.modelNumber.contains(search, true) || p.barcode.contains(search, true) || p.serialOrImei.contains(search, true))
        }
    }

    Scaffold(
        floatingActionButton = {
            if (canEdit) {
                ExtendedFloatingActionButton(
                    onClick = {
                        editingProduct = null
                        showForm = true
                    },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text("Add Product") },
                    modifier = Modifier.testTag("add_product_fab")
                )
            }
        }
    ) { innerPadding ->
        Column(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search product, brand, model, barcode, IMEI") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(selected = selectedCat == null, onClick = { selectedCat = null }, label = { Text("All (${products.size})") })
                    }
                    items(ProductCategory.entries) { cat ->
                        FilterChip(
                            selected = selectedCat == cat,
                            onClick = { selectedCat = if (selectedCat == cat) null else cat },
                            label = { Text(cat.displayName) }
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (filtered.isEmpty()) {
                    item {
                        EmptyStateBanner(
                            icon = Icons.Filled.Devices,
                            title = "No Products Found",
                            description = "Tap Add Product to register electronics with IMEI, pricing tiers, variations, and warranty.",
                            actionLabel = if (products.isEmpty()) "Load Starter Catalog" else null,
                            onAction = if (products.isEmpty()) onLoadSampleCatalog else null
                        )
                    }
                }
                items(filtered, key = { it.id }) { p ->
                    ElevatedCard(shape = MaterialTheme.shapes.medium) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (p.imageUri.isNotBlank()) {
                                AsyncImage(
                                    model = p.imageUri,
                                    contentDescription = p.name,
                                    modifier = Modifier.size(62.dp).clip(RoundedCornerShape(12.dp)),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Box(
                                    modifier = Modifier.size(62.dp).clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.DevicesOther, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("${p.brand} ${p.name}", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                                    SyncBadge(p.syncStatus)
                                }
                                Text("${p.category.displayName} • ${p.modelNumber} • ${p.variations}", style = MaterialTheme.typography.bodySmall)
                                if (p.serialOrImei.isNotBlank()) {
                                    Text("IMEI/SN: ${p.serialOrImei} • Warranty: ${p.warrantyMonths}m", style = MaterialTheme.typography.labelSmall)
                                }
                                Text(
                                    "Retail: ${FormatUtils.formatCurrency(p.retailPrice, currencySymbol)} | EMI: ${FormatUtils.formatCurrency(p.installmentPrice, currencySymbol)} | Stock: ${p.stockQty}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                    color = if (p.stockQty <= p.minStockAlert) LossRed else MaterialTheme.colorScheme.primary
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                if (p.stockQty > 0) {
                                    FilledTonalButton(
                                        onClick = { sellingProduct = p },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                    ) {
                                        Text("Sell")
                                    }
                                }
                                if (canEdit) {
                                    Row {
                                        IconButton(onClick = { editingProduct = p; showForm = true }) {
                                            Icon(Icons.Filled.Edit, contentDescription = "Edit ${p.name}")
                                        }
                                        IconButton(onClick = { onDeleteProduct(p) }) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete ${p.name}", tint = LossRed)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    sellingProduct?.let { prod ->
        AlertDialog(
            onDismissRequest = { sellingProduct = null },
            title = { Text("Sell ${prod.brand} ${prod.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Cash Price: ${FormatUtils.formatCurrency(prod.retailPrice, currencySymbol)}\n" +
                            "Installment Price: ${FormatUtils.formatCurrency(prod.installmentPrice, currencySymbol)}",
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily)
                    )
                    Button(
                        onClick = {
                            sellingProduct = null
                            onSellOnCash(prod)
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Filled.Payments, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("A. Sell on Cash")
                    }
                    FilledTonalButton(
                        onClick = {
                            sellingProduct = null
                            onSellOnInstallment(prod)
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Icon(Icons.Filled.Badge, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("B. Sell on Installment (KYC & Docs)")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { sellingProduct = null }) { Text("Cancel") }
            }
        )
    }

    if (showForm) {
        ProductEditorDialog(
            initial = editingProduct,
            currencySymbol = currencySymbol,
            onDismiss = { showForm = false },
            onSave = { prod -> onSaveProduct(prod) { showForm = false } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductEditorDialog(
    initial: ProductEntity?,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (ProductEntity) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: ProductCategory.MOBILE_PHONES) }
    var brand by remember { mutableStateOf(initial?.brand ?: "") }
    var model by remember { mutableStateOf(initial?.modelNumber ?: "") }
    var barcode by remember { mutableStateOf(initial?.barcode ?: "") }
    var imei by remember { mutableStateOf(initial?.serialOrImei ?: "") }
    var variations by remember { mutableStateOf(initial?.variations ?: "") }
    var purchasePrice by remember { mutableStateOf(initial?.purchasePrice?.toLong()?.toString() ?: "") }
    var wholesalePrice by remember { mutableStateOf(initial?.wholesalePrice?.toLong()?.toString() ?: "") }
    var retailPrice by remember { mutableStateOf(initial?.retailPrice?.toLong()?.toString() ?: "") }
    var installmentPrice by remember { mutableStateOf(initial?.installmentPrice?.toLong()?.toString() ?: "") }
    var stockQty by remember { mutableStateOf(initial?.stockQty?.toString() ?: "1") }
    var minAlert by remember { mutableStateOf(initial?.minStockAlert?.toString() ?: "3") }
    var warrantyMonths by remember { mutableStateOf(initial?.warrantyMonths?.toString() ?: "12") }
    var supplierName by remember { mutableStateOf(initial?.supplierName ?: "") }
    var description by remember { mutableStateOf(initial?.description ?: "") }
    var imageUri by remember { mutableStateOf(initial?.imageUri ?: "") }
    var catExpanded by remember { mutableStateOf(false) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) imageUri = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) "Add Electronics Product" else "Edit Product") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(if (imageUri.isBlank()) "Pick Product Image (Zero-Permission)" else "Change Product Image")
                }
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Product Name*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                ExposedDropdownMenuBox(expanded = catExpanded, onExpandedChange = { catExpanded = !catExpanded }) {
                    OutlinedTextField(
                        value = category.displayName,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Category") },
                        modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth()
                    )
                    ExposedDropdownMenu(expanded = catExpanded, onDismissRequest = { catExpanded = false }) {
                        ProductCategory.entries.forEach { c ->
                            DropdownMenuItem(text = { Text(c.displayName) }, onClick = { category = c; catExpanded = false })
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text("Brand*") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Model #") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = barcode, onValueChange = { barcode = it }, label = { Text("Barcode/QR") }, singleLine = true, modifier = Modifier.weight(1f))
                    val serialLabel = when (category) {
                        ProductCategory.MOBILE_PHONES -> "Mobile IMEI Number"
                        ProductCategory.MOTORCYCLES -> "Engine # / Chassis #"
                        else -> "Serial / Model ID"
                    }
                    OutlinedTextField(value = imei, onValueChange = { imei = it }, label = { Text(serialLabel) }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = variations, onValueChange = { variations = it }, label = { Text("Variations (Color, RAM, Storage, Size)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = purchasePrice, onValueChange = { purchasePrice = it }, label = { Text("Buy ($currencySymbol)*") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = wholesalePrice, onValueChange = { wholesalePrice = it }, label = { Text("Wholesale") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = retailPrice, onValueChange = { retailPrice = it }, label = { Text("Retail ($currencySymbol)*") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = installmentPrice, onValueChange = { installmentPrice = it }, label = { Text("Installment ($currencySymbol)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = stockQty, onValueChange = { stockQty = it }, label = { Text("Stock Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = minAlert, onValueChange = { minAlert = it }, label = { Text("Min Alert") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = warrantyMonths, onValueChange = { warrantyMonths = it }, label = { Text("Warranty(m)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = supplierName, onValueChange = { supplierName = it }, label = { Text("Supplier Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Description") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val buy = purchasePrice.toDoubleOrNull() ?: 0.0
                    val retail = retailPrice.toDoubleOrNull() ?: buy
                    val product = (initial ?: ProductEntity(name = name, category = category, brand = brand, modelNumber = model, purchasePrice = buy, wholesalePrice = retail, retailPrice = retail, installmentPrice = retail, stockQty = 0)).copy(
                        name = name.trim(),
                        category = category,
                        brand = brand.trim(),
                        modelNumber = model.trim(),
                        barcode = barcode.trim(),
                        serialOrImei = imei.trim(),
                        variations = variations.trim(),
                        purchasePrice = buy,
                        wholesalePrice = wholesalePrice.toDoubleOrNull() ?: retail,
                        retailPrice = retail,
                        installmentPrice = installmentPrice.toDoubleOrNull() ?: (retail * 1.2),
                        stockQty = stockQty.toIntOrNull() ?: 0,
                        minStockAlert = minAlert.toIntOrNull() ?: 3,
                        warrantyMonths = warrantyMonths.toIntOrNull() ?: 12,
                        imageUri = imageUri,
                        supplierName = supplierName.trim(),
                        description = description.trim()
                    )
                    onSave(product)
                },
                enabled = name.isNotBlank() && brand.isNotBlank()
            ) { Text("Save Product") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun InventoryScreen(
    products: List<ProductEntity>,
    adjustments: List<StockAdjustmentEntity>,
    currencySymbol: String,
    activeUser: UserAccountEntity?,
    onAdjustStock: (ProductEntity, Int, StockAdjustmentType, String) -> Unit
) {
    var adjustingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var tab by remember { mutableIntStateOf(0) }
    val lowStockProducts = products.filter { it.stockQty <= it.minStockAlert }
    val totalValuation = products.sumOf { it.purchasePrice * it.stockQty }

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Stock & Margins") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Low Stock (${lowStockProducts.size})") })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("History") })
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                ElevatedCard(shape = MaterialTheme.shapes.medium) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Inventory Cost Valuation", style = MaterialTheme.typography.labelMedium)
                            Text(FormatUtils.formatCurrency(totalValuation, currencySymbol), style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily))
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Total Units", style = MaterialTheme.typography.labelMedium)
                            Text("${products.sumOf { it.stockQty }}", style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily))
                        }
                    }
                }
            }

            if (tab == 0 || tab == 1) {
                val list = if (tab == 1) lowStockProducts else products
                items(list, key = { it.id }) { p ->
                    val unitProfit = p.retailPrice - p.purchasePrice
                    val marginPct = if (p.retailPrice > 0) ((unitProfit / p.retailPrice) * 100).toInt() else 0
                    ElevatedCard(shape = MaterialTheme.shapes.medium) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("${p.brand} ${p.name}", fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Qty: ${p.stockQty} (Min ${p.minStockAlert}) • Margin: $marginPct% (${FormatUtils.formatCurrency(unitProfit, currencySymbol)})",
                                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                    color = if (p.stockQty <= p.minStockAlert) LossRed else ProfitGreen
                                )
                            }
                            if (activeUser?.role?.canManageStock != false) {
                                FilledTonalButton(onClick = { adjustingProduct = p }) {
                                    Text("Adjust")
                                }
                            }
                        }
                    }
                }
            } else {
                items(adjustments, key = { it.id }) { adj ->
                    ElevatedCard(shape = MaterialTheme.shapes.small) {
                        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column(Modifier.weight(1f)) {
                                Text(adj.productName, fontWeight = FontWeight.Medium)
                                Text("${adj.type.label} • ${adj.reason}", style = MaterialTheme.typography.bodySmall)
                                Text(FormatUtils.formatDateTime(adj.createdAt), style = MaterialTheme.typography.labelSmall)
                            }
                            Text(
                                text = if (adj.quantityDelta >= 0) "+${adj.quantityDelta}" else "${adj.quantityDelta}",
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                color = if (adj.quantityDelta >= 0) ProfitGreen else LossRed
                            )
                        }
                    }
                }
            }
        }
    }

    adjustingProduct?.let { prod ->
        var deltaText by remember { mutableStateOf("0") }
        var reason by remember { mutableStateOf("") }
        var adjType by remember { mutableStateOf(StockAdjustmentType.MANUAL_ADJUSTMENT) }
        AlertDialog(
            onDismissRequest = { adjustingProduct = null },
            title = { Text("Adjust Stock: ${prod.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Current Stock: ${prod.stockQty}")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            StockAdjustmentType.MANUAL_ADJUSTMENT,
                            StockAdjustmentType.DAMAGED,
                            StockAdjustmentType.RETURN_RESELLABLE
                        ).forEach { t ->
                            FilterChip(selected = adjType == t, onClick = { adjType = t }, label = { Text(t.label.split(" ").first()) })
                        }
                    }
                    OutlinedTextField(
                        value = deltaText,
                        onValueChange = { deltaText = it },
                        label = { Text("Quantity Change (e.g. +5 or -2)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reason / Reference") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val delta = deltaText.toIntOrNull() ?: 0
                    if (delta != 0) onAdjustStock(prod, delta, adjType, reason)
                    adjustingProduct = null
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { adjustingProduct = null }) { Text("Cancel") } }
        )
    }
}
