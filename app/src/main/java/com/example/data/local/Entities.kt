package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.util.SecurityUtils

@Entity(
    tableName = "products",
    indices = [Index(value = ["uuid"], unique = true), Index(value = ["barcode"]), Index(value = ["serialOrImei"])]
)
data class ProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String = SecurityUtils.newUuid(),
    val name: String,
    val category: ProductCategory,
    val brand: String,
    val modelNumber: String,
    val barcode: String = "",
    val serialOrImei: String = "",
    val variations: String = "", // e.g., "Black / 8GB RAM / 256GB"
    val purchasePrice: Double,
    val wholesalePrice: Double,
    val retailPrice: Double,
    val installmentPrice: Double,
    val stockQty: Int,
    val minStockAlert: Int = 3,
    val warrantyMonths: Int = 12,
    val imageUri: String = "",
    val supplierName: String = "",
    val purchaseDate: Long = System.currentTimeMillis(),
    val description: String = "",
    val syncStatus: SyncStatus = SyncStatus.PENDING_SYNC,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "customers",
    indices = [Index(value = ["uuid"], unique = true), Index(value = ["cnic"]), Index(value = ["mobile"])]
)
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String = SecurityUtils.newUuid(),
    val name: String,
    val fatherName: String = "",
    val cnic: String = "",
    val mobile: String,
    val whatsapp: String = "",
    val address: String = "",
    val city: String = "",
    val photoUri: String = "",
    val cnicFrontUri: String = "",
    val cnicBackUri: String = "",
    val guarantorName: String = "",
    val guarantorCnic: String = "",
    val guarantorPhone: String = "",
    val guarantorAddress: String = "",
    val syncStatus: SyncStatus = SyncStatus.PENDING_SYNC,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "suppliers",
    indices = [Index(value = ["uuid"], unique = true)]
)
data class SupplierEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String = SecurityUtils.newUuid(),
    val name: String,
    val contactPerson: String = "",
    val phone: String,
    val email: String = "",
    val address: String = "",
    val totalPurchased: Double = 0.0,
    val totalPaid: Double = 0.0,
    val syncStatus: SyncStatus = SyncStatus.PENDING_SYNC,
    val updatedAt: Long = System.currentTimeMillis()
) {
    val outstandingBalance: Double get() = (totalPurchased - totalPaid).coerceAtLeast(0.0)
}

@Entity(
    tableName = "purchases",
    indices = [Index(value = ["uuid"], unique = true), Index(value = ["invoiceNumber"])]
)
data class PurchaseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String = SecurityUtils.newUuid(),
    val invoiceNumber: String,
    val supplierId: Long,
    val supplierName: String,
    val totalAmount: Double,
    val paidAmount: Double,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val purchaseDate: Long = System.currentTimeMillis(),
    val notes: String = "",
    val createdBy: String = "",
    val syncStatus: SyncStatus = SyncStatus.PENDING_SYNC
)

@Entity(
    tableName = "purchase_items",
    indices = [Index(value = ["purchaseId"])]
)
data class PurchaseItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val purchaseId: Long,
    val productId: Long,
    val productName: String,
    val quantity: Int,
    val unitCost: Double,
    val lineTotal: Double
)

@Entity(
    tableName = "supplier_payments",
    indices = [Index(value = ["uuid"], unique = true), Index(value = ["supplierId"])]
)
data class SupplierPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String = SecurityUtils.newUuid(),
    val supplierId: Long,
    val supplierName: String,
    val amount: Double,
    val paymentMethod: PaymentMethod,
    val reference: String = "",
    val paymentDate: Long = System.currentTimeMillis(),
    val recordedBy: String = "",
    val syncStatus: SyncStatus = SyncStatus.PENDING_SYNC
)

@Entity(
    tableName = "stock_adjustments",
    indices = [Index(value = ["uuid"], unique = true), Index(value = ["productId"])]
)
data class StockAdjustmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String = SecurityUtils.newUuid(),
    val productId: Long,
    val productName: String,
    val type: StockAdjustmentType,
    val quantityDelta: Int,
    val reason: String,
    val createdAt: Long = System.currentTimeMillis(),
    val createdBy: String = "",
    val syncStatus: SyncStatus = SyncStatus.PENDING_SYNC
)

@Entity(
    tableName = "sales",
    indices = [Index(value = ["uuid"], unique = true), Index(value = ["invoiceNumber"], unique = true)]
)
data class SaleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String = SecurityUtils.newUuid(),
    val invoiceNumber: String,
    val saleType: SaleType,
    val customerId: Long? = null,
    val customerName: String = "Walk-in Customer",
    val customerPhone: String = "",
    val subtotal: Double,
    val discountAmount: Double = 0.0,
    val grandTotal: Double,
    val paidAmount: Double,
    val remainingAmount: Double,
    val totalCost: Double,
    val profitAmount: Double,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val saleDate: Long = System.currentTimeMillis(),
    val cashierName: String = "",
    val status: String = "COMPLETED",
    val syncStatus: SyncStatus = SyncStatus.PENDING_SYNC
)

@Entity(
    tableName = "sale_items",
    indices = [Index(value = ["saleId"])]
)
data class SaleItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val saleId: Long,
    val productId: Long,
    val productName: String,
    val modelOrImei: String = "",
    val quantity: Int,
    val purchasePrice: Double,
    val unitPrice: Double,
    val lineTotal: Double,
    val lineProfit: Double
)

