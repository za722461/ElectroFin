package com.example.ui.i18n

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.*
import com.example.data.preferences.AppLanguage
import com.example.ui.DashboardPeriod
import com.example.ui.screens.DateRangeFilter
import com.example.ui.screens.ReportType
import com.example.ui.theme.ThemeMode

interface AppStrings {
    val language: AppLanguage
    // Common
    val cancel: String
    val save: String
    val close: String
    val done: String
    val update: String
    val submit: String
    val apply: String
    val add: String
    val clear: String
    val sell: String
    val all: String
    val optional: String
    val walkIn: String
    val navigateBack: String
    val loadStarterCatalog: String
    val printPdf: String
    val whatsAppPdf: String
    val thermalPrint: String
    val confirmAndReceipt: String
    val setDate: String

    // Navigation Tabs & Screen Titles
    val navDashboard: String
    val navPos: String
    val navProducts: String
    val navInstallments: String
    val navMore: String
    val titlePos: String
    val titleProducts: String
    val titleInstallments: String
    val titleMore: String
    val titleInventory: String
    val titlePurchases: String
    val titleCustomers: String
    val titleSuppliers: String
    val titleExpenses: String
    val titleCashbook: String
    val titleReports: String
    val titleReturns: String
    val titleSettings: String
    val titleAiAssistant: String

    // TopBar & Sync Status
    val synced: String
    val switchOrSignOut: String
    val onlineSyncStatus: String
    val offlineMode: String

    // Google Auth Screen
    val googleAuthTitle: String
    val googleAuthSubtitle: String
    val googleAuthOfflineFirstTitle: String
    val googleAuthVaultSubtitle: String
    val checkingGoogleSession: String
    val signingIn: String
    val signInWithGoogle: String

    // Auth PIN Screen
    val offlineSqliteSyncReady: String
    val offlineSqliteActive: String
    val shopOwner: String
    val singleOwnerTerminal: String
    val enterOwnerPin: String
    val ownerProfileInitializing: String
    val incorrectOwnerPin: String
    val unlockShopPos: String
    val defaultPinHint: String
    val fillPin: String

    // Dashboard Screen
    val availableCashBalance: String
    val restricted: String
    val newSale: String
    val todaysSales: String
    val cashSales: String
    val installments: String
    val noProductsYetTitle: String
    val noProductsYetDesc: String
    val totalProducts: String
    val stockQuantity: String
    val unitsOnHand: String
    val lowStockSuffix: String
    val customerReceivables: String
    val receivablesSubtitle: String
    val supplierPayables: String
    val payablesSubtitle: String
    val pendingInstallments: String
    val overdueInstallments: String
    val quickBusinessActions: String
    val collectEmi: String
    val addExpense: String
    val pnlReport: String
    val profitWord: String
    val lossWord: String
    val purchasesWord: String
    val expensesWord: String
    val netDeficitIfAny: String
    val salesVsExpenses: String
    val salesWord: String
    val todaysRevenueMix: String
    val cashWord: String
    val installmentWord: String

    // POS Sale Screen
    val searchPosPlaceholder: String
    val barcodeImeiPlaceholder: String
    val scan: String
    val noPosProductsDesc: String
    val tapProductInstruction: String
    val clearCart: String
    val outOfStock: String
    val checkout: String
    val chooseHowToSell: String
    val cashSaleOption: String
    val installmentSaleOption: String
    val addToMultiItemCart: String
    val selectSaleType: String
    val cashSaleUpper: String
    val installmentSaleUpper: String
    val multiItemInstNote: String
    val completeCashSale: String
    val selectExistingCustomerOpt: String
    val newCustomerFillBelow: String
    val newCustomer: String
    val customerDataCompulsory: String
    val customerNameReq: String
    val customerMobileReq: String
    val customerNameMobileCompulsoryErr: String
    val mobileImeiRequiredTitle: String
    val bikeDocsTitle: String
    val engineNumber: String
    val chassisNumber: String
    val regPlateOpt: String
    val bikeDocsVerifiedLabel: String
    val attachBikeDocOpt: String
    val bikeDocAttached: String
    val extraCustomerPaymentOpt: String
    val fatherNameOpt: String
    val cnicOpt: String
    val addressOpt: String
    val enterCustomerNameMobileBtn: String
    val enterMobileImeiBtn: String
    val editUnitPrice: String
    val unitSalePrice: String

    // Products & Inventory
    val addProduct: String
    val searchProductsPlaceholder: String
    val noProductsFound: String
    val noProductsFoundDesc: String
    val addElectronicsProduct: String
    val editProduct: String
    val pickProductImage: String
    val changeProductImage: String
    val productNameReq: String
    val category: String
    val brandReq: String
    val modelNo: String
    val barcodeQr: String
    val mobileImeiNumber: String
    val engineChassisNo: String
    val serialModelId: String
    val variationsLabel: String
    val wholesale: String
    val stockQty: String
    val minAlert: String
    val warrantyMonthsLabel: String
    val supplierName: String
    val description: String
    val saveProduct: String
    val stockAndMargins: String
    val history: String
    val inventoryCostValuation: String
    val totalUnits: String
    val adjust: String
    val quantityChangeHint: String
    val reasonReference: String

    // Installments Screen
    val newInstallmentSale: String
    val searchInstallmentPlaceholder: String
    val overdueOnly: String
    val noContractsTitle: String
    val noContractsDesc: String
    val receivePayment: String
    val pdfAgreement: String
    val hide: String
    val schedule: String
    val overdueUpper: String
    val paymentHistory: String
    val latePaymentCharges: String
    val notesReceiptMemo: String
    val noInStockProducts: String
    val addInventoryFirst: String
    val step1ProductDetails: String
    val selectProductReq: String
    val mobileImeiVerifyTitle: String
    val mobileImei1Req: String
    val mobileImei2Opt: String
    val mobileBoxPhotoOpt: String
    val mobileBoxPhotoAttached: String
    val bikeDocsCheckAttach: String
    val attachBikeFilePhotoOpt: String
    val unitSerialOpt: String
    val step2CustomerCompulsory: String
    val customerCompulsoryHelper: String
    val quickFillCustomerOpt: String
    val fatherNameReq: String
    val cnicReq: String
    val mobileReq: String
    val completeAddressReq: String
    val whatsappOpt: String
    val cityOpt: String
    val step3KycPhotosOpt: String
    val photoOpt: String
    val photoChecked: String
    val cnicFront: String
    val cnicFrontChecked: String
    val cnicBack: String
    val cnicBackChecked: String
    val step4GuarantorOpt: String
    val guarantorNameOpt: String
    val guarantorCnicOpt: String
    val guarantorPhoneOpt: String
    val guarantorAddressOpt: String
    val step5CustomPlan: String
    val customTotalPrice: String
    val discountOpt: String
    val downPaymentOpt: String
    val advancePayOpt: String
    val noDownPay: String
    val numInstallmentsCustom: String
    val customEmiOpt: String
    val autoHint: String
    val customDays: String
    val intervalDaysReq: String
    val lateChargePerDayOpt: String
    val startDateCustom: String
    val firstDueDateCustom: String
    val customPlanPreview: String
    val fillCompulsoryCustomerBtn: String
    val confirmAndGenerateAgreement: String

    // More Hub & Modules
    val moduleInventorySub: String
    val modulePurchasesSub: String
    val moduleCustomersSub: String
    val moduleSuppliersSub: String
    val moduleExpensesSub: String
    val moduleCashbookSub: String
    val moduleReportsSub: String
    val moduleReturnsSub: String
    val moduleSettingsSub: String
    val moduleAiAssistantSub: String

    // Customers & Returns
    val addCustomer: String
    val searchCustomerPlaceholder: String
    val noCustomersTitle: String
    val noCustomersDesc: String
    val fullNameReq: String
    val extraDetailsGuarantorOpt: String
    val newClaimReturn: String
    val noReturnsTitle: String
    val noReturnsDesc: String
    val markResolved: String
    val returnWarrantyRepair: String
    val addProductsFirst: String
    val productLabel: String
    val invoiceNo: String
    val qtyLabel: String
    val repairReturnNotes: String

    // Purchases & Suppliers
    val newPurchase: String
    val noPurchasesTitle: String
    val noPurchasesDesc: String
    val recordStockPurchase: String
    val addSupplierProductFirst: String
    val selectSupplier: String
    val supplierLabel: String
    val supplierInvoiceNo: String
    val selectProduct: String
    val unitCost: String
    val savePurchase: String
    val addSupplier: String
    val noSuppliersTitle: String
    val noSuppliersDesc: String
    val payVendor: String
    val recentSupplierPayments: String
    val addElectronicsSupplier: String
    val companySupplierNameReq: String
    val contactPerson: String
    val phoneNumberReq: String
    val emailLabel: String
    val addressLabel: String
    val recordPayment: String
    val invoiceChequeRef: String

    // Expenses, Cashbook & Reports
    val totalRecordedExpenses: String
    val noExpensesTitle: String
    val noExpensesDesc: String
    val recordBusinessExpense: String
    val saveExpense: String
    val cashBankEntry: String
    val cashbookSummary: String
    val cashbookEmptyTitle: String
    val cashbookEmptyDesc: String
    val manualCashbookEntry: String
    val narrationReference: String
    val postEntry: String
    val pdf: String
    val excelCsv: String
    val printReportDesc: String

    // Settings
    val tabStoreTheme: String
    val tabCloudSync: String
    val tabPrinter: String
    val tabOwnerPin: String
    val tabAuditBackup: String
    val appLanguageTitle: String
    val appLanguageSubtitle: String
    val appearanceMode: String
    val businessProfileTemplate: String
    val businessName: String
    val tagline: String
    val phoneNumber: String
    val shopAddress: String
    val currencySymbolLabel: String
    val installmentLegalTerms: String
    val saveProfileTerms: String
    val loadStarter6Cats: String
    val liveCloudFirestoreSync: String
    val googleSessionActive: String
    val networkOnline: String
    val networkOffline: String
    val syncNow: String
    val restoreCloud: String
    val signOutGoogleAccount: String
    val autoSyncLiveOnline: String
    val advancedRestEndpoint: String
    val customRestUrlOpt: String
    val leaveBlankForFirestore: String
    val jwtTokenOpt: String
    val saveAdvancedSync: String
    val syncHistory: String
    val scanPairedPrinters: String
    val singleOwnerShopMode: String
    val changeOwnerPin: String
    val newPinRange: String
    val confirmNewPin: String
    val updateOwnerPin: String
    val backupDatabase: String
    val restoreBackup: String
    val securityAuditLogs: String

