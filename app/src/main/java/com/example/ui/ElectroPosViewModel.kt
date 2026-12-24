package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.*
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.BusinessDaySession
import com.example.data.preferences.BusinessSettings
import com.example.data.repository.CartItem
import com.example.data.repository.InstallmentPlanInput
import com.example.data.repository.PosRepository
import com.example.data.repository.PurchaseCartItem
import com.example.data.sync.ConnectivityObserver
import com.example.data.sync.SyncManager
import com.example.data.sync.SyncSummary
import com.example.export.BackupRestoreManager
import com.example.ui.theme.ThemeMode
import com.example.util.FormatUtils
import com.example.util.SecurityUtils
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

enum class DashboardPeriod(val label: String, val daysBack: Int) {
    DAILY("Daily", 1),
    WEEKLY("Weekly", 7),
    MONTHLY("Monthly", 30),
    YEARLY("Yearly", 365)
}

data class DashboardMetrics(
    val totalProducts: Int = 0,
    val totalStockQty: Int = 0,
    val lowStockCount: Int = 0,
    val todayTotalSales: Double = 0.0,
    val todayCashSales: Double = 0.0,
    val todayInstallmentSales: Double = 0.0,
    val periodPurchases: Double = 0.0,
    val periodExpenses: Double = 0.0,
    val periodGrossProfit: Double = 0.0,
    val periodNetProfit: Double = 0.0,
    val periodNetLoss: Double = 0.0,
    val totalCustomerReceivables: Double = 0.0,
    val totalSupplierPayables: Double = 0.0,
    val pendingInstallmentsCount: Int = 0,
    val pendingInstallmentsAmount: Double = 0.0,
    val overdueInstallmentsCount: Int = 0,
    val overdueInstallmentsAmount: Double = 0.0,
    val availableCashBalance: Double = 0.0,
    val cashReceivedInPeriod: Double = 0.0,
    val installmentCollectedInPeriod: Double = 0.0,
    val todayDateKey: String = BusinessDaySession.todayDateKey(),
    val isDayOpen: Boolean = false,
    val todayOpeningCash: Double = 0.0,
    val todayCashSalesReceived: Double = 0.0,
    val todayInstallmentDownCash: Double = 0.0,
    val todayInstallmentPaymentsCash: Double = 0.0,
    val todayInstallmentPaymentsTotal: Double = 0.0,
    val todayExpensesCash: Double = 0.0,
    val todayExpensesTotal: Double = 0.0,
    val todaySupplierPayCash: Double = 0.0,
    val todayPurchasePaidCash: Double = 0.0,
    val todayDigitalReceived: Double = 0.0,
    val todayExpectedDrawerCash: Double = 0.0,
    val chartBars: List<ChartBarPoint> = emptyList()
)

data class ChartBarPoint(
    val label: String,
    val salesAmount: Double,
    val expenseAmount: Double
)

data class PosMainState(
    val settings: BusinessSettings = BusinessSettings(),
    val isSettingsLoaded: Boolean = false,
    val isOnline: Boolean = true,
    val firebaseUid: String = "",
    val googleEmail: String = "",
    val pendingSyncCount: Int = 0,
    val lastSyncMessage: String = "",
    val activeUser: UserAccountEntity? = null,
    val users: List<UserAccountEntity> = emptyList(),
    val products: List<ProductEntity> = emptyList(),
    val customers: List<CustomerEntity> = emptyList(),
    val suppliers: List<SupplierEntity> = emptyList(),
    val purchases: List<PurchaseEntity> = emptyList(),
    val supplierPayments: List<SupplierPaymentEntity> = emptyList(),
    val stockAdjustments: List<StockAdjustmentEntity> = emptyList(),
    val sales: List<SaleEntity> = emptyList(),
    val saleItems: List<SaleItemEntity> = emptyList(),
    val contracts: List<InstallmentContractEntity> = emptyList(),
    val schedules: List<InstallmentScheduleEntity> = emptyList(),
    val installmentPayments: List<InstallmentPaymentEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val cashbook: List<CashbookEntryEntity> = emptyList(),
    val returnsWarranty: List<ReturnWarrantyEntity> = emptyList(),
    val auditLogs: List<AuditLogEntity> = emptyList(),
    val syncHistory: List<SyncHistoryEntity> = emptyList(),
    val cart: List<CartItem> = emptyList(),
    val dashboardPeriod: DashboardPeriod = DashboardPeriod.MONTHLY
)

