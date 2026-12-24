package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOutGoogle
import com.example.data.local.*
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.BusinessSettings
import com.example.hardware.PairedPrinterDevice
import com.example.hardware.ThermalPrinterManager
import com.example.ui.components.PosSurfaceCard
import com.example.ui.i18n.LanguageTogglePill
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.SkyBlueAccent
import com.example.ui.theme.ThemeMode
import com.example.util.FormatUtils

data class ModuleTile(
    val route: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val accent: Color
)

@Composable
fun MoreHubScreen(
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    onNavigateRoute: (String) -> Unit
) {
    val s = LocalAppStrings.current
    val modules = remember(s) {
        listOf(
            ModuleTile("inventory", s.titleInventory, s.moduleInventorySub, Icons.Filled.Inventory, IndigoPrimary),
            ModuleTile("purchases", s.titlePurchases, s.modulePurchasesSub, Icons.Filled.LocalShipping, SkyBlueAccent),
            ModuleTile("customers", s.titleCustomers, s.moduleCustomersSub, Icons.Filled.People, IndigoPrimary),
            ModuleTile("suppliers", s.titleSuppliers, s.moduleSuppliersSub, Icons.Filled.Store, AmberAccent),
            ModuleTile("expenses", s.titleExpenses, s.moduleExpensesSub, Icons.AutoMirrored.Filled.ReceiptLong, AmberAccent),
            ModuleTile("cashbook", s.titleCashbook, s.moduleCashbookSub, Icons.Filled.AccountBalanceWallet, ProfitGreen),
            ModuleTile("reports", s.titleReports, s.moduleReportsSub, Icons.Filled.Assessment, IndigoPrimary),
            ModuleTile("returns", s.titleReturns, s.moduleReturnsSub, Icons.Filled.BuildCircle, SkyBlueAccent),
            ModuleTile("ai_assistant", s.aiAssistantBtn, s.moduleAiAssistantSub, Icons.Filled.Calculate, SkyBlueAccent),
            ModuleTile("settings", s.titleSettings, s.moduleSettingsSub, Icons.Filled.Settings, IndigoPrimary)
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        PosSurfaceCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            shape = MaterialTheme.shapes.large
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text(s.appLanguageTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(s.appLanguageSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Spacer(Modifier.width(8.dp))
                LanguageTogglePill(
                    currentLanguage = currentLanguage,
                    onSelectLanguage = onSelectLanguage
                )
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 156.dp),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(modules, key = { it.route }) { tile ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onNavigateRoute(tile.route) }
                        .testTag("more_tile_${tile.route}"),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(tile.accent.copy(alpha = 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = tile.icon,
                                contentDescription = tile.title,
                                tint = tile.accent,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(tile.title, style = MaterialTheme.typography.titleMedium)
                            Text(tile.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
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
    onLanguageChange: (AppLanguage) -> Unit,
    onSaveProfile: (String, String, String, String, String, String) -> Unit,
    onSetPrinter: (Int, String, String) -> Unit,
    onSaveSyncConfig: (String, String, Boolean) -> Unit,
    onTriggerSync: () -> Unit,
    onPullFromCloud: () -> Unit,
    onSignOutGoogle: () -> Unit,
    onUpdateOwnerPin: (String) -> Unit,
    onLoadSampleCatalog: () -> Unit,
    onExportBackup: (android.net.Uri) -> Unit,
    onImportBackup: (android.net.Uri) -> Unit,
    shopLoginEmail: String = "",
    isAdminImpersonating: Boolean = false,
    hasGoogleCloudSession: Boolean = false,
    isFirebaseConfigured: Boolean = false,
    openCloudTabKey: Int = 0
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var cloudAuthError by remember { mutableStateOf<String?>(null) }
    var isConnectingGoogle by remember { mutableStateOf(false) }
    var tab by remember { mutableIntStateOf(if (openCloudTabKey > 0) 1 else 0) }
    LaunchedEffect(openCloudTabKey) {
        if (openCloudTabKey > 0) tab = 1
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) onExportBackup(uri)
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) onImportBackup(uri)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = tab) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(s.tabStoreTheme) })
            Tab(selected = tab == 1, onClick = { tab = 1 }, text = { Text(s.tabCloudSync) })
            Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text(s.tabPrinter) })
            Tab(selected = tab == 3, onClick = { tab = 3 }, text = { Text(s.tabOwnerPin) })
            Tab(selected = tab == 4, onClick = { tab = 4 }, text = { Text(s.tabAuditBackup) })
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
                        ElevatedCard(shape = MaterialTheme.shapes.medium) {
                            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(s.appLanguageTitle, style = MaterialTheme.typography.titleMedium)
                                Text(s.appLanguageSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    AppLanguage.entries.forEach { lang ->
                                        FilterChip(
                                            selected = settings.language == lang,
                                            onClick = { onLanguageChange(lang) },
                                            label = { Text(lang.displayName, fontWeight = FontWeight.SemiBold) },
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("settings_lang_${lang.code}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                    item {
                        Text(s.appearanceMode, style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.themeMode == mode,
                                    onClick = { onThemeChange(mode) },
                                    label = { Text(s.themeModeLabel(mode)) }
                                )
                            }
                        }
                    }
                    item {
                        HorizontalDivider()
                        Text(s.businessProfileTemplate, style = MaterialTheme.typography.titleMedium)
                    }
                    item { OutlinedTextField(value = bizName, onValueChange = { bizName = it }, label = { Text(s.businessName) }, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(value = tagline, onValueChange = { tagline = it }, label = { Text(s.tagline) }, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(s.phoneNumber) }, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text(s.shopAddress) }, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(value = currency, onValueChange = { currency = it }, label = { Text(s.currencySymbolLabel) }, modifier = Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(value = terms, onValueChange = { terms = it }, label = { Text(s.installmentLegalTerms) }, minLines = 4, modifier = Modifier.fillMaxWidth()) }
                    item {
                        Button(
                            onClick = { onSaveProfile(bizName, tagline, phone, address, currency, terms) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(s.saveProfileTerms) }
                    }
                    item {
                        OutlinedButton(onClick = onLoadSampleCatalog, modifier = Modifier.fillMaxWidth()) {
                            Text(s.loadStarter6Cats)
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
                                val usingNodeServer = settings.syncServerUrl.isNotBlank()
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(
                                        imageVector = if (isOnline) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                                        contentDescription = null,
                                        tint = if (isOnline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                    )
                                    Column {
                                        Text(
                                            text = if (usingNodeServer) "Node.js Server Sync (No Google)" else s.liveCloudFirestoreSync,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = when {
                                                usingNodeServer -> settings.syncServerUrl
                                                hasGoogleCloudSession && googleEmail.isNotBlank() -> googleEmail
                                                shopLoginEmail.isNotBlank() -> shopLoginEmail
                                                else -> s.offlineMode
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    text = (if (isOnline) s.networkOnline else s.networkOffline) +
                                        " • $pendingSyncCount",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily)
                                )
                                if (lastSyncMessage.isNotBlank() && (usingNodeServer || hasGoogleCloudSession || !isFirebaseConfigured)) {
                                    Text(lastSyncMessage, style = MaterialTheme.typography.bodySmall)
                                }
                                if (!usingNodeServer && isFirebaseConfigured && !isAdminImpersonating && !hasGoogleCloudSession) {
                                    Text(
                                        text = "Add your Node.js Server URL below to sync without Google, or optionally connect Google Cloud Backup ($pendingSyncCount pending).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (!cloudAuthError.isNullOrBlank()) {
                                        Text(
                                            text = cloudAuthError!!,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            cloudAuthError = null
                                            isConnectingGoogle = true
                                            onGoogleSignInClicked(
                                                context = context,
                                                credentialManager = credentialManager,
                                                onAuthSuccess = {
                                                    isConnectingGoogle = false
                                                    onTriggerSync()
                                                },
                                                onAuthError = {
                                                    isConnectingGoogle = false
                                                    cloudAuthError = it
                                                },
                                                scope = scope,
                                                onAuthCancelled = { isConnectingGoogle = false }
                                            )
                                        },
                                        enabled = !isConnectingGoogle,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("settings_connect_google_backup_btn")
                                    ) {
                                        if (isConnectingGoogle) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.onPrimary
                                            )
                                            Spacer(Modifier.width(8.dp))
                                        } else {
                                            Icon(Icons.Filled.CloudUpload, contentDescription = null)
                                            Spacer(Modifier.width(8.dp))
                                        }
                                        Text(s.shopConnectCloudBtn)
                                    }
                                } else {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                        Button(
                                            onClick = onTriggerSync,
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) {
                                            Icon(Icons.Filled.Sync, contentDescription = null)
                                            Spacer(Modifier.width(6.dp))
                                            Text(s.syncNow)
                                        }
                                        FilledTonalButton(
                                            onClick = onPullFromCloud,
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) {
                                            Icon(Icons.Filled.CloudDownload, contentDescription = null)
                                            Spacer(Modifier.width(6.dp))
                                            Text(s.restoreCloud)
                                        }
                                    }
                                    if (hasGoogleCloudSession && !isAdminImpersonating) {
                                        TextButton(
                                            onClick = { signOutGoogle(credentialManager, scope) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("settings_unlink_google_backup_btn")
                                        ) {
                                            Icon(Icons.Filled.LinkOff, contentDescription = null)
                                            Spacer(Modifier.width(6.dp))
                                            Text(s.signOutGoogleAccount)
                                        }
                                    }
                                }
                                OutlinedButton(
                                    onClick = onSignOutGoogle,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("settings_sign_out_shop_button")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isAdminImpersonating) s.adminBackToPanelBtn else s.signOutShopAccount)
                                }
                            }
                        }
                    }
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Text(s.autoSyncLiveOnline)
                            Switch(checked = autoSync, onCheckedChange = {
                                autoSync = it
                                onSaveSyncConfig(serverUrl, authToken, it)
                            })
                        }
                    }
                    item {
                        HorizontalDivider()
                        Text(
                            text = "Node.js Sync Server (No Google Required)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = serverUrl,
                            onValueChange = { serverUrl = it },
                            label = { Text("Node.js Server URL") },
                            placeholder = { Text("https://your-electropos-server.onrender.com") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_node_server_url_input")
                        )
                    }
                    item {
                        OutlinedTextField(
                            value = authToken,
                            onValueChange = { authToken = it },
                            label = { Text("Shop Sync Token (from Node Admin Console)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_node_sync_token_input")
                        )
                    }
                    item {
                        Button(
                            onClick = { onSaveSyncConfig(serverUrl, authToken, autoSync) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_save_node_sync_btn")
                        ) {
                            Icon(Icons.Filled.Sync, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Save & Sync to Node.js Server")
                        }
                    }
                    item { Text(s.syncHistory, style = MaterialTheme.typography.titleMedium) }
                    items(syncHistory, key = { it.id }) { h ->
                        ElevatedCard(shape = MaterialTheme.shapes.small) {
                            Column(Modifier.fillMaxWidth().padding(12.dp)) {
                                Text("${h.status} • ${h.itemsSynced}", fontWeight = FontWeight.SemiBold)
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
                        Text("${settings.printerName} (${settings.printerPaperWidthMm}mm)", fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                            listOf(58, 80).forEach { w ->
                                FilterChip(
                                    selected = settings.printerPaperWidthMm == w,
                                    onClick = { onSetPrinter(w, settings.printerMacAddress, settings.printerName) },
                                    label = { Text("${w}mm") }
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
                        }) { Text(s.scanPairedPrinters) }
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
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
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
                                    Text(s.shopOwner, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                                    Text("${s.singleOwnerShopMode} (@${owner?.username ?: "owner"})", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Icon(Icons.Filled.VerifiedUser, contentDescription = s.shopOwner, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                    item {
                        Text(s.changeOwnerPin, style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = newPin,
                            onValueChange = { if (it.length <= 8 && it.all { ch -> ch.isDigit() }) newPin = it },
                            label = { Text(s.newPinRange) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = confirmPin,
                            onValueChange = { if (it.length <= 8 && it.all { ch -> ch.isDigit() }) confirmPin = it },
                            label = { Text(s.confirmNewPin) },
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
                            Text(s.updateOwnerPin)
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
                                ) { Text(s.backupDatabase) }
                                FilledTonalButton(
                                    onClick = { importLauncher.launch(arrayOf("application/json")) },
                                    modifier = Modifier.weight(1f)
                                ) { Text(s.restoreBackup) }
                            }
                        }
                    }
                    item { Text(s.securityAuditLogs, style = MaterialTheme.typography.titleMedium) }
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
