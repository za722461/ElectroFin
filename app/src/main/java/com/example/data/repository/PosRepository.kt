package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.*
import com.example.util.FormatUtils
import com.example.util.SecurityUtils
import kotlinx.coroutines.flow.Flow
import kotlin.math.round

data class CartItem(
    val product: ProductEntity,
    val quantity: Int = 1,
    val customUnitPrice: Double = product.retailPrice
) {
    val lineTotal: Double get() = customUnitPrice * quantity
    val lineCost: Double get() = product.purchasePrice * quantity
    val lineProfit: Double get() = lineTotal - lineCost
}

data class PurchaseCartItem(
    val product: ProductEntity,
    val quantity: Int,
    val unitCost: Double
) {
    val lineTotal: Double get() = quantity * unitCost
}

data class InstallmentPlanInput(
    val customerId: Long? = null,
    val customerName: String,
    val fatherName: String,
    val cnic: String,
    val mobile: String,
    val whatsapp: String = "",
    val address: String,
    val city: String = "",
    val customerPhotoUri: String = "",
    val cnicFrontUri: String = "",
    val cnicBackUri: String = "",
    val guarantorName: String = "",
    val guarantorCnic: String = "",
    val guarantorPhone: String = "",
    val guarantorAddress: String = "",
    val product: ProductEntity,
    val installmentSalePrice: Double,
    val specialDiscount: Double = 0.0,
    val downPayment: Double = 0.0,
    val advancePayment: Double = 0.0,
    val numberOfInstallments: Int,
    val frequency: InstallmentFrequency = InstallmentFrequency.MONTHLY,
    val customIntervalDays: Int? = null,
    val customInstallmentAmount: Double? = null,
    val productSerialOrImeiOverride: String = "",
    val startDateMillis: Long,
    val firstDueDateMillis: Long,
    val lateFeePerDay: Double = 0.0,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH
)

class PosRepository(private val db: ElectroPosDatabase) {
    private val productDao = db.productDao()
    private val customerDao = db.customerDao()
    private val supplierDao = db.supplierDao()
    private val stockDao = db.stockAdjustmentDao()
    private val saleDao = db.saleDao()
    private val installmentDao = db.installmentDao()
    private val accountingDao = db.accountingDao()
    private val returnDao = db.returnWarrantyDao()
    private val adminDao = db.securityAdminDao()

    val products: Flow<List<ProductEntity>> = productDao.observeAll()
    val customers: Flow<List<CustomerEntity>> = customerDao.observeAll()
    val suppliers: Flow<List<SupplierEntity>> = supplierDao.observeAll()
    val purchases: Flow<List<PurchaseEntity>> = supplierDao.observePurchases()
    val supplierPayments: Flow<List<SupplierPaymentEntity>> = supplierDao.observeSupplierPayments()
    val stockAdjustments: Flow<List<StockAdjustmentEntity>> = stockDao.observeAll()
    val sales: Flow<List<SaleEntity>> = saleDao.observeAllSales()
    val saleItems: Flow<List<SaleItemEntity>> = saleDao.observeAllSaleItems()
    val installmentContracts: Flow<List<InstallmentContractEntity>> = installmentDao.observeContracts()
    val installmentSchedules: Flow<List<InstallmentScheduleEntity>> = installmentDao.observeAllSchedules()
    val installmentPayments: Flow<List<InstallmentPaymentEntity>> = installmentDao.observeAllPayments()
    val expenses: Flow<List<ExpenseEntity>> = accountingDao.observeExpenses()
    val cashbookEntries: Flow<List<CashbookEntryEntity>> = accountingDao.observeCashbook()
    val returnsWarranty: Flow<List<ReturnWarrantyEntity>> = returnDao.observeAll()
    val users: Flow<List<UserAccountEntity>> = adminDao.observeUsers()
    val auditLogs: Flow<List<AuditLogEntity>> = adminDao.observeAuditLogs()
    val syncHistory: Flow<List<SyncHistoryEntity>> = adminDao.observeSyncHistory()

    suspend fun logAudit(actor: UserAccountEntity?, action: String, module: String, details: String) {
        adminDao.insertAuditLog(
            AuditLogEntity(
                actorName = actor?.fullName ?: "System",
                actorRole = actor?.role?.displayName ?: "SYSTEM",
                action = action,
                module = module,
                details = details
            )
        )
    }

    suspend fun saveProduct(product: ProductEntity, actor: UserAccountEntity?): Result<Long> = runCatching {
        val isNew = product.id == 0L
        val id = productDao.insert(product.copy(syncStatus = SyncStatus.PENDING_SYNC, updatedAt = System.currentTimeMillis()))
        if (isNew && product.stockQty > 0) {
            stockDao.insert(
                StockAdjustmentEntity(
                    productId = id,
                    productName = product.name,
                    type = StockAdjustmentType.MANUAL_ADJUSTMENT,
                    quantityDelta = product.stockQty,
                    reason = "Initial opening stock",
                    createdBy = actor?.fullName ?: "System"
                )
            )
        }
        logAudit(actor, if (isNew) "CREATE_PRODUCT" else "UPDATE_PRODUCT", "Products", "${product.name} (${product.modelNumber})")
        id
    }

