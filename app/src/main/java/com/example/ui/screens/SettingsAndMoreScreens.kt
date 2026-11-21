package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.data.preferences.BusinessSettings
import com.example.hardware.PairedPrinterDevice
import com.example.hardware.ThermalPrinterManager
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ThemeMode
import com.example.util.FormatUtils

data class ModuleTile(
    val route: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector
)

@Composable
fun MoreHubScreen(
    onNavigateRoute: (String) -> Unit
) {
    val modules = remember {
        listOf(
            ModuleTile("inventory", "Inventory", "Stock & Low Alerts", Icons.Filled.Inventory),
            ModuleTile("purchases", "Purchases", "Supplier Invoices", Icons.Filled.LocalShipping),
            ModuleTile("customers", "Customers", "Ledgers & KYC", Icons.Filled.People),
            ModuleTile("suppliers", "Suppliers", "Payables & Vendors", Icons.Filled.Store),
            ModuleTile("expenses", "Expenses", "Rent, Bills, Salaries", Icons.Filled.ReceiptLong),
            ModuleTile("cashbook", "Cashbook", "Double-Entry Ledger", Icons.Filled.AccountBalanceWallet),
            ModuleTile("reports", "Reports", "13 PDF & Excel Reports", Icons.Filled.Assessment),
            ModuleTile("returns", "Returns & Warranty", "Claims & Repairs", Icons.Filled.BuildCircle),
            ModuleTile("settings", "Settings & Owner", "Sync, Printer, PIN", Icons.Filled.Settings)
        )
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 156.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(modules, key = { it.route }) { tile ->
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigateRoute(tile.route) }
                    .testTag("more_tile_${tile.route}"),
                shape = MaterialTheme.shapes.large
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(tile.icon, contentDescription = tile.title, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                    Text(tile.title, style = MaterialTheme.typography.titleMedium)
                    Text(tile.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    settings: BusinessSettings,
    isOnline: Boolean,
    googleEmail: String,
    pendingSyncCount: Int,
    lastSyncMessage: String,
    activeUser: UserAccountEntity?,
    users: List<UserAccountEntity>,
    auditLogs: List<AuditLogEntity>,
    syncHistory: List<SyncHistoryEntity>,
    onThemeChange: (ThemeMode) -> Unit,
    onSaveProfile: (String, String, String, String, String, String) -> Unit,
    onSetPrinter: (Int, String, String) -> Unit,
    onSaveSyncConfig: (String, String, Boolean) -> Unit,
    onTriggerSync: () -> Unit,
    onPullFromCloud: () -> Unit,
    onSignOutGoogle: () -> Unit,
    onUpdateOwnerPin: (String) -> Unit,
    onLoadSampleCatalog: () -> Unit,
    onExportBackup: (android.net.Uri) -> Unit,
    onImportBackup: (android.net.Uri) -> Unit
) {
    val context = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) onExportBackup(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportBackup(uri)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text("Store & Theme") })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text("Cloud Sync") })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text("Printer") })
            Tab(selected = tab == 3, onClick = { tab = 3 }, text = { Text("Owner PIN") })
            Tab(selected = tab == 4, onClick = { tab = 4 }, text = { Text("Audit & Backup") })
        }

        when (tab) {
            0 -> {
                var bizName by remember(settings) { mutableStateOf(settings.businessName) }
                var tagline by remember(settings) { mutableStateOf(settings.businessTagline) }
                var phone by remember(settings) { mutableStateOf(settings.businessPhone) }
                var address by remember(settings) { mutableStateOf(settings.businessAddress) }
                var currency by remember(settings) { mutableStateOf(settings.currencySymbol) }
                var terms by remember(settings) { mutableStateOf(settings.agreementTerms) }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        Text("Appearance Mode", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.themeMode == mode,
                                    onClick = { onThemeChange(mode) },
                                    label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) }
                                )
                            }
                        }
                    }
                    item {
                        HorizontalDivider()
                        Text("Business Profile & Agreement Template", style = MaterialTheme.typography.titleMedium)
                    }
                    item { OutlinedTextField(value = bizName, onValueChange = { bizName = it }, label = { Text("Business Name") }, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(value = tagline, onValueChange = { tagline = it }, label = { Text("Tagline") }, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone Number") }, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Shop Address") }, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(value = currency, onValueChange = { currency = it }, label = { Text("Currency Symbol (e.g. Rs., $)") }, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(value = terms, onValueChange = { terms = it }, label = { Text("Installment Agreement Legal Terms") }, minLines = 4, modifier = Modifier.fillMaxWidth()) }
                    item {
                        Button(
                            onClick = { onSaveProfile(bizName, tagline, phone, address, currency, terms) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Save Profile & Terms") }
                    }
                    item {
                        OutlinedButton(onClick = onLoadSampleCatalog, modifier = Modifier.fillMaxWidth()) {
                            Text("Load Starter Electronics Catalog (6 Categories)")
                        }
                    }
                }
            }
            1 -> {
                var serverUrl by remember(settings) { mutableStateOf(settings.syncServerUrl) }
                var authToken by remember(settings) { mutableStateOf(settings.syncAuthToken) }
                var autoSync by remember(settings) { mutableStateOf(settings.autoSyncEnabled) }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        ElevatedCard(shape = MaterialTheme.shapes.medium) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(
                                        imageVector = if (isOnline) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                                        contentDescription = null,
                                        tint = if (isOnline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                    )
                                    Column {
                                        Text(
                                            text = "Live Cloud Firestore Sync",
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = if (googleEmail.isNotBlank()) "Signed in: $googleEmail" else "Google session active",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    text = (if (isOnline) "Network: Online" else "Network: Offline") +
                                        " • Pending Records: $pendingSyncCount",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily)
                                )
                                if (lastSyncMessage.isNotBlank()) {
                                    Text(lastSyncMessage, style = MaterialTheme.typography.bodySmall)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                    Button(onClick = onTriggerSync, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Filled.Sync, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Sync Now")
                                    }
                                    FilledTonalButton(onClick = onPullFromCloud, modifier = Modifier.weight(1f)) {
                                        Icon(Icons.Filled.CloudDownload, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text("Restore Cloud")
                                    }
                                }
                                OutlinedButton(onClick = onSignOutGoogle, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Sign Out Google Account")
                                }
                            }
                        }
                    }
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text("Auto-Sync Live When Online")
                            Switch(checked = autoSync, onCheckedChange = {
                                autoSync = it
                                onSaveSyncConfig(serverUrl, authToken, it)
                            })
                        }
                    }
                    item {
                        HorizontalDivider()
                        Text("Advanced: Optional Custom REST Endpoint", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    item {
                        OutlinedTextField(
                            value = serverUrl,
                            onValueChange = { serverUrl = it },
                            label = { Text("Custom REST Base URL (Optional)") },
                            placeholder = { Text("Leave blank to use Live Cloud Firestore") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = authToken,
                            onValueChange = { authToken = it },
                            label = { Text("JWT Bearer Token (Optional)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        OutlinedButton(onClick = { onSaveSyncConfig(serverUrl, authToken, autoSync) }, modifier = Modifier.fillMaxWidth()) {
                            Text("Save Advanced Sync Settings")
                        }
                    }
                    item { Text("Sync History", style = MaterialTheme.typography.titleMedium) }
                    items(syncHistory, key = { it.id }) { h ->
                        ElevatedCard(shape = MaterialTheme.shapes.small) {
                            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                Text("${h.status} • ${h.itemsSynced} items", fontWeight = FontWeight.SemiBold)
                                Text(h.message, style = MaterialTheme.typography.bodySmall)
                                Text(FormatUtils.formatDateTime(h.syncedAt), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
            2 -> {
                var pairedDevices by remember { mutableStateOf<List<PairedPrinterDevice>>(emptyList()) }
                val btLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                    if (granted) pairedDevices = ThermalPrinterManager.getPairedPrinters(context)
                }
                LaunchedEffect(Unit) {
                    if (ThermalPrinterManager.hasBluetoothPermission(context)) {
                        pairedDevices = ThermalPrinterManager.getPairedPrinters(context)
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text("Active Printer: ${settings.printerName} (${settings.printerPaperWidthMm}mm)", fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                            listOf(58, 80).forEach { w ->
                                FilterChip(
                                    selected = settings.printerPaperWidthMm == w,
                                    onClick = { onSetPrinter(w, settings.printerMacAddress, settings.printerName) },
                                    label = { Text("${w}mm Paper") }
                                )
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !ThermalPrinterManager.hasBluetoothPermission(context)) {
                                btLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                            } else {
                                pairedDevices = ThermalPrinterManager.getPairedPrinters(context)
                            }
                        }) { Text("Scan Paired Bluetooth Printers") }
                    }
                    items(pairedDevices) { dev ->
                        ElevatedCard(
                            modifier = Modifier.fillMaxWidth().clickable {
                                onSetPrinter(settings.printerPaperWidthMm, dev.address, dev.name)
                            }
                        ) {
                            Row(Modifier.fillMaxWidth().padding(14.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column {
                                    Text(dev.name, fontWeight = FontWeight.SemiBold)
                                    Text(dev.address, style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily))
                                }
                                if (settings.printerMacAddress == dev.address) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
            }
            3 -> {
                var newPin by remember { mutableStateOf("") }
                var confirmPin by remember { mutableStateOf("") }
                val owner = activeUser ?: users.firstOrNull()

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        ElevatedCard(shape = MaterialTheme.shapes.medium) {
                            Row(
                                Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(owner?.fullName ?: "Shop Owner", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                    Text("Single-Owner Shop Mode (@${owner?.username ?: "owner"})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Icon(Icons.Filled.VerifiedUser, contentDescription = "Shop Owner", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    item {
                        Text("Change Shop Owner PIN", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = newPin,
                            onValueChange = { if (it.length <= 8 && it.all { ch -> ch.isDigit() }) newPin = it },
                            label = { Text("New PIN (4-8 digits)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = confirmPin,
                            onValueChange = { if (it.length <= 8 && it.all { ch -> ch.isDigit() }) confirmPin = it },
                            label = { Text("Confirm New PIN") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            isError = confirmPin.isNotEmpty() && newPin != confirmPin,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = {
                                onUpdateOwnerPin(newPin)
                                newPin = ""
                                confirmPin = ""
                            },
                            enabled = newPin.length in 4..8 && newPin == confirmPin,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Update Shop Owner PIN")
                        }
                    }
                }
            }
            4 -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (activeUser?.role?.canBackupRestore == true) {
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = { exportLauncher.launch("electropos_backup_${System.currentTimeMillis()}.json") },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Backup Database") }
                                FilledTonalButton(
                                    onClick = { importLauncher.launch(arrayOf("application/json")) },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Restore Backup") }
                            }
                        }
                    }
                    item { Text("Security & Activity Audit Logs", style = MaterialTheme.typography.titleMedium) }
                    items(auditLogs, key = { it.id }) { log ->
                        ElevatedCard(shape = MaterialTheme.shapes.small) {
                            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                Text("${log.action} • ${log.module}", fontWeight = FontWeight.SemiBold)
                                Text(log.details, style = MaterialTheme.typography.bodySmall)
                                Text("${log.actorName} (${log.actorRole}) • ${FormatUtils.formatDateTime(log.timestamp)}", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }
    }
}
