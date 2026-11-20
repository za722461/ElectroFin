package com.example.data.local

enum class ProductCategory(val displayName: String) {
    MOBILE_PHONES("Mobile Phones"),
    MOTORCYCLES("Motorcycles / Bikes"),
    LED_TVS("LED TVs"),
    REFRIGERATORS("Refrigerators"),
    AIR_CONDITIONERS("Air Conditioners (AC)"),
    WASHING_MACHINES("Washing Machines"),
    DEEP_FREEZERS("Deep Freezers"),
    COOLERS("Coolers"),
    FANS("Fans"),
    COMPUTERS_LAPTOPS("Computers & Laptops"),
    SOLAR_SYSTEMS("Solar Systems"),
    OTHER("Other Electronic Products")
}

enum class SyncStatus(val label: String) {
    PENDING_SYNC("Pending Sync"),
    SYNCED("Synced"),
    FAILED("Sync Failed"),
    CONFLICT("Conflict Resolved")
}

enum class SaleType(val label: String) {
    CASH("Cash Sale"),
    INSTALLMENT("Installment Sale")
}

enum class PaymentMethod(val label: String) {
    CASH("Cash"),
    BANK_TRANSFER("Bank Transfer"),
    CARD("Card / POS"),
    MOBILE_WALLET("Mobile Wallet")
}

enum class InstallmentFrequency(val label: String) {
    WEEKLY("Weekly"),
    MONTHLY("Monthly")
}

enum class ScheduleStatus(val label: String) {
    UNPAID("Unpaid"),
    PARTIAL("Partial"),
    PAID("Paid"),
    OVERDUE("Overdue")
}

enum class ContractStatus(val label: String) {
    ACTIVE("Active"),
    COMPLETED("Completed"),
    DEFAULTED("Defaulted"),
    RETURNED("Returned")
}

enum class ExpenseCategory(val label: String) {
    SHOP_RENT("Shop Rent"),
    ELECTRICITY_BILL("Electricity Bill"),
    EMPLOYEE_SALARY("Employee Salary"),
    TRANSPORTATION("Transportation"),
    REPAIRING("Repairing"),
    OTHER("Other Expenses")
}

enum class CashbookType(val label: String) {
    CASH_IN("Cash In"),
    CASH_OUT("Cash Out")
}

enum class CashbookCategory(val label: String) {
    OPENING_BALANCE("Opening Balance"),
    CASH_SALE("Cash Sale"),
    DOWN_PAYMENT("Installment Down Payment"),
    INSTALLMENT_COLLECTION("Installment Collection"),
    PURCHASE_PAYMENT("Stock Purchase"),
    SUPPLIER_PAYMENT("Supplier Payment"),
    EXPENSE("Business Expense"),
    REFUND("Customer Refund"),
    BANK_DEPOSIT("Bank Deposit"),
    BANK_WITHDRAWAL("Bank Withdrawal"),
    CASH_ADJUSTMENT("Cash Adjustment")
}

enum class StockAdjustmentType(val label: String) {
    PURCHASE("Stock Purchase"),
    SALE("POS Sale"),
    RETURN_RESELLABLE("Resellable Return"),
    DAMAGED("Damaged Stock"),
    MANUAL_ADJUSTMENT("Manual Adjustment")
}

enum class ReturnClaimType(val label: String) {
    CASH_RETURN("Cash Sale Return"),
    INSTALLMENT_RETURN("Installment Return"),
    EXCHANGE("Product Exchange"),
    WARRANTY_CLAIM("Warranty Claim"),
    REPAIR("Repair Service")
}

enum class ReturnCondition(val label: String) {
    RESELLABLE("Resellable"),
    DAMAGED("Damaged / Defective")
}

enum class ClaimStatus(val label: String) {
    OPEN("Open"),
    IN_REPAIR("In Repair"),
    RESOLVED("Resolved"),
    REFUNDED("Refunded")
}

enum class UserRole(
    val displayName: String,
    val canManageUsers: Boolean,
    val canViewFinancials: Boolean,
    val canManageProductsAndPrices: Boolean,
    val canManageStock: Boolean,
    val canApplyDiscounts: Boolean,
    val canCreateInstallments: Boolean,
    val canCollectInstallments: Boolean,
    val canManageExpenses: Boolean,
    val canBackupRestore: Boolean
) {
    SHOP_OWNER("Shop Owner", true, true, true, true, true, true, true, true, true)
}