    // Receipt Dialogs
    val cashSaleReceipt: String
    val standardView: String
    val subtotal: String
    val discount: String
    val grandTotal: String
    val remainingBalance: String
    val installmentAgreement: String
    val downPlusAdvance: String
    val remainingFinanced: String
    val plan: String
    val amountPaid: String
    val lateFeePaid: String
    val method: String

    // Business Insights & Advisor
    val aiAssistantBtn: String
    val aiAssistantEmptyTitle: String
    val aiAssistantEmptyDesc: String
    val aiQuickInsights: String
    val aiQuickRecovery: String
    val aiQuickStock: String
    val aiAskHint: String
    val aiAttachPhoto: String
    val aiPhotoAttached: String
    val aiSend: String
    val aiClearChat: String
    val aiThinking: String
    val aiShareReply: String

    // Model-Specific Document Verification
    val modelDocsRequiredLabel: String
    val modelDocsCompulsoryHint: String
    val checkModelDocsBtn: String
    val compulsoryTag: String

    // Portal Auth & Super Admin Panel
    val portalLoginTitle: String
    val portalLoginSubtitle: String
    val portalEmailLabel: String
    val portalPasswordLabel: String
    val portalSignInBtn: String
    val portalAdminSetupTitle: String
    val portalAdminSetupDesc: String
    val portalConfirmPasswordLabel: String
    val portalCreateAdminBtn: String
    val adminPanelTitle: String
    val adminCreateShopBtn: String
    val adminTotalShops: String
    val adminActiveShops: String
    val adminSuspendedShops: String
    val adminSearchShopsHint: String
    val adminOpenShopBtn: String
    val adminEditShopBtn: String
    val adminSuspendShop: String
    val adminActivateShop: String
    val adminDeleteShop: String
    val adminDeleteShopConfirm: String
    val adminModeBannerPrefix: String
    val adminBackToPanelBtn: String
    val adminCloudSyncTitle: String
    val adminConnectCloudBtn: String
    val adminSyncAllShopsBtn: String
    val adminRestoreShopsBtn: String
    val adminSecuritySettings: String
    val adminShopNameLabel: String
    val adminOwnerNameLabel: String
    val adminOwnerPhoneLabel: String
    val adminAssignGmailLabel: String
    val adminAssignPasswordLabel: String
    val adminAssignNewPasswordOpt: String
    val adminNotesLabel: String
    val adminNoShopsTitle: String
    val adminNoShopsDesc: String
    val signOutShopAccount: String
    val lockStaffPin: String

    // Shop Subscription Packages & 3-Day Alerts
    val adminPackageLabel: String
    val adminRenewPackageLabel: String
    val adminRenewNowBtn: String
    val pkgStatusLifetime: String
    val pkgStatusExpired: String
    val pkgExpiringSoonBannerTitle: String
    val pkgExpiredTitle: String
    val pkgExpiredDesc: String
    val pkgExpiresOnLabel: String
    val pkgDaysLeftSuffix: String
    val pkgContactAdminToRenew: String
    val pkgGotItBtn: String

    // Developer-Only Admin & Multi-Device Shop Strings
    val developerAdminDialogTitle: String
    val developerAdminDialogDesc: String
    val developerVerifyGoogleBtn: String
    val developerSetBackupPassHint: String
    val adminCloudWarningUnlinked: String
    val shopSuspendedTitle: String
    val shopSuspendedDesc: String
    val shopConnectCloudBtn: String
    val shopCloudBackupPrompt: String

    fun subscriptionPlanLabel(plan: com.example.admin.ShopSubscriptionPlan): String = when (language) {
        AppLanguage.ENGLISH -> plan.labelEn
        AppLanguage.URDU -> plan.labelUr
    }

    fun categoryLabel(cat: ProductCategory): String = when (language) {
        AppLanguage.ENGLISH -> cat.displayName
        AppLanguage.URDU -> when (cat) {
            ProductCategory.MOBILE_PHONES -> "موبائل فونز"
            ProductCategory.MOTORCYCLES -> "موٹر سائیکل / بائیک"
            ProductCategory.LED_TVS -> "ایل ای ڈی ٹی وی"
            ProductCategory.REFRIGERATORS -> "فریج / ریفریجریٹر"
            ProductCategory.AIR_CONDITIONERS -> "ایئر کنڈیشنر (AC)"
            ProductCategory.WASHING_MACHINES -> "واشنگ مشین"
            ProductCategory.DEEP_FREEZERS -> "ڈیپ فریزر"
            ProductCategory.COOLERS -> "کولر"
            ProductCategory.FANS -> "پنکھے"
            ProductCategory.COMPUTERS_LAPTOPS -> "کمپیوٹر اور لیپ ٹاپ"
            ProductCategory.SOLAR_SYSTEMS -> "سولر سسٹم"
            ProductCategory.OTHER -> "دیگر الیکٹرانکس"
        }
    }

    fun syncLabel(status: SyncStatus): String = when (language) {
        AppLanguage.ENGLISH -> status.label
        AppLanguage.URDU -> when (status) {
            SyncStatus.PENDING_SYNC -> "سنک باقی"
            SyncStatus.SYNCED -> "سنک شدہ"
            SyncStatus.FAILED -> "سنک ناکام"
            SyncStatus.CONFLICT -> "حل شدہ"
        }
    }

    fun saleTypeLabel(type: SaleType): String = when (language) {
        AppLanguage.ENGLISH -> type.label
        AppLanguage.URDU -> when (type) {
            SaleType.CASH -> "نقد فروخت"
            SaleType.INSTALLMENT -> "اقساط پر فروخت"
        }
    }

    fun paymentMethodLabel(method: PaymentMethod): String = when (language) {
        AppLanguage.ENGLISH -> method.label
        AppLanguage.URDU -> when (method) {
            PaymentMethod.CASH -> "نقد (کیش)"
            PaymentMethod.BANK_TRANSFER -> "بینک ٹرانسفر"
            PaymentMethod.CARD -> "کارڈ / POS"
            PaymentMethod.MOBILE_WALLET -> "موبائل والٹ"
        }
    }

    fun shortPaymentMethod(method: PaymentMethod): String = when (language) {
        AppLanguage.ENGLISH -> method.label.split(" ").first()
        AppLanguage.URDU -> when (method) {
            PaymentMethod.CASH -> "نقد"
            PaymentMethod.BANK_TRANSFER -> "بینک"
            PaymentMethod.CARD -> "کارڈ"
            PaymentMethod.MOBILE_WALLET -> "والٹ"
        }
    }

    fun frequencyLabel(freq: InstallmentFrequency): String = when (language) {
        AppLanguage.ENGLISH -> freq.label
        AppLanguage.URDU -> when (freq) {
            InstallmentFrequency.WEEKLY -> "ہفتہ وار"
            InstallmentFrequency.MONTHLY -> "ماہانہ"
        }
    }

    fun scheduleStatusLabel(status: ScheduleStatus): String = when (language) {
        AppLanguage.ENGLISH -> status.label
        AppLanguage.URDU -> when (status) {
            ScheduleStatus.UNPAID -> "باقی"
            ScheduleStatus.PARTIAL -> "جزوی ادا"
            ScheduleStatus.PAID -> "ادا شدہ"
            ScheduleStatus.OVERDUE -> "تاخیر شدہ"
        }
    }

    fun expenseCategoryLabel(cat: ExpenseCategory): String = when (language) {
        AppLanguage.ENGLISH -> cat.label
        AppLanguage.URDU -> when (cat) {
            ExpenseCategory.SHOP_RENT -> "دکان کا کرایہ"
            ExpenseCategory.ELECTRICITY_BILL -> "بجلی کا بل"
            ExpenseCategory.EMPLOYEE_SALARY -> "ملازم کی تنخواہ"
            ExpenseCategory.TRANSPORTATION -> "کرایہ / ٹرانسپورٹ"
            ExpenseCategory.REPAIRING -> "مرمت"
            ExpenseCategory.OTHER -> "دیگر اخراجات"
        }
    }

    fun cashbookTypeLabel(type: CashbookType): String = when (language) {
        AppLanguage.ENGLISH -> type.label
        AppLanguage.URDU -> when (type) {
            CashbookType.CASH_IN -> "کیش آمد (جمع)"
            CashbookType.CASH_OUT -> "کیش خرچ (نکال)"
        }
    }

    fun cashbookCategoryLabel(cat: CashbookCategory): String = when (language) {
        AppLanguage.ENGLISH -> cat.label
        AppLanguage.URDU -> when (cat) {
            CashbookCategory.OPENING_BALANCE -> "افتتاحی بیلنس"
            CashbookCategory.CASH_SALE -> "نقد فروخت"
            CashbookCategory.DOWN_PAYMENT -> "ایڈوانس / ڈاؤن پیمنٹ"
            CashbookCategory.INSTALLMENT_COLLECTION -> "قسط کی وصولی"
            CashbookCategory.PURCHASE_PAYMENT -> "اسٹاک خریداری"
            CashbookCategory.SUPPLIER_PAYMENT -> "سپلائر ادائیگی"
            CashbookCategory.EXPENSE -> "دکان کا خرچ"
            CashbookCategory.REFUND -> "کسٹمر واپسی"
            CashbookCategory.BANK_DEPOSIT -> "بینک جمع"
            CashbookCategory.BANK_WITHDRAWAL -> "بینک نکاسی"
            CashbookCategory.CASH_ADJUSTMENT -> "کیش ایڈجسٹمنٹ"
        }
    }

    fun stockAdjustmentLabel(type: StockAdjustmentType): String = when (language) {
        AppLanguage.ENGLISH -> type.label
        AppLanguage.URDU -> when (type) {
            StockAdjustmentType.PURCHASE -> "خریداری"
            StockAdjustmentType.SALE -> "فروخت"
            StockAdjustmentType.RETURN_RESELLABLE -> "واپسی (قابل فروخت)"
            StockAdjustmentType.DAMAGED -> "خراب اسٹاک"
            StockAdjustmentType.MANUAL_ADJUSTMENT -> "دستی ترمیم"
        }
    }

    fun returnTypeLabel(type: ReturnClaimType): String = when (language) {
        AppLanguage.ENGLISH -> type.label
        AppLanguage.URDU -> when (type) {
            ReturnClaimType.CASH_RETURN -> "نقد واپسی"
            ReturnClaimType.INSTALLMENT_RETURN -> "قسط واپسی"
            ReturnClaimType.EXCHANGE -> "تبدیلی"
            ReturnClaimType.WARRANTY_CLAIM -> "وارنٹی کلیم"
            ReturnClaimType.REPAIR -> "مرمت سروس"
        }
    }

