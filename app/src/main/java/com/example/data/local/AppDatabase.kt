package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.util.SecurityUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        ProductEntity::class,
        CustomerEntity::class,
        SupplierEntity::class,
        PurchaseEntity::class,
        PurchaseItemEntity::class,
        SupplierPaymentEntity::class,
        StockAdjustmentEntity::class,
        SaleEntity::class,
        SaleItemEntity::class,
        InstallmentContractEntity::class,
        InstallmentScheduleEntity::class,
        InstallmentPaymentEntity::class,
        ExpenseEntity::class,
        CashbookEntryEntity::class,
        ReturnWarrantyEntity::class,
        UserAccountEntity::class,
        AuditLogEntity::class,
        SyncHistoryEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class ElectroPosDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun customerDao(): CustomerDao
    abstract fun supplierDao(): SupplierDao
    abstract fun stockAdjustmentDao(): StockAdjustmentDao
    abstract fun saleDao(): SaleDao
    abstract fun installmentDao(): InstallmentDao
    abstract fun accountingDao(): AccountingDao
    abstract fun returnWarrantyDao(): ReturnWarrantyDao
    abstract fun securityAdminDao(): SecurityAdminDao

    suspend fun ensureDefaultUsersSeeded() {
        val dao = securityAdminDao()
        dao.deleteNonOwnerUsers()
        val existingOwner = dao.getUsersOnce().firstOrNull { it.username == "owner" }
        if (existingOwner != null) {
            if (!existingOwner.isActive || existingOwner.role != UserRole.SHOP_OWNER) {
                dao.updateUser(existingOwner.copy(isActive = true, role = UserRole.SHOP_OWNER))
            }
            return
        }
        val salt = SecurityUtils.generateSalt()
        dao.insertUser(
            UserAccountEntity(
                username = "owner",
                fullName = "Shop Owner",
                role = UserRole.SHOP_OWNER,
                pinHash = SecurityUtils.hashPin("1234", salt),
                salt = salt,
                isActive = true
            )
        )
    }

    companion object {
        @Volatile
        private var INSTANCE: ElectroPosDatabase? = null

        fun getInstance(context: Context): ElectroPosDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ElectroPosDatabase::class.java,
                    "electropos_offline.db"
                ).build().also { db ->
                    INSTANCE = db
                    CoroutineScope(Dispatchers.IO).launch {
                        db.ensureDefaultUsersSeeded()
                    }
                }
            }
        }
    }
}
