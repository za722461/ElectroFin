package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.admin.*
import com.example.data.local.*
import com.example.data.preferences.AppLanguage
import com.example.data.repository.CartItem
import com.example.data.repository.InstallmentPlanInput
import com.example.data.repository.PosRepository
import com.example.ui.DashboardPeriod
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.ReportType
import com.example.util.SecurityUtils
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ElectroPosBusinessLogicTest {

    private lateinit var db: ElectroPosDatabase
    private lateinit var repo: PosRepository

    @Before
    fun setup() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, ElectroPosDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = PosRepository(db)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun `pin hashing verifies valid pin and rejects wrong pin`() {
        val salt = SecurityUtils.generateSalt()
        val hash = SecurityUtils.hashPin("1234", salt)
        assertTrue(SecurityUtils.verifyPin("1234", salt, hash))
        assertFalse(SecurityUtils.verifyPin("9999", salt, hash))
    }

    @Test
    fun `cash sale deducts stock calculates profit and posts cashbook`() = runTest {
        val productId = repo.saveProduct(
            ProductEntity(
                name = "Smart TV 55",
                category = ProductCategory.LED_TVS,
                brand = "TCL",
                modelNumber = "55C655",
                purchasePrice = 100000.0,
                wholesalePrice = 110000.0,
                retailPrice = 120000.0,
                installmentPrice = 140000.0,
                stockQty = 5
            ),
            null
        ).getOrThrow()

        val product = db.productDao().getById(productId)!!
        val (sale, items) = repo.completeCashSale(
            cart = listOf(CartItem(product, quantity = 2, customUnitPrice = 120000.0)),
            customer = null,
            customerName = "Ali Raza",
            customerPhone = "03001234567",
            discountAmount = 5000.0,
            paidAmount = 235000.0,
            paymentMethod = PaymentMethod.CASH,
            actor = null
        ).getOrThrow()

        assertEquals(235000.0, sale.grandTotal, 0.01)
        assertEquals(35000.0, sale.profitAmount, 0.01)
        assertEquals(1, items.size)

        val updated = db.productDao().getById(productId)!!
        assertEquals(3, updated.stockQty)

        val cashbook = repo.cashbookEntries.first()
        assertEquals(235000.0, cashbook.filter { it.type == CashbookType.CASH_IN }.sumOf { it.amount }, 0.01)
    }

    @Test
    fun `installment plan generates exact schedule and records only down payment as cash received`() = runTest {
        val productId = repo.saveProduct(
            ProductEntity(
                name = "Galaxy Phone",
                category = ProductCategory.MOBILE_PHONES,
                brand = "Samsung",
                modelNumber = "A55",
                serialOrImei = "356982110442999",
                purchasePrice = 85000.0,
                wholesalePrice = 95000.0,
                retailPrice = 100000.0,
                installmentPrice = 120000.0,
                stockQty = 4
            ),
            null
        ).getOrThrow()

        val product = db.productDao().getById(productId)!!
        val (contract, schedules) = repo.createInstallmentSale(
            InstallmentPlanInput(
                customerName = "Usman Tariq",
                fatherName = "Tariq Khan",
                cnic = "35202-1234567-1",
                mobile = "03001112223",
                whatsapp = "03001112223",
                address = "Model Town",
                city = "Lahore",
                guarantorName = "Bilal",
                guarantorCnic = "35202-7654321-1",
                guarantorPhone = "03009998887",
                guarantorAddress = "Johar Town",
                product = product,
                installmentSalePrice = 120000.0,
                specialDiscount = 0.0,
                downPayment = 30000.0,
                advancePayment = 0.0,
                numberOfInstallments = 9,
                frequency = InstallmentFrequency.MONTHLY,
                startDateMillis = System.currentTimeMillis(),
                firstDueDateMillis = System.currentTimeMillis() + 86_400_000L * 30
            ),
            null
        ).getOrThrow()

        assertEquals(90000.0, contract.remainingAmount, 0.01)
        assertEquals(10000.0, contract.installmentAmount, 0.01)
        assertEquals(9, schedules.size)
        assertEquals(90000.0, schedules.sumOf { it.dueAmount }, 0.01)

        // Cashbook must reflect only Rs. 30,000 down payment, NOT Rs. 120,000
        val cashIn = repo.cashbookEntries.first().filter { it.type == CashbookType.CASH_IN }.sumOf { it.amount }
        assertEquals(30000.0, cashIn, 0.01)

        // Collect Rs. 15,000 partial+advance payment (pays #1 completely and Rs. 5,000 of #2)
        repo.collectInstallmentPayment(contract, 15000.0, 0.0, PaymentMethod.CASH, "EMI 1 + partial 2", null).getOrThrow()
        val refreshedSchedules = repo.getSchedulesForContract(contract.id)
        assertEquals(ScheduleStatus.PAID, refreshedSchedules[0].status)
        assertEquals(ScheduleStatus.PARTIAL, refreshedSchedules[1].status)
        assertEquals(5000.0, refreshedSchedules[1].paidAmount, 0.01)
    }

    @Test
    fun `installment sale requires customer core fields and allows optional guarantor and custom schedule`() = runTest {
        val productId = repo.saveProduct(
            ProductEntity(
                name = "Inverter AC 1.5T",
                category = ProductCategory.AIR_CONDITIONERS,
                brand = "Gree",
                modelNumber = "GS-18",
                purchasePrice = 140000.0,
                wholesalePrice = 150000.0,
                retailPrice = 160000.0,
                installmentPrice = 180000.0,
                stockQty = 3
            ),
            null
        ).getOrThrow()
        val product = db.productDao().getById(productId)!!

        // Missing CNIC/address should fail
        val missingCore = repo.createInstallmentSale(
            InstallmentPlanInput(
                customerName = "Zainab",
                fatherName = "Ahmed",
                cnic = "",
                mobile = "03001231231",
                address = "",
                product = product,
                installmentSalePrice = 180000.0,
                numberOfInstallments = 4,
                startDateMillis = 1_700_000_000_000L,
                firstDueDateMillis = 1_700_000_000_000L + 15 * 86_400_000L
            ),
            null
        )
        assertTrue(missingCore.isFailure)

        // All 5 core customer fields filled; guarantor & photos omitted; custom 15-day interval & custom EMI Rs 50,000
        val (contract, schedules) = repo.createInstallmentSale(
            InstallmentPlanInput(
                customerName = "Zainab",
                fatherName = "Ahmed",
                cnic = "35201-9988776-2",
                mobile = "03001231231",
                address = "DHA Phase 5",
                product = product,
                installmentSalePrice = 180000.0,
                downPayment = 0.0,
                numberOfInstallments = 4,
                customIntervalDays = 15,
                customInstallmentAmount = 50000.0,
                startDateMillis = 1_700_000_000_000L,
                firstDueDateMillis = 1_700_000_000_000L + 15 * 86_400_000L
            ),
            null
        ).getOrThrow()

        assertEquals("", contract.guarantorName)
        assertEquals(180000.0, contract.remainingAmount, 0.01)
        assertEquals(4, schedules.size)
        assertEquals(50000.0, schedules[0].dueAmount, 0.01)
        assertEquals(50000.0, schedules[1].dueAmount, 0.01)
        assertEquals(50000.0, schedules[2].dueAmount, 0.01)
        assertEquals(30000.0, schedules[3].dueAmount, 0.01)
    }

    @Test
    fun `cash sale requires customer name and mobile and saves customer`() = runTest {
        val productId = repo.saveProduct(
            ProductEntity(
                name = "Smart Fan",
                category = ProductCategory.FANS,
                brand = "Pak",
                modelNumber = "PF-1",
                purchasePrice = 8000.0,
                wholesalePrice = 9000.0,
                retailPrice = 10000.0,
                installmentPrice = 12000.0,
                stockQty = 5
            ),
            null
        ).getOrThrow()
        val product = db.productDao().getById(productId)!!

        val missingCust = repo.completeCashSale(
            cart = listOf(CartItem(product, 1, 10000.0)),
            customer = null,
            customerName = "",
            customerPhone = "",
            discountAmount = 0.0,
            paidAmount = 10000.0,
            paymentMethod = PaymentMethod.CASH,
            actor = null
        )
        assertTrue(missingCust.isFailure)

        val (sale, _) = repo.completeCashSale(
            cart = listOf(CartItem(product, 1, 10000.0)),
            customer = null,
            customerName = "Hamza Ali",
            customerPhone = "03119998877",
            discountAmount = 0.0,
            paidAmount = 10000.0,
            paymentMethod = PaymentMethod.CASH,
            actor = null
        ).getOrThrow()

        assertNotNull(sale.customerId)
        val savedCustomers = repo.customers.first()
        assertTrue(savedCustomers.any { it.name == "Hamza Ali" && it.mobile == "03119998877" })
    }

    @Test
    fun `mobile phone requires IMEI and bike records custom engine chassis docs`() = runTest {
        val phoneId = repo.saveProduct(
            ProductEntity(
                name = "iPhone 15",
                category = ProductCategory.MOBILE_PHONES,
                brand = "Apple",
                modelNumber = "A3090",
                serialOrImei = "",
                purchasePrice = 250000.0,
                wholesalePrice = 265000.0,
                retailPrice = 280000.0,
                installmentPrice = 320000.0,
                stockQty = 2
            ),
            null
        ).getOrThrow()
        val phone = db.productDao().getById(phoneId)!!

        // Cash sale of Mobile Phone without IMEI must fail
        val noImeiCash = repo.completeCashSale(
            cart = listOf(CartItem(phone, 1, 280000.0)),
            customer = null,
            customerName = "Bilal",
            customerPhone = "03005556677",
            discountAmount = 0.0,
            paidAmount = 280000.0,
            paymentMethod = PaymentMethod.CASH,
            actor = null,
            itemSerialOverrides = emptyMap()
        )
        assertTrue(noImeiCash.isFailure)

        // Cash sale with entered IMEI succeeds and stores IMEI on sale item
        val (_, cashItems) = repo.completeCashSale(
            cart = listOf(CartItem(phone, 1, 280000.0)),
            customer = null,
            customerName = "Bilal",
            customerPhone = "03005556677",
            discountAmount = 0.0,
            paidAmount = 280000.0,
            paymentMethod = PaymentMethod.CASH,
            actor = null,
            itemSerialOverrides = mapOf(phone.id to "IMEI: 356982110442198")
        ).getOrThrow()
        assertEquals("IMEI: 356982110442198", cashItems.first().modelOrImei)

        val bikeId = repo.saveProduct(
            ProductEntity(
                name = "CG 125",
                category = ProductCategory.MOTORCYCLES,
                brand = "Honda",
                modelNumber = "CG125-2026",
                purchasePrice = 220000.0,
                wholesalePrice = 230000.0,
                retailPrice = 234900.0,
                installmentPrice = 275000.0,
                stockQty = 2
            ),
            null
        ).getOrThrow()
        val bike = db.productDao().getById(bikeId)!!

        val bikeDocs = "Eng: E-1122 | Chs: C-3344 | Docs: Original Invoice / File, Smart Card / Reg Book"
        val (bikeContract, _) = repo.createInstallmentSale(
            InstallmentPlanInput(
                customerName = "Kashif",
                fatherName = "Akram",
                cnic = "35202-1122334-5",
                mobile = "03214445566",
                address = "Gulberg III",
                product = bike,
                installmentSalePrice = 275000.0,
                downPayment = 50000.0,
                numberOfInstallments = 10,
                productSerialOrImeiOverride = bikeDocs,
                startDateMillis = System.currentTimeMillis(),
                firstDueDateMillis = System.currentTimeMillis() + 30L * 86_400_000L
            ),
            null
        ).getOrThrow()
        assertEquals(bikeDocs, bikeContract.productSerialOrImei)
    }

    @Test
    fun `database seeds only Shop Owner account`() = runTest {
        db.ensureDefaultUsersSeeded()
        val users = db.securityAdminDao().getUsersOnce()
        assertEquals(1, users.size)
        assertEquals(UserRole.SHOP_OWNER, users.first().role)
        assertEquals("owner", users.first().username)
    }

    @Test
    fun `bilingual English and Urdu strings and enum translations return expected values`() {
        val en = stringsFor(AppLanguage.ENGLISH)
        val ur = stringsFor(AppLanguage.URDU)

        assertEquals("en", AppLanguage.ENGLISH.code)
        assertEquals("ur", AppLanguage.URDU.code)
        assertEquals("اردو", AppLanguage.URDU.displayName)

        assertNotEquals(en.navDashboard, ur.navDashboard)
        assertNotEquals(en.navPos, ur.navPos)
        assertNotEquals(en.categoryLabel(ProductCategory.MOBILE_PHONES), ur.categoryLabel(ProductCategory.MOBILE_PHONES))
        assertNotEquals(en.periodLabel(DashboardPeriod.DAILY), ur.periodLabel(DashboardPeriod.DAILY))
        assertNotEquals(en.reportTitle(ReportType.PROFIT_LOSS), ur.reportTitle(ReportType.PROFIT_LOSS))
        assertNotEquals(en.titleAiAssistant, ur.titleAiAssistant)
        assertNotEquals(en.aiAssistantBtn, ur.aiAssistantBtn)
        assertNotEquals(en.adminPanelTitle, ur.adminPanelTitle)
        assertNotEquals(en.adminOpenShopBtn, ur.adminOpenShopBtn)
        assertNotEquals(en.portalLoginTitle, ur.portalLoginTitle)
        assertTrue(ur.navDashboard.isNotBlank() && ur.sell.isNotBlank() && ur.confirmAndGenerateAgreement.isNotBlank() && ur.titleAiAssistant.isNotBlank() && ur.adminPanelTitle.isNotBlank())
    }

    @Test
    fun `password hashing uses PBKDF2 and verifies valid vs wrong passwords`() {
        val salt = SecurityUtils.generateSalt()
        val hash = SecurityUtils.hashPassword("ShopSecret#99", salt)
        assertTrue(hash.startsWith("v2$") || hash.startsWith("v1$"))
        assertTrue(SecurityUtils.verifyPassword("ShopSecret#99", salt, hash))
        assertFalse(SecurityUtils.verifyPassword("WrongPassword", salt, hash))
        assertFalse(SecurityUtils.verifyPassword("", salt, hash))
    }

    @Test
    fun `shop key codec roundtrips valid token and rejects tampered token`() {
        val salt = SecurityUtils.generateSalt()
        val hash = SecurityUtils.hashPassword("Pass1234", salt)
        val original = ShopAccountEntity(
            shopId = "shop_lahore_01",
            shopName = "Lahore Mobile Center",
            ownerName = "Bilal Ahmed",
            ownerPhone = "03001234567",
            loginEmail = "lahore.shop@gmail.com",
            passwordSalt = salt,
            passwordHash = hash,
            currencySymbol = "Rs.",
            isActive = true,
            notes = "Main branch"
        )
        val token = ShopKeyCodec.encode(original)
        assertTrue(token.startsWith("EPOS1:"))
        val decoded = ShopKeyCodec.decode(token)
        assertNotNull(decoded)
        assertEquals(original.shopId, decoded!!.shopId)
        assertEquals(original.shopName, decoded.shopName)
        assertEquals(original.loginEmail, decoded.loginEmail)
        assertTrue(SecurityUtils.verifyPassword("Pass1234", decoded.passwordSalt, decoded.passwordHash))

        val tampered = token.dropLast(1) + if (token.last() == 'a') 'b' else 'a'
        assertNull(ShopKeyCodec.decode(tampered))
    }

    @Test
    fun `admin vault enforces exact shop gmail password and active status`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val vault = Room.inMemoryDatabaseBuilder(context, AdminVaultDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = vault.adminVaultDao()
            val salt = SecurityUtils.generateSalt()
            val activeShop = ShopAccountEntity(
                shopId = "s_active",
                shopName = "Active Shop",
                ownerName = "Usman",
                loginEmail = "active.shop@gmail.com",
                passwordSalt = salt,
                passwordHash = SecurityUtils.hashPassword("Open1234", salt),
                isActive = true
            )
            val suspendedShop = ShopAccountEntity(
                shopId = "s_suspended",
                shopName = "Suspended Shop",
                ownerName = "Tariq",
                loginEmail = "suspended.shop@gmail.com",
                passwordSalt = salt,
                passwordHash = SecurityUtils.hashPassword("Open1234", salt),
                isActive = false
            )
            dao.upsertShop(activeShop)
            dao.upsertShop(suspendedShop)

            val found = dao.findShopByEmail("ACTIVE.SHOP@gmail.com")
            assertNotNull(found)
            assertTrue(found!!.isActive)
            assertTrue(SecurityUtils.verifyPassword("Open1234", found.passwordSalt, found.passwordHash))
            assertFalse(SecurityUtils.verifyPassword("wrong", found.passwordSalt, found.passwordHash))

            val foundSuspended = dao.findShopByEmail("suspended.shop@gmail.com")
            assertNotNull(foundSuspended)
            assertFalse(foundSuspended!!.isActive)
        } finally {
            vault.close()
        }
    }

    @Test
    fun `per-shop databases isolate products across shops`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbAName = "test_isolation_alpha.db"
        val dbBName = "test_isolation_beta.db"
        ElectroPosDatabase.closeAndDeleteShopDatabase(context, dbAName)
        ElectroPosDatabase.closeAndDeleteShopDatabase(context, dbBName)

        val dbA = ElectroPosDatabase.forShop(context, dbAName)
        val dbB = ElectroPosDatabase.forShop(context, dbBName)
        try {
            PosRepository(dbA).saveProduct(
                ProductEntity(
                    name = "Shop A Exclusive TV",
                    category = ProductCategory.LED_TVS,
                    brand = "Sony",
                    modelNumber = "X90",
                    purchasePrice = 150000.0,
                    wholesalePrice = 160000.0,
                    retailPrice = 175000.0,
                    installmentPrice = 200000.0,
                    stockQty = 3
                ),
                null
            ).getOrThrow()

            assertEquals(1, dbA.productDao().getAllOnce().size)
            assertEquals(0, dbB.productDao().getAllOnce().size)
        } finally {
            ElectroPosDatabase.closeAndDeleteShopDatabase(context, dbAName)
            ElectroPosDatabase.closeAndDeleteShopDatabase(context, dbBName)
        }
    }
}
