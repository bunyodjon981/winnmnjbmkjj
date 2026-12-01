package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "reklamasiz_prefs")

data class AppSettings(
    val upstreamDns: String = "1.1.1.1",
    val blockAppAds: Boolean = true,
    val blockWebAds: Boolean = true,
    val blockTrackers: Boolean = true,
    val autoStartOnBoot: Boolean = true,
    val autoMonitorInternet: Boolean = true,
    val protectionDesired: Boolean = false
)

enum class DnsProvider(val ip: String, val title: String, val subtitle: String) {
    CLOUDFLARE("1.1.1.1", "Cloudflare DNS", "1.1.1.1 • Eng tezkor mahalliy yechim"),
    ADGUARD("94.140.14.14", "AdGuard DNS", "94.140.14.14 • Qo‘shimcha reklama filtri"),
    GOOGLE("8.8.8.8", "Google Public DNS", "8.8.8.8 • Barqaror global DNS"),
    QUAD9("9.9.9.9", "Quad9 Security", "9.9.9.9 • Zararli saytlardan himoya")
}

class SettingsRepository(private val context: Context) {

    private object Keys {
        val UPSTREAM_DNS = stringPreferencesKey("upstream_dns")
        val BLOCK_APP_ADS = booleanPreferencesKey("block_app_ads")
        val BLOCK_WEB_ADS = booleanPreferencesKey("block_web_ads")
        val BLOCK_TRACKERS = booleanPreferencesKey("block_trackers")
        val AUTO_START_ON_BOOT = booleanPreferencesKey("auto_start_on_boot")
        val AUTO_MONITOR_INTERNET = booleanPreferencesKey("auto_monitor_internet")
        val PROTECTION_DESIRED = booleanPreferencesKey("protection_desired")
    }

    val settingsFlow: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            upstreamDns = prefs[Keys.UPSTREAM_DNS] ?: "1.1.1.1",
            blockAppAds = prefs[Keys.BLOCK_APP_ADS] ?: true,
            blockWebAds = prefs[Keys.BLOCK_WEB_ADS] ?: true,
            blockTrackers = prefs[Keys.BLOCK_TRACKERS] ?: true,
            autoStartOnBoot = prefs[Keys.AUTO_START_ON_BOOT] ?: true,
            autoMonitorInternet = prefs[Keys.AUTO_MONITOR_INTERNET] ?: true,
            protectionDesired = prefs[Keys.PROTECTION_DESIRED] ?: false
        )
    }

    suspend fun setUpstreamDns(ip: String) {
        context.dataStore.edit { it[Keys.UPSTREAM_DNS] = ip }
    }

    suspend fun setBlockAppAds(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BLOCK_APP_ADS] = enabled }
    }

    suspend fun setBlockWebAds(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BLOCK_WEB_ADS] = enabled }
    }

    suspend fun setBlockTrackers(enabled: Boolean) {
        context.dataStore.edit { it[Keys.BLOCK_TRACKERS] = enabled }
    }

    suspend fun setAutoStartOnBoot(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_START_ON_BOOT] = enabled }
    }

    suspend fun setAutoMonitorInternet(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_MONITOR_INTERNET] = enabled }
    }

    suspend fun setProtectionDesired(desired: Boolean) {
        context.dataStore.edit { it[Keys.PROTECTION_DESIRED] = desired }
    }
}