    suspend fun deleteProduct(product: ProductEntity, actor: UserAccountEntity?): Result<Unit> = runCatching {
        productDao.delete(product)
        logAudit(actor, "DELETE_PRODUCT", "Products", product.name)
    }

    suspend fun adjustStock(
        product: ProductEntity,
        delta: Int,
        type: StockAdjustmentType,
        reason: String,
        actor: UserAccountEntity?
    ): Result<Unit> = runCatching {
        require(product.stockQty + delta >= 0) { "Stock cannot drop below zero." }
        db.withTransaction {
            productDao.adjustStock(product.id, delta)
            stockDao.insert(
                StockAdjustmentEntity(
                    productId = product.id,
                    productName = product.name,
                    type = type,
                    quantityDelta = delta,
                    reason = reason.ifBlank { type.label },
                    createdBy = actor?.fullName ?: "System"
                )
            )
            logAudit(actor, "STOCK_ADJUST", "Inventory", "${product.name}: ${if (delta >= 0) "+$delta" else "$delta"} ($reason)")
        }
    }

    suspend fun saveCustomer(customer: CustomerEntity, actor: UserAccountEntity?): Result<Long> = runCatching {
        val id = customerDao.insert(customer.copy(syncStatus = SyncStatus.PENDING_SYNC, updatedAt = System.currentTimeMillis()))
        logAudit(actor, if (customer.id == 0L) "CREATE_CUSTOMER" else "UPDATE_CUSTOMER", "Customers", customer.name)
        id
    }

    suspend fun saveSupplier(supplier: SupplierEntity, actor: UserAccountEntity?): Result<Long> = runCatching {
        val id = supplierDao.insert(supplier.copy(syncStatus = SyncStatus.PENDING_SYNC, updatedAt = System.currentTimeMillis()))
        logAudit(actor, if (supplier.id == 0L) "CREATE_SUPPLIER" else "UPDATE_SUPPLIER", "Suppliers", supplier.name)
        id
    }

    suspend fun recordPurchase(
        supplier: SupplierEntity,
        invoiceNumber: String,
        items: List<PurchaseCartItem>,
        paidAmount: Double,
        paymentMethod: PaymentMethod,
        notes: String,
        actor: UserAccountEntity?
    ): Result<Long> = runCatching {
        require(items.isNotEmpty()) { "Add at least one product to the purchase." }
        val total = items.sumOf { it.lineTotal }
        require(paidAmount in 0.0..total) { "Paid amount cannot exceed total purchase cost." }
        db.withTransaction {
            val purchaseId = supplierDao.insertPurchase(
                PurchaseEntity(
                    invoiceNumber = invoiceNumber.ifBlank { FormatUtils.generateInvoiceNumber("PUR") },
                    supplierId = supplier.id,
                    supplierName = supplier.name,
                    totalAmount = total,
                    paidAmount = paidAmount,
                    paymentMethod = paymentMethod,
                    notes = notes,
                    createdBy = actor?.fullName ?: "System"
                )
            )
            supplierDao.insertPurchaseItems(
                items.map {
                    PurchaseItemEntity(
                        purchaseId = purchaseId,
                        productId = it.product.id,
                        productName = it.product.name,
                        quantity = it.quantity,
                        unitCost = it.unitCost,
                        lineTotal = it.lineTotal
                    )
                }
            )
            items.forEach { item ->
                val updatedProduct = item.product.copy(
                    stockQty = item.product.stockQty + item.quantity,
                    purchasePrice = item.unitCost,
                    supplierName = supplier.name,
                    purchaseDate = System.currentTimeMillis(),
                    syncStatus = SyncStatus.PENDING_SYNC,
                    updatedAt = System.currentTimeMillis()
                )
                productDao.update(updatedProduct)
                stockDao.insert(
                    StockAdjustmentEntity(
                        productId = item.product.id,
                        productName = item.product.name,
                        type = StockAdjustmentType.PURCHASE,
                        quantityDelta = item.quantity,
                        reason = "Purchase $invoiceNumber from ${supplier.name}",
                        createdBy = actor?.fullName ?: "System"
                    )
                )
            }
            supplierDao.update(
                supplier.copy(
                    totalPurchased = supplier.totalPurchased + total,
                    totalPaid = supplier.totalPaid + paidAmount,
                    syncStatus = SyncStatus.PENDING_SYNC,
                    updatedAt = System.currentTimeMillis()
                )
            )
            if (paidAmount > 0) {
                accountingDao.insertCashbook(
                    CashbookEntryEntity(
                        type = CashbookType.CASH_OUT,
                        category = CashbookCategory.PURCHASE_PAYMENT,
                        debitAccount = "Inventory / Supplier Payable",
                        creditAccount = if (paymentMethod == PaymentMethod.BANK_TRANSFER) "Bank Account" else "Cash Register",
                        amount = paidAmount,
                        paymentMethod = paymentMethod,
                        referenceId = invoiceNumber,
                        description = "Stock purchase payment to ${supplier.name}",
                        createdBy = actor?.fullName ?: "System"
                    )
                )
            }
            logAudit(actor, "RECORD_PURCHASE", "Purchases", "Invoice $invoiceNumber Total $total")
            purchaseId
        }
    }

