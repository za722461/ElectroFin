package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.admin.AdminViewModel
import com.example.admin.PortalSession
import com.example.admin.ShopAccountEntity
import com.example.admin.ShopSubscriptionInfo
import com.example.admin.SubscriptionAlertState
import com.example.admin.evaluateSubscription
import com.example.ai.configureAppCheck
import com.example.auth.authStateFlow
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.BusinessSettings
import com.example.ui.ElectroPosViewModel
import com.example.ui.components.PosTopBar
import com.example.ui.dialogs.CashReceiptDialog
import com.example.ui.dialogs.InstallmentAgreementDialog
import com.example.ui.dialogs.InstallmentPaymentReceiptDialog
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.*
import com.example.ui.theme.ElectroPosTheme
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.util.FormatUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

object AppRoutes {
    const val DASHBOARD = "dashboard"
    const val POS = "pos"
    const val PRODUCTS = "products"
    const val INSTALLMENTS = "installments"
    const val MORE = "more"
    const val INVENTORY = "inventory"
    const val PURCHASES = "purchases"
    const val CUSTOMERS = "customers"
    const val SUPPLIERS = "suppliers"
    const val EXPENSES = "expenses"
    const val CASHBOOK = "cashbook"
    const val REPORTS = "reports"
    const val RETURNS = "returns"
    const val SETTINGS = "settings"
    const val AI_ASSISTANT = "ai_assistant"
}

