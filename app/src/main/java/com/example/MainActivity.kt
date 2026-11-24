package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai.configureAppCheck
import com.example.auth.authStateFlow
import com.example.auth.signOutGoogle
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
            }.collectAsStateWithLifecycle(initialValue = if (firebaseConfigured) runCatching { Firebase.auth.currentUser }.getOrNull() else null)
            var offlineLocalUnlocked by remember { mutableStateOf(false) }

            val activeStrings = remember(rootSettings.language) { stringsFor(rootSettings.language) }
            val layoutDir = if (rootSettings.language == AppLanguage.URDU) LayoutDirection.Rtl else LayoutDirection.Ltr

            CompositionLocalProvider(
                LocalAppStrings provides activeStrings,
                LocalLayoutDirection provides layoutDir
            ) {
                val user = firebaseUser
                if (user == null && (!offlineLocalUnlocked || firebaseConfigured)) {
                    ElectroPosTheme(themeMode = rootSettings.themeMode) {
                        GoogleAuthScreen(
                            currentLanguage = rootSettings.language,
                            onSelectLanguage = { lang ->
                                rootScope.launch { app.preferences.setLanguage(lang) }
                            },
                            isFirebaseConfigured = firebaseConfigured,
                            onContinueOfflineLocal = { offlineLocalUnlocked = true },
                            onAuthSuccess = {}
                        )
                    }
                } else {
                    val uid = user?.uid ?: ""
                    val email = user?.email ?: if (firebaseConfigured) "" else activeStrings.offlineMode
                    key(uid) {
                        val viewModel: ElectroPosViewModel = viewModel(
                            key = uid.ifBlank { "offline_owner" },
                            factory = ElectroPosViewModel.Factory(app, uid, email)
                        )
                        val state by viewModel.uiState.collectAsStateWithLifecycle()
                        val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
                        val cashReceipt by viewModel.lastCashSaleReceipt.collectAsStateWithLifecycle()
                        val agreement by viewModel.lastInstallmentAgreement.collectAsStateWithLifecycle()
                        val instReceipt by viewModel.lastInstallmentReceipt.collectAsStateWithLifecycle()

                        val snackbarHostState = remember { SnackbarHostState() }
                        LaunchedEffect(Unit) {
                            viewModel.snackbarMessage.collect { msg ->
                                snackbarHostState.showSnackbar(msg, duration = SnackbarDuration.Short)
                            }
                        }

                        ElectroPosTheme(themeMode = state.settings.themeMode) {
                            val activeUser = state.activeUser
                            if (activeUser == null) {
                                Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { innerPadding ->
                                    Box(Modifier.padding(innerPadding)) {
                                        AuthPinScreen(
                                            users = state.users,
                                            businessName = state.settings.businessName,
                                            isOnline = state.isOnline,
                                            currentLanguage = state.settings.language,
                                            onSelectLanguage = { viewModel.setLanguage(it) },
                                            onLogin = { owner, pin, cb -> viewModel.loginWithPin(owner, pin, cb) }
                                        )
                                    }
                                }
                            } else {
                                MainAppShell(
                                    viewModel = viewModel,
                                    state = state,
                                    metrics = metrics,
                                    snackbarHostState = snackbarHostState,
                                    isFirebaseConfigured = firebaseConfigured,
                                    onExitOfflineLocal = { offlineLocalUnlocked = false }
                                )
                            }

                            cashReceipt?.let { (sale, items) ->
                                CashReceiptDialog(
                                    settings = state.settings,
                                    sale = sale,
                                    items = items,
                                    onNotify = { viewModel.emitMessage(it) },
                                    onDismiss = { viewModel.clearLastCashReceipt() }
                                )
                            }

                            agreement?.let { (contract, schedules) ->
                                InstallmentAgreementDialog(
                                    settings = state.settings,
                                    contract = contract,
                                    schedules = schedules,
                                    onDismiss = { viewModel.clearLastAgreement() }
                                )
                            }

                            instReceipt?.let { (contract, payment) ->
                                InstallmentPaymentReceiptDialog(
                                    settings = state.settings,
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

@Composable
private fun MainAppShell(
    viewModel: ElectroPosViewModel,
    state: com.example.ui.PosMainState,
    metrics: com.example.ui.DashboardMetrics,
    snackbarHostState: SnackbarHostState,
    isFirebaseConfigured: Boolean,
    onExitOfflineLocal: () -> Unit
) {
    val s = LocalAppStrings.current
    val navController = rememberNavController()
    val scope = rememberCoroutineScope()
    val credentialManager = remember(navController.context) { CredentialManager.create(navController.context) }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppRoutes.DASHBOARD
    var preselectedInstallmentProductId by remember { mutableStateOf<Long?>(null) }
    var installmentLaunchKey by remember { mutableIntStateOf(0) }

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
                    PosTopBar(
                        title = screenTitle,
                        activeUser = state.activeUser,
                        isOnline = state.isOnline,
                        pendingSyncCount = state.pendingSyncCount,
                        onSyncClick = { viewModel.triggerSync() },
                        onLogoutClick = { viewModel.logout() },
                        navigationIcon = if (!isPrimaryTab) {
                            {
                                IconButton(onClick = { navController.popBackStack() }) {
                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.navigateBack)
                                }
                            }
                        } else null
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar {
                            primaryTabs.forEach { tab ->
                                NavigationBarItem(
                                    selected = currentRoute == tab.route,
                                    onClick = { navigateTo(tab.route) },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag("nav_${tab.route}")
                                )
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
                            onSelectPeriod = { viewModel.setDashboardPeriod(it) },
                            onNavigateRoute = { navigateTo(it) },
                            onLoadSampleCatalog = { viewModel.loadSampleCatalog() }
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
                            onSelectLanguage = { viewModel.setLanguage(it) },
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
                            onLanguageChange = { viewModel.setLanguage(it) },
                            onSaveProfile = { n, t, p, a, c, terms -> viewModel.updateBusinessProfile(n, t, p, a, c, terms) },
                            onSetPrinter = { w, mac, name -> viewModel.setPrinterConfig(w, mac, name) },
                            onSaveSyncConfig = { url, tok, auto -> viewModel.setSyncConfig(url, tok, auto) },
                            onTriggerSync = { viewModel.triggerSync() },
                            onPullFromCloud = { viewModel.pullFromCloud() },
                            onSignOutGoogle = {
                                if (isFirebaseConfigured) {
                                    signOutGoogle(credentialManager, scope)
                                } else {
                                    onExitOfflineLocal()
                                }
                            },
                            onUpdateOwnerPin = { pin -> viewModel.updateOwnerPin(pin) },
                            onLoadSampleCatalog = { viewModel.loadSampleCatalog() },
                            onExportBackup = { uri -> viewModel.exportBackup(navController.context, uri) },
                            onImportBackup = { uri -> viewModel.importBackup(navController.context, uri) }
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
}
