package com.farz.smartorganizer.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.farzDataStore by preferencesDataStore(name = "farz_preferences")

data class FarzSettings(
    val language: String = "ar",
    val darkMode: Boolean = false,
    val defaultThreshold: Float = 0.72f,
    val reviewFloor: Float = 0.56f,
    val lastScanTimestamp: Long = 0L,
    val blockOtpStorage: Boolean = true
)

@Singleton
class PreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val DEFAULT_THRESHOLD = floatPreferencesKey("default_threshold")
        val REVIEW_FLOOR = floatPreferencesKey("review_floor")
        val LAST_SCAN_TS = longPreferencesKey("last_scan_ts")
        val BLOCK_OTP = booleanPreferencesKey("block_otp")
    }

    val settingsFlow: Flow<FarzSettings> = context.farzDataStore.data.map { prefs ->
        FarzSettings(
            language = prefs[Keys.LANGUAGE] ?: "ar",
            darkMode = prefs[Keys.DARK_MODE] ?: false,
            defaultThreshold = prefs[Keys.DEFAULT_THRESHOLD] ?: 0.72f,
            reviewFloor = prefs[Keys.REVIEW_FLOOR] ?: 0.56f,
            lastScanTimestamp = prefs[Keys.LAST_SCAN_TS] ?: 0L,
            blockOtpStorage = prefs[Keys.BLOCK_OTP] ?: true
        )
    }

    suspend fun setLanguage(lang: String) {
        context.farzDataStore.edit { it[Keys.LANGUAGE] = lang }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.farzDataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setThresholds(autoMatch: Float, reviewFloor: Float) {
        context.farzDataStore.edit {
            it[Keys.DEFAULT_THRESHOLD] = autoMatch.coerceIn(0.50f, 0.95f)
            it[Keys.REVIEW_FLOOR] = reviewFloor.coerceIn(0.35f, autoMatch - 0.05f)
        }
    }

    suspend fun setLastScanTimestamp(timestamp: Long) {
        context.farzDataStore.edit { it[Keys.LAST_SCAN_TS] = timestamp }
    }

    suspend fun setBlockOtpStorage(enabled: Boolean) {
        context.farzDataStore.edit { it[Keys.BLOCK_OTP] = enabled }
    }
}
