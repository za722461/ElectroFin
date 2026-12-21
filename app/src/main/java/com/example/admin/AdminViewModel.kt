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
    val isSyncingCloud: Boolean = false,
    val isAuthenticating: Boolean = false,
    val isDeveloperGoogleVerified: Boolean = false
)

class AdminViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ElectroPosApp
    private val vaultDao = app.adminVault.adminVaultDao()

    private val _portalSession = MutableStateFlow<PortalSession>(PortalSession.LoggedOut)
    val portalSession: StateFlow<PortalSession> = _portalSession.asStateFlow()

    private val _statsMap = MutableStateFlow<Map<String, ShopLiveStats>>(emptyMap())
    private val _isSyncingCloud = MutableStateFlow(false)
    private val _isAuthenticating = MutableStateFlow(false)
    private val _isDeveloperGoogleVerified = MutableStateFlow(false)

    private var cloudObserverJob: Job? = null
    private var liveShopObserverJob: Job? = null

    private val _adminMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val adminMessages: SharedFlow<String> = _adminMessages.asSharedFlow()

    private val statusFlags = combine(
        _isSyncingCloud,
        _isAuthenticating,
        _isDeveloperGoogleVerified
    ) { syncing, authing, devVerified ->
        Triple(syncing, authing, devVerified)
    }

    val uiState: StateFlow<AdminUiState> = combine(
        vaultDao.observeAdmin(),
        vaultDao.observeShops(),
        _statsMap,
        statusFlags
    ) { admin, shops, stats, flags ->
        AdminUiState(
            hasAdminConfigured = admin != null,
            adminEmail = admin?.adminEmail ?: "",
            shops = shops,
            statsByShopId = stats,
            isSyncingCloud = flags.first,
            isAuthenticating = flags.second,
            isDeveloperGoogleVerified = flags.third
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
                    val email = user?.email?.trim()?.lowercase().orEmpty()
                    val isDev = email == AUTHORIZED_OWNER_EMAIL
                    _isDeveloperGoogleVerified.value = isDev
                    val fs = app.firestore
                    // Only sync the global Admin shop registry when signed in as the verified developer account
                    if (isDev && !uid.isNullOrBlank() && fs != null) {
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

    private fun currentDeveloperCloudUid(): String? = runCatching {
        if (!app.isFirebaseConfigured) return null
        val user = Firebase.auth.currentUser ?: return null
        if (user.email?.trim()?.lowercase() == AUTHORIZED_OWNER_EMAIL) user.uid else null
    }.getOrNull()

    private fun isDeveloperAuthValid(): Boolean {
        if (!app.isFirebaseConfigured) return true
        val user = runCatching { Firebase.auth.currentUser }.getOrNull() ?: return false
        return user.email?.trim()?.lowercase() == AUTHORIZED_OWNER_EMAIL
    }

    private fun startObservingLiveShopStatus(loginEmail: String) {
        liveShopObserverJob?.cancel()
        val fs = app.firestore ?: return
        val cleanEmail = loginEmail.trim().lowercase()
        liveShopObserverJob = viewModelScope.launch {
            SyncManager.observeShopDirectoryByEmail(fs, cleanEmail).collect { remoteShop ->
                if (remoteShop != null) {
                    val localExisting = vaultDao.getShopById(remoteShop.shopId)
                        ?: vaultDao.findShopByEmail(cleanEmail)
                    val merged = remoteShop.copy(
                        dbName = localExisting?.dbName ?: remoteShop.dbName,
                        ownerPhone = localExisting?.ownerPhone.orEmpty(),
                        notes = localExisting?.notes.orEmpty()
                    )
                    vaultDao.upsertShop(merged)
                    val active = _portalSession.value
                    if (active is PortalSession.ShopSession && !active.isAdminImpersonating && active.shop.shopId == merged.shopId) {
                        _portalSession.value = active.copy(shop = merged)
                    }
                }
            }
        }
    }

    private fun stopObservingLiveShopStatus() {
        liveShopObserverJob?.cancel()
        liveShopObserverJob = null
    }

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
            onError("Admin access is locked exclusively to developer account ($AUTHORIZED_OWNER_EMAIL).")
            return
        }
        if (app.isFirebaseConfigured && !isDeveloperAuthValid()) {
            onError("Sign in with Google account $AUTHORIZED_OWNER_EMAIL first to verify developer identity.")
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
                onError("Developer Admin is already configured. Please log in.")
                return@launch
            }
            val salt = SecurityUtils.generateSalt()
            val hash = withContext(Dispatchers.Default) { SecurityUtils.hashPassword(password, salt) }
            val newAdmin = AdminCredentialEntity(
                id = 1,
                adminEmail = cleanEmail,
                passwordSalt = salt,
                passwordHash = hash
            )
            vaultDao.upsertAdmin(newAdmin)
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
                        notes = "Existing local shop data. Edit to assign Email & Password."
                    )
                    vaultDao.upsertShop(legacyEntity)
                    migratedLegacyShop = legacyEntity
                }
            }
            val uid = currentDeveloperCloudUid()
            val fs = app.firestore
            if (!uid.isNullOrBlank() && fs != null) {
                launch {
                    SyncManager.syncAdminProfileToFirestore(fs, uid, newAdmin)
                    migratedLegacyShop?.let {
                        SyncManager.syncSingleShopToFirestore(fs, uid, it)
                        SyncManager.syncShopDirectoryEntry(fs, uid, it)
                    }
                }
            }
            _portalSession.value = PortalSession.SuperAdmin(cleanEmail)
        }
    }

    fun verifyAndOpenDeveloperAdmin(
        uid: String,
        googleEmail: String,
        newPassword: String = "",
        confirmPassword: String = "",
        onNeedPasswordSetup: () -> Unit = {},
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val cleanGoogle = googleEmail.trim().lowercase()
        if (cleanGoogle != AUTHORIZED_OWNER_EMAIL) {
            onError("Access denied: Super Admin control belongs solely to developer $AUTHORIZED_OWNER_EMAIL.")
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
                    onError("Failed to verify Admin profile: ${err.localizedMessage}")
                    return@launch
                }
                val localAdmin = vaultDao.getAdminOnce()
                val resolvedAdmin = when {
                    cloudAdmin != null && (localAdmin == null || cloudAdmin.updatedAt >= localAdmin.updatedAt) -> {
                        vaultDao.upsertAdmin(cloudAdmin)
                        cloudAdmin
                    }
                    localAdmin != null -> {
                        SyncManager.syncAdminProfileToFirestore(fs, uid, localAdmin)
                        localAdmin
                    }
                    newPassword.isNotBlank() -> {
                        if (newPassword.length < 6) {
                            onError("Admin password must be at least 6 characters.")
                            return@launch
                        }
                        if (newPassword != confirmPassword) {
                            onError("Passwords do not match.")
                            return@launch
                        }
                        val salt = SecurityUtils.generateSalt()
                        val hash = withContext(Dispatchers.Default) {
                            SecurityUtils.hashPassword(newPassword, salt)
                        }
                        val created = AdminCredentialEntity(
                            id = 1,
                            adminEmail = AUTHORIZED_OWNER_EMAIL,
                            passwordSalt = salt,
                            passwordHash = hash
                        )
                        vaultDao.upsertAdmin(created)
                        SyncManager.syncAdminProfileToFirestore(fs, uid, created)
                        created
                    }
                    else -> {
                        onNeedPasswordSetup()
                        return@launch
                    }
                }

                // Sync shops both ways & ensure every shop is published to global shop_directory
                val localShops = vaultDao.getShopsOnce()
                val cloudShops = SyncManager.pullShopRegistryFromFirestore(fs, uid).getOrElse { emptyList() }
                mergeCloudShopsIntoLocal(cloudShops)
                val mergedAllShops = vaultDao.getShopsOnce()
                for (shop in mergedAllShops) {
                    SyncManager.syncSingleShopToFirestore(fs, uid, shop)
                    SyncManager.syncShopDirectoryEntry(fs, uid, shop)
                }
                for (cloudShop in cloudShops) {
                    val activeShop = vaultDao.getShopById(cloudShop.shopId) ?: cloudShop
                    val db = ElectroPosDatabase.forShop(app, activeShop.dbName)
                    app.syncManagerForShop(db, activeShop).pullFromCloudFirestore(uid)
                }
                refreshAllShopStats(mergedAllShops)
                _portalSession.value = PortalSession.SuperAdmin(resolvedAdmin.adminEmail)
                onSuccess()
            } finally {
                _isSyncingCloud.value = false
            }
        }
    }

    fun loginWithEmailPassword(
        email: String,
        password: String,
        onError: (String) -> Unit,
        onRequireDeveloperVerification: () -> Unit = {}
    ) {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank() || password.isBlank()) {
            onError("Enter both Email and Password.")
            return
        }
        viewModelScope.launch {
            if (cleanEmail == AUTHORIZED_OWNER_EMAIL) {
                val localAdmin = vaultDao.getAdminOnce()
                if (localAdmin != null) {
                    val ok = withContext(Dispatchers.Default) {
                        SecurityUtils.verifyPassword(password, localAdmin.passwordSalt, localAdmin.passwordHash)
                    }
                    if (ok) {
                        // If signed into Google as a different account on a shopkeeper phone, deny Admin access
                        val currentGoogle = runCatching {
                            if (app.isFirebaseConfigured) Firebase.auth.currentUser?.email?.trim()?.lowercase() else null
                        }.getOrNull()
                        if (currentGoogle != null && currentGoogle != AUTHORIZED_OWNER_EMAIL) {
                            onError("Admin access is restricted to developer $AUTHORIZED_OWNER_EMAIL.")
                            return@launch
                        }
                        refreshAllShopStats()
                        _portalSession.value = PortalSession.SuperAdmin(localAdmin.adminEmail)
                    } else {
                        onError("Incorrect password for Developer Admin account.")
                    }
                    return@launch
                }

                // Local Admin not initialized on this device yet
                val devUid = currentDeveloperCloudUid()
                val fs = app.firestore
                if (!devUid.isNullOrBlank() && fs != null) {
                    _isAuthenticating.value = true
                    try {
                        val cloudAdmin = SyncManager.pullAdminProfileFromFirestore(fs, devUid).getOrNull()
                        if (cloudAdmin != null) {
                            val ok = withContext(Dispatchers.Default) {
                                SecurityUtils.verifyPassword(password, cloudAdmin.passwordSalt, cloudAdmin.passwordHash)
                            }
                            if (ok) {
                                vaultDao.upsertAdmin(cloudAdmin)
                                val cloudShops = SyncManager.pullShopRegistryFromFirestore(fs, devUid).getOrElse { emptyList() }
                                mergeCloudShopsIntoLocal(cloudShops)
                                cloudShops.forEach { SyncManager.syncShopDirectoryEntry(fs, devUid, it) }
                                refreshAllShopStats()
                                _portalSession.value = PortalSession.SuperAdmin(cloudAdmin.adminEmail)
                            } else {
                                onError("Incorrect password for Developer Admin account.")
                            }
                            return@launch
                        }
                    } finally {
                        _isAuthenticating.value = false
                    }
                }
                onRequireDeveloperVerification()
                return@launch
            }

            // Shopkeeper Login on ANY device: check global Cloud shop_directory first, fall back offline to Room cache
            _isAuthenticating.value = true
            try {
                val fs = app.firestore
                var resolvedShop: ShopAccountEntity? = null
                var remoteConfirmedMissing = false

                if (fs != null) {
                    val isOnline = app.connectivityObserver.isOnline.value
                    val lookup = SyncManager.fetchShopDirectoryByEmail(
                        firestore = fs,
                        loginEmail = cleanEmail,
                        forceServer = isOnline
                    )
                    when (lookup.status) {
                        SyncManager.RemoteShopLookupStatus.FOUND -> {
                            val cloudShop = lookup.shop
                            if (cloudShop != null) {
                                val existingLocal = vaultDao.getShopById(cloudShop.shopId)
                                    ?: vaultDao.findShopByEmail(cleanEmail)
                                val merged = cloudShop.copy(
                                    dbName = existingLocal?.dbName ?: cloudShop.dbName,
                                    ownerPhone = existingLocal?.ownerPhone.orEmpty(),
                                    notes = existingLocal?.notes.orEmpty()
                                )
                                vaultDao.upsertShop(merged)
                                resolvedShop = merged
                            }
                        }
                        SyncManager.RemoteShopLookupStatus.NOT_FOUND -> {
                            remoteConfirmedMissing = true
                        }
                        SyncManager.RemoteShopLookupStatus.UNAVAILABLE -> {
                            resolvedShop = vaultDao.findShopByEmail(cleanEmail)
                        }
                    }
                } else {
                    resolvedShop = vaultDao.findShopByEmail(cleanEmail)
                }

                if (resolvedShop == null) {
                    onError(
                        if (remoteConfirmedMissing) {
                            "No shop account found for $cleanEmail. Ask the app Admin to create your shop account."
                        } else {
                            "Unable to verify shop offline. Connect to the internet once to sign in."
                        }
                    )
                    return@launch
                }

                val passwordOk = withContext(Dispatchers.Default) {
                    SecurityUtils.verifyPassword(password, resolvedShop.passwordSalt, resolvedShop.passwordHash)
                }
                if (!passwordOk) {
                    onError("Incorrect password. Contact Admin if you forgot your shop password.")
                    return@launch
                }
                if (!resolvedShop.isActive) {
                    onError("This shop account has been suspended by Admin.")
                    return@launch
                }
                val subInfo = resolvedShop.evaluateSubscription()
                if (subInfo.isExpired) {
                    onError("Your ${subInfo.plan.labelEn} package expired on ${FormatUtils.formatDate(subInfo.expiresAt)}. Contact Admin to renew.")
                    return@launch
                }

                startObservingLiveShopStatus(resolvedShop.loginEmail)
                _portalSession.value = PortalSession.ShopSession(shop = resolvedShop, isAdminImpersonating = false)
            } finally {
                _isAuthenticating.value = false
            }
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
            onError("Enter a valid Email address for the shop.")
            return
        }
        if (cleanEmail == AUTHORIZED_OWNER_EMAIL) {
            onError("Shop email cannot be the same as Developer Admin email ($AUTHORIZED_OWNER_EMAIL).")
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
                onError("Shop Email cannot be the same as Super Admin Email.")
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
            app.preferencesForShop(shop).updateBusinessProfile(
                name = shop.shopName,
                tagline = "Mobiles, Appliances & Solar Solutions",
                phone = shop.ownerPhone.ifBlank { "+92 300 0000000" },
                address = "Main Electronics Market",
                currency = shop.currencySymbol,
                terms = com.example.data.preferences.BusinessSettings.DEFAULT_AGREEMENT_TERMS
            )
            refreshAllShopStats()

            val uid = currentDeveloperCloudUid()
            val fs = app.firestore
            if (!uid.isNullOrBlank() && fs != null) {
                launch {
                    if (editingShop != null && !editingShop.loginEmail.equals(shop.loginEmail, ignoreCase = true)) {
                        SyncManager.deleteShopDirectoryEntry(fs, editingShop.loginEmail)
                    }
                    val regRes = SyncManager.syncSingleShopToFirestore(fs, uid, shop)
                    val dirRes = SyncManager.syncShopDirectoryEntry(fs, uid, shop)
                    if (regRes.isSuccess && dirRes.isSuccess) {
                        _adminMessages.tryEmit("Saved & published ${shop.shopName} (${subscriptionPlan.labelEn}) for all mobile devices.")
                    } else {
                        _adminMessages.tryEmit("Saved locally; Cloud publish failed (${dirRes.exceptionOrNull()?.localizedMessage ?: "error"}). Check internet.")
                    }
                }
            } else if (app.isFirebaseConfigured) {
                _adminMessages.tryEmit("Saved locally. Connect developer Google ($AUTHORIZED_OWNER_EMAIL) above so shopkeeper can log in on other phones.")
            } else {
                _adminMessages.tryEmit("Saved ${shop.shopName} (${subscriptionPlan.labelEn}).")
            }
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
            val uid = currentDeveloperCloudUid()
            val fs = app.firestore
            if (!uid.isNullOrBlank() && fs != null) {
                launch {
                    SyncManager.syncSingleShopToFirestore(fs, uid, updated)
                    SyncManager.syncShopDirectoryEntry(fs, uid, updated)
                }
            }
            _adminMessages.tryEmit("Renewed ${updated.shopName} (${plan.labelEn}).")
        }
    }

    fun toggleShopActive(shop: ShopAccountEntity) {
        viewModelScope.launch {
            val updated = shop.copy(isActive = !shop.isActive, updatedAt = System.currentTimeMillis())
            vaultDao.updateShop(updated)
            val uid = currentDeveloperCloudUid()
            val fs = app.firestore
            if (!uid.isNullOrBlank() && fs != null) {
                launch {
                    SyncManager.syncSingleShopToFirestore(fs, uid, updated)
                    SyncManager.syncShopDirectoryEntry(fs, uid, updated)
                }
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
            val uid = currentDeveloperCloudUid()
            val fs = app.firestore
            if (!uid.isNullOrBlank() && fs != null) {
                launch {
                    SyncManager.deleteShopFromFirestore(fs, uid, shop.shopId)
                    SyncManager.deleteShopDirectoryEntry(fs, shop.loginEmail)
                }
            }
            _adminMessages.tryEmit("Deleted ${shop.shopName}")
        }
    }

    fun resetShopPassword(
        shop: ShopAccountEntity,
        newPassword: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val cleanPass = newPassword.trim()
        if (cleanPass.length < 6) {
            onError("New password must be at least 6 characters.")
            return
        }
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val salt = SecurityUtils.generateSalt()
            val hash = withContext(Dispatchers.Default) { SecurityUtils.hashPassword(cleanPass, salt) }
            val updated = shop.copy(
                passwordSalt = salt,
                passwordHash = hash,
                updatedAt = now
            )
            vaultDao.updateShop(updated)
            val uid = currentDeveloperCloudUid()
            val fs = app.firestore
            if (!uid.isNullOrBlank() && fs != null) {
                launch {
                    val regRes = SyncManager.syncSingleShopToFirestore(fs, uid, updated)
                    val dirRes = SyncManager.syncShopDirectoryEntry(fs, uid, updated)
                    if (regRes.isSuccess && dirRes.isSuccess) {
                        _adminMessages.tryEmit("Password updated & synced for ${updated.shopName}.")
                    } else {
                        _adminMessages.tryEmit("Password updated locally; Cloud sync failed.")
                    }
                }
            } else {
                _adminMessages.tryEmit("Password updated for ${updated.shopName}.")
            }
            onSuccess()
        }
    }

    suspend fun loadShopCollectionRecords(
        shop: ShopAccountEntity,
        collection: com.example.ui.screens.ShopDataCollection
    ): List<com.example.ui.screens.ShopDbRecordItem> = withContext(Dispatchers.IO) {
        val db = ElectroPosDatabase.forShop(app, shop.dbName)
        val curr = shop.currencySymbol.ifBlank { "Rs." }
        when (collection) {
            com.example.ui.screens.ShopDataCollection.CUSTOMERS -> db.customerDao().getAllOnce().map {
                com.example.ui.screens.ShopDbRecordItem(
                    uuid = it.uuid,
                    title = it.name,
                    subtitle = listOfNotNull(
                        it.mobile.takeIf(String::isNotBlank),
                        it.cnic.takeIf(String::isNotBlank)?.let { c -> "CNIC: $c" },
                        it.address.takeIf(String::isNotBlank)
                    ).joinToString(" • ")
                )
            }
            com.example.ui.screens.ShopDataCollection.PRODUCTS -> db.productDao().getAllOnce().map {
                com.example.ui.screens.ShopDbRecordItem(
                    uuid = it.uuid,
                    title = it.name,
                    subtitle = listOfNotNull(
                        it.category.name,
                        it.serialOrImei.takeIf(String::isNotBlank)?.let { s -> "SN/IMEI: $s" },
                        "Stock: ${it.stockQty}",
                        FormatUtils.formatCurrency(it.retailPrice, curr)
                    ).joinToString(" • ")
                )
            }
            com.example.ui.screens.ShopDataCollection.SALES -> db.saleDao().getAllSalesOnce().map {
                com.example.ui.screens.ShopDbRecordItem(
                    uuid = it.uuid,
                    title = "${it.invoiceNumber} — ${it.customerName}",
                    subtitle = "${it.saleType.name} • ${FormatUtils.formatCurrency(it.grandTotal, curr)} • ${FormatUtils.formatDate(it.saleDate)}"
                )
            }
            com.example.ui.screens.ShopDataCollection.INSTALLMENT_CONTRACTS -> db.installmentDao().getContractsOnce().map {
                com.example.ui.screens.ShopDbRecordItem(
                    uuid = it.uuid,
                    title = "${it.invoiceNumber} — ${it.customerName}",
                    subtitle = "${it.productName} • Rem: ${FormatUtils.formatCurrency(it.remainingAmount, curr)} • ${it.status.name}"
                )
            }
            com.example.ui.screens.ShopDataCollection.INSTALLMENT_PAYMENTS -> db.installmentDao().getPaymentsOnce().map {
                com.example.ui.screens.ShopDbRecordItem(
                    uuid = it.uuid,
                    title = "${it.receiptNumber} — ${it.customerName}",
                    subtitle = "${it.invoiceNumber} • ${FormatUtils.formatCurrency(it.amountPaid, curr)} • ${FormatUtils.formatDate(it.paymentDate)}"
                )
            }
            com.example.ui.screens.ShopDataCollection.SUPPLIERS -> db.supplierDao().getAllOnce().map {
                com.example.ui.screens.ShopDbRecordItem(
                    uuid = it.uuid,
                    title = it.name,
                    subtitle = "${it.phone} • Purchased: ${FormatUtils.formatCurrency(it.totalPurchased, curr)}"
                )
            }
            com.example.ui.screens.ShopDataCollection.PURCHASES -> db.supplierDao().getPurchasesOnce().map {
                com.example.ui.screens.ShopDbRecordItem(
                    uuid = it.uuid,
                    title = "${it.invoiceNumber} — ${it.supplierName}",
                    subtitle = "${FormatUtils.formatCurrency(it.totalAmount, curr)} • ${FormatUtils.formatDate(it.purchaseDate)}"
                )
            }
            com.example.ui.screens.ShopDataCollection.SUPPLIER_PAYMENTS -> db.supplierDao().getSupplierPaymentsOnce().map {
                com.example.ui.screens.ShopDbRecordItem(
                    uuid = it.uuid,
                    title = it.supplierName,
                    subtitle = "${FormatUtils.formatCurrency(it.amount, curr)} • ${FormatUtils.formatDate(it.paymentDate)}"
                )
            }
            com.example.ui.screens.ShopDataCollection.EXPENSES -> db.accountingDao().getExpensesOnce().map {
                com.example.ui.screens.ShopDbRecordItem(
                    uuid = it.uuid,
                    title = "${it.category.name} — ${FormatUtils.formatCurrency(it.amount, curr)}",
                    subtitle = listOfNotNull(it.description.takeIf(String::isNotBlank), FormatUtils.formatDate(it.expenseDate)).joinToString(" • ")
                )
            }
            com.example.ui.screens.ShopDataCollection.CASHBOOK_ENTRIES -> db.accountingDao().getCashbookOnce().map {
                com.example.ui.screens.ShopDbRecordItem(
                    uuid = it.uuid,
                    title = "${it.type.name} (${it.category.name}) — ${FormatUtils.formatCurrency(it.amount, curr)}",
                    subtitle = listOfNotNull(it.description.takeIf(String::isNotBlank), FormatUtils.formatDate(it.entryDate)).joinToString(" • ")
                )
            }
            com.example.ui.screens.ShopDataCollection.RETURNS_WARRANTY -> db.returnWarrantyDao().getAllOnce().map {
                com.example.ui.screens.ShopDbRecordItem(
                    uuid = it.uuid,
                    title = "${it.productName} (${it.claimType.name})",
                    subtitle = listOfNotNull(it.customerName.takeIf(String::isNotBlank), it.status.name).joinToString(" • ")
                )
            }
        }
    }

    suspend fun deleteShopRecord(
        shop: ShopAccountEntity,
        collection: com.example.ui.screens.ShopDataCollection,
        uuid: String
    ) = withContext(Dispatchers.IO) {
        val db = ElectroPosDatabase.forShop(app, shop.dbName)
        when (collection) {
            com.example.ui.screens.ShopDataCollection.CUSTOMERS -> db.customerDao().deleteByUuid(uuid)
            com.example.ui.screens.ShopDataCollection.PRODUCTS -> db.productDao().deleteByUuid(uuid)
            com.example.ui.screens.ShopDataCollection.SALES -> db.saleDao().deleteByUuid(uuid)
            com.example.ui.screens.ShopDataCollection.INSTALLMENT_CONTRACTS -> db.installmentDao().deleteContractByUuid(uuid)
            com.example.ui.screens.ShopDataCollection.INSTALLMENT_PAYMENTS -> db.installmentDao().deletePaymentByUuid(uuid)
            com.example.ui.screens.ShopDataCollection.SUPPLIERS -> db.supplierDao().deleteSupplierByUuid(uuid)
            com.example.ui.screens.ShopDataCollection.PURCHASES -> db.supplierDao().deletePurchaseByUuid(uuid)
            com.example.ui.screens.ShopDataCollection.SUPPLIER_PAYMENTS -> db.supplierDao().deleteSupplierPaymentByUuid(uuid)
            com.example.ui.screens.ShopDataCollection.EXPENSES -> db.accountingDao().deleteExpenseByUuid(uuid)
            com.example.ui.screens.ShopDataCollection.CASHBOOK_ENTRIES -> db.accountingDao().deleteCashbookByUuid(uuid)
            com.example.ui.screens.ShopDataCollection.RETURNS_WARRANTY -> db.returnWarrantyDao().deleteByUuid(uuid)
        }
        val uid = currentDeveloperCloudUid()
        val fs = app.firestore
        if (!uid.isNullOrBlank() && fs != null) {
            SyncManager.deleteShopRecordFromFirestore(fs, uid, shop.shopId, collection.firestoreName, uuid)
        }
        refreshAllShopStats()
    }

    suspend fun clearShopCollection(
        shop: ShopAccountEntity,
        collection: com.example.ui.screens.ShopDataCollection
    ): Int = withContext(Dispatchers.IO) {
        val db = ElectroPosDatabase.forShop(app, shop.dbName)
        val localCount = when (collection) {
            com.example.ui.screens.ShopDataCollection.CUSTOMERS -> db.customerDao().getAllOnce().size.also { db.customerDao().clearAll() }
            com.example.ui.screens.ShopDataCollection.PRODUCTS -> db.productDao().getAllOnce().size.also { db.productDao().clearAll() }
            com.example.ui.screens.ShopDataCollection.SALES -> db.saleDao().getAllSalesOnce().size.also {
                db.saleDao().clearSaleItems()
                db.saleDao().clearSales()
            }
            com.example.ui.screens.ShopDataCollection.INSTALLMENT_CONTRACTS -> db.installmentDao().getContractsOnce().size.also {
                db.installmentDao().clearSchedules()
                db.installmentDao().clearContracts()
            }
            com.example.ui.screens.ShopDataCollection.INSTALLMENT_PAYMENTS -> db.installmentDao().getPaymentsOnce().size.also { db.installmentDao().clearPayments() }
            com.example.ui.screens.ShopDataCollection.SUPPLIERS -> db.supplierDao().getAllOnce().size.also { db.supplierDao().clearSuppliers() }
            com.example.ui.screens.ShopDataCollection.PURCHASES -> db.supplierDao().getPurchasesOnce().size.also { db.supplierDao().clearPurchases() }
            com.example.ui.screens.ShopDataCollection.SUPPLIER_PAYMENTS -> db.supplierDao().getSupplierPaymentsOnce().size.also { db.supplierDao().clearSupplierPayments() }
            com.example.ui.screens.ShopDataCollection.EXPENSES -> db.accountingDao().getExpensesOnce().size.also { db.accountingDao().clearExpenses() }
            com.example.ui.screens.ShopDataCollection.CASHBOOK_ENTRIES -> db.accountingDao().getCashbookOnce().size.also { db.accountingDao().clearCashbook() }
            com.example.ui.screens.ShopDataCollection.RETURNS_WARRANTY -> db.returnWarrantyDao().getAllOnce().size.also { db.returnWarrantyDao().clearAll() }
        }
        val uid = currentDeveloperCloudUid()
        val fs = app.firestore
        var cloudDeleted = 0
        if (!uid.isNullOrBlank() && fs != null) {
            cloudDeleted = SyncManager.clearShopCollectionFromFirestore(fs, uid, shop.shopId, collection.firestoreName).getOrDefault(0)
        }
        refreshAllShopStats()
        maxOf(localCount, cloudDeleted)
    }

    fun enterShopAsAdmin(shop: ShopAccountEntity) {
        stopObservingLiveShopStatus()
        _portalSession.value = PortalSession.ShopSession(shop = shop, isAdminImpersonating = true)
    }

    fun exitImpersonationToAdmin() {
        stopObservingLiveShopStatus()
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
        stopObservingLiveShopStatus()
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
        if (cleanEmail != AUTHORIZED_OWNER_EMAIL) {
            onError("Developer Admin email must stay $AUTHORIZED_OWNER_EMAIL.")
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
            val uid = currentDeveloperCloudUid()
            val fs = app.firestore
            if (!uid.isNullOrBlank() && fs != null) {
                launch { SyncManager.syncAdminProfileToFirestore(fs, uid, updated) }
            }
            _portalSession.value = PortalSession.SuperAdmin(updated.adminEmail)
            _adminMessages.tryEmit("Developer Admin credentials updated.")
            onSuccess()
        }
    }

    fun onCloudConnected(uid: String? = currentDeveloperCloudUid()) {
        val targetUid = uid?.takeIf { it.isNotBlank() } ?: currentDeveloperCloudUid() ?: return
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
                        SyncManager.syncShopDirectoryEntry(fs, targetUid, shop)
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
                    SyncManager.syncShopDirectoryEntry(fs, targetUid, activeShop)
                    val db = ElectroPosDatabase.forShop(app, activeShop.dbName)
                    app.syncManagerForShop(db, activeShop).pullFromCloudFirestore(targetUid)
                }
                val finalShops = vaultDao.getShopsOnce()
                refreshAllShopStats(finalShops)
                _adminMessages.tryEmit("Published & synced ${finalShops.size} shops for multi-device login.")
            } finally {
                _isSyncingCloud.value = false
            }
        }
    }

    fun syncAllShopsToCloud(uid: String) {
        val fs = app.firestore
        if (fs == null || uid.isBlank() || !isDeveloperAuthValid()) {
            _adminMessages.tryEmit("Connect developer Google ($AUTHORIZED_OWNER_EMAIL) first to sync shops.")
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
                    SyncManager.syncShopDirectoryEntry(fs, uid, shop)
                        .onFailure {
                            _adminMessages.tryEmit("Directory sync error (${shop.shopName}): ${it.localizedMessage}")
                            return@launch
                        }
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
                _adminMessages.tryEmit("Published ${shops.size} shops for all mobile logins ($totalItemsSynced records synced).")
            } finally {
                _isSyncingCloud.value = false
            }
        }
    }

    fun restoreAllShopsFromCloud(uid: String) {
        val fs = app.firestore
        if (fs == null || uid.isBlank() || !isDeveloperAuthValid()) {
            _adminMessages.tryEmit("Connect developer Google ($AUTHORIZED_OWNER_EMAIL) first to restore shops.")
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
                    SyncManager.syncShopDirectoryEntry(fs, uid, mergedShop)
                    val db = ElectroPosDatabase.forShop(app, mergedShop.dbName)
                    val sm = app.syncManagerForShop(db, mergedShop)
                    restoredRecords += sm.pullFromCloudFirestore(uid).getOrDefault(0)
                }
                refreshAllShopStats()
                _adminMessages.tryEmit("Restored ${cloudShops.size} shops & $restoredRecords records from Cloud.")
            } finally {
                _isSyncingCloud.value = false
            }
        }
    }
}