    fun returnConditionLabel(cond: ReturnCondition): String = when (language) {
        AppLanguage.ENGLISH -> cond.label
        AppLanguage.URDU -> when (cond) {
            ReturnCondition.RESELLABLE -> "دوبارہ قابل فروخت"
            ReturnCondition.DAMAGED -> "خراب / ناقص"
        }
    }

    fun claimStatusLabel(status: ClaimStatus): String = when (language) {
        AppLanguage.ENGLISH -> status.label
        AppLanguage.URDU -> when (status) {
            ClaimStatus.OPEN -> "کھلا"
            ClaimStatus.IN_REPAIR -> "مرمت جاری"
            ClaimStatus.RESOLVED -> "حل شدہ"
            ClaimStatus.REFUNDED -> "رقم واپس"
        }
    }

    fun periodLabel(period: DashboardPeriod): String = when (language) {
        AppLanguage.ENGLISH -> period.label
        AppLanguage.URDU -> when (period) {
            DashboardPeriod.DAILY -> "روزانہ"
            DashboardPeriod.WEEKLY -> "ہفتہ وار"
            DashboardPeriod.MONTHLY -> "ماہانہ"
            DashboardPeriod.YEARLY -> "سالانہ"
        }
    }

    fun themeModeLabel(mode: ThemeMode): String = when (language) {
        AppLanguage.ENGLISH -> mode.name.lowercase().replaceFirstChar { it.uppercase() }
        AppLanguage.URDU -> when (mode) {
            ThemeMode.SYSTEM -> "سسٹم"
            ThemeMode.LIGHT -> "روشنی (لائٹ)"
            ThemeMode.DARK -> "تاریک (ڈارک)"
        }
    }

    fun reportTitle(type: ReportType): String = when (language) {
        AppLanguage.ENGLISH -> type.title
        AppLanguage.URDU -> when (type) {
            ReportType.DAILY_SALES -> "روزانہ فروخت رپورٹ"
            ReportType.MONTHLY_SALES -> "ماہانہ فروخت رپورٹ"
            ReportType.YEARLY_SALES -> "سالانہ فروخت رپورٹ"
            ReportType.PRODUCT_STOCK -> "اسٹاک رپورٹ"
            ReportType.PURCHASE_REPORT -> "خریداری رپورٹ"
            ReportType.PROFIT_LOSS -> "نفع و نقصان رپورٹ"
            ReportType.CUSTOMER_LEDGER -> "کسٹمر کھاتہ"
            ReportType.SUPPLIER_LEDGER -> "سپلائر کھاتہ"
            ReportType.INSTALLMENT_REPORT -> "اقساط رپورٹ"
            ReportType.OVERDUE_INSTALLMENTS -> "تاخیر شدہ اقساط"
            ReportType.EXPENSE_REPORT -> "اخراجات رپورٹ"
            ReportType.CASHBOOK_REPORT -> "کیش بک رپورٹ"
            ReportType.PRODUCT_PROFIT -> "پراڈکٹ منافع رپورٹ"
        }
    }

    fun dateRangeLabel(range: DateRangeFilter): String = when (language) {
        AppLanguage.ENGLISH -> range.label
        AppLanguage.URDU -> when (range) {
            DateRangeFilter.TODAY -> "آج"
            DateRangeFilter.WEEK -> "7 دن"
            DateRangeFilter.MONTH -> "30 دن"
            DateRangeFilter.YEAR -> "365 دن"
            DateRangeFilter.ALL -> "مکمل"
        }
    }
}

object EnglishStrings : AppStrings {
    override val language = AppLanguage.ENGLISH
    override val cancel = "Cancel"
    override val save = "Save"
    override val close = "Close"
    override val done = "Done"
    override val update = "Update"
    override val submit = "Submit"
    override val apply = "Apply"
    override val add = "Add"
    override val clear = "Clear"
    override val sell = "Sell"
    override val all = "All"
    override val optional = "Optional"
    override val walkIn = "Walk-in"
    override val navigateBack = "Navigate back"
    override val loadStarterCatalog = "Add Sample Stock"
    override val printPdf = "Print PDF"
    override val whatsAppPdf = "WhatsApp PDF"
    override val thermalPrint = "Thermal Print"
    override val confirmAndReceipt = "Confirm & Receipt"
    override val setDate = "Set Date"

    override val navDashboard = "Dashboard"
    override val navPos = "POS"
    override val navProducts = "Products"
    override val navInstallments = "Installments"
    override val navMore = "More"
    override val titlePos = "POS / New Sale"
    override val titleProducts = "Electronics Catalog"
    override val titleInstallments = "Installments & Collection"
    override val titleMore = "Business Modules"
    override val titleInventory = "Inventory & Stock"
    override val titlePurchases = "Stock Purchases"
    override val titleCustomers = "Customers & Ledgers"
    override val titleSuppliers = "Suppliers & Payables"
    override val titleExpenses = "Expense Management"
    override val titleCashbook = "Cashbook & Ledger"
    override val titleReports = "Reports & Accounts"
    override val titleReturns = "Returns & Warranty"
    override val titleSettings = "Settings & Owner"
    override val titleAiAssistant = "Hisab & Recovery Desk"

    override val synced = "Synced"
    override val switchOrSignOut = "Lock Shop PIN"
    override val onlineSyncStatus = "Online sync status"
    override val offlineMode = "Offline mode"

    override val googleAuthTitle = "ElectroPOS Cloud Sync"
    override val googleAuthSubtitle = "Sign in with Google to enable Live Cloud Firestore Sync, automatic backup, and multi-device restore for your shop."
    override val googleAuthOfflineFirstTitle = "Offline-First + Live Cloud Firestore"
    override val googleAuthVaultSubtitle = "Private Shop Owner Vault — your data is isolated to your Google account."
    override val checkingGoogleSession = "Checking Google Session..."
    override val signingIn = "Signing in..."
    override val signInWithGoogle = "Sign in with Google"

    override val offlineSqliteSyncReady = "Offline SQLite + Sync Ready"
    override val offlineSqliteActive = "Offline SQLite Mode Active"
    override val shopOwner = "Shop Owner"
    override val singleOwnerTerminal = "Single-Owner Shop POS Terminal"
    override val enterOwnerPin = "Enter Shop Owner PIN"
    override val ownerProfileInitializing = "Shop Owner profile initializing..."
    override val incorrectOwnerPin = "Incorrect Shop Owner PIN."
    override val unlockShopPos = "Unlock Shop POS"
    override val defaultPinHint = "Default Shop Owner PIN: 1234"
    override val fillPin = "Fill PIN"

    override val availableCashBalance = "Available Cash Balance"
    override val restricted = "Restricted"
    override val newSale = "New Sale"
    override val todaysSales = "Today's Sales"
    override val cashSales = "Cash Sales"
    override val installments = "Installments"
    override val noProductsYetTitle = "No Electronics Products Yet"
    override val noProductsYetDesc = "Add your inventory manually in Products or load a starter catalog of mobiles, bikes, TVs, ACs, and solar inverters."
    override val totalProducts = "Total Products"
    override val stockQuantity = "Stock Quantity"
    override val unitsOnHand = "Units on hand"
    override val lowStockSuffix = "low stock"
    override val customerReceivables = "Customer Receivables"
    override val receivablesSubtitle = "Installment & credit due"
    override val supplierPayables = "Supplier Payables"
    override val payablesSubtitle = "Outstanding vendor bills"
    override val pendingInstallments = "Pending Installments"
    override val overdueInstallments = "Overdue Installments"
    override val quickBusinessActions = "Quick Business Actions"
    override val collectEmi = "Collect EMI"
    override val addExpense = "Add Expense"
    override val pnlReport = "P&L Report"
    override val profitWord = "Profit"
    override val lossWord = "Loss"
    override val purchasesWord = "Purchases"
    override val expensesWord = "Expenses"
    override val netDeficitIfAny = "Net deficit if any"
    override val salesVsExpenses = "Sales vs Expenses"
    override val salesWord = "Sales"
    override val todaysRevenueMix = "Today's Revenue Mix"
    override val cashWord = "Cash"
    override val installmentWord = "Installment"

    override val searchPosPlaceholder = "Search name, brand, model, IMEI..."
    override val barcodeImeiPlaceholder = "Barcode / IMEI / Serial"
    override val scan = "Scan"
    override val noPosProductsDesc = "Load the starter electronics catalog or add products to start Cash & Installment sales."
    override val tapProductInstruction = "Tap any product to choose Cash Sale or Installment Sale"
    override val clearCart = "Clear"
    override val outOfStock = "Out"
    override val checkout = "Checkout"
    override val chooseHowToSell = "Choose how to sell this product:"
    override val cashSaleOption = "A. Cash Sale (Instant Receipt)"
    override val installmentSaleOption = "B. Installment Sale (KYC & Docs)"
    override val addToMultiItemCart = "Add to Multi-Item Cart"
    override val selectSaleType = "Select Sale Type"
    override val cashSaleUpper = "A. CASH SALE"
    override val installmentSaleUpper = "B. INSTALLMENT SALE (Docs)"
    override val multiItemInstNote = "Note: Installment financing contract applies to the primary selected item."
    override val completeCashSale = "Complete Cash Sale"
    override val selectExistingCustomerOpt = "Select Existing Customer (Optional)"
    override val newCustomerFillBelow = "New Customer (Fill below)"
    override val newCustomer = "New Customer"
    override val customerDataCompulsory = "Customer Data (Compulsory)"
    override val customerNameReq = "Customer Name*"
    override val customerMobileReq = "Customer Mobile*"
    override val customerNameMobileCompulsoryErr = "Customer Name and Mobile are compulsory."
    override val mobileImeiRequiredTitle = "Mobile IMEI Number (Required)"
    override val bikeDocsTitle = "Motorcycle / Bike Particulars & Documents"
    override val engineNumber = "Engine #"
    override val chassisNumber = "Chassis Number"
    override val regPlateOpt = "Reg / Plate # (Optional)"
    override val bikeDocsVerifiedLabel = "Bike Documents Handed Over / Verified:"
    override val attachBikeDocOpt = "Attach Bike Doc Photo (Optional)"
    override val bikeDocAttached = "Bike Doc Photo ✓"
    override val extraCustomerPaymentOpt = "Extra Customer & Custom Payment (Optional)"
    override val fatherNameOpt = "Father Name (Optional)"
    override val cnicOpt = "CNIC Number (Optional)"
    override val addressOpt = "Address (Optional)"
    override val enterCustomerNameMobileBtn = "Enter Customer Name & Mobile*"
    override val enterMobileImeiBtn = "Enter Mobile IMEI*"
    override val editUnitPrice = "Edit Unit Price"
    override val unitSalePrice = "Unit Sale Price"