    suspend fun recordSupplierPayment(
        supplier: SupplierEntity,
        amount: Double,
        method: PaymentMethod,
        reference: String,
        actor: UserAccountEntity?
    ): Result<Unit> = runCatching {
        require(amount > 0) { "Payment amount must be greater than 0." }
        db.withTransaction {
            supplierDao.insertSupplierPayment(
                SupplierPaymentEntity(
                    supplierId = supplier.id,
                    supplierName = supplier.name,
                    amount = amount,
                    paymentMethod = method,
                    reference = reference,
                    recordedBy = actor?.fullName ?: "System"
                )
            )
            supplierDao.update(
                supplier.copy(
                    totalPaid = supplier.totalPaid + amount,
                    syncStatus = SyncStatus.PENDING_SYNC,
                    updatedAt = System.currentTimeMillis()
                )
            )
            accountingDao.insertCashbook(
                CashbookEntryEntity(
                    type = CashbookType.CASH_OUT,
                    category = CashbookCategory.SUPPLIER_PAYMENT,
                    debitAccount = "Accounts Payable (${supplier.name})",
                    creditAccount = if (method == PaymentMethod.BANK_TRANSFER) "Bank Account" else "Cash Register",
                    amount = amount,
                    paymentMethod = method,
                    referenceId = reference,
                    description = "Payment to supplier ${supplier.name}",
                    createdBy = actor?.fullName ?: "System"
                )
            )
            logAudit(actor, "SUPPLIER_PAYMENT", "Suppliers", "${supplier.name} paid $amount")
        }
    }

    suspend fun completeCashSale(
        cart: List<CartItem>,
        customer: CustomerEntity?,
        customerName: String,
        customerPhone: String,
        discountAmount: Double,
        paidAmount: Double,
        paymentMethod: PaymentMethod,
        actor: UserAccountEntity?,
        customerFatherName: String = "",
        customerCnic: String = "",
        customerAddress: String = "",
        itemSerialOverrides: Map<Long, String> = emptyMap()
    ): Result<Pair<SaleEntity, List<SaleItemEntity>>> = runCatching {
        require(cart.isNotEmpty()) { "Cart is empty." }
        val resolvedName = customer?.name ?: customerName.trim()
        val resolvedPhone = customer?.mobile ?: customerPhone.trim()
        require(resolvedName.isNotBlank() && resolvedPhone.isNotBlank()) {
            "Customer Name and Mobile Number are compulsory."
        }
        cart.forEach { item ->
            if (item.product.category == ProductCategory.MOBILE_PHONES) {
                val resolvedImei = itemSerialOverrides[item.product.id]?.trim().orEmpty().ifBlank { item.product.serialOrImei }
                require(resolvedImei.isNotBlank()) {
                    "Mobile IMEI number is required for ${item.product.name}."
                }
            }
        }
        val subtotal = cart.sumOf { it.lineTotal }
        val discount = discountAmount.coerceIn(0.0, subtotal)
        val grandTotal = (subtotal - discount).coerceAtLeast(0.0)
        val totalCost = cart.sumOf { it.lineCost }
        val profit = grandTotal - totalCost
        val invoiceNo = FormatUtils.generateInvoiceNumber("CASH")

        cart.forEach { item ->
            val fresh = productDao.getById(item.product.id) ?: item.product
            require(fresh.stockQty >= item.quantity) { "Insufficient stock for ${fresh.name} (${fresh.stockQty} left)." }
        }

        db.withTransaction {
            val resolvedCustomerId = customer?.id ?: customerDao.insert(
                CustomerEntity(
                    name = resolvedName,
                    fatherName = customerFatherName.trim(),
                    cnic = customerCnic.trim(),
                    mobile = resolvedPhone,
                    address = customerAddress.trim()
                )
            )
            val sale = SaleEntity(
                invoiceNumber = invoiceNo,
                saleType = SaleType.CASH,
                customerId = resolvedCustomerId,
                customerName = resolvedName,
                customerPhone = resolvedPhone,
                subtotal = subtotal,
                discountAmount = discount,
                grandTotal = grandTotal,
                paidAmount = paidAmount,
                remainingAmount = (grandTotal - paidAmount).coerceAtLeast(0.0),
                totalCost = totalCost,
                profitAmount = profit,
                paymentMethod = paymentMethod,
                cashierName = actor?.fullName ?: "Shop Owner"
            )
            val saleId = saleDao.insertSale(sale)
            val savedSale = sale.copy(id = saleId)
            val items = cart.map { item ->
                val itemShareRatio = if (subtotal > 0) item.lineTotal / subtotal else 0.0
                val allocatedDiscount = discount * itemShareRatio
                val netLineTotal = item.lineTotal - allocatedDiscount
                val resolvedSerial = itemSerialOverrides[item.product.id]?.trim().orEmpty()
                    .ifBlank { item.product.serialOrImei.ifBlank { item.product.modelNumber } }
                SaleItemEntity(
                    saleId = saleId,
                    productId = item.product.id,
                    productName = item.product.name,
                    modelOrImei = resolvedSerial,
                    quantity = item.quantity,
                    purchasePrice = item.product.purchasePrice,
                    unitPrice = item.customUnitPrice,
                    lineTotal = item.lineTotal,
                    lineProfit = netLineTotal - item.lineCost
                )
            }
            saleDao.insertSaleItems(items)

            cart.forEach { item ->
                productDao.adjustStock(item.product.id, -item.quantity)
                stockDao.insert(
                    StockAdjustmentEntity(
                        productId = item.product.id,
                        productName = item.product.name,
                        type = StockAdjustmentType.SALE,
                        quantityDelta = -item.quantity,
                        reason = "Cash Sale $invoiceNo",
                        createdBy = actor?.fullName ?: "Staff"
                    )
                )
            }

            if (paidAmount > 0) {
                accountingDao.insertCashbook(
                    CashbookEntryEntity(
                        type = CashbookType.CASH_IN,
                        category = CashbookCategory.CASH_SALE,
                        debitAccount = if (paymentMethod == PaymentMethod.BANK_TRANSFER) "Bank Account" else "Cash Register",
                        creditAccount = "Sales Revenue",
                        amount = paidAmount,
                        paymentMethod = paymentMethod,
                        referenceId = invoiceNo,
                        description = "Cash Sale $invoiceNo - ${savedSale.customerName}",
                        createdBy = actor?.fullName ?: "Staff"
                    )
                )
            }
            logAudit(actor, "CASH_SALE", "POS", "Invoice $invoiceNo Total $grandTotal")
            savedSale to items
        }
    }

