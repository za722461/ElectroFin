package com.example.data.sync

import com.example.admin.AdminCredentialEntity
import com.example.admin.ShopAccountEntity
import com.example.data.local.*
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.util.SecurityUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class SyncSummary(
    val pendingCount: Int,
    val syncedCount: Int,
    val statusMessage: String
)

class SyncManager(
    private val db: ElectroPosDatabase,
    private val firestore: FirebaseFirestore? = null,
    private val shopId: String = "default_shop"
) {
    private val syncMutex = Mutex()
    private val safeShopId: String = sanitizeDocId(shopId)
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun countPendingItems(): Int = withContext(Dispatchers.IO) {
        db.productDao().getPendingSync().size +
            db.customerDao().getPendingSync().size +
            db.supplierDao().getPendingSync().size +
            db.supplierDao().getPendingPurchases().size +
            db.supplierDao().getPendingSupplierPayments().size +
            db.saleDao().getPendingSync().size +
            db.installmentDao().getPendingContracts().size +
            db.installmentDao().getPendingPayments().size +
            db.accountingDao().getPendingExpenses().size +
            db.accountingDao().getPendingCashbook().size +
            db.returnWarrantyDao().getPendingSync().size
    }

    suspend fun syncPendingToServer(
        isOnline: Boolean,
        serverUrl: String,
        authToken: String,
        shopName: String = ""
    ): SyncSummary = syncMutex.withLock {
        withContext(Dispatchers.IO) {
            val products = db.productDao().getPendingSync()
            val customers = db.customerDao().getPendingSync()
            val suppliers = db.supplierDao().getPendingSync()
            val purchases = db.supplierDao().getPendingPurchases()
            val supplierPayments = db.supplierDao().getPendingSupplierPayments()
            val sales = db.saleDao().getPendingSync()
            val contracts = db.installmentDao().getPendingContracts()
            val payments = db.installmentDao().getPendingPayments()
            val expenses = db.accountingDao().getPendingExpenses()
            val cashbook = db.accountingDao().getPendingCashbook()
            val returnsWarranty = db.returnWarrantyDao().getPendingSync()

            val totalPending = products.size + customers.size + suppliers.size +
                purchases.size + supplierPayments.size + sales.size +
                contracts.size + payments.size + expenses.size + cashbook.size +
                returnsWarranty.size

            val hasCustomServer = serverUrl.trim().isNotBlank()

            if (totalPending == 0) {
                return@withContext SyncSummary(
                    0,
                    0,
                    if (hasCustomServer) "All records synced live with Node.js Server."
                    else "All records synced live with Cloud Firestore."
                )
            }

            if (!isOnline) {
                db.securityAdminDao().insertSyncHistory(
                    SyncHistoryEntity(
                        itemsSynced = 0,
                        status = "OFFLINE_QUEUED",
                        endpoint = when {
                            hasCustomServer -> serverUrl.trim()
                            firestore != null -> "Cloud Firestore"
                            else -> "Local SQLite Queue"
                        },
                        message = "Offline: $totalPending transactions queued safely in SQLite."
                    )
                )
                return@withContext SyncSummary(totalPending, 0, "Offline — $totalPending items queued safely in SQLite.")
            }

            // Primary Custom Node.js Backend Path (NO Google Sign-In Required!)
            if (hasCustomServer) {
                return@withContext syncToRestServer(
                    serverUrl = serverUrl.trim(),
                    authToken = authToken.trim(),
                    shopName = shopName,
                    products = products,
                    customers = customers,
                    suppliers = suppliers,
                    purchases = purchases,
                    supplierPayments = supplierPayments,
                    sales = sales,
                    contracts = contracts,
                    payments = payments,
                    expenses = expenses,
                    cashbook = cashbook,
                    returnsWarranty = returnsWarranty,
                    totalPending = totalPending
                )
            }

            // Secondary Cloud Path: Live Firebase Firestore (Requires Google Sign-In)
            if (firestore != null) {
                val uid = try {
                    Firebase.auth.currentUser?.uid
                } catch (_: Exception) {
                    null
                }
                if (uid.isNullOrBlank()) {
                    return@withContext SyncSummary(
                        totalPending,
                        0,
                        "Saved safely on phone! Add your Node.js Server URL in Settings → Cloud Sync (no Google needed), or connect Google Backup ($totalPending pending)."
                    )
                }
                return@withContext syncToFirestoreInternal(
                    uid = uid,
                    firestore = firestore,
                    products = products,
                    customers = customers,
                    suppliers = suppliers,
                    purchases = purchases,
                    supplierPayments = supplierPayments,
                    sales = sales,
                    contracts = contracts,
                    payments = payments,
                    expenses = expenses,
                    cashbook = cashbook,
                    returnsWarranty = returnsWarranty
                )
            }

            SyncSummary(totalPending, 0, "Saved locally ($totalPending pending).")
        }
    }

    private suspend fun syncToFirestoreInternal(
        uid: String,
        firestore: FirebaseFirestore,
        products: List<ProductEntity>,
        customers: List<CustomerEntity>,
        suppliers: List<SupplierEntity>,
        purchases: List<PurchaseEntity>,
        supplierPayments: List<SupplierPaymentEntity>,
        sales: List<SaleEntity>,
        contracts: List<InstallmentContractEntity>,
        payments: List<InstallmentPaymentEntity>,
        expenses: List<ExpenseEntity>,
        cashbook: List<CashbookEntryEntity>,
        returnsWarranty: List<ReturnWarrantyEntity>
    ): SyncSummary {
        var syncedCount = 0
        var lastError: String? = null
        val userDoc = firestore.collection("users").document(uid).collection("shops").document(safeShopId)

        suspend fun <T> pushBatch(
            collection: String,
            items: List<T>,
            uuidSelector: (T) -> String,
            buildUpdate: (T) -> Map<String, Any>,
            buildCreate: (T) -> Map<String, Any>,
            markDaoSynced: suspend (List<String>) -> Unit
        ) {
            if (items.isEmpty()) return
            val succeededUuids = mutableListOf<String>()
            for (item in items) {
                val docId = sanitizeDocId(uuidSelector(item))
                val docRef = userDoc.collection(collection).document(docId)
                try {
                    val existingSnap = docRef.get().await()
                    if (!existingSnap.exists()) {
                        docRef.set(buildCreate(item)).await()
                    } else {
                        docRef.update(buildUpdate(item)).await()
                    }
                    succeededUuids.add(uuidSelector(item))
                    syncedCount++
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.WRITE, docRef.path)
                    lastError = e.localizedMessage ?: "Firestore sync error"
                }
            }
            if (succeededUuids.isNotEmpty()) {
                markDaoSynced(succeededUuids)
            }
        }

        pushBatch(
            collection = "products",
            items = products,
            uuidSelector = { it.uuid },
            buildUpdate = { p ->
                mapOf(
                    "name" to p.name.ifBlank { "Item" }.take(200),
                    "category" to p.category.name.take(64),
                    "brand" to p.brand.take(200),
                    "modelNumber" to p.modelNumber.take(200),
                    "barcode" to p.barcode.take(200),
                    "serialOrImei" to p.serialOrImei.take(500),
                    "variations" to p.variations.take(500),
                    "purchasePrice" to p.purchasePrice.coerceAtLeast(0.0),
                    "wholesalePrice" to p.wholesalePrice.coerceAtLeast(0.0),
                    "retailPrice" to p.retailPrice.coerceAtLeast(0.0),
                    "installmentPrice" to p.installmentPrice.coerceAtLeast(0.0),
                    "stockQty" to p.stockQty,
                    "minStockAlert" to p.minStockAlert,
                    "warrantyMonths" to p.warrantyMonths,
                    "supplierName" to p.supplierName.take(200),
                    "description" to p.description.take(1000),
                    "clientUpdatedAt" to p.updatedAt,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            },
            buildCreate = { p ->
                mapOf(
                    "userId" to uid,
                    "uuid" to sanitizeDocId(p.uuid),
                    "name" to p.name.ifBlank { "Item" }.take(200),
                    "category" to p.category.name.take(64),
                    "brand" to p.brand.take(200),
                    "modelNumber" to p.modelNumber.take(200),
                    "barcode" to p.barcode.take(200),
                    "serialOrImei" to p.serialOrImei.take(500),
                    "variations" to p.variations.take(500),
                    "purchasePrice" to p.purchasePrice.coerceAtLeast(0.0),
                    "wholesalePrice" to p.wholesalePrice.coerceAtLeast(0.0),
                    "retailPrice" to p.retailPrice.coerceAtLeast(0.0),
                    "installmentPrice" to p.installmentPrice.coerceAtLeast(0.0),
                    "stockQty" to p.stockQty,
                    "minStockAlert" to p.minStockAlert,
                    "warrantyMonths" to p.warrantyMonths,
                    "supplierName" to p.supplierName.take(200),
                    "description" to p.description.take(1000),
                    "clientUpdatedAt" to p.updatedAt,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            },
            markDaoSynced = { db.productDao().markSynced(it) }
        )

        pushBatch(
            collection = "customers",
            items = customers,
            uuidSelector = { it.uuid },
            buildUpdate = { c ->
                mapOf(
                    "name" to c.name.ifBlank { "Customer" }.take(200),
                    "fatherName" to c.fatherName.take(200),
                    "cnic" to c.cnic.take(64),
                    "mobile" to c.mobile.ifBlank { "N/A" }.take(64),
                    "whatsapp" to c.whatsapp.take(64),
                    "address" to c.address.take(500),
                    "city" to c.city.take(128),
                    "guarantorName" to c.guarantorName.take(200),
                    "guarantorCnic" to c.guarantorCnic.take(64),
                    "guarantorPhone" to c.guarantorPhone.take(64),
                    "guarantorAddress" to c.guarantorAddress.take(500),
                    "clientUpdatedAt" to c.updatedAt,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            },
            buildCreate = { c ->
                mapOf(
                    "userId" to uid,
                    "uuid" to sanitizeDocId(c.uuid),
                    "name" to c.name.ifBlank { "Customer" }.take(200),
                    "fatherName" to c.fatherName.take(200),
                    "cnic" to c.cnic.take(64),
                    "mobile" to c.mobile.ifBlank { "N/A" }.take(64),
                    "whatsapp" to c.whatsapp.take(64),
                    "address" to c.address.take(500),
                    "city" to c.city.take(128),
                    "guarantorName" to c.guarantorName.take(200),
                    "guarantorCnic" to c.guarantorCnic.take(64),
                    "guarantorPhone" to c.guarantorPhone.take(64),
                    "guarantorAddress" to c.guarantorAddress.take(500),
                    "clientUpdatedAt" to c.updatedAt,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            },
            markDaoSynced = { db.customerDao().markSynced(it) }
        )

        pushBatch(
            collection = "suppliers",
            items = suppliers,
            uuidSelector = { it.uuid },
            buildUpdate = { s ->
                mapOf(
                    "name" to s.name.ifBlank { "Supplier" }.take(200),
                    "contactPerson" to s.contactPerson.take(200),
                    "phone" to s.phone.ifBlank { "N/A" }.take(64),
                    "email" to s.email.take(200),
                    "address" to s.address.take(500),
                    "totalPurchased" to s.totalPurchased.coerceAtLeast(0.0),
                    "totalPaid" to s.totalPaid.coerceAtLeast(0.0),
                    "clientUpdatedAt" to s.updatedAt,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            },
            buildCreate = { s ->
                mapOf(
                    "userId" to uid,
                    "uuid" to sanitizeDocId(s.uuid),
                    "name" to s.name.ifBlank { "Supplier" }.take(200),
                    "contactPerson" to s.contactPerson.take(200),
                    "phone" to s.phone.ifBlank { "N/A" }.take(64),
                    "email" to s.email.take(200),
                    "address" to s.address.take(500),
                    "totalPurchased" to s.totalPurchased.coerceAtLeast(0.0),
                    "totalPaid" to s.totalPaid.coerceAtLeast(0.0),
                    "clientUpdatedAt" to s.updatedAt,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            },
            markDaoSynced = { db.supplierDao().markSynced(it) }
        )

        pushBatch(
            collection = "sales",
            items = sales,
            uuidSelector = { it.uuid },
            buildUpdate = { s ->
                mapOf(
                    "status" to s.status.ifBlank { "COMPLETED" }.take(64),
                    "paidAmount" to s.paidAmount.coerceAtLeast(0.0),
                    "remainingAmount" to s.remainingAmount,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            },
            buildCreate = { s ->
                mapOf(
                    "userId" to uid,
                    "uuid" to sanitizeDocId(s.uuid),
                    "invoiceNumber" to s.invoiceNumber.ifBlank { "INV" }.take(128),
                    "saleType" to s.saleType.name,
                    "customerName" to s.customerName.take(200),
                    "customerPhone" to s.customerPhone.take(64),
                    "subtotal" to s.subtotal,
                    "discountAmount" to s.discountAmount,
                    "grandTotal" to s.grandTotal.coerceAtLeast(0.0),
                    "paidAmount" to s.paidAmount.coerceAtLeast(0.0),
                    "remainingAmount" to s.remainingAmount,
                    "totalCost" to s.totalCost,
                    "profitAmount" to s.profitAmount,
                    "paymentMethod" to s.paymentMethod.name.take(64),
                    "saleDate" to s.saleDate,
                    "cashierName" to s.cashierName.take(200),
                    "status" to s.status.ifBlank { "COMPLETED" }.take(64),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            },
            markDaoSynced = { db.saleDao().markSynced(it) }
        )

        pushBatch(
            collection = "installment_contracts",
            items = contracts,
            uuidSelector = { it.uuid },
            buildUpdate = { c ->
                mapOf(
                    "totalPaidTowardInstallments" to c.totalPaidTowardInstallments,
                    "status" to c.status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            },
            buildCreate = { c ->
                mapOf(
                    "userId" to uid,
                    "uuid" to sanitizeDocId(c.uuid),
                    "invoiceNumber" to c.invoiceNumber.ifBlank { "EMI" }.take(128),
                    "customerName" to c.customerName.ifBlank { "Customer" }.take(200),
                    "customerFatherName" to c.customerFatherName.take(200),
                    "customerCnic" to c.customerCnic.take(64),
                    "customerPhone" to c.customerPhone.ifBlank { "N/A" }.take(64),
                    "customerAddress" to c.customerAddress.take(500),
                    "guarantorName" to c.guarantorName.take(200),
                    "guarantorCnic" to c.guarantorCnic.take(64),
                    "guarantorPhone" to c.guarantorPhone.take(64),
                    "guarantorAddress" to c.guarantorAddress.take(500),
                    "productName" to c.productName.ifBlank { "Product" }.take(200),
                    "productBrand" to c.productBrand.take(200),
                    "productModel" to c.productModel.take(200),
                    "productSerialOrImei" to c.productSerialOrImei.take(500),
                    "productPurchasePrice" to c.productPurchasePrice,
                    "cashSalePrice" to c.cashSalePrice,
                    "installmentSalePrice" to c.installmentSalePrice,
                    "specialDiscount" to c.specialDiscount,
                    "downPayment" to c.downPayment,
                    "advancePayment" to c.advancePayment,
                    "remainingAmount" to c.remainingAmount.coerceAtLeast(0.0),
                    "totalPaidTowardInstallments" to c.totalPaidTowardInstallments,
                    "numberOfInstallments" to c.numberOfInstallments,
                    "frequency" to c.frequency.name.take(64),
                    "installmentAmount" to c.installmentAmount,
                    "lateFeePerDay" to c.lateFeePerDay,
                    "startDate" to c.startDate,
                    "firstDueDate" to c.firstDueDate,
                    "status" to c.status.name,
                    "agreementDate" to c.agreementDate,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            },
            markDaoSynced = { db.installmentDao().markContractsSynced(it) }
        )

        pushBatch(
            collection = "installment_payments",
            items = payments,
            uuidSelector = { it.uuid },
            buildUpdate = { p ->
                mapOf(
                    "notes" to p.notes.take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            },
            buildCreate = { p ->
                mapOf(
                    "userId" to uid,
                    "uuid" to sanitizeDocId(p.uuid),
                    "invoiceNumber" to p.invoiceNumber.ifBlank { "EMI" }.take(128),
                    "receiptNumber" to p.receiptNumber.ifBlank { "RCP" }.take(128),
                    "customerName" to p.customerName.take(200),
                    "amountPaid" to p.amountPaid.coerceAtLeast(0.0),
                    "lateFeePaid" to p.lateFeePaid,
                    "paymentMethod" to p.paymentMethod.name.take(64),
                    "paymentDate" to p.paymentDate,
                    "collectedBy" to p.collectedBy.take(200),
                    "notes" to p.notes.take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            },
            markDaoSynced = { db.installmentDao().markPaymentsSynced(it) }
        )

        pushBatch(
            collection = "expenses",
            items = expenses,
            uuidSelector = { it.uuid },
            buildUpdate = { e ->
                mapOf(
                    "category" to e.category.name.take(64),
                    "amount" to e.amount.coerceAtLeast(0.0),
                    "description" to e.description.take(500),
                    "paymentMethod" to e.paymentMethod.name.take(64),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            },
            buildCreate = { e ->
                mapOf(
                    "userId" to uid,
                    "uuid" to sanitizeDocId(e.uuid),
                    "category" to e.category.name.take(64),
                    "amount" to e.amount.coerceAtLeast(0.0),
                    "description" to e.description.take(500),
                    "paymentMethod" to e.paymentMethod.name.take(64),
                    "expenseDate" to e.expenseDate,
                    "recordedBy" to e.recordedBy.take(200),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            },
            markDaoSynced = { db.accountingDao().markExpensesSynced(it) }
        )

        pushBatch(
            collection = "cashbook_entries",
            items = cashbook,
            uuidSelector = { it.uuid },
            buildUpdate = { c ->
                mapOf(
                    "description" to c.description.take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            },
            buildCreate = { c ->
                mapOf(
                    "userId" to uid,
                    "uuid" to sanitizeDocId(c.uuid),
                    "entryDate" to c.entryDate,
                    "type" to c.type.name,
                    "category" to c.category.name.take(64),
                    "debitAccount" to c.debitAccount.take(128),
                    "creditAccount" to c.creditAccount.take(128),
                    "amount" to c.amount.coerceAtLeast(0.0),
                    "paymentMethod" to c.paymentMethod.name.take(64),
                    "referenceId" to c.referenceId.take(128),
                    "description" to c.description.take(500),
                    "createdBy" to c.createdBy.take(200),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            },
            markDaoSynced = { db.accountingDao().markCashbookSynced(it) }
        )

        pushBatch(
            collection = "purchases",
            items = purchases,
            uuidSelector = { it.uuid },
            buildUpdate = { p ->
                mapOf(
                    "paidAmount" to p.paidAmount.coerceAtLeast(0.0),
                    "notes" to p.notes.take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            },
            buildCreate = { p ->
                mapOf(
                    "userId" to uid,
                    "uuid" to sanitizeDocId(p.uuid),
                    "invoiceNumber" to p.invoiceNumber.ifBlank { "PUR" }.take(128),
                    "supplierName" to p.supplierName.ifBlank { "Supplier" }.take(200),
                    "totalAmount" to p.totalAmount.coerceAtLeast(0.0),
                    "paidAmount" to p.paidAmount.coerceAtLeast(0.0),
                    "paymentMethod" to p.paymentMethod.name.take(64),
                    "purchaseDate" to p.purchaseDate,
                    "notes" to p.notes.take(500),
                    "createdBy" to p.createdBy.take(200),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            },
            markDaoSynced = { db.supplierDao().markPurchasesSynced(it) }
        )

        pushBatch(
            collection = "supplier_payments",
            items = supplierPayments,
            uuidSelector = { it.uuid },
            buildUpdate = { sp ->
                mapOf(
                    "reference" to sp.reference.take(200),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            },
            buildCreate = { sp ->
                mapOf(
                    "userId" to uid,
                    "uuid" to sanitizeDocId(sp.uuid),
                    "supplierName" to sp.supplierName.ifBlank { "Supplier" }.take(200),
                    "amount" to sp.amount.coerceAtLeast(0.0),
                    "paymentMethod" to sp.paymentMethod.name.take(64),
                    "reference" to sp.reference.take(200),
                    "paymentDate" to sp.paymentDate,
                    "recordedBy" to sp.recordedBy.take(200),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            },
            markDaoSynced = { db.supplierDao().markSupplierPaymentsSynced(it) }
        )

        pushBatch(
            collection = "returns_warranty",
            items = returnsWarranty,
            uuidSelector = { it.uuid },
            buildUpdate = { r ->
                mapOf(
                    "status" to r.status.name,
                    "repairNotes" to r.repairNotes.take(1000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            },
            buildCreate = { r ->
                mapOf(
                    "userId" to uid,
                    "uuid" to sanitizeDocId(r.uuid),
                    "invoiceNumber" to r.invoiceNumber.take(128),
                    "productName" to r.productName.ifBlank { "Product" }.take(200),
                    "serialOrImei" to r.serialOrImei.take(500),
                    "customerName" to r.customerName.take(200),
                    "claimType" to r.claimType.name.take(64),
                    "condition" to r.condition.name.take(64),
                    "quantity" to r.quantity.coerceAtLeast(1),
                    "refundAmount" to r.refundAmount.coerceAtLeast(0.0),
                    "repairNotes" to r.repairNotes.take(1000),
                    "status" to r.status.name,
                    "handledBy" to r.handledBy.take(200),
                    "clientCreatedAt" to r.createdAt,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            },
            markDaoSynced = { db.returnWarrantyDao().markSynced(it) }
        )

        val remainingPending = countPendingItems()
        val status = when {
            remainingPending == 0 -> "SUCCESS"
            syncedCount > 0 -> "PARTIAL"
            else -> "FAILED"
        }
        val msg = when {
            remainingPending == 0 -> "Live synced $syncedCount records to Cloud Firestore."
            lastError != null -> "Synced $syncedCount items; $remainingPending pending ($lastError)."
            else -> "Synced $syncedCount items; $remainingPending pending."
        }
        db.securityAdminDao().insertSyncHistory(
            SyncHistoryEntity(
                itemsSynced = syncedCount,
                status = status,
                endpoint = "Cloud Firestore (Live)",
                message = msg
            )
        )
        return SyncSummary(remainingPending, syncedCount, msg)
    }

    suspend fun pullFromCloudFirestore(uid: String): Result<Int> = syncMutex.withLock {
        withContext(Dispatchers.IO) {
            val fs = firestore ?: return@withContext Result.failure(IllegalStateException("Firestore unavailable"))
            if (uid.isBlank()) return@withContext Result.failure(IllegalStateException("Cloud Sync sign-in required"))
            val userDoc = fs.collection("users").document(uid).collection("shops").document(safeShopId)
            var restored = 0

            try {
                // 1. Products
                val prodSnap = userDoc.collection("products").get().await()
                for (doc in prodSnap.documents) {
                    val data = doc.data ?: continue
                    val uuid = (data["uuid"] as? String)?.ifBlank { doc.id } ?: doc.id
                    if (db.productDao().getByUuid(uuid) == null) {
                        db.productDao().insert(
                            ProductEntity(
                                uuid = uuid,
                                name = (data["name"] as? String) ?: "Item",
                                category = enumValues<ProductCategory>().firstOrNull { it.name == (data["category"] as? String) }
                                    ?: ProductCategory.OTHER,
                                brand = (data["brand"] as? String) ?: "",
                                modelNumber = (data["modelNumber"] as? String) ?: "",
                                barcode = (data["barcode"] as? String) ?: "",
                                serialOrImei = (data["serialOrImei"] as? String) ?: "",
                                variations = (data["variations"] as? String) ?: "",
                                purchasePrice = (data["purchasePrice"] as? Number)?.toDouble() ?: 0.0,
                                wholesalePrice = (data["wholesalePrice"] as? Number)?.toDouble() ?: 0.0,
                                retailPrice = (data["retailPrice"] as? Number)?.toDouble() ?: 0.0,
                                installmentPrice = (data["installmentPrice"] as? Number)?.toDouble() ?: 0.0,
                                stockQty = (data["stockQty"] as? Number)?.toInt() ?: 0,
                                minStockAlert = (data["minStockAlert"] as? Number)?.toInt() ?: 3,
                                warrantyMonths = (data["warrantyMonths"] as? Number)?.toInt() ?: 12,
                                supplierName = (data["supplierName"] as? String) ?: "",
                                description = (data["description"] as? String) ?: "",
                                syncStatus = SyncStatus.SYNCED,
                                updatedAt = (data["clientUpdatedAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
                            )
                        )
                        restored++
                    }
                }

                // 2. Customers
                val custSnap = userDoc.collection("customers").get().await()
                for (doc in custSnap.documents) {
                    val data = doc.data ?: continue
                    val uuid = (data["uuid"] as? String)?.ifBlank { doc.id } ?: doc.id
                    if (db.customerDao().getByUuid(uuid) == null) {
                        db.customerDao().insert(
                            CustomerEntity(
                                uuid = uuid,
                                name = (data["name"] as? String) ?: "Customer",
                                fatherName = (data["fatherName"] as? String) ?: "",
                                cnic = (data["cnic"] as? String) ?: "",
                                mobile = (data["mobile"] as? String) ?: "",
                                whatsapp = (data["whatsapp"] as? String) ?: "",
                                address = (data["address"] as? String) ?: "",
                                city = (data["city"] as? String) ?: "",
                                guarantorName = (data["guarantorName"] as? String) ?: "",
                                guarantorCnic = (data["guarantorCnic"] as? String) ?: "",
                                guarantorPhone = (data["guarantorPhone"] as? String) ?: "",
                                guarantorAddress = (data["guarantorAddress"] as? String) ?: "",
                                syncStatus = SyncStatus.SYNCED,
                                updatedAt = (data["clientUpdatedAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
                            )
                        )
                        restored++
                    }
                }

                // 3. Suppliers
                val supSnap = userDoc.collection("suppliers").get().await()
                for (doc in supSnap.documents) {
                    val data = doc.data ?: continue
                    val uuid = (data["uuid"] as? String)?.ifBlank { doc.id } ?: doc.id
                    if (db.supplierDao().getByUuid(uuid) == null) {
                        db.supplierDao().insert(
                            SupplierEntity(
                                uuid = uuid,
                                name = (data["name"] as? String) ?: "Supplier",
                                contactPerson = (data["contactPerson"] as? String) ?: "",
                                phone = (data["phone"] as? String) ?: "",
                                email = (data["email"] as? String) ?: "",
                                address = (data["address"] as? String) ?: "",
                                totalPurchased = (data["totalPurchased"] as? Number)?.toDouble() ?: 0.0,
                                totalPaid = (data["totalPaid"] as? Number)?.toDouble() ?: 0.0,
                                syncStatus = SyncStatus.SYNCED,
                                updatedAt = (data["clientUpdatedAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
                            )
                        )
                        restored++
                    }
                }

                // 4. Sales
                val salesSnap = userDoc.collection("sales").get().await()
                for (doc in salesSnap.documents) {
                    val data = doc.data ?: continue
                    val uuid = (data["uuid"] as? String)?.ifBlank { doc.id } ?: doc.id
                    if (db.saleDao().getSaleByUuid(uuid) == null) {
                        db.saleDao().insertSale(
                            SaleEntity(
                                uuid = uuid,
                                invoiceNumber = (data["invoiceNumber"] as? String) ?: "INV-$uuid",
                                saleType = enumValues<SaleType>().firstOrNull { it.name == (data["saleType"] as? String) }
                                    ?: SaleType.CASH,
                                customerName = (data["customerName"] as? String) ?: "Customer",
                                customerPhone = (data["customerPhone"] as? String) ?: "",
                                subtotal = (data["subtotal"] as? Number)?.toDouble() ?: 0.0,
                                discountAmount = (data["discountAmount"] as? Number)?.toDouble() ?: 0.0,
                                grandTotal = (data["grandTotal"] as? Number)?.toDouble() ?: 0.0,
                                paidAmount = (data["paidAmount"] as? Number)?.toDouble() ?: 0.0,
                                remainingAmount = (data["remainingAmount"] as? Number)?.toDouble() ?: 0.0,
                                totalCost = (data["totalCost"] as? Number)?.toDouble() ?: 0.0,
                                profitAmount = (data["profitAmount"] as? Number)?.toDouble() ?: 0.0,
                                paymentMethod = enumValues<PaymentMethod>().firstOrNull { it.name == (data["paymentMethod"] as? String) }
                                    ?: PaymentMethod.CASH,
                                saleDate = (data["saleDate"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                                cashierName = (data["cashierName"] as? String) ?: "Shop Owner",
                                status = (data["status"] as? String) ?: "COMPLETED",
                                syncStatus = SyncStatus.SYNCED
                            )
                        )
                        restored++
                    }
                }

                // 5. Expenses
                val expSnap = userDoc.collection("expenses").get().await()
                for (doc in expSnap.documents) {
                    val data = doc.data ?: continue
                    val uuid = (data["uuid"] as? String)?.ifBlank { doc.id } ?: doc.id
                    if (db.accountingDao().getExpenseByUuid(uuid) == null) {
                        db.accountingDao().insertExpense(
                            ExpenseEntity(
                                uuid = uuid,
                                category = enumValues<ExpenseCategory>().firstOrNull { it.name == (data["category"] as? String) }
                                    ?: ExpenseCategory.OTHER,
                                amount = (data["amount"] as? Number)?.toDouble() ?: 0.0,
                                description = (data["description"] as? String) ?: "",
                                paymentMethod = enumValues<PaymentMethod>().firstOrNull { it.name == (data["paymentMethod"] as? String) }
                                    ?: PaymentMethod.CASH,
                                expenseDate = (data["expenseDate"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                                recordedBy = (data["recordedBy"] as? String) ?: "Shop Owner",
                                syncStatus = SyncStatus.SYNCED
                            )
                        )
                        restored++
                    }
                }

                // 6. Cashbook
                val cbSnap = userDoc.collection("cashbook_entries").get().await()
                for (doc in cbSnap.documents) {
                    val data = doc.data ?: continue
                    val uuid = (data["uuid"] as? String)?.ifBlank { doc.id } ?: doc.id
                    if (db.accountingDao().getCashbookByUuid(uuid) == null) {
                        db.accountingDao().insertCashbook(
                            CashbookEntryEntity(
                                uuid = uuid,
                                entryDate = (data["entryDate"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                                type = enumValues<CashbookType>().firstOrNull { it.name == (data["type"] as? String) }
                                    ?: CashbookType.CASH_IN,
                                category = enumValues<CashbookCategory>().firstOrNull { it.name == (data["category"] as? String) }
                                    ?: CashbookCategory.CASH_ADJUSTMENT,
                                debitAccount = (data["debitAccount"] as? String) ?: "",
                                creditAccount = (data["creditAccount"] as? String) ?: "",
                                amount = (data["amount"] as? Number)?.toDouble() ?: 0.0,
                                paymentMethod = enumValues<PaymentMethod>().firstOrNull { it.name == (data["paymentMethod"] as? String) }
                                    ?: PaymentMethod.CASH,
                                referenceId = (data["referenceId"] as? String) ?: "",
                                description = (data["description"] as? String) ?: "",
                                createdBy = (data["createdBy"] as? String) ?: "Shop Owner",
                                syncStatus = SyncStatus.SYNCED
                            )
                        )
                        restored++
                    }
                }

                // 7. Installment Contracts
                val conSnap = userDoc.collection("installment_contracts").get().await()
                for (doc in conSnap.documents) {
                    val data = doc.data ?: continue
                    val uuid = (data["uuid"] as? String)?.ifBlank { doc.id } ?: doc.id
                    if (db.installmentDao().getContractByUuid(uuid) == null) {
                        db.installmentDao().insertContract(
                            InstallmentContractEntity(
                                uuid = uuid,
                                saleId = 0L,
                                invoiceNumber = (data["invoiceNumber"] as? String) ?: "EMI-$uuid",
                                customerId = 0L,
                                customerName = (data["customerName"] as? String) ?: "Customer",
                                customerFatherName = (data["customerFatherName"] as? String) ?: "",
                                customerCnic = (data["customerCnic"] as? String) ?: "",
                                customerPhone = (data["customerPhone"] as? String) ?: "",
                                customerAddress = (data["customerAddress"] as? String) ?: "",
                                guarantorName = (data["guarantorName"] as? String) ?: "",
                                guarantorCnic = (data["guarantorCnic"] as? String) ?: "",
                                guarantorPhone = (data["guarantorPhone"] as? String) ?: "",
                                guarantorAddress = (data["guarantorAddress"] as? String) ?: "",
                                productId = 0L,
                                productName = (data["productName"] as? String) ?: "Product",
                                productBrand = (data["productBrand"] as? String) ?: "",
                                productModel = (data["productModel"] as? String) ?: "",
                                productSerialOrImei = (data["productSerialOrImei"] as? String) ?: "",
                                productPurchasePrice = (data["productPurchasePrice"] as? Number)?.toDouble() ?: 0.0,
                                cashSalePrice = (data["cashSalePrice"] as? Number)?.toDouble() ?: 0.0,
                                installmentSalePrice = (data["installmentSalePrice"] as? Number)?.toDouble() ?: 0.0,
                                specialDiscount = (data["specialDiscount"] as? Number)?.toDouble() ?: 0.0,
                                downPayment = (data["downPayment"] as? Number)?.toDouble() ?: 0.0,
                                advancePayment = (data["advancePayment"] as? Number)?.toDouble() ?: 0.0,
                                remainingAmount = (data["remainingAmount"] as? Number)?.toDouble() ?: 0.0,
                                totalPaidTowardInstallments = (data["totalPaidTowardInstallments"] as? Number)?.toDouble() ?: 0.0,
                                numberOfInstallments = (data["numberOfInstallments"] as? Number)?.toInt() ?: 1,
                                frequency = enumValues<InstallmentFrequency>().firstOrNull { it.name == (data["frequency"] as? String) }
                                    ?: InstallmentFrequency.MONTHLY,
                                installmentAmount = (data["installmentAmount"] as? Number)?.toDouble() ?: 0.0,
                                lateFeePerDay = (data["lateFeePerDay"] as? Number)?.toDouble() ?: 0.0,
                                startDate = (data["startDate"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                                firstDueDate = (data["firstDueDate"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                                status = enumValues<ContractStatus>().firstOrNull { it.name == (data["status"] as? String) }
                                    ?: ContractStatus.ACTIVE,
                                agreementDate = (data["agreementDate"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                                syncStatus = SyncStatus.SYNCED
                            )
                        )
                        restored++
                    }
                }

                // 8. Installment Payments
                val paySnap = userDoc.collection("installment_payments").get().await()
                for (doc in paySnap.documents) {
                    val data = doc.data ?: continue
                    val uuid = (data["uuid"] as? String)?.ifBlank { doc.id } ?: doc.id
                    if (db.installmentDao().getPaymentByUuid(uuid) == null) {
                        db.installmentDao().insertPayment(
                            InstallmentPaymentEntity(
                                uuid = uuid,
                                contractId = 0L,
                                invoiceNumber = (data["invoiceNumber"] as? String) ?: "",
                                receiptNumber = (data["receiptNumber"] as? String) ?: "RCP-$uuid",
                                customerId = 0L,
                                customerName = (data["customerName"] as? String) ?: "",
                                amountPaid = (data["amountPaid"] as? Number)?.toDouble() ?: 0.0,
                                lateFeePaid = (data["lateFeePaid"] as? Number)?.toDouble() ?: 0.0,
                                paymentMethod = enumValues<PaymentMethod>().firstOrNull { it.name == (data["paymentMethod"] as? String) }
                                    ?: PaymentMethod.CASH,
                                paymentDate = (data["paymentDate"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                                collectedBy = (data["collectedBy"] as? String) ?: "Shop Owner",
                                notes = (data["notes"] as? String) ?: "",
                                syncStatus = SyncStatus.SYNCED
                            )
                        )
                        restored++
                    }
                }

                // 9. Purchases
                val purSnap = userDoc.collection("purchases").get().await()
                for (doc in purSnap.documents) {
                    val data = doc.data ?: continue
                    val uuid = (data["uuid"] as? String)?.ifBlank { doc.id } ?: doc.id
                    if (db.supplierDao().getPurchaseByUuid(uuid) == null) {
                        db.supplierDao().insertPurchase(
                            PurchaseEntity(
                                uuid = uuid,
                                invoiceNumber = (data["invoiceNumber"] as? String) ?: "PUR-$uuid",
                                supplierId = 0L,
                                supplierName = (data["supplierName"] as? String) ?: "Supplier",
                                totalAmount = (data["totalAmount"] as? Number)?.toDouble() ?: 0.0,
                                paidAmount = (data["paidAmount"] as? Number)?.toDouble() ?: 0.0,
                                paymentMethod = enumValues<PaymentMethod>().firstOrNull { it.name == (data["paymentMethod"] as? String) }
                                    ?: PaymentMethod.CASH,
                                purchaseDate = (data["purchaseDate"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                                notes = (data["notes"] as? String) ?: "",
                                createdBy = (data["createdBy"] as? String) ?: "Shop Owner",
                                syncStatus = SyncStatus.SYNCED
                            )
                        )
                        restored++
                    }
                }

                // 10. Supplier Payments
                val spSnap = userDoc.collection("supplier_payments").get().await()
                for (doc in spSnap.documents) {
                    val data = doc.data ?: continue
                    val uuid = (data["uuid"] as? String)?.ifBlank { doc.id } ?: doc.id
                    if (db.supplierDao().getSupplierPaymentByUuid(uuid) == null) {
                        db.supplierDao().insertSupplierPayment(
                            SupplierPaymentEntity(
                                uuid = uuid,
                                supplierId = 0L,
                                supplierName = (data["supplierName"] as? String) ?: "Supplier",
                                amount = (data["amount"] as? Number)?.toDouble() ?: 0.0,
                                paymentMethod = enumValues<PaymentMethod>().firstOrNull { it.name == (data["paymentMethod"] as? String) }
                                    ?: PaymentMethod.CASH,
                                reference = (data["reference"] as? String) ?: "",
                                paymentDate = (data["paymentDate"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                                recordedBy = (data["recordedBy"] as? String) ?: "Shop Owner",
                                syncStatus = SyncStatus.SYNCED
                            )
                        )
                        restored++
                    }
                }

                // 11. Returns & Warranty Claims
                val rwSnap = userDoc.collection("returns_warranty").get().await()
                for (doc in rwSnap.documents) {
                    val data = doc.data ?: continue
                    val uuid = (data["uuid"] as? String)?.ifBlank { doc.id } ?: doc.id
                    if (db.returnWarrantyDao().getByUuid(uuid) == null) {
                        db.returnWarrantyDao().insert(
                            ReturnWarrantyEntity(
                                uuid = uuid,
                                saleId = null,
                                invoiceNumber = (data["invoiceNumber"] as? String) ?: "",
                                productId = 0L,
                                productName = (data["productName"] as? String) ?: "Product",
                                serialOrImei = (data["serialOrImei"] as? String) ?: "",
                                customerName = (data["customerName"] as? String) ?: "",
                                claimType = enumValues<ReturnClaimType>().firstOrNull { it.name == (data["claimType"] as? String) }
                                    ?: ReturnClaimType.WARRANTY_CLAIM,
                                condition = enumValues<ReturnCondition>().firstOrNull { it.name == (data["condition"] as? String) }
                                    ?: ReturnCondition.RESELLABLE,
                                quantity = (data["quantity"] as? Number)?.toInt()?.coerceAtLeast(1) ?: 1,
                                refundAmount = (data["refundAmount"] as? Number)?.toDouble() ?: 0.0,
                                repairNotes = (data["repairNotes"] as? String) ?: "",
                                status = enumValues<ClaimStatus>().firstOrNull { it.name == (data["status"] as? String) }
                                    ?: ClaimStatus.OPEN,
                                createdAt = (data["clientCreatedAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                                handledBy = (data["handledBy"] as? String) ?: "Staff",
                                syncStatus = SyncStatus.SYNCED
                            )
                        )
                        restored++
                    }
                }

                if (restored > 0) {
                    db.securityAdminDao().insertSyncHistory(
                        SyncHistoryEntity(
                            itemsSynced = restored,
                            status = "CLOUD_RESTORE",
                            endpoint = "Cloud Firestore (Live)",
                            message = "Restored $restored records from Cloud Firestore."
                        )
                    )
                }
                Result.success(restored)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.LIST, "users/$uid")
                Result.failure(e)
            }
        }
    }

    private suspend fun syncToRestServer(
        serverUrl: String,
        authToken: String,
        shopName: String,
        products: List<ProductEntity>,
        customers: List<CustomerEntity>,
        suppliers: List<SupplierEntity>,
        purchases: List<PurchaseEntity>,
        supplierPayments: List<SupplierPaymentEntity>,
        sales: List<SaleEntity>,
        contracts: List<InstallmentContractEntity>,
        payments: List<InstallmentPaymentEntity>,
        expenses: List<ExpenseEntity>,
        cashbook: List<CashbookEntryEntity>,
        returnsWarranty: List<ReturnWarrantyEntity>,
        totalPending: Int
    ): SyncSummary {
        val batchUuid = SecurityUtils.newUuid()
        val payload = JSONObject().apply {
            put("shopId", safeShopId)
            put("shopName", shopName.ifBlank { safeShopId })
            put("batchUuid", batchUuid)
            put("clientTimestamp", System.currentTimeMillis())
            put("products", JSONArray().apply {
                products.forEach { p ->
                    put(JSONObject().apply {
                        put("uuid", p.uuid)
                        put("name", p.name)
                        put("category", p.category.name)
                        put("brand", p.brand)
                        put("modelNumber", p.modelNumber)
                        put("barcode", p.barcode)
                        put("serialOrImei", p.serialOrImei)
                        put("variations", p.variations)
                        put("purchasePrice", p.purchasePrice)
                        put("wholesalePrice", p.wholesalePrice)
                        put("retailPrice", p.retailPrice)
                        put("installmentPrice", p.installmentPrice)
                        put("stockQty", p.stockQty)
                        put("minStockAlert", p.minStockAlert)
                        put("warrantyMonths", p.warrantyMonths)
                        put("supplierName", p.supplierName)
                        put("purchaseDate", p.purchaseDate)
                        put("description", p.description)
                        put("updatedAt", p.updatedAt)
                    })
                }
            })
            put("customers", JSONArray().apply {
                customers.forEach { c ->
                    put(JSONObject().apply {
                        put("uuid", c.uuid)
                        put("name", c.name)
                        put("fatherName", c.fatherName)
                        put("cnic", c.cnic)
                        put("mobile", c.mobile)
                        put("whatsapp", c.whatsapp)
                        put("address", c.address)
                        put("city", c.city)
                        put("guarantorName", c.guarantorName)
                        put("guarantorCnic", c.guarantorCnic)
                        put("guarantorPhone", c.guarantorPhone)
                        put("guarantorAddress", c.guarantorAddress)
                        put("updatedAt", c.updatedAt)
                    })
                }
            })
            put("suppliers", JSONArray().apply {
                suppliers.forEach { s ->
                    put(JSONObject().apply {
                        put("uuid", s.uuid)
                        put("name", s.name)
                        put("contactPerson", s.contactPerson)
                        put("phone", s.phone)
                        put("email", s.email)
                        put("address", s.address)
                        put("totalPurchased", s.totalPurchased)
                        put("totalPaid", s.totalPaid)
                        put("updatedAt", s.updatedAt)
                    })
                }
            })
            put("purchases", JSONArray().apply {
                purchases.forEach { p ->
                    put(JSONObject().apply {
                        put("uuid", p.uuid)
                        put("invoiceNumber", p.invoiceNumber)
                        put("supplierName", p.supplierName)
                        put("totalAmount", p.totalAmount)
                        put("paidAmount", p.paidAmount)
                        put("paymentMethod", p.paymentMethod.name)
                        put("purchaseDate", p.purchaseDate)
                        put("notes", p.notes)
                        put("createdBy", p.createdBy)
                    })
                }
            })
            put("supplier_payments", JSONArray().apply {
                supplierPayments.forEach { sp ->
                    put(JSONObject().apply {
                        put("uuid", sp.uuid)
                        put("supplierName", sp.supplierName)
                        put("amount", sp.amount)
                        put("paymentMethod", sp.paymentMethod.name)
                        put("reference", sp.reference)
                        put("paymentDate", sp.paymentDate)
                        put("recordedBy", sp.recordedBy)
                    })
                }
            })
            put("sales", JSONArray().apply {
                sales.forEach { s ->
                    put(JSONObject().apply {
                        put("uuid", s.uuid)
                        put("invoiceNumber", s.invoiceNumber)
                        put("saleType", s.saleType.name)
                        put("customerName", s.customerName)
                        put("customerPhone", s.customerPhone)
                        put("subtotal", s.subtotal)
                        put("discountAmount", s.discountAmount)
                        put("grandTotal", s.grandTotal)
                        put("paidAmount", s.paidAmount)
                        put("remainingAmount", s.remainingAmount)
                        put("totalCost", s.totalCost)
                        put("profitAmount", s.profitAmount)
                        put("paymentMethod", s.paymentMethod.name)
                        put("saleDate", s.saleDate)
                        put("cashierName", s.cashierName)
                        put("status", s.status)
                    })
                }
            })
            put("installment_contracts", JSONArray().apply {
                contracts.forEach { c ->
                    put(JSONObject().apply {
                        put("uuid", c.uuid)
                        put("invoiceNumber", c.invoiceNumber)
                        put("customerName", c.customerName)
                        put("customerFatherName", c.customerFatherName)
                        put("customerCnic", c.customerCnic)
                        put("customerPhone", c.customerPhone)
                        put("customerAddress", c.customerAddress)
                        put("guarantorName", c.guarantorName)
                        put("guarantorCnic", c.guarantorCnic)
                        put("guarantorPhone", c.guarantorPhone)
                        put("guarantorAddress", c.guarantorAddress)
                        put("productName", c.productName)
                        put("productBrand", c.productBrand)
                        put("productModel", c.productModel)
                        put("productSerialOrImei", c.productSerialOrImei)
                        put("productPurchasePrice", c.productPurchasePrice)
                        put("cashSalePrice", c.cashSalePrice)
                        put("installmentSalePrice", c.installmentSalePrice)
                        put("specialDiscount", c.specialDiscount)
                        put("downPayment", c.downPayment)
                        put("advancePayment", c.advancePayment)
                        put("remainingAmount", c.remainingAmount)
                        put("totalPaidTowardInstallments", c.totalPaidTowardInstallments)
                        put("numberOfInstallments", c.numberOfInstallments)
                        put("frequency", c.frequency.name)
                        put("installmentAmount", c.installmentAmount)
                        put("lateFeePerDay", c.lateFeePerDay)
                        put("startDate", c.startDate)
                        put("firstDueDate", c.firstDueDate)
                        put("status", c.status.name)
                        put("agreementDate", c.agreementDate)
                    })
                }
            })
            put("installment_payments", JSONArray().apply {
                payments.forEach { p ->
                    put(JSONObject().apply {
                        put("uuid", p.uuid)
                        put("invoiceNumber", p.invoiceNumber)
                        put("receiptNumber", p.receiptNumber)
                        put("customerName", p.customerName)
                        put("amountPaid", p.amountPaid)
                        put("lateFeePaid", p.lateFeePaid)
                        put("paymentMethod", p.paymentMethod.name)
                        put("paymentDate", p.paymentDate)
                        put("collectedBy", p.collectedBy)
                        put("notes", p.notes)
                    })
                }
            })
            put("expenses", JSONArray().apply {
                expenses.forEach { e ->
                    put(JSONObject().apply {
                        put("uuid", e.uuid)
                        put("category", e.category.name)
                        put("amount", e.amount)
                        put("description", e.description)
                        put("paymentMethod", e.paymentMethod.name)
                        put("expenseDate", e.expenseDate)
                        put("recordedBy", e.recordedBy)
                    })
                }
            })
            put("cashbook_entries", JSONArray().apply {
                cashbook.forEach { cb ->
                    put(JSONObject().apply {
                        put("uuid", cb.uuid)
                        put("entryDate", cb.entryDate)
                        put("type", cb.type.name)
                        put("category", cb.category.name)
                        put("debitAccount", cb.debitAccount)
                        put("creditAccount", cb.creditAccount)
                        put("amount", cb.amount)
                        put("paymentMethod", cb.paymentMethod.name)
                        put("referenceId", cb.referenceId)
                        put("description", cb.description)
                        put("createdBy", cb.createdBy)
                    })
                }
            })
            put("returns_warranty", JSONArray().apply {
                returnsWarranty.forEach { rw ->
                    put(JSONObject().apply {
                        put("uuid", rw.uuid)
                        put("invoiceNumber", rw.invoiceNumber)
                        put("productName", rw.productName)
                        put("serialOrImei", rw.serialOrImei)
                        put("customerName", rw.customerName)
                        put("claimType", rw.claimType.name)
                        put("condition", rw.condition.name)
                        put("quantity", rw.quantity)
                        put("refundAmount", rw.refundAmount)
                        put("repairNotes", rw.repairNotes)
                        put("status", rw.status.name)
                        put("createdAt", rw.createdAt)
                        put("handledBy", rw.handledBy)
                    })
                }
            })
        }
        val normalizedUrl = serverUrl.trimEnd('/') + "/api/sync/batch"
        return try {
            val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val reqBuilder = Request.Builder().url(normalizedUrl).post(body)
            if (authToken.isNotBlank()) reqBuilder.addHeader("Authorization", "Bearer $authToken")
            httpClient.newCall(reqBuilder.build()).execute().use { response ->
                val respText = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    if (products.isNotEmpty()) db.productDao().markSynced(products.map { it.uuid })
                    if (customers.isNotEmpty()) db.customerDao().markSynced(customers.map { it.uuid })
                    if (suppliers.isNotEmpty()) db.supplierDao().markSynced(suppliers.map { it.uuid })
                    if (purchases.isNotEmpty()) db.supplierDao().markPurchasesSynced(purchases.map { it.uuid })
                    if (supplierPayments.isNotEmpty()) db.supplierDao().markSupplierPaymentsSynced(supplierPayments.map { it.uuid })
                    if (sales.isNotEmpty()) db.saleDao().markSynced(sales.map { it.uuid })
                    if (contracts.isNotEmpty()) db.installmentDao().markContractsSynced(contracts.map { it.uuid })
                    if (payments.isNotEmpty()) db.installmentDao().markPaymentsSynced(payments.map { it.uuid })
                    if (expenses.isNotEmpty()) db.accountingDao().markExpensesSynced(expenses.map { it.uuid })
                    if (cashbook.isNotEmpty()) db.accountingDao().markCashbookSynced(cashbook.map { it.uuid })
                    if (returnsWarranty.isNotEmpty()) db.returnWarrantyDao().markSynced(returnsWarranty.map { it.uuid })
                    val msg = "Synced $totalPending records to Node.js DB ($safeShopId.db)."
                    db.securityAdminDao().insertSyncHistory(
                        SyncHistoryEntity(itemsSynced = totalPending, status = "NODE_SYNCED", endpoint = serverUrl, message = msg)
                    )
                    SyncSummary(0, totalPending, msg)
                } else {
                    val serverErr = runCatching { JSONObject(respText).optString("error") }.getOrNull().orEmpty()
                    val msg = if (serverErr.isNotBlank()) "Node.js Sync failed: $serverErr"
                    else "Node.js Sync failed (HTTP ${response.code}). Data safe in SQLite."
                    db.securityAdminDao().insertSyncHistory(
                        SyncHistoryEntity(itemsSynced = 0, status = "ERROR_HTTP_${response.code}", endpoint = serverUrl, message = msg)
                    )
                    SyncSummary(totalPending, 0, msg)
                }
            }
        } catch (e: Exception) {
            val msg = "Node.js Sync deferred (${e.localizedMessage ?: "Network error"}). Data safe in SQLite."
            db.securityAdminDao().insertSyncHistory(
                SyncHistoryEntity(itemsSynced = 0, status = "ERROR_NETWORK", endpoint = serverUrl, message = msg)
            )
            SyncSummary(totalPending, 0, msg)
        }
    }

    suspend fun pullFromRestServer(serverUrl: String, authToken: String): Result<Int> = withContext(Dispatchers.IO) {
        val base = serverUrl.trim().trimEnd('/')
        if (base.isBlank()) return@withContext Result.failure(IllegalArgumentException("Node.js Server URL is blank."))
        val url = "$base/api/sync/pull?shopId=$safeShopId"
        return@withContext try {
            val reqBuilder = Request.Builder().url(url).get()
            if (authToken.isNotBlank()) reqBuilder.addHeader("Authorization", "Bearer $authToken")
            httpClient.newCall(reqBuilder.build()).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    val serverErr = runCatching { JSONObject(raw).optString("error") }.getOrNull().orEmpty()
                    return@use Result.failure(Exception(serverErr.ifBlank { "HTTP ${response.code} restoring from Node.js server." }))
                }
                val root = JSONObject(raw)
                var restored = 0

                val productsArr = root.optJSONArray("products") ?: JSONArray()
                for (i in 0 until productsArr.length()) {
                    val o = productsArr.getJSONObject(i)
                    val uuid = o.optString("uuid")
                    if (uuid.isNotBlank() && db.productDao().getByUuid(uuid) == null) {
                        db.productDao().insert(
                            ProductEntity(
                                uuid = uuid,
                                name = o.optString("name", "Product"),
                                category = runCatching { ProductCategory.valueOf(o.optString("category")) }.getOrDefault(ProductCategory.MOBILE_PHONES),
                                brand = o.optString("brand"),
                                modelNumber = o.optString("modelNumber"),
                                barcode = o.optString("barcode"),
                                serialOrImei = o.optString("serialOrImei"),
                                variations = o.optString("variations"),
                                purchasePrice = o.optDouble("purchasePrice", 0.0),
                                wholesalePrice = o.optDouble("wholesalePrice", 0.0),
                                retailPrice = o.optDouble("retailPrice", 0.0),
                                installmentPrice = o.optDouble("installmentPrice", 0.0),
                                stockQty = o.optInt("stockQty", 0),
                                minStockAlert = o.optInt("minStockAlert", 3),
                                warrantyMonths = o.optInt("warrantyMonths", 12),
                                supplierName = o.optString("supplierName"),
                                purchaseDate = o.optLong("purchaseDate", System.currentTimeMillis()),
                                description = o.optString("description"),
                                syncStatus = SyncStatus.SYNCED,
                                updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                            )
                        )
                        restored++
                    }
                }

                val existingCustUuids = db.customerDao().getAllOnce().map { it.uuid }.toMutableSet()
                val customersArr = root.optJSONArray("customers") ?: JSONArray()
                for (i in 0 until customersArr.length()) {
                    val o = customersArr.getJSONObject(i)
                    val uuid = o.optString("uuid")
                    if (uuid.isNotBlank() && existingCustUuids.add(uuid)) {
                        db.customerDao().insert(
                            CustomerEntity(
                                uuid = uuid,
                                name = o.optString("name", "Customer"),
                                fatherName = o.optString("fatherName"),
                                cnic = o.optString("cnic"),
                                mobile = o.optString("mobile"),
                                whatsapp = o.optString("whatsapp"),
                                address = o.optString("address"),
                                city = o.optString("city"),
                                guarantorName = o.optString("guarantorName"),
                                guarantorCnic = o.optString("guarantorCnic"),
                                guarantorPhone = o.optString("guarantorPhone"),
                                guarantorAddress = o.optString("guarantorAddress"),
                                syncStatus = SyncStatus.SYNCED,
                                updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                            )
                        )
                        restored++
                    }
                }

                val existingSupUuids = db.supplierDao().getAllOnce().map { it.uuid }.toMutableSet()
                val suppliersArr = root.optJSONArray("suppliers") ?: JSONArray()
                for (i in 0 until suppliersArr.length()) {
                    val o = suppliersArr.getJSONObject(i)
                    val uuid = o.optString("uuid")
                    if (uuid.isNotBlank() && existingSupUuids.add(uuid)) {
                        db.supplierDao().insert(
                            SupplierEntity(
                                uuid = uuid,
                                name = o.optString("name", "Supplier"),
                                contactPerson = o.optString("contactPerson"),
                                phone = o.optString("phone"),
                                email = o.optString("email"),
                                address = o.optString("address"),
                                totalPurchased = o.optDouble("totalPurchased", 0.0),
                                totalPaid = o.optDouble("totalPaid", 0.0),
                                syncStatus = SyncStatus.SYNCED,
                                updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                            )
                        )
                        restored++
                    }
                }

                val existingExpUuids = db.accountingDao().getExpensesOnce().map { it.uuid }.toMutableSet()
                val expensesArr = root.optJSONArray("expenses") ?: JSONArray()
                for (i in 0 until expensesArr.length()) {
                    val o = expensesArr.getJSONObject(i)
                    val uuid = o.optString("uuid")
                    if (uuid.isNotBlank() && existingExpUuids.add(uuid)) {
                        db.accountingDao().insertExpense(
                            ExpenseEntity(
                                uuid = uuid,
                                category = runCatching { ExpenseCategory.valueOf(o.optString("category")) }.getOrDefault(ExpenseCategory.OTHER),
                                amount = o.optDouble("amount", 0.0),
                                description = o.optString("description"),
                                paymentMethod = runCatching { PaymentMethod.valueOf(o.optString("paymentMethod")) }.getOrDefault(PaymentMethod.CASH),
                                expenseDate = o.optLong("expenseDate", System.currentTimeMillis()),
                                recordedBy = o.optString("recordedBy"),
                                syncStatus = SyncStatus.SYNCED
                            )
                        )
                        restored++
                    }
                }

                val existingCbUuids = db.accountingDao().getCashbookOnce().map { it.uuid }.toMutableSet()
                val cbArr = root.optJSONArray("cashbook_entries") ?: JSONArray()
                for (i in 0 until cbArr.length()) {
                    val o = cbArr.getJSONObject(i)
                    val uuid = o.optString("uuid")
                    if (uuid.isNotBlank() && existingCbUuids.add(uuid)) {
                        db.accountingDao().insertCashbook(
                            CashbookEntryEntity(
                                uuid = uuid,
                                entryDate = o.optLong("entryDate", System.currentTimeMillis()),
                                type = runCatching { CashbookType.valueOf(o.optString("type")) }.getOrDefault(CashbookType.CASH_IN),
                                category = runCatching { CashbookCategory.valueOf(o.optString("category")) }.getOrDefault(CashbookCategory.OPENING_BALANCE),
                                debitAccount = o.optString("debitAccount", "Cash"),
                                creditAccount = o.optString("creditAccount", "Capital"),
                                amount = o.optDouble("amount", 0.0),
                                paymentMethod = runCatching { PaymentMethod.valueOf(o.optString("paymentMethod")) }.getOrDefault(PaymentMethod.CASH),
                                referenceId = o.optString("referenceId"),
                                description = o.optString("description"),
                                createdBy = o.optString("createdBy"),
                                syncStatus = SyncStatus.SYNCED
                            )
                        )
                        restored++
                    }
                }

                val existingSaleUuids = db.saleDao().getAllSalesOnce().map { it.uuid }.toMutableSet()
                val salesArr = root.optJSONArray("sales") ?: JSONArray()
                for (i in 0 until salesArr.length()) {
                    val o = salesArr.getJSONObject(i)
                    val uuid = o.optString("uuid")
                    if (uuid.isNotBlank() && existingSaleUuids.add(uuid)) {
                        db.saleDao().insertSale(
                            SaleEntity(
                                uuid = uuid,
                                invoiceNumber = o.optString("invoiceNumber", "INV-$uuid"),
                                saleType = runCatching { SaleType.valueOf(o.optString("saleType")) }.getOrDefault(SaleType.CASH),
                                customerName = o.optString("customerName", "Walk-in Customer"),
                                customerPhone = o.optString("customerPhone"),
                                subtotal = o.optDouble("subtotal", 0.0),
                                discountAmount = o.optDouble("discountAmount", 0.0),
                                grandTotal = o.optDouble("grandTotal", 0.0),
                                paidAmount = o.optDouble("paidAmount", 0.0),
                                remainingAmount = o.optDouble("remainingAmount", 0.0),
                                totalCost = o.optDouble("totalCost", 0.0),
                                profitAmount = o.optDouble("profitAmount", 0.0),
                                paymentMethod = runCatching { PaymentMethod.valueOf(o.optString("paymentMethod")) }.getOrDefault(PaymentMethod.CASH),
                                saleDate = o.optLong("saleDate", System.currentTimeMillis()),
                                cashierName = o.optString("cashierName"),
                                status = o.optString("status", "COMPLETED"),
                                syncStatus = SyncStatus.SYNCED
                            )
                        )
                        restored++
                    }
                }

                Result.success(restored)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun sanitizeDocId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return cleaned.ifBlank { SecurityUtils.newUuid() }.take(128)
    }

    enum class RemoteShopLookupStatus { FOUND, NOT_FOUND, UNAVAILABLE }

    data class RemoteShopLookupResult(
        val status: RemoteShopLookupStatus,
        val shop: ShopAccountEntity? = null,
        val errorMessage: String? = null
    )

    companion object {
        private const val ADMIN_PROFILE_DOC_ID = "primary"
        private const val SHOP_DIRECTORY_COLLECTION = "shop_directory"

        private val SHOP_SUBCOLLECTIONS = listOf(
            "products",
            "customers",
            "suppliers",
            "purchases",
            "supplier_payments",
            "sales",
            "installment_contracts",
            "installment_payments",
            "expenses",
            "cashbook_entries",
            "returns_warranty"
        )

        private fun sanitizeId(raw: String): String {
            val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            return cleaned.ifBlank { SecurityUtils.newUuid() }.take(128)
        }

        private fun parseShopDocument(docId: String, data: Map<String, Any>?): ShopAccountEntity? {
            if (data == null) return null
            val id = sanitizeId((data["shopId"] as? String) ?: docId)
            val email = (data["loginEmail"] as? String)?.trim()?.lowercase().orEmpty()
            val salt = (data["passwordSalt"] as? String).orEmpty()
            val hash = (data["passwordHash"] as? String).orEmpty()
            if (email.isBlank() || salt.isBlank() || hash.isBlank()) return null
            return ShopAccountEntity(
                shopId = id,
                shopName = (data["shopName"] as? String)?.ifBlank { "ElectroPOS Shop" } ?: "ElectroPOS Shop",
                ownerName = (data["ownerName"] as? String)?.ifBlank { "Shop Owner" } ?: "Shop Owner",
                ownerPhone = (data["ownerPhone"] as? String).orEmpty(),
                loginEmail = email,
                passwordSalt = salt,
                passwordHash = hash,
                currencySymbol = (data["currencySymbol"] as? String)?.ifBlank { "Rs." } ?: "Rs.",
                dbName = (data["dbName"] as? String)?.ifBlank { "electropos_shop_$id.db" } ?: "electropos_shop_$id.db",
                isActive = (data["active"] as? Boolean) ?: true,
                subscriptionPlan = com.example.admin.ShopSubscriptionPlan.fromRaw(data["subscriptionPlan"] as? String).name,
                planStartedAt = (data["planStartedAt"] as? Number)?.toLong() ?: 0L,
                planExpiresAt = (data["planExpiresAt"] as? Number)?.toLong() ?: 0L,
                notes = (data["notes"] as? String).orEmpty(),
                createdAt = (data["clientUpdatedAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                updatedAt = (data["clientUpdatedAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
            )
        }

        suspend fun syncAdminProfileToFirestore(
            firestore: FirebaseFirestore,
            uid: String,
            admin: AdminCredentialEntity
        ): Result<Unit> = withContext(Dispatchers.IO) {
            if (uid.isBlank()) return@withContext Result.failure(IllegalStateException("Admin Cloud account not linked"))
            val docRef = firestore.collection("users").document(uid)
                .collection("admin_profile").document(ADMIN_PROFILE_DOC_ID)
            try {
                val existing = docRef.get().await()
                if (!existing.exists()) {
                    docRef.set(
                        mapOf(
                            "userId" to uid,
                            "profileId" to ADMIN_PROFILE_DOC_ID,
                            "adminEmail" to admin.adminEmail.trim().lowercase().take(200),
                            "passwordSalt" to admin.passwordSalt.take(128),
                            "passwordHash" to admin.passwordHash.take(256),
                            "clientUpdatedAt" to admin.updatedAt,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    docRef.update(
                        mapOf(
                            "adminEmail" to admin.adminEmail.trim().lowercase().take(200),
                            "passwordSalt" to admin.passwordSalt.take(128),
                            "passwordHash" to admin.passwordHash.take(256),
                            "clientUpdatedAt" to admin.updatedAt,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, docRef.path)
                Result.failure(e)
            }
        }

        suspend fun pullAdminProfileFromFirestore(
            firestore: FirebaseFirestore,
            uid: String
        ): Result<AdminCredentialEntity?> = withContext(Dispatchers.IO) {
            if (uid.isBlank()) return@withContext Result.failure(IllegalStateException("Admin Cloud account not linked"))
            val docRef = firestore.collection("users").document(uid)
                .collection("admin_profile").document(ADMIN_PROFILE_DOC_ID)
            try {
                val snap = docRef.get().await()
                val data = snap.data ?: return@withContext Result.success(null)
                val email = (data["adminEmail"] as? String)?.trim()?.lowercase().orEmpty()
                val salt = (data["passwordSalt"] as? String).orEmpty()
                val hash = (data["passwordHash"] as? String).orEmpty()
                if (email.isBlank() || salt.isBlank() || hash.isBlank()) {
                    return@withContext Result.success(null)
                }
                val ts = (data["clientUpdatedAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
                Result.success(
                    AdminCredentialEntity(
                        id = 1,
                        adminEmail = email,
                        passwordSalt = salt,
                        passwordHash = hash,
                        createdAt = ts,
                        updatedAt = ts
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.GET, docRef.path)
                Result.failure(e)
            }
        }

        suspend fun syncSingleShopToFirestore(
            firestore: FirebaseFirestore,
            uid: String,
            shop: ShopAccountEntity
        ): Result<Unit> = withContext(Dispatchers.IO) {
            if (uid.isBlank()) return@withContext Result.failure(IllegalStateException("Admin Cloud account not linked"))
            val docId = sanitizeId(shop.shopId)
            val docRef = firestore.collection("users").document(uid).collection("shops").document(docId)
            try {
                val existing = docRef.get().await()
                if (!existing.exists()) {
                    docRef.set(
                        mapOf(
                            "userId" to uid,
                            "shopId" to docId,
                            "shopName" to shop.shopName.ifBlank { "ElectroPOS Shop" }.take(200),
                            "ownerName" to shop.ownerName.ifBlank { "Owner" }.take(200),
                            "ownerPhone" to shop.ownerPhone.take(64),
                            "loginEmail" to shop.loginEmail.trim().lowercase().take(200),
                            "passwordSalt" to shop.passwordSalt.take(128),
                            "passwordHash" to shop.passwordHash.take(256),
                            "currencySymbol" to shop.currencySymbol.ifBlank { "Rs." }.take(16),
                            "dbName" to shop.dbName.ifBlank { "electropos_shop_$docId.db" }.take(128),
                            "active" to shop.isActive,
                            "subscriptionPlan" to com.example.admin.ShopSubscriptionPlan.fromRaw(shop.subscriptionPlan).name,
                            "planStartedAt" to shop.planStartedAt,
                            "planExpiresAt" to shop.planExpiresAt,
                            "notes" to shop.notes.take(500),
                            "clientUpdatedAt" to shop.updatedAt,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    docRef.update(
                        mapOf(
                            "shopName" to shop.shopName.ifBlank { "ElectroPOS Shop" }.take(200),
                            "ownerName" to shop.ownerName.ifBlank { "Owner" }.take(200),
                            "ownerPhone" to shop.ownerPhone.take(64),
                            "loginEmail" to shop.loginEmail.trim().lowercase().take(200),
                            "passwordSalt" to shop.passwordSalt.take(128),
                            "passwordHash" to shop.passwordHash.take(256),
                            "currencySymbol" to shop.currencySymbol.ifBlank { "Rs." }.take(16),
                            "dbName" to shop.dbName.ifBlank { "electropos_shop_$docId.db" }.take(128),
                            "active" to shop.isActive,
                            "subscriptionPlan" to com.example.admin.ShopSubscriptionPlan.fromRaw(shop.subscriptionPlan).name,
                            "planStartedAt" to shop.planStartedAt,
                            "planExpiresAt" to shop.planExpiresAt,
                            "notes" to shop.notes.take(500),
                            "clientUpdatedAt" to shop.updatedAt,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, docRef.path)
                Result.failure(e)
            }
        }

        suspend fun deleteShopFromFirestore(
            firestore: FirebaseFirestore,
            uid: String,
            shopId: String
        ): Result<Unit> = withContext(Dispatchers.IO) {
            if (uid.isBlank()) return@withContext Result.failure(IllegalStateException("Admin Cloud account not linked"))
            val docId = sanitizeId(shopId)
            val shopRef = firestore.collection("users").document(uid).collection("shops").document(docId)
            try {
                for (subcol in SHOP_SUBCOLLECTIONS) {
                    val snap = shopRef.collection(subcol).get().await()
                    for (doc in snap.documents) {
                        doc.reference.delete().await()
                    }
                }
                shopRef.delete().await()
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.DELETE, shopRef.path)
                Result.failure(e)
            }
        }

        suspend fun syncShopRegistryToFirestore(
            firestore: FirebaseFirestore,
            uid: String,
            shops: List<ShopAccountEntity>
        ): Result<Int> = withContext(Dispatchers.IO) {
            if (uid.isBlank()) return@withContext Result.failure(IllegalStateException("Admin Cloud account not linked"))
            var count = 0
            for (shop in shops) {
                val res = syncSingleShopToFirestore(firestore, uid, shop)
                if (res.isFailure) return@withContext Result.failure(res.exceptionOrNull()!!)
                count++
            }
            Result.success(count)
        }

        suspend fun pullShopRegistryFromFirestore(
            firestore: FirebaseFirestore,
            uid: String
        ): Result<List<ShopAccountEntity>> = withContext(Dispatchers.IO) {
            if (uid.isBlank()) return@withContext Result.failure(IllegalStateException("Admin Cloud account not linked"))
            try {
                val snap = firestore.collection("users").document(uid).collection("shops").get().await()
                val shops = snap.documents.mapNotNull { doc -> parseShopDocument(doc.id, doc.data) }
                Result.success(shops)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.LIST, "users/$uid/shops")
                Result.failure(e)
            }
        }

        fun observeShopRegistryFromFirestore(
            firestore: FirebaseFirestore,
            uid: String
        ): Flow<List<ShopAccountEntity>> = callbackFlow {
            if (uid.isBlank()) {
                trySend(emptyList())
                close()
                return@callbackFlow
            }
            val reg = firestore.collection("users").document(uid).collection("shops")
                .addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        handleFirestoreError(error, OperationType.LIST, "users/$uid/shops")
                        return@addSnapshotListener
                    }
                    val shops = snapshot?.documents?.mapNotNull { doc ->
                        parseShopDocument(doc.id, doc.data)
                    } ?: emptyList()
                    trySend(shops)
                }
            awaitClose { reg.remove() }
        }

        private fun parseShopDirectoryDocument(
            loginEmail: String,
            data: Map<String, Any>?
        ): ShopAccountEntity? {
            if (data == null) return null
            val shopId = sanitizeId((data["shopId"] as? String).orEmpty())
            val salt = (data["passwordSalt"] as? String).orEmpty()
            val hash = (data["passwordHash"] as? String).orEmpty()
            if (shopId.isBlank() || salt.isBlank() || hash.isBlank()) return null
            return ShopAccountEntity(
                shopId = shopId,
                shopName = (data["shopName"] as? String)?.ifBlank { "ElectroPOS Shop" } ?: "ElectroPOS Shop",
                ownerName = (data["ownerName"] as? String)?.ifBlank { "Shop Owner" } ?: "Shop Owner",
                ownerPhone = "",
                loginEmail = loginEmail.trim().lowercase(),
                passwordSalt = salt,
                passwordHash = hash,
                currencySymbol = (data["currencySymbol"] as? String)?.ifBlank { "Rs." } ?: "Rs.",
                dbName = (data["dbName"] as? String)?.ifBlank { "electropos_shop_${shopId.take(12)}.db" }
                    ?: "electropos_shop_${shopId.take(12)}.db",
                isActive = (data["active"] as? Boolean) ?: true,
                subscriptionPlan = com.example.admin.ShopSubscriptionPlan.fromRaw(data["subscriptionPlan"] as? String).name,
                planStartedAt = (data["planStartedAt"] as? Number)?.toLong() ?: 0L,
                planExpiresAt = (data["planExpiresAt"] as? Number)?.toLong() ?: 0L,
                notes = "",
                createdAt = (data["clientUpdatedAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                updatedAt = (data["clientUpdatedAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
            )
        }

        suspend fun syncShopDirectoryEntry(
            firestore: FirebaseFirestore,
            adminUid: String,
            shop: ShopAccountEntity
        ): Result<Unit> = withContext(Dispatchers.IO) {
            if (adminUid.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Developer Google account not linked"))
            }
            val cleanEmail = shop.loginEmail.trim().lowercase()
            if (cleanEmail.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Shop login email missing"))
            }
            val lookupId = SecurityUtils.shopLookupId(cleanEmail)
            val safeShop = sanitizeId(shop.shopId)
            val docRef = firestore.collection(SHOP_DIRECTORY_COLLECTION).document(lookupId)
            try {
                val existing = docRef.get().await()
                if (!existing.exists()) {
                    docRef.set(
                        mapOf(
                            "adminUid" to adminUid,
                            "lookupId" to lookupId,
                            "shopId" to safeShop,
                            "shopName" to shop.shopName.ifBlank { "ElectroPOS Shop" }.take(200),
                            "ownerName" to shop.ownerName.ifBlank { "Owner" }.take(200),
                            "passwordSalt" to shop.passwordSalt.take(128),
                            "passwordHash" to shop.passwordHash.take(256),
                            "currencySymbol" to shop.currencySymbol.ifBlank { "Rs." }.take(16),
                            "dbName" to shop.dbName.ifBlank { "electropos_shop_${safeShop.take(12)}.db" }.take(128),
                            "active" to shop.isActive,
                            "subscriptionPlan" to com.example.admin.ShopSubscriptionPlan.fromRaw(shop.subscriptionPlan).name,
                            "planStartedAt" to shop.planStartedAt,
                            "planExpiresAt" to shop.planExpiresAt,
                            "clientUpdatedAt" to shop.updatedAt,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    docRef.update(
                        mapOf(
                            "shopName" to shop.shopName.ifBlank { "ElectroPOS Shop" }.take(200),
                            "ownerName" to shop.ownerName.ifBlank { "Owner" }.take(200),
                            "passwordSalt" to shop.passwordSalt.take(128),
                            "passwordHash" to shop.passwordHash.take(256),
                            "currencySymbol" to shop.currencySymbol.ifBlank { "Rs." }.take(16),
                            "dbName" to shop.dbName.ifBlank { "electropos_shop_${safeShop.take(12)}.db" }.take(128),
                            "active" to shop.isActive,
                            "subscriptionPlan" to com.example.admin.ShopSubscriptionPlan.fromRaw(shop.subscriptionPlan).name,
                            "planStartedAt" to shop.planStartedAt,
                            "planExpiresAt" to shop.planExpiresAt,
                            "clientUpdatedAt" to shop.updatedAt,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.WRITE, docRef.path)
                Result.failure(e)
            }
        }

        suspend fun deleteShopDirectoryEntry(
            firestore: FirebaseFirestore,
            loginEmail: String
        ): Result<Unit> = withContext(Dispatchers.IO) {
            val cleanEmail = loginEmail.trim().lowercase()
            if (cleanEmail.isBlank()) return@withContext Result.success(Unit)
            val lookupId = SecurityUtils.shopLookupId(cleanEmail)
            val docRef = firestore.collection(SHOP_DIRECTORY_COLLECTION).document(lookupId)
            try {
                docRef.delete().await()
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.DELETE, docRef.path)
                Result.failure(e)
            }
        }

        suspend fun fetchShopDirectoryByEmail(
            firestore: FirebaseFirestore,
            loginEmail: String,
            forceServer: Boolean
        ): RemoteShopLookupResult = withContext(Dispatchers.IO) {
            val cleanEmail = loginEmail.trim().lowercase()
            if (cleanEmail.isBlank()) {
                return@withContext RemoteShopLookupResult(RemoteShopLookupStatus.NOT_FOUND)
            }
            val lookupId = SecurityUtils.shopLookupId(cleanEmail)
            val docRef = firestore.collection(SHOP_DIRECTORY_COLLECTION).document(lookupId)
            try {
                val snap = if (forceServer) {
                    withTimeout(8_000L) {
                        docRef.get(Source.SERVER).await()
                    }
                } else {
                    docRef.get(Source.DEFAULT).await()
                }
                if (!snap.exists()) {
                    return@withContext RemoteShopLookupResult(RemoteShopLookupStatus.NOT_FOUND)
                }
                val parsed = parseShopDirectoryDocument(cleanEmail, snap.data)
                    ?: return@withContext RemoteShopLookupResult(RemoteShopLookupStatus.NOT_FOUND)
                RemoteShopLookupResult(RemoteShopLookupStatus.FOUND, shop = parsed)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.GET, docRef.path)
                RemoteShopLookupResult(
                    status = RemoteShopLookupStatus.UNAVAILABLE,
                    errorMessage = e.localizedMessage
                )
            }
        }

        fun observeShopDirectoryByEmail(
            firestore: FirebaseFirestore,
            loginEmail: String
        ): Flow<ShopAccountEntity?> = callbackFlow {
            val cleanEmail = loginEmail.trim().lowercase()
            if (cleanEmail.isBlank()) {
                trySend(null)
                close()
                return@callbackFlow
            }
            val lookupId = SecurityUtils.shopLookupId(cleanEmail)
            val docRef = firestore.collection(SHOP_DIRECTORY_COLLECTION).document(lookupId)
            val reg = docRef.addSnapshotListener { snapshot, error ->
                if (error != null) {
                    handleFirestoreError(error, OperationType.GET, docRef.path)
                    return@addSnapshotListener
                }
                if (snapshot != null && snapshot.exists()) {
                    trySend(parseShopDirectoryDocument(cleanEmail, snapshot.data))
                }
            }
            awaitClose { reg.remove() }
        }

        suspend fun deleteShopRecordFromFirestore(
            firestore: FirebaseFirestore,
            uid: String,
            shopId: String,
            collectionName: String,
            docUuid: String
        ): Result<Unit> = withContext(Dispatchers.IO) {
            if (uid.isBlank() || docUuid.isBlank()) return@withContext Result.success(Unit)
            val safeShop = sanitizeId(shopId)
            val safeDoc = sanitizeId(docUuid)
            val docRef = firestore.collection("users")
                .document(uid)
                .collection("shops")
                .document(safeShop)
                .collection(collectionName)
                .document(safeDoc)
            try {
                docRef.delete().await()
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.DELETE, docRef.path)
                Result.failure(e)
            }
        }

        suspend fun clearShopCollectionFromFirestore(
            firestore: FirebaseFirestore,
            uid: String,
            shopId: String,
            collectionName: String
        ): Result<Int> = withContext(Dispatchers.IO) {
            if (uid.isBlank()) return@withContext Result.success(0)
            val safeShop = sanitizeId(shopId)
            val colRef = firestore.collection("users")
                .document(uid)
                .collection("shops")
                .document(safeShop)
                .collection(collectionName)
            try {
                val snap = colRef.get().await()
                val docs = snap.documents
                var deleted = 0
                for (chunk in docs.chunked(400)) {
                    val batch = firestore.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                    deleted += chunk.size
                }
                Result.success(deleted)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.DELETE, colRef.path)
                Result.failure(e)
            }
        }
    }
}