    override val addProduct = "Add Product"
    override val searchProductsPlaceholder = "Search product, brand, model, barcode, IMEI"
    override val noProductsFound = "No Products Found"
    override val noProductsFoundDesc = "Tap Add Product to register electronics with IMEI, pricing tiers, variations, and warranty."
    override val addElectronicsProduct = "Add Electronics Product"
    override val editProduct = "Edit Product"
    override val pickProductImage = "Pick Product Image (Zero-Permission)"
    override val changeProductImage = "Change Product Image"
    override val productNameReq = "Product Name*"
    override val category = "Category"
    override val brandReq = "Brand*"
    override val modelNo = "Model #"
    override val barcodeQr = "Barcode/QR"
    override val mobileImeiNumber = "Mobile IMEI Number"
    override val engineChassisNo = "Engine # / Chassis #"
    override val serialModelId = "Serial / Model ID"
    override val variationsLabel = "Variations (Color, RAM, Storage, Size)"
    override val wholesale = "Wholesale"
    override val stockQty = "Stock Qty"
    override val minAlert = "Min Alert"
    override val warrantyMonthsLabel = "Warranty(m)"
    override val supplierName = "Supplier Name"
    override val description = "Description"
    override val saveProduct = "Save Product"
    override val stockAndMargins = "Stock & Margins"
    override val history = "History"
    override val inventoryCostValuation = "Inventory Cost Valuation"
    override val totalUnits = "Total Units"
    override val adjust = "Adjust"
    override val quantityChangeHint = "Quantity Change (e.g. +5 or -2)"
    override val reasonReference = "Reason / Reference"

    override val newInstallmentSale = "New Installment Sale"
    override val searchInstallmentPlaceholder = "Search customer name, phone, CNIC, contract #"
    override val overdueOnly = "Overdue"
    override val noContractsTitle = "No Installment Contracts"
    override val noContractsDesc = "Switch to New Installment Sale tab or POS Checkout -> Installment Sale to finance an electronics product."
    override val receivePayment = "Receive Payment"
    override val pdfAgreement = "PDF Agreement"
    override val hide = "Hide"
    override val schedule = "Schedule"
    override val overdueUpper = "OVERDUE"
    override val paymentHistory = "Payment History"
    override val latePaymentCharges = "Late Payment Charges"
    override val notesReceiptMemo = "Notes / Receipt Memo"
    override val noInStockProducts = "No In-Stock Products"
    override val addInventoryFirst = "Add inventory products before creating an installment contract."
    override val step1ProductDetails = "1. Product Details"
    override val selectProductReq = "Select Product*"
    override val mobileImeiVerifyTitle = "Mobile IMEI Verification (Required for Mobile)"
    override val mobileImei1Req = "Mobile IMEI 1*"
    override val mobileImei2Opt = "Mobile IMEI 2 (Optional)"
    override val mobileBoxPhotoOpt = "Mobile Box / Warranty Photo (Optional)"
    override val mobileBoxPhotoAttached = "Box / Warranty Photo ✓"
    override val bikeDocsCheckAttach = "Bike Documents (Check / Attach):"
    override val attachBikeFilePhotoOpt = "Attach Bike Document / File Photo (Optional)"
    override val unitSerialOpt = "Unit Serial / Model # (Optional)"
    override val step2CustomerCompulsory = "2. Customer's Own Data (Compulsory)"
    override val customerCompulsoryHelper = "All 5 core personal fields marked * are required. Everything else below is optional & customizable."
    override val quickFillCustomerOpt = "Quick Fill Existing Customer (Optional)"
    override val fatherNameReq = "Father Name*"
    override val cnicReq = "CNIC Number*"
    override val mobileReq = "Mobile Number*"
    override val completeAddressReq = "Complete Address*"
    override val whatsappOpt = "WhatsApp # (Optional)"
    override val cityOpt = "City (Optional)"
    override val step3KycPhotosOpt = "3. KYC Photos & Documents (Optional)"
    override val photoOpt = "Photo (Opt)"
    override val photoChecked = "Photo ✓"
    override val cnicFront = "CNIC Front"
    override val cnicFrontChecked = "Front ✓"
    override val cnicBack = "CNIC Back"
    override val cnicBackChecked = "Back ✓"
    override val step4GuarantorOpt = "4. Guarantor Details (Optional)"
    override val guarantorNameOpt = "Guarantor Name (Optional)"
    override val guarantorCnicOpt = "Guarantor CNIC (Optional)"
    override val guarantorPhoneOpt = "Guarantor Phone (Optional)"
    override val guarantorAddressOpt = "Guarantor Address (Opt)"
    override val step5CustomPlan = "5. Custom Installment Plan (Optional & Customizable)"
    override val customTotalPrice = "Custom Total Price"
    override val discountOpt = "Discount (Optional)"
    override val downPaymentOpt = "Down Payment (Opt)"
    override val advancePayOpt = "Advance Pay (Opt)"
    override val noDownPay = "No Down Pay"
    override val numInstallmentsCustom = "# Installments (Custom)"
    override val customEmiOpt = "Custom EMI (Optional)"
    override val autoHint = "Auto"
    override val customDays = "Custom Days"
    override val intervalDaysReq = "Interval Days*"
    override val lateChargePerDayOpt = "Late Charge/Day (Opt)"
    override val startDateCustom = "Start Date (Custom)"
    override val firstDueDateCustom = "1st Due Date (Custom)"
    override val customPlanPreview = "Custom Installment Plan Preview"
    override val fillCompulsoryCustomerBtn = "Fill Compulsory Customer Data*"
    override val confirmAndGenerateAgreement = "Confirm Sale & Generate PDF Agreement"

    override val moduleInventorySub = "Stock & Low Alerts"
    override val modulePurchasesSub = "Supplier Invoices"
    override val moduleCustomersSub = "Ledgers & KYC"
    override val moduleSuppliersSub = "Payables & Vendors"
    override val moduleExpensesSub = "Rent, Bills, Salaries"
    override val moduleCashbookSub = "Double-Entry Ledger"
    override val moduleReportsSub = "13 PDF & Excel Reports"
    override val moduleReturnsSub = "Claims & Repairs"
    override val moduleSettingsSub = "Language, Sync, Printer, PIN"
    override val moduleAiAssistantSub = "Daily hisab, WhatsApp due reminders & bill check"

    override val addCustomer = "Add Customer"
    override val searchCustomerPlaceholder = "Search customer name, CNIC, or mobile"
    override val noCustomersTitle = "No Customers Registered"
    override val noCustomersDesc = "Customers added manually or during POS Cash/Installment sales appear here with full ledgers."
    override val fullNameReq = "Full Name*"
    override val extraDetailsGuarantorOpt = "Extra Details & Guarantor (Optional)"
    override val newClaimReturn = "New Claim / Return"
    override val noReturnsTitle = "No Returns or Warranty Claims"
    override val noReturnsDesc = "Process cash/installment returns, product exchanges, warranty repairs, and refunds with automatic stock & cashbook adjustments."
    override val markResolved = "Mark Resolved"
    override val returnWarrantyRepair = "Return / Warranty / Repair"
    override val addProductsFirst = "Add products first."
    override val productLabel = "Product"
    override val invoiceNo = "Invoice #"
    override val qtyLabel = "Qty"
    override val repairReturnNotes = "Repair / Return Notes"

    override val newPurchase = "New Purchase"
    override val noPurchasesTitle = "No Stock Purchases Yet"
    override val noPurchasesDesc = "Record supplier invoices to automatically increase inventory stock and post supplier payables."
    override val recordStockPurchase = "Record Stock Purchase"
    override val addSupplierProductFirst = "Please add at least one Supplier and one Product first."
    override val selectSupplier = "Select Supplier"
    override val supplierLabel = "Supplier"
    override val supplierInvoiceNo = "Supplier Invoice #"
    override val selectProduct = "Select Product"
    override val unitCost = "Unit Cost"
    override val savePurchase = "Save Purchase"
    override val addSupplier = "Add Supplier"
    override val noSuppliersTitle = "No Suppliers Added"
    override val noSuppliersDesc = "Add electronics wholesalers and distributors to track purchases, ledger balances, and vendor payments."
    override val payVendor = "Pay Vendor"
    override val recentSupplierPayments = "Recent Supplier Payments"
    override val addElectronicsSupplier = "Add Electronics Supplier"
    override val companySupplierNameReq = "Company / Supplier Name*"
    override val contactPerson = "Contact Person"
    override val phoneNumberReq = "Phone Number*"
    override val emailLabel = "Email"
    override val addressLabel = "Address"
    override val recordPayment = "Record Payment"
    override val invoiceChequeRef = "Invoice / Cheque Ref"

    override val totalRecordedExpenses = "Total Recorded Expenses"
    override val noExpensesTitle = "No Business Expenses Yet"
    override val noExpensesDesc = "Record shop rent, electricity, salaries, transport, or repairs. Automatically reflected in P&L and Cashbook."
    override val recordBusinessExpense = "Record Business Expense"
    override val saveExpense = "Save Expense"
    override val cashBankEntry = "Cash / Bank Entry"
    override val cashbookSummary = "Double-Entry Cashbook Summary"
    override val cashbookEmptyTitle = "Cashbook Ledger Empty"
    override val cashbookEmptyDesc = "Cash sales, installment down payments, recoveries, expenses, and supplier payments post automatically."
    override val manualCashbookEntry = "Manual Cashbook / Bank Entry"
    override val narrationReference = "Narration / Reference"
    override val postEntry = "Post Entry"
    override val pdf = "PDF"
    override val excelCsv = "Excel CSV"
    override val printReportDesc = "Print report"