    suspend fun createInstallmentSale(
        input: InstallmentPlanInput,
        actor: UserAccountEntity?
    ): Result<Pair<InstallmentContractEntity, List<InstallmentScheduleEntity>>> = runCatching {
        val freshProduct = productDao.getById(input.product.id) ?: input.product
        require(freshProduct.stockQty >= 1) { "${freshProduct.name} is out of stock." }
        require(
            input.customerName.isNotBlank() &&
                input.fatherName.isNotBlank() &&
                input.cnic.isNotBlank() &&
                input.mobile.isNotBlank() &&
                input.address.isNotBlank()
        ) {
            "Customer's Name, Father Name, CNIC, Mobile, and Address are compulsory."
        }
        require(input.numberOfInstallments > 0) { "Number of installments must be at least 1." }
        val resolvedProductSerialOrImei = input.productSerialOrImeiOverride.trim()
            .ifBlank { freshProduct.serialOrImei }
        if (freshProduct.category == ProductCategory.MOBILE_PHONES) {
            require(resolvedProductSerialOrImei.isNotBlank()) {
                "Mobile IMEI number is required for Mobile Phone sales."
            }
        }

        val netInstallmentTotal = (input.installmentSalePrice - input.specialDiscount).coerceAtLeast(0.0)
        val initialPaid = (input.downPayment + input.advancePayment).coerceAtLeast(0.0)
        val remaining = (netInstallmentTotal - initialPaid).coerceAtLeast(0.0)
        val baseInstallment = if (input.customInstallmentAmount != null && input.customInstallmentAmount > 0.0) {
            round(input.customInstallmentAmount * 100.0) / 100.0
        } else if (input.numberOfInstallments > 0) {
            round((remaining / input.numberOfInstallments) * 100.0) / 100.0
        } else 0.0
        val invoiceNo = FormatUtils.generateInvoiceNumber("INST")

        db.withTransaction {
            val customerId = if (input.customerId != null && input.customerId > 0) {
                val existing = customerDao.getById(input.customerId)
                if (existing != null) {
                    customerDao.update(
                        existing.copy(
                            name = input.customerName,
                            fatherName = input.fatherName,
                            cnic = input.cnic,
                            mobile = input.mobile,
                            whatsapp = input.whatsapp,
                            address = input.address,
                            city = input.city,
                            photoUri = input.customerPhotoUri.ifBlank { existing.photoUri },
                            cnicFrontUri = input.cnicFrontUri.ifBlank { existing.cnicFrontUri },
                            cnicBackUri = input.cnicBackUri.ifBlank { existing.cnicBackUri },
                            guarantorName = input.guarantorName,
                            guarantorCnic = input.guarantorCnic,
                            guarantorPhone = input.guarantorPhone,
                            guarantorAddress = input.guarantorAddress,
                            syncStatus = SyncStatus.PENDING_SYNC,
                            updatedAt = System.currentTimeMillis()
                        )
                    )
                    existing.id
                } else {
                    customerDao.insert(
                        CustomerEntity(
                            name = input.customerName,
                            fatherName = input.fatherName,
                            cnic = input.cnic,
                            mobile = input.mobile,
                            whatsapp = input.whatsapp,
                            address = input.address,
                            city = input.city,
                            photoUri = input.customerPhotoUri,
                            cnicFrontUri = input.cnicFrontUri,
                            cnicBackUri = input.cnicBackUri,
                            guarantorName = input.guarantorName,
                            guarantorCnic = input.guarantorCnic,
                            guarantorPhone = input.guarantorPhone,
                            guarantorAddress = input.guarantorAddress
                        )
                    )
                }
            } else {
                customerDao.insert(
                    CustomerEntity(
                        name = input.customerName,
                        fatherName = input.fatherName,
                        cnic = input.cnic,
                        mobile = input.mobile,
                        whatsapp = input.whatsapp,
                        address = input.address,
                        city = input.city,
                        photoUri = input.customerPhotoUri,
                        cnicFrontUri = input.cnicFrontUri,
                        cnicBackUri = input.cnicBackUri,
                        guarantorName = input.guarantorName,
                        guarantorCnic = input.guarantorCnic,
                        guarantorPhone = input.guarantorPhone,
                        guarantorAddress = input.guarantorAddress
                    )
                )
            }

            val sale = SaleEntity(
                invoiceNumber = invoiceNo,
                saleType = SaleType.INSTALLMENT,
                customerId = customerId,
                customerName = input.customerName,
                customerPhone = input.mobile,
                subtotal = input.installmentSalePrice,
                discountAmount = input.specialDiscount,
                grandTotal = netInstallmentTotal,
                paidAmount = initialPaid,
                remainingAmount = remaining,
                totalCost = freshProduct.purchasePrice,
                profitAmount = netInstallmentTotal - freshProduct.purchasePrice,
                paymentMethod = input.paymentMethod,
                cashierName = actor?.fullName ?: "Staff"
            )
            val saleId = saleDao.insertSale(sale)
            saleDao.insertSaleItems(
                listOf(
                    SaleItemEntity(
                        saleId = saleId,
                        productId = freshProduct.id,
                        productName = freshProduct.name,
                        modelOrImei = resolvedProductSerialOrImei.ifBlank { freshProduct.modelNumber },
                        quantity = 1,
                        purchasePrice = freshProduct.purchasePrice,
                        unitPrice = input.installmentSalePrice,
                        lineTotal = input.installmentSalePrice,
                        lineProfit = netInstallmentTotal - freshProduct.purchasePrice
                    )
                )
            )

            productDao.adjustStock(freshProduct.id, -1)
            stockDao.insert(
                StockAdjustmentEntity(
                    productId = freshProduct.id,
                    productName = freshProduct.name,
                    type = StockAdjustmentType.SALE,
                    quantityDelta = -1,
                    reason = "Installment Sale $invoiceNo",
                    createdBy = actor?.fullName ?: "Shop Owner"
                )
            )

            val contract = InstallmentContractEntity(
                saleId = saleId,
                invoiceNumber = invoiceNo,
                customerId = customerId,
                customerName = input.customerName,
                customerFatherName = input.fatherName,
                customerCnic = input.cnic,
                customerPhone = input.mobile,
                customerWhatsapp = input.whatsapp,
                customerAddress = input.address,
                customerCity = input.city,
                customerPhotoUri = input.customerPhotoUri,
                cnicFrontUri = input.cnicFrontUri,
                cnicBackUri = input.cnicBackUri,
                guarantorName = input.guarantorName,
                guarantorCnic = input.guarantorCnic,
                guarantorPhone = input.guarantorPhone,
                guarantorAddress = input.guarantorAddress,
                productId = freshProduct.id,
                productName = freshProduct.name,
                productBrand = freshProduct.brand,
                productModel = freshProduct.modelNumber,
                productSerialOrImei = resolvedProductSerialOrImei,
                productPurchasePrice = freshProduct.purchasePrice,
                cashSalePrice = freshProduct.retailPrice,
                installmentSalePrice = input.installmentSalePrice,
                specialDiscount = input.specialDiscount,
                downPayment = input.downPayment,
                advancePayment = input.advancePayment,
                remainingAmount = remaining,
                totalPaidTowardInstallments = 0.0,
                numberOfInstallments = input.numberOfInstallments,
                frequency = input.frequency,
                installmentAmount = baseInstallment,
                lateFeePerDay = input.lateFeePerDay,
                startDate = input.startDateMillis,
                firstDueDate = input.firstDueDateMillis,
                status = if (remaining <= 0.0) ContractStatus.COMPLETED else ContractStatus.ACTIVE
            )
            val contractId = installmentDao.insertContract(contract)
            val savedContract = contract.copy(id = contractId)

            val isWeekly = input.frequency == InstallmentFrequency.WEEKLY
            val customDays = input.customIntervalDays?.takeIf { it > 0 }
            var allocated = 0.0
            val schedules = (1..input.numberOfInstallments).map { idx ->
                val due = if (idx < input.numberOfInstallments) {
                    val leftToAllocate = (remaining - allocated).coerceAtLeast(0.0)
                    val piece = minOf(baseInstallment, leftToAllocate)
                    allocated += piece
                    piece
                } else {
                    (remaining - allocated).coerceAtLeast(0.0)
                }
                val dueDate = if (customDays != null) {
                    FormatUtils.addDaysMillis(input.firstDueDateMillis, (idx - 1) * customDays)
                } else {
                    FormatUtils.addPeriodMillis(input.firstDueDateMillis, idx - 1, isWeekly)
                }
                InstallmentScheduleEntity(
                    contractId = contractId,
                    installmentNumber = idx,
                    dueDate = dueDate,
                    dueAmount = due,
                    status = if (due <= 0.0) ScheduleStatus.PAID else ScheduleStatus.UNPAID
                )
            }
            installmentDao.insertSchedules(schedules)

            if (initialPaid > 0) {
                accountingDao.insertCashbook(
                    CashbookEntryEntity(
                        type = CashbookType.CASH_IN,
                        category = CashbookCategory.DOWN_PAYMENT,
                        debitAccount = if (input.paymentMethod == PaymentMethod.BANK_TRANSFER) "Bank Account" else "Cash Register",
                        creditAccount = "Installment Receivables",
                        amount = initialPaid,
                        paymentMethod = input.paymentMethod,
                        referenceId = invoiceNo,
                        description = "Down payment for ${freshProduct.name} (${input.customerName})",
                        createdBy = actor?.fullName ?: "Staff"
                    )
                )
            }
            logAudit(actor, "INSTALLMENT_SALE", "Installments", "Contract $invoiceNo (${input.customerName})")
            savedContract to schedules
        }
    }

