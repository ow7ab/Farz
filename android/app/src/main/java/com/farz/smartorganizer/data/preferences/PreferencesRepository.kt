package com.farz.smartorganizer.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import com.farz.smartorganizer.util.LocaleHelper
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

private val Context.farzDataStore by preferencesDataStore(name = "farz_receipt_preferences")

data class FarzSettings(
    val language: String = LocaleHelper.LANG_AR,
    val darkMode: Boolean = false,
    val defaultThreshold: Float = 0.70f,
    val reviewFloor: Float = 0.50f,
    val defaultCurrency: String = "SDG",
    val lastScanTimestamp: Long = 0L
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
        val DEFAULT_CURRENCY = stringPreferencesKey("default_currency")
        val LAST_SCAN_TS = longPreferencesKey("last_scan_ts")
    }

    val settingsFlow: Flow<FarzSettings> = context.farzDataStore.data
        .catch { err ->
            if (err is IOException) {
                emit(emptyPreferences())
            } else {
                throw err
            }
        }
        .map { prefs ->
            FarzSettings(
                language = LocaleHelper.normalizeLanguage(prefs[Keys.LANGUAGE] ?: LocaleHelper.getSavedLanguage(context)),
                darkMode = prefs[Keys.DARK_MODE] ?: false,
                defaultThreshold = prefs[Keys.DEFAULT_THRESHOLD] ?: 0.70f,
                reviewFloor = prefs[Keys.REVIEW_FLOOR] ?: 0.50f,
                defaultCurrency = (prefs[Keys.DEFAULT_CURRENCY] ?: "SDG").uppercase(Locale.ROOT),
                lastScanTimestamp = prefs[Keys.LAST_SCAN_TS] ?: 0L
            )
        }

    suspend fun setLanguage(lang: String) {
        val normalized = LocaleHelper.normalizeLanguage(lang)
        LocaleHelper.saveLanguage(context, normalized)
        context.farzDataStore.edit { it[Keys.LANGUAGE] = normalized }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.farzDataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setThresholds(autoMatch: Float, reviewFloor: Float) {
        val safeAuto = autoMatch.coerceIn(0.55f, 0.95f)
        val safeFloor = reviewFloor.coerceIn(0.30f, safeAuto - 0.05f)
        context.farzDataStore.edit {
            it[Keys.DEFAULT_THRESHOLD] = safeAuto
            it[Keys.REVIEW_FLOOR] = safeFloor
        }
    }

    suspend fun setDefaultCurrency(currency: String) {
        val cleaned = currency.trim().uppercase(Locale.ROOT)
        if (cleaned.isEmpty()) return
        context.farzDataStore.edit { it[Keys.DEFAULT_CURRENCY] = cleaned }
    }

    suspend fun setLastScanTimestamp(timestamp: Long) {
        context.farzDataStore.edit { it[Keys.LAST_SCAN_TS] = timestamp }
    }
}