    override val tabStoreTheme = "Store & Language"
    override val tabCloudSync = "Cloud Sync"
    override val tabPrinter = "Printer"
    override val tabOwnerPin = "Owner PIN"
    override val tabAuditBackup = "Audit & Backup"
    override val appLanguageTitle = "App Language / زبان"
    override val appLanguageSubtitle = "Switch instantly between English and Urdu (اردو)"
    override val appearanceMode = "Appearance Mode"
    override val businessProfileTemplate = "Business Profile & Agreement Template"
    override val businessName = "Business Name"
    override val tagline = "Tagline"
    override val phoneNumber = "Phone Number"
    override val shopAddress = "Shop Address"
    override val currencySymbolLabel = "Currency Symbol (e.g. Rs., $)"
    override val installmentLegalTerms = "Installment Agreement Legal Terms"
    override val saveProfileTerms = "Save Profile & Terms"
    override val loadStarter6Cats = "Load Starter Electronics Catalog (6 Categories)"
    override val liveCloudFirestoreSync = "Live Cloud Firestore Sync"
    override val googleSessionActive = "Google session active"
    override val networkOnline = "Network: Online"
    override val networkOffline = "Network: Offline"
    override val syncNow = "Sync Now"
    override val restoreCloud = "Restore Cloud"
    override val signOutGoogleAccount = "Sign Out Google Account"
    override val autoSyncLiveOnline = "Auto-Sync Live When Online"
    override val advancedRestEndpoint = "Advanced: Optional Custom REST Endpoint"
    override val customRestUrlOpt = "Custom REST Base URL (Optional)"
    override val leaveBlankForFirestore = "Leave blank to use Live Cloud Firestore"
    override val jwtTokenOpt = "JWT Bearer Token (Optional)"
    override val saveAdvancedSync = "Save Advanced Sync Settings"
    override val syncHistory = "Sync History"
    override val scanPairedPrinters = "Scan Paired Bluetooth Printers"
    override val singleOwnerShopMode = "Single-Owner Shop Mode"
    override val changeOwnerPin = "Change Shop Owner PIN"
    override val newPinRange = "New PIN (4-8 digits)"
    override val confirmNewPin = "Confirm New PIN"
    override val updateOwnerPin = "Update Shop Owner PIN"
    override val backupDatabase = "Backup Database"
    override val restoreBackup = "Restore Backup"
    override val securityAuditLogs = "Security & Activity Audit Logs"

    override val cashSaleReceipt = "Cash Sale Receipt"
    override val standardView = "Standard View"
    override val subtotal = "Subtotal"
    override val discount = "Discount"
    override val grandTotal = "Grand Total"
    override val remainingBalance = "Remaining Balance"
    override val installmentAgreement = "Installment Agreement"
    override val downPlusAdvance = "Down + Advance"
    override val remainingFinanced = "Remaining Financed"
    override val plan = "Plan"
    override val amountPaid = "Amount Paid"
    override val lateFeePaid = "Late Fee Paid"
    override val method = "Method"

    override val aiAssistantBtn = "Hisab & Recovery"
    override val aiAssistantEmptyTitle = "Daily Hisab & Recovery Desk"
    override val aiAssistantEmptyDesc = "Review today's sales & cash profit, prepare polite WhatsApp due reminders, check items to reorder, or scan a bill photo."
    override val aiQuickInsights = "Sales & Profit Summary"
    override val aiQuickRecovery = "WhatsApp Due Reminder"
    override val aiQuickStock = "Stock Reorder Check"
    override val aiAskHint = "Ask about daily hisab, stock, or recovery..."
    override val aiAttachPhoto = "Attach Bill / Product Photo"
    override val aiPhotoAttached = "Photo Attached ✓"
    override val aiSend = "Send"
    override val aiClearChat = "Clear"
    override val aiThinking = "Preparing business report..."
    override val aiShareReply = "Share"

    override val modelDocsRequiredLabel = "Required Model Documents"
    override val modelDocsCompulsoryHint = "Complete required ID fields and verify compulsory documents for this model."
    override val checkModelDocsBtn = "Complete Model Docs & Serial*"
    override val compulsoryTag = "Required"

    override val portalLoginTitle = "ElectroPOS Shop Login"
    override val portalLoginSubtitle = "Enter your shop email and password to open your counter"
    override val portalEmailLabel = "Email Address"
    override val portalPasswordLabel = "Password"
    override val portalSignInBtn = "Sign In"
    override val portalAdminSetupTitle = "Create Super Admin Account"
    override val portalAdminSetupDesc = "Set your master Gmail and password to control all shops, create shop accounts, and manage everything."
    override val portalConfirmPasswordLabel = "Confirm Password"
    override val portalCreateAdminBtn = "Create Admin & Open Panel"
    override val adminPanelTitle = "Super Admin Panel"
    override val adminCreateShopBtn = "+ Create Shop"
    override val adminTotalShops = "Total Shops"
    override val adminActiveShops = "Active"
    override val adminSuspendedShops = "Suspended"
    override val adminSearchShopsHint = "Search shop, owner, phone, or Gmail..."
    override val adminOpenShopBtn = "Open & Control Shop"
    override val adminEditShopBtn = "Edit / Password"
    override val adminSuspendShop = "Suspend"
    override val adminActivateShop = "Activate"
    override val adminDeleteShop = "Delete"
    override val adminDeleteShopConfirm = "Permanently delete this shop account and all its local inventory, sales, and installment records?"
    override val adminModeBannerPrefix = "ADMIN CONTROL"
    override val adminBackToPanelBtn = "Back to Admin"
    override val adminCloudSyncTitle = "Admin Cloud Backup & Sync"
    override val adminConnectCloudBtn = "Link Google Cloud Backup"
    override val adminSyncAllShopsBtn = "Sync All Shops"
    override val adminRestoreShopsBtn = "Restore All Shops"
    override val adminSecuritySettings = "Admin Account Security"
    override val adminShopNameLabel = "Shop Name *"
    override val adminOwnerNameLabel = "Owner Name *"
    override val adminOwnerPhoneLabel = "Owner Phone"
    override val adminAssignGmailLabel = "Shop Login Gmail *"
    override val adminAssignPasswordLabel = "Shop Password * (min 4 chars)"
    override val adminAssignNewPasswordOpt = "New Password (leave blank to keep current)"
    override val adminNotesLabel = "Admin Notes (Optional)"
    override val adminNoShopsTitle = "No Shop Accounts Yet"
    override val adminNoShopsDesc = "Tap '+ Create Shop' to assign an Email and Password. Any shopkeeper can open that shop on any mobile phone with those credentials."
    override val signOutShopAccount = "Sign Out Shop Account"
    override val lockStaffPin = "Lock Screen (PIN)"

    override val adminPackageLabel = "Shop Subscription Package"
    override val adminRenewPackageLabel = "Reset / Renew Package From Today"
    override val adminRenewNowBtn = "Renew"
    override val pkgStatusLifetime = "Lifetime"
    override val pkgStatusExpired = "Expired"
    override val pkgExpiringSoonBannerTitle = "Package Expiring Soon"
    override val pkgExpiredTitle = "Package Expired"
    override val pkgExpiredDesc = "Your shop subscription package has expired. Please contact Admin to renew your package and continue using your shop."
    override val pkgExpiresOnLabel = "Expires on"
    override val pkgDaysLeftSuffix = "day(s) left"
    override val pkgContactAdminToRenew = "Please contact your Admin to renew before expiry so your shop access is not interrupted."
    override val pkgGotItBtn = "Understood"

    override val developerAdminDialogTitle = "Developer Super Admin"
    override val developerAdminDialogDesc = "Admin control is strictly reserved for the app developer (za722461@gmail.com). Verify your developer Google account to create or manage shops for all devices."
    override val developerVerifyGoogleBtn = "Verify Developer Google Account"
    override val developerSetBackupPassHint = "Set your developer Admin password (min 6 chars) for quick unlock:"
    override val adminCloudWarningUnlinked = "Verify developer Google (za722461@gmail.com) above so shops created here open on any mobile phone."
    override val shopSuspendedTitle = "Shop Account Suspended"
    override val shopSuspendedDesc = "This shop account is currently suspended by the app Admin. Contact your Admin to reactivate your shop access."
    override val shopConnectCloudBtn = "Connect Google Cloud Backup"
    override val shopCloudBackupPrompt = "Optional: Connect your own Google account to back up and restore your shop data."
}

object UrduStrings : AppStrings {
    override val language = AppLanguage.URDU
    override val cancel = "منسوخ کریں"
    override val save = "محفوظ کریں"
    override val close = "بند کریں"
    override val done = "مکمل"
    override val update = "تبدیل کریں"
    override val submit = "جمع کروائیں"
    override val apply = "لاگو کریں"
    override val add = "شامل کریں"
    override val clear = "صاف کریں"
    override val sell = "فروخت کریں"
    override val all = "سب"
    override val optional = "اختیاری"
    override val walkIn = "عام کسٹمر"
    override val navigateBack = "واپس جائیں"
    override val loadStarterCatalog = "نمونہ اسٹاک لوڈ کریں"
    override val printPdf = "PDF پرنٹ"
    override val whatsAppPdf = "واٹس ایپ PDF"
    override val thermalPrint = "تھرمل پرنٹ"
    override val confirmAndReceipt = "تصدیق اور رسید"
    override val setDate = "تاریخ مقرر کریں"

    override val navDashboard = "ڈیش بورڈ"
    override val navPos = "فروخت POS"
    override val navProducts = "مصنوعات"
    override val navInstallments = "اقساط"
    override val navMore = "مزید"
    override val titlePos = "پی او ایس / نئی فروخت"
    override val titleProducts = "الیکٹرانکس کیٹلاگ"
    override val titleInstallments = "اقساط اور وصولی"
    override val titleMore = "کاروباری ماڈیولز"
    override val titleInventory = "اسٹاک اور انوینٹری"
    override val titlePurchases = "اسٹاک خریداری"
    override val titleCustomers = "کسٹمرز اور کھاتہ"
    override val titleSuppliers = "سپلائرز اور واجبات"
    override val titleExpenses = "دکان کے اخراجات"
    override val titleCashbook = "کیش بک اور کھاتہ"
    override val titleReports = "رپورٹس اور کھاتہ"
    override val titleReturns = "واپسی اور وارنٹی"
    override val titleSettings = "سیٹنگز اور زبان"
    override val titleAiAssistant = "حساب اور وصولی ڈیسک"

    override val synced = "سنک شدہ"
    override val switchOrSignOut = "PIN لاک کریں"
    override val onlineSyncStatus = "آن لائن سنک کی صورتحال"
    override val offlineMode = "آف لائن موڈ"

    override val googleAuthTitle = "ElectroPOS کلاؤڈ سنک"
    override val googleAuthSubtitle = "لائیو کلاؤڈ فائرسٹور سنک، خودکار بیک اپ، اور دوسرے فون پر ڈیٹا بحال کرنے کے لیے گوگل اکاؤنٹ سے سائن ان کریں۔"
    override val googleAuthOfflineFirstTitle = "آف لائن + لائیو کلاؤڈ فائرسٹور"
    override val googleAuthVaultSubtitle = "دکان مالک کا محفوظ والٹ — آپ کا ڈیٹا صرف آپ کے گوگل اکاؤنٹ میں محفوظ رہتا ہے۔"
    override val checkingGoogleSession = "گوگل سیشن چیک ہو رہا ہے..."
    override val signingIn = "سائن ان ہو رہا ہے..."
    override val signInWithGoogle = "گوگل سے سائن ان کریں"