class ElectroPosViewModel(
    private val db: ElectroPosDatabase,
    private val repo: PosRepository,
    private val prefs: AppPreferences,
    private val connectivity: ConnectivityObserver,
    private val syncManager: SyncManager,
    initialFirebaseUid: String = "",
    initialGoogleEmail: String = "",
    private val autoUnlockOwner: Boolean = true
) : ViewModel() {

    private val _cloudSession = MutableStateFlow(initialFirebaseUid to initialGoogleEmail)
    private val _cart = MutableStateFlow<List<CartItem>>(emptyList())
    private val _dashboardPeriod = MutableStateFlow(DashboardPeriod.MONTHLY)
    private val _syncMessage = MutableStateFlow("")
    private val _pendingCount = MutableStateFlow(0)
    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    private val _lastCashSaleReceipt = MutableStateFlow<Pair<SaleEntity, List<SaleItemEntity>>?>(null)
    val lastCashSaleReceipt: StateFlow<Pair<SaleEntity, List<SaleItemEntity>>?> = _lastCashSaleReceipt.asStateFlow()

    private val _lastInstallmentAgreement = MutableStateFlow<Pair<InstallmentContractEntity, List<InstallmentScheduleEntity>>?>(null)
    val lastInstallmentAgreement: StateFlow<Pair<InstallmentContractEntity, List<InstallmentScheduleEntity>>?> = _lastInstallmentAgreement.asStateFlow()

    private val _lastInstallmentReceipt = MutableStateFlow<Pair<InstallmentContractEntity, InstallmentPaymentEntity>?>(null)
    val lastInstallmentReceipt: StateFlow<Pair<InstallmentContractEntity, InstallmentPaymentEntity>?> = _lastInstallmentReceipt.asStateFlow()

    private val _settingsLoaded = MutableStateFlow(false)

    private val coreStreams = combine(
        prefs.settingsFlow.onEach { _settingsLoaded.value = true },
        connectivity.isOnline,
        _pendingCount,
        _syncMessage,
        repo.users
    ) { settings, online, pending, syncMsg, users ->
        CoreInfo(settings, online, pending, syncMsg, users)
    }

    private val catalogStreams = combine(
        repo.products,
        repo.customers,
        repo.suppliers,
        repo.purchases,
        repo.supplierPayments
    ) { products, customers, suppliers, purchases, supPayments ->
        CatalogInfo(products, customers, suppliers, purchases, supPayments)
    }

    private val salesStreams = combine(
        repo.sales,
        repo.saleItems,
        repo.installmentContracts,
        repo.installmentSchedules,
        repo.installmentPayments
    ) { sales, items, contracts, schedules, pay ->
        SalesInfo(sales, items, contracts, schedules, pay)
    }

    private val financeStreams = combine(
        repo.expenses,
        repo.cashbookEntries,
        repo.stockAdjustments,
        repo.returnsWarranty,
        repo.auditLogs
    ) { expenses, cashbook, adjustments, returns, logs ->
        FinanceInfo(expenses, cashbook, adjustments, returns, logs)
    }

    val uiState: StateFlow<PosMainState> = combine(
        coreStreams,
        catalogStreams,
        salesStreams,
        financeStreams,
        combine(repo.syncHistory, _cart, _dashboardPeriod, _cloudSession) { history, cart, period, cloud ->
            UiTuple(history, cart, period, cloud.first, cloud.second)
        }
    ) { core, catalog, salesInfo, finance, ui ->
        val activeUser = core.users.firstOrNull { it.id == core.settings.activeUserId && it.isActive }
        PosMainState(
            settings = core.settings,
            isSettingsLoaded = _settingsLoaded.value,
            isOnline = core.online,
            firebaseUid = ui.uid,
            googleEmail = ui.email,
            pendingSyncCount = core.pending,
            lastSyncMessage = core.syncMsg,
            activeUser = activeUser,
            users = core.users,
            products = catalog.products,
            customers = catalog.customers,
            suppliers = catalog.suppliers,
            purchases = catalog.purchases,
            supplierPayments = catalog.supPayments,
            stockAdjustments = finance.adjustments,
            sales = salesInfo.sales,
            saleItems = salesInfo.saleItems,
            contracts = salesInfo.contracts,
            schedules = salesInfo.schedules,
            installmentPayments = salesInfo.payments,
            expenses = finance.expenses,
            cashbook = finance.cashbook,
            returnsWarranty = finance.returns,
            auditLogs = finance.logs,
            syncHistory = ui.history,
            cart = ui.cart,
            dashboardPeriod = ui.period
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), PosMainState())

    val dashboardMetrics: StateFlow<DashboardMetrics> = uiState.map { computeDashboard(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DashboardMetrics())

    init {
        viewModelScope.launch {
            db.ensureDefaultUsersSeeded()
            if (autoUnlockOwner) {
                val currentSettings = prefs.settingsFlow.first()
                if (currentSettings.activeUserId <= 0L) {
                    db.securityAdminDao().getUsersOnce().firstOrNull { it.isActive }?.let { owner ->
                        prefs.setActiveUserId(owner.id)
                    }
                }
            }
            val uid = _cloudSession.value.first
            val localEmpty = db.productDao().getAllOnce().isEmpty() && db.saleDao().getAllSalesOnce().isEmpty()
            if (localEmpty && uid.isNotBlank() && connectivity.isOnline.value) {
                syncManager.pullFromCloudFirestore(uid)
            }
            refreshPendingSyncCount(autoSync = true)
        }
        viewModelScope.launch {
            connectivity.isOnline.collect { online ->
                val settings = uiState.value.settings
                val uid = _cloudSession.value.first
                if (online && settings.autoSyncEnabled && (uid.isNotBlank() || settings.syncServerUrl.isNotBlank())) {
                    triggerSync(silent = true)
                }
            }
        }
    }

    fun updateCloudSession(uid: String, email: String) {
        val prevUid = _cloudSession.value.first
        _cloudSession.value = uid to email
        if (uid.isNotBlank() && uid != prevUid) {
            refreshPendingSyncCount(autoSync = true)
        }
    }

    private fun refreshPendingSyncCount(autoSync: Boolean = false) {
        viewModelScope.launch {
            _pendingCount.value = syncManager.countPendingItems()
            val settings = uiState.value.settings
            val uid = _cloudSession.value.first
            if (autoSync &&
                _pendingCount.value > 0 &&
                uiState.value.isOnline &&
                settings.autoSyncEnabled &&
                (uid.isNotBlank() || settings.syncServerUrl.isNotBlank())
            ) {
                triggerSync(silent = true)
            }
        }
    }

    fun emitMessage(msg: String) {
        _snackbarMessage.tryEmit(msg)
    }

    fun setDashboardPeriod(period: DashboardPeriod) {
        _dashboardPeriod.value = period
    }

    // --- Authentication ---
    fun loginWithPin(user: UserAccountEntity, pin: String, onResult: (Boolean) -> Unit) {
        if (!user.isActive) {
            emitMessage("This account is disabled.")
            onResult(false)
            return
        }
        val ok = SecurityUtils.verifyPin(pin, user.salt, user.pinHash)
        if (ok) {
            viewModelScope.launch {
                prefs.setActiveUserId(user.id)
                repo.logAudit(user, "LOGIN", "Auth", "${user.fullName} signed in")
                onResult(true)
            }
        } else {
            emitMessage("Invalid PIN for ${user.fullName}")
            onResult(false)
        }
    }

    fun logout() {
        viewModelScope.launch {
            val current = uiState.value.activeUser
            repo.logAudit(current, "LOGOUT", "Auth", "${current?.fullName ?: "User"} signed out")
            prefs.setActiveUserId(-1L)
        }
    }

    fun unlockDefaultOwnerIfNeeded() {
        viewModelScope.launch {
            db.ensureDefaultUsersSeeded()
            val currentSettings = prefs.settingsFlow.first()
            if (currentSettings.activeUserId <= 0L) {
                db.securityAdminDao().getUsersOnce().firstOrNull { it.isActive }?.let { owner ->
                    prefs.setActiveUserId(owner.id)
                }
            }
        }
    }

    // --- Cart & POS ---
    fun addToCart(product: ProductEntity) {
        if (product.stockQty <= 0) {
            emitMessage("${product.name} is out of stock!")
            return
        }
        val current = _cart.value.toMutableList()
        val idx = current.indexOfFirst { it.product.id == product.id }
        if (idx >= 0) {
            val existing = current[idx]
            if (existing.quantity + 1 > product.stockQty) {
                emitMessage("Only ${product.stockQty} units in stock for ${product.name}")
                return
            }
            current[idx] = existing.copy(quantity = existing.quantity + 1)
        } else {
            current.add(CartItem(product = product, quantity = 1, customUnitPrice = product.retailPrice))
        }
        _cart.value = current
    }

    fun addProductByBarcodeOrImei(code: String) {
        val clean = code.trim()
        if (clean.isEmpty()) return
        val match = uiState.value.products.firstOrNull {
            it.barcode.equals(clean, ignoreCase = true) ||
                it.serialOrImei.equals(clean, ignoreCase = true) ||
                it.modelNumber.equals(clean, ignoreCase = true)
        }
        if (match != null) {
            addToCart(match)
            emitMessage("Added ${match.name} to cart")
        } else {
            emitMessage("No product found matching \"$clean\"")
        }
    }

    fun updateCartItemQuantity(productId: Long, newQty: Int) {
        val current = _cart.value.toMutableList()
        val idx = current.indexOfFirst { it.product.id == productId }
        if (idx < 0) return
        if (newQty <= 0) {
            current.removeAt(idx)
        } else {
            val maxStock = current[idx].product.stockQty
            if (newQty > maxStock) {
                emitMessage("Max stock available is $maxStock")
                return
            }
            current[idx] = current[idx].copy(quantity = newQty)
        }
        _cart.value = current
    }

    fun updateCartItemPrice(productId: Long, newPrice: Double) {
        if (newPrice < 0) return
        _cart.value = _cart.value.map {
            if (it.product.id == productId) it.copy(customUnitPrice = newPrice) else it
        }
    }

    fun clearCart() {
        _cart.value = emptyList()
    }

    fun completeCashSale(
        customer: CustomerEntity?,
        customerName: String,
        customerPhone: String,
        discountAmount: Double,
        paidAmount: Double,
        paymentMethod: PaymentMethod,
        customerFatherName: String = "",
        customerCnic: String = "",
        customerAddress: String = "",
        itemSerialOverrides: Map<Long, String> = emptyMap()
    ) {
        val actor = uiState.value.activeUser
        if (discountAmount > 0 && actor?.role?.canApplyDiscounts == false) {
            emitMessage("Permission denied: ${actor.role.displayName} cannot apply discounts.")
            return
        }
        viewModelScope.launch {
            repo.completeCashSale(
                cart = _cart.value,
                customer = customer,
                customerName = customerName,
                customerPhone = customerPhone,
                discountAmount = discountAmount,
                paidAmount = paidAmount,
                paymentMethod = paymentMethod,
                actor = actor,
                customerFatherName = customerFatherName,
                customerCnic = customerCnic,
                customerAddress = customerAddress,
                itemSerialOverrides = itemSerialOverrides
            ).onSuccess { pair ->
                _cart.value = emptyList()
                _lastCashSaleReceipt.value = pair
                refreshPendingSyncCount(autoSync = true)
                emitMessage("Cash sale ${pair.first.invoiceNumber} completed!")
            }.onFailure {
                emitMessage(it.message ?: "Failed to complete cash sale")
            }
        }
    }

    fun clearLastCashReceipt() { _lastCashSaleReceipt.value = null }
    fun showCashReceipt(sale: SaleEntity) {
        viewModelScope.launch {
            val items = repo.getSaleItems(sale.id)
            _lastCashSaleReceipt.value = sale to items
        }
    }

    fun createInstallmentSale(input: InstallmentPlanInput, onSuccess: () -> Unit = {}) {
        val actor = uiState.value.activeUser
        if (actor?.role?.canCreateInstallments == false) {
            emitMessage("Permission denied: ${actor.role.displayName} cannot create installment contracts.")
            return
        }
        viewModelScope.launch {
            repo.createInstallmentSale(input, actor).onSuccess { pair ->
                _cart.value = _cart.value.filterNot { it.product.id == input.product.id }
                _lastInstallmentAgreement.value = pair
                refreshPendingSyncCount(autoSync = true)
                emitMessage("Installment agreement ${pair.first.invoiceNumber} created!")
                onSuccess()
            }.onFailure {
                emitMessage(it.message ?: "Failed to create installment plan")
            }
        }
    }

    fun clearLastAgreement() { _lastInstallmentAgreement.value = null }
    fun showInstallmentAgreement(contract: InstallmentContractEntity) {
        viewModelScope.launch {
            val schedules = repo.getSchedulesForContract(contract.id)
            _lastInstallmentAgreement.value = contract to schedules
        }
    }

    fun collectInstallmentPayment(
        contract: InstallmentContractEntity,
        amountPaid: Double,
        lateFeePaid: Double,
        paymentMethod: PaymentMethod,
        notes: String
    ) {
        val actor = uiState.value.activeUser
        if (actor?.role?.canCollectInstallments == false) {
            emitMessage("Permission denied: ${actor.role.displayName} cannot collect installments.")
            return
        }
        viewModelScope.launch {
            repo.collectInstallmentPayment(contract, amountPaid, lateFeePaid, paymentMethod, notes, actor)
                .onSuccess { payment ->
                    val updatedContract = contract.copy(
                        totalPaidTowardInstallments = contract.totalPaidTowardInstallments + amountPaid
                    )
                    _lastInstallmentReceipt.value = updatedContract to payment
                    refreshPendingSyncCount(autoSync = true)
                    emitMessage("Installment receipt ${payment.receiptNumber} recorded!")
                }
                .onFailure { emitMessage(it.message ?: "Payment failed") }
        }
    }

    fun clearLastInstallmentReceipt() { _lastInstallmentReceipt.value = null }

    // --- Catalog, Inventory & Suppliers ---
    fun saveProduct(product: ProductEntity, onSaved: () -> Unit = {}) {
        val actor = uiState.value.activeUser
        if (actor?.role?.canManageProductsAndPrices == false) {
            emitMessage("Permission denied: cannot modify products.")
            return
        }
        viewModelScope.launch {
            repo.saveProduct(product, actor).onSuccess {
                refreshPendingSyncCount(autoSync = true)
                emitMessage("Product saved: ${product.name}")
                onSaved()
            }.onFailure { emitMessage(it.message ?: "Failed to save product") }
        }
    }

    fun deleteProduct(product: ProductEntity) {
        val actor = uiState.value.activeUser
        if (actor?.role?.canManageProductsAndPrices == false) {
            emitMessage("Permission denied.")
            return
        }
        viewModelScope.launch {
            repo.deleteProduct(product, actor).onSuccess {
                emitMessage("Deleted ${product.name}")
            }
        }
    }

    fun adjustStock(product: ProductEntity, delta: Int, type: StockAdjustmentType, reason: String) {
        val actor = uiState.value.activeUser
        if (actor?.role?.canManageStock == false) {
            emitMessage("Permission denied: cannot adjust stock.")
            return
        }
        viewModelScope.launch {
            repo.adjustStock(product, delta, type, reason, actor).onSuccess {
                refreshPendingSyncCount(autoSync = true)
                emitMessage("Stock updated for ${product.name}")
            }.onFailure { emitMessage(it.message ?: "Stock adjustment failed") }
        }
    }

    fun saveCustomer(customer: CustomerEntity, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repo.saveCustomer(customer, uiState.value.activeUser).onSuccess {
                refreshPendingSyncCount(autoSync = true)
                emitMessage("Customer saved: ${customer.name}")
                onSaved()
            }.onFailure { emitMessage(it.message ?: "Failed to save customer") }
        }
    }

    fun saveSupplier(supplier: SupplierEntity, onSaved: () -> Unit = {}) {
        viewModelScope.launch {
            repo.saveSupplier(supplier, uiState.value.activeUser).onSuccess {
                refreshPendingSyncCount(autoSync = true)
                emitMessage("Supplier saved: ${supplier.name}")
                onSaved()
            }.onFailure { emitMessage(it.message ?: "Failed to save supplier") }
        }
    }

    fun recordPurchase(
        supplier: SupplierEntity,
        invoiceNumber: String,
        items: List<PurchaseCartItem>,
        paidAmount: Double,
        paymentMethod: PaymentMethod,
        notes: String,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repo.recordPurchase(supplier, invoiceNumber, items, paidAmount, paymentMethod, notes, uiState.value.activeUser)
                .onSuccess {
                    refreshPendingSyncCount(autoSync = true)
                    emitMessage("Purchase recorded & stock updated!")
                    onSaved()
                }.onFailure { emitMessage(it.message ?: "Purchase failed") }
        }
    }

    fun recordSupplierPayment(supplier: SupplierEntity, amount: Double, method: PaymentMethod, reference: String) {
        viewModelScope.launch {
            repo.recordSupplierPayment(supplier, amount, method, reference, uiState.value.activeUser)
                .onSuccess {
                    refreshPendingSyncCount(autoSync = true)
                    emitMessage("Supplier payment recorded.")
                }.onFailure { emitMessage(it.message ?: "Failed") }
        }
    }

    fun recordExpense(category: ExpenseCategory, amount: Double, description: String, method: PaymentMethod) {
        val actor = uiState.value.activeUser
        if (actor?.role?.canManageExpenses == false) {
            emitMessage("Permission denied.")
            return
        }
        viewModelScope.launch {
            repo.recordExpense(category, amount, description, method, System.currentTimeMillis(), actor)
                .onSuccess {
                    refreshPendingSyncCount(autoSync = true)
                    emitMessage("Expense recorded in P&L and Cashbook.")
                }.onFailure { emitMessage(it.message ?: "Failed") }
        }
    }

    fun recordCashbookManual(type: CashbookType, category: CashbookCategory, amount: Double, method: PaymentMethod, desc: String) {
        viewModelScope.launch {
            repo.recordCashbookManual(type, category, amount, method, desc, uiState.value.activeUser)
                .onSuccess {
                    refreshPendingSyncCount(autoSync = true)
                    emitMessage("Cashbook ledger updated.")
                }.onFailure { emitMessage(it.message ?: "Failed") }
        }
    }

    fun recordReturnOrWarranty(
        product: ProductEntity,
        invoiceNumber: String,
        customerName: String,
        claimType: ReturnClaimType,
        condition: ReturnCondition,
        quantity: Int,
        refundAmount: Double,
        notes: String
    ) {
        viewModelScope.launch {
            repo.recordReturnOrWarranty(
                product, invoiceNumber, customerName, claimType, condition, quantity, refundAmount, notes,
                uiState.value.activeUser
            ).onSuccess {
                refreshPendingSyncCount(autoSync = true)
                emitMessage("${claimType.label} logged.")
            }.onFailure { emitMessage(it.message ?: "Failed") }
        }
    }

    fun updateClaimStatus(claim: ReturnWarrantyEntity, status: ClaimStatus) {
        viewModelScope.launch {
            repo.updateReturnClaimStatus(claim, status, uiState.value.activeUser)
            emitMessage("Claim updated to ${status.label}")
        }
    }

    // --- Shop Owner Security, Settings, Sync, Backup ---
    fun updateOwnerPin(newPin: String) {
        val owner = uiState.value.activeUser ?: uiState.value.users.firstOrNull() ?: return
        viewModelScope.launch {
            repo.updateOwnerPin(owner, newPin)
                .onSuccess { emitMessage("Shop Owner PIN updated successfully.") }
                .onFailure { emitMessage(it.message ?: "Could not update PIN") }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { prefs.setLanguage(language) }
    }

    fun updateBusinessProfile(name: String, tagline: String, phone: String, address: String, currency: String, terms: String) {
        viewModelScope.launch {
            prefs.updateBusinessProfile(name, tagline, phone, address, currency, terms)
            emitMessage("Business profile & agreement template saved.")
        }
    }

    fun setPrinterConfig(widthMm: Int, mac: String, name: String) {
        viewModelScope.launch {
            prefs.setPrinterConfig(widthMm, mac, name)
            emitMessage("Thermal printer set to $name (${widthMm}mm)")
        }
    }

    fun setSyncConfig(url: String, token: String, autoSync: Boolean) {
        viewModelScope.launch {
            val cleanUrl = url.trim()
            val cleanToken = token.trim()
            prefs.setSyncConfig(cleanUrl, cleanToken, autoSync)
            if (cleanUrl.isNotBlank()) {
                val res = syncManager.syncPendingToServer(
                    isOnline = uiState.value.isOnline,
                    serverUrl = cleanUrl,
                    authToken = cleanToken,
                    shopName = uiState.value.settings.businessName
                )
                _pendingCount.value = res.pendingCount
                _syncMessage.value = res.statusMessage
                emitMessage(res.statusMessage)
            } else {
                emitMessage("Sync endpoint settings saved.")
            }
        }
    }

    fun triggerSync(silent: Boolean = false) {
        viewModelScope.launch {
            val s = uiState.value.settings
            val result: SyncSummary = syncManager.syncPendingToServer(
                isOnline = uiState.value.isOnline,
                serverUrl = s.syncServerUrl,
                authToken = s.syncAuthToken,
                shopName = s.businessName
            )
            _pendingCount.value = result.pendingCount
            _syncMessage.value = result.statusMessage
            if (!silent) emitMessage(result.statusMessage)
        }
    }

    fun pullFromCloud() {
        val s = uiState.value.settings
        if (s.syncServerUrl.isNotBlank()) {
            viewModelScope.launch {
                syncManager.pullFromRestServer(s.syncServerUrl, s.syncAuthToken)
                    .onSuccess { restored ->
                        refreshPendingSyncCount()
                        val msg = if (restored > 0) {
                            "Restored $restored records from Node.js server."
                        } else {
                            "Local data is already up to date with Node.js server."
                        }
                        _syncMessage.value = msg
                        emitMessage(msg)
                    }
                    .onFailure {
                        val msg = it.localizedMessage ?: "Node.js restore failed."
                        _syncMessage.value = msg
                        emitMessage(msg)
                    }
            }
            return
        }
        val uid = _cloudSession.value.first
        if (uid.isBlank()) {
            emitMessage("Add Node.js Server URL below or sign in with Google to restore data.")
            return
        }
        viewModelScope.launch {
            syncManager.pullFromCloudFirestore(uid)
                .onSuccess { restored ->
                    refreshPendingSyncCount()
                    val msg = if (restored > 0) {
                        "Restored $restored records from Cloud Firestore."
                    } else {
                        "Local data is already up to date with Cloud Firestore."
                    }
                    _syncMessage.value = msg
                    emitMessage(msg)
                }
                .onFailure {
                    val msg = it.localizedMessage ?: "Cloud restore failed."
                    _syncMessage.value = msg
                    emitMessage(msg)
                }
        }
    }

    fun loadSampleCatalog() {
        viewModelScope.launch {
            repo.loadSampleElectronicsCatalog(uiState.value.activeUser).onSuccess { count ->
                refreshPendingSyncCount(autoSync = true)
                if (count > 0) emitMessage("Loaded $count sample electronics products.")
                else emitMessage("Catalog already has products.")
            }
        }
    }

    fun openTodayRegister(openingCash: Double) {
        if (openingCash < 0.0) {
            emitMessage("Opening cash cannot be negative.")
            return
        }
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val todayKey = BusinessDaySession.todayDateKey(now)
            val session = BusinessDaySession(
                dateKey = todayKey,
                openingCash = openingCash,
                openedAt = now,
                isClosed = false
            )
            prefs.openBusinessDay(session)
            val curr = uiState.value.settings.currencySymbol
            emitMessage("Day opened with ${FormatUtils.formatCurrency(openingCash, curr)} cash.")
        }
    }

    fun closeTodayRegister(
        countedCash: Double,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val currentState = uiState.value
            val m = computeDashboard(currentState)
            val activeSession = currentState.settings.openDaySession?.takeIf {
                !it.isClosed && it.dateKey == m.todayDateKey
            }
            if (activeSession == null) {
                onError("No open day session found for today.")
                return@launch
            }
            val expected = m.todayExpectedDrawerCash
            val diff = countedCash - expected
            val curr = currentState.settings.currencySymbol
            if (kotlin.math.abs(diff) >= 0.01) {
                val msg = if (diff < 0) {
                    "Short by ${FormatUtils.formatCurrency(-diff, curr)}. Exact drawer match required to close or logout."
                } else {
                    "Extra by ${FormatUtils.formatCurrency(diff, curr)}. Exact drawer match required to close or logout."
                }
                onError(msg)
                return@launch
            }
            val closed = activeSession.copy(
                isClosed = true,
                closingCash = countedCash,
                expectedCash = expected,
                cashSales = m.todayCashSalesReceived,
                installmentDownCash = m.todayInstallmentDownCash,
                installmentPaymentsCash = m.todayInstallmentPaymentsCash,
                expensesCash = m.todayExpensesCash,
                supplierPaidCash = m.todaySupplierPayCash + m.todayPurchasePaidCash,
                totalSales = m.todayTotalSales,
                totalExpenses = m.todayExpensesTotal,
                digitalReceived = m.todayDigitalReceived,
                closedAt = System.currentTimeMillis()
            )
            prefs.closeBusinessDay(closed)
            emitMessage("Day closed cleanly (${FormatUtils.formatCurrency(countedCash, curr)} matched).")
            onSuccess()
        }
    }

    fun exportBackup(context: Context, uri: Uri) {
        viewModelScope.launch {
            BackupRestoreManager.exportBackupToUri(context, db, uri)
                .onSuccess { count -> emitMessage("Backup exported ($count records).") }
                .onFailure { emitMessage("Backup failed: ${it.message}") }
        }
    }

    fun importBackup(context: Context, uri: Uri) {
        viewModelScope.launch {
            BackupRestoreManager.importBackupFromUri(context, db, uri)
                .onSuccess { count ->
                    refreshPendingSyncCount(autoSync = true)
                    emitMessage("Restored $count records from backup.")
                }.onFailure { emitMessage("Restore failed: ${it.message}") }
        }
    }

    private fun computeDashboard(state: PosMainState): DashboardMetrics {
        val now = System.currentTimeMillis()
        val startToday = FormatUtils.startOfTodayMillis()
        val periodStart = FormatUtils.daysAgoMillis(state.dashboardPeriod.daysBack - 1)

        val todaySales = state.sales.filter { it.saleDate >= startToday }
        val periodSales = state.sales.filter { it.saleDate >= periodStart }
        val periodPurchases = state.purchases.filter { it.purchaseDate >= periodStart }
        val periodExpenses = state.expenses.filter { it.expenseDate >= periodStart }
        val periodPayments = state.installmentPayments.filter { it.paymentDate >= periodStart }

        val cashReceivedPeriod = periodSales.sumOf { it.paidAmount } + periodPayments.sumOf { it.amountPaid + it.lateFeePaid }
        val cogsPeriod = periodSales.sumOf { it.totalCost }
        val grossProfit = periodSales.sumOf { it.grandTotal } - cogsPeriod
        val totalExp = periodExpenses.sumOf { it.amount }
        val net = grossProfit - totalExp

        val pendingSchedules = state.schedules.filter { it.status != ScheduleStatus.PAID }
        val overdueSchedules = pendingSchedules.filter { it.dueDate < startToday }

        val cashIn = state.cashbook.filter { it.type == CashbookType.CASH_IN }.sumOf { it.amount }
        val cashOut = state.cashbook.filter { it.type == CashbookType.CASH_OUT }.sumOf { it.amount }

        val customerReceivables = state.contracts.sumOf { it.currentOutstanding } +
            state.sales.filter { it.saleType == SaleType.CASH }.sumOf { it.remainingAmount }

        val supplierPayables = state.suppliers.sumOf { it.outstandingBalance }

        // Build 7-bucket chart for selected period
        val buckets = 6
        val spanMs = (now - periodStart).coerceAtLeast(86_400_000L)
        val bucketMs = spanMs / buckets
        val chartBars = (0 until buckets).map { idx ->
            val bStart = periodStart + idx * bucketMs
            val bEnd = if (idx == buckets - 1) now + 1 else periodStart + (idx + 1) * bucketMs
            val sSum = state.sales.filter { it.saleDate in bStart until bEnd }.sumOf { it.grandTotal }
            val eSum = state.expenses.filter { it.expenseDate in bStart until bEnd }.sumOf { it.amount }
            ChartBarPoint(
                label = FormatUtils.formatShortDate(bStart),
                salesAmount = sSum,
                expenseAmount = eSum
            )
        }

        val todayKey = BusinessDaySession.todayDateKey(now)
        val activeDay = state.settings.openDaySession?.takeIf { !it.isClosed && it.dateKey == todayKey }
        val todayOpeningCash = activeDay?.openingCash ?: 0.0
        val todayExpenses = state.expenses.filter { it.expenseDate >= startToday }
        val todayPayments = state.installmentPayments.filter { it.paymentDate >= startToday }
        val todayPurchases = state.purchases.filter { it.purchaseDate >= startToday }
        val todaySupplierPayments = state.supplierPayments.filter { it.paymentDate >= startToday }

        val todayCashSalesReceived = todaySales
            .filter { it.saleType == SaleType.CASH && it.paymentMethod == PaymentMethod.CASH }
            .sumOf { it.paidAmount }
        val todayInstallmentDownCash = todaySales
            .filter { it.saleType == SaleType.INSTALLMENT && it.paymentMethod == PaymentMethod.CASH }
            .sumOf { it.paidAmount }
        val todayInstallmentPaymentsCash = todayPayments
            .filter { it.paymentMethod == PaymentMethod.CASH }
            .sumOf { it.amountPaid + it.lateFeePaid }
        val todayInstallmentPaymentsTotal = todayPayments.sumOf { it.amountPaid + it.lateFeePaid }
        val todayExpensesCash = todayExpenses
            .filter { it.paymentMethod == PaymentMethod.CASH }
            .sumOf { it.amount }
        val todayExpensesTotal = todayExpenses.sumOf { it.amount }
        val todaySupplierPayCash = todaySupplierPayments
            .filter { it.paymentMethod == PaymentMethod.CASH }
            .sumOf { it.amount }
        val todayPurchasePaidCash = todayPurchases
            .filter { it.paymentMethod == PaymentMethod.CASH }
            .sumOf { it.paidAmount }
        val todayDigitalReceived = todaySales
            .filter { it.paymentMethod != PaymentMethod.CASH }
            .sumOf { it.paidAmount } +
            todayPayments
                .filter { it.paymentMethod != PaymentMethod.CASH }
                .sumOf { it.amountPaid + it.lateFeePaid }
        val todayExpectedDrawerCash = todayOpeningCash +
            todayCashSalesReceived +
            todayInstallmentDownCash +
            todayInstallmentPaymentsCash -
            todayExpensesCash -
            todaySupplierPayCash -
            todayPurchasePaidCash

        return DashboardMetrics(
            totalProducts = state.products.size,
            totalStockQty = state.products.sumOf { it.stockQty },
            lowStockCount = state.products.count { it.stockQty <= it.minStockAlert },
            todayTotalSales = todaySales.sumOf { it.grandTotal },
            todayCashSales = todaySales.filter { it.saleType == SaleType.CASH }.sumOf { it.grandTotal },
            todayInstallmentSales = todaySales.filter { it.saleType == SaleType.INSTALLMENT }.sumOf { it.grandTotal },
            periodPurchases = periodPurchases.sumOf { it.totalAmount },
            periodExpenses = totalExp,
            periodGrossProfit = grossProfit,
            periodNetProfit = if (net >= 0) net else 0.0,
            periodNetLoss = if (net < 0) -net else 0.0,
            totalCustomerReceivables = customerReceivables,
            totalSupplierPayables = supplierPayables,
            pendingInstallmentsCount = pendingSchedules.size,
            pendingInstallmentsAmount = pendingSchedules.sumOf { it.balanceDue },
            overdueInstallmentsCount = overdueSchedules.size,
            overdueInstallmentsAmount = overdueSchedules.sumOf { it.balanceDue },
            availableCashBalance = cashIn - cashOut,
            cashReceivedInPeriod = cashReceivedPeriod,
            installmentCollectedInPeriod = periodPayments.sumOf { it.amountPaid },
            todayDateKey = todayKey,
            isDayOpen = activeDay != null,
            todayOpeningCash = todayOpeningCash,
            todayCashSalesReceived = todayCashSalesReceived,
            todayInstallmentDownCash = todayInstallmentDownCash,
            todayInstallmentPaymentsCash = todayInstallmentPaymentsCash,
            todayInstallmentPaymentsTotal = todayInstallmentPaymentsTotal,
            todayExpensesCash = todayExpensesCash,
            todayExpensesTotal = todayExpensesTotal,
            todaySupplierPayCash = todaySupplierPayCash,
            todayPurchasePaidCash = todayPurchasePaidCash,
            todayDigitalReceived = todayDigitalReceived,
            todayExpectedDrawerCash = todayExpectedDrawerCash,
            chartBars = chartBars
        )
    }

    private data class CoreInfo(
        val settings: BusinessSettings,
        val online: Boolean,
        val pending: Int,
        val syncMsg: String,
        val users: List<UserAccountEntity>
    )

    private data class CatalogInfo(
        val products: List<ProductEntity>,
        val customers: List<CustomerEntity>,
        val suppliers: List<SupplierEntity>,
        val purchases: List<PurchaseEntity>,
        val supPayments: List<SupplierPaymentEntity>
    )

    private data class SalesInfo(
        val sales: List<SaleEntity>,
        val saleItems: List<SaleItemEntity>,
        val contracts: List<InstallmentContractEntity>,
        val schedules: List<InstallmentScheduleEntity>,
        val payments: List<InstallmentPaymentEntity>
    )

    private data class FinanceInfo(
        val expenses: List<ExpenseEntity>,
        val cashbook: List<CashbookEntryEntity>,
        val adjustments: List<StockAdjustmentEntity>,
        val returns: List<ReturnWarrantyEntity>,
        val logs: List<AuditLogEntity>
    )

    private data class UiTuple(
        val history: List<SyncHistoryEntity>,
        val cart: List<CartItem>,
        val period: DashboardPeriod,
        val uid: String,
        val email: String
    )

    class Factory(
        private val app: com.example.ElectroPosApp,
        private val shop: com.example.admin.ShopAccountEntity? = null,
        private val firebaseUid: String = "",
        private val googleEmail: String = "",
        private val autoUnlockOwner: Boolean = true
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val targetDb = shop?.let { app.databaseForShop(it) } ?: app.database
            val targetRepo = shop?.let { app.repositoryForShop(targetDb) } ?: app.repository
            val targetPrefs = shop?.let { app.preferencesForShop(it) } ?: app.preferences
            val targetSync = shop?.let { app.syncManagerForShop(targetDb, it) } ?: app.syncManager
            return ElectroPosViewModel(
                db = targetDb,
                repo = targetRepo,
                prefs = targetPrefs,
                connectivity = app.connectivityObserver,
                syncManager = targetSync,
                initialFirebaseUid = firebaseUid,
                initialGoogleEmail = googleEmail,
                autoUnlockOwner = autoUnlockOwner
            ) as T
        }
    }
}
