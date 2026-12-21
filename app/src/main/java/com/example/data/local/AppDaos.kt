package com.example.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductDao {
    @Query("SELECT * FROM products ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products")
    suspend fun getAllOnce(): List<ProductEntity>

    @Query("SELECT * FROM products WHERE id = :id")
    suspend fun getById(id: Long): ProductEntity?

    @Query("SELECT * FROM products WHERE uuid = :uuid LIMIT 1")
    suspend fun getByUuid(uuid: String): ProductEntity?

    @Query("SELECT * FROM products WHERE barcode = :code OR serialOrImei = :code LIMIT 1")
    suspend fun findByCode(code: String): ProductEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(product: ProductEntity): Long

    @Update
    suspend fun update(product: ProductEntity)

    @Delete
    suspend fun delete(product: ProductEntity)

    @Query("UPDATE products SET stockQty = stockQty + :delta, syncStatus = 'PENDING_SYNC', updatedAt = :updatedAt WHERE id = :productId")
    suspend fun adjustStock(productId: Long, delta: Int, updatedAt: Long = System.currentTimeMillis())

    @Query("SELECT * FROM products WHERE syncStatus != 'SYNCED'")
    suspend fun getPendingSync(): List<ProductEntity>

    @Query("DELETE FROM products WHERE uuid = :uuid")
    suspend fun deleteByUuid(uuid: String)

    @Query("DELETE FROM products")
    suspend fun clearAll()

    @Query("UPDATE products SET syncStatus = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markSynced(uuids: List<String>)
}

@Dao
interface CustomerDao {
    @Query("SELECT * FROM customers ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<CustomerEntity>>

    @Query("SELECT * FROM customers")
    suspend fun getAllOnce(): List<CustomerEntity>

    @Query("SELECT * FROM customers WHERE id = :id")
    suspend fun getById(id: Long): CustomerEntity?

    @Query("SELECT * FROM customers WHERE uuid = :uuid LIMIT 1")
    suspend fun getByUuid(uuid: String): CustomerEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(customer: CustomerEntity): Long

    @Update
    suspend fun update(customer: CustomerEntity)

    @Delete
    suspend fun delete(customer: CustomerEntity)

    @Query("SELECT * FROM customers WHERE syncStatus != 'SYNCED'")
    suspend fun getPendingSync(): List<CustomerEntity>

    @Query("DELETE FROM customers WHERE uuid = :uuid")
    suspend fun deleteByUuid(uuid: String)

    @Query("DELETE FROM customers")
    suspend fun clearAll()

    @Query("UPDATE customers SET syncStatus = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markSynced(uuids: List<String>)
}

@Dao
interface SupplierDao {
    @Query("SELECT * FROM suppliers ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<SupplierEntity>>

    @Query("SELECT * FROM suppliers")
    suspend fun getAllOnce(): List<SupplierEntity>

    @Query("SELECT * FROM suppliers WHERE id = :id")
    suspend fun getById(id: Long): SupplierEntity?

    @Query("SELECT * FROM suppliers WHERE uuid = :uuid LIMIT 1")
    suspend fun getByUuid(uuid: String): SupplierEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(supplier: SupplierEntity): Long

    @Update
    suspend fun update(supplier: SupplierEntity)

    @Query("SELECT * FROM suppliers WHERE syncStatus != 'SYNCED'")
    suspend fun getPendingSync(): List<SupplierEntity>

    @Query("UPDATE suppliers SET syncStatus = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markSynced(uuids: List<String>)

    @Query("SELECT * FROM purchases ORDER BY purchaseDate DESC")
    fun observePurchases(): Flow<List<PurchaseEntity>>

    @Query("SELECT * FROM purchases")
    suspend fun getPurchasesOnce(): List<PurchaseEntity>

    @Query("SELECT * FROM purchases WHERE uuid = :uuid LIMIT 1")
    suspend fun getPurchaseByUuid(uuid: String): PurchaseEntity?

    @Query("SELECT * FROM purchases WHERE syncStatus != 'SYNCED'")
    suspend fun getPendingPurchases(): List<PurchaseEntity>

    @Query("UPDATE purchases SET syncStatus = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markPurchasesSynced(uuids: List<String>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchase(purchase: PurchaseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPurchaseItems(items: List<PurchaseItemEntity>)

    @Query("SELECT * FROM purchase_items WHERE purchaseId = :purchaseId")
    suspend fun getPurchaseItems(purchaseId: Long): List<PurchaseItemEntity>

    @Query("SELECT * FROM supplier_payments ORDER BY paymentDate DESC")
    fun observeSupplierPayments(): Flow<List<SupplierPaymentEntity>>

    @Query("SELECT * FROM supplier_payments WHERE uuid = :uuid LIMIT 1")
    suspend fun getSupplierPaymentByUuid(uuid: String): SupplierPaymentEntity?

    @Query("SELECT * FROM supplier_payments WHERE syncStatus != 'SYNCED'")
    suspend fun getPendingSupplierPayments(): List<SupplierPaymentEntity>

    @Query("UPDATE supplier_payments SET syncStatus = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markSupplierPaymentsSynced(uuids: List<String>)

    @Query("DELETE FROM suppliers WHERE uuid = :uuid")
    suspend fun deleteSupplierByUuid(uuid: String)

    @Query("DELETE FROM suppliers")
    suspend fun clearSuppliers()

    @Query("DELETE FROM purchases WHERE uuid = :uuid")
    suspend fun deletePurchaseByUuid(uuid: String)

    @Query("DELETE FROM purchases")
    suspend fun clearPurchases()

    @Query("SELECT * FROM supplier_payments ORDER BY paymentDate DESC")
    suspend fun getSupplierPaymentsOnce(): List<SupplierPaymentEntity>

    @Query("DELETE FROM supplier_payments WHERE uuid = :uuid")
    suspend fun deleteSupplierPaymentByUuid(uuid: String)

    @Query("DELETE FROM supplier_payments")
    suspend fun clearSupplierPayments()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSupplierPayment(payment: SupplierPaymentEntity): Long
}

@Dao
interface StockAdjustmentDao {
    @Query("SELECT * FROM stock_adjustments ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<StockAdjustmentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(adjustment: StockAdjustmentEntity): Long
}

@Dao
interface SaleDao {
    @Query("SELECT * FROM sales ORDER BY saleDate DESC")
    fun observeAllSales(): Flow<List<SaleEntity>>

    @Query("SELECT * FROM sales")
    suspend fun getAllSalesOnce(): List<SaleEntity>

    @Query("SELECT * FROM sales WHERE uuid = :uuid LIMIT 1")
    suspend fun getSaleByUuid(uuid: String): SaleEntity?

    @Query("SELECT * FROM sale_items")
    fun observeAllSaleItems(): Flow<List<SaleItemEntity>>

    @Query("SELECT * FROM sale_items WHERE saleId = :saleId")
    suspend fun getSaleItems(saleId: Long): List<SaleItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSale(sale: SaleEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSaleItems(items: List<SaleItemEntity>)

    @Query("UPDATE sales SET status = :status, syncStatus = 'PENDING_SYNC' WHERE id = :saleId")
    suspend fun updateStatus(saleId: Long, status: String)

    @Query("SELECT * FROM sales WHERE syncStatus != 'SYNCED'")
    suspend fun getPendingSync(): List<SaleEntity>

    @Query("DELETE FROM sales WHERE uuid = :uuid")
    suspend fun deleteByUuid(uuid: String)

    @Query("DELETE FROM sales")
    suspend fun clearSales()

    @Query("DELETE FROM sale_items")
    suspend fun clearSaleItems()

    @Query("UPDATE sales SET syncStatus = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markSynced(uuids: List<String>)
}

@Dao
interface InstallmentDao {
    @Query("SELECT * FROM installment_contracts ORDER BY agreementDate DESC")
    fun observeContracts(): Flow<List<InstallmentContractEntity>>

    @Query("SELECT * FROM installment_contracts")
    suspend fun getContractsOnce(): List<InstallmentContractEntity>

    @Query("SELECT * FROM installment_contracts WHERE id = :contractId")
    suspend fun getContractById(contractId: Long): InstallmentContractEntity?

    @Query("SELECT * FROM installment_contracts WHERE uuid = :uuid LIMIT 1")
    suspend fun getContractByUuid(uuid: String): InstallmentContractEntity?

    @Query("SELECT * FROM installment_schedules ORDER BY dueDate ASC")
    fun observeAllSchedules(): Flow<List<InstallmentScheduleEntity>>

    @Query("SELECT * FROM installment_schedules WHERE contractId = :contractId ORDER BY installmentNumber ASC")
    suspend fun getSchedulesForContract(contractId: Long): List<InstallmentScheduleEntity>

    @Query("SELECT * FROM installment_payments ORDER BY paymentDate DESC")
    fun observeAllPayments(): Flow<List<InstallmentPaymentEntity>>

    @Query("SELECT * FROM installment_payments")
    suspend fun getPaymentsOnce(): List<InstallmentPaymentEntity>

    @Query("SELECT * FROM installment_payments WHERE uuid = :uuid LIMIT 1")
    suspend fun getPaymentByUuid(uuid: String): InstallmentPaymentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertContract(contract: InstallmentContractEntity): Long

    @Update
    suspend fun updateContract(contract: InstallmentContractEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSchedules(schedules: List<InstallmentScheduleEntity>)

    @Update
    suspend fun updateSchedule(schedule: InstallmentScheduleEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPayment(payment: InstallmentPaymentEntity): Long

    @Query("SELECT * FROM installment_contracts WHERE syncStatus != 'SYNCED'")
    suspend fun getPendingContracts(): List<InstallmentContractEntity>

    @Query("SELECT * FROM installment_payments WHERE syncStatus != 'SYNCED'")
    suspend fun getPendingPayments(): List<InstallmentPaymentEntity>

    @Query("DELETE FROM installment_contracts WHERE uuid = :uuid")
    suspend fun deleteContractByUuid(uuid: String)

    @Query("DELETE FROM installment_contracts")
    suspend fun clearContracts()

    @Query("DELETE FROM installment_schedules")
    suspend fun clearSchedules()

    @Query("DELETE FROM installment_payments WHERE uuid = :uuid")
    suspend fun deletePaymentByUuid(uuid: String)

    @Query("DELETE FROM installment_payments")
    suspend fun clearPayments()

    @Query("UPDATE installment_contracts SET syncStatus = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markContractsSynced(uuids: List<String>)

    @Query("UPDATE installment_payments SET syncStatus = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markPaymentsSynced(uuids: List<String>)
}

@Dao
interface AccountingDao {
    @Query("SELECT * FROM expenses ORDER BY expenseDate DESC")
    fun observeExpenses(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses")
    suspend fun getExpensesOnce(): List<ExpenseEntity>

    @Query("SELECT * FROM expenses WHERE uuid = :uuid LIMIT 1")
    suspend fun getExpenseByUuid(uuid: String): ExpenseEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: ExpenseEntity): Long

    @Delete
    suspend fun deleteExpense(expense: ExpenseEntity)

    @Query("SELECT * FROM cashbook_entries ORDER BY entryDate DESC")
    fun observeCashbook(): Flow<List<CashbookEntryEntity>>

    @Query("SELECT * FROM cashbook_entries")
    suspend fun getCashbookOnce(): List<CashbookEntryEntity>

    @Query("SELECT * FROM cashbook_entries WHERE uuid = :uuid LIMIT 1")
    suspend fun getCashbookByUuid(uuid: String): CashbookEntryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCashbook(entry: CashbookEntryEntity): Long

    @Query("SELECT * FROM expenses WHERE syncStatus != 'SYNCED'")
    suspend fun getPendingExpenses(): List<ExpenseEntity>

    @Query("SELECT * FROM cashbook_entries WHERE syncStatus != 'SYNCED'")
    suspend fun getPendingCashbook(): List<CashbookEntryEntity>

    @Query("DELETE FROM expenses WHERE uuid = :uuid")
    suspend fun deleteExpenseByUuid(uuid: String)

    @Query("DELETE FROM expenses")
    suspend fun clearExpenses()

    @Query("DELETE FROM cashbook_entries WHERE uuid = :uuid")
    suspend fun deleteCashbookByUuid(uuid: String)

    @Query("DELETE FROM cashbook_entries")
    suspend fun clearCashbook()

    @Query("UPDATE expenses SET syncStatus = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markExpensesSynced(uuids: List<String>)

    @Query("UPDATE cashbook_entries SET syncStatus = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markCashbookSynced(uuids: List<String>)
}

@Dao
interface ReturnWarrantyDao {
    @Query("SELECT * FROM returns_warranty ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<ReturnWarrantyEntity>>

    @Query("SELECT * FROM returns_warranty WHERE uuid = :uuid LIMIT 1")
    suspend fun getByUuid(uuid: String): ReturnWarrantyEntity?

    @Query("SELECT * FROM returns_warranty WHERE syncStatus != 'SYNCED'")
    suspend fun getPendingSync(): List<ReturnWarrantyEntity>

    @Query("UPDATE returns_warranty SET syncStatus = 'SYNCED' WHERE uuid IN (:uuids)")
    suspend fun markSynced(uuids: List<String>)

    @Query("SELECT * FROM returns_warranty ORDER BY createdAt DESC")
    suspend fun getAllOnce(): List<ReturnWarrantyEntity>

    @Query("DELETE FROM returns_warranty WHERE uuid = :uuid")
    suspend fun deleteByUuid(uuid: String)

    @Query("DELETE FROM returns_warranty")
    suspend fun clearAll()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(claim: ReturnWarrantyEntity): Long

    @Update
    suspend fun update(claim: ReturnWarrantyEntity)
}

@Dao
interface SecurityAdminDao {
    @Query("SELECT * FROM user_accounts ORDER BY id ASC")
    fun observeUsers(): Flow<List<UserAccountEntity>>

    @Query("SELECT * FROM user_accounts")
    suspend fun getUsersOnce(): List<UserAccountEntity>

    @Query("SELECT * FROM user_accounts WHERE id = :id")
    suspend fun getUserById(id: Long): UserAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: UserAccountEntity): Long

    @Update
    suspend fun updateUser(user: UserAccountEntity)

    @Query("DELETE FROM user_accounts WHERE username != 'owner'")
    suspend fun deleteNonOwnerUsers()

    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC LIMIT 250")
    fun observeAuditLogs(): Flow<List<AuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAuditLog(log: AuditLogEntity)

    @Query("SELECT * FROM sync_history ORDER BY syncedAt DESC LIMIT 100")
    fun observeSyncHistory(): Flow<List<SyncHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSyncHistory(history: SyncHistoryEntity)
}