    override val offlineSqliteSyncReady = "آف لائن ڈیٹا + کلاؤڈ سنک تیار"
    override val offlineSqliteActive = "آف لائن موڈ فعال ہے"
    override val shopOwner = "دکان مالک"
    override val singleOwnerTerminal = "سنگل اونر دکان POS سسٹم"
    override val enterOwnerPin = "دکان مالک کا PIN درج کریں"
    override val ownerProfileInitializing = "مالک پروفائل لوڈ ہو رہی ہے..."
    override val incorrectOwnerPin = "غلط PIN کوڈ ہے۔"
    override val unlockShopPos = "دکان POS کھولیں"
    override val defaultPinHint = "ڈیفالٹ مالک PIN: 1234"
    override val fillPin = "PIN بھریں"

    override val availableCashBalance = "دستیاب کیش بیلنس"
    override val restricted = "محدود"
    override val newSale = "نئی فروخت"
    override val todaysSales = "آج کی کل فروخت"
    override val cashSales = "نقد فروخت"
    override val installments = "اقساط"
    override val noProductsYetTitle = "ابھی کوئی پراڈکٹ شامل نہیں"
    override val noProductsYetDesc = "مصنوعات میں خود آئٹمز شامل کریں یا موبائل، بائیک، ٹی وی، AC اور سولر کا ابتدائی کیٹلاگ لوڈ کریں۔"
    override val totalProducts = "کل مصنوعات"
    override val stockQuantity = "اسٹاک تعداد"
    override val unitsOnHand = "موجود یونٹس"
    override val lowStockSuffix = "کم اسٹاک"
    override val customerReceivables = "کسٹمر واجبات"
    override val receivablesSubtitle = "اقساط اور ادھار باقی"
    override val supplierPayables = "سپلائر ادائیگیاں"
    override val payablesSubtitle = "دکانداروں کے بل باقی"
    override val pendingInstallments = "باقی اقساط"
    override val overdueInstallments = "تاخیر شدہ اقساط"
    override val quickBusinessActions = "فوری کاروباری آپشنز"
    override val collectEmi = "قسط وصول کریں"
    override val addExpense = "خرچ درج کریں"
    override val pnlReport = "نفع نقصان"
    override val profitWord = "منافع"
    override val lossWord = "نقصان"
    override val purchasesWord = "خریداری"
    override val expensesWord = "اخراجات"
    override val netDeficitIfAny = "اگر خسارہ ہو"
    override val salesVsExpenses = "فروخت بمقابلہ اخراجات"
    override val salesWord = "فروخت"
    override val todaysRevenueMix = "آج کی آمدنی کا تناسب"
    override val cashWord = "نقد"
    override val installmentWord = "اقساط"

    override val searchPosPlaceholder = "نام، برانڈ، ماڈل یا IMEI تلاش کریں..."
    override val barcodeImeiPlaceholder = "بارکوڈ / IMEI / سیریل نمبر"
    override val scan = "اسکین"
    override val noPosProductsDesc = "نقد اور اقساط پر فروخت شروع کرنے کے لیے ابتدائی کیٹلاگ لوڈ کریں یا نئی مصنوعات شامل کریں۔"
    override val tapProductInstruction = "نقد یا اقساط پر فروخت کے لیے کسی بھی پراڈکٹ پر ٹیپ کریں"
    override val clearCart = "خالی کریں"
    override val outOfStock = "ختم"
    override val checkout = "بل بنائیں"
    override val chooseHowToSell = "فروخت کا طریقہ منتخب کریں:"
    override val cashSaleOption = "A۔ نقد فروخت (فوری رسید)"
    override val installmentSaleOption = "B۔ اقساط پر فروخت (شناخت و دستاویزات)"
    override val addToMultiItemCart = "کارٹ میں شامل کریں"
    override val selectSaleType = "فروخت کی قسم منتخب کریں"
    override val cashSaleUpper = "A۔ نقد فروخت"
    override val installmentSaleUpper = "B۔ اقساط پر فروخت (دستاویزات)"
    override val multiItemInstNote = "نوٹ: اقساط کا معاہدہ پہلے منتخب کردہ آئٹم پر لاگو ہوگا۔"
    override val completeCashSale = "نقد فروخت مکمل کریں"
    override val selectExistingCustomerOpt = "موجودہ کسٹمر منتخب کریں (اختیاری)"
    override val newCustomerFillBelow = "نیا کسٹمر (نیچے بھریں)"
    override val newCustomer = "نیا کسٹمر"
    override val customerDataCompulsory = "کسٹمر کا لازمی ڈیٹا"
    override val customerNameReq = "کسٹمر کا نام*"
    override val customerMobileReq = "کسٹمر موبائل نمبر*"
    override val customerNameMobileCompulsoryErr = "کسٹمر کا نام اور موبائل نمبر لازمی ہے۔"
    override val mobileImeiRequiredTitle = "موبائل IMEI نمبر (لازمی)"
    override val bikeDocsTitle = "موٹر سائیکل / بائیک کی تفصیل و دستاویزات"
    override val engineNumber = "انجن نمبر"
    override val chassisNumber = "چیسز نمبر"
    override val regPlateOpt = "رجسٹریشن / نمبر پلیٹ (اختیاری)"
    override val bikeDocsVerifiedLabel = "بائیک کی دستاویزات چیک / منتخب کریں:"
    override val attachBikeDocOpt = "بائیک دستاویز کی تصویر لگائیں (اختیاری)"
    override val bikeDocAttached = "بائیک دستاویز تصویر ✓"
    override val extraCustomerPaymentOpt = "اضافی کسٹمر معلومات و کسٹم ادائیگی (اختیاری)"
    override val fatherNameOpt = "ولدیت (اختیاری)"
    override val cnicOpt = "شناختی کارڈ نمبر (اختیاری)"
    override val addressOpt = "پتہ (اختیاری)"
    override val enterCustomerNameMobileBtn = "کسٹمر کا نام اور موبائل درج کریں*"
    override val enterMobileImeiBtn = "موبائل IMEI درج کریں*"
    override val editUnitPrice = "فی یونٹ قیمت تبدیل کریں"
    override val unitSalePrice = "فروخت قیمت"

    override val addProduct = "پراڈکٹ شامل کریں"
    override val searchProductsPlaceholder = "پراڈکٹ، برانڈ، ماڈل، بارکوڈ یا IMEI تلاش کریں"
    override val noProductsFound = "کوئی پراڈکٹ نہیں ملا"
    override val noProductsFoundDesc = "IMEI، قیمتوں اور وارنٹی کے ساتھ مصنوعات شامل کرنے کے لیے نیا پراڈکٹ بٹن دبائیں۔"
    override val addElectronicsProduct = "الیکٹرانکس پراڈکٹ شامل کریں"
    override val editProduct = "پراڈکٹ تبدیل کریں"
    override val pickProductImage = "پراڈکٹ کی تصویر منتخب کریں"
    override val changeProductImage = "تصویر تبدیل کریں"
    override val productNameReq = "پراڈکٹ کا نام*"
    override val category = "کیٹیگری"
    override val brandReq = "برانڈ*"
    override val modelNo = "ماڈل نمبر"
    override val barcodeQr = "بارکوڈ / QR"
    override val mobileImeiNumber = "موبائل IMEI نمبر"
    override val engineChassisNo = "انجن / چیسز نمبر"
    override val serialModelId = "سیریل / ماڈل ID"
    override val variationsLabel = "تفصیل (رنگ، ریم، اسٹوریج، سائز)"
    override val wholesale = "ہول سیل قیمت"
    override val stockQty = "موجود اسٹاک"
    override val minAlert = "کم از کم الرٹ"
    override val warrantyMonthsLabel = "وارنٹی (ماہ)"
    override val supplierName = "سپلائر کا نام"
    override val description = "تفصیل"
    override val saveProduct = "پراڈکٹ محفوظ کریں"
    override val stockAndMargins = "اسٹاک اور منافع"
    override val history = "ہسٹری"
    override val inventoryCostValuation = "اسٹاک کی کل مالیت"
    override val totalUnits = "کل یونٹس"
    override val adjust = "ترمیم"
    override val quantityChangeHint = "تعداد میں تبدیلی (مثلاً +5 یا -2)"
    override val reasonReference = "وجہ / حوالہ"

