package com.example.data.local

import androidx.room.TypeConverter

class Converters {
    @TypeConverter fun fromProductCategory(v: ProductCategory): String = v.name
    @TypeConverter fun toProductCategory(v: String): ProductCategory =
        enumValues<ProductCategory>().firstOrNull { it.name == v } ?: ProductCategory.OTHER

    @TypeConverter fun fromSyncStatus(v: SyncStatus): String = v.name
    @TypeConverter fun toSyncStatus(v: String): SyncStatus =
        enumValues<SyncStatus>().firstOrNull { it.name == v } ?: SyncStatus.PENDING_SYNC

    @TypeConverter fun fromSaleType(v: SaleType): String = v.name
    @TypeConverter fun toSaleType(v: String): SaleType =
        enumValues<SaleType>().firstOrNull { it.name == v } ?: SaleType.CASH

    @TypeConverter fun fromPaymentMethod(v: PaymentMethod): String = v.name
    @TypeConverter fun toPaymentMethod(v: String): PaymentMethod =
        enumValues<PaymentMethod>().firstOrNull { it.name == v } ?: PaymentMethod.CASH

    @TypeConverter fun fromInstallmentFrequency(v: InstallmentFrequency): String = v.name
    @TypeConverter fun toInstallmentFrequency(v: String): InstallmentFrequency =
        enumValues<InstallmentFrequency>().firstOrNull { it.name == v } ?: InstallmentFrequency.MONTHLY

    @TypeConverter fun fromScheduleStatus(v: ScheduleStatus): String = v.name
    @TypeConverter fun toScheduleStatus(v: String): ScheduleStatus =
        enumValues<ScheduleStatus>().firstOrNull { it.name == v } ?: ScheduleStatus.UNPAID

    @TypeConverter fun fromContractStatus(v: ContractStatus): String = v.name
    @TypeConverter fun toContractStatus(v: String): ContractStatus =
        enumValues<ContractStatus>().firstOrNull { it.name == v } ?: ContractStatus.ACTIVE

    @TypeConverter fun fromExpenseCategory(v: ExpenseCategory): String = v.name
    @TypeConverter fun toExpenseCategory(v: String): ExpenseCategory =
        enumValues<ExpenseCategory>().firstOrNull { it.name == v } ?: ExpenseCategory.OTHER

    @TypeConverter fun fromCashbookType(v: CashbookType): String = v.name
    @TypeConverter fun toCashbookType(v: String): CashbookType =
        enumValues<CashbookType>().firstOrNull { it.name == v } ?: CashbookType.CASH_IN

    @TypeConverter fun fromCashbookCategory(v: CashbookCategory): String = v.name
    @TypeConverter fun toCashbookCategory(v: String): CashbookCategory =
        enumValues<CashbookCategory>().firstOrNull { it.name == v } ?: CashbookCategory.CASH_ADJUSTMENT

    @TypeConverter fun fromStockAdjustmentType(v: StockAdjustmentType): String = v.name
    @TypeConverter fun toStockAdjustmentType(v: String): StockAdjustmentType =
        enumValues<StockAdjustmentType>().firstOrNull { it.name == v } ?: StockAdjustmentType.MANUAL_ADJUSTMENT

    @TypeConverter fun fromReturnClaimType(v: ReturnClaimType): String = v.name
    @TypeConverter fun toReturnClaimType(v: String): ReturnClaimType =
        enumValues<ReturnClaimType>().firstOrNull { it.name == v } ?: ReturnClaimType.CASH_RETURN

    @TypeConverter fun fromReturnCondition(v: ReturnCondition): String = v.name
    @TypeConverter fun toReturnCondition(v: String): ReturnCondition =
        enumValues<ReturnCondition>().firstOrNull { it.name == v } ?: ReturnCondition.RESELLABLE

    @TypeConverter fun fromClaimStatus(v: ClaimStatus): String = v.name
    @TypeConverter fun toClaimStatus(v: String): ClaimStatus =
        enumValues<ClaimStatus>().firstOrNull { it.name == v } ?: ClaimStatus.OPEN

    @TypeConverter fun fromUserRole(v: UserRole): String = v.name
    @TypeConverter fun toUserRole(v: String): UserRole =
        enumValues<UserRole>().firstOrNull { it.name == v } ?: UserRole.SHOP_OWNER
}