private data class NavTabItem(
    val route: String,
    val label: String,
    val icon: ImageVector
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        val app = application as ElectroPosApp
        setContent {
            val rootSettings by app.preferences.settingsFlow
                .collectAsStateWithLifecycle(initialValue = BusinessSettings())
            val rootScope = rememberCoroutineScope()
            val firebaseConfigured = app.isFirebaseConfigured
            val firebaseUser by remember(firebaseConfigured) {
                if (firebaseConfigured) Firebase.auth.authStateFlow() else kotlinx.coroutines.flow.flowOf(null)
            }.collectAsStateWithLifecycle(
                initialValue = if (firebaseConfigured) runCatching { Firebase.auth.currentUser }.getOrNull() else null
            )

            val adminViewModel: AdminViewModel = viewModel()
            val portalSession by adminViewModel.portalSession.collectAsStateWithLifecycle()
            val adminUiState by adminViewModel.uiState.collectAsStateWithLifecycle()

            val activeStrings = remember(rootSettings.language) { stringsFor(rootSettings.language) }
            val layoutDir = if (rootSettings.language == AppLanguage.URDU) LayoutDirection.Rtl else LayoutDirection.Ltr

            val uid = firebaseUser?.uid ?: ""
            val googleEmail = firebaseUser?.email ?: ""

            CompositionLocalProvider(
                LocalAppStrings provides activeStrings,
                LocalLayoutDirection provides layoutDir
            ) {
                when (val session = portalSession) {
                    is PortalSession.LoggedOut -> {
                        ElectroPosTheme(themeMode = rootSettings.themeMode) {
                            PortalAuthScreen(
                                uiState = adminUiState,
                                currentLanguage = rootSettings.language,
                                onSelectLanguage = { lang ->
                                    rootScope.launch { app.preferences.setLanguage(lang) }
                                },
                                isFirebaseConfigured = firebaseConfigured,
                                onLogin = { email, password, onError, onRequireDev ->
                                    adminViewModel.loginWithEmailPassword(
                                        email = email,
                                        password = password,
                                        onError = onError,
                                        onRequireDeveloperVerification = onRequireDev
                                    )
                                },
                                onSetupAdmin = { email, password, confirm, onError ->
                                    adminViewModel.setupSuperAdmin(email, password, confirm, onError)
                                },
                                onVerifyDeveloperAdmin = { cloudUid, gEmail, newPass, confirmPass, onNeedPass, onOk, onErr ->
                                    adminViewModel.verifyAndOpenDeveloperAdmin(
                                        uid = cloudUid,
                                        googleEmail = gEmail,
                                        newPassword = newPass,
                                        confirmPassword = confirmPass,
                                        onNeedPasswordSetup = onNeedPass,
                                        onSuccess = onOk,
                                        onError = onErr
                                    )
                                }
                            )
                        }
                    }

                    is PortalSession.SuperAdmin -> {
                        ElectroPosTheme(themeMode = rootSettings.themeMode) {
                            AdminPanelScreen(
                                uiState = adminUiState,
                                adminMessages = adminViewModel.adminMessages,
                                currentLanguage = rootSettings.language,
                                onSelectLanguage = { lang ->
                                    rootScope.launch { app.preferences.setLanguage(lang) }
                                },
                                isFirebaseConfigured = firebaseConfigured,
                                firebaseUid = uid,
                                googleEmail = googleEmail,
                                onCreateOrUpdateShop = { editing, name, owner, phone, email, pass, curr, notes, plan, renewPkg, onOk, onErr ->
                                    adminViewModel.createOrUpdateShop(
                                        editingShop = editing,
                                        shopName = name,
                                        ownerName = owner,
                                        ownerPhone = phone,
                                        loginEmail = email,
                                        rawPassword = pass,
                                        currencySymbol = curr,
                                        notes = notes,
                                        subscriptionPlan = plan,
                                        renewPackage = renewPkg,
                                        onSuccess = onOk,
                                        onError = onErr
                                    )
                                },
                                onToggleShopActive = { adminViewModel.toggleShopActive(it) },
                                onRenewShop = { adminViewModel.renewShopPackage(it) },
                                onDeleteShop = { adminViewModel.deleteShop(it) },
                                onResetShopPassword = { shop, newPw, onOk, onErr ->
                                    adminViewModel.resetShopPassword(shop, newPw, onOk, onErr)
                                },
                                onLoadShopCollection = { shop, col ->
                                    adminViewModel.loadShopCollectionRecords(shop, col)
                                },
                                onDeleteShopRecord = { shop, col, uuid ->
                                    adminViewModel.deleteShopRecord(shop, col, uuid)
                                },
                                onClearShopCollection = { shop, col ->
                                    adminViewModel.clearShopCollection(shop, col)
                                },
                                onEnterShopAsAdmin = { adminViewModel.enterShopAsAdmin(it) },
                                onUpdateAdminCredentials = { curPass, newEmail, newPass, onOk, onErr ->
                                    adminViewModel.updateAdminCredentials(curPass, newEmail, newPass, onOk, onErr)
                                },
                                onSyncAllShopsToCloud = { adminViewModel.syncAllShopsToCloud(it) },
                                onRestoreAllShopsFromCloud = { adminViewModel.restoreAllShopsFromCloud(it) },
                                onCloudConnected = { adminViewModel.onCloudConnected() },
                                onLogout = { adminViewModel.logoutToLoginScreen() }
                            )
                        }
                    }

                    is PortalSession.ShopSession -> {
                        val shop = session.shop
                        val isAdminImpersonating = session.isAdminImpersonating
                        key(shop.shopId) {
                            val viewModel: ElectroPosViewModel = viewModel(
                                key = "shop_${shop.shopId}",
                                factory = ElectroPosViewModel.Factory(
                                    app = app,
                                    shop = shop,
                                    firebaseUid = uid,
                                    googleEmail = googleEmail,
                                    autoUnlockOwner = true
                                )
                            )
                            LaunchedEffect(shop.shopId, isAdminImpersonating) {
                                viewModel.unlockDefaultOwnerIfNeeded()
                            }
                            LaunchedEffect(uid, googleEmail) {
                                viewModel.updateCloudSession(uid, googleEmail)
                            }

                            val state by viewModel.uiState.collectAsStateWithLifecycle()
                            val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
                            val cashReceipt by viewModel.lastCashSaleReceipt.collectAsStateWithLifecycle()
                            val agreement by viewModel.lastInstallmentAgreement.collectAsStateWithLifecycle()
                            val instReceipt by viewModel.lastInstallmentReceipt.collectAsStateWithLifecycle()

                            val snackbarHostState = remember { SnackbarHostState() }
                            LaunchedEffect(shop.shopId) {
                                viewModel.snackbarMessage.collect { msg ->
                                    snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
                                }
                            }

                            val syncedLanguageSettings = remember(state.settings, rootSettings.language) {
                                state.settings.copy(language = rootSettings.language)
                            }
                            val onLanguageChangeGlobal: (AppLanguage) -> Unit = { lang ->
                                rootScope.launch { app.preferences.setLanguage(lang) }
                                viewModel.setLanguage(lang)
                            }

                            val subInfo = remember(shop.shopId, shop.subscriptionPlan, shop.planExpiresAt, shop.planStartedAt) {
                                shop.evaluateSubscription()
                            }
                            var showExpiryWarningDialog by remember(shop.shopId, subInfo.shouldWarnBeforeExpiry) {
                                mutableStateOf(!isAdminImpersonating && subInfo.shouldWarnBeforeExpiry)
                            }

                            ElectroPosTheme(themeMode = state.settings.themeMode) {
                                val activeUser = state.activeUser
                                if (!isAdminImpersonating && !shop.isActive) {
                                    ShopSuspendedLockScreen(
                                        shop = shop,
                                        onSignOut = { adminViewModel.logoutToLoginScreen() }
                                    )
                                } else if (!isAdminImpersonating && subInfo.isExpired) {
                                    PackageExpiredLockScreen(
                                        shop = shop,
                                        subInfo = subInfo,
                                        onSignOut = { adminViewModel.logoutToLoginScreen() }
                                    )
                                } else if (activeUser == null) {
                                    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { innerPadding ->
                                        Box(Modifier.padding(innerPadding)) {
                                            AuthPinScreen(
                                                users = state.users,
                                                businessName = state.settings.businessName,
                                                isOnline = state.isOnline,
                                                currentLanguage = rootSettings.language,
                                                onSelectLanguage = onLanguageChangeGlobal,
                                                onLogin = { owner, pin, cb -> viewModel.loginWithPin(owner, pin, cb) }
                                            )
                                        }
                                    }
                                } else {
                                    MainAppShell(
                                        viewModel = viewModel,
                                        state = state.copy(settings = syncedLanguageSettings),
                                        metrics = metrics,
                                        snackbarHostState = snackbarHostState,
                                        isFirebaseConfigured = firebaseConfigured,
                                        shop = shop,
                                        subInfo = subInfo,
                                        isAdminImpersonating = isAdminImpersonating,
                                        onLanguageChangeGlobal = onLanguageChangeGlobal,
                                        onBackToAdmin = { adminViewModel.exitImpersonationToAdmin() },
                                        onSignOutShop = { adminViewModel.logoutToLoginScreen() }
                                    )
                                }

                                if (showExpiryWarningDialog && !isAdminImpersonating && subInfo.shouldWarnBeforeExpiry) {
                                    val s = LocalAppStrings.current
                                    val daysLeft = subInfo.daysRemaining ?: 1L
                                    AlertDialog(
                                        onDismissRequest = { showExpiryWarningDialog = false },
                                        icon = {
                                            Icon(
                                                imageVector = Icons.Filled.WarningAmber,
                                                contentDescription = s.pkgExpiringSoonBannerTitle,
                                                tint = WarningAmber
                                            )
                                        },
                                        title = { Text(s.pkgExpiringSoonBannerTitle, fontWeight = FontWeight.Bold) },
                                        text = {
                                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(
                                                    text = "${s.subscriptionPlanLabel(subInfo.plan)} — $daysLeft ${s.pkgDaysLeftSuffix}",
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = WarningAmber,
                                                    fontWeight = FontWeight.Bold
                                                )
                                                Text(
                                                    text = "${s.pkgExpiresOnLabel}: ${FormatUtils.formatDate(subInfo.expiresAt)}",
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = s.pkgContactAdminToRenew,
                                                    style = MaterialTheme.typography.bodyMedium
                                                )
                                            }
                                        },
                                        confirmButton = {
                                            Button(
                                                onClick = { showExpiryWarningDialog = false },
                                                modifier = Modifier
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("package_expiry_alert_ack_btn")
                                            ) {
                                                Text(s.pkgGotItBtn)
                                            }
                                        },
                                        modifier = Modifier.testTag("package_expiry_alert_dialog")
                                    )
                                }

                                cashReceipt?.let { (sale, items) ->
                                    CashReceiptDialog(
                                        settings = syncedLanguageSettings,
                                        sale = sale,
                                        items = items,
                                        onNotify = { viewModel.emitMessage(it) },
                                        onDismiss = { viewModel.clearLastCashReceipt() }
                                    )
                                }

                                agreement?.let { (contract, schedules) ->
                                    InstallmentAgreementDialog(
                                        settings = syncedLanguageSettings,
                                        contract = contract,
                                        schedules = schedules,
                                        onDismiss = { viewModel.clearLastAgreement() }
                                    )
                                }

                                instReceipt?.let { (contract, payment) ->
                                    InstallmentPaymentReceiptDialog(
                                        settings = syncedLanguageSettings,
                                        contract = contract,
                                        payment = payment,
                                        onNotify = { viewModel.emitMessage(it) },
                                        onDismiss = { viewModel.clearLastInstallmentReceipt() }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MainAppShell(
    viewModel: ElectroPosViewModel,
    state: com.example.ui.PosMainState,
    metrics: com.example.ui.DashboardMetrics,
    snackbarHostState: SnackbarHostState,
    isFirebaseConfigured: Boolean,
    shop: ShopAccountEntity,
    subInfo: ShopSubscriptionInfo,
    isAdminImpersonating: Boolean,
    onLanguageChangeGlobal: (AppLanguage) -> Unit,
    onBackToAdmin: () -> Unit,
    onSignOutShop: () -> Unit
) {
    val s = LocalAppStrings.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppRoutes.DASHBOARD
    var preselectedInstallmentProductId by remember { mutableStateOf<Long?>(null) }
    var installmentLaunchKey by remember { mutableIntStateOf(0) }
    var showSessionOptionsDialog by remember { mutableStateOf(false) }
    var showManualOpenDayDialog by remember { mutableStateOf(false) }
    var showCloseDayDialog by remember { mutableStateOf(false) }
    var closeDayThenLogout by remember { mutableStateOf(false) }
    var showDayHistoryDialog by remember { mutableStateOf(false) }
    var settingsOpenCloudTabKey by remember { mutableIntStateOf(0) }

    fun requestShopSignOut() {
        if (isAdminImpersonating) {
            onBackToAdmin()
        } else if (metrics.isDayOpen) {
            closeDayThenLogout = true
            showCloseDayDialog = true
        } else {
            onSignOutShop()
        }
    }

    val primaryTabs = remember(s) {
        listOf(
            NavTabItem(AppRoutes.DASHBOARD, s.navDashboard, Icons.Filled.Dashboard),
            NavTabItem(AppRoutes.POS, s.navPos, Icons.Filled.PointOfSale),
            NavTabItem(AppRoutes.PRODUCTS, s.navProducts, Icons.Filled.Devices),
            NavTabItem(AppRoutes.INSTALLMENTS, s.navInstallments, Icons.Filled.CalendarMonth),
            NavTabItem(AppRoutes.MORE, s.navMore, Icons.Filled.Apps)
        )
    }

    val isPrimaryTab = primaryTabs.any { it.route == currentRoute }
    val screenTitle = when (currentRoute) {
        AppRoutes.DASHBOARD -> state.settings.businessName
        AppRoutes.POS -> s.titlePos
        AppRoutes.PRODUCTS -> s.titleProducts
        AppRoutes.INSTALLMENTS -> s.titleInstallments
        AppRoutes.MORE -> s.titleMore
        AppRoutes.INVENTORY -> s.titleInventory
        AppRoutes.PURCHASES -> s.titlePurchases
        AppRoutes.CUSTOMERS -> s.titleCustomers
        AppRoutes.SUPPLIERS -> s.titleSuppliers
        AppRoutes.EXPENSES -> s.titleExpenses
        AppRoutes.CASHBOOK -> s.titleCashbook
        AppRoutes.REPORTS -> s.titleReports
        AppRoutes.RETURNS -> s.titleReturns
        AppRoutes.SETTINGS -> s.titleSettings
        AppRoutes.AI_ASSISTANT -> s.titleAiAssistant
        else -> "ElectroPOS"
    }

    fun navigateTo(route: String) {
        if (route == AppRoutes.INSTALLMENTS && currentRoute != AppRoutes.POS) {
            preselectedInstallmentProductId = null
        }
        navController.navigate(route) {
            popUpTo(AppRoutes.DASHBOARD) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp
        Row(modifier = Modifier.fillMaxSize()) {
            if (useRail) {
                NavigationRail(
                    modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.Start))
                ) {
                    primaryTabs.forEach { tab ->
                        NavigationRailItem(
                            selected = currentRoute == tab.route,
                            onClick = { navigateTo(tab.route) },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                            modifier = Modifier.testTag("nav_${tab.route}")
                        )
                    }
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        PosTopBar(
                            title = screenTitle,
                            activeUser = state.activeUser,
                            isOnline = state.isOnline,
                            pendingSyncCount = state.pendingSyncCount,
                            onSyncClick = {
                                val hasNode = state.settings.syncServerUrl.isNotBlank()
                                if (!hasNode && state.firebaseUid.isBlank() && isFirebaseConfigured && !isAdminImpersonating) {
                                    settingsOpenCloudTabKey++
                                    navigateTo(AppRoutes.SETTINGS)
                                } else {
                                    viewModel.triggerSync()
                                }
                            },
                            onLogoutClick = { showSessionOptionsDialog = true },
                            navigationIcon = if (!isPrimaryTab) {
                                {
                                    IconButton(onClick = { navController.popBackStack() }) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.navigateBack)
                                    }
                                }
                            } else null
                        )
                        if (isAdminImpersonating) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AdminPanelSettings,
                                            contentDescription = s.adminModeBannerPrefix,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "${s.adminModeBannerPrefix}: ${shop.shopName}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = onBackToAdmin,
                                        modifier = Modifier
                                            .height(48.dp)
                                            .testTag("admin_back_to_panel_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = s.adminBackToPanelBtn,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(Modifier.width(4.dp))
                                        Text(s.adminBackToPanelBtn)
                                    }
                                }
                            }
                        }
                        if (!isAdminImpersonating && subInfo.shouldWarnBeforeExpiry) {
                            Surface(
                                color = WarningAmberContainer,
                                contentColor = WarningAmber,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("package_expiry_warning_banner")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.WarningAmber,
                                        contentDescription = s.pkgExpiringSoonBannerTitle,
                                        tint = WarningAmber,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${s.pkgExpiringSoonBannerTitle}: ${subInfo.daysRemaining ?: 1} ${s.pkgDaysLeftSuffix}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = WarningAmber
                                        )
                                        Text(
                                            text = "${s.subscriptionPlanLabel(subInfo.plan)} • ${s.pkgExpiresOnLabel}: ${FormatUtils.formatDate(subInfo.expiresAt)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = WarningAmber
                                        )
                                    }
                                }
                            }
                        }
                    }
                },
                bottomBar = {
                    if (!useRail) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 0.dp
                            ) {
                                primaryTabs.forEach { tab ->
                                    NavigationBarItem(
                                        selected = currentRoute == tab.route,
                                        onClick = { navigateTo(tab.route) },
                                        icon = { Icon(tab.icon, contentDescription = tab.label) },
                                        label = {
                                            Text(
                                                text = tab.label,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag("nav_${tab.route}")
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = AppRoutes.DASHBOARD,
                    modifier = Modifier.fillMaxSize().padding(innerPadding)
                ) {
                    composable(AppRoutes.DASHBOARD) {
                        DashboardScreen(
                            metrics = metrics,
                            period = state.dashboardPeriod,
                            currencySymbol = state.settings.currencySymbol,
                            activeUser = state.activeUser,
                            subscriptionInfo = subInfo,
                            onSelectPeriod = { viewModel.setDashboardPeriod(it) },
                            onNavigateRoute = { navigateTo(it) },
                            onLoadSampleCatalog = { viewModel.loadSampleCatalog() },
                            onOpenDayClick = { showManualOpenDayDialog = true },
                            onCloseDayClick = {
                                closeDayThenLogout = false
                                showCloseDayDialog = true
                            },
                            onOpenDayHistory = { showDayHistoryDialog = true }
                        )
                    }
                    composable(AppRoutes.POS) {
                        PosSaleScreen(
                            products = state.products,
                            customers = state.customers,
                            cart = state.cart,
                            currencySymbol = state.settings.currencySymbol,
                            activeUser = state.activeUser,
                            onAddToCart = { viewModel.addToCart(it) },
                            onQuickCodeAdd = { viewModel.addProductByBarcodeOrImei(it) },
                            onUpdateQty = { id, q -> viewModel.updateCartItemQuantity(id, q) },
                            onUpdateUnitPrice = { id, p -> viewModel.updateCartItemPrice(id, p) },
                            onClearCart = { viewModel.clearCart() },
                            onCompleteCashSale = { cust, name, phone, father, cnic, addr, disc, paid, method, itemSerials ->
                                viewModel.completeCashSale(cust, name, phone, disc, paid, method, father, cnic, addr, itemSerials)
                            },
                            onLaunchInstallmentSale = { product ->
                                preselectedInstallmentProductId = product.id
                                installmentLaunchKey++
                                navController.navigate(AppRoutes.INSTALLMENTS) {
                                    popUpTo(AppRoutes.DASHBOARD) { saveState = true }
                                    launchSingleTop = true
                                }
                            },
                            onLoadSampleCatalog = { viewModel.loadSampleCatalog() }
                        )
                    }
                    composable(AppRoutes.PRODUCTS) {
                        ProductsScreen(
                            products = state.products,
                            currencySymbol = state.settings.currencySymbol,
                            activeUser = state.activeUser,
                            onSaveProduct = { prod, done -> viewModel.saveProduct(prod, done) },
                            onDeleteProduct = { viewModel.deleteProduct(it) },
                            onSellOnCash = { product ->
                                viewModel.addToCart(product)
                                navigateTo(AppRoutes.POS)
                            },
                            onSellOnInstallment = { product ->
                                preselectedInstallmentProductId = product.id
                                installmentLaunchKey++
                                navController.navigate(AppRoutes.INSTALLMENTS) {
                                    popUpTo(AppRoutes.DASHBOARD) { saveState = true }
                                    launchSingleTop = true
                                }
                            },
                            onLoadSampleCatalog = { viewModel.loadSampleCatalog() }
                        )
                    }
                    composable(AppRoutes.INSTALLMENTS) {
                        InstallmentsScreen(
                            contracts = state.contracts,
                            schedules = state.schedules,
                            payments = state.installmentPayments,
                            products = state.products,
                            customers = state.customers,
                            preselectedProductId = preselectedInstallmentProductId,
                            installmentLaunchKey = installmentLaunchKey,
                            currencySymbol = state.settings.currencySymbol,
                            onCreateInstallmentPlan = { input, done ->
                                preselectedInstallmentProductId = null
                                viewModel.createInstallmentSale(input, done)
                            },
                            onCollectPayment = { contract, amt, late, method, notes ->
                                viewModel.collectInstallmentPayment(contract, amt, late, method, notes)
                            },
                            onViewAgreement = { viewModel.showInstallmentAgreement(it) }
                        )
                    }
                    composable(AppRoutes.MORE) {
                        MoreHubScreen(
                            currentLanguage = state.settings.language,
                            onSelectLanguage = onLanguageChangeGlobal,
                            onNavigateRoute = { navigateTo(it) }
                        )
                    }
                    composable(AppRoutes.INVENTORY) {
                        InventoryScreen(
                            products = state.products,
                            adjustments = state.stockAdjustments,
                            currencySymbol = state.settings.currencySymbol,
                            activeUser = state.activeUser,
                            onAdjustStock = { p, delta, type, reason -> viewModel.adjustStock(p, delta, type, reason) }
                        )
                    }
                    composable(AppRoutes.PURCHASES) {
                        PurchasesScreen(
                            suppliers = state.suppliers,
                            products = state.products,
                            purchases = state.purchases,
                            currencySymbol = state.settings.currencySymbol,
                            onRecordPurchase = { sup, inv, items, paid, method, notes, done ->
                                viewModel.recordPurchase(sup, inv, items, paid, method, notes, done)
                            }
                        )
                    }
                    composable(AppRoutes.CUSTOMERS) {
                        CustomersScreen(
                            customers = state.customers,
                            sales = state.sales,
                            contracts = state.contracts,
                            schedules = state.schedules,
                            currencySymbol = state.settings.currencySymbol,
                            onSaveCustomer = { cust, done -> viewModel.saveCustomer(cust, done) }
                        )
                    }
                    composable(AppRoutes.SUPPLIERS) {
                        SuppliersScreen(
                            suppliers = state.suppliers,
                            supplierPayments = state.supplierPayments,
                            currencySymbol = state.settings.currencySymbol,
                            onSaveSupplier = { sup, done -> viewModel.saveSupplier(sup, done) },
                            onRecordPayment = { sup, amt, method, ref -> viewModel.recordSupplierPayment(sup, amt, method, ref) }
                        )
                    }
                    composable(AppRoutes.EXPENSES) {
                        ExpensesScreen(
                            expenses = state.expenses,
                            currencySymbol = state.settings.currencySymbol,
                            onAddExpense = { cat, amt, desc, method -> viewModel.recordExpense(cat, amt, desc, method) }
                        )
                    }
                    composable(AppRoutes.CASHBOOK) {
                        CashbookScreen(
                            entries = state.cashbook,
                            currencySymbol = state.settings.currencySymbol,
                            onManualEntry = { type, cat, amt, method, desc -> viewModel.recordCashbookManual(type, cat, amt, method, desc) }
                        )
                    }
                    composable(AppRoutes.REPORTS) {
                        ReportsScreen(
                            state = state,
                            settings = state.settings,
                            onNotify = { viewModel.emitMessage(it) }
                        )
                    }
                    composable(AppRoutes.RETURNS) {
                        ReturnsWarrantyScreen(
                            products = state.products,
                            claims = state.returnsWarranty,
                            currencySymbol = state.settings.currencySymbol,
                            onCreateClaim = { prod, inv, cust, type, cond, qty, refund, notes ->
                                viewModel.recordReturnOrWarranty(prod, inv, cust, type, cond, qty, refund, notes)
                            },
                            onUpdateStatus = { claim, st -> viewModel.updateClaimStatus(claim, st) }
                        )
                    }
                    composable(AppRoutes.SETTINGS) {
                        SettingsScreen(
                            settings = state.settings,
                            isOnline = state.isOnline,
                            googleEmail = state.googleEmail,
                            pendingSyncCount = state.pendingSyncCount,
                            lastSyncMessage = state.lastSyncMessage,
                            activeUser = state.activeUser,
                            users = state.users,
                            auditLogs = state.auditLogs,
                            syncHistory = state.syncHistory,
                            onThemeChange = { viewModel.setThemeMode(it) },
                            onLanguageChange = onLanguageChangeGlobal,
                            onSaveProfile = { n, t, p, a, c, terms -> viewModel.updateBusinessProfile(n, t, p, a, c, terms) },
                            onSetPrinter = { w, mac, name -> viewModel.setPrinterConfig(w, mac, name) },
                            onSaveSyncConfig = { url, tok, auto -> viewModel.setSyncConfig(url, tok, auto) },
                            onTriggerSync = { viewModel.triggerSync() },
                            onPullFromCloud = { viewModel.pullFromCloud() },
                            onSignOutGoogle = {
                                requestShopSignOut()
                            },
                            onUpdateOwnerPin = { pin -> viewModel.updateOwnerPin(pin) },
                            onLoadSampleCatalog = { viewModel.loadSampleCatalog() },
                            onExportBackup = { uri -> viewModel.exportBackup(navController.context, uri) },
                            onImportBackup = { uri -> viewModel.importBackup(navController.context, uri) },
                            shopLoginEmail = shop.loginEmail,
                            isAdminImpersonating = isAdminImpersonating,
                            hasGoogleCloudSession = state.firebaseUid.isNotBlank(),
                            isFirebaseConfigured = isFirebaseConfigured,
                            openCloudTabKey = settingsOpenCloudTabKey
                        )
                    }
                    composable(AppRoutes.AI_ASSISTANT) {
                        AiAssistantScreen(
                            state = state,
                            metrics = metrics,
                            isFirebaseConfigured = isFirebaseConfigured
                        )
                    }
                }
            }
        }
    }

    if (showSessionOptionsDialog) {
        AlertDialog(
            onDismissRequest = { showSessionOptionsDialog = false },
            icon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text(shop.shopName) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = shop.loginEmail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isAdminImpersonating) {
                        Button(
                            onClick = {
                                showSessionOptionsDialog = false
                                onBackToAdmin()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("session_dialog_back_to_admin_button")
                        ) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(s.adminBackToPanelBtn)
                        }
                    }
                    FilledTonalButton(
                        onClick = {
                            showSessionOptionsDialog = false
                            viewModel.logout()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("session_dialog_lock_pin_button")
                    ) {
                        Icon(Icons.Filled.Pin, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(s.lockStaffPin)
                    }
                    OutlinedButton(
                        onClick = {
                            showSessionOptionsDialog = false
                            requestShopSignOut()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("session_dialog_sign_out_shop_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(s.signOutShopAccount)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showSessionOptionsDialog = false },
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Text(s.cancel)
                }
            }
        )
    }

    val shouldForceOpenDay = state.isSettingsLoaded && !isAdminImpersonating && !metrics.isDayOpen
    if (shouldForceOpenDay || showManualOpenDayDialog) {
        OpenDayDialog(
            dateKey = metrics.todayDateKey,
            currencySymbol = state.settings.currencySymbol,
            allowDismiss = !shouldForceOpenDay,
            onDismiss = { showManualOpenDayDialog = false },
            onOpenDay = { amount ->
                showManualOpenDayDialog = false
                viewModel.openTodayRegister(amount)
            }
        )
    }

    if (showCloseDayDialog) {
        CloseDayDialog(
            metrics = metrics,
            currencySymbol = state.settings.currencySymbol,
            isLogoutFlow = closeDayThenLogout,
            onDismiss = {
                showCloseDayDialog = false
                closeDayThenLogout = false
            },
            onCloseDay = { counted, onErr ->
                viewModel.closeTodayRegister(
                    countedCash = counted,
                    onSuccess = {
                        val logoutAfter = closeDayThenLogout
                        showCloseDayDialog = false
                        closeDayThenLogout = false
                        if (logoutAfter) onSignOutShop()
                    },
                    onError = onErr
                )
            }
        )
    }

    if (showDayHistoryDialog) {
        DayHistoryDialog(
            history = state.settings.dayHistory,
            currencySymbol = state.settings.currencySymbol,
            onDismiss = { showDayHistoryDialog = false }
        )
    }
}

@Composable
private fun PackageExpiredLockScreen(
    shop: ShopAccountEntity,
    subInfo: ShopSubscriptionInfo,
    onSignOut: () -> Unit
) {
    val s = LocalAppStrings.current
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .testTag("package_expired_lock_card"),
                shape = MaterialTheme.shapes.large
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.LockClock,
                        contentDescription = s.pkgExpiredTitle,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(56.dp)
                    )
                    Text(
                        text = s.pkgExpiredTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = "${shop.shopName} (${s.subscriptionPlanLabel(subInfo.plan)})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (subInfo.expiresAt > 0L) {
                        Text(
                            text = "${s.pkgExpiresOnLabel}: ${FormatUtils.formatDate(subInfo.expiresAt)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = s.pkgExpiredDesc,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onSignOut,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("expired_sign_out_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(s.signOutShopAccount)
                    }
                }
            }
        }
    }
}

@Composable
private fun ShopSuspendedLockScreen(
    shop: ShopAccountEntity,
    onSignOut: () -> Unit
) {
    val s = LocalAppStrings.current
    Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            ElevatedCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 460.dp)
                    .testTag("shop_suspended_lock_card"),
                shape = MaterialTheme.shapes.large
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Block,
                        contentDescription = s.shopSuspendedTitle,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(56.dp)
                    )
                    Text(
                        text = s.shopSuspendedTitle,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                    Text(
                        text = shop.shopName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = s.shopSuspendedDesc,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = onSignOut,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("suspended_sign_out_btn")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(s.signOutShopAccount)
                    }
                }
            }
        }
    }
}