    override val newInstallmentSale = "نئی اقساط فروخت"
    override val searchInstallmentPlaceholder = "کسٹمر کا نام، فون، شناختی کارڈ یا معاہدہ # تلاش کریں"
    override val overdueOnly = "تاخیر شدہ"
    override val noContractsTitle = "کوئی اقساط معاہدہ نہیں"
    override val noContractsDesc = "اقساط پر مصنوعات فروخت کرنے کے لیے 'نئی اقساط فروخت' ٹیب کھولیں۔"
    override val receivePayment = "قسط وصول کریں"
    override val pdfAgreement = "PDF معاہدہ"
    override val hide = "چھپائیں"
    override val schedule = "شیڈول"
    override val overdueUpper = "تاخیر شدہ"
    override val paymentHistory = "ادائیگی کی ہسٹری"
    override val latePaymentCharges = "تاخیر جرمانہ"
    override val notesReceiptMemo = "نوٹ / رسید تفصیل"
    override val noInStockProducts = "اسٹاک میں مصنوعات موجود نہیں"
    override val addInventoryFirst = "اقساط معاہدہ بنانے سے پہلے مصنوعات میں اسٹاک شامل کریں۔"
    override val step1ProductDetails = "1۔ پراڈکٹ کی تفصیلات"
    override val selectProductReq = "پراڈکٹ منتخب کریں*"
    override val mobileImeiVerifyTitle = "موبائل IMEI تصدیق (موبائل کے لیے لازمی)"
    override val mobileImei1Req = "موبائل IMEI 1*"
    override val mobileImei2Opt = "موبائل IMEI 2 (اختیاری)"
    override val mobileBoxPhotoOpt = "موبائل ڈبہ / وارنٹی تصویر (اختیاری)"
    override val mobileBoxPhotoAttached = "ڈبہ / وارنٹی تصویر ✓"
    override val bikeDocsCheckAttach = "بائیک کی دستاویزات (چیک / منسلک کریں):"
    override val attachBikeFilePhotoOpt = "بائیک فائل / دستاویز تصویر لگائیں (اختیاری)"
    override val unitSerialOpt = "سیریل / ماڈل نمبر (اختیاری)"
    override val step2CustomerCompulsory = "2۔ کسٹمر کا اپنا ڈیٹا (لازمی)"
    override val customerCompulsoryHelper = "* نشان والی 5 ذاتی معلومات لازمی ہیں۔ باقی تمام معلومات اختیاری اور کسٹم ہیں۔"
    override val quickFillCustomerOpt = "پرانا کسٹمر منتخب کریں (اختیاری)"
    override val fatherNameReq = "ولدیت*"
    override val cnicReq = "شناختی کارڈ نمبر*"
    override val mobileReq = "موبائل نمبر*"
    override val completeAddressReq = "مکمل پتہ*"
    override val whatsappOpt = "واٹس ایپ نمبر (اختیاری)"
    override val cityOpt = "شہر (اختیاری)"
    override val step3KycPhotosOpt = "3۔ تصاویر اور شناختی کارڈ (اختیاری)"
    override val photoOpt = "تصویر"
    override val photoChecked = "تصویر ✓"
    override val cnicFront = "کارڈ فرنٹ"
    override val cnicFrontChecked = "فرنٹ ✓"
    override val cnicBack = "کارڈ بیک"
    override val cnicBackChecked = "بیک ✓"
    override val step4GuarantorOpt = "4۔ گارنٹر / ضامن کی تفصیل (اختیاری)"
    override val guarantorNameOpt = "ضامن کا نام (اختیاری)"
    override val guarantorCnicOpt = "ضامن شناختی کارڈ (اختیاری)"
    override val guarantorPhoneOpt = "ضامن فون نمبر (اختیاری)"
    override val guarantorAddressOpt = "ضامن کا پتہ (اختیاری)"
    override val step5CustomPlan = "5۔ کسٹم اقساط پلان (اختیاری و قابلِ ترمیم)"
    override val customTotalPrice = "کل قیمت"
    override val discountOpt = "رعایت (اختیاری)"
    override val downPaymentOpt = "ایڈوانس / ڈاؤن پیمنٹ"
    override val advancePayOpt = "اضافی پیشگی رقم"
    override val noDownPay = "بغیر ڈاؤن پیمنٹ"
    override val numInstallmentsCustom = "اقساط کی تعداد"
    override val customEmiOpt = "ماہانہ/کسٹم قسط"
    override val autoHint = "خودکار"
    override val customDays = "کسٹم دن"
    override val intervalDaysReq = "وقفہ دن*"
    override val lateChargePerDayOpt = "یومیہ تاخیر چارج"
    override val startDateCustom = "شروع تاریخ (کسٹم)"
    override val firstDueDateCustom = "پہلی قسط تاریخ (کسٹم)"
    override val customPlanPreview = "اقساط پلان کا خلاصہ"
    override val fillCompulsoryCustomerBtn = "کسٹمر کا لازمی ڈیٹا پُر کریں*"
    override val confirmAndGenerateAgreement = "تصدیق کریں اور PDF معاہدہ بنائیں"

    override val moduleInventorySub = "اسٹاک اور کم الرٹس"
    override val modulePurchasesSub = "سپلائر خریداری بل"
    override val moduleCustomersSub = "کھاتہ اور شناخت"
    override val moduleSuppliersSub = "دکاندار اور واجبات"
    override val moduleExpensesSub = "کرایہ، بل، تنخواہیں"
    override val moduleCashbookSub = "ڈبل انٹری کیش بک"
    override val moduleReportsSub = "13 PDF اور Excel رپورٹس"
    override val moduleReturnsSub = "واپسی اور مرمت"
    override val moduleSettingsSub = "زبان، سنک، پرنٹر، PIN"
    override val moduleAiAssistantSub = "روزانہ حساب، واٹس ایپ یاددہانی اور بل چیک"

    override val addCustomer = "کسٹمر شامل کریں"
    override val searchCustomerPlaceholder = "کسٹمر کا نام، شناختی کارڈ یا موبائل تلاش کریں"
    override val noCustomersTitle = "کوئی کسٹمر درج نہیں"
    override val noCustomersDesc = "نقد یا اقساط فروخت کے دوران شامل ہونے والے کسٹمرز اور ان کا کھاتہ یہاں نظر آئے گا۔"
    override val fullNameReq = "مکمل نام*"
    override val extraDetailsGuarantorOpt = "اضافی تفصیلات اور ضامن (اختیاری)"
    override val newClaimReturn = "نئی واپسی / وارنٹی"
    override val noReturnsTitle = "کوئی واپسی یا وارنٹی کلیم نہیں"
    override val noReturnsDesc = "نقد/اقساط واپسی، تبدیلی، وارنٹی مرمت اور رقم واپسی اسٹاک اور کیش بک کے ساتھ درج کریں۔"
    override val markResolved = "حل شدہ کریں"
    override val returnWarrantyRepair = "واپسی / وارنٹی / مرمت"
    override val addProductsFirst = "پہلے مصنوعات شامل کریں۔"
    override val productLabel = "پراڈکٹ"
    override val invoiceNo = "بل / انوائس نمبر"
    override val qtyLabel = "تعداد"
    override val repairReturnNotes = "مرمت / واپسی تفصیل"

    override val newPurchase = "نئی خریداری"
    override val noPurchasesTitle = "ابھی کوئی خریداری درج نہیں"
    override val noPurchasesDesc = "اسٹاک بڑھانے اور سپلائر کھاتہ اپڈیٹ کرنے کے لیے خریداری بل درج کریں۔"
    override val recordStockPurchase = "اسٹاک خریداری درج کریں"
    override val addSupplierProductFirst = "پہلے کم از کم ایک سپلائر اور ایک پراڈکٹ شامل کریں۔"
    override val selectSupplier = "سپلائر منتخب کریں"
    override val supplierLabel = "سپلائر"
    override val supplierInvoiceNo = "سپلائر بل نمبر"
    override val selectProduct = "پراڈکٹ منتخب کریں"
    override val unitCost = "فی یونٹ قیمت"
    override val savePurchase = "خریداری محفوظ کریں"
    override val addSupplier = "سپلائر شامل کریں"
    override val noSuppliersTitle = "کوئی سپلائر شامل نہیں"
    override val noSuppliersDesc = "خریداری اور واجبات کا حساب رکھنے کے لیے ہول سیلرز اور سپلائرز شامل کریں۔"
    override val payVendor = "سپلائر کو ادائیگی"
    override val recentSupplierPayments = "حالیہ سپلائر ادائیگیاں"
    override val addElectronicsSupplier = "سپلائر شامل کریں"
    override val companySupplierNameReq = "کمپنی / سپلائر کا نام*"
    override val contactPerson = "رابطہ شخص"
    override val phoneNumberReq = "فون نمبر*"
    override val emailLabel = "ای میل"
    override val addressLabel = "پتہ"
    override val recordPayment = "ادائیگی درج کریں"
    override val invoiceChequeRef = "بل / چیک حوالہ"

    override val totalRecordedExpenses = "کل درج شدہ اخراجات"
    override val noExpensesTitle = "ابھی کوئی خرچ درج نہیں"
    override val noExpensesDesc = "دکان کا کرایہ، بجلی کا بل، تنخواہیں یا مرمت درج کریں۔ نفع و نقصان میں خودکار شامل ہوگا۔"
    override val recordBusinessExpense = "دکان کا خرچ درج کریں"
    override val saveExpense = "خرچ محفوظ کریں"
    override val cashBankEntry = "کیش / بینک انٹری"
    override val cashbookSummary = "کیش بک کا خلاصہ"
    override val cashbookEmptyTitle = "کیش بک خالی ہے"
    override val cashbookEmptyDesc = "نقد فروخت، قسط وصولی، اخراجات اور سپلائر ادائیگیاں خودکار یہاں درج ہوتی ہیں۔"
    override val manualCashbookEntry = "دستی کیش / بینک انٹری"
    override val narrationReference = "تفصیل / حوالہ"
    override val postEntry = "انٹری محفوظ کریں"
    override val pdf = "PDF"
    override val excelCsv = "Excel CSV"
    override val printReportDesc = "رپورٹ پرنٹ کریں"

    override val tabStoreTheme = "دکان اور زبان"
    override val tabCloudSync = "کلاؤڈ سنک"
    override val tabPrinter = "پرنٹر"
    override val tabOwnerPin = "مالک PIN"
    override val tabAuditBackup = "بیک اپ اور لاگ"
    override val appLanguageTitle = "ایپ کی زبان / Language"
    override val appLanguageSubtitle = "انگریزی یا اردو میں فوری تبدیل کریں"
    override val appearanceMode = "تھیم موڈ"
    override val businessProfileTemplate = "دکان پروفائل اور معاہدہ فارمیٹ"
    override val businessName = "دکان کا نام"
    override val tagline = "ٹیگ لائن"
    override val phoneNumber = "فون نمبر"
    override val shopAddress = "دکان کا پتہ"
    override val currencySymbolLabel = "کرنسی علامت (مثلاً Rs.)"
    override val installmentLegalTerms = "اقساط معاہدہ کی شرائط"
    override val saveProfileTerms = "پروفائل اور شرائط محفوظ کریں"
    override val loadStarter6Cats = "ابتدائی الیکٹرانکس کیٹلاگ لوڈ کریں"
    override val liveCloudFirestoreSync = "لائیو کلاؤڈ فائرسٹور سنک"
    override val googleSessionActive = "گوگل اکاؤنٹ منسلک ہے"
    override val networkOnline = "انٹرنیٹ: آن لائن"
    override val networkOffline = "انٹرنیٹ: آف لائن"
    override val syncNow = "ابھی سنک کریں"
    override val restoreCloud = "کلاؤڈ سے بحال کریں"
    override val signOutGoogleAccount = "گوگل اکاؤنٹ لاگ آؤٹ"
    override val autoSyncLiveOnline = "آن لائن ہونے پر خودکار سنک"
    override val advancedRestEndpoint = "ایڈوانسڈ: کسٹم REST سرور (اختیاری)"
    override val customRestUrlOpt = "کسٹم REST سرور URL (اختیاری)"
    override val leaveBlankForFirestore = "لائیو فائرسٹور کے لیے خالی چھوڑ دیں"
    override val jwtTokenOpt = "JWT ٹوکن (اختیاری)"
    override val saveAdvancedSync = "ایڈوانسڈ سنک سیٹنگ محفوظ کریں"
    override val syncHistory = "سنک ہسٹری"
    override val scanPairedPrinters = "بلوٹوتھ پرنٹر تلاش کریں"
    override val singleOwnerShopMode = "سنگل اونر دکان موڈ"
    override val changeOwnerPin = "دکان مالک کا PIN تبدیل کریں"
    override val newPinRange = "نیا PIN (4 سے 8 ہندسے)"
    override val confirmNewPin = "نئے PIN کی تصدیق"
    override val updateOwnerPin = "مالک PIN تبدیل کریں"
    override val backupDatabase = "ڈیٹا بیک اپ لیں"
    override val restoreBackup = "بیک اپ بحال کریں"
    override val securityAuditLogs = "سیکیورٹی اور سرگرمی لاگز"

