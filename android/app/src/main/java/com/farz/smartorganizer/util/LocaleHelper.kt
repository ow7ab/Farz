package com.farz.smartorganizer.util

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.content.res.Resources
import android.os.LocaleList
import java.util.Locale

/**
 * Manages runtime Arabic/English localization consistently across Activity,
 * Jetpack Compose stringResource(), WorkManager notifications, and report exports.
 */
object LocaleHelper {
    private const val PREFS_NAME = "farz_locale_prefs"
    private const val KEY_LANG = "app_language"
    const val LANG_AR = "ar"
    const val LANG_EN = "en"

    fun normalizeLanguage(lang: String?): String =
        if (lang?.lowercase(Locale.ROOT)?.startsWith("en") == true) LANG_EN else LANG_AR

    fun getSavedLanguage(context: Context): String {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return normalizeLanguage(prefs.getString(KEY_LANG, LANG_AR))
    }

    fun saveLanguage(context: Context, lang: String) {
        val normalized = normalizeLanguage(lang)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANG, normalized)
            .apply()
        Locale.setDefault(Locale(normalized))
    }

    fun createLocalizedConfig(base: Configuration, lang: String): Configuration {
        val locale = Locale(normalizeLanguage(lang))
        return Configuration(base).apply {
            setLocale(locale)
            setLocales(LocaleList(locale))
            setLayoutDirection(locale)
        }
    }

    /**
     * Wraps a Context so getResources() resolves strings in [lang] while preserving
     * Activity/ContextWrapper identity for Hilt, launchers, and dialogs.
     */
    fun wrapContext(base: Context, lang: String = getSavedLanguage(base)): Context {
        val normalized = normalizeLanguage(lang)
        val locale = Locale(normalized)
        Locale.setDefault(locale)
        val localizedConfig = createLocalizedConfig(base.resources.configuration, normalized)
        val configContext = base.createConfigurationContext(localizedConfig)
        return object : ContextWrapper(base) {
            override fun getResources(): Resources = configContext.resources
            override fun createConfigurationContext(overrideConfiguration: Configuration): Context =
                configContext.createConfigurationContext(overrideConfiguration)
        }
    }

    fun localizedContext(base: Context, lang: String): Context {
        val normalized = normalizeLanguage(lang)
        val localizedConfig = createLocalizedConfig(base.resources.configuration, normalized)
        return base.createConfigurationContext(localizedConfig)
    }

    fun activeLocale(lang: String): Locale = Locale(normalizeLanguage(lang))
}