    suspend fun collectInstallmentPayment(
        contract: InstallmentContractEntity,
        amountPaid: Double,
        lateFeePaid: Double,
        paymentMethod: PaymentMethod,
        notes: String,
        actor: UserAccountEntity?
    ): Result<InstallmentPaymentEntity> = runCatching {
        require(amountPaid > 0 || lateFeePaid > 0) { "Enter a valid payment amount." }
        val receiptNo = FormatUtils.generateInvoiceNumber("RCP")
        val now = System.currentTimeMillis()

        db.withTransaction {
            val schedules = installmentDao.getSchedulesForContract(contract.id)
            var remainingToApply = amountPaid
            for (schedule in schedules) {
                if (remainingToApply <= 0.001) break
                if (schedule.status == ScheduleStatus.PAID) continue
                val dueLeft = (schedule.dueAmount - schedule.paidAmount).coerceAtLeast(0.0)
                if (dueLeft <= 0.0) continue
                val applied = minOf(remainingToApply, dueLeft)
                val newPaid = schedule.paidAmount + applied
                val newStatus = if (newPaid + 0.01 >= schedule.dueAmount) ScheduleStatus.PAID else ScheduleStatus.PARTIAL
                installmentDao.updateSchedule(
                    schedule.copy(
                        paidAmount = newPaid,
                        paidDate = now,
                        status = newStatus,
                        syncStatus = SyncStatus.PENDING_SYNC
                    )
                )
                remainingToApply -= applied
            }

            val updatedTotalPaid = contract.totalPaidTowardInstallments + amountPaid
            val isSettled = updatedTotalPaid + 0.01 >= contract.remainingAmount
            installmentDao.updateContract(
                contract.copy(
                    totalPaidTowardInstallments = updatedTotalPaid,
                    status = if (isSettled) ContractStatus.COMPLETED else ContractStatus.ACTIVE,
                    syncStatus = SyncStatus.PENDING_SYNC
                )
            )

            val payment = InstallmentPaymentEntity(
                contractId = contract.id,
                invoiceNumber = contract.invoiceNumber,
                receiptNumber = receiptNo,
                customerId = contract.customerId,
                customerName = contract.customerName,
                amountPaid = amountPaid,
                lateFeePaid = lateFeePaid,
                paymentMethod = paymentMethod,
                paymentDate = now,
                collectedBy = actor?.fullName ?: "Recovery Staff",
                notes = notes
            )
            val payId = installmentDao.insertPayment(payment)
            val savedPayment = payment.copy(id = payId)

            val totalCashIn = amountPaid + lateFeePaid
            accountingDao.insertCashbook(
                CashbookEntryEntity(
                    type = CashbookType.CASH_IN,
                    category = CashbookCategory.INSTALLMENT_COLLECTION,
                    debitAccount = if (paymentMethod == PaymentMethod.BANK_TRANSFER) "Bank Account" else "Cash Register",
                    creditAccount = "Installment Receivables",
                    amount = totalCashIn,
                    paymentMethod = paymentMethod,
                    referenceId = receiptNo,
                    description = "Installment payment ${contract.invoiceNumber} - ${contract.customerName}",
                    createdBy = actor?.fullName ?: "Recovery Staff"
                )
            )
            logAudit(actor, "INSTALLMENT_PAYMENT", "Installments", "Receipt $receiptNo: $totalCashIn from ${contract.customerName}")
            savedPayment
        }
    }

