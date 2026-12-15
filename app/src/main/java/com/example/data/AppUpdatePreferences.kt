package com.example.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.appUpdateDataStore by preferencesDataStore(name = "treinando_bem_updates")

data class AutoUpdateSettings(
    val autoUpdateEnabled: Boolean = true,
    val wifiOnlyUpdates: Boolean = false,
    val lastCheckedAtMillis: Long = 0L,
    val dismissedVersionCode: Int = 0,
    val dismissedReleaseTag: String = ""
)

class AppUpdatePreferences(context: Context) {

    private val appContext = context.applicationContext

    val settings: Flow<AutoUpdateSettings> = appContext.appUpdateDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(androidx.datastore.preferences.core.emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            AutoUpdateSettings(
                autoUpdateEnabled = prefs[KEY_AUTO_UPDATE] ?: true,
                wifiOnlyUpdates = prefs[KEY_WIFI_ONLY] ?: false,
                lastCheckedAtMillis = prefs[KEY_LAST_CHECKED] ?: 0L,
                dismissedVersionCode = (prefs[KEY_DISMISSED_VERSION] ?: 0L).toInt(),
                dismissedReleaseTag = prefs[KEY_DISMISSED_RELEASE_TAG] ?: ""
            )
        }

    suspend fun setAutoUpdateEnabled(enabled: Boolean) {
        appContext.appUpdateDataStore.edit { prefs ->
            prefs[KEY_AUTO_UPDATE] = enabled
        }
    }

    suspend fun setWifiOnlyUpdates(wifiOnly: Boolean) {
        appContext.appUpdateDataStore.edit { prefs ->
            prefs[KEY_WIFI_ONLY] = wifiOnly
        }
    }

    suspend fun markCheckedNow() {
        appContext.appUpdateDataStore.edit { prefs ->
            prefs[KEY_LAST_CHECKED] = System.currentTimeMillis()
        }
    }

    suspend fun dismissVersionBanner(versionCode: Int) {
        appContext.appUpdateDataStore.edit { prefs ->
            prefs[KEY_DISMISSED_VERSION] = versionCode.toLong()
        }
    }

    suspend fun dismissReleaseTag(tagName: String) {
        appContext.appUpdateDataStore.edit { prefs ->
            prefs[KEY_DISMISSED_RELEASE_TAG] = tagName
        }
    }

    fun isNetworkSuitableForAutoUpdate(wifiOnly: Boolean): Boolean {
        val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val activeNetwork = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return false
        val hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        if (!hasInternet) return false
        if (!wifiOnly) return true
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    private companion object {
        val KEY_AUTO_UPDATE = booleanPreferencesKey("auto_update_enabled")
        val KEY_WIFI_ONLY = booleanPreferencesKey("wifi_only_updates")
        val KEY_LAST_CHECKED = longPreferencesKey("last_checked_at_millis")
        val KEY_DISMISSED_VERSION = longPreferencesKey("dismissed_version_code")
        val KEY_DISMISSED_RELEASE_TAG = stringPreferencesKey("dismissed_release_tag")
    }
}
