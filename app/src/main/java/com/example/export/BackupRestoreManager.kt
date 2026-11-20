package com.example.export

import android.content.Context
import android.net.Uri
import com.example.data.local.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

object BackupRestoreManager {
    suspend fun exportBackupToUri(context: Context, db: ElectroPosDatabase, uri: Uri): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val products = db.productDao().getAllOnce()
                val customers = db.customerDao().getAllOnce()
                val suppliers = db.supplierDao().getAllOnce()
                val sales = db.saleDao().getAllSalesOnce()
                val contracts = db.installmentDao().getContractsOnce()
                val expenses = db.accountingDao().getExpensesOnce()
                val cashbook = db.accountingDao().getCashbookOnce()

                val root = JSONObject().apply {
                    put("backupVersion", 1)
                    put("exportedAt", System.currentTimeMillis())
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
                                put("description", p.description)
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
                            })
                        }
                    })
                    put("salesCount", sales.size)
                    put("contractsCount", contracts.size)
                    put("cashbookCount", cashbook.size)
                }

                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(root.toString(2).toByteArray(Charsets.UTF_8))
                } ?: error("Unable to open output stream for backup.")

                products.size + customers.size + suppliers.size + expenses.size
            }
        }

    suspend fun importBackupFromUri(context: Context, db: ElectroPosDatabase, uri: Uri): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val jsonText = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    ?: error("Unable to read backup file.")
                val root = JSONObject(jsonText)
                var restored = 0

                val productsArr = root.optJSONArray("products") ?: JSONArray()
                for (i in 0 until productsArr.length()) {
                    val o = productsArr.getJSONObject(i)
                    db.productDao().insert(
                        ProductEntity(
                            uuid = o.optString("uuid").ifBlank { java.util.UUID.randomUUID().toString() },
                            name = o.getString("name"),
                            category = enumValues<ProductCategory>().firstOrNull { it.name == o.optString("category") }
                                ?: ProductCategory.OTHER,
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
                            description = o.optString("description")
                        )
                    )
                    restored++
                }

                val custArr = root.optJSONArray("customers") ?: JSONArray()
                for (i in 0 until custArr.length()) {
                    val o = custArr.getJSONObject(i)
                    db.customerDao().insert(
                        CustomerEntity(
                            uuid = o.optString("uuid").ifBlank { java.util.UUID.randomUUID().toString() },
                            name = o.getString("name"),
                            fatherName = o.optString("fatherName"),
                            cnic = o.optString("cnic"),
                            mobile = o.optString("mobile"),
                            whatsapp = o.optString("whatsapp"),
                            address = o.optString("address"),
                            city = o.optString("city"),
                            guarantorName = o.optString("guarantorName"),
                            guarantorCnic = o.optString("guarantorCnic"),
                            guarantorPhone = o.optString("guarantorPhone"),
                            guarantorAddress = o.optString("guarantorAddress")
                        )
                    )
                    restored++
                }

                val supArr = root.optJSONArray("suppliers") ?: JSONArray()
                for (i in 0 until supArr.length()) {
                    val o = supArr.getJSONObject(i)
                    db.supplierDao().insert(
                        SupplierEntity(
                            uuid = o.optString("uuid").ifBlank { java.util.UUID.randomUUID().toString() },
                            name = o.getString("name"),
                            contactPerson = o.optString("contactPerson"),
                            phone = o.optString("phone"),
                            email = o.optString("email"),
                            address = o.optString("address"),
                            totalPurchased = o.optDouble("totalPurchased", 0.0),
                            totalPaid = o.optDouble("totalPaid", 0.0)
                        )
                    )
                    restored++
                }

                restored
            }
        }
}