    suspend fun recordExpense(
        category: ExpenseCategory,
        amount: Double,
        description: String,
        paymentMethod: PaymentMethod,
        dateMillis: Long,
        actor: UserAccountEntity?
    ): Result<Long> = runCatching {
        require(amount > 0) { "Expense amount must be positive." }
        db.withTransaction {
            val id = accountingDao.insertExpense(
                ExpenseEntity(
                    category = category,
                    amount = amount,
                    description = description.ifBlank { category.label },
                    paymentMethod = paymentMethod,
                    expenseDate = dateMillis,
                    recordedBy = actor?.fullName ?: "Accountant"
                )
            )
            accountingDao.insertCashbook(
                CashbookEntryEntity(
                    entryDate = dateMillis,
                    type = CashbookType.CASH_OUT,
                    category = CashbookCategory.EXPENSE,
                    debitAccount = "Operating Expense (${category.label})",
                    creditAccount = if (paymentMethod == PaymentMethod.BANK_TRANSFER) "Bank Account" else "Cash Register",
                    amount = amount,
                    paymentMethod = paymentMethod,
                    referenceId = "EXP-$id",
                    description = "${category.label}: $description",
                    createdBy = actor?.fullName ?: "Accountant"
                )
            )
            logAudit(actor, "RECORD_EXPENSE", "Expenses", "${category.label} $amount")
            id
        }
    }

