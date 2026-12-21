package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.admin.AdminUiState
import com.example.admin.AdminViewModel
import com.example.admin.ShopAccountEntity
import com.example.admin.ShopLiveStats
import com.example.admin.ShopSubscriptionPlan
import com.example.admin.SubscriptionAlertState
import com.example.admin.evaluateSubscription
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOutGoogle
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.example.data.preferences.AppLanguage
import com.example.ui.components.EmptyStateBanner
import com.example.ui.components.PosSurfaceCard
import com.example.ui.i18n.LanguageTogglePill
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.IndigoPrimary
import com.example.ui.theme.MidnightSlate
import com.example.ui.theme.MidnightSlateDeep
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.ProfitGreen
import com.example.ui.theme.ProfitGreenContainer
import com.example.ui.theme.SkyBlueAccent
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.util.FormatUtils
import kotlinx.coroutines.flow.SharedFlow

private enum class ShopStatusFilter { ALL, ACTIVE, SUSPENDED }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AdminPanelScreen(
    uiState: AdminUiState,
    adminMessages: SharedFlow<String>,
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    isFirebaseConfigured: Boolean,
    firebaseUid: String,
    googleEmail: String,
    onCreateOrUpdateShop: (
        editingShop: ShopAccountEntity?,
        shopName: String,
        ownerName: String,
        ownerPhone: String,
        loginEmail: String,
        rawPassword: String,
        currencySymbol: String,
        notes: String,
        subscriptionPlan: ShopSubscriptionPlan,
        renewPackage: Boolean,
        onSuccess: (ShopAccountEntity, String?) -> Unit,
        onError: (String) -> Unit
    ) -> Unit,
    onToggleShopActive: (ShopAccountEntity) -> Unit,
    onRenewShop: (ShopAccountEntity) -> Unit = {},
    onDeleteShop: (ShopAccountEntity) -> Unit,
    onResetShopPassword: (ShopAccountEntity, String, () -> Unit, (String) -> Unit) -> Unit = { _, _, ok, _ -> ok() },
    onLoadShopCollection: suspend (ShopAccountEntity, ShopDataCollection) -> List<ShopDbRecordItem> = { _, _ -> emptyList() },
    onDeleteShopRecord: suspend (ShopAccountEntity, ShopDataCollection, String) -> Unit = { _, _, _ -> },
    onClearShopCollection: suspend (ShopAccountEntity, ShopDataCollection) -> Int = { _, _ -> 0 },
    onEnterShopAsAdmin: (ShopAccountEntity) -> Unit,
    onUpdateAdminCredentials: (
        currentPassword: String,
        newEmail: String,
        newPassword: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit,
    onSyncAllShopsToCloud: (String) -> Unit,
    onRestoreAllShopsFromCloud: (String) -> Unit,
    onCloudConnected: () -> Unit = {},
    onLogout: () -> Unit
) {
    val s = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        adminMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
        }
    }

    var searchQuery by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf(ShopStatusFilter.ALL) }

    var showShopFormDialog by remember { mutableStateOf(false) }
    var editingShop by remember { mutableStateOf<ShopAccountEntity?>(null) }

    var confirmDeleteShop by remember { mutableStateOf<ShopAccountEntity?>(null) }
    var resetPasswordShop by remember { mutableStateOf<ShopAccountEntity?>(null) }
    var manageDbShop by remember { mutableStateOf<ShopAccountEntity?>(null) }
    var showAdminSecurityDialog by remember { mutableStateOf(false) }
    var cloudError by remember { mutableStateOf<String?>(null) }
    var isConnectingGoogle by remember { mutableStateOf(false) }

    BackHandler(
        enabled = showShopFormDialog || confirmDeleteShop != null || resetPasswordShop != null || manageDbShop != null || showAdminSecurityDialog
    ) {
        when {
            manageDbShop != null -> manageDbShop = null
            resetPasswordShop != null -> resetPasswordShop = null
            confirmDeleteShop != null -> confirmDeleteShop = null
            showShopFormDialog -> showShopFormDialog = false
            showAdminSecurityDialog -> showAdminSecurityDialog = false
        }
    }

    val filteredShops = remember(uiState.shops, searchQuery, statusFilter) {
        val q = searchQuery.trim().lowercase()
        uiState.shops.filter { shop ->
            val matchesFilter = when (statusFilter) {
                ShopStatusFilter.ALL -> true
                ShopStatusFilter.ACTIVE -> shop.isActive
                ShopStatusFilter.SUSPENDED -> !shop.isActive
            }
            val matchesQuery = q.isEmpty() ||
                shop.shopName.lowercase().contains(q) ||
                shop.ownerName.lowercase().contains(q) ||
                shop.ownerPhone.lowercase().contains(q) ||
                shop.loginEmail.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    val activeCount = remember(uiState.shops) { uiState.shops.count { it.isActive } }
    val suspendedCount = uiState.shops.size - activeCount

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = s.adminPanelTitle,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (uiState.adminEmail.isNotBlank()) {
                            Text(
                                text = uiState.adminEmail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = { showAdminSecurityDialog = true },
                        modifier = Modifier.testTag("admin_security_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AdminPanelSettings,
                            contentDescription = s.adminSecuritySettings
                        )
                    }
                    IconButton(
                        onClick = onLogout,
                        modifier = Modifier.testTag("admin_logout_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = s.signOutShopAccount
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier.align(Alignment.TopCenter)
            )
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 820.dp),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        LanguageTogglePill(
                            currentLanguage = currentLanguage,
                            onSelectLanguage = onSelectLanguage
                        )
                    }
                }

                // Hero Summary Card
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        shadowElevation = 3.dp
                    ) {
                        Column(
                            modifier = Modifier
                                .background(
                                    Brush.linearGradient(
                                        listOf(MidnightSlate, MidnightSlateDeep)
                                    )
                                )
                                .drawBehind {
                                    drawCircle(
                                        color = IndigoPrimary.copy(alpha = 0.24f),
                                        radius = size.height * 0.85f,
                                        center = Offset(size.width * 0.9f, size.height * 0.1f)
                                    )
                                    drawCircle(
                                        color = SkyBlueAccent.copy(alpha = 0.12f),
                                        radius = size.height * 0.55f,
                                        center = Offset(size.width * 0.1f, size.height * 0.95f)
                                    )
                                }
                                .padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AdminHeroStat(
                                    label = s.adminTotalShops,
                                    value = uiState.shops.size.toString(),
                                    modifier = Modifier.weight(1f)
                                )
                                AdminHeroStat(
                                    label = s.adminActiveShops,
                                    value = activeCount.toString(),
                                    modifier = Modifier.weight(1f)
                                )
                                AdminHeroStat(
                                    label = s.adminSuspendedShops,
                                    value = suspendedCount.toString(),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Button(
                                onClick = {
                                    editingShop = null
                                    showShopFormDialog = true
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = IndigoPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("admin_create_shop_button")
                            ) {
                                Icon(Icons.Filled.AddBusiness, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(s.adminCreateShopBtn, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // Optional Admin Cloud Backup & Sync Card
                if (isFirebaseConfigured) {
                    item {
                        PosSurfaceCard(
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = if (firebaseUid.isNotBlank()) Icons.Filled.CloudDone else Icons.Filled.CloudQueue,
                                            contentDescription = s.adminCloudSyncTitle,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Column {
                                            Text(
                                                text = s.adminCloudSyncTitle,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (googleEmail.isNotBlank()) {
                                                Text(
                                                    text = googleEmail,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                    if (firebaseUid.isNotBlank()) {
                                        IconButton(
                                            onClick = { signOutGoogle(credentialManager, scope) },
                                            modifier = Modifier.testTag("admin_unlink_cloud_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.LinkOff,
                                                contentDescription = s.signOutGoogleAccount
                                            )
                                        }
                                    }
                                }

                                if (!cloudError.isNullOrBlank()) {
                                    Text(
                                        text = cloudError!!,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }

                                if (firebaseUid.isBlank() || !uiState.isDeveloperGoogleVerified) {
                                    Text(
                                        text = s.adminCloudWarningUnlinked,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            cloudError = null
                                            isConnectingGoogle = true
                                            if (firebaseUid.isNotBlank()) {
                                                signOutGoogle(credentialManager, scope)
                                            }
                                            onGoogleSignInClicked(
                                                context = context,
                                                credentialManager = credentialManager,
                                                onAuthSuccess = {
                                                    val signedEmail = runCatching {
                                                        Firebase.auth.currentUser?.email?.trim()?.lowercase()
                                                    }.getOrNull().orEmpty()
                                                    isConnectingGoogle = false
                                                    if (signedEmail != AdminViewModel.AUTHORIZED_OWNER_EMAIL) {
                                                        signOutGoogle(credentialManager, scope)
                                                        cloudError = "Only developer account (${AdminViewModel.AUTHORIZED_OWNER_EMAIL}) can publish shops."
                                                    } else {
                                                        onCloudConnected()
                                                    }
                                                },
                                                onAuthError = {
                                                    isConnectingGoogle = false
                                                    cloudError = it
                                                },
                                                scope = scope,
                                                onAuthCancelled = { isConnectingGoogle = false }
                                            )
                                        },
                                        enabled = !isConnectingGoogle,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("admin_connect_cloud_button")
                                    ) {
                                        if (isConnectingGoogle) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                            Spacer(Modifier.width(8.dp))
                                        } else {
                                            Icon(Icons.Filled.CloudUpload, contentDescription = null)
                                            Spacer(Modifier.width(8.dp))
                                        }
                                        Text(s.developerVerifyGoogleBtn)
                                    }
                                } else {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = { onSyncAllShopsToCloud(firebaseUid) },
                                            enabled = !uiState.isSyncingCloud,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("admin_sync_all_button")
                                        ) {
                                            Icon(Icons.Filled.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(s.adminSyncAllShopsBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                        FilledTonalButton(
                                            onClick = { onRestoreAllShopsFromCloud(firebaseUid) },
                                            enabled = !uiState.isSyncingCloud,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("admin_restore_all_button")
                                        ) {
                                            Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(s.adminRestoreShopsBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Search & Status Filter
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(s.adminSearchShopsHint) },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = s.adminSearchShopsHint) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Filled.Clear, contentDescription = s.clear)
                                    }
                                }
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_search_shops_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = statusFilter == ShopStatusFilter.ALL,
                                onClick = { statusFilter = ShopStatusFilter.ALL },
                                label = { Text("${s.all} (${uiState.shops.size})") },
                                modifier = Modifier.height(48.dp)
                            )
                            FilterChip(
                                selected = statusFilter == ShopStatusFilter.ACTIVE,
                                onClick = { statusFilter = ShopStatusFilter.ACTIVE },
                                label = { Text("${s.adminActiveShops} ($activeCount)") },
                                modifier = Modifier.height(48.dp)
                            )
                            FilterChip(
                                selected = statusFilter == ShopStatusFilter.SUSPENDED,
                                onClick = { statusFilter = ShopStatusFilter.SUSPENDED },
                                label = { Text("${s.adminSuspendedShops} ($suspendedCount)") },
                                modifier = Modifier.height(48.dp)
                            )
                        }
                    }
                }

                if (filteredShops.isEmpty()) {
                    item {
                        EmptyStateBanner(
                            icon = Icons.Filled.Storefront,
                            title = s.adminNoShopsTitle,
                            description = s.adminNoShopsDesc,
                            actionLabel = s.adminCreateShopBtn,
                            onAction = {
                                editingShop = null
                                showShopFormDialog = true
                            }
                        )
                    }
                } else {
                    items(filteredShops, key = { it.shopId }) { shop ->
                        val stats = uiState.statsByShopId[shop.shopId] ?: ShopLiveStats()
                        AdminShopCard(
                            shop = shop,
                            stats = stats,
                            onOpenShop = { onEnterShopAsAdmin(shop) },
                            onToggleActive = { onToggleShopActive(shop) },
                            onRenewShop = { onRenewShop(shop) },
                            onResetPassword = { resetPasswordShop = shop },
                            onManageDb = { manageDbShop = shop },
                            onEditShop = {
                                editingShop = shop
                                showShopFormDialog = true
                            },
                            onDeleteShop = { confirmDeleteShop = shop }
                        )
                    }
                }
            }
        }
    }

    if (showShopFormDialog) {
        ShopAccountFormDialog(
            editingShop = editingShop,
            onDismiss = { showShopFormDialog = false },
            onSave = { shopName, ownerName, ownerPhone, loginEmail, rawPassword, currency, notes, selectedPlan, renewPkg, setErr ->
                onCreateOrUpdateShop(
                    editingShop,
                    shopName,
                    ownerName,
                    ownerPhone,
                    loginEmail,
                    rawPassword,
                    currency,
                    notes,
                    selectedPlan,
                    renewPkg,
                    { _, _ ->
                        showShopFormDialog = false
                    },
                    { err -> setErr(err) }
                )
            }
        )
    }

    confirmDeleteShop?.let { shop ->
        AlertDialog(
            onDismissRequest = { confirmDeleteShop = null },
            icon = { Icon(Icons.Filled.DeleteForever, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text("${s.adminDeleteShop}: ${shop.shopName}") },
            text = { Text(s.adminDeleteShopConfirm) },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteShop(shop)
                        confirmDeleteShop = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(s.adminDeleteShop)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteShop = null }, modifier = Modifier.minimumInteractiveComponentSize()) {
                    Text(s.cancel)
                }
            }
        )
    }

    if (showAdminSecurityDialog) {
        AdminSecurityDialog(
            currentAdminEmail = uiState.adminEmail,
            onDismiss = { showAdminSecurityDialog = false },
            onSubmit = { currentPass, newEmail, newPass, setErr ->
                onUpdateAdminCredentials(
                    currentPass,
                    newEmail,
                    newPass,
                    { showAdminSecurityDialog = false },
                    { err -> setErr(err) }
                )
            }
        )
    }

    resetPasswordShop?.let { shop ->
        ResetShopPasswordDialog(
            shop = shop,
            onDismiss = { resetPasswordShop = null },
            onConfirm = { newPw, onErr ->
                onResetShopPassword(
                    shop,
                    newPw,
                    { resetPasswordShop = null },
                    onErr
                )
            }
        )
    }

    manageDbShop?.let { shop ->
        ShopDataManagerDialog(
            shop = shop,
            onDismiss = { manageDbShop = null },
            onLoadCollection = onLoadShopCollection,
            onDeleteRecord = onDeleteShopRecord,
            onClearCollection = onClearShopCollection
        )
    }
}

@Composable
private fun AdminHeroStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = MonoFontFamily),
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.8f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminShopCard(
    shop: ShopAccountEntity,
    stats: ShopLiveStats,
    onOpenShop: () -> Unit,
    onToggleActive: () -> Unit,
    onRenewShop: () -> Unit,
    onResetPassword: () -> Unit,
    onManageDb: () -> Unit,
    onEditShop: () -> Unit,
    onDeleteShop: () -> Unit
) {
    val s = LocalAppStrings.current
    val subInfo = remember(shop.subscriptionPlan, shop.planExpiresAt, shop.planStartedAt) {
        shop.evaluateSubscription()
    }
    val pkgBg = when (subInfo.state) {
        SubscriptionAlertState.EXPIRED -> MaterialTheme.colorScheme.errorContainer
        SubscriptionAlertState.EXPIRING_SOON -> WarningAmberContainer
        SubscriptionAlertState.ACTIVE, SubscriptionAlertState.LIFETIME -> MaterialTheme.colorScheme.secondaryContainer
    }
    val pkgFg = when (subInfo.state) {
        SubscriptionAlertState.EXPIRED -> MaterialTheme.colorScheme.error
        SubscriptionAlertState.EXPIRING_SOON -> WarningAmber
        SubscriptionAlertState.ACTIVE, SubscriptionAlertState.LIFETIME -> MaterialTheme.colorScheme.onSecondaryContainer
    }
    val pkgSummary = when (subInfo.state) {
        SubscriptionAlertState.LIFETIME -> "${s.subscriptionPlanLabel(subInfo.plan)} (${s.pkgStatusLifetime})"
        SubscriptionAlertState.EXPIRED -> "${s.subscriptionPlanLabel(subInfo.plan)} • ${s.pkgStatusExpired}"
        SubscriptionAlertState.EXPIRING_SOON, SubscriptionAlertState.ACTIVE -> {
            val days = subInfo.daysRemaining ?: 0L
            "${s.subscriptionPlanLabel(subInfo.plan)} • $days ${s.pkgDaysLeftSuffix} (${FormatUtils.formatDate(subInfo.expiresAt)})"
        }
    }

    PosSurfaceCard(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = shop.shopName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(
                                    if (shop.isActive) ProfitGreenContainer else MaterialTheme.colorScheme.errorContainer
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (shop.isActive) s.adminActiveShops else s.adminSuspendedShops,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (shop.isActive) ProfitGreen else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    Text(
                        text = "${shop.ownerName}${if (shop.ownerPhone.isNotBlank()) " • ${shop.ownerPhone}" else ""}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = shop.loginEmail,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "DB: ${shop.dbName}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .padding(top = 2.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(pkgBg)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = pkgSummary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = pkgFg
                        )
                    }
                    if (shop.notes.isNotBlank()) {
                        Text(
                            text = shop.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = shop.isActive,
                    onCheckedChange = { onToggleActive() },
                    modifier = Modifier.testTag("admin_toggle_shop_${shop.shopId}")
                )
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ShopStatCell(s.totalProducts, stats.productsCount.toString(), Modifier.weight(1f))
                ShopStatCell(s.salesWord, stats.salesCount.toString(), Modifier.weight(1f))
                ShopStatCell(s.installments, stats.activeContractsCount.toString(), Modifier.weight(1f))
                ShopStatCell(
                    s.cashWord,
                    FormatUtils.formatCurrency(stats.totalSalesAmount, shop.currencySymbol),
                    Modifier.weight(1.3f)
                )
            }

            Button(
                onClick = onOpenShop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("admin_enter_shop_${shop.shopId}")
            ) {
                Icon(Icons.Filled.AdminPanelSettings, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(s.adminOpenShopBtn, fontWeight = FontWeight.SemiBold)
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onManageDb,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("admin_manage_db_${shop.shopId}")
                ) {
                    Icon(Icons.Filled.Storage, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Manage DB")
                }
                OutlinedButton(
                    onClick = onResetPassword,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("admin_reset_pw_${shop.shopId}")
                ) {
                    Icon(Icons.Filled.LockReset, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Password")
                }
                OutlinedButton(
                    onClick = onEditShop,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("admin_edit_shop_${shop.shopId}")
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.adminEditShopBtn)
                }
                if (subInfo.plan != ShopSubscriptionPlan.LIFETIME) {
                    FilledTonalButton(
                        onClick = onRenewShop,
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("admin_renew_shop_${shop.shopId}")
                    ) {
                        Icon(Icons.Filled.Autorenew, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(s.adminRenewNowBtn)
                    }
                }
                OutlinedButton(
                    onClick = onDeleteShop,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("admin_delete_shop_${shop.shopId}")
                ) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(s.adminDeleteShop)
                }
            }
        }
    }
}

@Composable
private fun ShopStatCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontFamily = MonoFontFamily),
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShopAccountFormDialog(
    editingShop: ShopAccountEntity?,
    onDismiss: () -> Unit,
    onSave: (
        shopName: String,
        ownerName: String,
        ownerPhone: String,
        loginEmail: String,
        rawPassword: String,
        currency: String,
        notes: String,
        selectedPlan: ShopSubscriptionPlan,
        renewPackage: Boolean,
        onError: (String) -> Unit
    ) -> Unit
) {
    val s = LocalAppStrings.current
    var shopName by remember(editingShop) { mutableStateOf(editingShop?.shopName ?: "") }
    var ownerName by remember(editingShop) { mutableStateOf(editingShop?.ownerName ?: "") }
    var ownerPhone by remember(editingShop) { mutableStateOf(editingShop?.ownerPhone ?: "") }
    var loginEmail by remember(editingShop) { mutableStateOf(editingShop?.loginEmail ?: "") }
    var password by remember(editingShop) { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var currency by remember(editingShop) { mutableStateOf(editingShop?.currencySymbol ?: "Rs.") }
    var notes by remember(editingShop) { mutableStateOf(editingShop?.notes ?: "") }
    var selectedPlan by remember(editingShop) {
        mutableStateOf(
            if (editingShop != null) ShopSubscriptionPlan.fromRaw(editingShop.subscriptionPlan)
            else ShopSubscriptionPlan.MONTHLY
        )
    }
    var renewPackage by remember(editingShop) { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (editingShop == null) s.adminCreateShopBtn else "${s.adminEditShopBtn}: ${editingShop.shopName}")
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = shopName,
                    onValueChange = { shopName = it; errorMsg = null },
                    label = { Text(s.adminShopNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("form_shop_name_input")
                )
                OutlinedTextField(
                    value = ownerName,
                    onValueChange = { ownerName = it; errorMsg = null },
                    label = { Text(s.adminOwnerNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("form_shop_owner_input")
                )
                OutlinedTextField(
                    value = ownerPhone,
                    onValueChange = { ownerPhone = it },
                    label = { Text(s.adminOwnerPhoneLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = loginEmail,
                    onValueChange = { loginEmail = it; errorMsg = null },
                    label = { Text(s.adminAssignGmailLabel) },
                    placeholder = { Text("shopkeeper@gmail.com") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("form_shop_email_input")
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; errorMsg = null },
                    label = {
                        Text(if (editingShop == null) s.adminAssignPasswordLabel else s.adminAssignNewPasswordOpt)
                    },
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = s.portalPasswordLabel
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("form_shop_password_input")
                )

                Text(
                    text = s.adminPackageLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 4.dp)
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ShopSubscriptionPlan.entries.forEach { plan ->
                        FilterChip(
                            selected = selectedPlan == plan,
                            onClick = {
                                selectedPlan = plan
                                if (editingShop != null && editingShop.subscriptionPlan != plan.name) {
                                    renewPackage = true
                                }
                            },
                            label = { Text(s.subscriptionPlanLabel(plan)) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("form_plan_${plan.name.lowercase()}")
                        )
                    }
                }
                if (editingShop != null && selectedPlan != ShopSubscriptionPlan.LIFETIME) {
                    val existingInfo = remember(editingShop) { editingShop.evaluateSubscription() }
                    if (existingInfo.expiresAt > 0L && editingShop.subscriptionPlan == selectedPlan.name) {
                        Text(
                            text = "${s.pkgExpiresOnLabel}: ${FormatUtils.formatDate(existingInfo.expiresAt)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = renewPackage,
                            onCheckedChange = { renewPackage = it }
                        )
                        Text(
                            text = s.adminRenewPackageLabel,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }

                OutlinedTextField(
                    value = currency,
                    onValueChange = { currency = it },
                    label = { Text(s.currencySymbolLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text(s.adminNotesLabel) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!errorMsg.isNullOrBlank()) {
                    Text(
                        text = errorMsg!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        shopName,
                        ownerName,
                        ownerPhone,
                        loginEmail,
                        password,
                        currency,
                        notes,
                        selectedPlan,
                        renewPackage
                    ) { err ->
                        errorMsg = err
                    }
                },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("form_shop_save_button")
            ) {
                Text(s.save)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.minimumInteractiveComponentSize()) {
                Text(s.cancel)
            }
        }
    )
}

@Composable
private fun AdminSecurityDialog(
    currentAdminEmail: String,
    onDismiss: () -> Unit,
    onSubmit: (currentPass: String, newEmail: String, newPass: String, onError: (String) -> Unit) -> Unit
) {
    val s = LocalAppStrings.current
    var currentPass by remember { mutableStateOf("") }
    var newEmail by remember(currentAdminEmail) { mutableStateOf(currentAdminEmail) }
    var newPass by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
        title = { Text(s.adminSecuritySettings) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = currentPass,
                    onValueChange = { currentPass = it; errorMsg = null },
                    label = { Text("Current Password *") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newEmail,
                    onValueChange = {},
                    readOnly = true,
                    enabled = false,
                    label = { Text(s.portalEmailLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newPass,
                    onValueChange = { newPass = it; errorMsg = null },
                    label = { Text(s.adminAssignNewPasswordOpt) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (!errorMsg.isNullOrBlank()) {
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSubmit(currentPass, newEmail, newPass) { err -> errorMsg = err }
                },
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(s.update)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.minimumInteractiveComponentSize()) {
                Text(s.cancel)
            }
        }
    )
}
