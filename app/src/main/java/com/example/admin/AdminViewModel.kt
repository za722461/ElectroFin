package com.example.admin

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ElectroPosApp
import com.example.auth.authStateFlow
import com.example.data.local.ContractStatus
import com.example.data.local.ElectroPosDatabase
import com.example.data.sync.SyncManager
import com.example.util.FormatUtils
import com.example.util.SecurityUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface PortalSession {
    data object LoggedOut : PortalSession
    data class SuperAdmin(val adminEmail: String) : PortalSession
    data class ShopSession(
        val shop: ShopAccountEntity,
        val isAdminImpersonating: Boolean
    ) : PortalSession
}

data class AdminUiState(
    val hasAdminConfigured: Boolean = false,
    val adminEmail: String = "",
    val shops: List<ShopAccountEntity> = emptyList(),
    val statsByShopId: Map<String, ShopLiveStats> = emptyMap(),
    val isSyncingCloud: Boolean = false
)

class AdminViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ElectroPosApp
    private val vaultDao = app.adminVault.adminVaultDao()

    private val _portalSession = MutableStateFlow<PortalSession>(PortalSession.LoggedOut)
    val portalSession: StateFlow<PortalSession> = _portalSession.asStateFlow()

    private val _statsMap = MutableStateFlow<Map<String, ShopLiveStats>>(emptyMap())
    private val _isSyncingCloud = MutableStateFlow(false)
    private var cloudObserverJob: Job? = null

    private val _adminMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val adminMessages: SharedFlow<String> = _adminMessages.asSharedFlow()

    val uiState: StateFlow<AdminUiState> = combine(
        vaultDao.observeAdmin(),
        vaultDao.observeShops(),
        _statsMap,
        _isSyncingCloud
    ) { admin, shops, stats, syncing ->
        AdminUiState(
            hasAdminConfigured = admin != null,
            adminEmail = admin?.adminEmail ?: "",
            shops = shops,
            statsByShopId = stats,
            isSyncingCloud = syncing
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AdminUiState())

    init {
        viewModelScope.launch {
            vaultDao.observeShops().collect { shops ->
                refreshAllShopStats(shops)
                val activeSession = _portalSession.value
                if (activeSession is PortalSession.ShopSession && !activeSession.isAdminImpersonating) {
                    val refreshedShop = shops.firstOrNull { it.shopId == activeSession.shop.shopId }
                    if (refreshedShop != null && refreshedShop != activeSession.shop) {
                        _portalSession.value = activeSession.copy(shop = refreshedShop)
                    }
                }
            }
        }
        if (app.isFirebaseConfigured) {
            viewModelScope.launch {
                Firebase.auth.authStateFlow().collect { user ->
                    cloudObserverJob?.cancel()
                    val uid = user?.uid
                    val fs = app.firestore
                    if (!uid.isNullOrBlank() && fs != null) {
                        cloudObserverJob = launch {
                            SyncManager.observeShopRegistryFromFirestore(fs, uid).collect { cloudShops ->
                                mergeCloudShopsIntoLocal(cloudShops)
                            }
                        }
                    }
                }
            }
        }
    }

    private fun currentCloudUid(): String? = runCatching {
        if (app.isFirebaseConfigured) Firebase.auth.currentUser?.uid else null
    }.getOrNull()

    private suspend fun mergeCloudShopsIntoLocal(cloudShops: List<ShopAccountEntity>) {
        for (cloudShop in cloudShops) {
            val local = vaultDao.getShopById(cloudShop.shopId)
            if (local == null) {
                vaultDao.upsertShop(cloudShop)
            } else if (cloudShop.updatedAt > local.updatedAt) {
                vaultDao.upsertShop(cloudShop.copy(dbName = local.dbName))
            }
        }
    }

    fun refreshAllShopStats(shops: List<ShopAccountEntity> = uiState.value.shops) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = mutableMapOf<String, ShopLiveStats>()
            for (shop in shops) {
                runCatching {
                    val db = ElectroPosDatabase.forShop(app, shop.dbName)
                    val productsCount = db.productDao().getAllOnce().size
                    val sales = db.saleDao().getAllSalesOnce()
                    val activeContracts = db.installmentDao().getContractsOnce()
                        .count { it.status == ContractStatus.ACTIVE || it.status == ContractStatus.DEFAULTED }
                    result[shop.shopId] = ShopLiveStats(
                        productsCount = productsCount,
                        salesCount = sales.size,
                        activeContractsCount = activeContracts,
                        totalSalesAmount = sales.sumOf { it.grandTotal }
                    )
                }
            }
            _statsMap.value = result
        }
    }

    companion object {
        const val AUTHORIZED_OWNER_EMAIL = "za722461@gmail.com"
    }

    fun setupSuperAdmin(
        email: String,
        password: String,
        confirmPassword: String,
        onError: (String) -> Unit
    ) {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail != AUTHORIZED_OWNER_EMAIL) {
            onError("Admin setup is restricted to owner account ($AUTHORIZED_OWNER_EMAIL).")
            return
        }
        if (password.length < 6) {
            onError("Admin password must be at least 6 characters.")
            return
        }
        if (password != confirmPassword) {
            onError("Passwords do not match.")
            return
        }
        viewModelScope.launch {
            val existing = vaultDao.getAdminOnce()
            if (existing != null) {
                onError("Super Admin is already configured. Please log in.")
                return@launch
            }
            val salt = SecurityUtils.generateSalt()
            val hash = SecurityUtils.hashPassword(password, salt)
            val newAdmin = AdminCredentialEntity(
                id = 1,
                adminEmail = cleanEmail,
                passwordSalt = salt,
                passwordHash = hash
            )
            vaultDao.upsertAdmin(newAdmin)
            // Preserve pre-existing legacy shop records if user already entered data before Admin setup
            var migratedLegacyShop: ShopAccountEntity? = null
            withContext(Dispatchers.IO) {
                val existingShops = vaultDao.getShopsOnce()
                val legacyDb = ElectroPosDatabase.forShop(app, ElectroPosDatabase.LEGACY_DB_NAME)
                if (existingShops.isEmpty() && legacyDb.hasShopData()) {
                    val shopSalt = SecurityUtils.generateSalt()
                    val tempPassHash = SecurityUtils.hashPassword(SecurityUtils.newUuid(), shopSalt)
                    val legacyEntity = ShopAccountEntity(
                        shopId = "legacy_default_shop",
                        shopName = "Main Electronics Shop",
                        ownerName = "Shop Owner",
                        ownerPhone = "",
                        loginEmail = "mainshop@electropos.local",
                        passwordSalt = shopSalt,
                        passwordHash = tempPassHash,
                        currencySymbol = "Rs.",
                        dbName = ElectroPosDatabase.LEGACY_DB_NAME,
                        isActive = false,
                        notes = "Existing local shop data. Edit to assign Gmail & Password."
                    )
                    vaultDao.upsertShop(legacyEntity)
                    migratedLegacyShop = legacyEntity
                }
            }
            val uid = currentCloudUid()
            val fs = app.firestore
            if (!uid.isNullOrBlank() && fs != null) {
                launch {
                    SyncManager.syncAdminProfileToFirestore(fs, uid, newAdmin)
                    migratedLegacyShop?.let { SyncManager.syncSingleShopToFirestore(fs, uid, it) }
                }
            }
            _portalSession.value = PortalSession.SuperAdmin(cleanEmail)
        }
    }

    fun loginWithEmailPassword(
        email: String,
        password: String,
        onError: (String) -> Unit
    ) {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank() || password.isBlank()) {
            onError("Enter both Gmail and Password.")
            return
        }
        viewModelScope.launch {
            val admin = vaultDao.getAdminOnce()
            if (admin != null && cleanEmail == admin.adminEmail.trim().lowercase()) {
                val ok = withContext(Dispatchers.Default) {
                    SecurityUtils.verifyPassword(password, admin.passwordSalt, admin.passwordHash)
                }
                if (ok) {
                    refreshAllShopStats()
                    _portalSession.value = PortalSession.SuperAdmin(admin.adminEmail)
                } else {
                    onError("Incorrect password for Admin account.")
                }
                return@launch
            }

            val shop = vaultDao.findShopByEmail(cleanEmail)
            if (shop == null) {
                onError("No shop account found for this Gmail. Contact Admin to create your account.")
                return@launch
            }
            val passwordOk = withContext(Dispatchers.Default) {
                SecurityUtils.verifyPassword(password, shop.passwordSalt, shop.passwordHash)
            }
            if (!passwordOk) {
                onError("Incorrect password. Shop cannot open without valid Admin credentials.")
                return@launch
            }
            if (!shop.isActive) {
                onError("This shop account has been suspended by Admin.")
                return@launch
            }
            val subInfo = shop.evaluateSubscription()
            if (subInfo.isExpired) {
                onError("Your ${subInfo.plan.labelEn} package expired on ${FormatUtils.formatDate(subInfo.expiresAt)}. Contact Admin to renew.")
                return@launch
            }
            _portalSession.value = PortalSession.ShopSession(shop = shop, isAdminImpersonating = false)
        }
    }

    fun createOrUpdateShop(
        editingShop: ShopAccountEntity?,
        shopName: String,
        ownerName: String,
        ownerPhone: String,
        loginEmail: String,
        rawPassword: String,
        currencySymbol: String,
        notes: String,
        subscriptionPlan: ShopSubscriptionPlan = ShopSubscriptionPlan.MONTHLY,
        renewPackage: Boolean = false,
        onSuccess: (ShopAccountEntity, String?) -> Unit,
        onError: (String) -> Unit
    ) {
        val cleanName = shopName.trim()
        val cleanOwner = ownerName.trim()
        val cleanEmail = loginEmail.trim().lowercase()
        val cleanPass = rawPassword.trim()

        if (cleanName.isBlank() || cleanOwner.isBlank()) {
            onError("Shop Name and Owner Name are required.")
            return
        }
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            onError("Enter a valid Gmail / Email address for the shop.")
            return
        }
        if (editingShop == null && cleanPass.length < 4) {
            onError("Assign a password (at least 4 characters).")
            return
        }
        if (editingShop != null && cleanPass.isNotEmpty() && cleanPass.length < 4) {
            onError("New password must be at least 4 characters.")
            return
        }

        viewModelScope.launch {
            val admin = vaultDao.getAdminOnce()
            if (admin != null && cleanEmail == admin.adminEmail.trim().lowercase()) {
                onError("Shop Gmail cannot be the same as Super Admin Gmail.")
                return@launch
            }
            val duplicate = vaultDao.findShopByEmail(cleanEmail)
            if (duplicate != null && duplicate.shopId != editingShop?.shopId) {
                onError("Another shop already uses $cleanEmail.")
                return@launch
            }

            val now = System.currentTimeMillis()
            val (salt, hash) = if (cleanPass.isNotEmpty()) {
                val s = SecurityUtils.generateSalt()
                val h = withContext(Dispatchers.Default) { SecurityUtils.hashPassword(cleanPass, s) }
                s to h
            } else {
                editingShop!!.passwordSalt to editingShop.passwordHash
            }

            val shop = if (editingShop == null) {
                val newId = SecurityUtils.newUuid()
                ShopAccountEntity(
                    shopId = newId,
                    shopName = cleanName,
                    ownerName = cleanOwner,
                    ownerPhone = ownerPhone.trim(),
                    loginEmail = cleanEmail,
                    passwordSalt = salt,
                    passwordHash = hash,
                    currencySymbol = currencySymbol.trim().ifBlank { "Rs." },
                    dbName = "electropos_shop_${newId.take(12)}.db",
                    isActive = true,
                    subscriptionPlan = subscriptionPlan.name,
                    planStartedAt = now,
                    planExpiresAt = subscriptionPlan.calculateExpiryMillis(now),
                    notes = notes.trim(),
                    createdAt = now,
                    updatedAt = now
                )
            } else {
                val planChanged = editingShop.subscriptionPlan != subscriptionPlan.name
                val needsInit = subscriptionPlan != ShopSubscriptionPlan.LIFETIME && editingShop.planExpiresAt <= 0L
                val shouldResetDates = renewPackage || planChanged || needsInit
                val startedAt = if (shouldResetDates) now else editingShop.planStartedAt
                val expiresAt = when {
                    subscriptionPlan == ShopSubscriptionPlan.LIFETIME -> 0L
                    shouldResetDates -> subscriptionPlan.calculateExpiryMillis(now)
                    else -> editingShop.planExpiresAt
                }
                editingShop.copy(
                    shopName = cleanName,
                    ownerName = cleanOwner,
                    ownerPhone = ownerPhone.trim(),
                    loginEmail = cleanEmail,
                    passwordSalt = salt,
                    passwordHash = hash,
                    currencySymbol = currencySymbol.trim().ifBlank { "Rs." },
                    subscriptionPlan = subscriptionPlan.name,
                    planStartedAt = startedAt,
                    planExpiresAt = expiresAt,
                    notes = notes.trim(),
                    updatedAt = now
                )
            }

            vaultDao.upsertShop(shop)
            // Keep shop's preferences synced with updated shop name/currency
            app.preferencesForShop(shop).updateBusinessProfile(
                name = shop.shopName,
                tagline = "Mobiles, Appliances & Solar Solutions",
                phone = shop.ownerPhone.ifBlank { "+92 300 0000000" },
                address = "Main Electronics Market",
                currency = shop.currencySymbol,
                terms = com.example.data.preferences.BusinessSettings.DEFAULT_AGREEMENT_TERMS
            )
            refreshAllShopStats()
            val uid = currentCloudUid()
            val fs = app.firestore
            if (!uid.isNullOrBlank() && fs != null) {
                launch { SyncManager.syncSingleShopToFirestore(fs, uid, shop) }
            }
            _adminMessages.tryEmit("Saved ${shop.shopName} (${subscriptionPlan.labelEn})")
            onSuccess(shop, cleanPass.ifBlank { null })
        }
    }

    fun renewShopPackage(shop: ShopAccountEntity, plan: ShopSubscriptionPlan = ShopSubscriptionPlan.fromRaw(shop.subscriptionPlan)) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val updated = shop.copy(
                subscriptionPlan = plan.name,
                planStartedAt = now,
                planExpiresAt = plan.calculateExpiryMillis(now),
                isActive = true,
                updatedAt = now
            )
            vaultDao.updateShop(updated)
            val uid = currentCloudUid()
            val fs = app.firestore
            if (!uid.isNullOrBlank() && fs != null) {
                launch { SyncManager.syncSingleShopToFirestore(fs, uid, updated) }
            }
            _adminMessages.tryEmit("Renewed ${updated.shopName} (${plan.labelEn}).")
        }
    }

    fun toggleShopActive(shop: ShopAccountEntity) {
        viewModelScope.launch {
            val updated = shop.copy(isActive = !shop.isActive, updatedAt = System.currentTimeMillis())
            vaultDao.updateShop(updated)
            val uid = currentCloudUid()
            val fs = app.firestore
            if (!uid.isNullOrBlank() && fs != null) {
                launch { SyncManager.syncSingleShopToFirestore(fs, uid, updated) }
            }
            _adminMessages.tryEmit(
                if (updated.isActive) "${updated.shopName} activated." else "${updated.shopName} suspended."
            )
        }
    }

    fun deleteShop(shop: ShopAccountEntity) {
        viewModelScope.launch {
            vaultDao.deleteShop(shop)
            withContext(Dispatchers.IO) {
                ElectroPosDatabase.closeAndDeleteShopDatabase(app, shop.dbName)
            }
            val uid = currentCloudUid()
            val fs = app.firestore
            if (!uid.isNullOrBlank() && fs != null) {
                launch { SyncManager.deleteShopFromFirestore(fs, uid, shop.shopId) }
            }
            _adminMessages.tryEmit("Deleted ${shop.shopName}")
        }
    }

    fun enterShopAsAdmin(shop: ShopAccountEntity) {
        _portalSession.value = PortalSession.ShopSession(shop = shop, isAdminImpersonating = true)
    }

    fun exitImpersonationToAdmin() {
        viewModelScope.launch {
            val admin = vaultDao.getAdminOnce()
            refreshAllShopStats()
            _portalSession.value = if (admin != null) {
                PortalSession.SuperAdmin(admin.adminEmail)
            } else {
                PortalSession.LoggedOut
            }
        }
    }

    fun logoutToLoginScreen() {
        _portalSession.value = PortalSession.LoggedOut
    }

    fun updateAdminCredentials(
        currentPassword: String,
        newEmail: String,
        newPassword: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val cleanEmail = newEmail.trim().lowercase()
        if (!cleanEmail.contains("@") || !cleanEmail.contains(".")) {
            onError("Enter a valid Gmail / Email address.")
            return
        }
        if (newPassword.isNotBlank() && newPassword.length < 6) {
            onError("New Admin password must be at least 6 characters.")
            return
        }
        viewModelScope.launch {
            val admin = vaultDao.getAdminOnce() ?: return@launch
            val currentOk = withContext(Dispatchers.Default) {
                SecurityUtils.verifyPassword(currentPassword, admin.passwordSalt, admin.passwordHash)
            }
            if (!currentOk) {
                onError("Current Admin password is incorrect.")
                return@launch
            }
            val collision = vaultDao.findShopByEmail(cleanEmail)
            if (collision != null) {
                onError("That email is already assigned to shop ${collision.shopName}.")
                return@launch
            }
            val (salt, hash) = if (newPassword.isNotBlank()) {
                val s = SecurityUtils.generateSalt()
                val h = withContext(Dispatchers.Default) { SecurityUtils.hashPassword(newPassword, s) }
                s to h
            } else {
                admin.passwordSalt to admin.passwordHash
            }
            val updated = admin.copy(
                adminEmail = cleanEmail,
                passwordSalt = salt,
                passwordHash = hash,
                updatedAt = System.currentTimeMillis()
            )
            vaultDao.upsertAdmin(updated)
            val uid = currentCloudUid()
            val fs = app.firestore
            if (!uid.isNullOrBlank() && fs != null) {
                launch { SyncManager.syncAdminProfileToFirestore(fs, uid, updated) }
            }
            _portalSession.value = PortalSession.SuperAdmin(updated.adminEmail)
            _adminMessages.tryEmit("Admin credentials updated.")
            onSuccess()
        }
    }

    fun onCloudConnected(uid: String? = currentCloudUid()) {
        val targetUid = uid?.takeIf { it.isNotBlank() } ?: currentCloudUid() ?: return
        val fs = app.firestore ?: return
        viewModelScope.launch {
            _isSyncingCloud.value = true
            try {
                val localAdmin = vaultDao.getAdminOnce()
                val cloudAdmin = SyncManager.pullAdminProfileFromFirestore(fs, targetUid).getOrNull()
                if (localAdmin != null) {
                    if (cloudAdmin == null || localAdmin.updatedAt >= cloudAdmin.updatedAt) {
                        SyncManager.syncAdminProfileToFirestore(fs, targetUid, localAdmin)
                    } else {
                        vaultDao.upsertAdmin(cloudAdmin)
                    }
                } else if (cloudAdmin != null) {
                    vaultDao.upsertAdmin(cloudAdmin)
                }

                val localShops = vaultDao.getShopsOnce()
                if (localShops.isNotEmpty()) {
                    SyncManager.syncShopRegistryToFirestore(fs, targetUid, localShops)
                    for (shop in localShops) {
                        val db = ElectroPosDatabase.forShop(app, shop.dbName)
                        app.syncManagerForShop(db, shop).syncPendingToServer(
                            isOnline = app.connectivityObserver.isOnline.value,
                            serverUrl = "",
                            authToken = ""
                        )
                    }
                }

                val cloudShops = SyncManager.pullShopRegistryFromFirestore(fs, targetUid).getOrElse { emptyList() }
                mergeCloudShopsIntoLocal(cloudShops)
                for (cloudShop in cloudShops) {
                    val activeShop = vaultDao.getShopById(cloudShop.shopId) ?: cloudShop
                    val db = ElectroPosDatabase.forShop(app, activeShop.dbName)
                    app.syncManagerForShop(db, activeShop).pullFromCloudFirestore(targetUid)
                }
                refreshAllShopStats()
                _adminMessages.tryEmit("Firestore database ready & synced (${maxOf(localShops.size, cloudShops.size)} shops).")
            } finally {
                _isSyncingCloud.value = false
            }
        }
    }

    fun syncAllShopsToCloud(uid: String) {
        val fs = app.firestore
        if (fs == null || uid.isBlank()) {
            _adminMessages.tryEmit("Link Google Cloud Backup first to sync shops.")
            return
        }
        viewModelScope.launch {
            _isSyncingCloud.value = true
            try {
                vaultDao.getAdminOnce()?.let { admin ->
                    SyncManager.syncAdminProfileToFirestore(fs, uid, admin)
                        .onFailure {
                            _adminMessages.tryEmit("Admin profile sync error: ${it.localizedMessage}")
                            return@launch
                        }
                }
                val shops = vaultDao.getShopsOnce()
                SyncManager.syncShopRegistryToFirestore(fs, uid, shops)
                    .onFailure {
                        _adminMessages.tryEmit("Registry sync error: ${it.localizedMessage}")
                        return@launch
                    }
                var totalItemsSynced = 0
                for (shop in shops) {
                    val db = ElectroPosDatabase.forShop(app, shop.dbName)
                    val sm = app.syncManagerForShop(db, shop)
                    val res = sm.syncPendingToServer(
                        isOnline = app.connectivityObserver.isOnline.value,
                        serverUrl = "",
                        authToken = ""
                    )
                    totalItemsSynced += res.syncedCount
                }
                refreshAllShopStats(shops)
                _adminMessages.tryEmit("Cloud synced Admin & ${shops.size} shops ($totalItemsSynced records).")
            } finally {
                _isSyncingCloud.value = false
            }
        }
    }

    fun restoreAllShopsFromCloud(uid: String) {
        val fs = app.firestore
        if (fs == null || uid.isBlank()) {
            _adminMessages.tryEmit("Link Google Cloud Backup first to restore shops.")
            return
        }
        viewModelScope.launch {
            _isSyncingCloud.value = true
            try {
                SyncManager.pullAdminProfileFromFirestore(fs, uid).getOrNull()?.let { cloudAdmin ->
                    val localAdmin = vaultDao.getAdminOnce()
                    if (localAdmin == null || cloudAdmin.updatedAt > localAdmin.updatedAt) {
                        vaultDao.upsertAdmin(cloudAdmin)
                    }
                }
                val shopsRes = SyncManager.pullShopRegistryFromFirestore(fs, uid)
                val cloudShops = shopsRes.getOrElse {
                    _adminMessages.tryEmit("Cloud restore failed: ${it.localizedMessage}")
                    return@launch
                }
                var restoredRecords = 0
                for (cloudShop in cloudShops) {
                    val localExisting = vaultDao.getShopById(cloudShop.shopId)
                    val mergedShop = if (localExisting != null) {
                        cloudShop.copy(dbName = localExisting.dbName)
                    } else {
                        cloudShop
                    }
                    vaultDao.upsertShop(mergedShop)
                    val db = ElectroPosDatabase.forShop(app, mergedShop.dbName)
                    val sm = app.syncManagerForShop(db, mergedShop)
                    restoredRecords += sm.pullFromCloudFirestore(uid).getOrDefault(0)
                }
                refreshAllShopStats()
                _adminMessages.tryEmit("Restored ${cloudShops.size} shops and $restoredRecords records from Cloud.")
            } finally {
                _isSyncingCloud.value = false
            }
        }
    }

    fun restoreAdminFromCloudAccount(
        uid: String,
        googleEmail: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val cleanGoogle = googleEmail.trim().lowercase()
        if (cleanGoogle != AUTHORIZED_OWNER_EMAIL) {
            onError("Access denied: Google account must be $AUTHORIZED_OWNER_EMAIL.")
            return
        }
        val fs = app.firestore
        if (fs == null || uid.isBlank()) {
            onError("Cloud Firestore is unavailable on this build.")
            return
        }
        viewModelScope.launch {
            _isSyncingCloud.value = true
            try {
                val cloudAdmin = SyncManager.pullAdminProfileFromFirestore(fs, uid).getOrElse { err ->
                    onError("Failed to read Cloud Admin profile: ${err.localizedMessage}")
                    return@launch
                }
                if (cloudAdmin == null) {
                    onError("No Admin profile saved in Cloud yet for $AUTHORIZED_OWNER_EMAIL. Create your local password above first, then link Cloud Backup.")
                    return@launch
                }
                vaultDao.upsertAdmin(cloudAdmin)
                val cloudShops = SyncManager.pullShopRegistryFromFirestore(fs, uid).getOrElse { emptyList() }
                mergeCloudShopsIntoLocal(cloudShops)
                for (cloudShop in cloudShops) {
                    val activeShop = vaultDao.getShopById(cloudShop.shopId) ?: cloudShop
                    val db = ElectroPosDatabase.forShop(app, activeShop.dbName)
                    app.syncManagerForShop(db, activeShop).pullFromCloudFirestore(uid)
                }
                refreshAllShopStats()
                _portalSession.value = PortalSession.SuperAdmin(cloudAdmin.adminEmail)
                onSuccess()
            } finally {
                _isSyncingCloud.value = false
            }
        }
    }
}