@Entity(
    tableName = "installment_contracts",
    indices = [Index(value = ["uuid"], unique = true), Index(value = ["customerId"]), Index(value = ["saleId"])]
)
data class InstallmentContractEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String = SecurityUtils.newUuid(),
    val saleId: Long,
    val invoiceNumber: String,
    val customerId: Long,
    val customerName: String,
    val customerFatherName: String,
    val customerCnic: String,
    val customerPhone: String,
    val customerWhatsapp: String = "",
    val customerAddress: String,
    val customerCity: String = "",
    val customerPhotoUri: String = "",
    val cnicFrontUri: String = "",
    val cnicBackUri: String = "",
    val guarantorName: String,
    val guarantorCnic: String,
    val guarantorPhone: String,
    val guarantorAddress: String,
    val productId: Long,
    val productName: String,
    val productBrand: String,
    val productModel: String,
    val productSerialOrImei: String,
    val productPurchasePrice: Double,
    val cashSalePrice: Double,
    val installmentSalePrice: Double,
    val specialDiscount: Double = 0.0,
    val downPayment: Double,
    val advancePayment: Double = 0.0,
    val remainingAmount: Double,
    val totalPaidTowardInstallments: Double = 0.0,
    val numberOfInstallments: Int,
    val frequency: InstallmentFrequency = InstallmentFrequency.MONTHLY,
    val installmentAmount: Double,
    val lateFeePerDay: Double = 0.0,
    val startDate: Long,
    val firstDueDate: Long,
    val status: ContractStatus = ContractStatus.ACTIVE,
    val agreementDate: Long = System.currentTimeMillis(),
    val syncStatus: SyncStatus = SyncStatus.PENDING_SYNC
) {
    val currentOutstanding: Double
        get() = (remainingAmount - totalPaidTowardInstallments).coerceAtLeast(0.0)
}

@Entity(
    tableName = "installment_schedules",
    indices = [Index(value = ["contractId"])]
)
data class InstallmentScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contractId: Long,
    val installmentNumber: Int,
    val dueDate: Long,
    val dueAmount: Double,
    val paidAmount: Double = 0.0,
    val lateFee: Double = 0.0,
    val paidDate: Long? = null,
    val status: ScheduleStatus = ScheduleStatus.UNPAID,
    val syncStatus: SyncStatus = SyncStatus.PENDING_SYNC
) {
    val balanceDue: Double get() = ((dueAmount + lateFee) - paidAmount).coerceAtLeast(0.0)
}

@Entity(
    tableName = "installment_payments",
    indices = [Index(value = ["uuid"], unique = true), Index(value = ["contractId"])]
)
data class InstallmentPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String = SecurityUtils.newUuid(),
    val contractId: Long,
    val invoiceNumber: String,
    val receiptNumber: String,
    val customerId: Long,
    val customerName: String,
    val amountPaid: Double,
    val lateFeePaid: Double = 0.0,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val paymentDate: Long = System.currentTimeMillis(),
    val collectedBy: String = "",
    val notes: String = "",
    val syncStatus: SyncStatus = SyncStatus.PENDING_SYNC
)

@Entity(
    tableName = "expenses",
    indices = [Index(value = ["uuid"], unique = true)]
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String = SecurityUtils.newUuid(),
    val category: ExpenseCategory,
    val amount: Double,
    val description: String,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val expenseDate: Long = System.currentTimeMillis(),
    val recordedBy: String = "",
    val syncStatus: SyncStatus = SyncStatus.PENDING_SYNC
)

@Entity(
    tableName = "cashbook_entries",
    indices = [Index(value = ["uuid"], unique = true), Index(value = ["entryDate"])]
)
data class CashbookEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String = SecurityUtils.newUuid(),
    val entryDate: Long = System.currentTimeMillis(),
    val type: CashbookType,
    val category: CashbookCategory,
    val debitAccount: String,
    val creditAccount: String,
    val amount: Double,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val referenceId: String = "",
    val description: String,
    val createdBy: String = "",
    val syncStatus: SyncStatus = SyncStatus.PENDING_SYNC
)

@Entity(
    tableName = "returns_warranty",
    indices = [Index(value = ["uuid"], unique = true)]
)
data class ReturnWarrantyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uuid: String = SecurityUtils.newUuid(),
    val saleId: Long? = null,
    val invoiceNumber: String = "",
    val productId: Long,
    val productName: String,
    val serialOrImei: String = "",
    val customerName: String = "",
    val claimType: ReturnClaimType,
    val condition: ReturnCondition = ReturnCondition.RESELLABLE,
    val quantity: Int = 1,
    val refundAmount: Double = 0.0,
    val repairNotes: String = "",
    val status: ClaimStatus = ClaimStatus.OPEN,
    val createdAt: Long = System.currentTimeMillis(),
    val handledBy: String = "",
    val syncStatus: SyncStatus = SyncStatus.PENDING_SYNC
)

@Entity(
    tableName = "user_accounts",
    indices = [Index(value = ["username"], unique = true)]
)
data class UserAccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val username: String,
    val fullName: String,
    val role: UserRole,
    val pinHash: String,
    val salt: String,
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "audit_logs")
data class AuditLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val actorName: String,
    val actorRole: String,
    val action: String,
    val module: String,
    val details: String,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "sync_history")
data class SyncHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val batchUuid: String = SecurityUtils.newUuid(),
    val syncedAt: Long = System.currentTimeMillis(),
    val itemsSynced: Int,
    val status: String,
    val endpoint: String,
    val message: String
)