    override val cashSaleReceipt = "نقد فروخت رسید"
    override val standardView = "عام ویو"
    override val subtotal = "ذیلی کل"
    override val discount = "رعایت"
    override val grandTotal = "مجموعی بل"
    override val remainingBalance = "باقی رقم"
    override val installmentAgreement = "اقساط معاہدہ"
    override val downPlusAdvance = "ڈاؤن پیمنٹ + پیشگی"
    override val remainingFinanced = "باقی واجب الادا رقم"
    override val plan = "پلان"
    override val amountPaid = "ادا شدہ رقم"
    override val lateFeePaid = "تاخیر جرمانہ"
    override val method = "طریقہ ادائیگی"

    override val aiAssistantBtn = "حساب اور وصولی"
    override val aiAssistantEmptyTitle = "روزانہ حساب اور وصولی ڈیسک"
    override val aiAssistantEmptyDesc = "دکان کی آج کی فروخت، نفع نقصان، اقساط کی یاددہانی، کم اسٹاک یا کسی بل/پراڈکٹ تصویر کا حساب دیکھیں۔"
    override val aiQuickInsights = "فروخت اور منافع کا خلاصہ"
    override val aiQuickRecovery = "واٹس ایپ قسط یاددہانی"
    override val aiQuickStock = "کم اسٹاک اور خریداری چیک"
    override val aiAskHint = "فروخت، اسٹاک یا قسط کے بارے میں لکھیں..."
    override val aiAttachPhoto = "بل / پراڈکٹ تصویر لگائیں"
    override val aiPhotoAttached = "تصویر شامل ہے ✓"
    override val aiSend = "بھیجیں"
    override val aiClearChat = "صاف کریں"
    override val aiThinking = "رپورٹ تیار ہو رہی ہے..."
    override val aiShareReply = "شیئر کریں"

    override val modelDocsRequiredLabel = "ماڈل کے مطابق ضروری کاغذات"
    override val modelDocsCompulsoryHint = "اس ماڈل کے لیے لازمی سیریل/نمبر درج کریں اور ضروری کاغذات کی تصدیق کریں۔"
    override val checkModelDocsBtn = "ماڈل کے کاغذات اور سیریل مکمل کریں*"
    override val compulsoryTag = "لازمی"

    override val portalLoginTitle = "الیکٹرو پوس شاپ لاگ ان"
    override val portalLoginSubtitle = "اپنا کاؤنٹر کھولنے کے لیے دکان کا ای میل اور پاس ورڈ درج کریں"
    override val portalEmailLabel = "جی میل / ای میل"
    override val portalPasswordLabel = "پاس ورڈ"
    override val portalSignInBtn = "لاگ ان کریں"
    override val portalAdminSetupTitle = "سپر ایڈمن اکاؤنٹ بنائیں"
    override val portalAdminSetupDesc = "تمام دکانوں کا کنٹرول، نئی دکان کا اکاؤنٹ بنانے اور مکمل انتظام کے لیے اپنا ایڈمن جی میل اور پاس ورڈ سیٹ کریں۔"
    override val portalConfirmPasswordLabel = "پاس ورڈ کی تصدیق"
    override val portalCreateAdminBtn = "ایڈمن بنائیں اور پینل کھولیں"
    override val adminPanelTitle = "سپر ایڈمن پینل"
    override val adminCreateShopBtn = "+ نئی دکان بنائیں"
    override val adminTotalShops = "کل دکانیں"
    override val adminActiveShops = "فعال"
    override val adminSuspendedShops = "بند / معطل"
    override val adminSearchShopsHint = "دکان، مالک، فون یا جی میل تلاش کریں..."
    override val adminOpenShopBtn = "دکان کھولیں / کنٹرول کریں"
    override val adminEditShopBtn = "ترمیم / پاس ورڈ"
    override val adminSuspendShop = "بند کریں"
    override val adminActivateShop = "چالو کریں"
    override val adminDeleteShop = "حذف کریں"
    override val adminDeleteShopConfirm = "کیا آپ واقعی اس دکان کا اکاؤنٹ اور اس کا تمام اسٹاک، فروخت اور اقساط کا ریکارڈ مستقل طور پر حذف کرنا چاہتے ہیں؟"
    override val adminModeBannerPrefix = "ایڈمن کنٹرول"
    override val adminBackToPanelBtn = "ایڈمن پینل"
    override val adminCloudSyncTitle = "ایڈمن کلاؤڈ بیک اپ اور سنک"
    override val adminConnectCloudBtn = "گوگل کلاؤڈ بیک اپ جوڑیں"
    override val adminSyncAllShopsBtn = "تمام دکانیں سنک کریں"
    override val adminRestoreShopsBtn = "تمام دکانیں بحال کریں"
    override val adminSecuritySettings = "ایڈمن اکاؤنٹ سیکیورٹی"
    override val adminShopNameLabel = "دکان کا نام *"
    override val adminOwnerNameLabel = "مالک کا نام *"
    override val adminOwnerPhoneLabel = "مالک کا فون"
    override val adminAssignGmailLabel = "دکان کا لاگ ان جی میل *"
    override val adminAssignPasswordLabel = "دکان کا پاس ورڈ * (کم از کم 4 حروف)"
    override val adminAssignNewPasswordOpt = "نیا پاس ورڈ (پرانا رکھنے کے لیے خالی چھوڑ دیں)"
    override val adminNotesLabel = "ایڈمن نوٹ (اختیاری)"
    override val adminNoShopsTitle = "ابھی کوئی دکان نہیں بنی"
    override val adminNoShopsDesc = "کسی بھی دکاندار کو ای میل اور پاس ورڈ دینے کے لیے '+ نئی دکان بنائیں' پر کلک کریں۔ اس ای میل و پاس ورڈ سے دکاندار کسی بھی موبائل پر اپنی دکان کھول سکتا ہے۔"
    override val signOutShopAccount = "دکان اکاؤنٹ لاگ آؤٹ کریں"
    override val lockStaffPin = "اسکرین لاک (PIN)"

    override val adminPackageLabel = "دکان کا پیکج منتخب کریں"
    override val adminRenewPackageLabel = "پیکج آج سے دوبارہ شروع / تجدید کریں"
    override val adminRenewNowBtn = "تجدید"
    override val pkgStatusLifetime = "لائف ٹائم"
    override val pkgStatusExpired = "ختم ہو چکا"
    override val pkgExpiringSoonBannerTitle = "پیکج ختم ہونے والا ہے"
    override val pkgExpiredTitle = "پیکج ختم ہو گیا ہے"
    override val pkgExpiredDesc = "آپ کی دکان کا پیکج ختم ہو گیا ہے۔ دکان دوبارہ استعمال کرنے کے لیے براہ کرم ایڈمن سے پیکج تجدید کروائیں۔"
    override val pkgExpiresOnLabel = "ختم ہونے کی تاریخ"
    override val pkgDaysLeftSuffix = "دن باقی"
    override val pkgContactAdminToRenew = "براہ کرم وقت ختم ہونے سے پہلے ایڈمن سے رابطہ کر کے پیکج تجدید کروائیں تاکہ آپ کا کام متاثر نہ ہو۔"
    override val pkgGotItBtn = "سمجھ گیا"

    override val developerAdminDialogTitle = "ڈویلپر سپر ایڈمن"
    override val developerAdminDialogDesc = "ایڈمن کنٹرول صرف ایپ ڈویلپر (za722461@gmail.com) کے لیے مخصوص ہے۔ تمام موبائل فونز کے لیے دکانیں بنانے اور کنٹرول کرنے کے لیے اپنا ڈویلپر گوگل اکاؤنٹ تصدیق کریں۔"
    override val developerVerifyGoogleBtn = "ڈویلپر گوگل اکاؤنٹ کی تصدیق کریں"
    override val developerSetBackupPassHint = "فوری لاگ ان کے لیے اپنا ایڈمن پاس ورڈ سیٹ کریں (کم از کم 6 حروف):"
    override val adminCloudWarningUnlinked = "براہ کرم اوپر ڈویلپر گوگل اکاؤنٹ (za722461@gmail.com) جوڑیں تاکہ نئی بننے والی دکانیں ہر موبائل پر کھل سکیں۔"
    override val shopSuspendedTitle = "دکان کا اکاؤنٹ معطل ہے"
    override val shopSuspendedDesc = "آپ کی دکان کا اکاؤنٹ ایڈمن کی طرف سے عارضی طور پر بند کر دیا گیا ہے۔ دوبارہ چالو کروانے کے لیے ایڈمن سے رابطہ کریں۔"
    override val shopConnectCloudBtn = "گوگل کلاؤڈ بیک اپ جوڑیں"
    override val shopCloudBackupPrompt = "اختیاری: اپنی دکان کا ڈیٹا کلاؤڈ پر محفوظ اور بحال کرنے کے لیے اپنا گوگل اکاؤنٹ جوڑیں۔"
}

fun stringsFor(language: AppLanguage): AppStrings = when (language) {
    AppLanguage.ENGLISH -> EnglishStrings
    AppLanguage.URDU -> UrduStrings
}

val LocalAppStrings = staticCompositionLocalOf<AppStrings> { EnglishStrings }

@Composable
fun LanguageTogglePill(
    currentLanguage: AppLanguage,
    onSelectLanguage: (AppLanguage) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Language,
                contentDescription = "Language / زبان",
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 6.dp).size(17.dp)
            )
            AppLanguage.entries.forEach { lang ->
                val isSelected = currentLanguage == lang
                Surface(
                    onClick = { onSelectLanguage(lang) },
                    shape = RoundedCornerShape(50),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Transparent,
                    contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag(if (lang == AppLanguage.ENGLISH) "lang_en_btn" else "lang_ur_btn")
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                        Text(
                            text = lang.displayName,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}
