package com.example.admin

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.util.SecurityUtils
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

enum class ShopSubscriptionPlan(
    val labelEn: String,
    val labelUr: String
) {
    MONTHLY("Monthly (1 Month)", "ماہانہ (1 ماہ)"),
    SIX_MONTHS("6 Months", "6 ماہ"),
    TWELVE_MONTHS("12 Months (1 Year)", "12 ماہ (1 سال)"),
    LIFETIME("Lifetime", "لائف ٹائم");

    fun calculateExpiryMillis(startMillis: Long): Long {
        if (this == LIFETIME) return 0L
        val cal = Calendar.getInstance().apply { timeInMillis = startMillis }
        when (this) {
            MONTHLY -> cal.add(Calendar.MONTH, 1)
            SIX_MONTHS -> cal.add(Calendar.MONTH, 6)
            TWELVE_MONTHS -> cal.add(Calendar.YEAR, 1)
            LIFETIME -> Unit
        }
        return cal.timeInMillis
    }

    companion object {
        fun fromRaw(raw: String?): ShopSubscriptionPlan =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: LIFETIME
    }
}

enum class SubscriptionAlertState {
    ACTIVE,
    EXPIRING_SOON,
    EXPIRED,
    LIFETIME
}

data class ShopSubscriptionInfo(
    val plan: ShopSubscriptionPlan,
    val state: SubscriptionAlertState,
    val startedAt: Long,
    val expiresAt: Long,
    val daysRemaining: Long?
) {
    val shouldWarnBeforeExpiry: Boolean get() = state == SubscriptionAlertState.EXPIRING_SOON
    val isExpired: Boolean get() = state == SubscriptionAlertState.EXPIRED
}

@Entity(tableName = "admin_credentials")
data class AdminCredentialEntity(
    @PrimaryKey val id: Int = 1,
    val adminEmail: String,
    val passwordSalt: String,
    val passwordHash: String,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "shop_accounts",
    indices = [Index(value = ["loginEmail"], unique = true)]
)
data class ShopAccountEntity(
    @PrimaryKey val shopId: String = SecurityUtils.newUuid(),
    val shopName: String,
    val ownerName: String,
    val ownerPhone: String = "",
    val loginEmail: String,
    val passwordSalt: String,
    val passwordHash: String,
    val currencySymbol: String = "Rs.",
    val dbName: String = "electropos_shop_${SecurityUtils.newUuid().take(12)}.db",
    val isActive: Boolean = true,
    val subscriptionPlan: String = ShopSubscriptionPlan.LIFETIME.name,
    val planStartedAt: Long = System.currentTimeMillis(),
    val planExpiresAt: Long = 0L,
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

fun ShopAccountEntity.evaluateSubscription(nowMillis: Long = System.currentTimeMillis()): ShopSubscriptionInfo {
    val plan = ShopSubscriptionPlan.fromRaw(subscriptionPlan)
    if (plan == ShopSubscriptionPlan.LIFETIME || planExpiresAt <= 0L) {
        return ShopSubscriptionInfo(
            plan = ShopSubscriptionPlan.LIFETIME,
            state = SubscriptionAlertState.LIFETIME,
            startedAt = planStartedAt,
            expiresAt = 0L,
            daysRemaining = null
        )
    }
    val remainingMillis = planExpiresAt - nowMillis
    if (remainingMillis <= 0L) {
        return ShopSubscriptionInfo(
            plan = plan,
            state = SubscriptionAlertState.EXPIRED,
            startedAt = planStartedAt,
            expiresAt = planExpiresAt,
            daysRemaining = 0L
        )
    }
    val dayMs = 86_400_000L
    val daysLeft = ((remainingMillis + dayMs - 1L) / dayMs).coerceAtLeast(1L)
    val state = if (remainingMillis <= 3L * dayMs) {
        SubscriptionAlertState.EXPIRING_SOON
    } else {
        SubscriptionAlertState.ACTIVE
    }
    return ShopSubscriptionInfo(
        plan = plan,
        state = state,
        startedAt = planStartedAt,
        expiresAt = planExpiresAt,
        daysRemaining = daysLeft
    )
}

data class ShopLiveStats(
    val productsCount: Int = 0,
    val salesCount: Int = 0,
    val activeContractsCount: Int = 0,
    val totalSalesAmount: Double = 0.0
)

@Dao
interface AdminVaultDao {
    @Query("SELECT * FROM admin_credentials WHERE id = 1 LIMIT 1")
    fun observeAdmin(): Flow<AdminCredentialEntity?>

    @Query("SELECT * FROM admin_credentials WHERE id = 1 LIMIT 1")
    suspend fun getAdminOnce(): AdminCredentialEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAdmin(admin: AdminCredentialEntity)

    @Query("SELECT * FROM shop_accounts ORDER BY createdAt DESC")
    fun observeShops(): Flow<List<ShopAccountEntity>>

    @Query("SELECT * FROM shop_accounts ORDER BY createdAt DESC")
    suspend fun getShopsOnce(): List<ShopAccountEntity>

    @Query("SELECT * FROM shop_accounts WHERE LOWER(loginEmail) = LOWER(:email) LIMIT 1")
    suspend fun findShopByEmail(email: String): ShopAccountEntity?

    @Query("SELECT * FROM shop_accounts WHERE shopId = :shopId LIMIT 1")
    suspend fun getShopById(shopId: String): ShopAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertShop(shop: ShopAccountEntity)

    @Update
    suspend fun updateShop(shop: ShopAccountEntity)

    @Delete
    suspend fun deleteShop(shop: ShopAccountEntity)
}

@Database(
    entities = [
        AdminCredentialEntity::class,
        ShopAccountEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class AdminVaultDatabase : RoomDatabase() {
    abstract fun adminVaultDao(): AdminVaultDao

    companion object {
        @Volatile
        private var INSTANCE: AdminVaultDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE shop_accounts ADD COLUMN subscriptionPlan TEXT NOT NULL DEFAULT 'LIFETIME'")
                db.execSQL("ALTER TABLE shop_accounts ADD COLUMN planStartedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE shop_accounts ADD COLUMN planExpiresAt INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): AdminVaultDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AdminVaultDatabase::class.java,
                    "electropos_admin_vault.db"
                ).addMigrations(MIGRATION_1_2).build().also { INSTANCE = it }
            }
        }
    }
}
