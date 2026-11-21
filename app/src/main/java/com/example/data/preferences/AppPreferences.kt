package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "electropos_settings")

enum class AppLanguage(val code: String, val displayName: String) {
    ENGLISH("en", "English"),
    URDU("ur", "اردو")
}

data class BusinessSettings(
    val businessName: String = "ElectroPOS Electronics",
    val businessTagline: String = "Mobiles, Appliances & Solar Solutions",
    val businessPhone: String = "+92 300 0000000",
    val businessAddress: String = "Main Electronics Market",
    val currencySymbol: String = "Rs.",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val printerPaperWidthMm: Int = 58,
    val printerMacAddress: String = "",
    val printerName: String = "No Printer Paired",
    val syncServerUrl: String = "",
    val syncAuthToken: String = "",
    val autoSyncEnabled: Boolean = true,
    val agreementTerms: String = DEFAULT_AGREEMENT_TERMS,
    val activeUserId: Long = -1L
) {
    companion object {
        const val DEFAULT_AGREEMENT_TERMS =
            "1. Ownership of the financed product remains with the Seller until all installments and late charges are paid in full.\n" +
                "2. Monthly/Weekly installments must be paid on or before the scheduled due date. Late payments incur the agreed daily late charge.\n" +
                "3. The Buyer agrees not to sell, pledge, or transfer the product before full settlement of the contract balance.\n" +
                "4. In case of two consecutive missed installments, the Guarantor is jointly and severally liable for immediate payment or return of the asset.\n" +
                "5. Manufacturer warranty applies strictly per brand policy; physical or liquid damage is excluded."
    }
}

class AppPreferences(private val context: Context) {
    private object Keys {
        val BUSINESS_NAME = stringPreferencesKey("business_name")
        val BUSINESS_TAGLINE = stringPreferencesKey("business_tagline")
        val BUSINESS_PHONE = stringPreferencesKey("business_phone")
        val BUSINESS_ADDRESS = stringPreferencesKey("business_address")
        val CURRENCY_SYMBOL = stringPreferencesKey("currency_symbol")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val PRINTER_WIDTH = intPreferencesKey("printer_width")
        val PRINTER_MAC = stringPreferencesKey("printer_mac")
        val PRINTER_NAME = stringPreferencesKey("printer_name")
        val SYNC_SERVER_URL = stringPreferencesKey("sync_server_url")
        val SYNC_AUTH_TOKEN = stringPreferencesKey("sync_auth_token")
        val AUTO_SYNC = booleanPreferencesKey("auto_sync")
        val AGREEMENT_TERMS = stringPreferencesKey("agreement_terms")
        val ACTIVE_USER_ID = longPreferencesKey("active_user_id")
    }

    val settingsFlow: Flow<BusinessSettings> = context.dataStore.data.map { prefs ->
        val themeStr = prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name
        val langStr = prefs[Keys.APP_LANGUAGE] ?: AppLanguage.ENGLISH.name
        BusinessSettings(
            businessName = prefs[Keys.BUSINESS_NAME] ?: "ElectroPOS Electronics",
            businessTagline = prefs[Keys.BUSINESS_TAGLINE] ?: "Mobiles, Appliances & Solar Solutions",
            businessPhone = prefs[Keys.BUSINESS_PHONE] ?: "+92 300 0000000",
            businessAddress = prefs[Keys.BUSINESS_ADDRESS] ?: "Main Electronics Market",
            currencySymbol = prefs[Keys.CURRENCY_SYMBOL] ?: "Rs.",
            themeMode = enumValues<ThemeMode>().firstOrNull { it.name == themeStr } ?: ThemeMode.SYSTEM,
            language = enumValues<AppLanguage>().firstOrNull { it.name == langStr } ?: AppLanguage.ENGLISH,
            printerPaperWidthMm = prefs[Keys.PRINTER_WIDTH] ?: 58,
            printerMacAddress = prefs[Keys.PRINTER_MAC] ?: "",
            printerName = prefs[Keys.PRINTER_NAME] ?: "No Printer Paired",
            syncServerUrl = prefs[Keys.SYNC_SERVER_URL] ?: "",
            syncAuthToken = prefs[Keys.SYNC_AUTH_TOKEN] ?: "",
            autoSyncEnabled = prefs[Keys.AUTO_SYNC] ?: true,
            agreementTerms = prefs[Keys.AGREEMENT_TERMS] ?: BusinessSettings.DEFAULT_AGREEMENT_TERMS,
            activeUserId = prefs[Keys.ACTIVE_USER_ID] ?: -1L
        )
    }

    suspend fun updateBusinessProfile(
        name: String,
        tagline: String,
        phone: String,
        address: String,
        currency: String,
        terms: String
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.BUSINESS_NAME] = name
            prefs[Keys.BUSINESS_TAGLINE] = tagline
            prefs[Keys.BUSINESS_PHONE] = phone
            prefs[Keys.BUSINESS_ADDRESS] = address
            prefs[Keys.CURRENCY_SYMBOL] = currency
            prefs[Keys.AGREEMENT_TERMS] = terms
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.APP_LANGUAGE] = language.name }
    }

    suspend fun setPrinterConfig(widthMm: Int, mac: String, name: String) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PRINTER_WIDTH] = widthMm
            prefs[Keys.PRINTER_MAC] = mac
            prefs[Keys.PRINTER_NAME] = name
        }
    }

    suspend fun setSyncConfig(serverUrl: String, authToken: String, autoSync: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SYNC_SERVER_URL] = serverUrl.trim()
            prefs[Keys.SYNC_AUTH_TOKEN] = authToken.trim()
            prefs[Keys.AUTO_SYNC] = autoSync
        }
    }

    suspend fun setActiveUserId(userId: Long) {
        context.dataStore.edit { it[Keys.ACTIVE_USER_ID] = userId }
    }
}