    suspend fun recordCashbookManual(
        type: CashbookType,
        category: CashbookCategory,
        amount: Double,
        paymentMethod: PaymentMethod,
        description: String,
        actor: UserAccountEntity?
    ): Result<Long> = runCatching {
        require(amount > 0) { "Amount must be greater than zero." }
        val (debit, credit) = when (category) {
            CashbookCategory.BANK_DEPOSIT -> "Bank Account" to "Cash Register"
            CashbookCategory.BANK_WITHDRAWAL -> "Cash Register" to "Bank Account"
            CashbookCategory.OPENING_BALANCE -> "Cash Register" to "Owner Capital"
            else -> if (type == CashbookType.CASH_IN) "Cash Register" to "Cash Adjustment Equity" else "Cash Adjustment Expense" to "Cash Register"
        }
        val id = accountingDao.insertCashbook(
            CashbookEntryEntity(
                type = type,
                category = category,
                debitAccount = debit,
                creditAccount = credit,
                amount = amount,
                paymentMethod = paymentMethod,
                description = description.ifBlank { category.label },
                createdBy = actor?.fullName ?: "Accountant"
            )
        )
        logAudit(actor, "CASHBOOK_ENTRY", "Cashbook", "${category.label}: $amount")
        id
    }

    suspend fun recordReturnOrWarranty(
        product: ProductEntity,
        invoiceNumber: String,
        customerName: String,
        claimType: ReturnClaimType,
        condition: ReturnCondition,
        quantity: Int,
        refundAmount: Double,
        notes: String,
        actor: UserAccountEntity?
    ): Result<Long> = runCatching {
        db.withTransaction {
            val status = when (claimType) {
                ReturnClaimType.REPAIR, ReturnClaimType.WARRANTY_CLAIM -> ClaimStatus.IN_REPAIR
                else -> if (refundAmount > 0) ClaimStatus.REFUNDED else ClaimStatus.RESOLVED
            }
            val id = returnDao.insert(
                ReturnWarrantyEntity(
                    invoiceNumber = invoiceNumber,
                    productId = product.id,
                    productName = product.name,
                    serialOrImei = product.serialOrImei,
                    customerName = customerName,
                    claimType = claimType,
                    condition = condition,
                    quantity = quantity,
                    refundAmount = refundAmount,
                    repairNotes = notes,
                    status = status,
                    handledBy = actor?.fullName ?: "Staff"
                )
            )
            if (claimType == ReturnClaimType.CASH_RETURN || claimType == ReturnClaimType.INSTALLMENT_RETURN || claimType == ReturnClaimType.EXCHANGE) {
                if (condition == ReturnCondition.RESELLABLE) {
                    productDao.adjustStock(product.id, quantity)
                    stockDao.insert(
                        StockAdjustmentEntity(
                            productId = product.id,
                            productName = product.name,
                            type = StockAdjustmentType.RETURN_RESELLABLE,
                            quantityDelta = quantity,
                            reason = "${claimType.label} ($invoiceNumber)",
                            createdBy = actor?.fullName ?: "Staff"
                        )
                    )
                } else {
                    stockDao.insert(
                        StockAdjustmentEntity(
                            productId = product.id,
                            productName = product.name,
                            type = StockAdjustmentType.DAMAGED,
                            quantityDelta = 0,
                            reason = "Damaged return ($invoiceNumber): $notes",
                            createdBy = actor?.fullName ?: "Staff"
                        )
                    )
                }
            }
            if (refundAmount > 0) {
                accountingDao.insertCashbook(
                    CashbookEntryEntity(
                        type = CashbookType.CASH_OUT,
                        category = CashbookCategory.REFUND,
                        debitAccount = "Sales Returns & Allowances",
                        creditAccount = "Cash Register",
                        amount = refundAmount,
                        paymentMethod = PaymentMethod.CASH,
                        referenceId = invoiceNumber,
                        description = "Refund for ${product.name} ($customerName)",
                        createdBy = actor?.fullName ?: "Staff"
                    )
                )
            }
            logAudit(actor, "RETURN_WARRANTY", "Returns", "${claimType.label} - ${product.name}")
            id
        }
    }

    suspend fun updateReturnClaimStatus(claim: ReturnWarrantyEntity, newStatus: ClaimStatus, actor: UserAccountEntity?) {
        returnDao.update(claim.copy(status = newStatus, syncStatus = SyncStatus.PENDING_SYNC))
        logAudit(actor, "UPDATE_CLAIM", "Returns", "${claim.productName} -> ${newStatus.label}")
    }

    suspend fun updateOwnerPin(owner: UserAccountEntity, newPin: String): Result<Unit> = runCatching {
        require(newPin.length in 4..8 && newPin.all { it.isDigit() }) { "PIN must be 4 to 8 digits." }
        val salt = SecurityUtils.generateSalt()
        adminDao.updateUser(
            owner.copy(
                pinHash = SecurityUtils.hashPin(newPin, salt),
                salt = salt,
                isActive = true
            )
        )
        logAudit(owner, "UPDATE_PIN", "Security", "Updated Shop Owner login PIN")
    }

    suspend fun getSaleItems(saleId: Long): List<SaleItemEntity> = saleDao.getSaleItems(saleId)

