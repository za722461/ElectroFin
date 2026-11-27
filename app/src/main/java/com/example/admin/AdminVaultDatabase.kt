package com.example.admin

import android.content.Context
import android.util.Base64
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
import com.example.util.SecurityUtils
import kotlinx.coroutines.flow.Flow
import org.json.JSONObject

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
    val notes: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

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
    version = 1,
    exportSchema = false
)
abstract class AdminVaultDatabase : RoomDatabase() {
    abstract fun adminVaultDao(): AdminVaultDao

    companion object {
        @Volatile
        private var INSTANCE: AdminVaultDatabase? = null

        fun getInstance(context: Context): AdminVaultDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AdminVaultDatabase::class.java,
                    "electropos_admin_vault.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}

object ShopKeyCodec {
    private const val PREFIX = "EPOS1:"

    fun encode(shop: ShopAccountEntity): String {
        val json = JSONObject().apply {
            put("shopId", shop.shopId)
            put("shopName", shop.shopName)
            put("ownerName", shop.ownerName)
            put("ownerPhone", shop.ownerPhone)
            put("loginEmail", shop.loginEmail.trim().lowercase())
            put("passwordSalt", shop.passwordSalt)
            put("passwordHash", shop.passwordHash)
            put("currencySymbol", shop.currencySymbol)
            put("isActive", shop.isActive)
            put("notes", shop.notes)
            put("createdAt", shop.createdAt)
            put("updatedAt", shop.updatedAt)
        }.toString()
        val encoded = Base64.encodeToString(json.toByteArray(Charsets.UTF_8), Base64.URL_SAFE or Base64.NO_WRAP)
        val sig = SecurityUtils.sha256Short("electropos-key|$encoded", 8)
        return "$PREFIX$encoded.$sig"
    }

    fun decode(rawToken: String): ShopAccountEntity? {
        val trimmed = rawToken.trim()
        if (!trimmed.startsWith(PREFIX)) return null
        val body = trimmed.removePrefix(PREFIX)
        val dotIdx = body.lastIndexOf('.')
        if (dotIdx <= 0 || dotIdx >= body.length - 1) return null
        val encoded = body.substring(0, dotIdx)
        val sig = body.substring(dotIdx + 1)
        val expectedSig = SecurityUtils.sha256Short("electropos-key|$encoded", 8)
        if (!sig.equals(expectedSig, ignoreCase = true)) return null

        return runCatching {
            val jsonStr = String(Base64.decode(encoded, Base64.URL_SAFE), Charsets.UTF_8)
            val obj = JSONObject(jsonStr)
            val shopId = obj.getString("shopId").trim()
            val email = obj.getString("loginEmail").trim().lowercase()
            val salt = obj.getString("passwordSalt")
            val hash = obj.getString("passwordHash")
            if (shopId.isBlank() || email.isBlank() || salt.isBlank() || hash.isBlank()) return null
            val safeId = shopId.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24)
            ShopAccountEntity(
                shopId = shopId,
                shopName = obj.optString("shopName", "ElectroPOS Shop").ifBlank { "ElectroPOS Shop" },
                ownerName = obj.optString("ownerName", "Shop Owner"),
                ownerPhone = obj.optString("ownerPhone", ""),
                loginEmail = email,
                passwordSalt = salt,
                passwordHash = hash,
                currencySymbol = obj.optString("currencySymbol", "Rs.").ifBlank { "Rs." },
                dbName = "electropos_shop_$safeId.db",
                isActive = obj.optBoolean("isActive", true),
                notes = obj.optString("notes", ""),
                createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
            )
        }.getOrNull()
    }
}
