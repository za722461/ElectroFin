package com.example.data.sync

import com.example.data.local.ElectroPosDatabase
import com.example.data.local.SyncHistoryEntity
import com.example.util.SecurityUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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

class SyncManager(private val db: ElectroPosDatabase) {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun countPendingItems(): Int = withContext(Dispatchers.IO) {
        db.productDao().getPendingSync().size +
            db.customerDao().getPendingSync().size +
            db.supplierDao().getPendingSync().size +
            db.saleDao().getPendingSync().size +
            db.installmentDao().getPendingContracts().size +
            db.installmentDao().getPendingPayments().size +
            db.accountingDao().getPendingExpenses().size +
            db.accountingDao().getPendingCashbook().size
    }

    suspend fun syncPendingToServer(
        isOnline: Boolean,
        serverUrl: String,
        authToken: String
    ): SyncSummary = withContext(Dispatchers.IO) {
        val products = db.productDao().getPendingSync()
        val customers = db.customerDao().getPendingSync()
        val suppliers = db.supplierDao().getPendingSync()
        val sales = db.saleDao().getPendingSync()
        val contracts = db.installmentDao().getPendingContracts()
        val payments = db.installmentDao().getPendingPayments()
        val expenses = db.accountingDao().getPendingExpenses()
        val cashbook = db.accountingDao().getPendingCashbook()

        val totalPending = products.size + customers.size + suppliers.size + sales.size +
            contracts.size + payments.size + expenses.size + cashbook.size

        if (totalPending == 0) {
            return@withContext SyncSummary(0, 0, "All local SQLite records are already synchronized.")
        }

        if (!isOnline) {
            db.securityAdminDao().insertSyncHistory(
                SyncHistoryEntity(
                    itemsSynced = 0,
                    status = "OFFLINE_QUEUED",
                    endpoint = serverUrl.ifBlank { "Local SQLite Queue" },
                    message = "Offline: $totalPending transactions queued safely in SQLite."
                )
            )
            return@withContext SyncSummary(totalPending, 0, "Offline — $totalPending items safely queued in SQLite.")
        }

        if (serverUrl.isBlank()) {
            db.securityAdminDao().insertSyncHistory(
                SyncHistoryEntity(
                    itemsSynced = 0,
                    status = "PENDING_ENDPOINT",
                    endpoint = "Not Configured",
                    message = "$totalPending items queued locally. Configure REST Sync Server URL in Settings to push to MySQL/Cloud."
                )
            )
            return@withContext SyncSummary(
                totalPending,
                0,
                "Saved locally ($totalPending pending). Configure REST Sync URL in Settings to push online."
            )
        }

        val batchUuid = SecurityUtils.newUuid()
        val payload = JSONObject().apply {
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
                        put("retailPrice", p.retailPrice)
                        put("stockQty", p.stockQty)
                        put("updatedAt", p.updatedAt)
                    })
                }
            })
            put("customers", JSONArray().apply {
                customers.forEach { c ->
                    put(JSONObject().apply {
                        put("uuid", c.uuid)
                        put("name", c.name)
                        put("cnic", c.cnic)
                        put("mobile", c.mobile)
                        put("updatedAt", c.updatedAt)
                    })
                }
            })
            put("sales", JSONArray().apply {
                sales.forEach { s ->
                    put(JSONObject().apply {
                        put("uuid", s.uuid)
                        put("invoiceNumber", s.invoiceNumber)
                        put("saleType", s.saleType.name)
                        put("grandTotal", s.grandTotal)
                        put("paidAmount", s.paidAmount)
                        put("saleDate", s.saleDate)
                    })
                }
            })
            put("installmentContracts", JSONArray().apply {
                contracts.forEach { c ->
                    put(JSONObject().apply {
                        put("uuid", c.uuid)
                        put("invoiceNumber", c.invoiceNumber)
                        put("customerName", c.customerName)
                        put("remainingAmount", c.remainingAmount)
                        put("status", c.status.name)
                    })
                }
            })
            put("installmentPayments", JSONArray().apply {
                payments.forEach { pay ->
                    put(JSONObject().apply {
                        put("uuid", pay.uuid)
                        put("receiptNumber", pay.receiptNumber)
                        put("amountPaid", pay.amountPaid)
                        put("paymentDate", pay.paymentDate)
                    })
                }
            })
            put("expenses", JSONArray().apply {
                expenses.forEach { exp ->
                    put(JSONObject().apply {
                        put("uuid", exp.uuid)
                        put("category", exp.category.name)
                        put("amount", exp.amount)
                        put("expenseDate", exp.expenseDate)
                    })
                }
            })
            put("cashbookEntries", JSONArray().apply {
                cashbook.forEach { cb ->
                    put(JSONObject().apply {
                        put("uuid", cb.uuid)
                        put("type", cb.type.name)
                        put("category", cb.category.name)
                        put("amount", cb.amount)
                        put("entryDate", cb.entryDate)
                    })
                }
            })
        }

        val normalizedUrl = serverUrl.trimEnd('/') + "/api/sync/batch"
        return@withContext try {
            val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
            val reqBuilder = Request.Builder().url(normalizedUrl).post(body)
            if (authToken.isNotBlank()) {
                reqBuilder.addHeader("Authorization", "Bearer $authToken")
            }
            httpClient.newCall(reqBuilder.build()).execute().use { response ->
                if (response.isSuccessful) {
                    if (products.isNotEmpty()) db.productDao().markSynced(products.map { it.uuid })
                    if (customers.isNotEmpty()) db.customerDao().markSynced(customers.map { it.uuid })
                    if (suppliers.isNotEmpty()) db.supplierDao().markSynced(suppliers.map { it.uuid })
                    if (sales.isNotEmpty()) db.saleDao().markSynced(sales.map { it.uuid })
                    if (contracts.isNotEmpty()) db.installmentDao().markContractsSynced(contracts.map { it.uuid })
                    if (payments.isNotEmpty()) db.installmentDao().markPaymentsSynced(payments.map { it.uuid })
                    if (expenses.isNotEmpty()) db.accountingDao().markExpensesSynced(expenses.map { it.uuid })
                    if (cashbook.isNotEmpty()) db.accountingDao().markCashbookSynced(cashbook.map { it.uuid })

                    db.securityAdminDao().insertSyncHistory(
                        SyncHistoryEntity(
                            batchUuid = batchUuid,
                            itemsSynced = totalPending,
                            status = "SUCCESS",
                            endpoint = normalizedUrl,
                            message = "Synced $totalPending records idempotently (HTTP ${response.code})."
                        )
                    )
                    SyncSummary(0, totalPending, "Synced $totalPending transactions to server.")
                } else {
                    val err = "HTTP ${response.code}: ${response.message}"
                    db.securityAdminDao().insertSyncHistory(
                        SyncHistoryEntity(
                            batchUuid = batchUuid,
                            itemsSynced = 0,
                            status = "FAILED",
                            endpoint = normalizedUrl,
                            message = err
                        )
                    )
                    SyncSummary(totalPending, 0, "Sync failed ($err). Data remains safe in SQLite.")
                }
            }
        } catch (e: Exception) {
            val msg = e.localizedMessage ?: "Network unreachable"
            db.securityAdminDao().insertSyncHistory(
                SyncHistoryEntity(
                    batchUuid = batchUuid,
                    itemsSynced = 0,
                    status = "FAILED",
                    endpoint = normalizedUrl,
                    message = msg
                )
            )
            SyncSummary(totalPending, 0, "Sync deferred ($msg). Data safe in SQLite.")
        }
    }
}