    suspend fun getSchedulesForContract(contractId: Long): List<InstallmentScheduleEntity> =
        installmentDao.getSchedulesForContract(contractId)

    suspend fun loadSampleElectronicsCatalog(actor: UserAccountEntity?): Result<Int> = runCatching {
        val existing = productDao.getAllOnce()
        if (existing.isNotEmpty()) return@runCatching 0
        val supplierId = supplierDao.insert(
            SupplierEntity(
                name = "Metro Electronics Distributors",
                contactPerson = "Tariq Mahmood",
                phone = "+92 321 4455667",
                email = "orders@metrodist.pk",
                address = "Hall Road, Lahore"
            )
        )
        val samples = listOf(
            ProductEntity(
                name = "Galaxy A55 5G",
                category = ProductCategory.MOBILE_PHONES,
                brand = "Samsung",
                modelNumber = "SM-A556E",
                barcode = "8806095512345",
                serialOrImei = "356982110442198",
                variations = "Awesome Navy / 8GB / 256GB",
                purchasePrice = 112000.0,
                wholesalePrice = 118000.0,
                retailPrice = 125000.0,
                installmentPrice = 148000.0,
                stockQty = 12,
                minStockAlert = 3,
                warrantyMonths = 12,
                supplierName = "Metro Electronics Distributors",
                description = "Super AMOLED 120Hz display, 50MP OIS camera, 5000mAh."
            ),
            ProductEntity(
                name = "CD 70 Dream Motorcycle",
                category = ProductCategory.MOTORCYCLES,
                brand = "Honda",
                modelNumber = "CD70-2026",
                barcode = "8964001200701",
                serialOrImei = "ENG-99812044",
                variations = "Red / 70cc / Euro-II",
                purchasePrice = 148000.0,
                wholesalePrice = 152000.0,
                retailPrice = 157900.0,
                installmentPrice = 192000.0,
                stockQty = 5,
                minStockAlert = 2,
                warrantyMonths = 24,
                supplierName = "Metro Electronics Distributors",
                description = "Fuel efficient 4-stroke OHC engine with 2-year engine warranty."
            ),
            ProductEntity(
                name = "55-Inch 4K QLED Smart TV",
                category = ProductCategory.LED_TVS,
                brand = "TCL",
                modelNumber = "55C655",
                barcode = "6921732899012",
                serialOrImei = "TCL-55Q-88210",
                variations = "55\" / 4K HDR10+ / Google TV",
                purchasePrice = 132000.0,
                wholesalePrice = 140000.0,
                retailPrice = 149000.0,
                installmentPrice = 178000.0,
                stockQty = 6,
                minStockAlert = 2,
                warrantyMonths = 24,
                supplierName = "Metro Electronics Distributors"
            ),
            ProductEntity(
                name = "Inverter Refrigerator 16 Cu.Ft",
                category = ProductCategory.REFRIGERATORS,
                brand = "Haier",
                modelNumber = "HRF-438IDB",
                barcode = "6930411200438",
                serialOrImei = "HRF-2026-4412",
                variations = "Mirror Black / Twin Inverter",
                purchasePrice = 118000.0,
                wholesalePrice = 126000.0,
                retailPrice = 135000.0,
                installmentPrice = 160000.0,
                stockQty = 4,
                minStockAlert = 2,
                warrantyMonths = 120,
                supplierName = "Metro Electronics Distributors"
            ),
            ProductEntity(
                name = "T3 DC Inverter Split AC 1.5 Ton",
                category = ProductCategory.AIR_CONDITIONERS,
                brand = "Gree",
                modelNumber = "GS-18PITH11",
                barcode = "6951245800181",
                serialOrImei = "GRE-18T3-7710",
                variations = "White / 1.5 Ton / Heat & Cool",
                purchasePrice = 145000.0,
                wholesalePrice = 154000.0,
                retailPrice = 165000.0,
                installmentPrice = 195000.0,
                stockQty = 2,
                minStockAlert = 3,
                warrantyMonths = 60,
                supplierName = "Metro Electronics Distributors"
            ),
            ProductEntity(
                name = "Hybrid Solar Inverter 6kW",
                category = ProductCategory.SOLAR_SYSTEMS,
                brand = "Inverex",
                modelNumber = "Nitrox-6KW-IP65",
                barcode = "8964009911600",
                serialOrImei = "NVX-6000-1129",
                variations = "6kW / Dual MPPT / IP65",
                purchasePrice = 245000.0,
                wholesalePrice = 258000.0,
                retailPrice = 275000.0,
                installmentPrice = 320000.0,
                stockQty = 3,
                minStockAlert = 2,
                warrantyMonths = 60,
                supplierName = "Metro Electronics Distributors"
            )
        )
        samples.forEach { productDao.insert(it) }
        accountingDao.insertCashbook(
            CashbookEntryEntity(
                type = CashbookType.CASH_IN,
                category = CashbookCategory.OPENING_BALANCE,
                debitAccount = "Cash Register",
                creditAccount = "Owner Capital",
                amount = 500000.0,
                description = "Initial store cash register float",
                createdBy = actor?.fullName ?: "Owner"
            )
        )
        logAudit(actor, "LOAD_CATALOG", "Settings", "Loaded ${samples.size} sample electronics items (Supplier #$supplierId)")
        samples.size
    }
}
